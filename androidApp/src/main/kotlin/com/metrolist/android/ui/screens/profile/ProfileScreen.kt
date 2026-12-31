/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.profile

import com.metrolist.shared.ui.navigation.FloatingNavScrollEffect
import android.content.Intent
import android.widget.Toast
import com.metrolist.shared.db.HistoryBucket
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.listener.ListenerStreakTiers
import com.metrolist.shared.ui.christmas.ChristmasTheme
import com.metrolist.shared.ui.christmas.ChristmasWinterlandBanner
import com.metrolist.shared.ui.christmas.candyCaneBorder
import com.metrolist.shared.ui.christmas.snowCap
import com.metrolist.shared.ui.components.AnimatedFlame
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import com.metrolist.shared.generated.resources.profile_no_bio
import com.metrolist.shared.generated.resources.profile_level_tagline
import com.metrolist.shared.generated.resources.profile_change_banner
import com.metrolist.shared.generated.resources.profile_donate
import com.metrolist.shared.generated.resources.profile_change_photo
import com.metrolist.shared.generated.resources.profile_sign_in_yt_short
import com.metrolist.shared.ui.theme.Aureon
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.components.obsidianGlassCard
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import java.io.File
import java.io.FileOutputStream
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historyStatisticsSnapshot
import org.koin.compose.koinInject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.ui.components.AnimatedCoverVideo
import com.metrolist.android.listening.ListeningTracker
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.profile_banner_set
import com.metrolist.shared.generated.resources.profile_hours_share
import com.metrolist.shared.generated.resources.profile_pattern_title
import com.metrolist.shared.generated.resources.profile_played_times
import com.metrolist.shared.generated.resources.profile_streak_short
import com.metrolist.shared.generated.resources.profile_this_week
import com.metrolist.shared.generated.resources.profile_today_minutes_label
import com.metrolist.shared.generated.resources.profile_top_song_label
import com.metrolist.shared.generated.resources.profile_week_minutes_short
import com.metrolist.shared.generated.resources.profile_wrapped_last_played
import com.metrolist.shared.generated.resources.profile_wrapped_title
import com.metrolist.shared.generated.resources.profile_wrapped_year
import com.metrolist.shared.generated.resources.profile_your_hours
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.listener_level
import com.metrolist.shared.generated.resources.listener_level_title_0
import com.metrolist.shared.generated.resources.listener_level_title_1
import com.metrolist.shared.generated.resources.listener_level_title_2
import com.metrolist.shared.generated.resources.listener_level_title_3
import com.metrolist.shared.generated.resources.listener_level_title_4
import com.metrolist.shared.generated.resources.listener_level_title_5
import com.metrolist.shared.generated.resources.listener_level_title_6
import com.metrolist.shared.generated.resources.listener_level_title_7
import com.metrolist.shared.generated.resources.listener_level_up_body
import com.metrolist.shared.generated.resources.listener_level_up_title
import com.metrolist.shared.generated.resources.listener_mission_artists
import com.metrolist.shared.generated.resources.listener_mission_claim
import com.metrolist.shared.generated.resources.listener_mission_claimed
import com.metrolist.shared.generated.resources.listener_mission_claimed_toast
import com.metrolist.shared.generated.resources.listener_mission_minutes
import com.metrolist.shared.generated.resources.listener_mission_reward
import com.metrolist.shared.generated.resources.listener_mission_shuffle
import com.metrolist.shared.generated.resources.listener_mission_songs
import com.metrolist.shared.generated.resources.listener_mission_unique
import com.metrolist.shared.generated.resources.listener_missions_subtitle
import com.metrolist.shared.generated.resources.listener_missions_title
import com.metrolist.shared.generated.resources.listener_streak_days
import com.metrolist.shared.generated.resources.listener_stat_minutes
import com.metrolist.shared.generated.resources.listener_stat_songs
import com.metrolist.shared.generated.resources.listener_total_xp
import com.metrolist.shared.generated.resources.listener_xp_progress
import com.metrolist.shared.generated.resources.logout
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.profile
import com.metrolist.shared.generated.resources.profile_account_section
import com.metrolist.shared.generated.resources.profile_import_library
import com.metrolist.shared.generated.resources.profile_integrations_summary
import com.metrolist.shared.generated.resources.profile_listen_together_settings
import com.metrolist.shared.generated.resources.profile_listen_together_summary
import com.metrolist.shared.generated.resources.profile_not_signed_in
import com.metrolist.shared.generated.resources.profile_services_section
import com.metrolist.shared.generated.resources.profile_sign_in
import com.metrolist.shared.generated.resources.profile_signed_in_as
import com.metrolist.shared.generated.resources.profile_spotify
import com.metrolist.shared.generated.resources.profile_spotify_connected
import com.metrolist.shared.generated.resources.profile_spotify_disconnected
import com.metrolist.shared.generated.resources.profile_switch_account
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.profile_bio_hint
import com.metrolist.shared.generated.resources.profile_bio_label
import com.metrolist.shared.generated.resources.profile_display_name
import com.metrolist.shared.generated.resources.profile_edit
import com.metrolist.shared.generated.resources.profile_stats_plays
import com.metrolist.shared.generated.resources.profile_stats_time
import com.metrolist.shared.generated.resources.profile_stats_title
import com.metrolist.shared.generated.resources.profile_stats_unique_artists
import com.metrolist.shared.generated.resources.profile_stats_unique_songs
import com.metrolist.shared.generated.resources.profile_username_label
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.listener.ListenerLevelProgress
import com.metrolist.shared.listener.ListenerLevels
import com.metrolist.shared.listener.ListenerMissionSpec
import com.metrolist.shared.listener.ListenerMissionType
import com.metrolist.shared.listener.ListenerMissions
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.EmojiEvents
import com.metrolist.shared.ui.icons.LocalFireDepartment
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.components.AvyraPageHeader
import com.metrolist.shared.ui.utils.ScrollReveal
import com.metrolist.shared.birthday.Birthday
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType

