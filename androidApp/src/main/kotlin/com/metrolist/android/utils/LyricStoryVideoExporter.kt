/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.graphics.SweepGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.lyrics.LyricVideoStyle
import com.metrolist.shared.ui.components.lyrics.LyricsStoryVideoRequest
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import timber.log.Timber
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val STORY_VIDEO_WIDTH = 720
private const val STORY_VIDEO_HEIGHT = 1280
private const val STORY_VIDEO_FPS = 24
private const val STORY_VIDEO_BITRATE = 6_000_000
private const val STORY_VIDEO_BITRATE_LONG = 3_500_000
private const val STORY_INTRO_MS = 2_800L

private const val ACTIVE_TEXT_PX = 50f
private const val INACTIVE_TEXT_PX = 36f
private const val TEXT_MARGIN_PX = 52f
private const val LINE_GAP_PX = 28f
private const val LYRIC_ANCHOR_TOP_PX = 568f
private const val STORY_GLIDE_MS = 520f
// Pure white flowing karaoke sweep & progress fill (matches Studio preview 1:1).
private const val PEACH = 0xFFFFFFFF.toInt()

private data class StoryWordSpan(
    val startChar: Int,
    val endChar: Int,
    val startMs: Long,
    val endMs: Long,
)

private data class PreparedStoryLine(
    val entry: LyricsEntry,
    val spans: List<StoryWordSpan>,
    val slotHeight: Float,
)

private data class EncodedSample(
    val data: ByteArray,
    val presentationTimeUs: Long,
    val flags: Int,
)

private class AudioTrackSource(
    val extractor: MediaExtractor,
    val format: MediaFormat,
    val descriptor: ParcelFileDescriptor? = null,
)

/**
 * Renders a 9:16 lyric-story video for [request]'s segment: blurred-artwork backdrop, the
 * surrounding lines in fixed slots (same stability approach as the lock-screen lyrics), the
 * active line filled word-by-word as it is sung, and the matching slice of the song muxed in
 * as audio so the clip sings along. Frames are drawn offline against lyric timestamps and
 * encoded back-to-back; the result is handed to the share sheet as an MP4.
 */
internal suspend fun exportLyricStoryVideo(
    context: Context,
    song: SongItem,
    request: LyricsStoryVideoRequest,
    playbackResourceProvider: () -> PlaybackResource? = { null },
): Boolean =
    withContext(Dispatchers.Default) {
        try {
            val audioUri = resolveStoryAudioUri(context, song, playbackResourceProvider)
            val audio =
                audioUri?.let { uri ->
                    runCatching { openAudioExtractor(context, uri) }
                        .onFailure { Timber.tag("LyricStoryVideo").w(it, "Audio source unusable") }
                        .getOrNull()
                }
            val outputFile =
                File(File(context.cacheDir, "videos").apply { mkdirs() }, "lyric_story_${System.currentTimeMillis()}.mp4")
            try {
                encodeStoryVideo(request, outputFile, audio)
            } finally {
                audio?.extractor?.release()
                runCatching { audio?.descriptor?.close() }
            }
            if (!outputFile.exists() || outputFile.length() == 0L) {
                outputFile.delete()
                return@withContext false
            }
            shareStoryVideoFile(context, outputFile, request.title)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("LyricStoryVideo").e(e, "Story video export failed")
            false
        }
    }

/**
 * Finds a real audio file for the song so its slice can be muxed in: the download/cache entry
 * first, a local media file for on-device songs, and — for songs only streamed so far — one
 * download through the normal audio pipeline, after which the cache entry resolves. Returns
 * null when nothing usable exists; the video then simply exports without an audio track.
 */
private suspend fun resolveStoryAudioUri(
    context: Context,
    song: SongItem,
    playbackResourceProvider: () -> PlaybackResource?,
): Uri? {
    val manager = runCatching { GlobalContext.get().get<AudioCacheManager>() }.getOrNull()

    suspend fun fromCache(): Uri? {
        val resource = manager?.getCachedPlaybackResource(song, touch = false) ?: return null
        return runCatching { Uri.parse(resource.url) }.getOrNull()
    }

    fromCache()?.let { return it }

    if (song.isLocal) {
        listOfNotNull(song.id.takeIf { it.isNotBlank() }, song.uploadEntityId).forEach { candidate ->
            if (candidate.startsWith("content://") || candidate.startsWith("file://")) {
                runCatching { Uri.parse(candidate) }.getOrNull()?.let { return it }
            }
        }
    }

    val resource = runCatching { playbackResourceProvider() }.getOrNull()
    if (manager != null && resource != null) {
        runCatching { manager.downloadSong(song, resource) }
            .onFailure { Timber.tag("LyricStoryVideo").w(it, "Audio download for story video failed") }
        fromCache()?.let { return it }
    }
    return null
}

private fun openAudioExtractor(
    context: Context,
    uri: Uri,
): AudioTrackSource {
    val extractor = MediaExtractor()
    // MediaExtractor has no (Context, Uri) overload; feed it the resolver's file
    // descriptor instead and keep the descriptor alive until the extractor is released.
    val descriptor = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
    if (descriptor != null) {
        extractor.setDataSource(descriptor.fileDescriptor)
    } else {
        extractor.setDataSource(uri.toString())
    }
    for (index in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(index)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("audio/")) {
            extractor.selectTrack(index)
            return AudioTrackSource(extractor, format, descriptor)
        }
    }
    extractor.release()
    runCatching { descriptor?.close() }
    throw IllegalStateException("No audio track in $uri")
}

private class CreatedStoryEncoder(
    val codec: MediaCodec,
    val semiPlanar: Boolean,
)

private fun createStoryEncoder(
    width: Int,
    height: Int,
    bitrate: Int,
    fps: Int,
): CreatedStoryEncoder {
    val candidates =
        listOf(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
        )
    for (colorFormat in candidates) {
        var codec: MediaCodec? = null
        try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            val format =
                MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val actual =
                if (codec.inputFormat.containsKey(MediaFormat.KEY_COLOR_FORMAT)) {
                    codec.inputFormat.getInteger(MediaFormat.KEY_COLOR_FORMAT)
                } else {
                    colorFormat
                }
            codec.start()
            return CreatedStoryEncoder(codec, actual == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
        } catch (e: Exception) {
            runCatching { codec?.release() }
        }
    }
    throw IllegalStateException("No AVC encoder accepts YUV420 input")
}

/**
 * Decodes the requested slice of the song to PCM and re-encodes it as AAC, shifted so the
 * segment starts at zero. Returns the encoder output format plus samples ready to mux.
 * Any failure propagates to the caller, which falls back to a silent video.
 */
private fun encodeStoryAudioSegment(
    audio: AudioTrackSource,
    startMs: Long,
    endMs: Long,
): Pair<MediaFormat, List<EncodedSample>> {
    val extractor = audio.extractor
    val sourceFormat = audio.format
    val mime = sourceFormat.getString(MediaFormat.KEY_MIME) ?: throw IllegalStateException("Source has no mime")
    val startUs = startMs * 1_000L
    val endUs = endMs * 1_000L
    val sampleRate =
        if (sourceFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            sourceFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 } ?: 44_100
        } else {
            44_100
        }
    val channels =
        if (sourceFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            sourceFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).takeIf { it > 0 }?.coerceIn(1, 2) ?: 2
        } else {
            2
        }

    // ---- Phase 1: decode the slice to PCM chunks (timestamps shifted to segment time).
    val pcmChunks = mutableListOf<Pair<ByteArray, Long>>()
    val decoder = MediaCodec.createDecoderByType(mime)
    try {
        decoder.configure(sourceFormat, null, null, 0)
        decoder.start()
        // Seek a little early: sync-point seeking (notably on WebM/Opus caches) can land
        // past the requested time, which would shift the audio late against the lyrics.
        // Decoded output before startUs is dropped below, so starting early is safe.
        extractor.seekTo(maxOf(0L, startUs - 2_000_000L), MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val inputBuffer = ByteBuffer.allocate(1024 * 1024)
        val info = MediaCodec.BufferInfo()
        var inputEos = false
        var outputEos = false
        var guard = 0
        while (!outputEos && guard++ < 200_000) {
            if (!inputEos) {
                val inputIndex = decoder.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val input = decoder.getInputBuffer(inputIndex)
                    if (input == null) {
                        continue
                    }
                    inputBuffer.clear()
                    val size = extractor.readSampleData(inputBuffer, 0)
                    val sampleUs = extractor.sampleTime
                    if (size < 0 || sampleUs > endUs) {
                        decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputEos = true
                    } else {
                        val bytes = ByteArray(size)
                        inputBuffer.position(0)
                        inputBuffer.get(bytes)
                        input.clear()
                        val toCopy = minOf(bytes.size, input.remaining())
                        input.put(bytes, 0, toCopy)
                        decoder.queueInputBuffer(inputIndex, 0, toCopy, sampleUs, extractor.sampleFlags)
                        extractor.advance()
                    }
                }
            }
            val outputIndex = decoder.dequeueOutputBuffer(info, 10_000)
            when (outputIndex) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                else -> {
                    if (outputIndex >= 0) {
                        val output = decoder.getOutputBuffer(outputIndex)
                        if (output != null && info.size > 0 && info.presentationTimeUs >= startUs) {
                            val bytes = ByteArray(info.size)
                            output.position(info.offset)
                            output.get(bytes)
                            pcmChunks += bytes to (info.presentationTimeUs - startUs)
                        }
                        decoder.releaseOutputBuffer(outputIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputEos = true
                        }
                    }
                }
            }
        }
    } finally {
        runCatching { decoder.stop() }
        runCatching { decoder.release() }
    }
    if (pcmChunks.isEmpty()) throw IllegalStateException("No PCM decoded for story audio")

    // ---- Phase 2: encode PCM chunks to AAC.
    val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    val samples = mutableListOf<EncodedSample>()
    var outputFormat: MediaFormat? = null
    try {
        val format =
            MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 160_000)
            }
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        val info = MediaCodec.BufferInfo()
        var chunkIndex = 0
        var inputEos = false
        var outputEos = false
        var guard = 0
        while (!outputEos && guard++ < 200_000) {
            if (!inputEos) {
                val inputIndex = encoder.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val input = encoder.getInputBuffer(inputIndex)
                    if (input == null) {
                        continue
                    }
                    if (chunkIndex < pcmChunks.size) {
                        val (bytes, ptsUs) = pcmChunks[chunkIndex++]
                        input.clear()
                        // Decoder chunks are a few KB each and encoder buffers are larger;
                        // a truncated tail (rare) is dropped rather than looped.
                        val toCopy = minOf(bytes.size, input.remaining())
                        input.put(bytes, 0, toCopy)
                        encoder.queueInputBuffer(inputIndex, 0, toCopy, ptsUs, 0)
                    } else {
                        val lastPts = pcmChunks.last().second
                        encoder.queueInputBuffer(inputIndex, 0, 0, lastPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputEos = true
                    }
                }
            }
            val outputIndex = encoder.dequeueOutputBuffer(info, 10_000)
            when (outputIndex) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = encoder.outputFormat
                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                else -> {
                    if (outputIndex >= 0) {
                        val output = encoder.getOutputBuffer(outputIndex)
                        if (output != null && info.size > 0) {
                            val bytes = ByteArray(info.size)
                            output.position(info.offset)
                            output.get(bytes)
                            samples += EncodedSample(bytes, info.presentationTimeUs, info.flags)
                        }
                        encoder.releaseOutputBuffer(outputIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputEos = true
                        }
                    }
                }
            }
        }
    } finally {
        runCatching { encoder.stop() }
        runCatching { encoder.release() }
    }
    val format = outputFormat ?: throw IllegalStateException("AAC encoder never produced a format")
    return format to samples
}

