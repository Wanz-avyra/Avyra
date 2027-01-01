/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.listener_level
import com.metrolist.shared.generated.resources.listener_rank_current
import com.metrolist.shared.generated.resources.listener_rank_gain
import com.metrolist.shared.generated.resources.listener_rank_how_minute
import com.metrolist.shared.generated.resources.listener_rank_how_song
import com.metrolist.shared.generated.resources.listener_rank_how_title
import com.metrolist.shared.generated.resources.listener_rank_requirement
import com.metrolist.shared.generated.resources.listener_rank_level_xp
import com.metrolist.shared.generated.resources.listener_rank_max
import com.metrolist.shared.generated.resources.listener_rank_xp_needed
import com.metrolist.shared.generated.resources.listener_ranks_subtitle
import com.metrolist.shared.generated.resources.listener_ranks_title
import com.metrolist.shared.generated.resources.listener_total_xp
import com.metrolist.shared.generated.resources.listener_xp_next
import com.metrolist.shared.listener.ListenerLevelProgress
import com.metrolist.shared.listener.ListenerLevels
import com.metrolist.shared.ui.icons.EmojiEvents
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.ScrollReveal
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat
import java.util.Locale
import com.metrolist.shared.ui.components.GlassIconButton
import com.metrolist.shared.ui.icons.IosTabIcons

/** Emblem badge + accent tint for one listening title tier (index matches [ListenerLevels.titleIndex]). */
internal data class ListenerTierStyle(
    val emblemRes: Int,
    val frameRes: Int,
    val color: Color,
)

/** One emblem per listening rank, from first listen to legend. */
internal val ListenerTierStyles =
    listOf(
        ListenerTierStyle(R.drawable.rank_emblem_0, R.drawable.rank_frame_0, Color(0xFFC3CAD8)),
        ListenerTierStyle(R.drawable.rank_emblem_1, R.drawable.rank_frame_1, Color(0xFF45C8F0)),
        ListenerTierStyle(R.drawable.rank_emblem_2, R.drawable.rank_frame_2, Color(0xFFE14FD8)),
        ListenerTierStyle(R.drawable.rank_emblem_3, R.drawable.rank_frame_3, Color(0xFF4D7CF0)),
        ListenerTierStyle(R.drawable.rank_emblem_4, R.drawable.rank_frame_4, Color(0xFF8B5CF6)),
        ListenerTierStyle(R.drawable.rank_emblem_5, R.drawable.rank_frame_5, Color(0xFFE08A3C)),
        ListenerTierStyle(R.drawable.rank_emblem_6, R.drawable.rank_frame_6, Color(0xFFF2C14E)),
        ListenerTierStyle(R.drawable.rank_emblem_7, R.drawable.rank_frame_7, Color(0xFFF43F5E)),
    )

internal data class RankFrameAperture(
    val widthFraction: Float,
    val heightFraction: Float,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
)

/**
 * Pixel-measured inner transparent ellipse of each rank_frame_0..7 drawable so profile
 * photos fill every circular and oval tier border edge-to-edge without gaps or clipping.
 */
internal val RankFrameApertures =
    listOf(
        RankFrameAperture(0.818f, 0.808f, +0.000f, -0.004f), // #0
        RankFrameAperture(0.738f, 0.718f, -0.006f, +0.024f), // #1
        RankFrameAperture(0.726f, 0.680f, +0.002f, +0.032f), // #2
        RankFrameAperture(0.625f, 0.492f, -0.034f, -0.016f), // #3
        RankFrameAperture(0.625f, 0.604f, +0.049f, +0.022f), // #4
        RankFrameAperture(0.605f, 0.535f, +0.003f, +0.024f), // #5
        RankFrameAperture(0.628f, 0.510f, -0.008f, +0.012f), // #6
        RankFrameAperture(0.576f, 0.448f, -0.028f, -0.014f), // #7
    )

/** True ellipse clip shape (unlike RoundedCornerShape(50), which creates a stadium pill). */
internal val RankFrameOvalShape =
    GenericShape { size, _ ->
        addOval(Rect(0f, 0f, size.width, size.height))
    }

