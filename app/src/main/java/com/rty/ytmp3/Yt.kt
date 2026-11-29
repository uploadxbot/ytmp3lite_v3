package com.rty.ytmp3

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.Locale
import java.util.concurrent.TimeUnit

const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"

data class VideoPick(val video: VideoStream, val audio: AudioStream?)

/** One selectable playback mode inside the player (height == 0 means Audio-only). */
data class StreamOption(
    val label: String,
    val height: Int,
    val videoUrl: String?,
    val audioUrl: String?
) {
    val isAudioOnly: Boolean get() = height == 0 || videoUrl == null
}

/** Resolved streams + related "Up next" queue for a single YouTube video. */
data class PlaybackBundle(
    val id: String,
    val title: String,
    val channel: String,
    val duration: String,
    val options: List<StreamOption>,
    val upNext: List<SearchItem>
)

/** Lets NewPipeExtractor make HTTP calls using the phone's IP and shared persistent YouTube cookies. */
class AppDownloader(private val jarProvider: () -> CookieJar?) : Downloader() {
    private val delegatingJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            jarProvider()?.saveFromResponse(url, cookies)
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return jarProvider()?.loadForRequest(url) ?: emptyList()
        }
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(delegatingJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override fun execute(request: NpRequest): NpResponse {
        val method = request.httpMethod()
        val data = request.dataToSend()
        val body = if (method == "POST" || method == "PUT" || method == "PATCH") {
            (data ?: ByteArray(0)).toRequestBody(null)
        } else null

        val b = okhttp3.Request.Builder().method(method, body).url(request.url())
        b.header("User-Agent", USER_AGENT)
        for ((k, vs) in request.headers()) {
            if (vs.isNotEmpty()) {
                b.removeHeader(k)
                vs.forEach { v -> b.addHeader(k, v) }
            }
        }

        return client.newCall(b.build()).execute().use { r ->
            if (r.code == 429) throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            val text = r.body?.string()
            NpResponse(r.code, r.message, r.headers.toMultimap(), text, r.request.url.toString())
        }
    }
}

object Yt {
    @Volatile private var ready = false
    @Volatile private var sharedJar: CookieJar? = null
    @Volatile private var countryCode: String = Locale.getDefault().country.ifBlank { "US" }
    @Volatile private var languageCode: String = Locale.getDefault().language.ifBlank { "en" }

    private val downloader = AppDownloader { sharedJar }

    /** Call once from AppViewModel to bind device geolocation & persistent cookies. */
    fun configure(ctx: Context) {
        synchronized(this) {
            sharedJar = YtFeed.getCookieJar(ctx)
            countryCode = YtFeed.detectCountry(ctx)
            languageCode = YtFeed.detectLanguage()
            NewPipe.init(
                downloader,
                Localization(languageCode, countryCode),
                ContentCountry(countryCode)
            )
            ready = true
        }
    }

    private fun init() {
        if (ready) return
        synchronized(this) {
            if (!ready) {
                NewPipe.init(
                    downloader,
                    Localization(languageCode, countryCode),
                    ContentCountry(countryCode)
                )
                ready = true
            }
        }
    }

    private fun idOf(url: String): String? =
        Regex("(?:[?&]v=|/shorts/|youtu\\.be/)([\\w-]{11})").find(url)?.groupValues?.get(1)

    private fun dur(sec: Long): String = if (sec > 0) fmtTime(sec * 1000) else ""

    private fun heightOf(v: VideoStream): Int {
        if (v.height > 0) return v.height
        return Regex("(\\d+)p").find(v.resolution)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    /** Search by text, or look up a single video if [q] is a link. */
    fun search(q: String): List<SearchItem> {
        init()
        val yt = ServiceList.YouTube
        if (q.startsWith("http", ignoreCase = true)) {
            val i = StreamInfo.getInfo(yt, q)
            return listOf(SearchItem(i.id, i.name, i.uploaderName ?: "", dur(i.duration)))
        }
        val handler = yt.searchQHFactory.fromQuery(q, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "")
        val res = SearchInfo.getInfo(yt, handler)
        return res.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.streamType != StreamType.LIVE_STREAM && it.streamType != StreamType.AUDIO_LIVE_STREAM }
            .mapNotNull { s ->
                val id = idOf(s.url) ?: return@mapNotNull null
                SearchItem(id, s.name, s.uploaderName ?: "", dur(s.duration))
            }
            .distinctBy { it.id }
    }

