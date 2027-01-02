/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.lock_screen_swipe_to_unlock
import com.metrolist.shared.settings.LockScreenLyricsStyle
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.components.IosEasingStandard
import com.metrolist.shared.ui.components.liquidGlassButton
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import com.metrolist.shared.ui.icons.IosTabIcons

/** Immutable snapshot of everything a lock-screen style needs to draw itself. */
internal data class LockStyleUiState(
    val style: LockScreenLyricsStyle,
    val config: LockStyleConfig,
    val custom: LockCustomConfig,
    val lines: List<LockLyricLine>,
    val activeLineIndex: Int,
    val lineTransition: Animatable<Float, *>,
    val lyricClock: LockLyricClock,
    val lyricOffsetMs: Int,
    val isPlaying: Boolean,
    val title: String,
    val artist: String,
    val artworkUri: Uri?,
    val blurredBitmap: Bitmap?,
    val coverBitmap: Bitmap?,
    val durationMs: Long,
    val timeText: String,
    val dateText: String,
    val isLiked: Boolean,
    /** Caller proportion factor (1 on the real lock screen and in previews). Preview
     *  width scaling is carried by density in [LockScreenStyleContent], not here. */
    val uiScale: Float = 1f,
)

/** Playback callbacks shared by every lock-screen style. */
internal data class LockStyleCallbacks(
    val onPlayPause: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onToggleLike: () -> Unit = {},
)

/** Cover corner shape from the Sesuaikan settings (0 halus, 1 persegi, 2 besar, 3 lingkaran). */
internal fun lockCoverShape(kind: Int): Shape =
    when (kind) {
        1 -> RoundedCornerShape(0.dp)
        2 -> RoundedCornerShape(18.dp)
        3 -> CircleShape
        else -> RoundedCornerShape(12.dp)
    }

internal fun lockTextAlign(kind: Int): TextAlign =
    when (kind) {
        0 -> TextAlign.Start
        2 -> TextAlign.End
        else -> TextAlign.Center
    }

internal fun lockAlignment(kind: Int): Alignment.Horizontal =
    when (kind) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }

/**
 * Shared lock-screen backdrop: blurred cover, sharp cover, gradient, solid, two-color or black,
 * with the "Redupkan latar" dim and the background tint ("Nuansa warna latar") applied on top.
 */
@Composable
internal fun LockBackground(
    backgroundType: Int,
    blurredBitmap: Bitmap?,
    coverBitmap: Bitmap?,
    dimPct: Int,
    tintHex: String,
    modifier: Modifier = Modifier,
) {
    val tint = LockStyleColors.parse(tintHex)
    Box(modifier = modifier) {
        when (backgroundType) {
            1 -> {
                val bmp = coverBitmap ?: blurredBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1B2130), Color(0xFF0A0B10), Color(0xFF05060A)),
                                ),
                            ),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                                ),
                            ),
                )
            }
            2 ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        (tint ?: Color(0xFF232B3D)).copy(alpha = 0.95f),
                                        Color(0xFF07080D),
                                    ),
                                ),
                            ),
                )
            3 ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(tint ?: Color(0xFF0B0B0E)),
                )
            4 ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        tint ?: Color(0xFF4A1428),
                                        Color(0xFF0A1626),
                                    ),
                                ),
                            ),
                )
            5 -> Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            else -> {
                val bmp = blurredBitmap ?: coverBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1B2130), Color(0xFF0A0B10), Color(0xFF05060A)),
                                ),
                            ),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.42f),
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Black.copy(alpha = 0.36f),
                                    ),
                                ),
                            ),
                )
            }
        }
        val dimAlpha = dimPct.coerceIn(0, 90) / 100f * 0.75f
        if (dimAlpha > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
        }
        if (tint != null && backgroundType != 2 && backgroundType != 3 && backgroundType != 4) {
            Box(modifier = Modifier.fillMaxSize().background(tint.copy(alpha = 0.16f)))
        }
    }
}

@Composable
internal fun LockSwipeHint(
    withText: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (withText) {
            Text(
                text = stringResource(Res.string.lock_screen_swipe_to_unlock),
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Box(
            Modifier
                .width(140.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.9f)),
        )
    }
}

