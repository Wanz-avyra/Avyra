/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.wrappedStatisticsSnapshot
import java.io.File
import java.net.URL
import java.nio.ByteBuffer
import java.util.Calendar
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val WRAPPED_VIDEO_WIDTH = 720
private const val WRAPPED_VIDEO_HEIGHT = 1280
private const val WRAPPED_VIDEO_FPS = 24
private const val WRAPPED_VIDEO_BITRATE = 6_000_000
private const val WRAPPED_SLIDE_FRAMES = 72 // 3 seconds per slide at 24fps
private const val WRAPPED_TRANSITION_FRAMES = 11 // ~0.45s crossfade between slides
private const val WRAPPED_PEACH = 0xFFF5A882.toInt()

private data class WrappedEncodedSample(
    val data: ByteArray,
    val presentationTimeUs: Long,
    val flags: Int,
)

private class WrappedListItem(
    val title: String,
    val subtitle: String,
    val thumbnail: Bitmap?,
)

private class WrappedSlide(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val value: String,
    val artwork: Bitmap?,
    val centerArtwork: Boolean = false,
    val circularArtwork: Boolean = false,
    val titleSizePx: Float = 64f,
    val listItems: List<WrappedListItem> = emptyList(),
)

/**
 * Renders the year's Wrapped statistics as a 9:16 story-style video: intro with the year and
 * totals, the top song/artist/album over their artwork, a top-5 list, and an outro, each held
 * for a few seconds with crossfades and a slow Ken Burns drift. The MP4 is handed to the share
 * sheet. Silent by design — like a slideshow story.
 */
internal suspend fun exportWrappedStoryVideo(
    context: Context,
    database: MusicDatabase,
): Boolean =
    withContext(Dispatchers.Default) {
        val artworkPool = mutableListOf<Bitmap>()

        fun loadTracked(url: String?): Bitmap? {
            val bitmap = loadWrappedArtwork(url)
            if (bitmap != null) artworkPool += bitmap
            return bitmap
        }

        try {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            calendar.set(Calendar.MONTH, Calendar.JANUARY)
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val snapshot =
                database.wrappedStatisticsSnapshot(
                    calendar.timeInMillis,
                    System.currentTimeMillis(),
                )
            if (snapshot.songs.isEmpty()) return@withContext false

            val topSong = snapshot.songs.first()
            val topSongArt = loadTracked(topSong.thumbnailUrl)
            val topArtist = snapshot.artists.firstOrNull()
            val topAlbum = snapshot.albums.firstOrNull()
            val topAlbumArt = topAlbum?.let { loadTracked(it.thumbnailUrl) }
            val totalPlays = snapshot.totals.playCount
            val totalHours = snapshot.totals.playTimeMs / 3_600_000L

            val slides = mutableListOf<WrappedSlide>()
            slides +=
                WrappedSlide(
                    eyebrow = "AVYRA WRAPPED",
                    title = year.toString(),
                    subtitle = "Your year in music",
                    value = "${formatWrappedCount(totalPlays)} plays",
                    artwork = topSongArt,
                    titleSizePx = 168f,
                )
            slides +=
                WrappedSlide(
                    eyebrow = "TOP SONG",
                    title = topSong.title,
                    subtitle = topSong.artists,
                    value = "${formatWrappedCount(topSong.playCount)} plays",
                    artwork = topSongArt,
                    centerArtwork = true,
                )
            if (topArtist != null) {
                slides +=
                    WrappedSlide(
                        eyebrow = "TOP ARTIST",
                        title = topArtist.name,
                        subtitle = "Most played artist",
                        value = "${formatWrappedCount(topArtist.playCount)} plays",
                        artwork = loadTracked(topArtist.thumbnailUrl),
                        centerArtwork = true,
                        circularArtwork = true,
                    )
            }
            if (topAlbum != null) {
                slides +=
                    WrappedSlide(
                        eyebrow = "TOP ALBUM",
                        title = topAlbum.name,
                        subtitle = topAlbum.artists,
                        value = "${formatWrappedCount(topAlbum.playCount)} plays",
                        artwork = topAlbumArt,
                        centerArtwork = true,
                    )
            }
            slides +=
                WrappedSlide(
                    eyebrow = "TOP SONGS",
                    title = "",
                    subtitle = "",
                    value = "",
                    artwork = topSongArt,
                    listItems =
                        snapshot.songs.take(5).map { group ->
                            WrappedListItem(
                                title = group.title,
                                subtitle =
                                    "${group.artists} • ${formatWrappedCount(group.playCount)} plays",
                                thumbnail =
                                    if (group.songId == topSong.songId) {
                                        topSongArt
                                    } else {
                                        loadTracked(group.thumbnailUrl)
                                    },
                            )
                        },
                )
            slides +=
                WrappedSlide(
                    eyebrow = "THANK YOU",
                    title = "Keep listening",
                    subtitle =
                        "${formatWrappedCount(totalPlays)} plays • $totalHours hours in $year",
                    value = "",
                    artwork = topAlbumArt ?: topSongArt,
                    titleSizePx = 80f,
                )

            val outputFile =
                File(
                    File(context.cacheDir, "videos").apply { mkdirs() },
                    "wrapped_${year}_${System.currentTimeMillis()}.mp4",
                )
            encodeWrappedVideo(slides, outputFile)
            if (!outputFile.exists() || outputFile.length() == 0L) {
                outputFile.delete()
                return@withContext false
            }
            shareWrappedVideoFile(context, outputFile, "Avyra Wrapped $year")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("WrappedVideo").e(e, "Wrapped video export failed")
            false
        } finally {
            artworkPool.forEach { runCatching { it.recycle() } }
        }
    }

