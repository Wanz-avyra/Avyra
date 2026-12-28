/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.metrolist.shared.ui.theme.Aureon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.listening.ListeningTracker
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.home_greeting_afternoon
import com.metrolist.shared.generated.resources.home_greeting_evening
import com.metrolist.shared.generated.resources.home_greeting_morning
import com.metrolist.shared.generated.resources.home_greeting_night
import com.metrolist.shared.generated.resources.home_greeting_subtitle
import com.metrolist.shared.generated.resources.listener_level_short
import com.metrolist.shared.generated.resources.listener_streak_days
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.listener.ListenerStreakTier
import com.metrolist.shared.listener.ListenerStreakTiers
import com.metrolist.shared.ui.christmas.ChristmasTheme
import com.metrolist.shared.ui.christmas.ChristmasWinterlandBanner
import com.metrolist.shared.ui.christmas.candyCaneBorder
import com.metrolist.shared.ui.christmas.snowCap
import com.metrolist.shared.ui.components.AnimatedFlame
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historyStatisticsSnapshot
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.home_streak_days_label
import com.metrolist.shared.generated.resources.home_streak_goal
import com.metrolist.shared.generated.resources.shuffle
import org.koin.compose.koinInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import java.util.Calendar
import androidx.compose.ui.graphics.Color
import android.net.Uri
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.metrolist.shared.listener.ListenerLevels
import com.metrolist.android.ui.screens.profile.ListenerTierStyles
import com.metrolist.android.ui.screens.profile.isProfileVideoPath
import com.metrolist.android.ui.components.AnimatedCoverVideo
import com.metrolist.android.ui.screens.profile.RankFrameApertures
import com.metrolist.android.ui.screens.profile.RankFrameOvalShape


private fun greetingForHour(hour: Int) =
    when (hour) {
        in 4..10 -> Res.string.home_greeting_morning
        in 11..14 -> Res.string.home_greeting_afternoon
        in 15..18 -> Res.string.home_greeting_evening
        else -> Res.string.home_greeting_night
    }

private fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

