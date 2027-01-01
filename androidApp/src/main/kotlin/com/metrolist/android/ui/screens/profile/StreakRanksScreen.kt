/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.profile

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historyStatisticsSnapshot
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.home_streak_days_label
import com.metrolist.shared.generated.resources.streak_ranks_all_tiers
import com.metrolist.shared.generated.resources.streak_ranks_max_reached
import com.metrolist.shared.generated.resources.streak_ranks_next_progress
import com.metrolist.shared.generated.resources.streak_ranks_preview_badge
import com.metrolist.shared.generated.resources.streak_ranks_rank_label
import com.metrolist.shared.generated.resources.streak_ranks_status_active
import com.metrolist.shared.generated.resources.streak_ranks_status_locked
import com.metrolist.shared.generated.resources.streak_ranks_status_unlocked
import com.metrolist.shared.generated.resources.streak_ranks_subtitle
import com.metrolist.shared.generated.resources.streak_ranks_tap_hint
import com.metrolist.shared.generated.resources.streak_ranks_tip_body
import com.metrolist.shared.generated.resources.streak_ranks_tip_title
import com.metrolist.shared.generated.resources.streak_ranks_title
import com.metrolist.shared.generated.resources.streak_ranks_today_goal
import com.metrolist.shared.listener.ListenerStreakTier
import com.metrolist.shared.listener.ListenerStreakTiers
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AnimatedFlame
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.components.obsidianGlassCard
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.Aureon
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.util.Calendar
import com.metrolist.shared.ui.components.GlassIconButton
import com.metrolist.shared.ui.icons.IosTabIcons

/**
 * Dedicated Obsidian Liquid Glass page showcasing all 5 ranked realistic streak flames,
 * live interactive flame preview, progress to the next tier, and today's listening goal.
 */