private fun formatWrappedCount(value: Int): String = String.format("%,d", value)

private fun loadWrappedArtwork(url: String?): Bitmap? {
    if (url.isNullOrBlank()) return null
    return try {
        URL(url).openStream().use { input ->
            val decoded = BitmapFactory.decodeStream(input) ?: return@use null
            val longest = max(decoded.width, decoded.height)
            if (longest <= 640) {
                decoded
            } else {
                val scale = 640f / longest
                val scaled =
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }
        }
    } catch (e: Exception) {
        Timber.tag("WrappedVideo").w(e, "Artwork load failed")
        null
    }
}

private class CreatedWrappedEncoder(
    val codec: MediaCodec,
    val semiPlanar: Boolean,
)

private fun createWrappedEncoder(): CreatedWrappedEncoder {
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
                MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC,
                    WRAPPED_VIDEO_WIDTH,
                    WRAPPED_VIDEO_HEIGHT,
                ).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                    setInteger(MediaFormat.KEY_BIT_RATE, WRAPPED_VIDEO_BITRATE)
                    setInteger(MediaFormat.KEY_FRAME_RATE, WRAPPED_VIDEO_FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val actual = codec.inputFormat.getInteger(MediaFormat.KEY_COLOR_FORMAT)
            codec.start()
            return CreatedWrappedEncoder(
                codec,
                actual == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
            )
        } catch (_: Exception) {
            runCatching { codec?.release() }
        }
    }
    throw IllegalStateException("No AVC encoder accepts YUV420 input")
}

private suspend fun encodeWrappedVideo(
    slides: List<WrappedSlide>,
    outputFile: File,
) {
    val slideBitmaps = slides.map { renderWrappedSlide(it) }
    try {
        val encoder = createWrappedEncoder()
        val totalFrames = slides.size * WRAPPED_SLIDE_FRAMES
        val frameBitmap =
            Bitmap.createBitmap(
                WRAPPED_VIDEO_WIDTH,
                WRAPPED_VIDEO_HEIGHT,
                Bitmap.Config.ARGB_8888,
            )
        try {
            val frameCanvas = Canvas(frameBitmap)
            val pixels = IntArray(WRAPPED_VIDEO_WIDTH * WRAPPED_VIDEO_HEIGHT)
            var outputFormat: MediaFormat? = null
            val samples = mutableListOf<WrappedEncodedSample>()
            try {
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
                            if (input != null) {
                                if (fedFrames < totalFrames) {
                                    drawWrappedFrame(frameCanvas, fedFrames, slideBitmaps)
                                    frameBitmap.getPixels(
                                        pixels,
                                        0,
                                        WRAPPED_VIDEO_WIDTH,
                                        0,
                                        0,
                                        WRAPPED_VIDEO_WIDTH,
                                        WRAPPED_VIDEO_HEIGHT,
                                    )
                                    writeWrappedFrameToYuv(input, pixels, encoder.semiPlanar)
                                    encoder.codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        WRAPPED_VIDEO_WIDTH * WRAPPED_VIDEO_HEIGHT * 3 / 2,
                                        fedFrames * 1_000_000L / WRAPPED_VIDEO_FPS,
                                        0,
                                    )
                                    fedFrames++
                                } else {
                                    encoder.codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        totalFrames * 1_000_000L / WRAPPED_VIDEO_FPS,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                    )
                                    inputEos = true
                                }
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
                                    samples +=
                                        WrappedEncodedSample(
                                            bytes,
                                            info.presentationTimeUs,
                                            info.flags,
                                        )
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
            }

            val format = outputFormat ?: throw IllegalStateException("Encoder never produced an output format")
            val muxer =
                MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                val videoTrack = muxer.addTrack(format)
                muxer.start()
                val muxInfo = MediaCodec.BufferInfo()
                for (sample in samples) {
                    if (sample.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 &&
                        sample.data.isNotEmpty()
                    ) {
                        muxInfo.set(0, sample.data.size, sample.presentationTimeUs, sample.flags)
                        muxer.writeSampleData(videoTrack, ByteBuffer.wrap(sample.data), muxInfo)
                    }
                }
            } finally {
                runCatching { muxer.stop() }
                muxer.release()
            }
        } finally {
            runCatching { frameBitmap.recycle() }
        }
    } finally {
        slideBitmaps.forEach { runCatching { it.recycle() } }
    }
}