private suspend fun encodeStoryVideo(
    request: LyricsStoryVideoRequest,
    outputFile: File,
    audio: AudioTrackSource?,
) {
    val renderer = StoryFrameRenderer(request)
    val outScale = if (request.highRes) 1.5f else 1f
    val outWidth = (request.aspect.width * outScale).roundToInt()
    val outHeight = (request.aspect.height * outScale).roundToInt()
    val stageW = (STORY_VIDEO_WIDTH * outScale).roundToInt()
    val stageH = (STORY_VIDEO_HEIGHT * outScale).roundToInt()
    val isLandscape = outWidth > outHeight
    val clipDurationMs = (request.endMs - request.startMs).coerceAtLeast(1_000L)
    val baseBitrate = if (clipDurationMs > 60_000L) STORY_VIDEO_BITRATE_LONG else STORY_VIDEO_BITRATE
    val bitrate = (baseBitrate * if (request.highRes) 1.8f else 1f).toInt()
    val fps = request.fps.coerceIn(24, 60)

    val stageBitmap = Bitmap.createBitmap(stageW, stageH, Bitmap.Config.ARGB_8888)
    val stageCanvas = Canvas(stageBitmap)
    val outBitmap =
        if (isLandscape) Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888) else stageBitmap
    val outCanvas = if (isLandscape) Canvas(outBitmap) else stageCanvas
    val bgBitmap =
        if (isLandscape) {
            runCatching {
                val raw = (request.blurredArtwork ?: request.artwork)?.asAndroidBitmap()
                if (raw != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && raw.config == Bitmap.Config.HARDWARE) {
                    raw.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    raw
                }
            }.getOrNull()
        } else {
            null
        }
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val bgScrim = Paint().apply { color = Color.argb(170, 6, 8, 12) }
    val stageScale = outHeight.toFloat() / stageH.toFloat()
    val stageDstWidth = stageW * stageScale
    val stageDstLeft = (outWidth - stageDstWidth) / 2f
    val stageDstRect = RectF(stageDstLeft, 0f, stageDstLeft + stageDstWidth, outHeight.toFloat())
    val stageSrcRect = Rect(0, 0, stageW, stageH)
    val bgDstRect = RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat())

    val totalFrames = ceil(clipDurationMs * fps / 1000.0).toInt().coerceAtLeast(1)

    val encoder = createStoryEncoder(outWidth, outHeight, bitrate, fps)
    val videoSamples = mutableListOf<EncodedSample>()
    var outputFormat: MediaFormat? = null
    try {
        val pixels = IntArray(outWidth * outHeight)
        var fedFrames = 0
        var inputEos = false
        var outputEos = false
        val info = MediaCodec.BufferInfo()
        while (!outputEos) {
            currentCoroutineContext().ensureActive()
            if (!inputEos) {
                val inputIndex = encoder.codec.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val input = encoder.codec.getInputBuffer(inputIndex)
                    if (input == null) {
                        continue
                    }
                    if (fedFrames < totalFrames) {
                        val timeMs = request.startMs + fedFrames * 1_000L / fps
                        stageCanvas.save()
                        stageCanvas.scale(outScale, outScale)
                        renderer.drawFrame(stageCanvas, timeMs)
                        stageCanvas.restore()
                        if (isLandscape) {
                            outCanvas.drawColor(Color.rgb(7, 8, 12))
                            if (bgBitmap != null && !bgBitmap.isRecycled) {
                                outCanvas.drawBitmap(bgBitmap, null, bgDstRect, bgPaint)
                                outCanvas.drawRect(bgDstRect, bgScrim)
                            }
                            outCanvas.drawBitmap(stageBitmap, stageSrcRect, stageDstRect, bgPaint)
                        }
                        outBitmap.getPixels(pixels, 0, outWidth, 0, 0, outWidth, outHeight)
                        val bytesWritten = minOf(outWidth * outHeight * 3 / 2, input.capacity())
                        writeFrameToYuv(input, pixels, outWidth, outHeight, encoder.semiPlanar)
                        encoder.codec.queueInputBuffer(
                            inputIndex,
                            0,
                            bytesWritten,
                            fedFrames * 1_000_000L / fps,
                            0,
                        )
                        fedFrames++
                    } else {
                        encoder.codec.queueInputBuffer(
                            inputIndex,
                            0,
                            0,
                            totalFrames * 1_000_000L / fps,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                        )
                        inputEos = true
                    }
                }
            }
            val outputIndex = encoder.codec.dequeueOutputBuffer(info, 10_000)
            when (outputIndex) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = encoder.codec.outputFormat
                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                else -> {
                    if (outputIndex >= 0) {
                        val output = encoder.codec.getOutputBuffer(outputIndex)
                        if (output != null && info.size > 0) {
                            val bytes = ByteArray(info.size)
                            output.position(info.offset)
                            output.get(bytes)
                            videoSamples += EncodedSample(bytes, info.presentationTimeUs, info.flags)
                        }
                        encoder.codec.releaseOutputBuffer(outputIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputEos = true
                        }
                    }
                }
            }
        }
    } finally {
        runCatching { encoder.codec.stop() }
        runCatching { encoder.codec.release() }
        if (isLandscape && !outBitmap.isRecycled) outBitmap.recycle()
        if (!stageBitmap.isRecycled) stageBitmap.recycle()
    }

    val format = outputFormat ?: throw IllegalStateException("Encoder never produced an output format")

    // Re-encode the song slice to AAC. Copying the source packets straight into an MP4
    // muxer breaks whenever the cached stream is Opus/WebM (the muxer rejects or drops
    // the track, producing a silent video), so decode to PCM and encode properly instead.
    val encodedAudio =
        audio?.let {
            runCatching { encodeStoryAudioSegment(it, request.startMs, request.endMs) }
                .onFailure { Timber.tag("LyricStoryVideo").w(it, "Audio re-encode failed; exporting silent video") }
                .getOrNull()
        }
    val audioSamples = encodedAudio?.second.orEmpty()

    val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        val videoTrack = muxer.addTrack(format)
        var audioTrack = -1
        if (encodedAudio != null && audioSamples.isNotEmpty()) {
            audioTrack = runCatching { muxer.addTrack(encodedAudio.first) }.getOrDefault(-1)
        }
        muxer.start()
        val muxInfo = MediaCodec.BufferInfo()
        var videoIndex = 0
        var audioIndex = 0
        var lastAudioUs = -1L
        while (videoIndex < videoSamples.size || audioIndex < audioSamples.size) {
            val takeVideo =
                when {
                    audioIndex >= audioSamples.size -> true
                    videoIndex >= videoSamples.size -> false
                    else -> videoSamples[videoIndex].presentationTimeUs <= audioSamples[audioIndex].presentationTimeUs
                }
            if (takeVideo) {
                val sample = videoSamples[videoIndex++]
                if (sample.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && sample.data.isNotEmpty()) {
                    muxInfo.set(0, sample.data.size, max(0L, sample.presentationTimeUs), sample.flags)
                    muxer.writeSampleData(videoTrack, ByteBuffer.wrap(sample.data), muxInfo)
                }
            } else if (audioTrack >= 0) {
                val sample = audioSamples[audioIndex++]
                if (sample.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && sample.data.isNotEmpty()) {
                    val ptsUs = max(max(0L, sample.presentationTimeUs), lastAudioUs)
                    lastAudioUs = ptsUs
                    muxInfo.set(0, sample.data.size, ptsUs, sample.flags)
                    muxer.writeSampleData(audioTrack, ByteBuffer.wrap(sample.data), muxInfo)
                }
            } else {
                audioIndex++
            }
        }
    } finally {
        runCatching { muxer.stop() }
        muxer.release()
    }
}

/** ARGB -> YUV420 (planar I420 or semi-planar NV12) with BT.601 limited-range math. */
private fun writeFrameToYuv(
    buffer: ByteBuffer,
    pixels: IntArray,
    width: Int,
    height: Int,
    semiPlanar: Boolean,
) {
    val yPlane = ByteArray(width * height)
    val uvPlane = ByteArray(width * height / 2)
    val uvWidth = width / 2
    for (y in 0 until height) {
        val rowOffset = y * width
        val uvRow = (y / 2) * uvWidth
        for (x in 0 until width) {
            val pixel = pixels[rowOffset + x]
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val luma = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
            yPlane[rowOffset + x] = luma.toByte()
            if ((x and 1) == 0 && (y and 1) == 0) {
                val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                val uvIndex = uvRow + x / 2
                if (semiPlanar) {
                    uvPlane[uvIndex * 2] = u.toByte()
                    uvPlane[uvIndex * 2 + 1] = v.toByte()
                } else {
                    uvPlane[uvIndex] = u.toByte()
                    uvPlane[uvIndex + width * height / 4] = v.toByte()
                }
            }
        }
    }
    buffer.clear()
    val yCopy = minOf(yPlane.size, buffer.remaining())
    if (yCopy > 0) buffer.put(yPlane, 0, yCopy)
    val uvCopy = minOf(uvPlane.size, buffer.remaining())
    if (uvCopy > 0) buffer.put(uvPlane, 0, uvCopy)
}

private class CachedStoryLayout(
    val layout: StaticLayout,
    val paint: TextPaint,
)

