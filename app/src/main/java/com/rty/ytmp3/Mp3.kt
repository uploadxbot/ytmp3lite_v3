package com.rty.ytmp3

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.naman14.androidlame.AndroidLame
import com.naman14.androidlame.LameBuilder
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

/** Downloads audio/video streams, encodes MP3 with LAME, and muxes MP4 natively (no FFmpeg). */
object Mp3 {
    private const val CHUNK = 4L * 1024 * 1024

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun fetchText(url: String): String =
        http.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string() ?: "" }

    /** Chunked download (YouTube throttles very long single requests). */
    fun download(url: String, dest: File, onProgress: (Float) -> Unit) {
        var start = 0L
        var total = -1L
        dest.outputStream().use { out ->
            while (total < 0 || start < total) {
                val req = Request.Builder().url(url)
                    .header("Range", "bytes=$start-${start + CHUNK - 1}")
                    .header("User-Agent", USER_AGENT)
                    .build()
                http.newCall(req).execute().use { r ->
                    if (r.code == 416) {
                        total = start
                        return@use
                    }
                    if (!r.isSuccessful) throw IOException("Download failed (HTTP ${r.code})")
                    val range = r.header("Content-Range")
                    if (range != null) total = range.substringAfter('/').toLongOrNull() ?: -1L
                    val body = r.body ?: throw IOException("Empty response")
                    var n = 0L
                    body.byteStream().use { ins ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val k = ins.read(buf)
                            if (k < 0) break
                            out.write(buf, 0, k)
                            n += k
                        }
                    }
                    start += n
                    if (range == null || n == 0L) total = start
                    if (total > 0) onProgress((start.toFloat() / total).coerceIn(0f, 1f))
                    Unit
                }
            }
        }
    }

    /** Decode (AAC/Opus) with MediaCodec, then encode MP3 with LAME. */
    fun encode(src: File, dest: File, kbps: Int, onProgress: (Float) -> Unit) {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        var lame: AndroidLame? = null
        try {
            ex.setDataSource(src.absolutePath)
            var found: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    ex.selectTrack(i)
                    found = f
                    break
                }
            }
            val fmt = found ?: throw IOException("No audio track found")
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val dec = MediaCodec.createDecoderByType(mime)
            codec = dec
            dec.configure(fmt, null, null, 0)
            dec.start()

            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            var mp3 = ByteArray(0)

            dest.outputStream().buffered().use { out ->
                while (!outDone) {
                    if (!inDone) {
                        val ii = dec.dequeueInputBuffer(10_000)
                        if (ii >= 0) {
                            val ib = dec.getInputBuffer(ii)!!
                            val size = ex.readSampleData(ib, 0)
                            if (size < 0) {
                                dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                val t = ex.sampleTime
                                dec.queueInputBuffer(ii, 0, size, t, 0)
                                if (durationUs > 0) onProgress((t.toFloat() / durationUs).coerceIn(0f, 1f))
                                ex.advance()
                            }
                        }
                    }

                    val oi = dec.dequeueOutputBuffer(info, 10_000)
                    if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val of = dec.outputFormat
                        rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else if (oi >= 0) {
                        if (info.size > 0) {
                            val ob = dec.getOutputBuffer(oi)!!
                            ob.position(info.offset)
                            ob.limit(info.offset + info.size)
                            val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                            val pcm = ShortArray(sb.remaining())
                            sb.get(pcm)

                            val frames = pcm.size / ch
                            if (frames > 0) {
                                val stereo = if (ch == 2) pcm else ShortArray(frames * 2).also { s ->
                                    for (f in 0 until frames) {
                                        s[2 * f] = pcm[f * ch]
                                        s[2 * f + 1] = if (ch > 1) pcm[f * ch + 1] else pcm[f * ch]
                                    }
                                }
                                if (lame == null) {
                                    lame = AndroidLame(
                                        LameBuilder()
                                            .setInSampleRate(rate)
                                            .setOutChannels(2)
                                            .setOutBitrate(kbps)
                                            .setQuality(3)
                                    )
                                }
                                val need = (1.25 * frames + 7200).toInt()
                                if (mp3.size < need) mp3 = ByteArray(need)
                                val n = lame!!.encodeBufferInterLeaved(stereo, frames, mp3)
                                if (n < 0) throw IOException("MP3 encoder error ($n)")
                                if (n > 0) out.write(mp3, 0, n)
                            }
                        }
                        dec.releaseOutputBuffer(oi, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                    }
                }
                lame?.let { l ->
                    if (mp3.size < 7200) mp3 = ByteArray(7200)
                    val n = l.flush(mp3)
                    if (n > 0) out.write(mp3, 0, n)
                    Unit
                }
            }
        } finally {
            try { lame?.close() } catch (_: Exception) { }
            try { codec?.stop() } catch (_: Exception) { }
            codec?.release()
            ex.release()
        }
    }

    /** Muxes separate MP4 video + M4A audio files into a single MP4 natively. */
    fun mux(videoFile: File, audioFile: File, dest: File, onProgress: (Float) -> Unit) {
        val vEx = MediaExtractor()
        val aEx = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            vEx.setDataSource(videoFile.absolutePath)
            var vFmt: MediaFormat? = null
            for (i in 0 until vEx.trackCount) {
                val f = vEx.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    vEx.selectTrack(i)
                    vFmt = f
                    break
                }
            }
            val videoFormat = vFmt ?: throw IOException("No video track found")

            aEx.setDataSource(audioFile.absolutePath)
            var aFmt: MediaFormat? = null
            for (i in 0 until aEx.trackCount) {
                val f = aEx.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    aEx.selectTrack(i)
                    aFmt = f
                    break
                }
            }
            val audioFormat = aFmt ?: throw IOException("No audio track found")

            val m = MediaMuxer(dest.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = m
            if (videoFormat.containsKey(MediaFormat.KEY_ROTATION)) {
                m.setOrientationHint(videoFormat.getInteger(MediaFormat.KEY_ROTATION))
            }
            val vTrack = m.addTrack(videoFormat)
            val aTrack = m.addTrack(audioFormat)
            m.start()
            started = true

            val vMax = if (videoFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                videoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val aMax = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val buf = ByteBuffer.allocate(maxOf(1024 * 1024, vMax, aMax))

            val vDur = if (videoFormat.containsKey(MediaFormat.KEY_DURATION)) {
                videoFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            val aDur = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            copyTrack(vEx, m, vTrack, buf, vDur) { onProgress(it * 0.8f) }
            copyTrack(aEx, m, aTrack, buf, aDur) { onProgress(0.8f + it * 0.2f) }
        } finally {
            if (started) {
                try { muxer?.stop() } catch (_: Exception) { }
            }
            try { muxer?.release() } catch (_: Exception) { }
            vEx.release()
            aEx.release()
        }
    }

    private fun copyTrack(
        ex: MediaExtractor,
        muxer: MediaMuxer,
        trackIndex: Int,
        buf: ByteBuffer,
        durationUs: Long,
        onStep: (Float) -> Unit
    ) {
        val info = MediaCodec.BufferInfo()
        var lastPts = -1L
        while (true) {
            buf.clear()
            val size = ex.readSampleData(buf, 0)
            if (size < 0) break
            val rawTime = ex.sampleTime
            val pts = if (rawTime < 0L) {
                if (lastPts < 0L) 0L else lastPts
            } else {
                maxOf(rawTime, lastPts)
            }
            lastPts = pts
            info.offset = 0
            info.size = size
            info.presentationTimeUs = pts
            info.flags = if ((ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
                0
            }
            muxer.writeSampleData(trackIndex, buf, info)
            if (durationUs > 0L) onStep((pts.toFloat() / durationUs).coerceIn(0f, 1f))
            ex.advance()
        }
    }
}