/** ARGB -> YUV420 (planar I420 or semi-planar NV12) with BT.601 limited-range math. */
private fun writeWrappedFrameToYuv(
    buffer: ByteBuffer,
    pixels: IntArray,
    semiPlanar: Boolean,
) {
    val width = WRAPPED_VIDEO_WIDTH
    val height = WRAPPED_VIDEO_HEIGHT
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
                if (semiPlanar) {
                    val uvIndex = (uvRow + x / 2) * 2
                    uvPlane[uvIndex] = u.toByte()
                    uvPlane[uvIndex + 1] = v.toByte()
                } else {
                    val uvIndex = uvRow + x / 2
                    uvPlane[uvIndex] = u.toByte()
                    uvPlane[width * height / 4 + uvIndex] = v.toByte()
                }
            }
        }
    }
    buffer.clear()
    buffer.put(yPlane)
    buffer.put(uvPlane)
}

private fun drawWrappedFrame(
    canvas: Canvas,
    frameIndex: Int,
    slideBitmaps: List<Bitmap>,
) {
    val slideIndex = (frameIndex / WRAPPED_SLIDE_FRAMES).coerceIn(0, slideBitmaps.lastIndex)
    val localFrame = frameIndex % WRAPPED_SLIDE_FRAMES
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun drawSlide(index: Int, scale: Float, alpha: Int) {
        canvas.save()
        canvas.translate(WRAPPED_VIDEO_WIDTH / 2f, WRAPPED_VIDEO_HEIGHT / 2f)
        canvas.scale(scale, scale)
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.drawBitmap(
            slideBitmaps[index],
            -WRAPPED_VIDEO_WIDTH / 2f,
            -WRAPPED_VIDEO_HEIGHT / 2f,
            paint,
        )
        canvas.restore()
    }

    val progress = localFrame.toFloat() / WRAPPED_SLIDE_FRAMES
    drawSlide(slideIndex, 1f + 0.035f * progress, 255)
    if (localFrame < WRAPPED_TRANSITION_FRAMES && slideIndex > 0) {
        val t = localFrame.toFloat() / WRAPPED_TRANSITION_FRAMES
        drawSlide(slideIndex - 1, 1.035f, ((1f - t) * 255f).toInt())
    }

    // Story-style segment indicators across the top.
    val segmentCount = slideBitmaps.size
    val margin = 48f
    val gap = 12f
    val segmentWidth =
        (WRAPPED_VIDEO_WIDTH - margin * 2 - gap * (segmentCount - 1)) / segmentCount
    val trackPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 255, 255, 255) }
    val completedPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WRAPPED_PEACH }
    for (i in 0 until segmentCount) {
        val left = margin + i * (segmentWidth + gap)
        canvas.drawRoundRect(RectF(left, 44f, left + segmentWidth, 52f), 4f, 4f, trackPaint)
        val fillRight =
            when {
                i < slideIndex -> left + segmentWidth
                i == slideIndex -> left + segmentWidth * progress
                else -> left
            }
        if (fillRight > left) {
            canvas.drawRoundRect(
                RectF(left, 44f, max(fillRight, left + 8f), 52f),
                4f,
                4f,
                if (i == slideIndex) fillPaint else completedPaint,
            )
        }
    }

    val watermarkPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255)
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    val watermark = "A V Y R A   W R A P P E D"
    canvas.drawText(
        watermark,
        (WRAPPED_VIDEO_WIDTH - watermarkPaint.measureText(watermark)) / 2f,
        WRAPPED_VIDEO_HEIGHT - 36f,
        watermarkPaint,
    )
}