/**
 * Legacy single-fraction fallback kept for reference.
 */
internal val RankFrameAvatarFractions =
    listOf(0.82f, 0.74f, 0.72f, 0.62f, 0.62f, 0.60f, 0.62f, 0.57f)

private fun xpText(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

private fun rankPercent(fraction: Float): String {
    val displayed = if (fraction >= 1f) 1f else fraction.coerceIn(0f, 0.99f)
    return NumberFormat.getPercentInstance(Locale.getDefault()).format(displayed.toDouble())
}

/** The current rank leads a connected ladder of all listening tiers. */
@Composable
internal fun ListenerRanksScreen(
    progress: ListenerLevelProgress,
    onBack: () -> Unit,
) {
    val bottomInset = LocalMiniPlayerBottomInset.current
    val currentTier = ListenerLevels.titleIndex(progress.level)
    val currentStyle = ListenerTierStyles[currentTier]
    val totalXp = ListenerLevels.cumulativeXpToLevel(progress.level) + progress.xpIntoLevel
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(colors.background, currentStyle.color, 0.10f),
                            colors.background,
                            colors.background,
                        ),
                    ),
                ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    onClick = onBack,
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh, CircleShape)
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.55f), CircleShape)) {
                    Icon(
                        IosTabIcons.ChevronLeft,
                        contentDescription = stringResource(Res.string.back),
                        tint = colors.onSurface,
                    )
                }
                Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(
                        text = stringResource(Res.string.listener_ranks_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(Res.string.listener_ranks_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = bottomInset + 28.dp),
            ) {
                item(key = "hero") {
                    ScrollReveal(modifier = Modifier.padding(bottom = 22.dp)) {
                        HeroRankCard(progress = progress, tier = currentTier, style = currentStyle, totalXp = totalXp)
                    }
                }
                items(ListenerLevels.MAX_LEVEL, key = { "tier_$it" }) { tier ->
                    ScrollReveal {
                        RankTierRow(
                            tier = tier,
                            progress = progress,
                            currentTier = currentTier,
                            isLast = tier == ListenerLevels.MAX_LEVEL - 1,
                        )
                    }
                }
                item(key = "xp_rules") {
                    ScrollReveal(modifier = Modifier.padding(top = 16.dp)) {
                        RankXpRulesCard()
                    }
                }
                item(key = "ladder_total") {
                    RankLadderTotal(modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroRankCard(
    progress: ListenerLevelProgress,
    tier: Int,
    style: ListenerTierStyle,
    totalXp: Long,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    val atMax = progress.level >= ListenerLevels.MAX_LEVEL
    val accent = rankAccent(style.color, colors.surfaceContainerHigh)
    val heroBrush =
        Brush.linearGradient(
            listOf(
                lerp(colors.surfaceContainerHigh, style.color, 0.10f),
                colors.surfaceContainerHigh,
                lerp(colors.surfaceContainerHigh, style.color, 0.04f),
            ),
        )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, style.color.copy(alpha = 0.34f)),
    ) {
        Box(modifier = Modifier.background(heroBrush)) {
            RankHeroAtmosphere(accent = accent, modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RankCurrentBadge(accent = style.color, surface = colors.surfaceContainerHigh)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(Res.string.listener_level, progress.level),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier =
                        Modifier.graphicsLayer {
                            // The rank medallion floats as a 3D display, matching the new
                            // 3D banner language of the profile and home hero.
                            rotationX = 8f
                            rotationY = -12f
                            cameraDistance = 30f * density
                        },
                ) {
                    HeroRankEmblem(style = style, accent = accent)
                }
                Spacer(Modifier.height(6.dp))
                RankTitle(
                    title = stringResource(LevelTitles[tier]),
                    tier = tier,
                    style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.sp),
                    surface = colors.surfaceContainerHigh,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.listener_total_xp, xpText(totalXp)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(20.dp))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.17f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text =
                            if (atMax) {
                                stringResource(Res.string.listener_rank_max)
                            } else {
                                stringResource(
                                    Res.string.listener_xp_next,
                                    progress.level + 1,
                                    xpText((progress.xpForNextLevel - progress.xpIntoLevel).coerceAtLeast(0)),
                                )
                            },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = rankPercent(progress.fraction),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RankTierRow(
    tier: Int,
    progress: ListenerLevelProgress,
    currentTier: Int,
    isLast: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val style = ListenerTierStyles[tier]
    val level = tier + 1
    val isCurrent = tier == currentTier
    val unlocked = progress.level >= level
    val shape = RoundedCornerShape(24.dp)
    val cardColor = if (isCurrent) lerp(colors.surfaceContainerHigh, style.color, 0.09f) else colors.surfaceContainer
    val accent = rankAccent(style.color, cardColor)
    val railColor =
        when {
            isCurrent -> style.color.copy(alpha = 0.42f)
            unlocked -> style.color.copy(alpha = 0.60f)
            else -> colors.outlineVariant.copy(alpha = 0.48f)
        }

    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(
            modifier = Modifier.width(48.dp).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (unlocked) style.color.copy(alpha = 0.13f) else colors.surfaceContainerHigh, CircleShape)
                        .border(
                            if (isCurrent) 1.5.dp else 1.dp,
                            if (unlocked) style.color.copy(alpha = if (isCurrent) 0.78f else 0.48f) else colors.outlineVariant.copy(alpha = 0.58f),
                            CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(style.emblemRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(41.dp).alpha(if (unlocked) 1f else 0.52f),
                )
            }
            if (!isLast) {
                Box(modifier = Modifier.width(2.dp).weight(1f).background(railColor))
            }
        }

        Surface(
            modifier = Modifier.weight(1f).padding(start = 12.dp, bottom = if (isLast) 0.dp else 10.dp),
            shape = shape,
            color = cardColor,
            border =
                BorderStroke(
                    if (isCurrent) 1.5.dp else 1.dp,
                    if (isCurrent) style.color.copy(alpha = 0.70f) else colors.outlineVariant.copy(alpha = 0.42f),
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier =
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(style.color.copy(alpha = if (unlocked) 0.15f else 0.07f), CircleShape)
                                .border(1.dp, accent.copy(alpha = if (unlocked) 0.40f else 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(style.emblemRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(28.dp).alpha(if (unlocked) 1f else 0.5f),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        RankTitle(
                            title = stringResource(LevelTitles[tier]),
                            tier = tier,
                            style = MaterialTheme.typography.titleMedium,
                            surface = cardColor,
                            unlocked = unlocked,
                        )
                        Text(
                            text = stringResource(Res.string.listener_level, level),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    when {
                        isCurrent -> RankCurrentBadge(accent = style.color, surface = cardColor)
                        unlocked ->
                            Box(
                                modifier = Modifier.size(28.dp).background(accent.copy(alpha = 0.13f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(IosTabIcons.Check, null, tint = accent, modifier = Modifier.size(17.dp))
                            }
                        else ->
                            Box(
                                modifier = Modifier.size(28.dp).background(colors.surfaceContainerHigh, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(MetrolistIcons.Rounded.Lock, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                    }
                }

                // Spec sheet: every rank states exactly what it takes — total XP to reach it
                // and the extra XP demanded by the previous step.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.outlineVariant.copy(alpha = 0.30f)),
                )

                RankSpecRow(
                    icon = MetrolistIcons.Outlined.EmojiEvents,
                    text = stringResource(Res.string.listener_rank_requirement, xpText(ListenerLevels.cumulativeXpToLevel(level))),
                    accent = accent,
                    enabled = unlocked,
                )
                if (level > 1) {
                    RankSpecRow(
                        icon = MetrolistIcons.AutoMirrored.Outlined.TrendingUp,
                        text = stringResource(Res.string.listener_rank_gain, xpText(ListenerLevels.requiredXpForLevel(level - 1))),
                        accent = accent,
                        enabled = unlocked,
                    )
                }

                if (isCurrent && level < ListenerLevels.MAX_LEVEL) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = accent,
                        trackColor = accent.copy(alpha = 0.17f),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    Text(
                        text = stringResource(Res.string.listener_rank_xp_needed, xpText((progress.xpForNextLevel - progress.xpIntoLevel).coerceAtLeast(0))),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RankSpecRow(
    icon: ImageVector,
    text: String,
    accent: Color,
    enabled: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (enabled) 0.13f else 0.07f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (enabled) accent else colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RankCurrentBadge(
    accent: Color,
    surface: Color,
) {
    val shape = RoundedCornerShape(50)
    val badgeAccent = rankAccent(accent, surface)
    Row(
        modifier =
            Modifier
                .clip(shape)
                .background(accent.copy(alpha = 0.13f), shape)
                .border(1.dp, accent.copy(alpha = 0.32f), shape)
                .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.size(5.dp).background(badgeAccent, CircleShape))
        Text(
            text = stringResource(Res.string.listener_rank_current),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroRankEmblem(
    style: ListenerTierStyle,
    accent: Color,
) {
    Box(modifier = Modifier.size(142.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            val ringRadius = radius * 0.78f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        listOf(style.color.copy(alpha = 0.26f), style.color.copy(alpha = 0.08f), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.26f),
                radius = radius * 0.93f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = accent.copy(alpha = 0.18f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawArc(
                color = accent.copy(alpha = 0.76f),
                startAngle = 205f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = accent.copy(alpha = 0.46f),
                startAngle = 25f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(accent.copy(alpha = 0.80f), radius = 2.dp.toPx(), center = Offset(center.x, center.y - radius * 0.93f))
            drawCircle(accent.copy(alpha = 0.55f), radius = 1.5.dp.toPx(), center = Offset(center.x, center.y + radius * 0.93f))
        }
        Image(
            painter = painterResource(style.emblemRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(116.dp),
        )
    }
}

@Composable
private fun RankHeroAtmosphere(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.91f, size.height * 0.31f)
        val radius = size.minDimension * 0.36f
        listOf(0.78f, 1f, 1.22f).forEachIndexed { index, scale ->
            drawCircle(
                color = accent.copy(alpha = 0.10f - index * 0.02f),
                radius = radius * scale,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        listOf(
            Offset(0.12f, 0.30f) to 2.2f,
            Offset(0.20f, 0.64f) to 1.4f,
            Offset(0.80f, 0.16f) to 1.8f,
            Offset(0.87f, 0.68f) to 2f,
        ).forEach { (point, dotRadius) ->
            val position = Offset(size.width * point.x, size.height * point.y)
            drawCircle(accent.copy(alpha = 0.38f), radius = dotRadius.dp.toPx(), center = position)
        }
    }
}

@Composable
private fun RankLadderTotal(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(MetrolistIcons.Outlined.EmojiEvents, null, tint = colors.primary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.listener_total_xp, xpText(ListenerLevels.cumulativeXpToLevel(ListenerLevels.MAX_LEVEL))),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RankXpRulesCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.42f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(width = 4.dp, height = 16.dp)
                        .background(Brush.verticalGradient(listOf(colors.primary, colors.tertiary)), RoundedCornerShape(2.dp)),
                )
                Text(
                    text = stringResource(Res.string.listener_rank_how_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                )
            }
            RankSpecRow(
                icon = MetrolistIcons.Filled.MusicNote,
                text = stringResource(Res.string.listener_rank_how_song, xpText(ListenerLevels.XP_PER_SONG)),
                accent = colors.primary,
                enabled = true,
            )
            RankSpecRow(
                icon = MetrolistIcons.Filled.Headphones,
                text = stringResource(Res.string.listener_rank_how_minute, xpText(ListenerLevels.XP_PER_MINUTE)),
                accent = colors.tertiary,
                enabled = true,
            )
        }
    }
}

@Composable
internal fun RankTitle(
    title: String,
    tier: Int,
    style: TextStyle,
    surface: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    unlocked: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val safeTier = tier.coerceIn(0, ListenerTierStyles.lastIndex)
    val palette = rankNamePalette(safeTier).map { color ->
        val adjusted = rankAccent(color, surface, minimumContrast = 4.5f)
        if (unlocked) adjusted else lerp(adjusted, colors.onSurfaceVariant, 0.42f)
    }
    val accent = palette[1]
    val effect = if (unlocked) 1f else 0.45f
    val titleStyle = style.copy(fontWeight = FontWeight.ExtraBold)
    val padding = if (safeTier >= 4) 8.dp else 4.dp
    Box(modifier = modifier, contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        if (safeTier >= 3) {
            Text(
                text = title,
                style = titleStyle.copy(shadow = Shadow(accent.copy(alpha = (0.22f + safeTier * 0.055f) * effect), blurRadius = (10f + safeTier * 3f))),
                color = accent.copy(alpha = 0.08f * effect),
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = padding).clearAndSetSemantics {},
            )
        }
        Text(
            text = title,
            style = titleStyle.copy(
                brush = Brush.horizontalGradient(palette),
                shadow = Shadow(accent.copy(alpha = (0.20f + safeTier * 0.075f) * effect), offset = Offset(0f, 1.5f), blurRadius = (3f + safeTier * 2.5f)),
            ),
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = padding),
        )
        if (safeTier >= 4) {
            Canvas(modifier = Modifier.matchParentSize().clearAndSetSemantics {}) {
                val strength = (0.28f + (safeTier - 4) * 0.15f) * effect
                val points = listOf(
                    Triple(0.035f, 0.28f, 2.1f),
                    Triple(0.96f, 0.70f, 2.7f),
                    Triple(0.93f, 0.18f, 1.5f),
                    Triple(0.08f, 0.82f, 1.3f),
                ).take(if (safeTier >= 6) 4 else 2)
                points.forEachIndexed { index, (x, y, radiusDp) ->
                    val point = Offset(size.width * x, size.height * y)
                    val radius = radiusDp.dp.toPx()
                    val sparkle = if (index % 2 == 0) palette.first() else palette.last()
                    drawLine(sparkle.copy(alpha = strength), Offset(point.x - radius, point.y), Offset(point.x + radius, point.y), 1.dp.toPx(), StrokeCap.Round)
                    drawLine(sparkle.copy(alpha = strength), Offset(point.x, point.y - radius), Offset(point.x, point.y + radius), 1.dp.toPx(), StrokeCap.Round)
                    if (safeTier == 7) drawCircle(sparkle.copy(alpha = strength * 0.6f), 1.dp.toPx(), point)
                }
            }
        }
    }
}

private fun rankNamePalette(tier: Int): List<Color> =
    when (tier.coerceIn(0, ListenerTierStyles.lastIndex)) {
        0 -> listOf(Color(0xFFB8C4DA), Color(0xFFE9EEF7), Color(0xFF96A7C5))
        1 -> listOf(Color(0xFF48CAE4), Color(0xFF8CF2E6), Color(0xFF4D9FEF))
        2 -> listOf(Color(0xFFF36BD0), Color(0xFFE59BFF), Color(0xFF8B78F5))
        3 -> listOf(Color(0xFF4B8CF6), Color(0xFF8BD8FF), Color(0xFF5275EE))
        4 -> listOf(Color(0xFF9A72FF), Color(0xFFE2ADFF), Color(0xFFF06ACC))
        5 -> listOf(Color(0xFFFF8B45), Color(0xFFFFCF7B), Color(0xFFF65D72))
        6 -> listOf(Color(0xFFFFCC57), Color(0xFFFFF0A6), Color(0xFFFF9A42))
        else -> listOf(Color(0xFFFF6179), Color(0xFFFFA4A0), Color(0xFFFFCF73))
    }

private fun rankAccent(
    color: Color,
    surface: Color,
    minimumContrast: Float = 3f,
): Color {
    fun contrast(first: Color, second: Color): Float {
        val a = first.luminance()
        val b = second.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    val target = if (surface.luminance() >= 0.5f) Color.Black else Color.White
    var adjusted = color
    repeat(10) {
        if (contrast(adjusted, surface) >= minimumContrast) return adjusted
        adjusted = lerp(adjusted, target, 0.2f)
    }
    return adjusted
}
