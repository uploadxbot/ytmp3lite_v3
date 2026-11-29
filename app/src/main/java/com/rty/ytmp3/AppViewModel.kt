package com.rty.ytmp3

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.random.Random

enum class QueueRepeatMode { OFF, ALL, ONE }

data class QueueEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val duration: String,
    val thumbUrl: String?,
    val localUri: Uri? = null,
    val isLocalVideo: Boolean = false
) {
    val isLocal: Boolean get() = localUri != null
    fun toSearchItem(): SearchItem? = if (isLocal) null else SearchItem(id, title, subtitle, duration)
}

class AppViewModel(private val app: Application) : AndroidViewModel(app) {

    // Home search & status state
    var query by mutableStateOf("")
    var results by mutableStateOf<List<SearchItem>>(emptyList())
    var loading by mutableStateOf(false)
    var message by mutableStateOf("")
    var messageError by mutableStateOf(false)
    var messageSuccess by mutableStateOf(false)
    var updating by mutableStateOf(false)
    var engineMsg by mutableStateOf("")

    // Native YouTube Feed state (geo + cookies + local watch history)
    var feedCategoryIndex by mutableIntStateOf(0)
    var feedItems by mutableStateOf<List<FeedItem>>(emptyList())
    var feedLoading by mutableStateOf(false)
    var feedLoadingMore by mutableStateOf(false)
    var feedError by mutableStateOf("")
    var feedContinuation by mutableStateOf<String?>(null)
    var feedCountry by mutableStateOf("")
    var feedResetMsg by mutableStateOf("")

    // Unified player UI state
    var playerExpanded by mutableStateOf(false)
    var fullscreenVideo by mutableStateOf(false)
    var queue by mutableStateOf<List<QueueEntry>>(emptyList())
    var currentIndex by mutableIntStateOf(-1)
    var streamOptions by mutableStateOf<List<StreamOption>>(emptyList())
    var selectedOption by mutableStateOf<StreamOption?>(null)
    var preferredHeight by mutableIntStateOf(0) // 0 = Audio-only, >0 = target video height

    var isResolving by mutableStateOf(false)
    var isBuffering by mutableStateOf(false)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var bufferedMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var videoAspectRatio by mutableFloatStateOf(16f / 9f)
    var playerError by mutableStateOf("")

    var playbackSpeed by mutableFloatStateOf(1.0f)
    var repeatMode by mutableStateOf(QueueRepeatMode.OFF)
    var shuffleEnabled by mutableStateOf(false)
    var sleepRemainingSec by mutableIntStateOf(0)

    val currentEntry: QueueEntry?
        get() = queue.getOrNull(currentIndex)

    val isVideoActive: Boolean
        get() {
            val e = currentEntry ?: return false
            if (e.isLocal) return e.isLocalVideo
            val opt = selectedOption ?: return false
            return !opt.isAudioOnly
        }

    val currentQualityLabel: String
        get() {
            val e = currentEntry ?: return "Audio-only"
            if (e.isLocal) return if (e.isLocalVideo) "MP4" else "Audio-only"
            return selectedOption?.label ?: if (preferredHeight == 0) "Audio-only" else "${preferredHeight}p"
        }

    val exoPlayer: ExoPlayer?
        get() = PlaybackService.activePlayer

    private val feedCache = mutableMapOf<String, FeedPage>()
    private val usedFeedSeeds = mutableSetOf<String>()
    private var feedPageCount = 1
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var attachedPlayer: ExoPlayer? = null
    private var searchJob: Job? = null
    private var feedJob: Job? = null
    private var playJob: Job? = null
    private var sleepJob: Job? = null