private fun renderWrappedSlide(slide: WrappedSlide): Bitmap {
    val bitmap =
        Bitmap.createBitmap(
            WRAPPED_VIDEO_WIDTH,
            WRAPPED_VIDEO_HEIGHT,
            Bitmap.Config.ARGB_8888,
        )
    val canvas = Canvas(bitmap)
    val art = slide.artwork
    if (art != null) {
        val blurred = createBlurredCopy(art)
        drawCoverBitmap(
            canvas,
            blurred,
            RectF(0f, 0f, WRAPPED_VIDEO_WIDTH.toFloat(), WRAPPED_VIDEO_HEIGHT.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        if (blurred !== art) runCatching { blurred.recycle() }
        canvas.drawRect(
            0f,
            0f,
            WRAPPED_VIDEO_WIDTH.toFloat(),
            WRAPPED_VIDEO_HEIGHT.toFloat(),
            Paint().apply { color = Color.argb(70, 0, 0, 0) },
        )
    } else {
        canvas.drawColor(Color.rgb(16, 16, 24))
    }
    val gradient =
        LinearGradient(
            0f,
            0f,
            0f,
            WRAPPED_VIDEO_HEIGHT.toFloat(),
            intArrayOf(Color.argb(150, 0, 0, 0), Color.argb(70, 0, 0, 0), Color.argb(215, 0, 0, 0)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
    canvas.drawRect(
        0f,
        0f,
        WRAPPED_VIDEO_WIDTH.toFloat(),
        WRAPPED_VIDEO_HEIGHT.toFloat(),
        Paint().apply { shader = gradient },
    )

    val centerX = WRAPPED_VIDEO_WIDTH / 2f
    val eyebrowPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WRAPPED_PEACH
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    drawCenteredWrappedText(canvas, slide.eyebrow, centerX, 238f, eyebrowPaint, 600f, 1)

    if (slide.listItems.isNotEmpty()) {
        drawWrappedList(canvas, slide.listItems)
    } else if (art != null && slide.centerArtwork) {
        drawCenterArtwork(canvas, art, centerX, 580f, 440f, slide.circularArtwork)
        val titlePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 60f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        var y = drawCenteredWrappedText(canvas, slide.title, centerX, 884f, titlePaint, 620f, 2)
        val subtitlePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = 36f
            }
        y = drawCenteredWrappedText(canvas, slide.subtitle, centerX, y + 14f, subtitlePaint, 620f, 2)
        if (slide.value.isNotEmpty()) {
            val valuePaint =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = WRAPPED_PEACH
                    textSize = 56f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            drawCenteredWrappedText(canvas, slide.value, centerX, y + 24f, valuePaint, 620f, 1)
        }
    } else {
        val titlePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = slide.titleSizePx
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        var y = drawCenteredWrappedText(canvas, slide.title, centerX, 520f, titlePaint, 640f, 2)
        val subtitlePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 255, 255, 255)
                textSize = 42f
            }
        y = drawCenteredWrappedText(canvas, slide.subtitle, centerX, y + 32f, subtitlePaint, 620f, 2)
        if (slide.value.isNotEmpty()) {
            val valuePaint =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = WRAPPED_PEACH
                    textSize = 58f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            drawCenteredWrappedText(canvas, slide.value, centerX, y + 44f, valuePaint, 620f, 1)
        }
    }
    return bitmap
}

private fun drawWrappedList(
    canvas: Canvas,
    items: List<WrappedListItem>,
) {
    val titlePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    val subPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 255, 255, 255)
            textSize = 30f
        }
    val rankPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WRAPPED_PEACH
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    var rowTop = 340f
    items.forEachIndexed { index, item ->
        val thumbRect = RectF(48f, rowTop, 144f, rowTop + 96f)
        val thumb = item.thumbnail
        if (thumb != null) {
            canvas.save()
            val path = Path().apply { addRoundRect(thumbRect, 18f, 18f, Path.Direction.CW) }
            canvas.clipPath(path)
            drawCoverBitmap(canvas, thumb, thumbRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawRoundRect(
                thumbRect,
                18f,
                18f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) },
            )
        }
        drawLeftWrappedText(canvas, "${index + 1}", 172f, rowTop + 8f, rankPaint, 56f, 1)
        drawLeftWrappedText(canvas, item.title, 240f, rowTop + 4f, titlePaint, 432f, 1)
        drawLeftWrappedText(canvas, item.subtitle, 240f, rowTop + 56f, subPaint, 432f, 1)
        rowTop += 156f
    }
}