private class StoryFrameRenderer(
    request: LyricsStoryVideoRequest,
) {
    private val title = request.title
    private val artist = request.artist
    private val startMs = request.startMs
    private val endMs = request.endMs
    private val style = request.style
    private val showIntro = request.showIntro
    private val lines: List<PreparedStoryLine>
    private val slotPrefix: List<Float>
    private val background: Bitmap?
    private val backgroundSrcRect: Rect
    private val artwork: Bitmap?
    private val layoutCache = mutableMapOf<Triple<Int, Int, Int>, CachedStoryLayout>()

    private val gradientPaint =
        Paint().apply {
            shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    STORY_VIDEO_HEIGHT.toFloat(),
                    intArrayOf(
                        Color.argb(140, 0, 0, 0),
                        Color.argb(80, 0, 0, 0),
                        Color.argb(150, 0, 0, 0),
                        Color.argb(220, 0, 0, 0),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
        }
    private val solidPaint = Paint().apply { color = Color.rgb(18, 16, 20) }
    private val dimPaint = Paint().apply { color = Color.argb(56, 0, 0, 0) }
    private val titlePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            typeface = Typeface.DEFAULT_BOLD
        }
    private val artistPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 255, 255, 255)
            textSize = 30f
        }
    private val progressTrackPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
    private val progressFillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PEACH }
    private val headerBgPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(88, 10, 10, 16) }
    private val headerStrokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(70, 255, 255, 255)
        }
    private val thumbStrokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(120, 255, 255, 255)
        }
    private val vignettePaint =
        Paint().apply {
            shader =
                RadialGradient(
                    STORY_VIDEO_WIDTH / 2f,
                    STORY_VIDEO_HEIGHT * 0.42f,
                    STORY_VIDEO_HEIGHT * 0.78f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(120, 0, 0, 0)),
                    null,
                    Shader.TileMode.CLAMP,
                )
        }
    private val watermarkPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }

    init {
        val measurePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = ACTIVE_TEXT_PX
                typeface = Typeface.DEFAULT_BOLD
                color = Color.WHITE
            }
        // Build layouts inside exact per-preset safe box width so lines wrap cleanly.
        val sortedEntries =
            request.entries
                .filter { it.text.isNotBlank() && !it.isBackground }
                .sortedBy { it.time }
        lines =
            sortedEntries.mapIndexed { index, entry ->
                val layout = fitStoryLayout(entry.text, measurePaint, STORY_VIDEO_WIDTH - TEXT_MARGIN_PX * 2, ACTIVE_TEXT_PX, 32f, 3)
                val nextStartMs = sortedEntries.getOrNull(index + 1)?.time ?: (entry.time + 4_500L)
                PreparedStoryLine(entry, storyWordSpans(entry, nextStartMs), layout.height.toFloat().coerceAtLeast(58f))
            }
        val prefix = ArrayList<Float>(lines.size + 1)
        var acc = 0f
        prefix.add(0f)
        for (line in lines) {
            acc += line.slotHeight + LINE_GAP_PX
            prefix.add(acc)
        }
        slotPrefix = prefix

        val bgSource = (request.blurredArtwork ?: request.artwork)?.asAndroidBitmap()
        background = bgSource
        backgroundSrcRect =
            if (bgSource != null) {
                coverRect(bgSource.width, bgSource.height, STORY_VIDEO_WIDTH, STORY_VIDEO_HEIGHT)
            } else {
                Rect(0, 0, 1, 1)
            }
        artwork = request.artwork?.asAndroidBitmap()
    }

    fun drawFrame(
        canvas: Canvas,
        timeMs: Long,
    ) {
        drawStyleFrame(canvas, timeMs)
        if (showIntro) drawIntroOverlay(canvas, timeMs)
    }

    /** Judul dan artis di awal klip. Ditumpuk di atas frame, tanpa menambah durasi, supaya audio tetap sinkron. */
    private fun drawIntroOverlay(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val elapsed = timeMs - startMs
        if (elapsed < 0L || elapsed >= STORY_INTRO_MS) return
        val fadeIn = (elapsed / 400f).coerceIn(0f, 1f)
        val fadeOut = ((STORY_INTRO_MS - elapsed) / 600f).coerceIn(0f, 1f)
        val alpha = minOf(fadeIn, fadeOut)
        canvas.drawColor(Color.argb((alpha * 200).toInt(), 6, 8, 12))
        val gold = Color.rgb(212, 175, 55)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 255).toInt(), 255, 255, 255)
            textSize = 58f
            typeface = Typeface.DEFAULT_BOLD
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 255).toInt(), Color.red(gold), Color.green(gold), Color.blue(gold))
            textSize = 34f
        }
        drawEllipsized(canvas, title, titlePaint, 60f, STORY_VIDEO_HEIGHT / 2f - 10f, STORY_VIDEO_WIDTH - 120)
        drawEllipsized(canvas, artist, artistPaint, 60f, STORY_VIDEO_HEIGHT / 2f + 60f, STORY_VIDEO_WIDTH - 120)
    }

    private fun drawStyleFrame(
        canvas: Canvas,
        timeMs: Long,
    ) {
        when (style) {


            LyricVideoStyle.GOOGLE_LYRICS -> {
                drawGoogleLyricsStyle(canvas, timeMs)
                return
            }

            LyricVideoStyle.GOOGLE_TRANSLATE_3D -> {
                drawGoogleTranslateStyle(canvas, timeMs)
                return
            }

            LyricVideoStyle.CASSETTE_CD -> {
                drawBackdrop(canvas)
                drawHeader(canvas)
                drawSpinningCd(canvas, timeMs)
                drawLyrics(canvas, timeMs, boxTop = 556f, boxBottom = 1110f, anchorTop = 740f)
                drawProgress(canvas, timeMs)
                return
            }


            LyricVideoStyle.RAIN_AND_GLASS -> {
                drawBackdrop(canvas)
                drawRainOverlay(canvas, timeMs)
                drawHeader(canvas)
                drawGlassLyricPanel(canvas, timeMs)
                drawProgress(canvas, timeMs)
                return
            }


            LyricVideoStyle.SMOOTH_3D_FLOAT -> {
                drawBackdrop(canvas)
                drawHeader(canvas)
                drawFloatingArtwork(canvas, timeMs)
                drawLyrics(canvas, timeMs, boxTop = 554f, boxBottom = 1110f, anchorTop = 740f)
                drawProgress(canvas, timeMs)
                return
            }


            LyricVideoStyle.NORMAL -> {
                drawBackdrop(canvas)
                drawNormalStage(canvas, timeMs)
                drawHeader(canvas)
                drawLyricGlassPanel(canvas, top = 562f, bottom = 1110f)
                drawLyrics(canvas, timeMs, boxTop = 562f, boxBottom = 1110f, anchorTop = 744f)
                drawProgress(canvas, timeMs)
            }
        }
    }

    /** Panel kaca tipis di belakang area lirik, untuk memisahkan lirik dari latar. */
    private fun drawLyricGlassPanel(
        canvas: Canvas,
        top: Float,
        bottom: Float,
    ) {
        val rect = RectF(TEXT_MARGIN_PX - 24f, top - 16f, STORY_VIDEO_WIDTH - TEXT_MARGIN_PX + 24f, bottom + 16f)
        canvas.drawRoundRect(rect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) })
        canvas.drawRoundRect(
            rect, 36f, 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f; color = Color.argb(56, 255, 255, 255) },
        )
    }

    private fun drawNormalStage(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val cx = STORY_VIDEO_WIDTH / 2f
        val cy = 342f
        val phase = loopRad(timeMs, 1)
        val breath = kotlin.math.sin(phase).toFloat()
        // Ambient radial ice-white halo + breathing soundwave rings
        canvas.drawCircle(
            cx,
            cy,
            240f + breath * 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, 240f + breath * 14f,
                    intArrayOf(Color.argb(66, 143, 184, 255), Color.argb(24, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        for (i in 1..2) {
            val r = 122f + i * 24f + breath * 5f
            canvas.drawCircle(
                cx, cy, r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = if (i == 1) 2.5f else 1.5f
                    color = Color.argb(if (i == 1) 68 else 34, 255, 255, 255)
                },
            )
        }
        // Soft drop shadow + crisp Apple-Music style artwork card
        artwork?.let { art ->
            val size = 216f
            val pulse = 1f + breath * 0.012f
            canvas.save()
            canvas.scale(pulse, pulse, cx, cy)
            val rect = RectF(cx - size / 2f, cy - size / 2f - 10f, cx + size / 2f, cy + size / 2f - 10f)
            canvas.drawRoundRect(
                RectF(rect.left + 6f, rect.top + 18f, rect.right - 6f, rect.bottom + 14f),
                30f, 30f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) },
            )
            val clip = Path().apply { addRoundRect(rect, 28f, 28f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(art, coverRect(art.width, art.height, size.toInt(), size.toInt()), rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            // Subtle glossy top sheen
            canvas.drawRect(
                rect,
                Paint().apply {
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(Color.argb(56, 255, 255, 255), Color.TRANSPARENT, Color.argb(28, 143, 184, 255)),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            canvas.restore()
            canvas.drawRoundRect(rect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(145, 255, 255, 255) })
            canvas.restore()
        }
        // Lossless 24-bit pill + mirrored live equalizer bars
        val badge = RectF(cx - 118f, 178f, cx + 118f, 212f)
        canvas.drawRoundRect(badge, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 16, 24, 42) })
        canvas.drawRoundRect(badge, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.argb(165, 143, 184, 255) })
        canvas.drawText("LOSSLESS • 24-BIT", cx, 202f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(191, 219, 254); textSize = 18f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER })
        val eqY = 516f
        for (b in 0 until 15) {
            val distMid = kotlin.math.abs(b - 7) / 7f
            val h = 8f + (22f * (1f - distMid * 0.55f)) * smoothWave(phase * 2.0 - distMid * 2.4)
            val bx = cx - 7 * 13f + b * 13f
            canvas.drawRoundRect(
                RectF(bx - 3.5f, eqY - h / 2f, bx + 3.5f, eqY + h / 2f),
                4f, 4f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((160 + (95 * (1f - distMid))).toInt(), 226, 238, 255) },
            )
        }
    }

    private fun drawBackdrop(canvas: Canvas) {
        val bg = background
        if (bg != null) {
            canvas.drawBitmap(bg, backgroundSrcRect, Rect(0, 0, STORY_VIDEO_WIDTH, STORY_VIDEO_HEIGHT), null)
        } else {
            canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), solidPaint)
        }
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), dimPaint)
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), gradientPaint)
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), vignettePaint)
    }

    private fun activeLineIndex(timeMs: Long): Int =
        if (lines.isEmpty()) 0 else lines.indexOfLast { it.entry.time <= timeMs }.coerceAtLeast(0)

    /** Normalized 0..1 progress across the full clip so every animation ends where frame 0 begins. */
    private fun loopT(timeMs: Long): Double {
        val dur = (endMs - startMs).coerceAtLeast(1L).toDouble()
        val raw = ((timeMs - startMs).toDouble() / dur) % 1.0
        return if (raw < 0.0) raw + 1.0 else raw
    }

    /** Integer number of calm ~14-second cycles across the clip for silky seamless looping. */
    private fun loopCycles(): Int =
        ((endMs - startMs).coerceAtLeast(8_000L) / 14_000.0).roundToInt().coerceAtLeast(1)

    private fun loopAngleDeg(timeMs: Long, mult: Int = 1): Float =
        ((loopT(timeMs) * loopCycles() * mult * 360.0) % 360.0).toFloat()

    private fun loopRad(timeMs: Long, mult: Int = 1): Double =
        loopT(timeMs) * loopCycles() * mult * Math.PI * 2.0

    /** Smooth 0..1 wave with zero-velocity turnaround (no harsh abs(sin) direction kinks). */
    private fun smoothWave(rad: Double): Float = (0.5 - 0.5 * kotlin.math.cos(rad)).toFloat()

    private fun drawSpinningCd(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val angle = loopAngleDeg(timeMs, 1)
        val tRad = loopRad(timeMs, 2)
        // Warm tungsten ambient backlight glow behind the deck & CD
        canvas.drawCircle(
            532f, 326f, 210f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    532f, 326f, 210f,
                    intArrayOf(Color.argb(120, 255, 122, 46), Color.argb(45, 255, 61, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Iridescent holographic laser CD peeking behind cassette deck
        val cdCx = 532f
        val cdCy = 326f
        val cdR = 104f
        canvas.save()
        canvas.rotate(angle, cdCx, cdCy)
        canvas.drawCircle(
            cdCx, cdCy, cdR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(
                    cdCx, cdCy,
                    intArrayOf(
                        Color.rgb(255, 94, 156),
                        Color.rgb(255, 224, 102),
                        Color.rgb(92, 225, 230),
                        Color.rgb(167, 139, 250),
                        Color.rgb(255, 122, 46),
                        Color.rgb(255, 94, 156),
                    ),
                    null,
                )
            },
        )
        // Laser groove rings
        for (gr in floatArrayOf(102f, 88f, 74f, 60f)) {
            canvas.drawCircle(cdCx, cdCy, gr, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Color.argb(65, 255, 255, 255) })
        }
        artwork?.let { art ->
            canvas.save()
            val clip = Path().apply { addCircle(cdCx, cdCy, cdR - 20f, Path.Direction.CW) }
            canvas.clipPath(clip)
            val src = coverRect(art.width, art.height, ((cdR - 20f) * 2).toInt(), ((cdR - 20f) * 2).toInt())
            canvas.drawBitmap(art, src, Rect((cdCx - cdR + 20f).toInt(), (cdCy - cdR + 20f).toInt(), (cdCx + cdR - 20f).toInt(), (cdCy + cdR - 20f).toInt()), Paint().apply { alpha = 185 })
            canvas.restore()
        }
        // Rotating white specular laser glint wedge
        canvas.drawArc(RectF(cdCx - cdR + 2f, cdCy - cdR + 2f, cdCx + cdR - 2f, cdCy + cdR - 2f), -35f, 34f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 255, 255, 255) })
        canvas.drawCircle(cdCx, cdCy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 17, 18) })
        canvas.drawCircle(cdCx, cdCy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.WHITE })
        canvas.drawCircle(cdCx, cdCy, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 8, 9) })
        canvas.restore()

        // Slight 3D-tilted retro acrylic cassette deck with extruded chassis edge
        val deck = RectF(46f, 260f, 540f, 496f)
        canvas.save()
        canvas.rotate(-2.2f, deck.centerX(), deck.centerY())
        // Extruded dark bronze-black chassis shadow slab
        for (layer in 4 downTo 1) {
            canvas.drawRoundRect(
                RectF(deck.left + layer * 2.5f, deck.top + layer * 3.5f, deck.right + layer * 2.5f, deck.bottom + layer * 3.5f),
                28f, 28f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22 - layer * 2, 16 - layer * 2, 16) },
            )
        }
        canvas.drawRoundRect(deck, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(deck.left, deck.top, deck.left, deck.bottom, Color.rgb(42, 34, 36), Color.rgb(22, 18, 20), Shader.TileMode.CLAMP)
        })
        canvas.drawRoundRect(deck, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.5f; color = Color.rgb(255, 138, 61) })
        // 4 Metallic corner screw rivets
        val screwP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(170, 155, 140) }
        for (sx in floatArrayOf(deck.left + 16f, deck.right - 16f)) {
            for (sy in floatArrayOf(deck.top + 16f, deck.bottom - 16f)) {
                canvas.drawCircle(sx, sy, 5.5f, screwP)
                canvas.drawLine(sx - 3.5f, sy - 2f, sx + 3.5f, sy + 2f, Paint().apply { color = Color.rgb(42, 34, 36); strokeWidth = 1.6f })
            }
        }
        // Cream vintage tape label sticker with orange stripe
        val label = RectF(deck.left + 26f, deck.top + 22f, deck.right - 26f, deck.top + 88f)
        canvas.drawRoundRect(label, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 232, 209) })
        canvas.drawRect(RectF(label.left, label.bottom - 12f, label.right, label.bottom - 6f), Paint().apply { color = Color.rgb(234, 88, 12) })
        canvas.drawText("SIDE A • C-90", label.left + 18f, label.top + 36f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(194, 65, 12); textSize = 22f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        drawEllipsized(canvas, "AVYRA HI-FI • ${title.uppercase()}", TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 25, 27); textSize = 20f; typeface = Typeface.DEFAULT_BOLD }, label.left + 215f, label.top + 36f, (label.width() - 230f).toInt())

        // Recessed glass tape window + brown magnetic tape spool strip
        val window = RectF(deck.left + 26f, label.bottom + 14f, deck.right - 26f, deck.bottom - 24f)
        canvas.drawRoundRect(window, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 9, 10) })
        canvas.drawRoundRect(window, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = Color.argb(60, 255, 180, 84) })
        val reel1X = window.left + 72f
        val reel2X = window.left + 196f
        val reelY = window.centerY()
        // Magnetic tape ribbon connecting both reels
        canvas.drawRect(RectF(reel1X, reelY + 26f, reel2X, reelY + 34f), Paint().apply { color = Color.rgb(118, 52, 24) })
        for (rx in floatArrayOf(reel1X, reel2X)) {
            // Outer wound magnetic tape ring
            canvas.drawCircle(rx, reelY, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 30, 16) })
            canvas.save()
            canvas.rotate(loopAngleDeg(timeMs, 1), rx, reelY)
            canvas.drawCircle(rx, reelY, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 34, 38) })
            canvas.drawCircle(rx, reelY, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.5f; color = Color.rgb(255, 180, 84) })
            // 6 sprocket teeth spokes
            val toothP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 210, 140); strokeWidth = 3.5f }
            for (k in 0 until 6) {
                val ta = Math.toRadians(k * 60.0)
                canvas.drawLine(rx + (kotlin.math.cos(ta) * 14f).toFloat(), reelY + (kotlin.math.sin(ta) * 14f).toFloat(), rx + (kotlin.math.cos(ta) * 30f).toFloat(), reelY + (kotlin.math.sin(ta) * 30f).toFloat(), toothP)
            }
            canvas.drawCircle(rx, reelY, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 122, 46) })
            canvas.restore()
        }
        val sec = (timeMs.coerceAtLeast(0L) / 1000L).toInt()
        canvas.drawText("▶ %d:%02d".format(sec / 60, sec % 60), window.right - 154f, window.top + 44f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 180, 84); textSize = 32f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        // 10-bar stereo LED VU meter
        for (b in 0 until 10) {
            val level = 3 + (smoothWave(tRad - b * 0.48) * 6.5f).toInt()
            val lit = b < level
            val c = when { b < 5 -> Color.rgb(52, 211, 153); b < 8 -> Color.rgb(251, 191, 36); else -> Color.rgb(239, 68, 68) }
            val bx = window.right - 166f + b * 15f
            canvas.drawRoundRect(RectF(bx, window.bottom - 38f, bx + 11f, window.bottom - 16f), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (lit) c else Color.argb(46, Color.red(c), Color.green(c), Color.blue(c)) })
        }
        canvas.restore()
    }

    private fun drawFloatingArtwork(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val art = artwork ?: return
        val phase = loopRad(timeMs, 1)
        val bob = kotlin.math.sin(phase).toFloat() * 9f
        val rotYDeg = kotlin.math.sin(phase).toFloat() * 7f
        val rotXDeg = 9f + kotlin.math.cos(phase).toFloat() * 1.5f
        val size = 232f
        val cx = STORY_VIDEO_WIDTH / 2f
        val cy = 316f + bob

        // Floating elliptical floor shadow shrinking as card rises
        val shadowScale = (1f - bob / 140f).coerceIn(0.75f, 1.15f)
        canvas.drawOval(
            RectF(cx - 122f * shadowScale, 488f, cx + 122f * shadowScale, 514f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(125, 0, 0, 0) },
        )

        val cam = Camera()
        val m3d = Matrix()
        cam.save()
        cam.setLocation(0f, 0f, -14f)
        cam.rotateX(rotXDeg)
        cam.rotateY(rotYDeg)
        cam.rotateZ(-4f)
        cam.getMatrix(m3d)
        cam.restore()
        m3d.preTranslate(-cx, -cy)
        m3d.postTranslate(cx, cy)

        canvas.save()
        canvas.concat(m3d)
        val rect = RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        // Real 3D extruded bevel/slab thickness behind the cover face
        for (layer in 6 downTo 1) {
            val ox = layer * 3.5f
            val oy = layer * 4f
            val shade = 52 - layer * 5
            canvas.drawRoundRect(
                RectF(rect.left + ox, rect.top + oy, rect.right + ox, rect.bottom + oy),
                32f, 32f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(shade + 18, shade + 10, shade) },
            )
        }
        val clip = Path().apply { addRoundRect(rect, 32f, 32f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(art, coverRect(art.width, art.height, size.toInt(), size.toInt()), rect, null)
        // Diagonal specular glass sheen gliding across the 3D surface
        val sheenShift = (kotlin.math.sin(phase).toFloat() * 95f)
        val sheen = Paint().apply {
            shader = LinearGradient(
                rect.left + sheenShift, rect.top, rect.right + sheenShift, rect.bottom,
                intArrayOf(Color.TRANSPARENT, Color.argb(95, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0.32f, 0.50f, 0.68f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(rect, sheen)
        canvas.restore()
        // Tepi cahaya emas yang berdenyut pelan, ikut miring bersama kartu
        val rimAlpha = (110 + 40 * kotlin.math.sin(phase)).toInt()
        canvas.drawRoundRect(
            rect, 32f, 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.argb(rimAlpha, 212, 175, 55) },
        )
        canvas.save()
        canvas.restore()
        canvas.drawRoundRect(rect, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.rgb(232, 198, 120) })
        canvas.restore()
    }

    private fun drawCyberOrbitOverlay(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val cx = STORY_VIDEO_WIDTH / 2f
        val cy = 342f
        val tRad = loopRad(timeMs, 2)
        val angle = loopAngleDeg(timeMs, 1)
        // Perspective cyber horizon floor grid
        val horizonY = 920f
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 0, 229, 255); strokeWidth = 1.6f }
        for (i in -6..6) {
            canvas.drawLine(cx + i * 32f, horizonY, cx + i * 160f, STORY_VIDEO_HEIGHT.toFloat(), gridP)
        }
        for (r in 0..5) {
            val fy = horizonY + (r * r * 14f)
            canvas.drawLine(0f, fy, STORY_VIDEO_WIDTH.toFloat(), fy, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26 + r * 8, 0, 229, 255); strokeWidth = 1.5f })
        }
        // Soft radial cyan/magenta nebula halo
        canvas.drawCircle(
            cx, cy, 310f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, 310f,
                    intArrayOf(Color.argb(72, 0, 229, 255), Color.argb(38, 217, 70, 239), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Rotating live Radar Sweep cone
        canvas.save()
        canvas.rotate(angle, cx, cy)
        canvas.drawCircle(
            cx, cy, 200f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(
                    cx, cy,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(95, 0, 229, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.72f, 0.96f, 1f),
                )
            },
        )
        canvas.restore()
        // 36 precision degree ticks + 3 counter-rotating segmented orbital rings
        for (t in 0 until 36) {
            val a = Math.toRadians((t * 10f).toDouble())
            val rIn = 148f
            val rOut = if (t % 3 == 0) 168f else 158f
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (t % 3 == 0) Color.rgb(0, 229, 255) else Color.argb(90, 0, 229, 255)
                strokeWidth = if (t % 3 == 0) 3.5f else 1.8f
            }
            canvas.drawLine(cx + (kotlin.math.cos(a) * rIn).toFloat(), cy + (kotlin.math.sin(a) * rIn).toFloat(), cx + (kotlin.math.cos(a) * rOut).toFloat(), cy + (kotlin.math.sin(a) * rOut).toFloat(), tp)
        }
        val cyan = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5.5f; color = Color.rgb(0, 229, 255) }
        val mag = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.8f; color = Color.rgb(217, 70, 239) }
        val dimRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = Color.argb(65, 255, 255, 255) }
        canvas.drawCircle(cx, cy, 122f, dimRing)
        canvas.drawArc(RectF(cx - 140f, cy - 140f, cx + 140f, cy + 140f), angle, 125f, false, cyan)
        canvas.drawArc(RectF(cx - 140f, cy - 140f, cx + 140f, cy + 140f), angle + 195f, 70f, false, cyan)
        canvas.drawArc(RectF(cx - 174f, cy - 174f, cx + 174f, cy + 174f), -angle, 110f, false, mag)
        // 2 orbiting satellite nodes with glow halos
        val rad1 = Math.toRadians(angle.toDouble())
        val s1x = cx + (kotlin.math.cos(rad1) * 140f).toFloat()
        val s1y = cy + (kotlin.math.sin(rad1) * 140f).toFloat()
        canvas.drawCircle(s1x, s1y, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 0, 229, 255) })
        canvas.drawCircle(s1x, s1y, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val rad2 = Math.toRadians((-angle).toDouble())
        val s2x = cx + (kotlin.math.cos(rad2) * 174f).toFloat()
        val s2y = cy + (kotlin.math.sin(rad2) * 174f).toFloat()
        canvas.drawCircle(s2x, s2y, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 217, 70, 239) })
        canvas.drawCircle(s2x, s2y, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 114, 182) })
        // Chamfered octagon artwork core
        artwork?.let { art ->
            val rect = RectF(cx - 88f, cy - 88f, cx + 88f, cy + 88f)
            val cut = 26f
            val hex = Path().apply {
                moveTo(rect.left + cut, rect.top)
                lineTo(rect.right - cut, rect.top)
                lineTo(rect.right, rect.top + cut)
                lineTo(rect.right, rect.bottom - cut)
                lineTo(rect.right - cut, rect.bottom)
                lineTo(rect.left + cut, rect.bottom)
                lineTo(rect.left, rect.bottom - cut)
                lineTo(rect.left, rect.top + cut)
                close()
            }
            canvas.save()
            canvas.clipPath(hex)
            canvas.drawBitmap(art, coverRect(art.width, art.height, 176, 176), rect, null)
            canvas.restore()
            canvas.drawPath(hex, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.rgb(0, 229, 255) })
        }
        // Subtle equalizer spikes beneath radar
        for (b in 0 until 13) {
            val h = 10f + 19f * smoothWave(tRad - kotlin.math.abs(b - 6) * 0.55)
            val bx = cx - 6 * 14f + b * 14f
            canvas.drawRoundRect(
                RectF(bx - 3f, 540f - h / 2f, bx + 3f, 540f + h / 2f),
                3f, 3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (b % 2 == 0) Color.rgb(0, 229, 255) else Color.rgb(217, 70, 239) },
            )
        }
        // Sharp corner tactical HUD brackets + telemetry chips
        val m = 28f
        val bl = 46f
        val hc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 229, 255); strokeWidth = 5f }
        canvas.drawLine(m, m, m + bl, m, hc); canvas.drawLine(m, m, m, m + bl, hc)
        canvas.drawLine(STORY_VIDEO_WIDTH - m, m, STORY_VIDEO_WIDTH - m - bl, m, hc); canvas.drawLine(STORY_VIDEO_WIDTH - m, m, STORY_VIDEO_WIDTH - m, m + bl, hc)
        canvas.drawLine(m, STORY_VIDEO_HEIGHT - m, m + bl, STORY_VIDEO_HEIGHT - m, hc); canvas.drawLine(m, STORY_VIDEO_HEIGHT - m, m, STORY_VIDEO_HEIGHT - m - bl, hc)
        canvas.drawLine(STORY_VIDEO_WIDTH - m, STORY_VIDEO_HEIGHT - m, STORY_VIDEO_WIDTH - m - bl, STORY_VIDEO_HEIGHT - m, hc); canvas.drawLine(STORY_VIDEO_WIDTH - m, STORY_VIDEO_HEIGHT - m, STORY_VIDEO_WIDTH - m, STORY_VIDEO_HEIGHT - m - bl, hc)
        canvas.drawText("● SYNC 99.8%", 50f, 198f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 229, 255); textSize = 20f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        canvas.drawText("48kHz • BPM 128", STORY_VIDEO_WIDTH - 238f, 198f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 121, 249); textSize = 20f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
    }

    private fun drawRainOverlay(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val t = loopT(timeMs).toFloat()
        val cyc = loopCycles()
        // Rich soft radial Tokyo night street bokeh behind wet window glass
        val bokehSpecs = arrayOf(
            floatArrayOf(110f, 290f, 210f, 251f, 146f, 60f, 92f),
            floatArrayOf(615f, 410f, 240f, 56f, 189f, 248f, 96f),
            floatArrayOf(480f, 990f, 230f, 244f, 114f, 182f, 84f),
            floatArrayOf(165f, 1080f, 165f, 52f, 211f, 153f, 64f),
            floatArrayOf(355f, 220f, 130f, 251f, 191f, 36f, 58f),
        )
        for (bk in bokehSpecs) {
            val bx = bk[0]; val by = bk[1]; val br = bk[2]
            val r = bk[3].toInt(); val g = bk[4].toInt(); val b = bk[5].toInt(); val a = bk[6].toInt()
            canvas.drawCircle(
                bx, by, br,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        bx, by, br,
                        intArrayOf(Color.argb(a, r, g, b), Color.argb(a / 3, r, g, b), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }
        // Subtle window condensation tint veil
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), Paint().apply { color = Color.argb(38, 12, 22, 42) })
        // Layer 1: calm distant fine mist drizzle
        val farRain = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f; color = Color.argb(52, 186, 230, 253) }
        for (i in 0 until 32) {
            val sx = (kotlin.math.sin((i + 3) * 17.31) * 43758.5453)
            val fx = (sx - kotlin.math.floor(sx)).toFloat() * STORY_VIDEO_WIDTH
            val sy = (kotlin.math.sin((i + 11) * 31.17) * 24634.6345)
            val fy = (((sy - kotlin.math.floor(sy)).toFloat() + t * cyc) % 1f) * STORY_VIDEO_HEIGHT
            canvas.drawLine(fx, fy, fx - 6f, fy + 30f, farRain)
        }
        // Layer 2: soft foreground diagonal rain streaks
        val nearRain = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.6f; color = Color.argb(96, 224, 242, 254) }
        for (i in 0 until 24) {
            val sx = (kotlin.math.sin((i + 21) * 23.71) * 19381.1234)
            val fx = (sx - kotlin.math.floor(sx)).toFloat() * STORY_VIDEO_WIDTH
            val sy = (kotlin.math.sin((i + 5) * 47.17) * 34634.6345)
            val fy = (((sy - kotlin.math.floor(sy)).toFloat() + t * (cyc * 2)) % 1f) * STORY_VIDEO_HEIGHT
            canvas.drawLine(fx, fy, fx - 12f, fy + 58f, nearRain)
        }
        // Realistic clinging glass droplets (stay gently on glass with micro-drift & shimmer)
        val dropRad = loopRad(timeMs, 1)
        for (d in 0 until 18) {
            val sx = (kotlin.math.sin((d + 9) * 37.9) * 12345.67)
            val dx = (sx - kotlin.math.floor(sx)).toFloat() * (STORY_VIDEO_WIDTH - 60f) + 30f
            val baseYFrac = (kotlin.math.sin((d + 2) * 61.3) * 9876.54)
            val baseY = (baseYFrac - kotlin.math.floor(baseYFrac)).toFloat() * (STORY_VIDEO_HEIGHT - 80f) + 40f
            val dy = baseY + smoothWave(dropRad + d * 0.9) * (6f + (d % 4) * 4f)
            val dr = 4f + (d % 4) * 2.4f
            val glintAlpha = (155 + (80 * smoothWave(dropRad * 2.0 + d * 1.1))).toInt()
            if (d % 4 == 0) {
                canvas.drawLine(dx, (dy - 54f).coerceAtLeast(0f), dx, dy, Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.0f; color = Color.argb(42, 224, 242, 254) })
            }
            canvas.drawCircle(dx, dy, dr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(58, 200, 232, 255) })
            canvas.drawCircle(dx, dy, dr, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f; color = Color.argb(120, 255, 255, 255) })
            canvas.drawCircle(dx - dr * 0.32f, dy - dr * 0.32f, dr * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(glintAlpha, 255, 255, 255) })
        }
        canvas.drawText("19°C • TOKYO", 48f, 208f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(224, 242, 254); textSize = 23f; typeface = Typeface.DEFAULT_BOLD })
        canvas.drawText("23:47", STORY_VIDEO_WIDTH - 134f, 206f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
    }

    private fun drawGlassLyricPanel(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val panel = RectF(36f, 300f, STORY_VIDEO_WIDTH - 36f, 1020f)
        // Translucent frosted glass slab with subtle diagonal light refraction
        canvas.drawRoundRect(
            panel, 36f, 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    panel.left, panel.top, panel.right, panel.bottom,
                    intArrayOf(Color.argb(122, 255, 255, 255), Color.argb(76, 16, 28, 48), Color.argb(122, 12, 22, 42)),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRoundRect(
            panel, 36f, 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                shader = LinearGradient(panel.left, panel.top, panel.right, panel.bottom, Color.argb(190, 255, 255, 255), Color.argb(70, 125, 211, 252), Shader.TileMode.CLAMP)
            },
        )
        // Pantulan cahaya tipis di tepi atas kaca
        canvas.drawRoundRect(
            RectF(panel.left + 24f, panel.top + 2f, panel.right - 24f, panel.top + 10f), 4f, 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) },
        )
        canvas.drawText("RAIN & GLASS • NIGHT", panel.left + 32f, panel.top + 46f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(186, 230, 253); textSize = 20f; typeface = Typeface.DEFAULT_BOLD })
        canvas.drawLine(panel.left + 32f, panel.top + 66f, panel.right - 32f, panel.top + 66f, Paint().apply { color = Color.argb(55, 255, 255, 255); strokeWidth = 1.6f })
        drawLyrics(
            canvas,
            timeMs,
            boxLeft = panel.left + 26f,
            boxRight = panel.right - 26f,
            boxTop = panel.top + 86f,
            boxBottom = panel.bottom - 30f,
            anchorTop = panel.centerY() - 28f,
        )
    }

    private fun drawMultiAppKinetic(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val activeIdx = activeLineIndex(timeMs)
        val prev = lines.getOrNull(activeIdx - 1)?.entry?.text.orEmpty()
        val line = lines.getOrNull(activeIdx)?.entry?.text ?: title
        val next = lines.getOrNull(activeIdx + 1)?.entry?.text.orEmpty()
        val tRad = loopRad(timeMs, 1)
        val floatA = kotlin.math.sin(tRad).toFloat() * 6f
        val floatB = kotlin.math.cos(tRad).toFloat() * 4.5f

        // Ambient emerald/sky glow behind the 3D window stack
        canvas.drawCircle(120f, 360f, 240f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(120f, 360f, 240f, intArrayOf(Color.argb(72, 56, 189, 248), Color.TRANSPARENT), null, Shader.TileMode.CLAMP) })
        canvas.drawCircle(600f, 900f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(600f, 900f, 260f, intArrayOf(Color.argb(66, 52, 211, 153), Color.TRANSPARENT), null, Shader.TileMode.CLAMP) })

        // Layer 0: Top Dynamic Island Pill
        val island = RectF(STORY_VIDEO_WIDTH / 2f - 175f + floatB, 178f, STORY_VIDEO_WIDTH / 2f + 175f + floatB, 234f)
        canvas.drawRoundRect(island, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 6, 8, 12) })
        canvas.drawRoundRect(island, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.argb(85, 255, 255, 255) })
        artwork?.let { art ->
            canvas.save()
            val c = Path().apply { addCircle(island.left + 28f, island.centerY(), 18f, Path.Direction.CW) }
            canvas.clipPath(c)
            canvas.drawBitmap(art, coverRect(art.width, art.height, 36, 36), Rect((island.left + 10f).toInt(), (island.centerY() - 18f).toInt(), (island.left + 46f).toInt(), (island.centerY() + 18f).toInt()), null)
            canvas.restore()
        }
        drawEllipsized(canvas, title, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD }, island.left + 58f, island.centerY() + 8f, (island.width() - 110f).toInt())
        canvas.drawCircle(island.right - 26f, island.centerY(), 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 211, 153) })

        // Layer 1: Back-Left 3D Angled Desktop Player Window
        canvas.save()
        canvas.rotate(-5.2f, STORY_VIDEO_WIDTH / 2f, 440f)
        val backWin = RectF(46f, 304f - floatA, STORY_VIDEO_WIDTH - 118f, 524f - floatA)
        canvas.drawRoundRect(RectF(backWin.left + 10f, backWin.top + 14f, backWin.right + 10f, backWin.bottom + 14f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
        canvas.drawRoundRect(backWin, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(232, 23, 37, 84) })
        canvas.drawRoundRect(backWin, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.argb(165, 96, 165, 250) })
        canvas.drawCircle(backWin.left + 26f, backWin.top + 28f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 95, 86) })
        canvas.drawCircle(backWin.left + 48f, backWin.top + 28f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 189, 46) })
        canvas.drawCircle(backWin.left + 70f, backWin.top + 28f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(39, 201, 63) })
        canvas.drawText("Avyra Desktop • Player", backWin.left + 94f, backWin.top + 36f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(191, 219, 254); textSize = 20f; typeface = Typeface.DEFAULT_BOLD })
        val pTrack = RectF(backWin.left + 26f, backWin.top + 88f, backWin.right - 26f, backWin.top + 96f)
        canvas.drawRoundRect(pTrack, 4f, 4f, Paint().apply { color = Color.argb(65, 255, 255, 255) })
        canvas.drawRoundRect(RectF(pTrack.left, pTrack.top, pTrack.left + pTrack.width() * 0.62f, pTrack.bottom), 4f, 4f, Paint().apply { color = Color.rgb(96, 165, 250) })
        if (prev.isNotBlank()) {
            drawEllipsized(canvas, "Prev · $prev", TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 219, 234, 254); textSize = 22f }, backWin.left + 26f, backWin.top + 142f, (backWin.width() - 52f).toInt())
        }
        canvas.restore()

        // Layer 2: Hero Foreground 3D Glass Lyrics Card with iridescent gradient border
        val hero = RectF(42f, 476f + floatA, STORY_VIDEO_WIDTH - 42f, 842f + floatA)
        val cam = Camera()
        val m3d = Matrix()
        cam.save()
        cam.setLocation(0f, 0f, -16f)
        cam.rotateY(kotlin.math.sin(tRad).toFloat() * 2.8f)
        cam.rotateX(4f)
        cam.getMatrix(m3d)
        cam.restore()
        m3d.preTranslate(-hero.centerX(), -hero.centerY())
        m3d.postTranslate(hero.centerX(), hero.centerY())
        canvas.save()
        canvas.concat(m3d)
        // Shadow slab behind hero card
        canvas.drawRoundRect(RectF(hero.left + 8f, hero.top + 16f, hero.right + 8f, hero.bottom + 16f), 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 0, 0, 0) })
        canvas.drawRoundRect(hero, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(246, 11, 17, 27) })
        canvas.drawRoundRect(
            hero, 34f, 34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                shader = LinearGradient(hero.left, hero.top, hero.right, hero.bottom, intArrayOf(Color.rgb(52, 211, 153), Color.rgb(56, 189, 248), Color.rgb(167, 139, 250)), null, Shader.TileMode.CLAMP)
            },
        )
        canvas.drawText("STAGE • LIVE LYRICS", hero.left + 32f, hero.top + 52f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 211, 153); textSize = 20f; typeface = Typeface.DEFAULT_BOLD })
        val sec = (timeMs.coerceAtLeast(0L) / 1000L).toInt()
        canvas.drawText("%d:%02d".format(sec / 60, sec % 60), hero.right - 98f, hero.top + 52f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 255, 255); textSize = 20f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        val heroClip = Path().apply { addRoundRect(hero, 34f, 34f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(heroClip)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 48f; typeface = Typeface.DEFAULT_BOLD }
        val layout = fitStoryLayout(line, tp, hero.width() - 64f, 46f, 26f, 4, Layout.Alignment.ALIGN_NORMAL)
        val contentTop = hero.top + 80f
        val contentH = (hero.bottom - 32f) - contentTop
        canvas.translate(hero.left + 32f, contentTop + ((contentH - layout.height) / 2f).coerceAtLeast(0f))
        layout.draw(canvas)
        canvas.restore()
        canvas.restore()

        // Layer 3: Lower tilted Chat/Notification Next-Line Bubble
        if (next.isNotBlank()) {
            canvas.save()
            canvas.rotate(2.8f, STORY_VIDEO_WIDTH / 2f, 940f)
            val pill = RectF(64f, 892f - floatB * 0.7f, STORY_VIDEO_WIDTH - 48f, 990f - floatB * 0.7f)
            canvas.drawRoundRect(RectF(pill.left + 6f, pill.top + 10f, pill.right + 6f, pill.bottom + 10f), 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0) })
            canvas.drawRoundRect(pill, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(236, 59, 7, 100) })
            canvas.drawRoundRect(pill, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.8f; color = Color.argb(190, 232, 121, 249) })
            drawEllipsized(canvas, "✦ Selanjutnya · $next", TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = Typeface.DEFAULT_BOLD }, pill.left + 28f, pill.centerY() + 10f, (pill.width() - 56f).toInt())
            canvas.restore()
        }
    }

    private fun drawCodeStyle(
        canvas: Canvas,
        timeMs: Long,
    ) {
        canvas.drawColor(Color.rgb(9, 13, 20))
        // Subtle green/cyan radial IDE glow behind the window
        canvas.drawCircle(
            STORY_VIDEO_WIDTH / 2f, 600f, 380f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    STORY_VIDEO_WIDTH / 2f, 600f, 380f,
                    intArrayOf(Color.argb(46, 52, 211, 153), Color.argb(26, 56, 189, 248), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Subtle perspective dot-grid matrix background
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 148, 163, 184) }
        for (gx in 36 until STORY_VIDEO_WIDTH step 44) {
            for (gy in 180 until STORY_VIDEO_HEIGHT - 120 step 44) {
                canvas.drawCircle(gx.toFloat(), gy.toFloat(), 1.6f, dotP)
            }
        }
        val win = RectF(34f, 210f, STORY_VIDEO_WIDTH - 34f, 1020f)
        // Drop shadow behind IDE frame
        canvas.drawRoundRect(RectF(win.left + 8f, win.top + 16f, win.right + 8f, win.bottom + 16f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 0, 0, 0) })
        canvas.drawRoundRect(win, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 27, 34) })
        canvas.drawRoundRect(win, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.rgb(48, 54, 61) })
        // macOS chrome + multi-tab bar
        canvas.drawRoundRect(RectF(win.left, win.top, win.right, win.top + 74f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 17, 23) })
        canvas.drawRect(RectF(win.left, win.top + 38f, win.right, win.top + 74f), Paint().apply { color = Color.rgb(13, 17, 23) })
        canvas.drawCircle(win.left + 34f, win.top + 37f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 95, 86) })
        canvas.drawCircle(win.left + 66f, win.top + 37f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 189, 46) })
        canvas.drawCircle(win.left + 98f, win.top + 37f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(39, 201, 63) })
        // Active tab pill
        val tab1 = RectF(win.left + 132f, win.top + 14f, win.left + 292f, win.top + 74f)
        canvas.drawRoundRect(tab1, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 27, 34) })
        canvas.drawRect(RectF(tab1.left + 10f, tab1.top, tab1.right - 10f, tab1.top + 4f), Paint().apply { color = Color.rgb(56, 189, 248) })
        canvas.drawText("lyrics.kt", tab1.left + 28f, win.top + 50f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 237, 243); textSize = 21f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        canvas.drawText("beat.ts", win.left + 318f, win.top + 50f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(125, 133, 144); textSize = 20f; typeface = Typeface.MONOSPACE })

        val activeIdx = activeLineIndex(timeMs)
        val active = lines.getOrNull(activeIdx)
        val prevText = lines.getOrNull(activeIdx - 1)?.entry?.text.orEmpty()
        val nextText = lines.getOrNull(activeIdx + 1)?.entry?.text.orEmpty()
        val text = active?.entry?.text ?: title
        val lineStart = active?.entry?.time ?: startMs
        val nextStart = lines.getOrNull(activeIdx + 1)?.entry?.time ?: (lineStart + 4_000L)
        val p = ((timeMs - lineStart).toFloat() / ((nextStart - lineStart).coerceAtLeast(1_200L) * 0.72f)).coerceIn(0f, 1f)
        val chars = (text.length * p).roundToInt().coerceIn(0, text.length)
        val cursor = if (((timeMs / 360L) % 2L) == 0L) "▋" else " "

        val gutter = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(88, 96, 105); textSize = 22f; typeface = Typeface.MONOSPACE }
        val purple = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(210, 168, 255); textSize = 22f; typeface = Typeface.MONOSPACE }
        val muted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(139, 148, 158); textSize = 21f; typeface = Typeface.MONOSPACE }
        val blue = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(121, 192, 255); textSize = 22f; typeface = Typeface.MONOSPACE }
        val amber = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(242, 204, 96); textSize = 21f; typeface = Typeface.MONOSPACE }
        val green = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(126, 231, 135); textSize = 36f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

        canvas.drawText("01", win.left + 22f, win.top + 132f, gutter)
        canvas.drawText("import { vocal } from 'avyra'", win.left + 72f, win.top + 132f, purple)
        canvas.drawText("02", win.left + 22f, win.top + 176f, gutter)
        drawEllipsized(canvas, "// $title — $artist", muted, win.left + 72f, win.top + 176f, (win.width() - 98f).toInt())
        canvas.drawText("03", win.left + 22f, win.top + 220f, gutter)
        canvas.drawText("const bpm = 128; // Hi-Res", win.left + 72f, win.top + 220f, blue)
        if (prevText.isNotBlank()) {
            canvas.drawText("04", win.left + 22f, win.top + 264f, gutter)
            drawEllipsized(canvas, "// prev: $prevText", muted, win.left + 72f, win.top + 264f, (win.width() - 98f).toInt())
        }
        // Highlighted active vocal execution block
        val hl = RectF(win.left + 16f, win.top + 300f, win.right - 16f, win.top + 608f)
        canvas.drawRoundRect(hl, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(58, 31, 111, 235) })
        canvas.drawRoundRect(hl, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f; color = Color.argb(145, 56, 189, 248) })
        canvas.drawRect(RectF(hl.left, hl.top + 14f, hl.left + 6f, hl.bottom - 14f), Paint().apply { color = Color.rgb(56, 189, 248) })
        canvas.drawText("05", win.left + 28f, hl.top + 48f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(121, 192, 255); textSize = 22f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        val snippet = "vocal.sing(\n  \"${text.take(chars)}$cursor\"\n);"
        canvas.save()
        canvas.clipRect(hl.left + 58f, hl.top + 16f, hl.right - 18f, hl.bottom - 16f)
        val layout = fitStoryLayout(snippet, green, hl.width() - 78f, 32f, 20f, 6, Layout.Alignment.ALIGN_NORMAL)
        canvas.translate(hl.left + 60f, hl.top + ((hl.height() - layout.height) / 2f).coerceAtLeast(18f))
        layout.draw(canvas)
        canvas.restore()
        if (nextText.isNotBlank()) {
            canvas.drawText("06", win.left + 22f, win.top + 668f, gutter)
            drawEllipsized(canvas, "// next → \"$nextText\"", amber, win.left + 72f, win.top + 668f, (win.width() - 98f).toInt())
        }
        // VS Code blue status bar
        val sb = RectF(win.left, win.bottom - 52f, win.right, win.bottom)
        canvas.drawRoundRect(sb, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(31, 111, 235) })
        canvas.drawRect(RectF(sb.left, sb.top, sb.right, sb.top + 26f), Paint().apply { color = Color.rgb(31, 111, 235) })
        canvas.drawText("⎇ main*  ● LIVE SYNC", sb.left + 24f, sb.centerY() + 8f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        canvas.drawText("UTF-8  Kotlin  24fps", sb.right - 252f, sb.centerY() + 8f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255); textSize = 19f; typeface = Typeface.MONOSPACE })
        drawHeader(canvas)
        drawProgress(canvas, timeMs)
    }

    private fun drawGoogleLyricsStyle(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), Color.rgb(124, 58, 237), Color.rgb(30, 27, 75), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), bg)
        // Soft aurora bokeh orbs
        canvas.drawCircle(600f, 230f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(600f, 230f, 260f, intArrayOf(Color.argb(95, 236, 72, 153), Color.TRANSPARENT), null, Shader.TileMode.CLAMP) })
        canvas.drawCircle(110f, 1020f, 240f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(110f, 1020f, 240f, intArrayOf(Color.argb(80, 56, 189, 248), Color.TRANSPARENT), null, Shader.TileMode.CLAMP) })
        // Elevated Google Search Bar Pill with 4-color G emblem
        val search = RectF(42f, 52f, STORY_VIDEO_WIDTH - 42f, 134f)
        canvas.drawRoundRect(RectF(search.left, search.top + 8f, search.right, search.bottom + 8f), 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 0, 0, 0) })
        canvas.drawRoundRect(search, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        // 4-color circular G mark
        val gx = search.left + 44f
        val gy = search.centerY()
        val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9f }
        val gRect = RectF(gx - 18f, gy - 18f, gx + 18f, gy + 18f)
        gPaint.color = Color.rgb(234, 67, 53); canvas.drawArc(gRect, 200f, 110f, false, gPaint)
        gPaint.color = Color.rgb(251, 188, 5); canvas.drawArc(gRect, 120f, 80f, false, gPaint)
        gPaint.color = Color.rgb(52, 168, 83); canvas.drawArc(gRect, 35f, 85f, false, gPaint)
        gPaint.color = Color.rgb(66, 133, 244); canvas.drawArc(gRect, -25f, 60f, false, gPaint)
        canvas.drawLine(gx, gy, gx + 20f, gy, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 133, 244); strokeWidth = 8f })
        drawEllipsized(canvas, "$title lyrics", TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 33, 36); textSize = 29f; typeface = Typeface.DEFAULT_BOLD }, search.left + 86f, search.centerY() + 10f, (search.width() - 175f).toInt())
        canvas.drawCircle(search.right - 44f, gy, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 133, 244) })
        canvas.drawCircle(search.right - 78f, gy, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 168, 83) })
        // Material You Tab Strip (Semua / Lirik active / Video / Audio)
        val tabY = 184f
        canvas.drawText("Semua", 58f, tabY, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 255, 255, 255); textSize = 23f })
        canvas.drawText("Lirik", 164f, tabY, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; typeface = Typeface.DEFAULT_BOLD })
        canvas.drawRoundRect(RectF(158f, tabY + 10f, 224f, tabY + 16f), 4f, 4f, Paint().apply { color = Color.WHITE })
        canvas.drawText("Video", 262f, tabY, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 255, 255, 255); textSize = 23f })
        canvas.drawText("Audio", 358f, tabY, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 255, 255, 255); textSize = 23f })
        // Elevated frosted purple Material You lyrics card
        val card = RectF(34f, 222f, STORY_VIDEO_WIDTH - 34f, STORY_VIDEO_HEIGHT - 160f)
        canvas.drawRoundRect(card, 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(card.left, card.top, card.right, card.bottom, Color.argb(82, 255, 255, 255), Color.argb(26, 255, 255, 255), Shader.TileMode.CLAMP)
        })
        canvas.drawRoundRect(card, 38f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.argb(105, 255, 255, 255) })
        // Song mini header inside card
        artwork?.let { art ->
            val tRect = RectF(card.left + 32f, card.top + 32f, card.left + 114f, card.top + 114f)
            canvas.save()
            val clip = Path().apply { addRoundRect(tRect, 20f, 20f, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(art, coverRect(art.width, art.height, 82, 82), tRect, null)
            canvas.restore()
            canvas.drawRoundRect(tRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.argb(120, 255, 255, 255) })
        }
        val textX = if (artwork != null) card.left + 136f else card.left + 36f
        drawEllipsized(canvas, title, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 32f; typeface = Typeface.DEFAULT_BOLD }, textX, card.top + 68f, (card.right - textX - 32f).toInt())
        drawEllipsized(canvas, "Lagu oleh $artist", TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255); textSize = 23f }, textX, card.top + 102f, (card.right - textX - 32f).toInt())
        // Subtle divider + source pill footer
        canvas.drawLine(card.left + 32f, card.top + 142f, card.right - 32f, card.top + 142f, Paint().apply { color = Color.argb(55, 255, 255, 255); strokeWidth = 2f })
        canvas.drawText("Sumber: Avyra Lyrics", card.left + 32f, card.bottom - 26f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 255, 255, 255); textSize = 20f })
        drawLyrics(
            canvas,
            timeMs,
            boxLeft = card.left + 26f,
            boxRight = card.right - 26f,
            boxTop = card.top + 158f,
            boxBottom = card.bottom - 62f,
            anchorTop = card.top + 430f,
        )
        drawProgress(canvas, timeMs)
    }

    private fun drawGoogleTranslateStyle(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, STORY_VIDEO_HEIGHT.toFloat(), Color.rgb(10, 37, 88), Color.rgb(5, 8, 20), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), bg)
        canvas.drawCircle(160f, 320f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 59, 130, 246) })
        val activeIdx = activeLineIndex(timeMs)
        val active = lines.getOrNull(activeIdx)?.entry
        val original = active?.text ?: title
        val translated = active?.translatedText?.takeIf { it.isNotBlank() } ?: lines.getOrNull(activeIdx + 1)?.entry?.text ?: artist
        val phase = loopRad(timeMs, 1)
        val rotYDeg = -12f + kotlin.math.sin(phase).toFloat() * 2.5f
        val cx = STORY_VIDEO_WIDTH / 2f
        val cy = 620f

        val cam = Camera()
        val m3d = Matrix()
        cam.save()
        cam.setLocation(0f, 0f, -15f)
        cam.rotateX(9f)
        cam.rotateY(rotYDeg)
        cam.getMatrix(m3d)
        cam.restore()
        m3d.preTranslate(-cx, -cy)
        m3d.postTranslate(cx, cy)

        canvas.save()
        canvas.concat(m3d)
        // Top White 3D Extruded Source Slab
        val topCard = RectF(52f, 316f, STORY_VIDEO_WIDTH - 52f, 578f)
        for (layer in 6 downTo 1) {
            canvas.drawRoundRect(
                RectF(topCard.left + layer * 3.5f, topCard.top + layer * 4f, topCard.right + layer * 3.5f, topCard.bottom + layer * 4f),
                32f, 32f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(190 - layer * 10, 205 - layer * 10, 228 - layer * 8) },
            )
        }
        val topClip = Path().apply { addRoundRect(topCard, 32f, 32f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(topClip)
        canvas.drawRect(topCard, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRect(RectF(topCard.left, topCard.top, topCard.right, topCard.top + 66f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 115, 232) })
        canvas.drawText("DETEKSI ASLI", topCard.left + 32f, topCard.top + 43f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f; typeface = Typeface.DEFAULT_BOLD })
        val op = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 40f; typeface = Typeface.DEFAULT_BOLD }
        val l1 = fitStoryLayout(original, op, topCard.width() - 64f, 40f, 24f, 3, Layout.Alignment.ALIGN_NORMAL)
        val topBodyTop = topCard.top + 78f
        val topBodyH = (topCard.bottom - 20f) - topBodyTop
        canvas.translate(topCard.left + 32f, topBodyTop + ((topBodyH - l1.height) / 2f).coerceAtLeast(0f))
        l1.draw(canvas)
        canvas.restore()

        // Bottom Blue 3D Extruded Translation Slab
        val botCard = RectF(52f, 650f, STORY_VIDEO_WIDTH - 52f, 912f)
        for (layer in 6 downTo 1) {
            canvas.drawRoundRect(
                RectF(botCard.left + layer * 3.5f, botCard.top + layer * 4f, botCard.right + layer * 3.5f, botCard.bottom + layer * 4f),
                32f, 32f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(12, 24, 62) },
            )
        }
        val botClip = Path().apply { addRoundRect(botCard, 32f, 32f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(botClip)
        canvas.drawRect(botCard, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
        canvas.drawText("INDONESIA • ARTI", botCard.left + 32f, botCard.top + 50f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(147, 197, 253); textSize = 23f; typeface = Typeface.DEFAULT_BOLD })
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 38f; typeface = Typeface.DEFAULT_BOLD }
        val l2 = fitStoryLayout(translated, tp, botCard.width() - 64f, 38f, 23f, 3, Layout.Alignment.ALIGN_NORMAL)
        val botBodyTop = botCard.top + 74f
        val botBodyH = (botCard.bottom - 20f) - botBodyTop
        canvas.translate(botCard.left + 32f, botBodyTop + ((botBodyH - l2.height) / 2f).coerceAtLeast(0f))
        l2.draw(canvas)
        canvas.restore()
        canvas.drawRoundRect(botCard, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(147, 197, 253) })

        // Elevated Glowing Swap Pill centered in gap (578..650 -> center 614)
        canvas.drawCircle(cx + 4f, 618f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 0, 0, 0) })
        canvas.drawCircle(cx, 614f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 115, 232) })
        canvas.drawCircle(cx, 614f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.WHITE })
        canvas.drawText("⇅", cx, 626f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER })
        canvas.restore()
        drawHeader(canvas)
        drawProgress(canvas, timeMs)
    }

    private fun drawBratStyle(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val beatRaw = smoothWave(loopRad(timeMs, 2))
        val beat = beatRaw * beatRaw
        canvas.drawColor(Color.rgb(138, 206, 0))
        // Subtle authentic halftone / club grain texture grid
        val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 0, 0, 0) }
        for (gx in 18 until STORY_VIDEO_WIDTH step 28) {
            for (gy in 18 until STORY_VIDEO_HEIGHT step 28) {
                canvas.drawCircle(gx.toFloat(), gy.toFloat(), 1.8f, grain)
            }
        }
        // Bass-beat pulsing radial strobe glow + dark edge vignette
        val vig = Paint().apply {
            shader = RadialGradient(
                STORY_VIDEO_WIDTH / 2f, STORY_VIDEO_HEIGHT / 2f, STORY_VIDEO_HEIGHT * 0.65f,
                intArrayOf(
                    Color.argb((42 + beat * 48).toInt(), 255, 255, 255),
                    Color.argb(0, 0, 0, 0),
                    Color.argb(88, 0, 0, 0),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), vig)
        // Diagonal black deluxe sticker (top-right)
        canvas.save()
        canvas.rotate(10f, STORY_VIDEO_WIDTH - 140f, 130f)
        canvas.drawRect(STORY_VIDEO_WIDTH - 280f, 102f, STORY_VIDEO_WIDTH - 20f, 150f, Paint().apply { color = Color.BLACK })
        canvas.drawText("avyra deluxe", STORY_VIDEO_WIDTH - 252f, 136f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(138, 206, 0); textSize = 26f; typeface = Typeface.DEFAULT_BOLD })
        canvas.restore()
        // Counter-tilted tiny club sticker (top-left)
        canvas.save()
        canvas.rotate(-7f, 118f, 160f)
        canvas.drawRoundRect(RectF(28f, 136f, 206f, 180f), 6f, 6f, Paint().apply { color = Color.BLACK })
        canvas.drawText("club mix '26", 46f, 167f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD })
        canvas.restore()
        val text = (lines.getOrNull(activeLineIndex(timeMs))?.entry?.text ?: title).lowercase()
        // Oversized faint ghost duplicate behind active lyric for kinetic hyperpop depth
        val ghostP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 0, 0, 0); textSize = 96f; typeface = Typeface.DEFAULT_BOLD }
        val ghostLayout = fitStoryLayout(text, ghostP, STORY_VIDEO_WIDTH - 72f, 96f, 48f, 3, Layout.Alignment.ALIGN_CENTER)
        canvas.save()
        canvas.clipRect(24f, 230f, STORY_VIDEO_WIDTH - 24f, STORY_VIDEO_HEIGHT - 190f)
        canvas.translate(36f, (STORY_VIDEO_HEIGHT - ghostLayout.height) / 2f - 34f)
        ghostLayout.draw(canvas)
        canvas.restore()
        // Foreground bold condensed lowercase lyric auto-fitted inside safe margins
        val scale = 1f + beat * 0.022f
        val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 78f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(10f, 0f, 0f, Color.argb(45, 0, 0, 0))
        }
        val layout = fitStoryLayout(text, bp, STORY_VIDEO_WIDTH - 120f, 78f, 36f, 4, Layout.Alignment.ALIGN_CENTER)
        canvas.save()
        canvas.clipRect(36f, 240f, STORY_VIDEO_WIDTH - 36f, STORY_VIDEO_HEIGHT - 200f)
        canvas.translate(STORY_VIDEO_WIDTH / 2f, STORY_VIDEO_HEIGHT / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-(STORY_VIDEO_WIDTH - 120f) / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
        // Bottom minimal label + HI-RES stamp + black progress bar
        drawEllipsized(canvas, "$title · $artist".lowercase(), TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 0, 0, 0); textSize = 24f; typeface = Typeface.DEFAULT_BOLD }, 48f, STORY_VIDEO_HEIGHT - 114f, STORY_VIDEO_WIDTH - 240)
        canvas.drawRoundRect(RectF(STORY_VIDEO_WIDTH - 154f, STORY_VIDEO_HEIGHT - 138f, STORY_VIDEO_WIDTH - 48f, STORY_VIDEO_HEIGHT - 98f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.BLACK })
        canvas.drawText("HI-RES", STORY_VIDEO_WIDTH - 137f, STORY_VIDEO_HEIGHT - 110f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 22f; typeface = Typeface.DEFAULT_BOLD })
        val frac = if (endMs > startMs) ((timeMs - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f) else 0f
        canvas.drawRoundRect(RectF(48f, STORY_VIDEO_HEIGHT - 68f, STORY_VIDEO_WIDTH - 48f, STORY_VIDEO_HEIGHT - 56f), 6f, 6f, Paint().apply { color = Color.argb(60, 0, 0, 0) })
        canvas.drawRoundRect(RectF(48f, STORY_VIDEO_HEIGHT - 68f, 48f + (STORY_VIDEO_WIDTH - 96f) * frac, STORY_VIDEO_HEIGHT - 56f), 6f, 6f, Paint().apply { color = Color.BLACK })
    }

    private fun drawMotionPoster(
        canvas: Canvas,
        timeMs: Long,
    ) {
        // Full-bleed song artwork with smooth Ken Burns zoom + diagonal drift
        val kbRad = loopRad(timeMs, 1)
        val art = artwork ?: background
        if (art != null) {
            val kbEase = smoothWave(kbRad)
            val zoom = 1.03f + 0.06f * kbEase
            val panX = (kbEase - 0.5f) * 18f
            val panY = (kbEase - 0.5f) * -10f
            canvas.save()
            canvas.translate(STORY_VIDEO_WIDTH / 2f + panX, STORY_VIDEO_HEIGHT / 2f + panY)
            canvas.scale(zoom, zoom)
            val dst = RectF(-STORY_VIDEO_WIDTH / 2f, -STORY_VIDEO_HEIGHT / 2f, STORY_VIDEO_WIDTH / 2f, STORY_VIDEO_HEIGHT / 2f)
            val src = coverRect(art.width, art.height, STORY_VIDEO_WIDTH, STORY_VIDEO_HEIGHT)
            canvas.drawBitmap(art, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            // Subtle dark vignette so the cover stays vivid while white lyrics pop crisply
            canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, STORY_VIDEO_HEIGHT.toFloat(),
                    intArrayOf(Color.argb(120, 12, 6, 20), Color.argb(95, 10, 8, 16), Color.argb(185, 8, 6, 12)),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            })
        } else {
            val bg = Paint().apply {
                shader = LinearGradient(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), Color.rgb(59, 7, 100), Color.rgb(69, 10, 10), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, STORY_VIDEO_WIDTH.toFloat(), STORY_VIDEO_HEIGHT.toFloat(), bg)
        }
        val activeIdx = activeLineIndex(timeMs)
        val lt = loopT(timeMs).toFloat()
        val cyc = loopCycles()
        val glowPulse = smoothWave(kbRad)
        canvas.drawCircle(150f, 340f, 240f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((34 + glowPulse * 20).toInt(), 236, 72, 153) })
        canvas.drawCircle(570f, 920f, 250f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((30 + (1f - glowPulse) * 20).toInt(), 232, 198, 120) })
        // Giant ghost track index
        val idxStr = "%02d".format((activeIdx + 1).coerceAtLeast(1))
        val ghostP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 232, 198, 120); textSize = 310f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        canvas.drawText(idxStr, STORY_VIDEO_WIDTH / 2f, 740f, ghostP)
        // Top diagonal gold marquee tape (seamless repeat)
        val topChunk = "AVYRA • ${artist.uppercase()} • LIVE • ${title.uppercase()}   ✦   "
        canvas.save()
        canvas.rotate(-4.0f, STORY_VIDEO_WIDTH / 2f, 198f)
        canvas.drawRect(-140f, 168f, STORY_VIDEO_WIDTH + 140f, 228f, Paint().apply { color = Color.rgb(232, 198, 120) })
        val marq = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 17, 8); textSize = 24f; typeface = Typeface.DEFAULT_BOLD }
        val topTileW = marq.measureText(topChunk).coerceAtLeast(1f)
        val topOffset = (lt * cyc * topTileW) % topTileW
        canvas.drawText(topChunk.repeat(5), -topOffset, 207f, marq)
        canvas.restore()
        // Bottom diagonal white issue tape (seamless repeat)
        val botChunk = "AVYRA EDITION • STEREO SOUND • FULL SONG   •   "
        canvas.save()
        canvas.rotate(3.0f, STORY_VIDEO_WIDTH / 2f, STORY_VIDEO_HEIGHT - 196f)
        canvas.drawRect(-140f, STORY_VIDEO_HEIGHT - 222f, STORY_VIDEO_WIDTH + 140f, STORY_VIDEO_HEIGHT - 170f, Paint().apply { color = Color.WHITE })
        val wMarq = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(17, 19, 24); textSize = 21f; typeface = Typeface.DEFAULT_BOLD }
        val botTileW = wMarq.measureText(botChunk).coerceAtLeast(1f)
        val botOffset = (lt * cyc * botTileW) % botTileW
        canvas.drawText(botChunk.repeat(5), -botTileW + botOffset, STORY_VIDEO_HEIGHT - 188f, wMarq)
        canvas.restore()
        drawLyrics(
            canvas,
            timeMs,
            boxLeft = 52f,
            boxRight = STORY_VIDEO_WIDTH - 52f,
            boxTop = 320f,
            boxBottom = STORY_VIDEO_HEIGHT - 290f,
            anchorTop = 568f,
        )
        drawProgress(canvas, timeMs)
    }

    private fun drawHeader(canvas: Canvas) {
        // Frosted header plate so the title stays readable over any artwork.
        val headerRect = RectF(40f, 38f, STORY_VIDEO_WIDTH - 40f, 152f)
        canvas.drawRoundRect(headerRect, 28f, 28f, headerBgPaint)
        canvas.drawRoundRect(headerRect, 28f, 28f, headerStrokePaint)
        val thumbSize = 78f
        val thumbLeft = headerRect.left + 18f
        val thumbTop = headerRect.centerY() - thumbSize / 2f
        val art = artwork
        if (art != null) {
            canvas.save()
            val clip = Path()
            clip.addRoundRect(RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize), 18f, 18f, Path.Direction.CW)
            canvas.clipPath(clip)
            val srcRect = coverRect(art.width, art.height, thumbSize.toInt(), thumbSize.toInt())
            canvas.drawBitmap(
                art,
                srcRect,
                Rect(thumbLeft.toInt(), thumbTop.toInt(), (thumbLeft + thumbSize).toInt(), (thumbTop + thumbSize).toInt()),
                null,
            )
            canvas.restore()
            canvas.drawRoundRect(RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize), 18f, 18f, thumbStrokePaint)
        }
        val textLeft = if (art != null) thumbLeft + thumbSize + 20f else thumbLeft
        val availableWidth = (headerRect.right - textLeft - 20f).toInt().coerceAtLeast(1)
        val baseLine = thumbTop + if (art != null) 34f else 28f
        drawEllipsized(canvas, title, titlePaint, textLeft, baseLine, availableWidth)
        drawEllipsized(canvas, artist, artistPaint, textLeft, baseLine + 38f, availableWidth)
    }

    private fun drawEllipsized(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        baseline: Float,
        maxWidthPx: Int,
    ) {
        if (text.isBlank()) return
        val layout =
            StaticLayout
                .Builder
                .obtain(text, 0, text.length, paint, maxWidthPx)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .setMaxLines(1)
                .build()
        canvas.save()
        canvas.translate(x, baseline - layout.getLineBaseline(0))
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawLyrics(
        canvas: Canvas,
        timeMs: Long,
        boxLeft: Float = TEXT_MARGIN_PX,
        boxRight: Float = STORY_VIDEO_WIDTH - TEXT_MARGIN_PX,
        boxTop: Float = LYRIC_ANCHOR_TOP_PX,
        boxBottom: Float = STORY_VIDEO_HEIGHT - 140f,
        anchorTop: Float = boxTop + 68f,
    ) {
        if (lines.isEmpty()) return
        val boxWidth = (boxRight - boxLeft).coerceAtLeast(120f)
        val active = lines.indexOfLast { it.entry.time <= timeMs }.coerceAtLeast(0)
        val sinceLineMs = (timeMs - lines[active].entry.time).toFloat()
        val glideRaw = (sinceLineMs / STORY_GLIDE_MS).coerceIn(0f, 1f)
        val glide = glideRaw * glideRaw * (3f - 2f * glideRaw)
        val fromIndex = (active - 1).coerceAtLeast(0)
        val easedFrac = if (active == 0) 0f else fromIndex + glide
        val scroll =
            if (active == 0) {
                slotPrefix[0]
            } else {
                slotPrefix[fromIndex] + glide * (slotPrefix[active] - slotPrefix[fromIndex])
            }
        val from = (easedFrac.toInt() - 1).coerceAtLeast(0)
        val to = min(ceil(easedFrac).toInt() + 1, lines.lastIndex)

        canvas.save()
        canvas.clipRect(boxLeft, boxTop, boxRight, boxBottom)
        for (index in from..to) {
            val line = lines[index]
            val dist = index - easedFrac
            val size = storySizeForDistance(dist)
            val alpha = storyAlphaForDistance(dist)
            if (alpha <= 0.01f) continue
            val cached = cachedLayout(index, size, boxWidth)
            val layout = cached.layout
            val paint = cached.paint
            val slotTop = anchorTop + slotPrefix[index] - scroll
            val textY = slotTop + (line.slotHeight - layout.height) / 2f
            val engagement = (1.5f - abs(dist)).coerceIn(0f, 1f)

            canvas.save()
            canvas.translate(boxLeft, textY)
            // Unsung soft white base layer — dims slightly while the bright vocal-synced white fill sweeps across.
            paint.color = Color.WHITE
            val baseAlphaFactor = if (line.spans.isNotEmpty() && engagement > 0.02f) 0.36f else (1f - 0.30f * engagement)
            paint.alpha = (255 * (alpha * baseAlphaFactor)).roundToInt().coerceIn(0, 255)
            paint.setShadowLayer(6f + 10f * engagement, 0f, 4f, Color.argb((55 + 75 * engagement).roundToInt(), 0, 0, 0))
            layout.draw(canvas)
            paint.clearShadowLayer()
            if (line.spans.isNotEmpty() && engagement > 0.02f) {
                // Pure flowing WHITE vocal-synced karaoke sweep with crisp white halo glow.
                paint.color = Color.WHITE
                paint.alpha = (255 * alpha).roundToInt().coerceIn(0, 255)
                paint.setShadowLayer(18f, 0f, 0f, Color.argb(165, 255, 255, 255))
                drawKaraoke(canvas, layout, line.spans, timeMs)
                paint.clearShadowLayer()
            }
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawKaraoke(
        canvas: Canvas,
        layout: StaticLayout,
        spans: List<StoryWordSpan>,
        timeMs: Long,
    ) {
        for (span in spans) {
            val progress =
                when {
                    timeMs <= span.startMs -> 0f
                    timeMs >= span.endMs -> 1f
                    else -> ((timeMs - span.startMs).toFloat() / (span.endMs - span.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                }
            if (progress <= 0f) continue
            val rect = spanRect(layout, span.startChar, span.endChar)
            canvas.save()
            if (progress >= 1f) {
                canvas.clipRect(rect.left, rect.top, rect.right, rect.bottom)
            } else {
                canvas.clipRect(rect.left, rect.top, rect.left + (rect.right - rect.left) * progress, rect.bottom)
            }
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun spanRect(
        layout: StaticLayout,
        startChar: Int,
        endChar: Int,
    ): RectF {
        val len = layout.text.length
        val safeStart = startChar.coerceIn(0, len)
        val safeEnd = endChar.coerceIn(safeStart, len)
        val lastChar = (safeEnd - 1).coerceAtLeast(safeStart)
        val firstLine = layout.getLineForOffset(safeStart)
        val lastLine = layout.getLineForOffset(lastChar)
        val left = if (firstLine == lastLine) layout.getPrimaryHorizontal(safeStart) else layout.getLineLeft(firstLine)
        val right = if (firstLine == lastLine) layout.getPrimaryHorizontal(safeEnd) else layout.getLineRight(lastLine)
        return RectF(left, layout.getLineTop(firstLine).toFloat(), right, layout.getLineBottom(lastLine).toFloat())
    }

    private fun drawProgress(
        canvas: Canvas,
        timeMs: Long,
    ) {
        val fraction =
            if (endMs > startMs) ((timeMs - startMs).toFloat() / (endMs - startMs).toFloat()).coerceIn(0f, 1f) else 0f
        val left = TEXT_MARGIN_PX
        val right = STORY_VIDEO_WIDTH - TEXT_MARGIN_PX
        val top = STORY_VIDEO_HEIGHT - 92f
        val bottom = top + 11f
        canvas.drawRoundRect(RectF(left, top, right, bottom), 6f, 6f, progressTrackPaint)
        if (fraction > 0f) {
            val headX = left + (right - left) * fraction
            canvas.drawRoundRect(RectF(left, top, headX, bottom), 6f, 6f, progressFillPaint)
            val glowPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(80, Color.red(PEACH), Color.green(PEACH), Color.blue(PEACH))
                }
            canvas.drawCircle(headX, (top + bottom) / 2f, 20f, glowPaint)
            canvas.drawCircle(headX, (top + bottom) / 2f, 11f, progressFillPaint)
        }
        val watermark = "A V Y R A"
        canvas.drawText(
            watermark,
            right - watermarkPaint.measureText(watermark),
            top - 22f,
            watermarkPaint,
        )
    }

    private fun cachedLayout(
        index: Int,
        textSizePx: Float,
        maxWidthPx: Float,
    ): CachedStoryLayout {
        val bucket = (textSizePx * 2f).roundToInt()
        val widthInt = maxWidthPx.toInt().coerceAtLeast(120)
        return layoutCache.getOrPut(Triple(index, bucket, widthInt)) {
            val paint =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = bucket / 2f
                    typeface = Typeface.DEFAULT_BOLD
                    color = Color.WHITE
                }
            val layout =
                fitStoryLayout(
                    text = lines[index].entry.text,
                    paint = paint,
                    maxWidthPx = widthInt.toFloat(),
                    startSizePx = bucket / 2f,
                    minSizePx = 24f,
                    maxLines = 3,
                )
            CachedStoryLayout(layout, paint)
        }
    }

    private fun fitStoryLayout(
        text: String,
        paint: TextPaint,
        maxWidthPx: Float,
        startSizePx: Float,
        minSizePx: Float,
        maxLines: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
    ): StaticLayout {
        val w = maxWidthPx.toInt().coerceAtLeast(80)
        var size = startSizePx
        while (size > minSizePx) {
            paint.textSize = size
            val full =
                StaticLayout
                    .Builder
                    .obtain(text, 0, text.length, paint, w)
                    .setAlignment(alignment)
                    .setLineSpacing(0f, 1.14f)
                    .setIncludePad(false)
                    .build()
            if (full.lineCount <= maxLines) return full
            size -= 2f
        }
        paint.textSize = minSizePx
        return StaticLayout
            .Builder
            .obtain(text, 0, text.length, paint, w)
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(false)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .setMaxLines(maxLines)
            .build()
    }

    private fun buildLayout(
        text: String,
        paint: TextPaint,
    ): StaticLayout =
        StaticLayout
            .Builder
            .obtain(text, 0, text.length, paint, (STORY_VIDEO_WIDTH - TEXT_MARGIN_PX * 2).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.12f)
            .setMaxLines(2)
            .build()

    private fun coverRect(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
    ): Rect {
        val safeSourceWidth = sourceWidth.coerceAtLeast(1)
        val safeSourceHeight = sourceHeight.coerceAtLeast(1)
        val sourceAspect = safeSourceWidth.toFloat() / safeSourceHeight
        val targetAspect = targetWidth.toFloat() / targetHeight.coerceAtLeast(1)
        return if (sourceAspect > targetAspect) {
            val cropWidth = (safeSourceHeight * targetAspect).toInt().coerceIn(1, safeSourceWidth)
            val left = (safeSourceWidth - cropWidth) / 2
            Rect(left, 0, left + cropWidth, safeSourceHeight)
        } else {
            val cropHeight = (safeSourceWidth / targetAspect).toInt().coerceIn(1, safeSourceHeight)
            val top = (safeSourceHeight - cropHeight) / 2
            Rect(0, top, safeSourceWidth, top + cropHeight)
        }
    }
}

private fun storyWordSpans(
    entry: LyricsEntry,
    nextEntryTimeMs: Long,
): List<StoryWordSpan> {
    val words = entry.words?.filter { !it.isBackground && !it.isLineTimed }.orEmpty()
    if (words.isNotEmpty()) {
        val firstWordMs = (words.first().startTime * 1000).toLong()
        val delta = entry.time - firstWordMs
        if (abs(delta) <= 5_000L) {
            val spans = mutableListOf<StoryWordSpan>()
            var cursor = 0
            for (word in words) {
                val core = word.text.trim()
                if (core.isEmpty()) continue
                val at = entry.text.indexOf(core, cursor)
                if (at < 0) continue
                val startMs = (word.startTime * 1000).toLong() + delta
                var endMs = (word.endTime * 1000).toLong() + delta
                if (endMs <= startMs) endMs = startMs + 300L
                spans += StoryWordSpan(at, at + core.length, startMs, endMs)
                cursor = at + core.length
            }
            if (spans.isNotEmpty()) return spans
        }
    }
    // Smooth word-by-word interpolation across the line duration when only line timestamps exist,
    // ensuring every song shows the flowing white vocal-synced karaoke animation.
    val text = entry.text
    if (text.isBlank()) return emptyList()
    val lineEndMs = (entry.endTime ?: nextEntryTimeMs).coerceAtLeast(entry.time + 900L)
    val totalMs = (lineEndMs - entry.time).coerceAtLeast(900L)
    val regex = Regex("\\S+")
    val tokens = regex.findAll(text).toList()
    if (tokens.isEmpty()) return emptyList()
    val totalChars = tokens.sumOf { it.value.length }.coerceAtLeast(1)
    var accChars = 0
    return tokens.map { match ->
        val startMs = entry.time + (totalMs * accChars) / totalChars
        accChars += match.value.length
        val endMs = (entry.time + (totalMs * accChars) / totalChars).coerceAtLeast(startMs + 140L)
        StoryWordSpan(match.range.first, match.range.last + 1, startMs, endMs)
    }
}

private fun storySizeForDistance(dist: Float): Float {
    val t = abs(dist)
    return if (t < 1f) ACTIVE_TEXT_PX - (ACTIVE_TEXT_PX - INACTIVE_TEXT_PX) * t else INACTIVE_TEXT_PX - 2f * min(t - 1f, 2f)
}

private fun storyAlphaForDistance(dist: Float): Float {
    if (dist >= 0f) {
        return when {
            dist < 1f -> 1f - 0.38f * dist
            dist < 2f -> 0.62f - 0.17f * (dist - 1f)
            dist < 3f -> 0.45f - 0.15f * (dist - 2f)
            else -> (0.30f - 0.10f * (dist - 3f)).coerceAtLeast(0.12f)
        }
    }
    val above = -dist
    return when {
        above < 1f -> 1f - 0.62f * above
        above < 2f -> 0.45f - 0.20f * (above - 1f)
        else -> (0.25f - 0.12f * (above - 2f)).coerceAtLeast(0f)
    }
}

private fun shareStoryVideoFile(
    context: Context,
    file: File,
    title: String,
) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
