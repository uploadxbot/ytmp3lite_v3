package com.rty.ytmp3

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import java.io.File
import java.net.UnknownHostException

/**
 * Optional: link to a small JSON file on your server, e.g.
 * {"versionCode": 4, "url": "https://yoursite.com/ytmp3.apk"}
 * Leave empty to disable "Check for updates".
 */
const val UPDATE_URL = ""

data class Fmt(
    val label: String,
    val kbps: Int?,
    val maxHeight: Int?,
    val ext: String,
    val mime: String,
    val isVideo: Boolean = false
)

val FORMATS = listOf(
    Fmt("MP3 • 128 kbps", kbps = 128, maxHeight = null, ext = "mp3", mime = "audio/mpeg", isVideo = false),
    Fmt("MP3 • 192 kbps", kbps = 192, maxHeight = null, ext = "mp3", mime = "audio/mpeg", isVideo = false),
    Fmt("MP3 • 320 kbps", kbps = 320, maxHeight = null, ext = "mp3", mime = "audio/mpeg", isVideo = false),
    Fmt("MP4 • 360p", kbps = null, maxHeight = 360, ext = "mp4", mime = "video/mp4", isVideo = true),
    Fmt("MP4 • 720p HD", kbps = null, maxHeight = 720, ext = "mp4", mime = "video/mp4", isVideo = true),
    Fmt("MP4 • 1080p Full HD", kbps = null, maxHeight = 1080, ext = "mp4", mime = "video/mp4", isVideo = true)
)

data class SearchItem(val id: String, val title: String, val channel: String, val duration: String) {
    val thumb: String get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
}

data class Track(
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val isVideo: Boolean = false,
    val dateAdded: Long = 0L
)

data class DlItem(
    val key: String,
    val title: String,
    val progress: Int = 0,
    val status: String = "Queued",
    val error: Boolean = false
)

/** In-memory download state shared by the service and the UI. */
object DlState {
    val items = MutableStateFlow<List<DlItem>>(emptyList())
    val tick = MutableStateFlow(0)

    fun put(i: DlItem) = items.update { l ->
        if (l.any { it.key == i.key }) l.map { if (it.key == i.key) i else it } else l + i
    }

    fun remove(key: String) = items.update { l -> l.filter { it.key != key } }
    fun refresh() = tick.update { it + 1 }
}

fun fmtTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun friendly(e: Throwable): String {
    var t: Throwable? = e
    while (t != null) {
        when (t) {
            is SignInConfirmNotBotException -> return "YouTube asked for a bot check. Try again later or on another network."
            is AgeRestrictedContentException -> return "This video is age-restricted."
            is PrivateContentException -> return "This video is private."
            is GeographicRestrictionException -> return "Not available in your country."
            is ContentNotAvailableException -> return "This video is not available."
            is ReCaptchaException -> return "YouTube is limiting requests. Try again later."
            is UnknownHostException -> return "No internet connection."
            else -> {}
        }
        t = t.cause
    }
    return (e.message ?: "Unknown error").take(300)
}

fun saveToMusic(ctx: Context, file: File, mime: String) {
    val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Audio.Media.MIME_TYPE, mime)
        put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/YTMP3")
    }
    val r = ctx.contentResolver
    val uri = r.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("Could not create file in Music")
    r.openOutputStream(uri)?.use { o -> file.inputStream().use { it.copyTo(o) } }
        ?: throw IllegalStateException("Could not open output stream")
}

fun saveToMovies(ctx: Context, file: File, mime: String) {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, mime)
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/YTMP3")
    }
    val r = ctx.contentResolver
    val uri = r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("Could not create file in Movies")
    r.openOutputStream(uri)?.use { o -> file.inputStream().use { it.copyTo(o) } }
        ?: throw IllegalStateException("Could not open output stream")
}

fun loadTracks(ctx: Context): List<Track> {
    val out = mutableListOf<Track>()

    val audioBase = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val audioProj = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.SIZE,
        MediaStore.Audio.Media.DATE_ADDED
    )
    ctx.contentResolver.query(
        audioBase, audioProj,
        "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?", arrayOf("Music/YTMP3%"),
        "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    )?.use { c ->
        while (c.moveToNext()) {
            out += Track(
                uri = ContentUris.withAppendedId(audioBase, c.getLong(0)),
                title = c.getString(1).substringBeforeLast('.'),
                durationMs = c.getLong(2),
                sizeBytes = c.getLong(3),
                isVideo = false,
                dateAdded = c.getLong(4)
            )
        }
    }

    val videoBase = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val videoProj = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED
    )
    ctx.contentResolver.query(
        videoBase, videoProj,
        "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("Movies/YTMP3%"),
        "${MediaStore.Video.Media.DATE_ADDED} DESC"
    )?.use { c ->
        while (c.moveToNext()) {
            out += Track(
                uri = ContentUris.withAppendedId(videoBase, c.getLong(0)),
                title = c.getString(1).substringBeforeLast('.'),
                durationMs = c.getLong(2),
                sizeBytes = c.getLong(3),
                isVideo = true,
                dateAdded = c.getLong(4)
            )
        }
    }

    return out.sortedByDescending { it.dateAdded }
}