@Composable
fun StreakRanksScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val bottomInset = LocalMiniPlayerBottomInset.current
    val streak = Settings.shared.listenerStreak
    val allTiers = remember { ListenerStreakTiers.allTiers }
    val currentTier = remember(streak) { ListenerStreakTiers.tierFor(streak) }
    val nextTier = remember(currentTier) { ListenerStreakTiers.nextTierAfter(currentTier) }

    // Allow users to tap any rank card to live-preview its flame in the hero spotlight.
    var previewLevel by remember { mutableStateOf<Int?>(null) }
    val heroTier = remember(previewLevel, currentTier) {
        allTiers.firstOrNull { it.level == previewLevel } ?: currentTier
    }
    val isPreviewing = previewLevel != null && previewLevel != currentTier.level
    val heroGlowColor by animateColorAsState(
        targetValue = heroTier.color,
        animationSpec = tween(durationMillis = 360),
        label = "streakHeroGlow",
    )

    val database: MusicDatabase = koinInject()
    var todayMinutes by remember { mutableIntStateOf(0) }
    LaunchedEffect(database) {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        todayMinutes =
            runCatching {
                database.historyStatisticsSnapshot(startOfDay, System.currentTimeMillis()).totals.playTimeMs / 60_000L
            }.getOrDefault(0L).toInt()
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@drawBehind
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                0f to heroGlowColor.copy(alpha = 0.20f),
                                0.55f to heroGlowColor.copy(alpha = 0.05f),
                                1f to Color.Transparent,
                                center = Offset(w * 0.5f, h * 0.16f),
                                radius = w * 0.95f,
                            ),
                    )
                },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconButton(
                        onClick = onNavigateBack,
                        modifier =
                            Modifier
                                .size(42.dp)
                                .liquidGlass(CircleShape, tintAlpha = 0.55f)) {
                        Icon(
                            imageVector = IosTabIcons.ChevronLeft,
                            contentDescription = stringResource(Res.string.back),
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.streak_ranks_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(Res.string.streak_ranks_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Hero Spotlight Card
            item(key = "hero") {
                val heroShape = RoundedCornerShape(28.dp)
                Surface(
                    shape = heroShape,
                    color = Color.Transparent,
                    border =
                        BorderStroke(
                            1.2.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    heroGlowColor.copy(alpha = 0.65f),
                                    Color.White.copy(alpha = 0.10f),
                                ),
                            ),
                        ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val w = size.width
                                    val h = size.height
                                    if (w <= 0f || h <= 0f) return@drawBehind
                                    drawRect(
                                        Brush.verticalGradient(
                                            listOf(
                                                Aureon.GlassSurfaceElevated.copy(alpha = 0.90f),
                                                Aureon.GlassSurface.copy(alpha = 0.95f),
                                            ),
                                        ),
                                    )
                                    drawRect(
                                        Brush.radialGradient(
                                            0f to heroGlowColor.copy(alpha = 0.30f),
                                            0.55f to heroGlowColor.copy(alpha = 0.08f),
                                            1f to Color.Transparent,
                                            center = Offset(w * 0.5f, h * 0.30f),
                                            radius = w * 0.68f,
                                        ),
                                    )
                                }
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isPreviewing) {
                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(heroGlowColor.copy(alpha = 0.20f))
                                        .border(1.dp, heroGlowColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                                        .clickable { previewLevel = null }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.streak_ranks_preview_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = heroGlowColor,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                        }

                        // Glowing flame chamber
                        Box(
                            modifier =
                                Modifier
                                    .size(132.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                heroGlowColor.copy(alpha = 0.26f),
                                                Color(0xFF0A0C12).copy(alpha = 0.92f),
                                            ),
                                        ),
                                    )
                                    .border(1.2.dp, heroGlowColor.copy(alpha = 0.52f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedFlame(
                                tier = heroTier,
                                modifier = Modifier.size(104.dp),
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = stringResource(Res.string.streak_ranks_rank_label, heroTier.level),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = heroGlowColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(heroTier.titleRes),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = streak.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = stringResource(Res.string.home_streak_days_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // Progress bar toward next rank
                        val nextProgress =
                            if (nextTier == null) {
                                1f
                            } else {
                                val span = (nextTier.minDays - currentTier.minDays).coerceAtLeast(1)
                                ((streak - currentTier.minDays).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                            }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text =
                                    if (nextTier != null) {
                                        stringResource(
                                            Res.string.streak_ranks_next_progress,
                                            (nextTier.minDays - streak).coerceAtLeast(0),
                                            stringResource(nextTier.titleRes),
                                        )
                                    } else {
                                        stringResource(Res.string.streak_ranks_max_reached)
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.12f)),
                            ) {
                                if (nextProgress > 0f) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth(nextProgress)
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(currentTier.color, nextTier?.color ?: currentTier.midColor),
                                                    ),
                                                ),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Today's 15-minute goal chip
                        val todayClamped = todayMinutes.coerceAtMost(15)
                        val todayFraction = (todayMinutes / 15f).coerceIn(0f, 1f)
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.streak_ranks_today_goal, todayClamped),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.10f)),
                            ) {
                                if (todayFraction > 0f) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth(todayFraction)
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(currentTier.color),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section Title
            item(key = "section_title") {
                Column(modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)) {
                    Text(
                        text = stringResource(Res.string.streak_ranks_all_tiers),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(Res.string.streak_ranks_tap_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // All 5 Ranked Flame Cards
            items(items = allTiers, key = { it.level }) { tier ->
                val isCurrent = tier.level == currentTier.level
                val isUnlocked = streak >= tier.minDays || tier.level == 1
                val isSelected = heroTier.level == tier.level
                StreakRankRowCard(
                    tier = tier,
                    streak = streak,
                    isCurrent = isCurrent,
                    isUnlocked = isUnlocked,
                    isSelected = isSelected,
                    onClick = {
                        previewLevel = if (tier.level == currentTier.level) null else tier.level
                    },
                )
            }

            // Tip Card
            item(key = "tip") {
                val tipShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = tipShape,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = tipShape, accent = currentTier.color),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.streak_ranks_tip_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(Res.string.streak_ranks_tip_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakRankRowCard(
    tier: ListenerStreakTier,
    streak: Int,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val daysRemaining = (tier.minDays - streak).coerceAtLeast(0)
    val borderBrush =
        when {
            isSelected ->
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.34f),
                        tier.color.copy(alpha = 0.85f),
                        tier.midColor.copy(alpha = 0.45f),
                    ),
                )
            isCurrent ->
                Brush.linearGradient(
                    listOf(
                        tier.color.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.16f),
                    ),
                )
            else ->
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.05f),
                    ),
                )
        }

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (isSelected || isCurrent) 1.4.dp else 1.dp, borderBrush),
        modifier = Modifier.fillMaxWidth().alpha(if (isUnlocked || isSelected) 1f else 0.72f),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@drawBehind
                        drawRect(
                            Brush.verticalGradient(
                                listOf(
                                    Aureon.GlassSurfaceElevated.copy(alpha = 0.88f),
                                    Aureon.GlassSurface.copy(alpha = 0.94f),
                                ),
                            ),
                        )
                        if (isCurrent || isSelected) {
                            drawRect(
                                Brush.radialGradient(
                                    0f to tier.color.copy(alpha = 0.28f),
                                    0.6f to tier.color.copy(alpha = 0.06f),
                                    1f to Color.Transparent,
                                    center = Offset(w * 0.13f, h * 0.5f),
                                    radius = w * 0.60f,
                                ),
                            )
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    tier.color.copy(alpha = if (isUnlocked || isSelected) 0.26f else 0.12f),
                                    Color(0xFF0A0C12).copy(alpha = 0.94f),
                                ),
                            ),
                        )
                        .border(1.dp, tier.color.copy(alpha = if (isUnlocked || isSelected) 0.52f else 0.24f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedFlame(
                    tier = tier,
                    glow = isUnlocked || isSelected,
                    modifier = Modifier.size(52.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.streak_ranks_rank_label, tier.level),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tier.color,
                    )
                    Text(
                        text = stringResource(tier.rangeRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
                Text(
                    text = stringResource(tier.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val badgeText =
                when {
                    isCurrent -> stringResource(Res.string.streak_ranks_status_active)
                    isUnlocked -> stringResource(Res.string.streak_ranks_status_unlocked)
                    else -> stringResource(Res.string.streak_ranks_status_locked, daysRemaining)
                }
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isCurrent) tier.color.copy(alpha = 0.22f)
                            else if (isUnlocked) Color.White.copy(alpha = 0.10f)
                            else Color.White.copy(alpha = 0.05f),
                        )
                        .border(
                            1.dp,
                            if (isCurrent) tier.color.copy(alpha = 0.72f)
                            else Color.White.copy(alpha = if (isUnlocked) 0.24f else 0.12f),
                            RoundedCornerShape(50),
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isUnlocked && !isCurrent) {
                        Icon(
                            imageVector = IosTabIcons.Check,
                            contentDescription = null,
                            tint = tier.color,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) tier.color else Color.White.copy(alpha = if (isUnlocked) 0.90f else 0.65f),
                    )
                }
            }
        }
    }
}