internal val LevelTitles =
    listOf(
        Res.string.listener_level_title_0,
        Res.string.listener_level_title_1,
        Res.string.listener_level_title_2,
        Res.string.listener_level_title_3,
        Res.string.listener_level_title_4,
        Res.string.listener_level_title_5,
        Res.string.listener_level_title_6,
        Res.string.listener_level_title_7,
    )

/** The profile tab: identity, listening level, daily missions, accounts and related services. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenListenTogether: () -> Unit,
    onOpenListenTogetherSettings: () -> Unit,
    onOpenPlaylistImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWrapped: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenStreakRanks: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bottomInset = LocalMiniPlayerBottomInset.current
    var showSpotify by remember { mutableStateOf(false) }
    var showRanks by remember { mutableStateOf(false) }
    var levelUpLevel by remember { mutableStateOf<Int?>(null) }
    var levelUpFromLevel by remember { mutableStateOf(1) }

    val progress = ListeningTracker.levelProgress()
    val streak = Settings.shared.listenerStreak
    val totalSongs = Settings.shared.listenerTotalSongs
    val totalMinutes = Settings.shared.listenerTotalSeconds / 60L
    var profileName by remember { mutableStateOf(Settings.shared.profileUsername) }
    var profileDisplayName by remember { mutableStateOf(Settings.shared.profileDisplayName) }
    var profileBio by remember { mutableStateOf(Settings.shared.profileBio) }
    var profileAvatarColorLong by remember { mutableStateOf(Settings.shared.profileAvatarColor) }
    val profileAvatarColor = Color(profileAvatarColorLong)
    var showEditProfile by remember { mutableStateOf(false) }
    var birthdayMonthDay by remember { mutableStateOf(Settings.shared.birthdayMonthDay) }
    var birthdayName by remember { mutableStateOf(Settings.shared.birthdayName) }
    var showBirthdayDialog by remember { mutableStateOf(false) }
    val spotifyConnected = Settings.shared.spotifySession.isNotBlank()
    val listenTogetherEnabled = Settings.shared.listenTogetherEnabled
    val database: MusicDatabase = koinInject()
    var statsSnapshot by remember { mutableStateOf<HistoryStatisticsSnapshot?>(null) }
    LaunchedEffect(database) {
        statsSnapshot =
            runCatching { database.historyStatisticsSnapshot(0L, System.currentTimeMillis()) }.getOrNull()
    }

    val profileListState = rememberLazyListState()
    FloatingNavScrollEffect(profileListState)
    val showBarTitle by remember { derivedStateOf { profileListState.firstVisibleItemIndex > 0 } }
    val barDisplayName =
        profileDisplayName.ifBlank { profileName.ifBlank { stringResource(Res.string.profile) } }

    // Banner photo is picked from the account menu and shown as the header cover strip.
    var bannerPath by remember { mutableStateOf(Settings.shared.profileBannerPath) }
    var profileAvatarPath by remember { mutableStateOf(Settings.shared.profileAvatarPath) }

    // The edit dialog writes avatar/banner straight to Settings; re-read both when
    // it closes so the header can never keep showing the previous photo.
    LaunchedEffect(showEditProfile) {
        if (!showEditProfile) {
            bannerPath = Settings.shared.profileBannerPath
            profileAvatarPath = Settings.shared.profileAvatarPath
        }
    }
    val bannerPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                importProfileBanner(context, uri)?.let {
                    Settings.shared.profileBannerPath = it
                    bannerPath = it
                }
            }
        }
    val pickBanner = {
        bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    var todayMinutes by remember { mutableIntStateOf(0) }
    var weekMinutes by remember { mutableStateOf(List(7) { 0 }) }
    var todayWeekIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(database) {
        runCatching {
            val now = System.currentTimeMillis()
            val startOfDay =
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            todayMinutes =
                (database.historyStatisticsSnapshot(startOfDay, now).totals.playTimeMs / 60_000L).toInt()
            val mondayStart =
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    val shift = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                    add(Calendar.DAY_OF_YEAR, -shift)
                }.timeInMillis
            val dayMs = 86_400_000L
            weekMinutes =
                (0..6).map { day ->
                    val dayStart = mondayStart + day * dayMs
                    val dayEnd = minOf(now, dayStart + dayMs)
                    if (dayEnd > dayStart) {
                        (database.historyStatisticsSnapshot(dayStart, dayEnd).totals.playTimeMs / 60_000L).toInt()
                    } else {
                        0
                    }
                }
            todayWeekIndex =
                (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        }
    }

    // The celebration waits for the first profile visit after the level changed.
    LaunchedEffect(Unit) {
        val lastSeen = Settings.shared.listenerLastSeenLevel
        if (progress.level > lastSeen) {
            Settings.shared.listenerLastSeenLevel = progress.level
            levelUpFromLevel = lastSeen
            levelUpLevel = progress.level
        }
    }

    if (showSpotify) {
        SpotifyAccountScreen(onNavigateBack = { showSpotify = false })
        return
    }
    if (showRanks) {
        ListenerRanksScreen(progress = progress, onBack = { showRanks = false })
        return
    }

    if (showBirthdayDialog) {
        BirthdayDialog(
            initialMonthDay = birthdayMonthDay,
            initialName = birthdayName,
            onDismiss = { showBirthdayDialog = false },
            onSave = { monthDay, name ->
                Settings.shared.birthdayMonthDay = monthDay
                Settings.shared.birthdayName = name.trim()
                birthdayMonthDay = monthDay
                birthdayName = name.trim()
                showBirthdayDialog = false
            },
        )
    }

    if (showEditProfile) {
        EditProfileDialog(
            initialDisplayName = profileDisplayName,
            initialUsername = profileName,
            initialBio = profileBio,
            initialColor = profileAvatarColorLong,
            onDismiss = { showEditProfile = false },
            onSave = { name, username, bio, color ->
                profileDisplayName = name
                profileName = username
                profileBio = bio
                profileAvatarColorLong = color
                showEditProfile = false
            },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    if (showBarTitle) {
                        Text(
                            text = barDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.liquidGlass(CircleShape, tintAlpha = 0.45f),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                },
                actions = {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
                                .clickable(onClick = onOpenAbout),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Filled.QuestionMark,
                            contentDescription = stringResource(Res.string.about),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
                                .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Settings,
                            contentDescription = stringResource(Res.string.settings),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = profileListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding(),
                    bottom = bottomInset + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // No page header: the identity header below carries the name, like the reference.
            item(key = "header") {
                ScrollReveal {
                ProfileHeader(
                    profileName = profileName,
                    profileDisplayName = profileDisplayName,
                    profileBio = profileBio,
                    profileAvatarColor = profileAvatarColor,
                    bannerPath = bannerPath,
                    avatarPath = profileAvatarPath,
                    rankTierIndex = ListenerLevels.titleIndex(progress.level),
                    onAvatarPathChange = { profileAvatarPath = it },
                    onBannerClick = pickBanner,
                    onEditProfile = { showEditProfile = true },
                    listenTogetherEnabled = listenTogetherEnabled,
                    onOpenListenTogether = onOpenListenTogether,
                )
                }
            }
            item(key = "level_card") {
                ScrollReveal {
                LevelCard(progress = progress, onOpenRanks = { showRanks = true })
                }
            }
            item(key = "birthday") {
                ScrollReveal {
                    BirthdayCard(
                        monthDay = birthdayMonthDay,
                        name = birthdayName,
                        onEdit = { showBirthdayDialog = true },
                    )
                }
            }
            item(key = "today_listen") {
                ScrollReveal {
                TodayListenCard(
                    todayMinutes = todayMinutes,
                    streak = streak,
                    artworkUrl = statsSnapshot?.songs?.firstOrNull()?.thumbnailUrl,
                    onClick = onOpenStatistics,
                    onOpenStreakRanks = onOpenStreakRanks,
                )
                }
            }
            item(key = "week_listen") {
                ScrollReveal {
                WeekListenCard(
                    weekMinutes = weekMinutes,
                    todayIndex = todayWeekIndex,
                    onClick = onOpenStatistics,
                )
                }
            }
            statsSnapshot?.songs?.firstOrNull()?.let { topSong ->
                item(key = "wrapped_card") {
                    ScrollReveal {
                    WrappedProfileCard(topSong = topSong, onClick = onOpenWrapped)
                    }
                }
            }
            if (!statsSnapshot?.hourly.isNullOrEmpty()) {
                item(key = "pattern_card") {
                    ScrollReveal {
                    ListeningPatternCard(
                        hourly = statsSnapshot!!.hourly,
                        topSong = statsSnapshot!!.songs.firstOrNull(),
                        onClick = onOpenStatistics,
                    )
                    }
                }
            }
            item(key = "missions") {
                ScrollReveal {
                MissionsCard()
                }
            }

            item(key = "account_title") {
                ScrollReveal {
                SectionTitle(stringResource(Res.string.profile_account_section))
                }
            }
            item(key = "account") {
                ScrollReveal {
                GroupedCard {
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.LibraryAdd,
                        title = stringResource(Res.string.profile_import_library),
                        onClick = onOpenPlaylistImport,
                    )
                    GroupDivider()
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.Image,
                        title = stringResource(Res.string.profile_change_banner),
                        subtitle = if (bannerPath.isNotBlank()) stringResource(Res.string.profile_banner_set) else null,
                        onClick = pickBanner,
                    )
                }
                }
            }

            item(key = "services_title") {
                ScrollReveal {
                SectionTitle(stringResource(Res.string.profile_services_section))
                }
            }
            item(key = "services") {
                ScrollReveal {
                GroupedCard(accent = MaterialTheme.colorScheme.tertiary) {
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.Link,
                        title = stringResource(Res.string.profile_spotify),
                        subtitle =
                            stringResource(
                                if (spotifyConnected) Res.string.profile_spotify_connected else Res.string.profile_spotify_disconnected,
                            ),
                        onClick = { showSpotify = true },
                    )
                    GroupDivider()
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.Extension,
                        title = stringResource(Res.string.integrations),
                        subtitle = stringResource(Res.string.profile_integrations_summary),
                        onClick = onOpenIntegrations,
                    )
                    GroupDivider()
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.SsidChart,
                        title = stringResource(Res.string.statistics),
                        onClick = onOpenStatistics,
                    )
                    GroupDivider()
                    ProfileRow(
                        icon = MetrolistIcons.Outlined.Settings,
                        title = stringResource(Res.string.settings),
                        onClick = onOpenSettings,
                    )
                }
                }
            }

            item(key = "stats_title") {
                ScrollReveal {
                SectionTitle(stringResource(Res.string.profile_stats_title))
                }
            }
            item(key = "stats") {
                ScrollReveal {
                ProfileStatsCard(
                    plays = statsSnapshot?.totals?.playCount ?: totalSongs.toInt(),
                    listeningMinutes = statsSnapshot?.totals?.playTimeMs?.div(60_000L) ?: totalMinutes,
                    uniqueSongs = statsSnapshot?.songs?.size ?: totalSongs.toInt(),
                    uniqueArtists = statsSnapshot?.artists?.size ?: 0,
                )
                }
            }
            item(key = "donate") {
                ScrollReveal {
                    val shape = RoundedCornerShape(24.dp)
                    val donateText = Color(0xFF3D2018)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(shape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFFE3B4), Color(0xFFF9AD86))), shape)
                            .border(1.dp, Color.White.copy(alpha = 0.40f), shape)
                            .clickable {
                                context.startActivitySafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://trakteer.id/avyra")))
                            }
                            .padding(horizontal = 18.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).background(Color.White.copy(alpha = 0.32f), RoundedCornerShape(15.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(MetrolistIconsBrand.BuyMeACoffee, null, tint = donateText, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(Res.string.profile_donate), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = donateText, modifier = Modifier.weight(1f))
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, null, tint = donateText, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }

    levelUpLevel?.let { level ->
        LevelUpCelebration(
            level = level,
            fromLevel = levelUpFromLevel,
            onDismiss = { levelUpLevel = null },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun GroupedCard(accent: Color = MaterialTheme.colorScheme.primary, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = shape, accent = accent),
        shape = shape,
        color = Color.Transparent,
    ) {
        Box {
            Box(
                Modifier.fillMaxWidth().height(2.dp).background(
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.65f), colors.tertiary.copy(alpha = 0.25f), Color.Transparent)),
                ),
            )
            Column(modifier = Modifier.padding(vertical = 7.dp)) { content() }
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp, end = 18.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f),
    )
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    destructive: Boolean = false,
) {
    val iconTint = when {
        destructive -> MaterialTheme.colorScheme.error
        icon == MetrolistIcons.Outlined.Link || icon == MetrolistIcons.Outlined.Extension -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconTint.copy(alpha = 0.13f))
                    .border(1.dp, iconTint.copy(alpha = 0.20f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIcons.Outlined.ChevronRight,
                contentDescription = null,
                tint = if (destructive) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun ProfileHeader(
    profileName: String,
    profileDisplayName: String,
    profileBio: String,
    profileAvatarColor: Color,
    bannerPath: String,
    avatarPath: String,
    rankTierIndex: Int,
    onAvatarPathChange: (String) -> Unit,
    onBannerClick: () -> Unit,
    listenTogetherEnabled: Boolean,
    onOpenListenTogether: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val context = LocalContext.current
    val displayName =
        profileDisplayName.ifBlank { profileName.ifBlank { stringResource(Res.string.profile) } }
    val avatarPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                importProfileImage(context, uri, "avatar")?.let {
                    Settings.shared.profileAvatarPath = it
                    onAvatarPathChange(it)
                }
            }
        }
    val pickAvatar = {
        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val changePhoto = stringResource(Res.string.profile_change_photo)
    val noBio = stringResource(Res.string.profile_no_bio)
    var bannerVideoFailed by remember(bannerPath) { mutableStateOf(false) }

    val pageBackground = MaterialTheme.colorScheme.background
    val bannerHeight = 210.dp
    val bannerShape = RoundedCornerShape(28.dp)
    val bannerShadow = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Clean hero card: full un-occluded Winterland banner on top, with avatar + name +
        // @username + bio aligned horizontally directly beneath and flush with the banner edges.
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
                    .shadow(
                        24.dp,
                        bannerShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.42f),
                    ),
        ) {
            if (!ChristmasTheme.ENABLED && bannerPath.isNotBlank()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .candyCaneBorder(cornerRadius = 28.dp, strokeWidth = 2.4.dp)
                            .clip(bannerShape),
                ) {
                    if (isProfileVideoPath(bannerPath) && !bannerVideoFailed) {
                        // Video banner: muted looping playback through the same
                        // artwork-video pipeline used for song canvases.
                        AnimatedCoverVideo(
                            url = Uri.fromFile(File(bannerPath)).toString(),
                            modifier = Modifier.fillMaxSize(),
                            onError = { bannerVideoFailed = true },
                        )
                    } else {
                        AsyncImage(
                            model = Uri.fromFile(File(bannerPath)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Subtle bottom feathering so the banner edges stay crisp.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops =
                                        arrayOf(
                                            0f to Color.Transparent,
                                            0.76f to Color.Transparent,
                                            0.91f to pageBackground.copy(alpha = 0.26f),
                                            1f to pageBackground.copy(alpha = 0.65f),
                                        ),
                                ),
                            ),
                    )
                    GlassPill(
                        text = stringResource(Res.string.profile_change_banner),
                        icon = MetrolistIcons.Outlined.Image,
                        onClick = onBannerClick,
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    )
                }
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .candyCaneBorder(cornerRadius = 28.dp, strokeWidth = 2.5.dp)
                            .clip(bannerShape),
                ) {
                    ChristmasWinterlandBanner(
                        modifier = Modifier.fillMaxSize(),
                        showHeadlineText = false,
                    )
                    // Keep the full Winterland scene bright and vibrant; only apply a whisper of
                    // bottom feathering so the banner blends cleanly into the page background.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops =
                                        arrayOf(
                                            0f to Color.Transparent,
                                            0.76f to Color.Transparent,
                                            0.91f to pageBackground.copy(alpha = 0.26f),
                                            1f to pageBackground.copy(alpha = 0.65f),
                                        ),
                                ),
                            ),
                    )
                    if (!ChristmasTheme.ENABLED) {
                        GlassPill(
                            text = stringResource(Res.string.profile_change_banner),
                            icon = MetrolistIcons.Outlined.Image,
                            onClick = onBannerClick,
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "Tema Natal",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                        }
                    }
                }
            }
        }
        // Avatar + Name + @username + bio aligned cleanly directly beneath and flush with the banner.
        val safeRankTier = rankTierIndex.coerceIn(0, ListenerTierStyles.lastIndex)
        val frameStyle = ListenerTierStyles[safeRankTier]
        val frameAperture = RankFrameApertures[safeRankTier.coerceIn(0, RankFrameApertures.lastIndex)]
        val profileFrameSize = 80.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(profileFrameSize)
                        .shadow(10.dp, CircleShape, clip = false, ambientColor = bannerShadow, spotColor = bannerShadow)
                        .clickable(onClick = pickAvatar),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .offset(
                                x = profileFrameSize * frameAperture.offsetXFraction,
                                y = profileFrameSize * frameAperture.offsetYFraction,
                            )
                            .size(
                                width = profileFrameSize * frameAperture.widthFraction,
                                height = profileFrameSize * frameAperture.heightFraction,
                            )
                            .shadow(8.dp, RankFrameOvalShape, clip = false, ambientColor = bannerShadow, spotColor = bannerShadow)
                            .clip(RankFrameOvalShape)
                            .clickable(onClick = pickAvatar),
                    contentAlignment = Alignment.Center,
                ) {
                    val avatarModel: Any? =
                        when {
                            avatarPath.isNotBlank() -> Uri.fromFile(File(avatarPath))
                            else -> null
                        }
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RankFrameOvalShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().clip(RankFrameOvalShape).background(profileAvatarColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
                // The tier frame itself; clickable so the whole medallion opens the picker.
                Image(
                    painter = painterResource(frameStyle.frameRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(profileFrameSize).clickable(onClick = pickAvatar),
                )
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, pageBackground, CircleShape)
                            .clickable(onClick = pickAvatar),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Edit,
                        contentDescription = changePhoto,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = MetrolistIcons.Filled.Verified,
                        contentDescription = null,
                        tint = Color(0xFF1D9BF0),
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (profileName.isNotBlank()) {
                    Text(
                        text = "@" + profileName.lowercase().replace(' ', '_'),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = profileBio.ifBlank { noBio },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (listenTogetherEnabled) {
                ProfilePill(
                    icon = MetrolistIcons.Outlined.Group,
                    text = stringResource(Res.string.listen_together),
                    onClick = onOpenListenTogether,
                    modifier = Modifier.weight(1f),
                )
            }
            ProfilePill(
                icon = MetrolistIcons.Filled.Edit,
                text = stringResource(Res.string.profile_edit),
                onClick = onEditProfile,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProfilePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(50))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun LevelCard(
    progress: ListenerLevelProgress,
    onOpenRanks: () -> Unit,
) {
    val title = stringResource(LevelTitles[ListenerLevels.titleIndex(progress.level)])
    val tierStyle = ListenerTierStyles[ListenerLevels.titleIndex(progress.level)]
    val tagline = stringResource(Res.string.profile_level_tagline)
    val levelShape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenRanks).obsidianGlassCard(shape = levelShape, accent = tierStyle.color, elevated = true),
        shape = levelShape,
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tierStyle.color.copy(alpha = 0.12f))
                            .border(1.dp, tierStyle.color.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                ) {
                    Image(
                        painter = painterResource(tierStyle.emblemRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(5.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(Res.string.listener_level, progress.level),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tierStyle.color,
                    )
                    RankTitle(
                        title = title,
                        tier = ListenerLevels.titleIndex(progress.level),
                        style = MaterialTheme.typography.titleLarge,
                        surface = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = stringResource(Res.string.statistics),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = tierStyle.color,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    text =
                        if (progress.level >= ListenerLevels.MAX_LEVEL) {
                            stringResource(
                                Res.string.listener_total_xp,
                                String.format("%,d", ListenerLevels.cumulativeXpToLevel(progress.level) + progress.xpIntoLevel),
                            )
                        } else {
                            stringResource(Res.string.listener_xp_progress, progress.xpIntoLevel.toInt(), progress.xpForNextLevel.toInt())
                        },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tierStyle.color,
                )
            }
        }
    }
}

@Composable
private fun TodayListenCard(
    todayMinutes: Int,
    streak: Int,
    artworkUrl: String?,
    onClick: () -> Unit,
    onOpenStreakRanks: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val eyebrow =
        remember {
            SimpleDateFormat("EEEE, d MMM", Locale.getDefault())
                .format(Date())
                .uppercase(Locale.getDefault())
        }
    val todayShape = RoundedCornerShape(24.dp)
    Surface(
        onClick = onClick,
        shape = todayShape,
        color = Color.Transparent,
        modifier =
            Modifier
                .fillMaxWidth()
                .snowCap(cornerRadius = 24.dp, snowHeight = 12.dp, seed = 3)
                .obsidianGlassCard(shape = todayShape, accent = colors.primary),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHighest)
                            .clickable(onClick = onOpenStreakRanks)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnimatedFlame(
                        tier = ListenerStreakTiers.tierFor(streak),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(Res.string.profile_streak_short, streak),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = todayMinutes.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.profile_today_minutes_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
                Spacer(Modifier.weight(1f))
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekListenCard(
    weekMinutes: List<Int>,
    todayIndex: Int,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val locale = Locale.getDefault()
    val letters = remember(locale) {
        val weekdays = DateFormatSymbols.getInstance(locale).shortWeekdays
        listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
            .map { day -> weekdays[day].firstOrNull()?.toString().orEmpty() }
    }
    val total = weekMinutes.sum()
    val maxMinutes = weekMinutes.maxOrNull()?.coerceAtLeast(1) ?: 1
    val weekShape = RoundedCornerShape(24.dp)
    Surface(
        onClick = onClick,
        shape = weekShape,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = weekShape, accent = colors.primary),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.profile_this_week),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(Res.string.profile_week_minutes_short, total),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (day in 0..6) {
                    val minutes = weekMinutes.getOrElse(day) { 0 }
                    val isToday = day == todayIndex
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.BottomCenter) {
                            val barHeight = if (minutes > 0) (8f + 38f * minutes / maxMinutes).dp else 6.dp
                            Box(
                                modifier = Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(9.dp))
                                    .background(
                                        when {
                                            isToday -> colors.primary
                                            minutes > 0 -> colors.primary.copy(alpha = 0.55f)
                                            else -> colors.surfaceContainerHighest
                                        },
                                    ),
                            )
                        }
                        Text(
                            text = letters[day],
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isToday) colors.onSurface else colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedProfileCard(
    topSong: HistoryStatGroup,
    onClick: () -> Unit,
) {
    val calendar = remember { Calendar.getInstance() }
    val locale = Locale.getDefault()
    val months = remember(locale) { DateFormatSymbols.getInstance(locale).shortMonths.map { it.uppercase(locale) } }
    val month = calendar.get(Calendar.MONTH)
    val quarterStart = month / 3 * 3
    val year = calendar.get(Calendar.YEAR)
    val eyebrow =
        stringResource(Res.string.profile_wrapped_title) + " · " +
            months[quarterStart] + "–" + months[quarterStart + 2] + " " + year
    val lastPlayedText =
        if (topSong.lastPlayedAt > 0) {
            val time = SimpleDateFormat("HH.mm", locale).format(Date(topSong.lastPlayedAt))
            val day = SimpleDateFormat("d MMM", locale).format(Date(topSong.lastPlayedAt))
            stringResource(Res.string.profile_wrapped_last_played, time, day)
        } else {
            ""
        }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF6E7748), Color(0xFF4C5333)))),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = topSong.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                )
                if (lastPlayedText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = lastPlayedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.25f)))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.profile_wrapped_year, year),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFF2E331F),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningPatternCard(
    hourly: List<HistoryBucket>,
    topSong: HistoryStatGroup?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val counts = remember(hourly) {
        val arr = IntArray(24)
        hourly.forEach { bucket ->
            val hour = bucket.bucket.trim().toIntOrNull()
            if (hour != null && hour in 0..23) arr[hour] = bucket.playCount
        }
        arr
    }
    val total = counts.sum()
    val maxCount = counts.maxOrNull() ?: 0
    val peak = counts.indices.maxByOrNull { counts[it] } ?: 0
    fun inWindow(hour: Int) = (hour - peak + 24) % 24 < 3
    val windowPlays = counts.indices.filter { inWindow(it) }.sumOf { counts[it] }
    val share = if (total > 0) (windowPlays * 100 + total / 2) / total else 0
    val peakRange = "%02d.00–%02d.00".format(peak, (peak + 3) % 24)

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = shape, accent = colors.primary),
    ) {
        Column(modifier = Modifier.background(Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.10f), Color.Transparent))).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(36.dp).background(colors.primary.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(MetrolistIcons.Outlined.BarChart, null, tint = colors.primary, modifier = Modifier.size(21.dp))
                }
                Text(
                    text = stringResource(Res.string.profile_pattern_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (topSong != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceContainer.copy(alpha = 0.72f)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!topSong.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = topSong.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)),
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.profile_top_song_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = topSong.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(Res.string.profile_played_times, topSong.playCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(
                text = stringResource(Res.string.profile_your_hours),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = peakRange,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary,
                )
                Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.15f)) {
                    Text(
                        text = stringResource(Res.string.profile_hours_share, share),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                counts.forEachIndexed { hour, count ->
                    val barHeight =
                        if (maxCount > 0) (50f * count / maxCount).coerceAtLeast(4f).dp else 4.dp
                    val barShape = RoundedCornerShape(4.dp)
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(barHeight)
                                .clip(barShape)
                                .background(if (inWindow(hour)) Brush.verticalGradient(listOf(colors.primary, colors.tertiary)) else Brush.verticalGradient(listOf(colors.surfaceContainerHighest, colors.surfaceContainerHighest)), barShape),
                    )
                }
            }
        }
    }
}

/** Small dark pill used on the banner ("Ganti Banner"). */
@Composable
private fun GlassPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.White,
) {
    Surface(
        modifier = modifier.liquidGlass(RoundedCornerShape(50), tintAlpha = 0.45f).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

/** Copies a picked gallery image into app storage; returns the stored path, or null when the copy failed. */
internal fun importProfileImage(
    context: Context,
    uri: Uri,
    name: String,
): String? =
    runCatching {
        val dir = File(context.filesDir, "avyra_profile").apply { mkdirs() }
        val ext = when (context.contentResolver.getType(uri)?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "jpg"
        }
        // Unique filename per import: reusing banner.jpg made Coil serve the cached
        // old photo after a change, so the header kept showing the previous banner.
        val target = File(dir, "$name-${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: return null
        dir.listFiles()?.filter {
            it != target && (it.nameWithoutExtension == name || it.nameWithoutExtension.startsWith("$name-"))
        }?.forEach { it.delete() }
        target.absolutePath
    }.getOrNull()

/** Imports the picked banner: videos and images are both accepted and stored as-is. */
internal fun importProfileBanner(
    context: Context,
    uri: Uri,
): String? {
    val mime = context.contentResolver.getType(uri)?.lowercase()
    return if (mime != null && mime.startsWith("video/")) {
        importProfileVideo(context, uri, "banner")
    } else {
        importProfileImage(context, uri, "banner")
    }
}

private val profileVideoExtensions = setOf("mp4", "webm", "mkv", "mov", "3gp", "m4v", "ts", "ogg")

/** True when the stored profile banner path points at a video file. */
internal fun isProfileVideoPath(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in profileVideoExtensions

/** Copies a picked gallery video into app storage; returns the stored path, or null when the copy failed. */
internal fun importProfileVideo(
    context: Context,
    uri: Uri,
    name: String,
): String? =
    runCatching {
        val dir = File(context.filesDir, "avyra_profile").apply { mkdirs() }
        val ext =
            context.contentResolver.getType(uri)?.lowercase()
                ?.removePrefix("video/")?.substringBefore(';')
                ?.takeIf { it in profileVideoExtensions }
                ?: "mp4"
        val target = File(dir, "$name-${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: return null
        dir.listFiles()?.filter {
            it != target && (it.nameWithoutExtension == name || it.nameWithoutExtension.startsWith("$name-"))
        }?.forEach { it.delete() }
        target.absolutePath
    }.getOrNull()

@Composable
private fun HeaderChip(
    label: String,
    leading: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            leading()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun StatPill(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick).obsidianGlassCard(shape = RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MissionsCard() {
    val specs = ListeningTracker.missionsForToday()
    val progress = ListeningTracker.missionProgress()
    val claimed = ListeningTracker.missionClaimed()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = shape, accent = colors.tertiary),
        shape = shape,
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.background(Brush.verticalGradient(listOf(colors.tertiary.copy(alpha = 0.10f), Color.Transparent))).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(colors.tertiary.copy(alpha = 0.18f))
                            .border(1.dp, colors.tertiary.copy(alpha = 0.34f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = colors.tertiary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.listener_missions_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stringResource(Res.string.listener_missions_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            specs.forEachIndexed { index, spec ->
                MissionRow(
                    spec = spec,
                    progress = progress.getOrElse(index) { 0 },
                    claimed = claimed.getOrElse(index) { false },
                    onClaimed = { text ->
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }
}

@Composable
private fun MissionRow(
    spec: ListenerMissionSpec,
    progress: Int,
    claimed: Boolean,
    onClaimed: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val claimedText = stringResource(Res.string.listener_mission_claimed_toast, spec.rewardXp.toInt())
    val complete = ListenerMissions.isComplete(spec, progress)
    val shown = (progress / ListenerMissions.unitFor(spec.type)).coerceAtMost(spec.target)
    val titleRes =
        when (spec.type) {
            ListenerMissionType.SONGS -> Res.string.listener_mission_songs
            ListenerMissionType.MINUTES -> Res.string.listener_mission_minutes
            ListenerMissionType.ARTISTS -> Res.string.listener_mission_artists
            ListenerMissionType.SHUFFLE -> Res.string.listener_mission_shuffle
            ListenerMissionType.UNIQUE_SONGS -> Res.string.listener_mission_unique
        }
    val icon =
        when (spec.type) {
            ListenerMissionType.SONGS -> MetrolistIcons.Outlined.MusicNote
            ListenerMissionType.MINUTES -> MetrolistIcons.Outlined.Headphones
            ListenerMissionType.ARTISTS -> MetrolistIcons.Outlined.PeopleOutline
            ListenerMissionType.SHUFFLE -> MetrolistIcons.Outlined.Shuffle
            ListenerMissionType.UNIQUE_SONGS -> MetrolistIcons.Outlined.Star
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface.copy(alpha = 0.66f))
                .border(1.dp, if (complete) colors.tertiary.copy(alpha = 0.34f) else colors.outlineVariant.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (complete) colors.tertiary.copy(alpha = 0.18f) else colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (complete) colors.tertiary else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text =
                    if (spec.type == ListenerMissionType.SHUFFLE) {
                        stringResource(titleRes)
                    } else {
                        stringResource(titleRes, spec.target)
                    },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { (shown.toFloat() / spec.target).coerceIn(0f, 1f) },
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    color = colors.tertiary,
                    trackColor = colors.surfaceContainerHighest,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    text = "$shown/${spec.target}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        when {
            claimed -> {
                Text(
                    text = stringResource(Res.string.listener_mission_claimed),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.tertiary,
                )
            }
            complete -> {
                Button(
                    onClick = {
                        if (ListeningTracker.claim(spec)) onClaimed(claimedText)
                    },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(Res.string.listener_mission_claim))
                }
            }
            else -> {
                Text(
                    text = stringResource(Res.string.listener_mission_reward, spec.rewardXp.toInt()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.tertiary,
                )
            }
        }
    }
}

private val ProfileAvatarPalette =
    listOf(
        0xFF6750A4L,
        0xFF2E7D32L,
        0xFF1565C0L,
        0xFFC62828L,
        0xFFEF6C00L,
        0xFF6A1B9AL,
        0xFF00838FL,
        0xFF8FA8FFL,
    )

/** Popup editor for the local profile: display name, username, bio, photo, banner and avatar color. */
@Composable
private fun EditProfileDialog(
    initialDisplayName: String,
    initialUsername: String,
    initialBio: String,
    initialColor: Long,
    onDismiss: () -> Unit,
    onSave: (displayName: String, username: String, bio: String, color: Long) -> Unit,
) {
    val context = LocalContext.current
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var username by remember { mutableStateOf(initialUsername) }
    var bio by remember { mutableStateOf(initialBio) }
    var colorLong by remember { mutableStateOf(initialColor) }
    var avatarPath by remember { mutableStateOf(Settings.shared.profileAvatarPath) }
    var bannerPath by remember { mutableStateOf(Settings.shared.profileBannerPath) }

    val avatarPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                importProfileImage(context, uri, "avatar")?.let {
                    Settings.shared.profileAvatarPath = it
                    avatarPath = it
                }
            }
        }
    val bannerPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                importProfileBanner(context, uri)?.let {
                    Settings.shared.profileBannerPath = it
                    bannerPath = it
                }
            }
        }
    val pickAvatar = {
        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val pickBanner = {
        bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }
    val save = {
        val cleanUsername = username.trim().replace(Regex("\\s+"), "_").trimStart('@')
        Settings.shared.profileDisplayName = displayName.trim()
        Settings.shared.profileUsername = cleanUsername
        Settings.shared.profileBio = bio.trim()
        Settings.shared.profileAvatarColor = colorLong
        onSave(displayName.trim(), cleanUsername, bio.trim(), colorLong)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.profile_edit)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(colorLong))
                                .clickable(onClick = pickAvatar),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarPath.isNotBlank()) {
                            AsyncImage(
                                model = Uri.fromFile(File(avatarPath)),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = displayName.ifBlank { username }.take(1).uppercase().ifBlank { "?" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = pickAvatar) {
                            Text(stringResource(Res.string.profile_change_photo))
                        }
                        TextButton(
                            onClick = pickBanner,
                            enabled = !ChristmasTheme.ENABLED,
                        ) {
                            Text(
                                if (ChristmasTheme.ENABLED) {
                                    "Banner dikunci (Tema Natal)"
                                } else {
                                    stringResource(Res.string.profile_change_banner)
                                },
                            )
                        }
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(colorLong).copy(alpha = 0.35f))
                            .then(
                                if (!ChristmasTheme.ENABLED) {
                                    Modifier.clickable(onClick = pickBanner)
                                } else {
                                    Modifier.candyCaneBorder(cornerRadius = 14.dp, strokeWidth = 1.8.dp)
                                },
                            ),
                ) {
                    if (ChristmasTheme.ENABLED) {
                        ChristmasWinterlandBanner(
                            modifier = Modifier.fillMaxSize(),
                            showHeadlineText = false,
                        )
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.Center)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Terkunci selama Tema Natal",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    } else if (bannerPath.isNotBlank()) {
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
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileAvatarPalette.forEach { option ->
                        Box(
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(option))
                                    .border(
                                        if (option == colorLong) 2.dp else 0.dp,
                                        Color.White,
                                        CircleShape,
                                    ).clickable { colorLong = option },
                        )
                    }
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(Res.string.profile_display_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(Res.string.profile_username_label)) },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    label = { Text(stringResource(Res.string.profile_bio_label)) },
                    placeholder = { Text(stringResource(Res.string.profile_bio_hint)) },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = save) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}

@Composable
private fun ProfileStatsCard(
    plays: Int,
    listeningMinutes: Long,
    uniqueSongs: Int,
    uniqueArtists: Int,
) {
    val shape = RoundedCornerShape(24.dp)
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Surface(
        shape = shape,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().obsidianGlassCard(shape = shape),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProfileStatCell(
                    modifier = Modifier.weight(1f),
                    value = formatProfileStatCount(plays),
                    label = stringResource(Res.string.profile_stats_plays),
                    icon = MetrolistIcons.Outlined.PlayArrow,
                )
                Box(Modifier.width(1.dp).height(34.dp).background(divider))
                ProfileStatCell(
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                    value = formatProfileListeningTime(listeningMinutes),
                    label = stringResource(Res.string.profile_stats_time),
                    icon = MetrolistIcons.Outlined.Headphones,
                )
            }
            Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(divider))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProfileStatCell(
                    modifier = Modifier.weight(1f),
                    value = formatProfileStatCount(uniqueSongs),
                    label = stringResource(Res.string.profile_stats_unique_songs),
                    icon = MetrolistIcons.Outlined.MusicNote,
                )
                Box(Modifier.width(1.dp).height(34.dp).background(divider))
                ProfileStatCell(
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                    value = formatProfileStatCount(uniqueArtists),
                    label = stringResource(Res.string.profile_stats_unique_artists),
                    icon = MetrolistIcons.Outlined.Person,
                )
            }
        }
    }
}