/** Home hero: rank-framed avatar and time-based greeting up top, the streak glass card below. */
@Composable
fun HomeGreeting(
    modifier: Modifier = Modifier,
    onOpenProfile: () -> Unit = {},
    onOpenStreakRanks: () -> Unit = onOpenProfile,
    onShuffle: () -> Unit = {},
    onOpenModeDrawer: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val streak = Settings.shared.listenerStreak
    val tier: ListenerStreakTier = ListenerStreakTiers.tierFor(streak)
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
    val dateText =
        remember {
            SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        }
    val displayName =
        Settings.shared.profileDisplayName
            .ifBlank { Settings.shared.profileUsername }
            .ifBlank { Settings.shared.accountName }
    val avatarPath = Settings.shared.profileAvatarPath
    val accountThumbnail = Settings.shared.accountThumbnail
    val avatarColor = Color(Settings.shared.profileAvatarColor)
    // The profile banner is duplicated onto Home as the hero backdrop, exactly the
    // media the user picked on their profile (image or video, auto-playing).
    val bannerPath = Settings.shared.profileBannerPath
    val tierIndex = ListenerLevels.titleIndex(ListeningTracker.levelProgress().level)
    val frameStyle = ListenerTierStyles[tierIndex]
    val frameAperture = RankFrameApertures[tierIndex.coerceIn(0, RankFrameApertures.lastIndex)]

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (onOpenModeDrawer != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = onOpenModeDrawer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Menu,
                        contentDescription = "Buka sidebar mode",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Text(
                    text = "Beranda",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
        }
        // Hero: animated Winterland Christmas banner by default (or the user's own custom
        // profile banner image/video if they picked one), framed with a candy-cane border
        // and snowcap just like the festive theme.
        val lockChristmasBanner = ChristmasTheme.ENABLED
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (lockChristmasBanner || bannerPath.isBlank()) 232.dp else 210.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .snowCap(cornerRadius = 24.dp, snowHeight = 11.dp, seed = 1)
                        .candyCaneBorder(cornerRadius = 24.dp, strokeWidth = 2.6.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer))),
            ) {
                if (!lockChristmasBanner && bannerPath.isNotBlank()) {
                    if (isProfileVideoPath(bannerPath)) {
                        AnimatedCoverVideo(
                            url = Uri.fromFile(File(bannerPath)).toString(),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        AsyncImage(
                            model = Uri.fromFile(File(bannerPath)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Readability scrim: dark at the edges, transparent over the artwork focus.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.30f),
                                    0.45f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.62f),
                                ),
                            ),
                    )
                } else {
                    ChristmasWinterlandBanner(
                        modifier = Modifier.fillMaxSize(),
                        showHeadlineText = false,
                    )
                    // Subtle edge scrim keeps the Winterland snow vibrant while separating text cleanly.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.28f),
                                    0.30f to Color.Transparent,
                                    0.60f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.48f),
                                ),
                            ),
                    )
                }
            }
            Row(
                modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OutlinedBannerText(
                        text =
                            if (lockChristmasBanner || bannerPath.isBlank()) {
                                "Selamat Natal"
                            } else {
                                stringResource(greetingForHour(currentHourOfDay()))
                            },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        outlineWidth = 2.0.dp,
                    )
                    Text(
                        text =
                            if (lockChristmasBanner || bannerPath.isBlank()) {
                                "$dateText · Lagu hangat di musim dingin"
                            } else {
                                dateText
                            },
                        style =
                            MaterialTheme.typography.bodySmall.copy(
                                shadow =
                                    Shadow(
                                        color = Color.Black.copy(alpha = 0.85f),
                                        offset = Offset(0f, 1.5f),
                                        blurRadius = 4f,
                                    ),
                            ),
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(50))
                            .clickable(onClick = onShuffle)
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(Res.string.shuffle),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
            // Glowing floor under the hero: the same lit-stage ground as the profile banner.
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 16.dp)
                        .fillMaxWidth(0.80f)
                        .height(20.dp),
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.primary.copy(alpha = 0.38f),
                                    Color.Transparent,
                                ),
                            ),
                            RoundedCornerShape(50),
                        ),
                )
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.58f)
                        .height(9.dp)
                        .offset(y = 4.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                            ),
                            RoundedCornerShape(50),
                        ),
                )
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // Rank-framed avatar: photo fits the exact measured inner ellipse of each tier border.
            val homeFrameSize = 76.dp
            Box(
                modifier =
                    Modifier
                        .size(homeFrameSize)
                        .clickable(onClick = onOpenProfile),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .offset(
                                x = homeFrameSize * frameAperture.offsetXFraction,
                                y = homeFrameSize * frameAperture.offsetYFraction,
                            )
                            .size(
                                width = homeFrameSize * frameAperture.widthFraction,
                                height = homeFrameSize * frameAperture.heightFraction,
                            )
                            .clip(RankFrameOvalShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val avatarModel: Any? =
                        when {
                            avatarPath.isNotBlank() -> Uri.fromFile(File(avatarPath))
                            accountThumbnail.isNotBlank() -> accountThumbnail
                            else -> null
                        }
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RankFrameOvalShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().clip(RankFrameOvalShape).background(avatarColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = displayName.take(1).uppercase().ifBlank { "?" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
                Image(
                    painter = painterResource(frameStyle.frameRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(homeFrameSize),
                )
            }
                OutlinedBannerText(
                    text = displayName.ifBlank { "Avyra" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    outlineWidth = 3.2.dp,
                    modifier = Modifier.weight(1f, fill = false).clickable(onClick = onOpenProfile),
                )
            }
        }

        // Streak glass card — smoked Obsidian Liquid Glass with subtle tier + dynamic artwork glow.
        Surface(
            onClick = onOpenStreakRanks,
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            border =
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            tier.color.copy(alpha = 0.45f),
                            colors.primary.copy(alpha = 0.26f),
                        ),
                    ),
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .snowCap(cornerRadius = 24.dp, snowHeight = 9.dp, seed = 2),
        ) {
            Row(
                modifier =
                    Modifier
                        .drawBehind {
                            val w = size.width
                            val h = size.height
                            if (w <= 0f || h <= 0f) return@drawBehind
                            drawRect(
                                brush =
                                    Brush.verticalGradient(
                                        listOf(
                                            Aureon.GlassSurfaceElevated.copy(alpha = 0.88f),
                                            Aureon.GlassSurface.copy(alpha = 0.92f),
                                        ),
                                    ),
                            )
                            drawRect(
                                brush =
                                    Brush.radialGradient(
                                        0f to tier.color.copy(alpha = 0.22f),
                                        0.55f to colors.primary.copy(alpha = 0.08f),
                                        1f to Color.Transparent,
                                        center = Offset(w * 0.12f, h * 0.5f),
                                        radius = w * 0.65f,
                                    ),
                            )
                            drawLine(
                                brush =
                                    Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        0.5f to Color.White.copy(alpha = 0.28f),
                                        1f to Color.Transparent,
                                    ),
                                start = Offset(0f, 1f),
                                end = Offset(w, 1f),
                                strokeWidth = 1.2f,
                            )
                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        tier.color.copy(alpha = 0.24f),
                                        Aureon.GlassSurfaceElevated.copy(alpha = 0.90f),
                                        Aureon.GlassSurface.copy(alpha = 0.96f),
                                    ),
                                ),
                                RoundedCornerShape(50),
                            )
                            .border(1.2.dp, tier.color.copy(alpha = 0.45f), RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedFlame(
                        tier = tier,
                        modifier = Modifier.size(54.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = streak.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.home_streak_days_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(Res.string.home_streak_goal, todayMinutes.coerceAtMost(15)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val fraction = (todayMinutes / 15f).coerceIn(0f, 1f)
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.surfaceContainerHighest),
                        )
                        if (fraction > 0f) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth(fraction)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.primary),
                            )
                        }
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .border(BorderStroke(1.5.dp, tier.color.copy(alpha = 0.85f)), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = stringResource(tier.rangeRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tier.color,
                    )
                }
            }
        }
    }
}