/** Thin seekable progress line; optionally with elapsed / remaining timestamps. */
@Composable
internal fun LockSeekProgress(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks = LockStyleCallbacks(),
    modifier: Modifier = Modifier,
    showTimes: Boolean = false,
    barHeight: Dp = 3.dp,
) {
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .pointerInput(state.durationMs) {
                        detectTapGestures { tap ->
                            if (state.durationMs > 0) {
                                val fraction = (tap.x / size.width).coerceIn(0f, 1f)
                                callbacks.onSeek((fraction * state.durationMs).toLong())
                            }
                        }
                    }
                    .pointerInput(state.durationMs) {
                        var dragFraction: Float? = null
                        detectHorizontalDragGestures(
                            onDragStart = { dragFraction = null },
                            onDragEnd = {
                                dragFraction?.let { fraction ->
                                    if (state.durationMs > 0) callbacks.onSeek((fraction * state.durationMs).toLong())
                                }
                                scrubFraction = null
                            },
                            onDragCancel = { scrubFraction = null },
                        ) { change, _ ->
                            change.consume()
                            if (state.durationMs > 0) {
                                val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                dragFraction = fraction
                                scrubFraction = fraction
                            }
                        }
                    },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .drawWithContent {
                            val clockFraction =
                                if (state.durationMs > 0) {
                                    (state.lyricClock.nowMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                            val fraction = scrubFraction ?: clockFraction
                            drawRect(Color.White.copy(alpha = 0.22f), size = size)
                            if (fraction > 0f) {
                                drawRect(Color.White, size = Size(size.width * fraction, size.height))
                            }
                        },
            )
        }
        if (showTimes) {
            val positionText by
                remember(state.lyricClock, state.durationMs) {
                    derivedStateOf { formatClock(state.lyricClock.nowMs) }
                }
            val remainingText by
                remember(state.lyricClock, state.durationMs) {
                    derivedStateOf { formatClock((state.durationMs - state.lyricClock.nowMs).coerceAtLeast(0L)) }
                }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = positionText, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                Text(text = "-$remainingText", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            }
        }
    }
}

/** prev / play-pause / next cluster; every transport circle is frosted liquid glass. */
@Composable
internal fun LockTransport(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
    circlePlay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((18f * state.uiScale).dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size((36f * state.uiScale).dp).liquidGlassButton(shape = CircleShape, surface = Color.White.copy(alpha = 0.12f), tintAlpha = 0.45f).clickable(onClick = callbacks.onPrevious),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = IosTabIcons.SkipPreviousFill,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size((26f * state.uiScale).dp),
            )
        }
        if (circlePlay) {
            Box(
                modifier =
                    Modifier
                        .size((52f * state.uiScale).dp)
                        .liquidGlassButton(shape = CircleShape, surface = Color.White.copy(alpha = 0.18f), tintAlpha = 0.55f)
                        .clickable(onClick = callbacks.onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) IosTabIcons.PauseFill else IosTabIcons.PlayFill,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((26f * state.uiScale).dp),
                )
            }
        } else {
            Box(
                modifier = Modifier.size((44f * state.uiScale).dp).liquidGlassButton(shape = CircleShape, surface = Color.White.copy(alpha = 0.14f), tintAlpha = 0.5f).clickable(onClick = callbacks.onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) IosTabIcons.PauseFill else IosTabIcons.PlayFill,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((34f * state.uiScale).dp),
                )
            }
        }
        Box(
            modifier = Modifier.size((36f * state.uiScale).dp).liquidGlassButton(shape = CircleShape, surface = Color.White.copy(alpha = 0.12f), tintAlpha = 0.45f).clickable(onClick = callbacks.onNext),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = IosTabIcons.SkipNextFill,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size((26f * state.uiScale).dp),
            )
        }
    }
}

/**
 * Multi-line lyric band with fixed measurement slots and a one-slot stepped glide — the same
 * technique as the Klasik style, parameterized so Raksasa can reuse it at giant sizes.
 */
internal enum class LockLyricEntrance { RISE, SLIDE, FADE, ZOOM }

/**
 * The active lyric line with the flowing karaoke colour sweep from the in-app player:
 * sung characters fill with [filledColor] over a dim base, driven by per-word timings
 * when the provider supplies them (otherwise evenly across the line span). Each style
 * picks its own [entrance] so line changes do not all animate the same way.
 */