private fun drawCenterArtwork(
    canvas: Canvas,
    art: Bitmap,
    cx: Float,
    cy: Float,
    size: Float,
    circular: Boolean,
) {
    val rect = RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2)
    val shadowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            setShadowLayer(36f, 0f, 18f, Color.argb(160, 0, 0, 0))
        }
    if (circular) {
        canvas.drawCircle(cx, cy + 10f, size / 2, shadowPaint)
    } else {
        canvas.drawRoundRect(
            RectF(rect.left, rect.top + 10f, rect.right, rect.bottom + 10f),
            40f,
            40f,
            shadowPaint,
        )
    }
    val path = Path()
    if (circular) {
        path.addCircle(cx, cy, size / 2, Path.Direction.CW)
    } else {
        path.addRoundRect(rect, 40f, 40f, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(path)
    drawCoverBitmap(canvas, art, rect, Paint(Paint.FILTER_BITMAP_FLAG))
    canvas.restore()
    val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(90, 255, 255, 255)
        }
    canvas.drawPath(path, strokePaint)
}

private fun drawCoverBitmap(
    canvas: Canvas,
    bitmap: Bitmap,
    dest: RectF,
    paint: Paint,
) {
    val scale = max(dest.width() / bitmap.width, dest.height() / bitmap.height)
    val scaledWidth = bitmap.width * scale
    val scaledHeight = bitmap.height * scale
    val left = dest.left + (dest.width() - scaledWidth) / 2f
    val top = dest.top + (dest.height() - scaledHeight) / 2f
    canvas.save()
    canvas.clipRect(dest)
    canvas.drawBitmap(
        bitmap,
        null,
        RectF(left, top, left + scaledWidth, top + scaledHeight),
        paint,
    )
    canvas.restore()
}

private fun createBlurredCopy(art: Bitmap): Bitmap {
    val small = Bitmap.createScaledBitmap(art, 72, 128, true)
    val blurred =
        Bitmap.createScaledBitmap(small, WRAPPED_VIDEO_WIDTH, WRAPPED_VIDEO_HEIGHT, true)
    if (small !== blurred) runCatching { small.recycle() }
    return blurred
}

private fun wrapWrappedText(
    text: String,
    paint: Paint,
    maxWidth: Float,
    maxLines: Int,
): List<String> {
    if (text.isBlank()) return emptyList()
    val lines = mutableListOf<String>()
    var current = ""
    for (word in text.split(' ')) {
        if (word.isEmpty()) continue
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (current.isEmpty() || paint.measureText(candidate) <= maxWidth) {
            current = candidate
        } else {
            lines += current
            current = word
        }
    }
    if (current.isNotEmpty()) lines += current
    if (lines.size <= maxLines) return lines
    val kept = lines.take(maxLines).toMutableList()
    var last = kept.last()
    while (last.isNotEmpty() && paint.measureText("$last…") > maxWidth) last = last.dropLast(1)
    kept[kept.lastIndex] = "$last…"
    return kept
}

private fun drawCenteredWrappedText(
    canvas: Canvas,
    text: String,
    centerX: Float,
    topY: Float,
    paint: Paint,
    maxWidth: Float,
    maxLines: Int,
): Float {
    val lines = wrapWrappedText(text, paint, maxWidth, maxLines)
    if (lines.isEmpty()) return topY
    val lineHeight = paint.fontMetrics.descent - paint.fontMetrics.ascent
    var y = topY - paint.fontMetrics.ascent
    for (line in lines) {
        canvas.drawText(line, centerX - paint.measureText(line) / 2f, y, paint)
        y += lineHeight
    }
    return topY + lineHeight * lines.size
}

private fun drawLeftWrappedText(
    canvas: Canvas,
    text: String,
    leftX: Float,
    topY: Float,
    paint: Paint,
    maxWidth: Float,
    maxLines: Int,
): Float {
    val lines = wrapWrappedText(text, paint, maxWidth, maxLines)
    if (lines.isEmpty()) return topY
    val lineHeight = paint.fontMetrics.descent - paint.fontMetrics.ascent
    var y = topY - paint.fontMetrics.ascent
    for (line in lines) {
        canvas.drawText(line, leftX, y, paint)
        y += lineHeight
    }
    return topY + lineHeight * lines.size
}

private fun shareWrappedVideoFile(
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
