package com.metrolist.android.ui.screens.anime

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.shared.api.anime.AnimeApiClient
import com.metrolist.shared.api.anime.AnimeBookmark
import com.metrolist.shared.api.anime.AnimeDetail
import com.metrolist.shared.api.anime.AnimeEpisodeRef
import com.metrolist.shared.api.anime.AnimeEpisodeStream
import com.metrolist.shared.api.anime.AnimeGenre
import com.metrolist.shared.api.anime.AnimePagination
import com.metrolist.shared.api.anime.AnimeScheduleDay
import com.metrolist.shared.api.anime.AnimeSummary
import com.metrolist.shared.api.anime.AnimeWatchHistory
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val AnimeAccent = Color(0xFFFF4D8D)
private val AnimeAccentAlt = Color(0xFF8B5CF6)
private val AnimeBg = Color(0xFF06060A)

private enum class AnimeTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", MetrolistIcons.Filled.Home),
    EXPLORE("Jelajah", MetrolistIcons.Filled.Movie),
    SCHEDULE("Jadwal", MetrolistIcons.Filled.Tv),
    LIBRARY("Koleksi", MetrolistIcons.Filled.Bookmark),
}

private sealed class AnimeOverlay {
    data object None : AnimeOverlay()

    data class Detail(val animeId: String, val fallbackTitle: String = "", val fallbackPoster: String = "") : AnimeOverlay()

    data class Watch(
        val animeId: String,
        val animeTitle: String,
        val animePoster: String,
        val episodeId: String,
        val episodeTitle: String,
        val episodeNumber: Int,
        val knownEpisodes: List<AnimeEpisodeRef>,
    ) : AnimeOverlay()
}

private fun ensureAnimeDeviceToken(): String {
    val existing = Settings.shared.animeDeviceToken.trim()
    if (existing.length >= 16) return existing
    val generated = "avyra_${UUID.randomUUID().toString().replace("-", "")}"
    Settings.shared.animeDeviceToken = generated
    return generated
}