@Composable
internal fun LockFlowingLine(
    state: LockStyleUiState,
    lineIndex: Int,
    modifier: Modifier = Modifier,
    fontSize: TextUnit,
    lineHeight: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight = FontWeight.Normal,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 2,
    filledColor: Color,
    baseColor: Color,
    underline: Boolean = false,
    entrance: LockLyricEntrance = LockLyricEntrance.RISE,
) {
    val line = state.lines.getOrNull(lineIndex) ?: return
    // Line progress follows the same timebase as active-line selection; word timings
    // use the classic karaoke shift (nowMs + lyricOffsetMs) like the in-app player.
    val nowMs = state.lyricClock.nowMs
    val wordNowMs = nowMs + state.lyricOffsetMs
    val nextLine = state.lines.getOrNull(lineIndex + 1)
    val lineEndMs = nextLine?.timeMs ?: (line.timeMs + 4_000L)
    val lineSpan = (lineEndMs - line.timeMs).toFloat()
    val lineProgress =
        if (lineSpan <= 0f) {
            if (nowMs >= lineEndMs) 1f else 0f
        } else {
            ((nowMs - line.timeMs).toFloat() / lineSpan).coerceIn(0f, 1f)
        }
    val textLength = line.text.length.coerceAtLeast(1)
    val annotated =
        buildAnnotatedString {
            line.text.forEachIndexed { charIndex, char ->
                val word =
                    line.words?.firstOrNull { charIndex >= it.startChar && charIndex < it.endChar }
                val progress =
                    word?.let { lyricWordProgress(wordNowMs, it) }
                        ?: (lineProgress * textLength - charIndex).coerceIn(0f, 1f)
                withStyle(SpanStyle(color = lerp(baseColor, filledColor, progress))) {
                    append(char)
                }
            }
        }
    val entranceAnim = remember(lineIndex, line.text) { Animatable(0f) }
    LaunchedEffect(lineIndex, line.text) {
        entranceAnim.animateTo(1f, tween(420, easing = IosEasingStandard))
    }
    val entranceT = entranceAnim.value
    Text(
        text = annotated,
        modifier =
            modifier.graphicsLayer {
                alpha = entranceT
                when (entrance) {
                    LockLyricEntrance.RISE -> translationY = (1f - entranceT) * 14.dp.toPx()
                    LockLyricEntrance.SLIDE -> translationX = (1f - entranceT) * 28.dp.toPx()
                    LockLyricEntrance.FADE -> Unit
                    LockLyricEntrance.ZOOM -> {
                        val scale = 0.92f + 0.08f * entranceT
                        scaleX = scale
                        scaleY = scale
                    }
                }
            },
        style =
            TextStyle(
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                textAlign = textAlign,
                textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None,
            ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun LockLyricsBand(
    state: LockStyleUiState,
    modifier: Modifier = Modifier,
    fontSizeSp: Float,
    weight: Int,
    anchorFraction: Float = 0.42f,
    textAlign: TextAlign = TextAlign.Start,
    onLineTap: (Long) -> Unit = {},
    activeFillColor: Color? = null,
    activeBaseColor: Color? = null,
    lyricFontFamily: FontFamily? = null,
) {
    BoxWithConstraints(
        modifier =
            modifier
                .clipToBounds()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val h = size.height
                    if (h > 0f) {
                        val topFade = (36.dp.toPx() / h).coerceIn(0.05f, 0.30f)
                        val bottomFade = (26.dp.toPx() / h).coerceIn(0.04f, 0.16f)
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    topFade to Color.Black,
                                    (1f - bottomFade) to Color.Black,
                                    1f to Color.Transparent,
                                ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
    ) {
        val lines = state.lines
        if (lines.isEmpty()) return@BoxWithConstraints
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val fontFamily = lyricFontFamily ?: LockFonts.family(state.config.clockFont)
        val textStyle =
            TextStyle(
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight(weight),
                fontFamily = fontFamily,
                lineHeight = (fontSizeSp * 1.12f).sp,
            )
        val maxWidthPx = with(density) { maxWidth.toPx() }.roundToInt()
        // Fit guarantee: a lyric line may wrap to at most 3 lines; lines longer than that
        // at the style size shrink per line (down to 55% of it) until they fit, so giant
        // styles (Raksasa 36sp, Klasik 34sp) never ellipsize mid-sentence on narrow
        // previews or phones. Fitting is measured with the same measurer/style/width the
        // band renders with, so slot heights always match the drawn text exactly — the
        // old fixed 2-line cap measured with one lineHeight and drew with another cut
        // long lines to "..." inside their slots.
        val fittedLines =
            remember(lines, maxWidthPx, fontSizeSp, weight, fontFamily) {
                val constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
                val minFontSizeSp = fontSizeSp * 0.55f
                fun fittedStyle(sizeSp: Float) =
                    textStyle.copy(fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.12f).sp)
                lines.map { line ->
                    var lineFontSizeSp = fontSizeSp
                    var layout =
                        textMeasurer.measure(text = line.text, style = fittedStyle(lineFontSizeSp), constraints = constraints)
                    while (layout.lineCount > 3 && lineFontSizeSp > minFontSizeSp) {
                        lineFontSizeSp = (lineFontSizeSp * 0.9f).coerceAtLeast(minFontSizeSp)
                        layout =
                            textMeasurer.measure(
                                text = line.text,
                                style = fittedStyle(lineFontSizeSp),
                                constraints = constraints,
                            )
                    }
                    val heightPx =
                        if (layout.lineCount > 3) {
                            // Extreme line still overflowing at the floor size: cap its
                            // slot at the rendered 3 lines instead of reserving more.
                            textMeasurer
                                .measure(
                                    text = line.text,
                                    style = fittedStyle(lineFontSizeSp),
                                    maxLines = 3,
                                    constraints = constraints,
                                ).size
                                .height
                                .toFloat()
                        } else {
                            layout.size.height.toFloat()
                        }
                    lineFontSizeSp to heightPx
                }
            }
        val slotHeights = remember(fittedLines) { fittedLines.map { it.second } }
        val lineFontSizesSp = remember(fittedLines) { fittedLines.map { it.first } }
        val gapPx = with(density) { 12.dp.toPx() }
        val slotPrefix =
            remember(slotHeights, gapPx) {
                val prefix = ArrayList<Float>(slotHeights.size + 1)
                var acc = 0f
                prefix.add(0f)
                for (slotHeight in slotHeights) {
                    acc += slotHeight + gapPx
                    prefix.add(acc)
                }
                prefix
            }
        val anchorY = with(density) { maxHeight.toPx() * anchorFraction }
        val primary = activeFillColor ?: MaterialTheme.colorScheme.primary
        val windowFrom = (state.activeLineIndex - 2).coerceAtLeast(0)
        val windowTo = minOf(state.activeLineIndex + 3, lines.lastIndex)
        for (index in windowFrom..windowTo) {
            key(index) {
                val line = lines[index]
                val isActive = index == state.activeLineIndex
                val color = if (isActive) primary else Color.White
                Box(
                    modifier =
                        Modifier
                            .offset {
                                val frac = state.lineTransition.value.coerceIn(0f, lines.lastIndex.toFloat())
                                val active = frac.toInt().coerceIn(0, lines.lastIndex)
                                val part = (frac - active).coerceIn(0f, 1f)
                                val currentHalf = slotHeights[active] * 0.5f
                                val nextHalf = slotHeights.getOrElse(active + 1) { slotHeights[active] } * 0.5f
                                val scrollCenter =
                                    slotPrefix[active] + currentHalf + part * (currentHalf + nextHalf + gapPx)
                                val itemTop = anchorY + slotPrefix[index] - scrollCenter
                                IntOffset(0, itemTop.roundToInt())
                            }.fillMaxWidth()
                            .height(with(density) { slotHeights[index].toDp() })
                            .graphicsLayer {
                                val signedDist = index - state.lineTransition.value
                                alpha = lyricAlphaForDistance(signedDist)
                            }
                            .pointerInput(line.timeMs) {
                                detectTapGestures {
                                    onLineTap(line.timeMs.coerceAtLeast(0L))
                                }
                            },
                    contentAlignment =
                        when (textAlign) {
                            TextAlign.End -> Alignment.CenterEnd
                            TextAlign.Center -> Alignment.Center
                            else -> Alignment.CenterStart
                        },
                ) {
                    val lineFontSizeSp = lineFontSizesSp.getOrElse(index) { fontSizeSp }
                    if (isActive) {
                        LockFlowingLine(
                            state = state,
                            lineIndex = index,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = lineFontSizeSp.sp,
                            lineHeight = (lineFontSizeSp * 1.12f).sp,
                            fontWeight = FontWeight(weight),
                            fontFamily = fontFamily,
                            textAlign = textAlign,
                            maxLines = 3,
                            filledColor = primary,
                            baseColor = activeBaseColor ?: Color.White.copy(alpha = 0.45f),
                            entrance = LockLyricEntrance.FADE,
                        )
                    } else {
                        Text(
                            text = line.text,
                            color = color,
                            style =
                                textStyle.copy(
                                    fontSize = lineFontSizeSp.sp,
                                    lineHeight = (lineFontSizeSp * 1.12f).sp,
                                    textAlign = textAlign,
                                ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LockScreenStyleContent(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Render every style inside a virtual 360dp-wide phone by scaling the density
        // to the actual width: all dp/sp (fonts, paddings, spacers, transport, seek
        // bar, swipe hint) then shrink in exact proportion when this surface is a
        // smaller preview — picker pager, the raised customize preview, editor — so
        // each style stays a scaled-down screenshot of the real lock screen at any
        // size. (Previously only hand-picked values were multiplied by a uiScale
        // factor, so styles with fixed spacers/sizes overflowed or crowded in small
        // previews while others shrank cleanly.) state.uiScale remains the caller's
        // own factor and is 1 here; the density carries the width factor.
        val widthScale = (maxWidth.value / 360f).coerceIn(0.35f, 1.12f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density * widthScale, baseDensity.fontScale),
        ) {
            when (state.style) {
                LockScreenLyricsStyle.KLASIK -> ClassicLockStyle(state, callbacks)
                LockScreenLyricsStyle.RAKSASA -> RaksasaLockStyle(state, callbacks)
                LockScreenLyricsStyle.POSTER -> PosterLockStyle(state, callbacks)
                LockScreenLyricsStyle.SINEMA -> SinemaLockStyle(state, callbacks)
                LockScreenLyricsStyle.MINIM -> MinimLockStyle(state, callbacks)
                LockScreenLyricsStyle.PIRINGAN -> PiringanLockStyle(state, callbacks)
                LockScreenLyricsStyle.CUSTOM ->
                    CustomLockStyleContent(
                        state = state,
                        callbacks = callbacks,
                        modifier = Modifier.fillMaxSize(),
                    )
            }
        }
    }
}

/**
 * Preview rendering of the classic style. This mirrors the real lockscreen drawn by
 * the activity — big clock with lock icon/date and the AVYRA pill, the scrolling
 * lyric band between clock and player card with the white karaoke flow, and the
 * very same [LockScreenPlayerCard] — so what the picker/customize previews show is
 * what the lock screen actually draws, at preview scale via density.
 */
@Composable
private fun ClassicLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    val config = state.config
    val s = state.uiScale
    val clockColor = LockStyleColors.parse(config.clockColorHex) ?: Color.White
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = config.backgroundDimPct,
            tintHex = config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                horizontalAlignment = lockAlignment(config.clockAlign),
            ) {
                if (config.showLockIcon) {
                    Icon(
                        imageVector = IosTabIcons.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (config.showDate) {
                    Text(
                        text = state.dateText,
                        color = Color.White,
                        fontSize = (16f * s).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = LockFonts.family(config.clockFont),
                        textAlign = lockTextAlign(config.clockAlign),
                    )
                }
                Text(
                    text = state.timeText,
                    color = clockColor,
                    fontSize = (92f * config.clockSizePct / 100f * s).sp,
                    fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                    fontFamily = LockFonts.family(config.clockFont),
                    textAlign = lockTextAlign(config.clockAlign),
                    letterSpacing = (-2).sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "AVYRA",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 2.6.sp,
                    )
                }
            }
            LockLyricsBand(
                state = state,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                fontSizeSp = 34f * s,
                weight = 750,
                anchorFraction = 0.36f,
                textAlign = TextAlign.Center,
                onLineTap = callbacks.onSeek,
                activeFillColor = Color.White,
                activeBaseColor = Color.White.copy(alpha = 0.45f),
                lyricFontFamily = FontFamily.SansSerif,
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                if (config.showSongCard) {
                    LockScreenPlayerCard(
                        title = state.title,
                        artist = state.artist,
                        artworkUri = state.artworkUri,
                        clock = { state.lyricClock.nowMs },
                        durationMs = state.durationMs,
                        isPlaying = state.isPlaying,
                        onPrevious = callbacks.onPrevious,
                        onPlayPause = callbacks.onPlayPause,
                        onNext = callbacks.onNext,
                        isLiked = state.isLiked,
                        onToggleLike = callbacks.onToggleLike,
                        shuffleEnabled = false,
                        onToggleShuffle = {},
                        sleepActive = false,
                        onCycleSleep = {},
                        nextTitle = null,
                        onSeek = callbacks.onSeek,
                        coverShape = lockCoverShape(config.coverShape),
                    )
                }
                Box(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, top = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LockSwipeHint(withText = true)
                }
            }
        }
    }
}

@Composable
private fun RaksasaLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = state.config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = state.config.backgroundDimPct,
            tintHex = state.config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.timeText,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LockFonts.family(state.config.clockFont),
            )
            Text(text = "  ·  ", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
            if (state.config.showDate) {
                Text(
                    text = state.dateText,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    fontFamily = LockFonts.family(state.config.clockFont),
                )
            }
        }
        LockLyricsBand(
            state = state,
            modifier =
                    Modifier.fillMaxSize().padding(
                        start = 22.dp,
                        end = 22.dp,
                        top = (84f * state.uiScale).dp,
                        bottom = (150f * state.uiScale).dp,
                    ),
            fontSizeSp = 36f * state.uiScale,
            weight = 800,
            anchorFraction = 0.40f,
            activeFillColor = Color.White,
            activeBaseColor = Color.White.copy(alpha = 0.45f),
            textAlign = TextAlign.Start,
            onLineTap = callbacks.onSeek,
        )
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = (17f * state.uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.artist,
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = (14f * state.uiScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.config.showSongCard) {
                    LockTransport(state = state, callbacks = callbacks, circlePlay = true)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LockSeekProgress(state = state, callbacks = callbacks, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LockSwipeHint(withText = false)
            }
        }
    }
}

@Composable
private fun PosterLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    val config = state.config
    val clockFont = LockFonts.family(config.clockFont)
    val clockColor = LockStyleColors.parse(config.clockColorHex) ?: Color.White
    val accent = MaterialTheme.colorScheme.primary
    val timeParts =
        state.timeText.split(".", ":").map { part -> part.filter { it.isDigit() } }.filter { it.isNotEmpty() }
    val hourPart = timeParts.getOrNull(0) ?: state.timeText
    val minutePart = timeParts.getOrNull(1) ?: ""
    val clockSize = 100f * config.clockSizePct / 100f * state.uiScale
    val currentLine = state.lines.getOrNull(state.activeLineIndex)
    val previousLine = state.lines.getOrNull(state.activeLineIndex - 1)
    val nextLine = state.lines.getOrNull(state.activeLineIndex + 1)
    val elapsedText by
        remember(state.lyricClock) {
            derivedStateOf { formatClock(state.lyricClock.nowMs) }
        }
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = config.backgroundDimPct,
            tintHex = config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        // Giant outlined echo of the sung line behind the content, like the reference poster.
        currentLine?.let { line ->
            if (line.text.isNotBlank()) {
                Text(
                    text = line.text.take(2),
                    color = Color.White.copy(alpha = 0.10f),
                    style =
                        TextStyle(
                            fontSize = (210f * state.uiScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = clockFont,
                            drawStyle = Stroke(width = 2f),
                        ),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = 30.dp),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        ) {
            Spacer(modifier = Modifier.height(44.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SEDANG DIPUTAR",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    fontFamily = clockFont,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (config.showDate) {
                    Text(
                        text = state.dateText,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontFamily = clockFont,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hourPart,
                        color = clockColor,
                        fontSize = clockSize.sp,
                        fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                        fontFamily = clockFont,
                        letterSpacing = (-2).sp,
                        maxLines = 1,
                    )
                    Text(
                        text = minutePart,
                        color = clockColor,
                        style =
                            TextStyle(
                                fontSize = clockSize.sp,
                                fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                                fontFamily = clockFont,
                                drawStyle = Stroke(width = 2.2f),
                            ),
                        maxLines = 1,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.width((150f * state.uiScale).dp),
                ) {
                    Box(modifier = Modifier.size((150f * state.uiScale).dp)) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .size((136f * state.uiScale).dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A0A0C))
                                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.Center)
                                        .size((112f * state.uiScale).dp)
                                        .clip(CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.CenterStart)
                                    .size((120f * state.uiScale).dp)
                                    .clip(lockCoverShape(config.coverShape))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF2A2F3D), Color(0xFF101218)))),
                        ) {
                            if (state.coverBitmap != null) {
                                Image(
                                    bitmap = state.coverBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else if (state.artworkUri != null) {
                                AsyncImage(
                                    model = state.artworkUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(text = "♪", color = Color.White.copy(alpha = 0.8f), fontSize = 28.sp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.artist,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(26.dp))
            // Fixed lyric slots + animateContentSize: the three lyric rows keep constant
            // heights and size changes glide instead of jumping (the Klasik band glides via
            // its measured slots + transition Animatable). No underline on the active line,
            // matching Klasik, and a plain FADE entrance so the karaoke fill reads as one
            // continuous sweep instead of sliding in from the side.
            Column(
                modifier =
                    Modifier.fillMaxWidth().animateContentSize(tween(300, easing = IosEasingStandard)),
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                    if (previousLine != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(18.dp)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(accent),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = previousLine.text,
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = clockFont,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (currentLine != null) {
                    LockFlowingLine(
                        state = state,
                        lineIndex = state.activeLineIndex,
                        modifier =
                            Modifier.clickable { callbacks.onSeek(currentLine.timeMs.coerceAtLeast(0L)) },
                        fontSize = (30f * state.uiScale).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = clockFont,
                        maxLines = 2,
                        filledColor = Color.White,
                        baseColor = Color.White.copy(alpha = 0.45f),
                        entrance = LockLyricEntrance.FADE,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Box(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    if (nextLine != null) {
                        Column {
                            Text(
                                text = "SELANJUTNYA",
                                color = accent.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.5.sp,
                                fontFamily = clockFont,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = nextLine.text,
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 17.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = clockFont,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (config.showSongCard) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .liquidGlass(shape = RoundedCornerShape(28.dp), tintAlpha = 0.35f)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size((44f * state.uiScale).dp)
                                .clip(lockCoverShape(config.coverShape))
                                .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        if (state.coverBitmap != null) {
                            Image(
                                bitmap = state.coverBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (state.artworkUri != null) {
                            AsyncImage(
                                model = state.artworkUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$elapsedText · ${state.artist}",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((3f * state.uiScale).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        listOf(10, 18, 26, 14, 30, 22, 34, 18, 28, 12, 24, 32)
                            .forEach { barHeight ->
                                Box(
                                    Modifier
                                        .width((2.5f * state.uiScale).dp)
                                        .height((barHeight * state.uiScale).dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.85f)),
                                )
                            }
                    }
                    Box(
                        modifier =
                            Modifier
                                .size((46f * state.uiScale).dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = callbacks.onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector =
                                if (state.isPlaying) {
                                    IosTabIcons.PauseFill
                                } else {
                                    IosTabIcons.PlayFill
                                },
                            contentDescription = null,
                            tint = Color(0xFF14161C),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            LockSwipeHint(withText = true, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SinemaLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    val config = state.config
    val clockFont = LockFonts.family(config.clockFont)
    val clockColor = LockStyleColors.parse(config.clockColorHex) ?: Color.White
    val currentLine = state.lines.getOrNull(state.activeLineIndex)
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = config.backgroundDimPct,
            tintHex = config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(40.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (config.showLockIcon) {
                    Icon(
                        imageVector = IosTabIcons.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = state.timeText,
                    color = clockColor,
                    fontSize = (34f * config.clockSizePct / 100f * state.uiScale).sp,
                    fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                    fontFamily = clockFont,
                )
                if (config.showDate) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.dateText.uppercase(),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        fontFamily = clockFont,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (state.coverBitmap != null) {
                    Image(
                        bitmap = state.coverBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (state.artworkUri != null) {
                    AsyncImage(
                        model = state.artworkUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1D2230), Color(0xFF0A0B10)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = "♪", color = Color.White.copy(alpha = 0.45f), fontSize = (44f * state.uiScale).sp)
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.45f)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f),
                                    ),
                                ),
                            ),
                )
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 18.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.artist,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (currentLine != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LockFlowingLine(
                            state = state,
                            lineIndex = state.activeLineIndex,
                            fontSize = (15f * state.uiScale).sp,
                            fontFamily = clockFont,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            filledColor = Color.White,
                            baseColor = Color.White.copy(alpha = 0.45f),
                            entrance = LockLyricEntrance.RISE,
                        )
                    }
                }
            }
            if (config.showSongCard) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LockSeekProgress(state = state, callbacks = callbacks, modifier = Modifier.fillMaxWidth(), showTimes = true)
                    LockTransport(
                        state = state,
                        callbacks = callbacks,
                        circlePlay = false,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
            LockSwipeHint(withText = true, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun MinimLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    val config = state.config
    val clockFont = LockFonts.family(config.clockFont)
    val clockColor = LockStyleColors.parse(config.clockColorHex) ?: Color.White
    val currentLine = state.lines.getOrNull(state.activeLineIndex)
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = config.backgroundDimPct,
            tintHex = config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(112.dp))
            if (config.showDate) {
                Text(
                    text = state.dateText,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 15.sp,
                    fontFamily = clockFont,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = state.timeText,
                color = clockColor,
                fontSize = (88f * config.clockSizePct / 100f * state.uiScale).sp,
                fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                fontFamily = clockFont,
                letterSpacing = (-1).sp,
                maxLines = 1,
            )
            if (currentLine != null) {
                Spacer(modifier = Modifier.height(26.dp))
                LockFlowingLine(
                    state = state,
                    lineIndex = state.activeLineIndex,
                    modifier =
                        Modifier.clickable { callbacks.onSeek(currentLine.timeMs.coerceAtLeast(0L)) },
                    fontSize = (17f * state.uiScale).sp,
                    fontFamily = clockFont,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    filledColor = Color.White,
                    baseColor = Color.White.copy(alpha = 0.45f),
                    entrance = LockLyricEntrance.ZOOM,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (config.showSongCard) {
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = callbacks.onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector =
                            if (state.isPlaying) IosTabIcons.PauseFill else IosTabIcons.PlayFill,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LockSeekProgress(state = state, callbacks = callbacks, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            LockSwipeHint(withText = false)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PiringanLockStyle(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks,
) {
    val config = state.config
    val clockFont = LockFonts.family(config.clockFont)
    val clockColor = LockStyleColors.parse(config.clockColorHex) ?: Color.White
    val currentLine = state.lines.getOrNull(state.activeLineIndex)
    val nextLine = state.lines.getOrNull(state.activeLineIndex + 1)
    Box(modifier = Modifier.fillMaxSize()) {
        LockBackground(
            backgroundType = config.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = config.backgroundDimPct,
            tintHex = config.backgroundTintHex,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(42.dp))
            if (config.showDate) {
                Text(
                    text = state.dateText,
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 14.sp,
                    fontFamily = clockFont,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = state.timeText,
                color = clockColor,
                fontSize = (42f * config.clockSizePct / 100f * state.uiScale).sp,
                fontWeight = FontWeight(config.clockWeight.coerceIn(100, 900)),
                fontFamily = clockFont,
                maxLines = 1,
            )
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // Vinyl disc: grooves + centre artwork, rotating with the playback position.
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                rotationZ =
                                    if (config.motionFollow) {
                                        (state.lyricClock.nowMs / 28f) % 360f
                                    } else {
                                        0f
                                    }
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0xFF1A1A1E),
                                        Color(0xFF050506),
                                    ),
                                ),
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize(0.84f)
                                .clip(CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.07f), CircleShape),
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize(0.66f)
                                .clip(CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.07f), CircleShape),
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize(0.54f)
                                .clip(lockCoverShape(config.coverShape))
                                .background(Color.White.copy(alpha = 0.08f)),
                    ) {
                        if (state.coverBitmap != null) {
                            Image(
                                bitmap = state.coverBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (state.artworkUri != null) {
                            AsyncImage(
                                model = state.artworkUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                // Decorative vertical rail with a knob, like the reference puck slider.
                Box(
                    modifier = Modifier.align(Alignment.CenterEnd).height(230.dp).width(20.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .width(3.dp)
                                .fillMaxHeight(0.92f)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.32f)),
                    )
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = 14.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1B2432))
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.9f)),
                        )
                    }
                }
            }
            if (currentLine != null) {
                LockFlowingLine(
                    state = state,
                    lineIndex = state.activeLineIndex,
                    modifier =
                        Modifier
                            .padding(horizontal = 12.dp)
                            .clickable { callbacks.onSeek(currentLine.timeMs.coerceAtLeast(0L)) },
                    fontSize = (20f * state.uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = clockFont,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    filledColor = Color.White,
                    baseColor = Color.White.copy(alpha = 0.45f),
                    entrance = LockLyricEntrance.SLIDE,
                )
            }
            if (nextLine != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nextLine.text,
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = clockFont,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = state.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = state.artist,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (config.showSongCard) {
                Spacer(modifier = Modifier.height(12.dp))
                LockSeekProgress(state = state, callbacks = callbacks, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                LockTransport(
                    state = state,
                    callbacks = callbacks,
                    circlePlay = false,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
            LockSwipeHint(withText = false)
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

/**
 * Renderer for the freeform "Gaya saya" style: each element is placed by its stored fractions.
 * [uiScale] shrinks text inside the smaller editor preview so proportions match the real screen.
 */
@Composable
internal fun CustomLockStyleContent(
    state: LockStyleUiState,
    callbacks: LockStyleCallbacks = LockStyleCallbacks(),
    modifier: Modifier = Modifier,
    uiScale: Float = 1f,
    interactive: Boolean = true,
) {
    val custom = state.custom
    val effectiveUiScale = uiScale * state.uiScale
    BoxWithConstraints(modifier = modifier) {
        LockBackground(
            backgroundType = custom.backgroundType,
            blurredBitmap = state.blurredBitmap,
            coverBitmap = state.coverBitmap,
            dimPct = custom.dimPct,
            tintHex = custom.tintHex,
            modifier = Modifier.fillMaxSize(),
        )
        val currentLine = state.lines.getOrNull(state.activeLineIndex)
        val nextLine = state.lines.getOrNull(state.activeLineIndex + 1)
        custom.elements.forEach { element ->
            val elementWidth = maxWidth * lockElementWidthFraction(element.type)
            val elementFont = LockFonts.family(element.font)
            val elementColor = LockStyleColors.parse(element.colorHex) ?: Color.White
            val align = lockTextAlign(element.alignH)
            val elementModifier =
                Modifier
                    .offset(x = maxWidth * element.x, y = maxHeight * element.y)
                    .width(elementWidth)
                    .then(
                        if (interactive && element.type == LockElementType.LIRIK && currentLine != null) {
                            Modifier.clickable {
                                callbacks.onSeek(currentLine.timeMs.coerceAtLeast(0L))
                            }
                        } else {
                            Modifier
                        },
                    )
            Box(modifier = elementModifier) {
                when (element.type) {
                    LockElementType.JAM ->
                        Text(
                            text = state.timeText,
                            color = elementColor,
                            fontSize = (72f * element.sizeScale * effectiveUiScale).sp,
                            fontWeight = FontWeight(element.weight.coerceIn(100, 900)),
                            fontFamily = elementFont,
                            textAlign = align,
                            letterSpacing = (-1).sp,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    LockElementType.TANGGAL ->
                        Text(
                            text = state.dateText,
                            color = elementColor.copy(alpha = 0.85f),
                            fontSize = (17f * element.sizeScale * effectiveUiScale).sp,
                            fontWeight = FontWeight(element.weight.coerceIn(100, 900)),
                            fontFamily = elementFont,
                            textAlign = align,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    LockElementType.SAMPUL ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(lockCoverShape(state.config.coverShape))
                                    .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            if (state.coverBitmap != null) {
                                Image(
                                    bitmap = state.coverBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else if (state.artworkUri != null) {
                                AsyncImage(
                                    model = state.artworkUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "♪",
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontSize = (30f * effectiveUiScale).sp,
                                    )
                                }
                            }
                        }
                    LockElementType.JUDUL ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = lockAlignment(element.alignH),
                        ) {
                            Text(
                                text = state.title,
                                color = elementColor,
                                fontSize = (19f * element.sizeScale * effectiveUiScale).sp,
                                fontWeight = FontWeight(element.weight.coerceIn(100, 900)),
                                fontFamily = elementFont,
                                textAlign = align,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = state.artist,
                                color = elementColor.copy(alpha = 0.72f),
                                fontSize = (14f * element.sizeScale * effectiveUiScale).sp,
                                fontWeight = FontWeight(500),
                                fontFamily = elementFont,
                                textAlign = align,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    LockElementType.LIRIK ->
                        LockFlowingLine(
                            state = state,
                            lineIndex = state.activeLineIndex,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = (27f * element.sizeScale * effectiveUiScale).sp,
                            fontWeight = FontWeight(element.weight.coerceIn(100, 900)),
                            fontFamily = elementFont,
                            textAlign = align,
                            maxLines = 3,
                            filledColor = elementColor,
                            baseColor = elementColor.copy(alpha = 0.45f),
                            entrance = LockLyricEntrance.RISE,
                        )
                    LockElementType.BERIKUTNYA ->
                        Text(
                            text = nextLine?.text.orEmpty(),
                            color = elementColor.copy(alpha = 0.58f),
                            fontSize = (22f * element.sizeScale * effectiveUiScale).sp,
                            fontWeight = FontWeight(element.weight.coerceIn(100, 900)),
                            fontFamily = elementFont,
                            textAlign = align,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                }
            }
        }
    }
}