    private val exoListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            syncProgress()
        }

        override fun onPlaybackStateChanged(state: Int) {
            isBuffering = state == Player.STATE_BUFFERING
            syncProgress()
            if (state == Player.STATE_ENDED && !isResolving && currentEntry != null) {
                onTrackEnded()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                videoAspectRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            isBuffering = false
            isPlaying = false
            playerError = "Playback error (${error.errorCodeName})"
        }
    }

    init {
        Yt.configure(app)
        feedCountry = YtFeed.detectCountry(app)
        connectService()
    }

    private fun connectService() {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        controllerFuture = f
        f.addListener({
            try {
                f.get()
                attachExoListener()
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun attachExoListener() {
        val p = PlaybackService.activePlayer ?: return
        if (attachedPlayer === p) return
        attachedPlayer?.removeListener(exoListener)
        attachedPlayer = p
        p.addListener(exoListener)
        isPlaying = p.isPlaying
        syncProgress()
    }

    private suspend fun awaitPlayer(): ExoPlayer {
        attachExoListener()
        PlaybackService.activePlayer?.let { return it }
        repeat(40) {
            delay(100L)
            attachExoListener()
            PlaybackService.activePlayer?.let { return it }
        }
        throw IllegalStateException("Audio/Video service is not ready yet. Try again.")
    }

    fun syncProgress() {
        val p = PlaybackService.activePlayer ?: return
        val dur = p.duration
        if (dur > 0L) durationMs = dur
        positionMs = p.currentPosition.coerceAtLeast(0L)
        bufferedMs = p.bufferedPosition.coerceAtLeast(0L)
    }

    /* ==================== NATIVE YOUTUBE FEED ==================== */

    fun ensureFeedLoaded() {
        if (feedItems.isEmpty() && !feedLoading) {
            loadFeed(force = false)
        }
    }

    fun selectFeedCategory(index: Int) {
        val safeIdx = index.coerceIn(0, YtFeed.CATEGORIES.lastIndex)
        if (safeIdx == feedCategoryIndex && feedItems.isNotEmpty()) return
        feedCategoryIndex = safeIdx
        loadFeed(force = false)
    }

    fun refreshFeed() {
        loadFeed(force = true)
    }

    private fun loadFeed(force: Boolean) {
        val cat = YtFeed.CATEGORIES.getOrElse(feedCategoryIndex) { YtFeed.CATEGORIES.first() }
        if (!force) {
            feedCache[cat.id]?.let { cached ->
                feedItems = cached.items
                feedContinuation = cached.continuation
                feedCountry = cached.countryCode
                feedError = ""
                return
            }
        }
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            feedLoading = true
            feedLoadingMore = false
            feedError = ""
            if (force) feedContinuation = null
            try {
                val page = withContext(Dispatchers.IO) {
                    YtFeed.loadCategory(app, cat, continuation = null)
                }
                feedCountry = page.countryCode
                if (page.items.isEmpty()) {
                    feedError = "No videos returned for ${cat.label}. Tap refresh to retry."
                } else {
                    feedItems = page.items
                    feedContinuation = page.continuation
                    feedCache[cat.id] = page
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feedError = friendly(e)
            } finally {
                feedLoading = false
            }
        }
    }

    fun loadMoreFeed() {
        if (feedLoading || feedLoadingMore || feedItems.isEmpty()) return
        val activeIdx = feedCategoryIndex
        val cat = YtFeed.CATEGORIES.getOrElse(activeIdx) { YtFeed.CATEGORIES.first() }
        val token = feedContinuation
        val existingIds = feedItems.map { it.id }.toSet()
        val seeds = feedItems.asReversed().map { it.id }.filter { it !in usedFeedSeeds }.take(2)
        usedFeedSeeds.addAll(seeds)
        val pageNo = feedPageCount++

        feedJob = viewModelScope.launch {
            feedLoadingMore = true
            try {
                val page = withContext(Dispatchers.IO) {
                    YtFeed.loadMore(
                        ctx = app,
                        category = cat,
                        continuation = token,
                        existingIds = existingIds,
                        seedIds = seeds,
                        pageNumber = pageNo
                    )
                }
                if (feedCategoryIndex != activeIdx) return@launch
                val seen = feedItems.map { it.id }.toHashSet()
                val added = page.items.filter { seen.add(it.id) }
                feedContinuation = page.continuation
                if (added.isNotEmpty()) {
                    val combined = feedItems + added
                    feedItems = combined
                    feedCache[cat.id] = FeedPage(combined, page.continuation, page.countryCode)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                feedContinuation = null
            } finally {
                feedLoadingMore = false
            }
        }
    }

    fun openFeedItem(item: FeedItem, preferVideo: Boolean = true) {
        openOnline(item.toSearchItem(), preferVideo = preferVideo, openFull = true)
    }

    fun clearFeedHistoryAndCookies() {
        YtFeed.clearSession(app)
        feedCache.clear()
        feedItems = emptyList()
        feedContinuation = null
        feedResetMsg = "YouTube cookies & feed history cleared."
    }

    /* ==================== SEARCH & DOWNLOAD ==================== */

    fun clear() {
        searchJob?.cancel()
        searchJob = null
        query = ""
        results = emptyList()
        loading = false
        message = ""
        messageError = false
        messageSuccess = false
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) {
            message = "Paste a link or type a song name."
            messageError = true
            messageSuccess = false
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            loading = true
            results = emptyList()
            message = if (q.startsWith("http", ignoreCase = true)) "Fetching video info…" else "Searching…"
            messageError = false
            messageSuccess = false
            try {
                val list = withContext(Dispatchers.IO) { Yt.search(q) }
                results = list
                if (list.isEmpty()) {
                    message = "No results found."
                    messageError = true
                } else {
                    YtFeed.recordSearch(app, q)
                    feedCache.remove("for_you")
                    message = if (list.size == 1 && q.startsWith("http", ignoreCase = true)) {
                        ""
                    } else {
                        "Pick a result to play, watch, or download."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendly(e)
                messageError = true
            } finally {
                loading = false
            }
        }
    }

    fun download(item: SearchItem, fmt: Int) {
        val f = FORMATS.getOrElse(fmt) { FORMATS[1] }
        val i = Intent(app, DownloadService::class.java)
            .putExtra("vid", item.id)
            .putExtra("title", item.title)
            .putExtra("fmt", fmt)
        ContextCompat.startForegroundService(app, i)
        message = "Downloading (${f.label}): ${item.title}"
        messageError = false
        messageSuccess = true
    }

    /* ==================== UNIFIED PLAYER & QUEUE ==================== */

    /** Opens an online YouTube track in the unified player (starts in Audio-only or Video). */
    fun openOnline(item: SearchItem, preferVideo: Boolean, openFull: Boolean = true) {
        preferredHeight = if (preferVideo) 720 else 0
        val entry = QueueEntry(
            id = item.id,
            title = item.title,
            subtitle = item.channel,
            duration = item.duration,
            thumbUrl = item.thumb
        )
        queue = listOf(entry)
        currentIndex = 0
        if (openFull) playerExpanded = true
        fullscreenVideo = false
        loadQueueIndex(0, populateUpNext = true)
    }

    /** Opens downloaded local MP3/MP4 tracks in the unified player. */
    fun playLocalQueue(tracks: List<Track>, index: Int) {
        if (tracks.isEmpty()) return
        val entries = tracks.map { t ->
            QueueEntry(
                id = t.uri.toString(),
                title = t.title,
                subtitle = if (t.isVideo) "Downloaded MP4" else "Downloaded MP3",
                duration = fmtTime(t.durationMs),
                thumbUrl = null,
                localUri = t.uri,
                isLocalVideo = t.isVideo
            )
        }
        queue = entries
        val safeIdx = index.coerceIn(0, entries.lastIndex)
        currentIndex = safeIdx
        playerExpanded = true
        fullscreenVideo = false
        loadQueueIndex(safeIdx, populateUpNext = false)
    }

    fun playQueueIndex(index: Int) {
        if (index !in queue.indices) return
        currentIndex = index
        loadQueueIndex(index, populateUpNext = queue.size < 10)
    }

    fun removeFromQueue(index: Int) {
        if (index !in queue.indices) return
        val updated = queue.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            stopPlayer()
            return
        }
        queue = updated
        when {
            index < currentIndex -> currentIndex -= 1
            index == currentIndex -> {
                val nextIdx = index.coerceAtMost(updated.lastIndex)
                currentIndex = nextIdx
                loadQueueIndex(nextIdx, populateUpNext = false)
            }
        }
    }

    private fun loadQueueIndex(index: Int, populateUpNext: Boolean) {
        val entry = queue.getOrNull(index) ?: return
        playJob?.cancel()
        playJob = viewModelScope.launch {
            isResolving = true
            isBuffering = true
            playerError = ""
            positionMs = 0L
            bufferedMs = 0L
            durationMs = 0L
            videoAspectRatio = 16f / 9f

            try {
                val p = awaitPlayer()

                if (entry.isLocal && entry.localUri != null) {
                    val opt = if (entry.isLocalVideo) {
                        StreamOption("MP4 (Offline)", 720, null, null)
                    } else {
                        StreamOption("Audio-only", 0, null, null)
                    }
                    streamOptions = listOf(opt)
                    selectedOption = opt
                    PlaybackService.loadLocalMedia(
                        uri = entry.localUri,
                        title = entry.title,
                        artist = entry.subtitle
                    )
                    p.setPlaybackSpeed(playbackSpeed)
                    isResolving = false
                    return@launch
                }

                // Record watched video so "For You" personalizes naturally
                YtFeed.recordWatched(app, entry.id)
                feedCache.remove("for_you")

                streamOptions = emptyList()
                selectedOption = null

                val bundle = withContext(Dispatchers.IO) { Yt.resolvePlayback(entry.id) }
                streamOptions = bundle.options

                val picked = pickOptionForPreference(bundle.options, preferredHeight)
                selectedOption = picked

                if (populateUpNext && bundle.upNext.isNotEmpty()) {
                    val existingIds = queue.map { it.id }.toHashSet()
                    val additions = bundle.upNext
                        .filter { it.id !in existingIds }
                        .map { r ->
                            QueueEntry(
                                id = r.id,
                                title = r.title,
                                subtitle = r.channel,
                                duration = r.duration,
                                thumbUrl = r.thumb
                            )
                        }
                    if (additions.isNotEmpty()) {
                        queue = queue + additions
                    }
                }

                val current = queue.getOrNull(currentIndex)
                if (current != null && current.id == bundle.id &&
                    (current.subtitle.isBlank() || current.duration.isBlank())
                ) {
                    queue = queue.mapIndexed { i, qItem ->
                        if (i == currentIndex) {
                            qItem.copy(
                                title = bundle.title.ifBlank { qItem.title },
                                subtitle = bundle.channel.ifBlank { qItem.subtitle },
                                duration = bundle.duration.ifBlank { qItem.duration }
                            )
                        } else qItem
                    }
                }

                val ok = PlaybackService.loadOnlineOption(
                    option = picked,
                    title = bundle.title.ifBlank { entry.title },
                    artist = bundle.channel.ifBlank { entry.subtitle },
                    thumbUrl = entry.thumbUrl,
                    startPosMs = 0L,
                    playWhenReady = true
                )
                if (!ok) throw IllegalStateException("Could not load stream")
                p.setPlaybackSpeed(playbackSpeed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                playerError = friendly(e)
                isBuffering = false
            } finally {
                isResolving = false
            }
        }
    }

    private fun pickOptionForPreference(options: List<StreamOption>, prefHeight: Int): StreamOption {
        if (prefHeight == 0) {
            return options.firstOrNull { it.isAudioOnly } ?: options.first()
        }
        val videos = options.filter { !it.isAudioOnly }
        return videos.filter { it.height <= prefHeight }.maxByOrNull { it.height }
            ?: videos.minByOrNull { it.height }
            ?: options.first()
    }

    /** Switch seamlessly between Audio-only and 144p/240p/360p/480p/720p/1080p at the current timestamp. */
    fun selectStreamOption(option: StreamOption) {
        val entry = currentEntry ?: return
        if (entry.isLocal) return
        if (selectedOption?.label == option.label) return

        val p = PlaybackService.activePlayer ?: return
        val pos = p.currentPosition.coerceAtLeast(0L)
        val shouldPlay = p.playWhenReady || p.isPlaying

        selectedOption = option
        preferredHeight = option.height
        if (option.isAudioOnly) fullscreenVideo = false
        playerError = ""
        isBuffering = true

        PlaybackService.loadOnlineOption(
            option = option,
            title = entry.title,
            artist = entry.subtitle,
            thumbUrl = entry.thumbUrl,
            startPosMs = pos,
            playWhenReady = shouldPlay
        )
        p.setPlaybackSpeed(playbackSpeed)
    }

    /** Called when tapping fullscreen while in Audio-only: switches to video first if available. */
    fun ensureVideoForFullscreen() {
        val entry = currentEntry ?: return
        if (entry.isLocal) {
            if (entry.isLocalVideo) fullscreenVideo = true
            return
        }
        if (!isVideoActive) {
            val bestVid = pickOptionForPreference(streamOptions, 720)
            if (!bestVid.isAudioOnly) {
                selectStreamOption(bestVid)
                fullscreenVideo = true
            }
        } else {
            fullscreenVideo = true
        }
    }

    fun togglePlayPause() {
        val p = PlaybackService.activePlayer ?: return
        if (p.playbackState == Player.STATE_ENDED) {
            p.seekTo(0L)
            p.play()
        } else if (p.isPlaying) {
            p.pause()
        } else {
            p.play()
        }
    }

    fun seekTo(ms: Long) {
        val p = PlaybackService.activePlayer ?: return
        val clamped = ms.coerceIn(0L, durationMs.coerceAtLeast(0L))
        p.seekTo(clamped)
        positionMs = clamped
    }

    fun seekBy(deltaMs: Long) {
        val p = PlaybackService.activePlayer ?: return
        val target = (p.currentPosition + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
        p.seekTo(target)
        positionMs = target
    }

    fun playNext() {
        if (queue.isEmpty()) return
        val nextIdx = if (shuffleEnabled && queue.size > 1) {
            var pick = Random.nextInt(queue.size)
            if (pick == currentIndex) pick = (pick + 1) % queue.size
            pick
        } else if (currentIndex + 1 < queue.size) {
            currentIndex + 1
        } else if (repeatMode == QueueRepeatMode.ALL) {
            0
        } else {
            return
        }
        currentIndex = nextIdx
        loadQueueIndex(nextIdx, populateUpNext = nextIdx >= queue.lastIndex - 1)
    }

    fun playPrevious() {
        val p = PlaybackService.activePlayer
        if (p != null && p.currentPosition > 3500L) {
            p.seekTo(0L)
            positionMs = 0L
            return
        }
        if (queue.isEmpty()) return
        val prevIdx = if (currentIndex > 0) {
            currentIndex - 1
        } else if (repeatMode == QueueRepeatMode.ALL) {
            queue.lastIndex
        } else {
            p?.seekTo(0L)
            positionMs = 0L
            return
        }
        currentIndex = prevIdx
        loadQueueIndex(prevIdx, populateUpNext = false)
    }

    private fun onTrackEnded() {
        when {
            repeatMode == QueueRepeatMode.ONE -> {
                val p = PlaybackService.activePlayer ?: return
                p.seekTo(0L)
                p.play()
            }
            shuffleEnabled && queue.size > 1 -> playNext()
            currentIndex + 1 < queue.size -> playNext()
            repeatMode == QueueRepeatMode.ALL && queue.isNotEmpty() -> {
                currentIndex = 0
                loadQueueIndex(0, populateUpNext = false)
            }
        }
    }

    fun setSpeed(speed: Float) {
        playbackSpeed = speed
        PlaybackService.activePlayer?.setPlaybackSpeed(speed)
    }

    fun toggleRepeat() {
        repeatMode = when (repeatMode) {
            QueueRepeatMode.OFF -> QueueRepeatMode.ALL
            QueueRepeatMode.ALL -> QueueRepeatMode.ONE
            QueueRepeatMode.ONE -> QueueRepeatMode.OFF
        }
    }

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
    }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepRemainingSec = 0
            return
        }
        sleepRemainingSec = minutes * 60
        sleepJob = viewModelScope.launch {
            while (sleepRemainingSec > 0) {
                delay(1000L)
                sleepRemainingSec -= 1
            }
            PlaybackService.activePlayer?.pause()
        }
    }

    fun stopPlayer() {
        playJob?.cancel()
        sleepJob?.cancel()
        sleepRemainingSec = 0
        PlaybackService.activePlayer?.let {
            it.stop()
            it.clearMediaItems()
        }
        playerExpanded = false
        fullscreenVideo = false
        queue = emptyList()
        currentIndex = -1
        streamOptions = emptyList()
        selectedOption = null
        isPlaying = false
        isBuffering = false
        isResolving = false
        positionMs = 0L
        bufferedMs = 0L
        durationMs = 0L
        playerError = ""
    }

    /* ==================== APP UPDATES ==================== */

    /** Reads a small JSON from UPDATE_URL: {"versionCode": 4, "url": "https://.../app.apk"} */
    fun checkUpdate() {
        if (updating) return
        viewModelScope.launch {
            updating = true
            engineMsg = ""
            try {
                if (UPDATE_URL.isBlank()) {
                    engineMsg = "Update link is not set in this build."
                    return@launch
                }
                val json = withContext(Dispatchers.IO) { Mp3.fetchText(UPDATE_URL) }
                val o = JSONObject(json)
                val latest = o.getLong("versionCode")
                val current = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
                if (latest > current) {
                    engineMsg = "New version available. Opening download page…"
                    app.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(o.getString("url")))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    engineMsg = "You have the latest version."
                }
            } catch (e: Exception) {
                engineMsg = "Update check failed: ${e.message}"
            } finally {
                updating = false
            }
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        feedJob?.cancel()
        playJob?.cancel()
        sleepJob?.cancel()
        attachedPlayer?.removeListener(exoListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
