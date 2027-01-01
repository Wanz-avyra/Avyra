package com.metrolist.android.ui.screens.anime

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import java.io.File
import com.metrolist.shared.ui.icons.IosTabIcons

enum class AvyraAppMode(val key: String) {
    MUSIC("music"),
    ANIME("anime"),
    COMIC("comic"),
    ;

    companion object {
        fun fromKey(raw: String): AvyraAppMode =
            when {
                raw.equals(ANIME.key, ignoreCase = true) -> ANIME
                raw.equals(COMIC.key, ignoreCase = true) -> COMIC
                else -> MUSIC
            }
    }
}

/**
 * Obsidian Liquid Glass sidebar content shown from Home (or Anime/Comic Mode) to switch cleanly
 * between Music Mode, Anime Streaming Mode, and Comic Reading Mode.
 */
@Composable
fun HomeModeDrawerContent(
    currentMode: AvyraAppMode,
    onSelectMode: (AvyraAppMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val animeAccent = Color(0xFFFF4D8D)
    val comicAccent = Color(0xFFF59E0B)
    val displayName =
        Settings.shared.profileDisplayName
            .ifBlank { Settings.shared.profileUsername }
            .ifBlank { Settings.shared.accountName }
            .ifBlank { "Avyra Listener" }
    val avatarPath = Settings.shared.profileAvatarPath
    val accountThumbnail = Settings.shared.accountThumbnail
    val activeGlow =
        when (currentMode) {
            AvyraAppMode.ANIME -> animeAccent
            AvyraAppMode.COMIC -> comicAccent
            AvyraAppMode.MUSIC -> accent
        }

    Column(
        modifier =
            modifier
                .width(304.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        0.0f to activeGlow.copy(alpha = 0.20f),
                        0.28f to Color(0xFF0E0F14),
                        1.0f to Color(0xFF070709),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush =
                        Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.20f),
                            0.5f to Color.White.copy(alpha = 0.08f),
                            1.0f to Color.White.copy(alpha = 0.04f),
                        ),
                    shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                )
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 20.dp),
    ) {
        // Brand & Profile Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(activeGlow.copy(alpha = 0.85f), activeGlow.copy(alpha = 0.35f)),
                            ),
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val model: Any? =
                    when {
                        avatarPath.isNotBlank() && File(avatarPath).exists() -> Uri.fromFile(File(avatarPath))
                        accountThumbnail.isNotBlank() -> accountThumbnail
                        else -> null
                    }
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(46.dp).clip(CircleShape),
                    )
                } else {
                    Text(
                        text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AVYRA",
                    color = activeGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.2.sp,
                )
                Text(
                    text = displayName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = IosTabIcons.XMark,
                    contentDescription = "Tutup menu",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Text(
            text = "PILIH MODE",
            color = Color.White.copy(alpha = 0.48f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )

        ModeSwitchCard(
            title = "Mode Musik",
            subtitle = "Lagu, lirik tersinkron & asisten AI",
            badge = "UTAMA",
            icon = MetrolistIcons.Filled.MusicNote,
            accent = accent,
            selected = currentMode == AvyraAppMode.MUSIC,
            onClick = { onSelectMode(AvyraAppMode.MUSIC) },
        )

        Spacer(Modifier.height(12.dp))

        ModeSwitchCard(
            title = "Mode Nonton Anime",
            subtitle = "Streaming anime Sub Indo",
            badge = "BARU",
            icon = MetrolistIcons.Filled.Tv,
            accent = animeAccent,
            selected = currentMode == AvyraAppMode.ANIME,
            onClick = { onSelectMode(AvyraAppMode.ANIME) },
        )

        Spacer(Modifier.height(12.dp))

        ModeSwitchCard(
            title = "Mode Komik",
            subtitle = "Manga, manhwa & manhua Sub Indo",
            badge = "BARU",
            icon = MetrolistIcons.Filled.Bookmark,
            accent = comicAccent,
            selected = currentMode == AvyraAppMode.COMIC,
            onClick = { onSelectMode(AvyraAppMode.COMIC) },
        )

        Spacer(Modifier.weight(1f))

        // Backend sync status card
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Backend Supabase Aktif",
                    color = Color.White.copy(alpha = 0.90f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Favorit & riwayat tersimpan di cloud",
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ModeSwitchCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.045f),
        animationSpec = tween(220),
        label = "modeCardBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(220),
        label = "modeCardBorder",
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(bgColor)
                .border(1.2.dp, borderColor, RoundedCornerShape(22.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) {
                            Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.65f)))
                        } else {
                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.05f)))
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.09f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = IosTabIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
