package com.rty.ytmp3

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Owns the single ExoPlayer used by both the inbuilt Video Player and Music Player.
 * Media3 keeps the playback notification + background audio alive automatically.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSourceFactory))
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        activePlayer = player
        httpDataSourceFactory = httpFactory

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        activePlayer = null
        httpDataSourceFactory = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        @Volatile var activePlayer: ExoPlayer? = null
            private set

        @Volatile private var httpDataSourceFactory: DefaultHttpDataSource.Factory? = null

        /** Loads either Audio-only, muxed MP4, or DASH video+audio seamlessly at [startPosMs]. */
        fun loadOnlineOption(
            option: StreamOption,
            title: String,
            artist: String,
            thumbUrl: String?,
            startPosMs: Long = 0L,
            playWhenReady: Boolean = true
        ): Boolean {
            val p = activePlayer ?: return false
            val ds = httpDataSourceFactory ?: DefaultHttpDataSource.Factory()
                .setUserAgent(USER_AGENT)
                .setAllowCrossProtocolRedirects(true)

            val meta = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .apply {
                    if (!thumbUrl.isNullOrBlank()) setArtworkUri(Uri.parse(thumbUrl))
                }
                .build()

            val factory = ProgressiveMediaSource.Factory(ds)
            if (option.isAudioOnly) {
                val url = option.audioUrl ?: return false
                val item = MediaItem.Builder()
                    .setUri(url)
                    .setMediaMetadata(meta)
                    .build()
                p.setMediaSource(factory.createMediaSource(item), startPosMs)
            } else {
                val vUrl = option.videoUrl ?: return false
                val vItem = MediaItem.Builder()
                    .setUri(vUrl)
                    .setMediaMetadata(meta)
                    .build()
                val vSource = factory.createMediaSource(vItem)
                val aUrl = option.audioUrl
                if (aUrl != null) {
                    val aSource = factory.createMediaSource(MediaItem.fromUri(aUrl))
                    p.setMediaSource(MergingMediaSource(vSource, aSource), startPosMs)
                } else {
                    p.setMediaSource(vSource, startPosMs)
                }
            }
            p.prepare()
            p.playWhenReady = playWhenReady
            return true
        }

        /** Loads a local downloaded MP3 or MP4 file into the same ExoPlayer. */
        fun loadLocalMedia(
            uri: Uri,
            title: String,
            artist: String,
            startPosMs: Long = 0L,
            playWhenReady: Boolean = true
        ): Boolean {
            val p = activePlayer ?: return false
            val item = MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist(artist)
                        .build()
                )
                .build()
            p.setMediaItem(item, startPosMs)
            p.prepare()
            p.playWhenReady = playWhenReady
            return true
        }
    }
}

/** Foreground service: runs the MP3 & MP4 download queue and shows progress notifications. */
class DownloadService : Service() {

    private data class Req(val vid: String, val title: String, val fmt: Int)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Req>(Channel.UNLIMITED)
    private val pending = AtomicInteger(0)
    @Volatile private var lastStartId = 0
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "Downloads", NotificationManager.IMPORTANCE_LOW)
        )
        scope.launch {
            for (r in queue) {
                try {
                    process(r)
                } finally {
                    if (pending.decrementAndGet() <= 0) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(lastStartId)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        startForeground(
            NOTIF_ID, progressNotif("Preparing...", 0, true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        val vid = intent?.getStringExtra("vid")
        if (vid != null) {
            val fmtIdx = intent.getIntExtra("fmt", 1)
            val key = "${vid}_$fmtIdx"
            if (DlState.items.value.none { it.key == key && !it.error }) {
                pending.incrementAndGet()
                queue.trySend(
                    Req(vid, intent.getStringExtra("title") ?: vid, fmtIdx)
                )
            }
        }
        if (pending.get() <= 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private suspend fun process(r: Req) {
        val key = "${r.vid}_${r.fmt}"
        val f = FORMATS.getOrElse(r.fmt) { FORMATS[1] }
        DlState.put(DlItem(key, r.title, 0, "Starting"))
        val tmp = File(cacheDir, "dl/$key").apply { deleteRecursively(); mkdirs() }
        try {
            var last = -1
            var lastLabel = ""
            fun report(p: Int, label: String) {
                val clamped = p.coerceIn(0, 100)
                if (clamped != last || label != lastLabel) {
                    last = clamped
                    lastLabel = label
                    DlState.put(DlItem(key, r.title, clamped, label))
                    nm.notify(NOTIF_ID, progressNotif(r.title, clamped, false))
                }
            }

            val name = r.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80).ifBlank { r.vid }

            if (f.isVideo) {
                val pick = Yt.bestVideo(r.vid, f.maxHeight ?: 720)
                val out = File(tmp, "$name.${f.ext}")

                if (pick.audio == null) {
                    Mp3.download(pick.video.content, out) { report((it * 100).toInt(), "Downloading video") }
                } else {
                    val vTmp = File(tmp, "video.mp4")
                    val aTmp = File(tmp, "audio.m4a")
                    Mp3.download(pick.video.content, vTmp) { report((it * 65).toInt(), "Downloading video") }
                    Mp3.download(pick.audio.content, aTmp) { report(65 + (it * 20).toInt(), "Downloading audio") }
                    Mp3.mux(vTmp, aTmp, out) { report(85 + (it * 15).toInt(), "Merging MP4") }
                }
                saveToMovies(this, out, f.mime)
            } else {
                val audio = Yt.bestAudio(r.vid)
                val src = File(tmp, "source.bin")
                Mp3.download(audio.content, src) { report((it * 50).toInt(), "Downloading audio") }

                val out = File(tmp, "$name.mp3")
                Mp3.encode(src, out, f.kbps ?: 192) { report(50 + (it * 50).toInt(), "Converting to MP3") }
                saveToMusic(this, out, f.mime)
            }

            DlState.remove(key)
            DlState.refresh()
            nm.notify(
                key.hashCode(),
                NotificationCompat.Builder(this, CH)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Download complete")
                    .setContentText(r.title)
                    .setAutoCancel(true)
                    .setContentIntent(openApp())
                    .build()
            )
        } catch (e: Exception) {
            DlState.put(DlItem(key, r.title, 0, friendly(e), error = true))
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun progressNotif(title: String, p: Int, indeterminate: Boolean): Notification =
        NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading")
            .setContentText(title)
            .setProgress(100, p, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .build()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CH = "downloads"
        const val NOTIF_ID = 101
    }
}