@Composable
private fun ProfileStatCell(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    icon: ImageVector,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun formatProfileStatCount(value: Int): String = String.format("%,d", value)

private fun formatProfileListeningTime(minutes: Long): String {
    val days = minutes / (24 * 60)
    val hours = (minutes % (24 * 60)) / 60
    val remainingMinutes = minutes % 60
    return when {
        days > 0 -> "${formatProfileStatCount(days.toInt())}d ${hours}h"
        hours > 0 -> "${hours}h ${remainingMinutes}m"
        else -> "${remainingMinutes}m"
    }
}

private val BirthdayMonthNames =
    listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

@Composable
private fun BirthdayCard(
    monthDay: String,
    name: String,
    onEdit: () -> Unit,
) {
    val calendar = Calendar.getInstance()
    val todayMonth = calendar.get(Calendar.MONTH) + 1
    val todayDay = calendar.get(Calendar.DAY_OF_MONTH)
    val isToday = Birthday.isOn(monthDay, todayMonth, todayDay)
    val displayName = name.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()

    val title: String
    val subtitle: String
    when {
        monthDay.isBlank() -> {
            title = "Tanggal ulang tahun"
            subtitle = "Atur tanggalmu untuk dapat ucapan di hari spesial"
        }
        isToday -> {
            title = "Selamat ulang tahun$displayName!"
            subtitle = "Hari ini spesialmu. Ketuk untuk ubah tanggal"
        }
        else -> {
            val month = BirthdayMonthNames[monthDay.substring(3, 5).toInt() - 1]
            title = "Ulang tahun: ${monthDay.substring(3, 5).toInt()} $month"
            subtitle = "Ketuk untuk ubah"
        }
    }

    GroupedCard {
        ProfileRow(
            icon = MetrolistIcons.Filled.Favorite,
            title = title,
            subtitle = subtitle,
            onClick = onEdit,
        )
    }
}

@Composable
private fun BirthdayDialog(
    initialMonthDay: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (monthDay: String, name: String) -> Unit,
) {
    val initialMonth = initialMonthDay.takeIf { it.length == 5 }?.substring(0, 2)?.toIntOrNull()
    val initialDay = initialMonthDay.takeIf { it.length == 5 }?.substring(3, 5)?.toIntOrNull()
    var month by remember { mutableStateOf(initialMonth ?: 1) }
    var dayText by remember { mutableStateOf(initialDay?.toString() ?: "") }
    var name by remember { mutableStateOf(initialName) }
    val encoded = Birthday.encode(month, dayText.toIntOrNull() ?: 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tanggal ulang tahun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bulan", fontWeight = FontWeight.SemiBold)
                BirthdayMonthNames.chunked(4).forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEachIndexed { colIndex, label ->
                            val index = rowIndex * 4 + colIndex + 1
                            val selected = index == month
                            TextButton(
                                onClick = { month = index },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = label.take(3),
                                    color =
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { value -> dayText = value.filter { it.isDigit() }.take(2) },
                    label = { Text("Tanggal (1-31)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = dayText.isNotEmpty() && encoded.isEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nama (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(encoded, name) },
                enabled = encoded.isNotEmpty(),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                if (initialMonthDay.isNotBlank()) {
                    TextButton(onClick = { onSave("", "") }) {
                        Text("Hapus")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        },
    )
}