/** Streak card for the Home feed: flame, days in a row, the streak tier and its day range. */
@Composable
fun ListenerHomeCard(
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val streak = Settings.shared.listenerStreak
    val tier: ListenerStreakTier = ListenerStreakTiers.tierFor(streak)
    val shape = RoundedCornerShape(26.dp)
    // Static dark surface with a tier-coloured glow; no continuous decorative animation.
    Surface(
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = onOpenProfile),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, tier.color.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier =
                Modifier
                    // Static dark surface, tier-coloured glow, and subtle edge highlights.
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@drawBehind
                        // Obsidian Liquid Glass body: deep smoked glass behind the rank medallion.
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    listOf(
                                        Aureon.GlassSurfaceElevated.copy(alpha = 0.90f),
                                        Aureon.GlassSurface.copy(alpha = 0.94f),
                                    ),
                                ),
                        )
                        // Tier glow behind the medallion, burning into the ember body.
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    0f to tier.color.copy(alpha = 0.34f),
                                    0.55f to tier.color.copy(alpha = 0.10f),
                                    1f to Color.Transparent,
                                    center = Offset(w * 0.14f, h * 0.5f),
                                    radius = w * 0.60f,
                                ),
                        )
                        // Thin top highlight so the card reads as a lit glass plane.
                        drawLine(
                            brush =
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.16f to Color.White.copy(alpha = 0.10f),
                                    0.5f to Color.White.copy(alpha = 0.16f),
                                    0.84f to Color.White.copy(alpha = 0.10f),
                                    1f to Color.Transparent,
                                ),
                            start = Offset(0f, 1f),
                            end = Offset(w, 1f),
                            strokeWidth = 1f,
                        )
                        // Soft inner shade on the bottom edge for depth.
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    0.70f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.18f),
                                ),
                        )
                    }.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The flame sits in a circular ember pit with a radial tier glow, so the new
            // burning-orb flame reads like it is floating in its own ember field.
            Box(
                modifier =
                    Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    tier.color.copy(alpha = 0.28f),
                                    Aureon.GlassSurfaceElevated.copy(alpha = 0.90f),
                                    Aureon.GlassSurface.copy(alpha = 0.96f),
                                ),
                            ),
                            RoundedCornerShape(50),
                        )
                        .border(1.2.dp, tier.color.copy(alpha = 0.50f), RoundedCornerShape(50)),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedFlame(
                    tier = tier,
                    modifier = Modifier.size(64.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(Res.string.listener_streak_days, streak),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(tier.titleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            // Filled ember chip for the tier's day range.
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(tier.color.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .border(1.dp, tier.color.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(tier.rangeRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tier.color,
                )
            }
        }
    }
}

/**
 * Draws crisp white banner text backed by a rounded black vector stroke and subtle drop shadow
 * so names and greetings remain effortlessly legible over bright white snow artwork.
 */
@Composable
private fun OutlinedBannerText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    fillColor: Color = Color.White,
    outlineColor: Color = Color.Black,
    outlineWidth: Dp = 3.dp,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val strokePx = with(LocalDensity.current) { outlineWidth.toPx() }
    Box(modifier = modifier) {
        Text(
            text = text,
            style =
                style.copy(
                    drawStyle =
                        Stroke(
                            width = strokePx,
                            miter = 6f,
                            join = StrokeJoin.Round,
                        ),
                    shadow =
                        Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f,
                        ),
                ),
            fontWeight = fontWeight,
            color = outlineColor,
            maxLines = maxLines,
            overflow = overflow,
        )
        Text(
            text = text,
            style = style,
            fontWeight = fontWeight,
            color = fillColor,
            maxLines = maxLines,
            overflow = overflow,
        )
    }
}