    /** Best direct audio stream (prefers M4A/AAC, which Android decodes natively). */
    fun bestAudio(id: String): AudioStream {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
        val ok = info.audioStreams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
        return ok.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
            ?: ok.maxByOrNull { it.averageBitrate }
            ?: throw IllegalStateException("No audio stream available")
    }

    /** Best MP4 video up to [maxHeight] for downloading. */
    fun bestVideo(id: String, maxHeight: Int): VideoPick {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
        val muxed = info.videoStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == MediaFormat.MPEG_4
        }

        val direct = muxed.filter { heightOf(it) in 1..maxHeight }.maxByOrNull { heightOf(it) }
        if (direct != null && (maxHeight <= 360 || heightOf(direct) >= maxHeight)) {
            return VideoPick(direct, null)
        }

        val videoOnly = info.videoOnlyStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == MediaFormat.MPEG_4
        }
        val avcOnly = videoOnly.filter { it.codec?.startsWith("avc", ignoreCase = true) == true }
        val pool = avcOnly.ifEmpty { videoOnly }
        val pickedVideo = pool.filter { heightOf(it) in 1..maxHeight }.maxByOrNull { heightOf(it) }
            ?: pool.minByOrNull { heightOf(it) }

        if (pickedVideo != null) {
            val okAudio = info.audioStreams.filter {
                it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl
            }
            val audio = okAudio.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
                ?: okAudio.maxByOrNull { it.averageBitrate }
            if (audio != null) return VideoPick(pickedVideo, audio)
        }

        if (direct != null) return VideoPick(direct, null)
        val fallback = muxed.maxByOrNull { heightOf(it) }
            ?: throw IllegalStateException("No compatible MP4 video stream available")
        return VideoPick(fallback, null)
    }

    /** Resolves Audio-only + all available MP4 resolutions (144p–1080p) + "Up next" related videos. */
    fun resolvePlayback(id: String): PlaybackBundle {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")

        val okAudio = info.audioStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl
        }
        val audio = okAudio.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
            ?: okAudio.maxByOrNull { it.averageBitrate }

        val options = mutableListOf<StreamOption>()
        if (audio != null) {
            options += StreamOption(
                label = "Audio-only",
                height = 0,
                videoUrl = null,
                audioUrl = audio.content
            )
        }

        val muxedMp4 = info.videoStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == MediaFormat.MPEG_4
        }
        val videoOnlyMp4 = info.videoOnlyStreams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == MediaFormat.MPEG_4
        }

        val byHeight = linkedMapOf<Int, StreamOption>()

        muxedMp4.forEach { v ->
            val h = heightOf(v)
            if (h in 144..1080 && !byHeight.containsKey(h)) {
                byHeight[h] = StreamOption("${h}p", h, v.content, null)
            }
        }

        if (audio != null) {
            val sortedVideoOnly = videoOnlyMp4.sortedWith(
                compareByDescending<VideoStream> { it.codec?.startsWith("avc", ignoreCase = true) == true }
                    .thenBy { it.fps > 35 }
            )
            sortedVideoOnly.forEach { v ->
                val h = heightOf(v)
                if (h in 144..1080 && !byHeight.containsKey(h)) {
                    byHeight[h] = StreamOption("${h}p", h, v.content, audio.content)
                }
            }
        }

        options += byHeight.entries
            .sortedBy { it.key }
            .map { it.value }

        if (options.isEmpty()) {
            throw IllegalStateException("No playable audio or video stream available")
        }

        val upNext = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.streamType != StreamType.LIVE_STREAM && it.streamType != StreamType.AUDIO_LIVE_STREAM }
            .mapNotNull { s ->
                val relId = idOf(s.url) ?: return@mapNotNull null
                if (relId == info.id) return@mapNotNull null
                SearchItem(relId, s.name, s.uploaderName ?: "", dur(s.duration))
            }
            .distinctBy { it.id }
            .take(24)

        return PlaybackBundle(
            id = info.id,
            title = info.name,
            channel = info.uploaderName ?: "",
            duration = dur(info.duration),
            options = options,
            upNext = upNext
        )
    }
}