@Composable
fun AnimeModeScreen(
    onOpenDrawer: () -> Unit,
    onSwitchToMusic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceToken = remember { ensureAnimeDeviceToken() }

    var activeTab by remember { mutableStateOf(AnimeTab.HOME) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchLoading by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var overlayStack by remember { mutableStateOf<List<AnimeOverlay>>(emptyList()) }
    val currentOverlay = overlayStack.lastOrNull() ?: AnimeOverlay.None

    // Home state
    var homeLoading by remember { mutableStateOf(true) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var ongoingHome by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var completedHome by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var homeCached by remember { mutableStateOf(false) }

    // Explore state
    var exploreFilter by remember { mutableStateOf("ongoing") } // "ongoing" | "completed" | "genre"
    var genres by remember { mutableStateOf<List<AnimeGenre>>(emptyList()) }
    var selectedGenre by remember { mutableStateOf<AnimeGenre?>(null) }
    var exploreItems by remember { mutableStateOf<List<AnimeSummary>>(emptyList()) }
    var explorePagination by remember { mutableStateOf(AnimePagination()) }
    var exploreLoading by remember { mutableStateOf(false) }
    var exploreError by remember { mutableStateOf<String?>(null) }

    // Schedule state
    var scheduleDays by remember { mutableStateOf<List<AnimeScheduleDay>>(emptyList()) }
    var selectedDayIndex by remember { mutableIntStateOf(0) }
    var scheduleLoading by remember { mutableStateOf(false) }
    var scheduleError by remember { mutableStateOf<String?>(null) }

    // Supabase user state
    var bookmarks by remember { mutableStateOf<List<AnimeBookmark>>(emptyList()) }
    var history by remember { mutableStateOf<List<AnimeWatchHistory>>(emptyList()) }
    var libraryTab by remember { mutableIntStateOf(0) } // 0 = Favorit, 1 = Riwayat

    fun refreshSupabaseLibrary() {
        scope.launch {
            runCatching { AnimeApiClient.listBookmarks(deviceToken) }.onSuccess { bookmarks = it }
            runCatching { AnimeApiClient.listHistory(deviceToken) }.onSuccess { history = it }
        }
    }

    fun loadHome() {
        scope.launch {
            homeLoading = true
            homeError = null
            runCatching { AnimeApiClient.getHome() }
                .onSuccess {
                    ongoingHome = it.ongoing
                    completedHome = it.completed
                    homeCached = it.cached
                }
                .onFailure { homeError = it.message ?: "Gagal memuat katalog anime" }
            homeLoading = false
        }
    }

    fun loadExplore(
        filter: String = exploreFilter,
        genre: AnimeGenre? = selectedGenre,
        page: Int = 1,
        append: Boolean = false,
    ) {
        scope.launch {
            exploreLoading = true
            exploreError = null
            runCatching {
                when {
                    filter == "genre" && genre != null -> AnimeApiClient.getByGenre(genre.id, page)
                    filter == "completed" -> AnimeApiClient.getCompleted(page)
                    else -> AnimeApiClient.getOngoing(page)
                }
            }.onSuccess { payload ->
                exploreItems =
                    if (append) {
                        (exploreItems + payload.items).distinctBy { it.id }
                    } else {
                        payload.items
                    }
                explorePagination = payload.pagination
            }.onFailure {
                exploreError = it.message ?: "Gagal memuat daftar anime"
            }
            exploreLoading = false
        }
    }

    fun loadSchedule() {
        scope.launch {
            scheduleLoading = true
            scheduleError = null
            runCatching { AnimeApiClient.getSchedule() }
                .onSuccess { scheduleDays = it }
                .onFailure { scheduleError = it.message ?: "Gagal memuat jadwal rilis" }
            scheduleLoading = false
        }
    }

    fun openDetail(
        animeId: String,
        title: String = "",
        poster: String = "",
    ) {
        overlayStack = overlayStack + AnimeOverlay.Detail(animeId, title, poster)
    }

    fun openWatch(
        animeId: String,
        animeTitle: String,
        animePoster: String,
        ep: AnimeEpisodeRef,
        allEpisodes: List<AnimeEpisodeRef>,
    ) {
        overlayStack =
            overlayStack +
                AnimeOverlay.Watch(
                    animeId = animeId,
                    animeTitle = animeTitle,
                    animePoster = animePoster,
                    episodeId = ep.episodeId,
                    episodeTitle = ep.title,
                    episodeNumber = ep.number,
                    knownEpisodes = allEpisodes,
                )
        scope.launch {
            runCatching {
                AnimeApiClient.upsertHistory(
                    deviceToken = deviceToken,
                    animeId = animeId,
                    title = animeTitle,
                    poster = animePoster,
                    episodeId = ep.episodeId,
                    episodeTitle = ep.title,
                    episodeNumber = ep.number,
                )
            }.onSuccess { saved ->
                if (saved != null) {
                    history = listOf(saved) + history.filterNot { it.animeId == saved.animeId }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadHome()
        refreshSupabaseLibrary()
        runCatching { AnimeApiClient.getGenres() }.onSuccess { genres = it }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            AnimeTab.EXPLORE -> if (exploreItems.isEmpty() && !exploreLoading) loadExplore()
            AnimeTab.SCHEDULE -> if (scheduleDays.isEmpty() && !scheduleLoading) loadSchedule()
            AnimeTab.LIBRARY -> refreshSupabaseLibrary()
            AnimeTab.HOME -> Unit
        }
    }

    LaunchedEffect(searchQuery, searchOpen) {
        if (!searchOpen) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            searchError = null
            searchLoading = false
            return@LaunchedEffect
        }
        delay(350)
        searchLoading = true
        searchError = null
        runCatching { AnimeApiClient.search(q) }
            .onSuccess { searchResults = it }
            .onFailure { searchError = it.message ?: "Pencarian gagal" }
        searchLoading = false
    }

    BackHandler(enabled = true) {
        when {
            overlayStack.isNotEmpty() -> overlayStack = overlayStack.dropLast(1)
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            activeTab != AnimeTab.HOME -> activeTab = AnimeTab.HOME
            else -> onSwitchToMusic()
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to AnimeAccent.copy(alpha = 0.22f),
                        0.28f to AnimeAccentAlt.copy(alpha = 0.10f),
                        0.62f to AnimeBg,
                        1.0f to AnimeBg,
                    ),
                ),
    ) {
        AnimatedContent(
            targetState = currentOverlay,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "animeOverlay",
        ) { overlay ->
            when (overlay) {
                is AnimeOverlay.Watch -> {
                    AnimeWatchPage(
                        overlay = overlay,
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onSelectEpisode = { nextEp ->
                            overlayStack = overlayStack.dropLast(1)
                            openWatch(
                                animeId = overlay.animeId,
                                animeTitle = overlay.animeTitle,
                                animePoster = overlay.animePoster,
                                ep = nextEp,
                                allEpisodes = overlay.knownEpisodes,
                            )
                        },
                        onSwitchById = { epId, label ->
                            val found = overlay.knownEpisodes.find { it.episodeId == epId }
                            val target = found ?: AnimeEpisodeRef(episodeId = epId, title = label, number = 0)
                            overlayStack = overlayStack.dropLast(1)
                            openWatch(
                                animeId = overlay.animeId,
                                animeTitle = overlay.animeTitle,
                                animePoster = overlay.animePoster,
                                ep = target,
                                allEpisodes = overlay.knownEpisodes,
                            )
                        },
                        onOpenExternal = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                Toast.makeText(context, "Tidak bisa membuka browser", Toast.LENGTH_SHORT).show()
                            }
                        },
                        watchedSet = history.find { it.animeId == overlay.animeId }?.watchedEpisodes.orEmpty(),
                    )
                }

                is AnimeOverlay.Detail -> {
                    AnimeDetailPage(
                        animeId = overlay.animeId,
                        fallbackTitle = overlay.fallbackTitle,
                        fallbackPoster = overlay.fallbackPoster,
                        isBookmarked = bookmarks.any { it.animeId == overlay.animeId },
                        watchHistory = history.find { it.animeId == overlay.animeId },
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onToggleBookmark = { detail ->
                            scope.launch {
                                runCatching {
                                    AnimeApiClient.toggleBookmark(
                                        deviceToken = deviceToken,
                                        animeId = detail.id,
                                        title = detail.title,
                                        poster = detail.poster,
                                        score = detail.score,
                                        status = detail.status,
                                        episodesTotal = detail.episodesCount,
                                    )
                                }.onSuccess { saved ->
                                    bookmarks =
                                        if (saved) {
                                            listOf(
                                                AnimeBookmark(
                                                    animeId = detail.id,
                                                    title = detail.title,
                                                    poster = detail.poster,
                                                    score = detail.score,
                                                    status = detail.status,
                                                    episodesTotal = detail.episodesCount,
                                                ),
                                            ) + bookmarks.filterNot { it.animeId == detail.id }
                                        } else {
                                            bookmarks.filterNot { it.animeId == detail.id }
                                        }
                                    Toast.makeText(
                                        context,
                                        if (saved) "Disimpan ke Favorit (Supabase)" else "Dihapus dari Favorit",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(context, "Gagal menyimpan favorit", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onWatchEpisode = { detail, ep ->
                            openWatch(detail.id, detail.title, detail.poster, ep, detail.episodes)
                        },
                        onOpenGenre = { g ->
                            overlayStack = emptyList()
                            selectedGenre = g
                            exploreFilter = "genre"
                            activeTab = AnimeTab.EXPLORE
                            loadExplore(filter = "genre", genre = g, page = 1, append = false)
                        },
                        onOpenRecommended = { rec ->
                            openDetail(rec.id, rec.title, rec.poster)
                        },
                    )
                }

                AnimeOverlay.None -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                            // Top Liquid Glass Header
                            AnimeTopBar(
                                searchOpen = searchOpen,
                                searchQuery = searchQuery,
                                cached = homeCached,
                                onSearchQueryChange = { searchQuery = it },
                                onOpenDrawer = onOpenDrawer,
                                onToggleSearch = {
                                    searchOpen = !searchOpen
                                    if (!searchOpen) searchQuery = ""
                                },
                                onSwitchToMusic = onSwitchToMusic,
                            )

                            if (searchOpen) {
                                AnimeSearchContent(
                                    query = searchQuery,
                                    loading = searchLoading,
                                    error = searchError,
                                    results = searchResults,
                                    onClick = { openDetail(it.id, it.title, it.poster) },
                                )
                            } else {
                                when (activeTab) {
                                    AnimeTab.HOME ->
                                        AnimeHomeTab(
                                            loading = homeLoading,
                                            error = homeError,
                                            ongoing = ongoingHome,
                                            completed = completedHome,
                                            history = history,
                                            onRetry = ::loadHome,
                                            onAnimeClick = { openDetail(it.id, it.title, it.poster) },
                                            onResumeHistory = { h ->
                                                openWatch(
                                                    animeId = h.animeId,
                                                    animeTitle = h.title,
                                                    animePoster = h.poster,
                                                    ep =
                                                        AnimeEpisodeRef(
                                                            episodeId = h.lastEpisodeId,
                                                            title = h.lastEpisodeTitle.ifBlank { "Episode ${h.lastEpisodeNumber}" },
                                                            number = h.lastEpisodeNumber,
                                                        ),
                                                    allEpisodes = emptyList(),
                                                )
                                            },
                                            onSeeAllOngoing = {
                                                exploreFilter = "ongoing"
                                                selectedGenre = null
                                                activeTab = AnimeTab.EXPLORE
                                                loadExplore(filter = "ongoing", genre = null, page = 1, append = false)
                                            },
                                            onSeeAllCompleted = {
                                                exploreFilter = "completed"
                                                selectedGenre = null
                                                activeTab = AnimeTab.EXPLORE
                                                loadExplore(filter = "completed", genre = null, page = 1, append = false)
                                            },
                                        )

                                    AnimeTab.EXPLORE ->
                                        AnimeExploreTab(
                                            filter = exploreFilter,
                                            genres = genres,
                                            selectedGenre = selectedGenre,
                                            items = exploreItems,
                                            pagination = explorePagination,
                                            loading = exploreLoading,
                                            error = exploreError,
                                            onSelectFilter = { f ->
                                                exploreFilter = f
                                                selectedGenre = null
                                                loadExplore(filter = f, genre = null, page = 1, append = false)
                                            },
                                            onSelectGenre = { g ->
                                                exploreFilter = "genre"
                                                selectedGenre = g
                                                loadExplore(filter = "genre", genre = g, page = 1, append = false)
                                            },
                                            onLoadMore = {
                                                if (explorePagination.hasNextPage && !exploreLoading) {
                                                    loadExplore(page = explorePagination.currentPage + 1, append = true)
                                                }
                                            },
                                            onRetry = { loadExplore() },
                                            onAnimeClick = { openDetail(it.id, it.title, it.poster) },
                                        )

                                    AnimeTab.SCHEDULE ->
                                        AnimeScheduleTab(
                                            days = scheduleDays,
                                            selectedDayIndex = selectedDayIndex,
                                            loading = scheduleLoading,
                                            error = scheduleError,
                                            onSelectDay = { selectedDayIndex = it },
                                            onRetry = ::loadSchedule,
                                            onAnimeClick = { openDetail(it.id, it.title, it.poster) },
                                        )

                                    AnimeTab.LIBRARY ->
                                        AnimeLibraryTab(
                                            subTab = libraryTab,
                                            bookmarks = bookmarks,
                                            history = history,
                                            onSelectSubTab = { libraryTab = it },
                                            onBookmarkClick = { b -> openDetail(b.animeId, b.title, b.poster) },
                                            onHistoryClick = { h ->
                                                openWatch(
                                                    animeId = h.animeId,
                                                    animeTitle = h.title,
                                                    animePoster = h.poster,
                                                    ep =
                                                        AnimeEpisodeRef(
                                                            episodeId = h.lastEpisodeId,
                                                            title = h.lastEpisodeTitle.ifBlank { "Episode ${h.lastEpisodeNumber}" },
                                                            number = h.lastEpisodeNumber,
                                                        ),
                                                    allEpisodes = emptyList(),
                                                )
                                            },
                                            onRemoveHistory = { animeId ->
                                                scope.launch {
                                                    runCatching { AnimeApiClient.removeHistory(deviceToken, animeId) }
                                                        .onSuccess { history = history.filterNot { it.animeId == animeId } }
                                                }
                                            },
                                            onClearHistory = {
                                                scope.launch {
                                                    runCatching { AnimeApiClient.clearHistory(deviceToken) }
                                                        .onSuccess { history = emptyList() }
                                                }
                                            },
                                        )
                                }
                            }
                        }

                        // Floating Obsidian Liquid Glass Bottom Navigation
                        if (!searchOpen) {
                            AnimeFloatingBottomNav(
                                activeTab = activeTab,
                                onSelectTab = { activeTab = it },
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeTopBar(
    searchOpen: Boolean,
    searchQuery: String,
    cached: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onToggleSearch: () -> Unit,
    onSwitchToMusic: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassCircleButton(icon = MetrolistIcons.Filled.Menu, desc = "Menu Mode", onClick = onOpenDrawer)
        if (searchOpen) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Cari judul anime…",
                        color = Color.White.copy(alpha = 0.45f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    cursorBrush = SolidColor(AnimeAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            GlassCircleButton(icon = MetrolistIcons.Filled.Close, desc = "Tutup pencarian", onClick = onToggleSearch)
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Avyra Anime",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AnimeAccent.copy(alpha = 0.24f))
                                .border(0.8.dp, AnimeAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = if (cached) "CLOUD" else "LIVE",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
                Text(
                    text = "Streaming Sub Indo",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                )
            }
            GlassCircleButton(icon = MetrolistIcons.Filled.MusicNote, desc = "Mode Musik", onClick = onSwitchToMusic)
            GlassCircleButton(icon = MetrolistIcons.Filled.Search, desc = "Cari Anime", onClick = onToggleSearch)
        }
    }
}

@Composable
private fun GlassCircleButton(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun AnimeFloatingBottomNav(
    activeTab: AnimeTab,
    onSelectTab: (AnimeTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Color(0xFF14141C).copy(alpha = 0.90f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(31.dp))
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        AnimeTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (selected) AnimeAccent.copy(alpha = 0.24f) else Color.Transparent,
                        )
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) AnimeAccent.copy(alpha = 0.55f) else Color.Transparent,
                            shape = RoundedCornerShape(24.dp),
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.size(20.dp),
                )
                if (selected) {
                    Text(
                        text = tab.label,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeHomeTab(
    loading: Boolean,
    error: String?,
    ongoing: List<AnimeSummary>,
    completed: List<AnimeSummary>,
    history: List<AnimeWatchHistory>,
    onRetry: () -> Unit,
    onAnimeClick: (AnimeSummary) -> Unit,
    onResumeHistory: (AnimeWatchHistory) -> Unit,
    onSeeAllOngoing: () -> Unit,
    onSeeAllCompleted: () -> Unit,
) {
    if (loading && ongoing.isEmpty()) {
        CenteredLoader("Memuat katalog anime…")
        return
    }
    if (error != null && ongoing.isEmpty()) {
        CenteredError(error, onRetry)
        return
    }
    val hero = ongoing.firstOrNull()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (hero != null) {
            item(key = "hero") {
                AnimeHeroCard(
                    anime = hero,
                    onClick = { onAnimeClick(hero) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        if (history.isNotEmpty()) {
            item(key = "continue") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Lanjutkan Menonton", subtitle = "Tersinkron Supabase")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(history.take(12), key = { it.animeId }) { h ->
                            HistoryMiniCard(item = h, onClick = { onResumeHistory(h) })
                        }
                    }
                }
            }
        }
        if (ongoing.isNotEmpty()) {
            item(key = "ongoing") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Sedang Tayang",
                        actionText = "Lihat semua",
                        onAction = onSeeAllOngoing,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(ongoing, key = { it.id }) { item ->
                            AnimePosterCard(item = item, onClick = { onAnimeClick(item) })
                        }
                    }
                }
            }
        }
        if (completed.isNotEmpty()) {
            item(key = "completed") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Baru Tamat",
                        actionText = "Lihat semua",
                        onAction = onSeeAllCompleted,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(completed, key = { it.id }) { item ->
                            AnimePosterCard(item = item, onClick = { onAnimeClick(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeHeroCard(
    anime: AnimeSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(238.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.2.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(26.dp))
                .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = anime.poster,
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(10.dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.88f),
                        0.58f to Color.Black.copy(alpha = 0.52f),
                        1.0f to Color.Black.copy(alpha = 0.30f),
                    ),
                ),
        )
        Row(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                model = anime.poster,
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .width(126.dp)
                        .height(186.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AnimeAccent.copy(alpha = 0.30f))
                            .border(1.dp, AnimeAccent.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "UNGGULAN",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp,
                    )
                }
                Text(
                    text = anime.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta =
                    buildList {
                        if (anime.episodes > 0) add("Ep ${anime.episodes}")
                        if (anime.releaseDay.isNotBlank()) add(anime.releaseDay)
                        if (anime.latestReleaseDate.isNotBlank()) add(anime.latestReleaseDate)
                    }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(AnimeAccent, AnimeAccentAlt)))
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tonton",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 11.sp,
                )
            }
        }
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                color = AnimeAccent,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun AnimePosterCard(
    item: AnimeSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(126.dp).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.70f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
        ) {
            AsyncImage(
                model = item.poster,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.score.isNotBlank()) {
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.70f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Star,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = item.score,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (item.episodes > 0) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(AnimeAccent.copy(alpha = 0.88f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "Ep ${item.episodes}",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        Text(
            text = item.title,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HistoryMiniCard(
    item: AnimeWatchHistory,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .width(236.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AsyncImage(
            model = item.poster,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .width(50.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    if (item.lastEpisodeNumber > 0) {
                        "Lanjut Ep ${item.lastEpisodeNumber}"
                    } else {
                        "Lanjut menonton"
                    },
                color = AnimeAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AnimeExploreTab(
    filter: String,
    genres: List<AnimeGenre>,
    selectedGenre: AnimeGenre?,
    items: List<AnimeSummary>,
    pagination: AnimePagination,
    loading: Boolean,
    error: String?,
    onSelectFilter: (String) -> Unit,
    onSelectGenre: (AnimeGenre) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onAnimeClick: (AnimeSummary) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "filters") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill("Ongoing", filter == "ongoing") { onSelectFilter("ongoing") }
                FilterPill("Tamat", filter == "completed") { onSelectFilter("completed") }
            }
        }
        if (genres.isNotEmpty()) {
            item(key = "genres") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    genres.forEach { g ->
                        val active = filter == "genre" && selectedGenre?.id == g.id
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) AnimeAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                                    .border(
                                        1.dp,
                                        if (active) AnimeAccent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onSelectGenre(g) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = g.title,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        if (error != null && items.isEmpty()) {
            item(key = "err") { CenteredError(error, onRetry) }
        } else if (loading && items.isEmpty()) {
            item(key = "load") { CenteredLoader("Memuat katalog…") }
        } else {
            val rows = items.chunked(3)
            items(rows) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { anime ->
                        AnimePosterCard(
                            item = anime,
                            onClick = { onAnimeClick(anime) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (pagination.hasNextPage) {
                item(key = "more") {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                                .clickable(enabled = !loading, onClick = onLoadMore)
                                .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = AnimeAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text(
                                text = "Muat halaman ${pagination.currentPage + 1} / ${pagination.totalPages}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeScheduleTab(
    days: List<AnimeScheduleDay>,
    selectedDayIndex: Int,
    loading: Boolean,
    error: String?,
    onSelectDay: (Int) -> Unit,
    onRetry: () -> Unit,
    onAnimeClick: (AnimeSummary) -> Unit,
) {
    if (loading && days.isEmpty()) {
        CenteredLoader("Memuat jadwal rilis…")
        return
    }
    if (error != null && days.isEmpty()) {
        CenteredError(error, onRetry)
        return
    }
    val safeIndex = selectedDayIndex.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val currentDay = days.getOrNull(safeIndex)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "day_pills") {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                days.forEachIndexed { idx, d ->
                    FilterPill(d.day, idx == safeIndex) { onSelectDay(idx) }
                }
            }
        }
        val rows = currentDay?.anime.orEmpty().chunked(3)
        items(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { anime ->
                    AnimePosterCard(
                        item = anime,
                        onClick = { onAnimeClick(anime) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AnimeLibraryTab(
    subTab: Int,
    bookmarks: List<AnimeBookmark>,
    history: List<AnimeWatchHistory>,
    onSelectSubTab: (Int) -> Unit,
    onBookmarkClick: (AnimeBookmark) -> Unit,
    onHistoryClick: (AnimeWatchHistory) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "subtabs") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill("Favorit (${bookmarks.size})", subTab == 0) { onSelectSubTab(0) }
                FilterPill("Riwayat (${history.size})", subTab == 1) { onSelectSubTab(1) }
                Spacer(Modifier.weight(1f))
                if (subTab == 1 && history.isNotEmpty()) {
                    Text(
                        text = "Hapus semua",
                        color = Color(0xFFF87171),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onClearHistory).padding(6.dp),
                    )
                }
            }
        }
        if (subTab == 0) {
            if (bookmarks.isEmpty()) {
                item(key = "empty_bm") {
                    EmptyMessage("Belum ada anime favorit.\nSimpan dari halaman detail — tersinkron otomatis ke Supabase.")
                }
            } else {
                val rows = bookmarks.chunked(3)
                items(rows) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { b ->
                            AnimePosterCard(
                                item =
                                    AnimeSummary(
                                        id = b.animeId,
                                        title = b.title,
                                        poster = b.poster,
                                        score = b.score,
                                        episodes = b.episodesTotal,
                                        status = b.status,
                                    ),
                                onClick = { onBookmarkClick(b) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                item(key = "empty_hist") {
                    EmptyMessage("Belum ada riwayat tontonan.\nEpisode yang kamu putar tersimpan otomatis di Supabase.")
                }
            } else {
                items(history, key = { it.animeId }) { h ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                                .clickable { onHistoryClick(h) }
                                .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = h.poster,
                            contentDescription = h.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(54.dp).height(74.dp).clip(RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = h.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Terakhir: ${h.lastEpisodeTitle.ifBlank { "Episode ${h.lastEpisodeNumber}" }}",
                                color = AnimeAccent,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${h.watchedEpisodes.size} episode ditonton",
                                color = Color.White.copy(alpha = 0.50f),
                                fontSize = 11.sp,
                            )
                        }
                        Icon(
                            imageVector = MetrolistIcons.Filled.Delete,
                            contentDescription = "Hapus riwayat",
                            tint = Color.White.copy(alpha = 0.50f),
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemoveHistory(h.animeId) }
                                    .padding(6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeSearchContent(
    query: String,
    loading: Boolean,
    error: String?,
    results: List<AnimeSummary>,
    onClick: (AnimeSummary) -> Unit,
) {
    when {
        query.trim().length < 2 -> EmptyMessage("Ketik minimal 2 huruf untuk mencari anime Sub Indo…")
        loading -> CenteredLoader("Mencari \"$query\"…")
        error != null -> EmptyMessage(error)
        results.isEmpty() -> EmptyMessage("Tidak ada hasil untuk \"$query\"")
        else ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val rows = results.chunked(3)
                items(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { anime ->
                            AnimePosterCard(item = anime, onClick = { onClick(anime) }, modifier = Modifier.weight(1f))
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
    }
}

@Composable
private fun AnimeDetailPage(
    animeId: String,
    fallbackTitle: String,
    fallbackPoster: String,
    isBookmarked: Boolean,
    watchHistory: AnimeWatchHistory?,
    onBack: () -> Unit,
    onToggleBookmark: (AnimeDetail) -> Unit,
    onWatchEpisode: (AnimeDetail, AnimeEpisodeRef) -> Unit,
    onOpenGenre: (AnimeGenre) -> Unit,
    onOpenRecommended: (AnimeSummary) -> Unit,
) {
    var loading by remember(animeId) { mutableStateOf(true) }
    var error by remember(animeId) { mutableStateOf<String?>(null) }
    var detail by remember(animeId) { mutableStateOf<AnimeDetail?>(null) }
    var reverseOrder by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(animeId, retryTick) {
        loading = true
        error = null
        runCatching { AnimeApiClient.getDetail(animeId) }
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Gagal memuat detail anime" }
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize().background(AnimeBg)) {
        val poster = detail?.poster?.ifBlank { fallbackPoster } ?: fallbackPoster
        if (poster.isNotBlank()) {
            AsyncImage(
                model = poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(340.dp).blur(24.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.40f),
                            0.65f to AnimeBg.copy(alpha = 0.85f),
                            1.0f to AnimeBg,
                        ),
                    ),
            )
        }

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassCircleButton(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
                val d = detail
                if (d != null) {
                    GlassCircleButton(
                        icon = if (isBookmarked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Filled.FavoriteBorder,
                        desc = "Favorit",
                        onClick = { onToggleBookmark(d) },
                    )
                }
            }

            when {
                loading -> CenteredLoader("Memuat $fallbackTitle…")
                error != null || detail == null -> CenteredError(error ?: "Anime tidak ditemukan") { retryTick++ }
                else -> {
                    val d = detail!!
                    val displayedEpisodes =
                        remember(d.episodes, reverseOrder) {
                            if (reverseOrder) d.episodes.reversed() else d.episodes
                        }
                    val resumeEp =
                        remember(d.episodes, watchHistory) {
                            watchHistory?.let { h -> d.episodes.find { it.episodeId == h.lastEpisodeId } }
                                ?: d.episodes.minByOrNull { if (it.number > 0) it.number else Int.MAX_VALUE }
                                ?: d.episodes.firstOrNull()
                        }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "header") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                AsyncImage(
                                    model = d.poster,
                                    contentDescription = d.title,
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .width(120.dp)
                                            .height(174.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = d.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (d.japanese.isNotBlank()) {
                                        Text(
                                            text = d.japanese,
                                            color = Color.White.copy(alpha = 0.58f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (d.score.isNotBlank()) MetaChip("★ ${d.score}", AnimeAccent)
                                        if (d.status.isNotBlank()) MetaChip(d.status, Color.White.copy(alpha = 0.14f))
                                    }
                                    val subMeta = listOf(d.type, d.duration, d.studios).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (subMeta.isNotBlank()) {
                                        Text(
                                            text = subMeta,
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 11.5.sp,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }

                        if (resumeEp != null) {
                            item(key = "cta") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(AnimeAccent, AnimeAccentAlt)))
                                            .clickable { onWatchEpisode(d, resumeEp) }
                                            .padding(vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text =
                                            if (watchHistory != null && watchHistory.lastEpisodeId == resumeEp.episodeId) {
                                                "Lanjutkan Ep ${resumeEp.number.takeIf { it > 0 } ?: ""}"
                                            } else {
                                                "Tonton Ep ${resumeEp.number.takeIf { it > 0 } ?: 1}"
                                            },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        if (d.genres.isNotEmpty()) {
                            item(key = "genres") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    d.genres.forEach { g ->
                                        Box(
                                            modifier =
                                                Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                                                    .clickable { onOpenGenre(g) }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(text = g.title, color = Color.White, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (d.synopsis.isNotBlank()) {
                            item(key = "synopsis") {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Sinopsis",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = d.synopsis,
                                        color = Color.White.copy(alpha = 0.72f),
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 19.sp,
                                    )
                                }
                            }
                        }

                        item(key = "ep_header") {
                            SectionHeader(
                                title = "Daftar Episode (${d.episodes.size})",
                                actionText = if (reverseOrder) "Terlama" else "Terbaru",
                                onAction = { reverseOrder = !reverseOrder },
                            )
                        }

                        items(displayedEpisodes, key = { it.episodeId }) { ep ->
                            val watched = watchHistory?.watchedEpisodes?.contains(ep.episodeId) == true
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (watched) AnimeAccent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.055f),
                                        )
                                        .border(
                                            1.dp,
                                            if (watched) AnimeAccent.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.10f),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable { onWatchEpisode(d, ep) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (watched) AnimeAccent else Color.White.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (watched) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ep.number > 0) "Episode ${ep.number}" else ep.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = listOfNotNull(ep.date.takeIf { it.isNotBlank() }, if (watched) "Sudah ditonton" else null).joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            color = if (watched) AnimeAccent else Color.White.copy(alpha = 0.50f),
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = MetrolistIcons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.45f),
                                )
                            }
                        }

                        if (d.recommended.isNotEmpty()) {
                            item(key = "recommended") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SectionHeader(title = "Rekomendasi")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(d.recommended, key = { it.id }) { rec ->
                                            AnimePosterCard(item = rec, onClick = { onOpenRecommended(rec) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeWatchPage(
    overlay: AnimeOverlay.Watch,
    watchedSet: Set<String>,
    onBack: () -> Unit,
    onSelectEpisode: (AnimeEpisodeRef) -> Unit,
    onSwitchById: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember(overlay.episodeId) { mutableStateOf(true) }
    var error by remember(overlay.episodeId) { mutableStateOf<String?>(null) }
    var stream by remember(overlay.episodeId) { mutableStateOf<AnimeEpisodeStream?>(null) }
    var activeUrl by remember(overlay.episodeId) { mutableStateOf("") }
    var activeLabel by remember(overlay.episodeId) { mutableStateOf("Default") }
    var resolvingServer by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(overlay.episodeId, retryTick) {
        loading = true
        error = null
        runCatching { AnimeApiClient.getEpisode(overlay.episodeId) }
            .onSuccess { ep ->
                stream = ep
                activeUrl = ep.defaultStreamingUrl
                activeLabel = "Default"
            }
            .onFailure { error = it.message ?: "Gagal memuat stream episode" }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().background(AnimeBg).statusBarsPadding().navigationBarsPadding()) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassCircleButton(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = overlay.animeTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (overlay.episodeNumber > 0) {
                            "Episode ${overlay.episodeNumber} · $activeLabel"
                        } else {
                            "${overlay.episodeTitle} · $activeLabel"
                        },
                    color = AnimeAccent,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (activeUrl.isNotBlank()) {
                GlassCircleButton(MetrolistIcons.Filled.Refresh, "Muat ulang") { reloadKey++ }
                GlassCircleButton(MetrolistIcons.AutoMirrored.Filled.OpenInNew, "Buka di Browser") {
                    onOpenExternal(activeUrl)
                }
            }
        }

        // Video player stage
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            when {
                loading || resolvingServer -> CircularProgressIndicator(color = AnimeAccent, strokeWidth = 2.5.dp)
                error != null || activeUrl.isBlank() ->
                    CenteredError(error ?: "URL streaming tidak tersedia") { retryTick++ }
                else ->
                    AnimeWebVideoPlayer(
                        url = activeUrl,
                        reloadKey = reloadKey,
                        accentColor = AnimeAccent,
                        modifier = Modifier.fillMaxSize(),
                    )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val s = stream
            if (s != null && (s.prevEpisodeId != null || s.nextEpisodeId != null)) {
                item(key = "nav_ep") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val prevId = s.prevEpisodeId
                        val nextId = s.nextEpisodeId
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = if (prevId != null) 0.09f else 0.03f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .clickable(enabled = prevId != null) {
                                        if (prevId != null) onSwitchById(prevId, "Episode Sebelumnya")
                                    }
                                    .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "← Sebelumnya",
                                color = Color.White.copy(alpha = if (prevId != null) 1f else 0.35f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (nextId != null) {
                                            Brush.linearGradient(listOf(AnimeAccent, AnimeAccentAlt))
                                        } else {
                                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.03f), Color.White.copy(alpha = 0.03f)))
                                        },
                                    )
                                    .clickable(enabled = nextId != null) {
                                        if (nextId != null) onSwitchById(nextId, "Episode Berikutnya")
                                    }
                                    .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Berikutnya →",
                                color = Color.White.copy(alpha = if (nextId != null) 1f else 0.35f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
            }

            if (s != null && s.qualities.isNotEmpty()) {
                item(key = "servers") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Pilih Kualitas & Server",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        s.qualities.forEach { q ->
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = q.title,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.width(42.dp),
                                )
                                q.servers.forEach { srv ->
                                    val label = "${q.title} · ${srv.title}"
                                    FilterPill(label = srv.title, selected = activeLabel == label) {
                                        scope.launch {
                                            resolvingServer = true
                                            runCatching { AnimeApiClient.resolveServerUrl(srv.serverId) }
                                                .onSuccess { resolved ->
                                                    activeUrl = resolved
                                                    activeLabel = label
                                                    reloadKey++
                                                }
                                                .onFailure { error = it.message ?: "Server gagal dimuat" }
                                            resolvingServer = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (overlay.knownEpisodes.isNotEmpty()) {
                item(key = "other_eps") {
                    Text(
                        text = "Episode Lainnya",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                val rows = overlay.knownEpisodes.chunked(4)
                items(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { ep ->
                            val active = ep.episodeId == overlay.episodeId
                            val watched = watchedSet.contains(ep.episodeId)
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                active -> AnimeAccent
                                                watched -> AnimeAccent.copy(alpha = 0.20f)
                                                else -> Color.White.copy(alpha = 0.06f)
                                            },
                                        )
                                        .border(
                                            1.dp,
                                            if (active) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onSelectEpisode(ep) }
                                        .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (ep.number > 0) "Ep ${ep.number}" else ep.title,
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) AnimeAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                .border(
                    1.dp,
                    if (selected) AnimeAccent.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.13f),
                    RoundedCornerShape(50),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.76f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetaChip(
    text: String,
    bg: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CenteredLoader(label: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = AnimeAccent, strokeWidth = 2.6.dp)
            Text(text = label, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CenteredError(
    message: String,
    onRetry: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = message, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.bodySmall)
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AnimeAccent)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(text = "Coba lagi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun EmptyMessage(message: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            color = Color.White.copy(alpha = 0.58f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
