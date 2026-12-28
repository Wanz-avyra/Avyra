package com.metrolist.android.ui.screens.comic

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.derivedStateOf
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
import com.metrolist.shared.api.comic.ComicApiClient
import com.metrolist.shared.api.comic.ComicBookmark
import com.metrolist.shared.api.comic.ComicChapterPages
import com.metrolist.shared.api.comic.ComicChapterRef
import com.metrolist.shared.api.comic.ComicDetail
import com.metrolist.shared.api.comic.ComicGenre
import com.metrolist.shared.api.comic.ComicReadHistory
import com.metrolist.shared.api.comic.ComicSummary
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val ComicAccent = Color(0xFFF59E0B)
private val ComicAccentAlt = Color(0xFFEF4444)
private val ComicBg = Color(0xFF070609)

private enum class ComicTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", MetrolistIcons.Filled.Home),
    EXPLORE("Jelajah", MetrolistIcons.Filled.Bookmark),
    LIBRARY("Koleksi", MetrolistIcons.Filled.Favorite),
}

private sealed class ComicOverlay {
    data object None : ComicOverlay()

    data class Detail(
        val slug: String,
        val fallbackTitle: String = "",
        val fallbackCover: String = "",
    ) : ComicOverlay()

    data class Reader(
        val comicSlug: String,
        val comicTitle: String,
        val comicCover: String,
        val chapterSlug: String,
        val chapterTitle: String,
        val knownChapters: List<ComicChapterRef>,
    ) : ComicOverlay()
}

private fun ensureComicDeviceToken(): String {
    val existing = Settings.shared.animeDeviceToken.trim()
    if (existing.length >= 16) return existing
    val generated = "avyra_${UUID.randomUUID().toString().replace("-", "")}"
    Settings.shared.animeDeviceToken = generated
    return generated
}

@Composable
fun ComicModeScreen(
    onOpenDrawer: () -> Unit,
    onSwitchToMusic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceToken = remember { ensureComicDeviceToken() }

    var activeTab by remember { mutableStateOf(ComicTab.HOME) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchLoading by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<ComicSummary>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var overlayStack by remember { mutableStateOf<List<ComicOverlay>>(emptyList()) }
    val currentOverlay = overlayStack.lastOrNull() ?: ComicOverlay.None

    // Home state
    var homeLoading by remember { mutableStateOf(true) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var trending by remember { mutableStateOf<List<ComicSummary>>(emptyList()) }
    var popular by remember { mutableStateOf<List<ComicSummary>>(emptyList()) }
    var latest by remember { mutableStateOf<List<ComicSummary>>(emptyList()) }
    var homeCached by remember { mutableStateOf(false) }

    // Explore state
    var genres by remember { mutableStateOf<List<ComicGenre>>(emptyList()) }
    var selectedGenre by remember { mutableStateOf<ComicGenre?>(null) }
    var exploreItems by remember { mutableStateOf<List<ComicSummary>>(emptyList()) }
    var explorePage by remember { mutableIntStateOf(1) }
    var exploreLoading by remember { mutableStateOf(false) }
    var exploreError by remember { mutableStateOf<String?>(null) }

    // Supabase user state
    var bookmarks by remember { mutableStateOf<List<ComicBookmark>>(emptyList()) }
    var history by remember { mutableStateOf<List<ComicReadHistory>>(emptyList()) }
    var libraryTab by remember { mutableIntStateOf(0) } // 0 = Favorit, 1 = Riwayat

    fun refreshSupabase() {
        scope.launch {
            runCatching { ComicApiClient.listBookmarks(deviceToken) }.onSuccess { bookmarks = it }
            runCatching { ComicApiClient.listHistory(deviceToken) }.onSuccess { history = it }
        }
    }

    fun loadHome() {
        scope.launch {
            homeLoading = true
            homeError = null
            runCatching { ComicApiClient.getHome() }
                .onSuccess {
                    trending = it.trending
                    popular = it.popular
                    latest = it.latest
                    homeCached = it.cached
                }
                .onFailure { homeError = it.message ?: "Gagal memuat katalog komik" }
            homeLoading = false
        }
    }

    fun loadExplore(
        genre: ComicGenre? = selectedGenre,
        page: Int = 1,
        append: Boolean = false,
    ) {
        scope.launch {
            exploreLoading = true
            exploreError = null
            runCatching {
                if (genre != null) ComicApiClient.getByGenre(genre.id) else ComicApiClient.getPustaka(page)
            }.onSuccess { list ->
                exploreItems = if (append) (exploreItems + list).distinctBy { it.slug } else list
                explorePage = page
            }.onFailure {
                exploreError = it.message ?: "Gagal memuat daftar komik"
            }
            exploreLoading = false
        }
    }

    fun openDetail(
        slug: String,
        title: String = "",
        cover: String = "",
    ) {
        overlayStack = overlayStack + ComicOverlay.Detail(slug, title, cover)
    }

    fun openReader(
        comicSlug: String,
        comicTitle: String,
        comicCover: String,
        ch: ComicChapterRef,
        allChapters: List<ComicChapterRef>,
    ) {
        overlayStack =
            overlayStack +
                ComicOverlay.Reader(
                    comicSlug = comicSlug,
                    comicTitle = comicTitle,
                    comicCover = comicCover,
                    chapterSlug = ch.slug,
                    chapterTitle = ch.title,
                    knownChapters = allChapters,
                )
        scope.launch {
            runCatching {
                ComicApiClient.upsertHistory(
                    deviceToken = deviceToken,
                    comicSlug = comicSlug,
                    title = comicTitle,
                    cover = comicCover,
                    chapterSlug = ch.slug,
                    chapterTitle = ch.title,
                )
            }.onSuccess { saved ->
                if (saved != null) {
                    history = listOf(saved) + history.filterNot { it.comicSlug == saved.comicSlug }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadHome()
        refreshSupabase()
        runCatching { ComicApiClient.getGenres() }.onSuccess { genres = it }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            ComicTab.EXPLORE -> if (exploreItems.isEmpty() && !exploreLoading) loadExplore()
            ComicTab.LIBRARY -> refreshSupabase()
            ComicTab.HOME -> Unit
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
        runCatching { ComicApiClient.search(q) }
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
            activeTab != ComicTab.HOME -> activeTab = ComicTab.HOME
            else -> onSwitchToMusic()
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ComicAccent.copy(alpha = 0.20f),
                        0.26f to ComicAccentAlt.copy(alpha = 0.09f),
                        0.58f to ComicBg,
                        1.0f to ComicBg,
                    ),
                ),
    ) {
        AnimatedContent(
            targetState = currentOverlay,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "comicOverlay",
        ) { overlay ->
            when (overlay) {
                is ComicOverlay.Reader -> {
                    ComicReaderPage(
                        overlay = overlay,
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onSwitchChapterSlug = { targetSlug, label ->
                            val found = overlay.knownChapters.find { it.slug == targetSlug }
                            val target = found ?: ComicChapterRef(slug = targetSlug, title = label)
                            overlayStack = overlayStack.dropLast(1)
                            openReader(
                                comicSlug = overlay.comicSlug,
                                comicTitle = overlay.comicTitle,
                                comicCover = overlay.comicCover,
                                ch = target,
                                allChapters = overlay.knownChapters,
                            )
                        },
                    )
                }

                is ComicOverlay.Detail -> {
                    ComicDetailPage(
                        comicSlug = overlay.slug,
                        fallbackTitle = overlay.fallbackTitle,
                        fallbackCover = overlay.fallbackCover,
                        isBookmarked = bookmarks.any { it.comicSlug == overlay.slug },
                        readHistory = history.find { it.comicSlug == overlay.slug },
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onToggleBookmark = { d ->
                            scope.launch {
                                runCatching {
                                    ComicApiClient.toggleBookmark(
                                        deviceToken = deviceToken,
                                        comicSlug = d.slug,
                                        title = d.title,
                                        cover = d.cover,
                                        comicType = d.type,
                                        latestChapter = d.chapters.firstOrNull()?.title.orEmpty(),
                                    )
                                }.onSuccess { saved ->
                                    bookmarks =
                                        if (saved) {
                                            listOf(
                                                ComicBookmark(
                                                    comicSlug = d.slug,
                                                    title = d.title,
                                                    cover = d.cover,
                                                    comicType = d.type,
                                                    latestChapter = d.chapters.firstOrNull()?.title.orEmpty(),
                                                ),
                                            ) + bookmarks.filterNot { it.comicSlug == d.slug }
                                        } else {
                                            bookmarks.filterNot { it.comicSlug == d.slug }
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
                        onReadChapter = { d, ch ->
                            openReader(d.slug, d.title, d.cover, ch, d.chapters)
                        },
                        onOpenGenre = { g ->
                            overlayStack = emptyList()
                            selectedGenre = g
                            activeTab = ComicTab.EXPLORE
                            loadExplore(genre = g, page = 1, append = false)
                        },
                        onOpenSimilar = { sim -> openDetail(sim.slug, sim.title, sim.cover) },
                    )
                }

                ComicOverlay.None -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                            ComicTopBar(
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
                                ComicSearchContent(
                                    query = searchQuery,
                                    loading = searchLoading,
                                    error = searchError,
                                    results = searchResults,
                                    onClick = { openDetail(it.slug, it.title, it.cover) },
                                )
                            } else {
                                when (activeTab) {
                                    ComicTab.HOME ->
                                        ComicHomeTab(
                                            loading = homeLoading,
                                            error = homeError,
                                            trending = trending,
                                            popular = popular,
                                            latest = latest,
                                            history = history,
                                            onRetry = ::loadHome,
                                            onComicClick = { openDetail(it.slug, it.title, it.cover) },
                                            onResumeHistory = { h ->
                                                openReader(
                                                    comicSlug = h.comicSlug,
                                                    comicTitle = h.title,
                                                    comicCover = h.cover,
                                                    ch = ComicChapterRef(h.lastChapterSlug, h.lastChapterTitle.ifBlank { h.lastChapterSlug }),
                                                    allChapters = emptyList(),
                                                )
                                            },
                                            onSeeAll = {
                                                selectedGenre = null
                                                activeTab = ComicTab.EXPLORE
                                                loadExplore(genre = null, page = 1, append = false)
                                            },
                                        )

                                    ComicTab.EXPLORE ->
                                        ComicExploreTab(
                                            genres = genres,
                                            selectedGenre = selectedGenre,
                                            items = exploreItems,
                                            page = explorePage,
                                            loading = exploreLoading,
                                            error = exploreError,
                                            onSelectGenre = { g ->
                                                selectedGenre = g
                                                loadExplore(genre = g, page = 1, append = false)
                                            },
                                            onLoadMore = {
                                                if (selectedGenre == null && !exploreLoading) {
                                                    loadExplore(genre = null, page = explorePage + 1, append = true)
                                                }
                                            },
                                            onRetry = { loadExplore() },
                                            onComicClick = { openDetail(it.slug, it.title, it.cover) },
                                        )

                                    ComicTab.LIBRARY ->
                                        ComicLibraryTab(
                                            subTab = libraryTab,
                                            bookmarks = bookmarks,
                                            history = history,
                                            onSelectSubTab = { libraryTab = it },
                                            onBookmarkClick = { b -> openDetail(b.comicSlug, b.title, b.cover) },
                                            onHistoryClick = { h ->
                                                openReader(
                                                    comicSlug = h.comicSlug,
                                                    comicTitle = h.title,
                                                    comicCover = h.cover,
                                                    ch = ComicChapterRef(h.lastChapterSlug, h.lastChapterTitle.ifBlank { h.lastChapterSlug }),
                                                    allChapters = emptyList(),
                                                )
                                            },
                                            onRemoveHistory = { slug ->
                                                scope.launch {
                                                    runCatching { ComicApiClient.removeHistory(deviceToken, slug) }
                                                        .onSuccess { history = history.filterNot { it.comicSlug == slug } }
                                                }
                                            },
                                            onClearHistory = {
                                                scope.launch {
                                                    runCatching { ComicApiClient.clearHistory(deviceToken) }
                                                        .onSuccess { history = emptyList() }
                                                }
                                            },
                                        )
                                }
                            }
                        }

                        if (!searchOpen) {
                            ComicFloatingBottomNav(
                                activeTab = activeTab,
                                onSelectTab = { activeTab = it },
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(horizontal = 24.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicTopBar(
    searchOpen: Boolean,
    searchQuery: String,
    cached: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onToggleSearch: () -> Unit,
    onSwitchToMusic: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ComicGlassIcon(MetrolistIcons.Filled.Menu, "Menu Mode", onOpenDrawer)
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
                        text = "Cari judul manga, manhwa…",
                        color = Color.White.copy(alpha = 0.45f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    cursorBrush = SolidColor(ComicAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ComicGlassIcon(MetrolistIcons.Filled.Close, "Tutup pencarian", onToggleSearch)
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Avyra Komik",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ComicAccent.copy(alpha = 0.24f))
                                .border(0.8.dp, ComicAccent.copy(alpha = 0.60f), RoundedCornerShape(50))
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
                    text = "Baca komik Sub Indo",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                )
            }
            ComicGlassIcon(MetrolistIcons.Filled.MusicNote, "Mode Musik", onSwitchToMusic)
            ComicGlassIcon(MetrolistIcons.Filled.Search, "Cari Komik", onToggleSearch)
        }
    }
}

@Composable
private fun ComicGlassIcon(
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
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ComicFloatingBottomNav(
    activeTab: ComicTab,
    onSelectTab: (ComicTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Color(0xFF151210).copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp))
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ComicTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (selected) ComicAccent.copy(alpha = 0.24f) else Color.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) ComicAccent.copy(alpha = 0.62f) else Color.Transparent,
                            shape = RoundedCornerShape(22.dp),
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = if (selected) 16.dp else 14.dp, vertical = 9.dp),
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
                    )
                }
            }
        }
    }
}

@Composable
private fun ComicHomeTab(
    loading: Boolean,
    error: String?,
    trending: List<ComicSummary>,
    popular: List<ComicSummary>,
    latest: List<ComicSummary>,
    history: List<ComicReadHistory>,
    onRetry: () -> Unit,
    onComicClick: (ComicSummary) -> Unit,
    onResumeHistory: (ComicReadHistory) -> Unit,
    onSeeAll: () -> Unit,
) {
    if (loading && trending.isEmpty() && latest.isEmpty()) {
        ComicLoader("Memuat komik terbaru…")
        return
    }
    if (error != null && trending.isEmpty() && latest.isEmpty()) {
        ComicError(error, onRetry)
        return
    }
    val hero = trending.firstOrNull() ?: popular.firstOrNull() ?: latest.firstOrNull()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (hero != null) {
            item(key = "hero") {
                ComicHeroCard(hero, onClick = { onComicClick(hero) }, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
        if (history.isNotEmpty()) {
            item(key = "continue") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ComicSectionHeader("Lanjutkan Membaca", subtitle = "Tersinkron Supabase")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(history.take(12), key = { it.comicSlug }) { h ->
                            Row(
                                modifier =
                                    Modifier
                                        .width(236.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                        .clickable { onResumeHistory(h) }
                                        .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = h.cover,
                                    contentDescription = h.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(50.dp).height(68.dp).clip(RoundedCornerShape(12.dp)),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = h.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = h.lastChapterTitle.ifBlank { "Lanjut baca" },
                                        color = ComicAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (trending.isNotEmpty()) {
            item(key = "trending") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ComicSectionHeader("Trending Hari Ini", actionText = "Jelajah", onAction = onSeeAll)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(trending, key = { it.slug }) { item ->
                            ComicPosterCard(item, onClick = { onComicClick(item) })
                        }
                    }
                }
            }
        }
        if (popular.isNotEmpty()) {
            item(key = "popular") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ComicSectionHeader("Populer", actionText = "Lihat semua", onAction = onSeeAll)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(popular, key = { it.slug }) { item ->
                            ComicPosterCard(item, onClick = { onComicClick(item) })
                        }
                    }
                }
            }
        }
        if (latest.isNotEmpty()) {
            item(key = "latest_hdr") {
                ComicSectionHeader("Update Terbaru")
            }
            val rows = latest.chunked(2)
            items(rows) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { item ->
                        ComicWideCard(item, onClick = { onComicClick(item) }, modifier = Modifier.weight(1f))
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ComicHeroCard(
    comic: ComicSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.2.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(26.dp))
                .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = comic.cover,
            contentDescription = comic.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(10.dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.88f),
                        0.60f to Color.Black.copy(alpha = 0.50f),
                        1.0f to Color.Black.copy(alpha = 0.28f),
                    ),
                ),
        )
        Row(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                model = comic.cover,
                contentDescription = comic.title,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .width(122.dp)
                        .height(178.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ComicAccent.copy(alpha = 0.30f))
                            .border(1.dp, ComicAccent.copy(alpha = 0.68f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "TRENDING",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp,
                    )
                }
                Text(
                    text = comic.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (comic.latestChapter.isNotBlank()) {
                    Text(
                        text = comic.latestChapter,
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(ComicAccent, ComicAccentAlt)))
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(MetrolistIcons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Baca", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ComicPosterCard(
    item: ComicSummary,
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
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
        ) {
            AsyncImage(
                model = item.cover,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.type.isNotBlank()) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(item.type, color = ComicAccent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (item.latestChapter.isNotBlank()) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ComicAccent.copy(alpha = 0.90f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.latestChapter.replace("Chapter ", "Ch "),
                        color = Color.Black,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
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
private fun ComicWideCard(
    item: ComicSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.055f))
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.65f),
        ) {
            AsyncImage(
                model = item.cover,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.timeAgo.isNotBlank()) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(item.timeAgo, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.latestChapter.isNotBlank()) {
                Text(
                    text = item.latestChapter,
                    color = ComicAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ComicExploreTab(
    genres: List<ComicGenre>,
    selectedGenre: ComicGenre?,
    items: List<ComicSummary>,
    page: Int,
    loading: Boolean,
    error: String?,
    onSelectGenre: (ComicGenre?) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onComicClick: (ComicSummary) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "genres") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ComicPill("Semua Pustaka", selectedGenre == null) { onSelectGenre(null) }
                genres.forEach { g ->
                    ComicPill(g.name, selectedGenre?.id == g.id) { onSelectGenre(g) }
                }
            }
        }
        if (error != null && items.isEmpty()) {
            item(key = "err") { ComicError(error, onRetry) }
        } else if (loading && items.isEmpty()) {
            item(key = "load") { ComicLoader("Memuat pustaka komik…") }
        } else {
            val rows = items.chunked(2)
            items(rows) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { c ->
                        ComicWideCard(c, onClick = { onComicClick(c) }, modifier = Modifier.weight(1f))
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (selectedGenre == null) {
                item(key = "more") {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                                .clickable(enabled = !loading, onClick = onLoadMore)
                                .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = ComicAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text("Muat halaman ${page + 1}", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicLibraryTab(
    subTab: Int,
    bookmarks: List<ComicBookmark>,
    history: List<ComicReadHistory>,
    onSelectSubTab: (Int) -> Unit,
    onBookmarkClick: (ComicBookmark) -> Unit,
    onHistoryClick: (ComicReadHistory) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tabs") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ComicPill("Favorit (${bookmarks.size})", subTab == 0) { onSelectSubTab(0) }
                ComicPill("Riwayat (${history.size})", subTab == 1) { onSelectSubTab(1) }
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
                item(key = "empty_b") {
                    ComicEmpty("Belum ada komik favorit.\nSimpan dari halaman detail — tersinkron ke Supabase.")
                }
            } else {
                val rows = bookmarks.chunked(3)
                items(rows) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { b ->
                            ComicPosterCard(
                                item = ComicSummary(b.comicSlug, b.title, b.cover, type = b.comicType, latestChapter = b.latestChapter),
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
                item(key = "empty_h") {
                    ComicEmpty("Belum ada riwayat bacaan.\nChapter yang kamu buka otomatis tersimpan di Supabase.")
                }
            } else {
                items(history, key = { it.comicSlug }) { h ->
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
                            model = h.cover,
                            contentDescription = h.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(52.dp).height(72.dp).clip(RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(h.title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("Terakhir: ${h.lastChapterTitle.ifBlank { h.lastChapterSlug }}", color = ComicAccent, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${h.readChapters.size} chapter dibaca", color = Color.White.copy(alpha = 0.50f), fontSize = 11.sp)
                        }
                        Icon(
                            imageVector = MetrolistIcons.Filled.Delete,
                            contentDescription = "Hapus riwayat",
                            tint = Color.White.copy(alpha = 0.50f),
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onRemoveHistory(h.comicSlug) }.padding(6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicSearchContent(
    query: String,
    loading: Boolean,
    error: String?,
    results: List<ComicSummary>,
    onClick: (ComicSummary) -> Unit,
) {
    when {
        query.trim().length < 2 -> ComicEmpty("Ketik minimal 2 huruf untuk mencari manga, manhwa, atau manhua…")
        loading -> ComicLoader("Mencari \"$query\"…")
        error != null -> ComicEmpty(error)
        results.isEmpty() -> ComicEmpty("Tidak ada hasil untuk \"$query\"")
        else ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val rows = results.chunked(2)
                items(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { c ->
                            ComicWideCard(c, onClick = { onClick(c) }, modifier = Modifier.weight(1f))
                        }
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
    }
}

@Composable
private fun ComicDetailPage(
    comicSlug: String,
    fallbackTitle: String,
    fallbackCover: String,
    isBookmarked: Boolean,
    readHistory: ComicReadHistory?,
    onBack: () -> Unit,
    onToggleBookmark: (ComicDetail) -> Unit,
    onReadChapter: (ComicDetail, ComicChapterRef) -> Unit,
    onOpenGenre: (ComicGenre) -> Unit,
    onOpenSimilar: (ComicSummary) -> Unit,
) {
    var loading by remember(comicSlug) { mutableStateOf(true) }
    var error by remember(comicSlug) { mutableStateOf<String?>(null) }
    var detail by remember(comicSlug) { mutableStateOf<ComicDetail?>(null) }
    var oldestFirst by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(comicSlug, retryTick) {
        loading = true
        error = null
        runCatching { ComicApiClient.getDetail(comicSlug) }
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Gagal memuat detail komik" }
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize().background(ComicBg)) {
        val cover = detail?.cover?.ifBlank { fallbackCover } ?: fallbackCover
        if (cover.isNotBlank()) {
            AsyncImage(
                model = cover,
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
                            0.65f to ComicBg.copy(alpha = 0.86f),
                            1.0f to ComicBg,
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
                ComicGlassIcon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
                val d = detail
                if (d != null) {
                    ComicGlassIcon(
                        icon = if (isBookmarked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Filled.FavoriteBorder,
                        desc = "Favorit",
                        onClick = { onToggleBookmark(d) },
                    )
                }
            }

            when {
                loading -> ComicLoader("Memuat $fallbackTitle…")
                error != null || detail == null -> ComicError(error ?: "Komik tidak ditemukan") { retryTick++ }
                else -> {
                    val d = detail!!
                    val displayedChapters = remember(d.chapters, oldestFirst) { if (oldestFirst) d.chapters.reversed() else d.chapters }
                    val resumeChapter =
                        remember(d.chapters, readHistory) {
                            readHistory?.let { h -> d.chapters.find { it.slug == h.lastChapterSlug } }
                                ?: d.chapters.lastOrNull()
                                ?: d.chapters.firstOrNull()
                        }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "hdr") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                AsyncImage(
                                    model = d.cover,
                                    contentDescription = d.title,
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .width(120.dp)
                                            .height(172.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(d.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    if (d.titleIndonesian.isNotBlank() && d.titleIndonesian != d.title) {
                                        Text(d.titleIndonesian, color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (d.type.isNotBlank()) {
                                            Box(Modifier.clip(RoundedCornerShape(50)).background(ComicAccent).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                                Text(d.type, color = Color.Black, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        if (d.status.isNotBlank()) {
                                            Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                                Text(d.status, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    val sub = listOf(d.author, d.readingDirection).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp, maxLines = 2)
                                    }
                                }
                            }
                        }

                        if (resumeChapter != null) {
                            item(key = "cta") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(ComicAccent, ComicAccentAlt)))
                                            .clickable { onReadChapter(d, resumeChapter) }
                                            .padding(vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(MetrolistIcons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text =
                                            if (readHistory != null && readHistory.lastChapterSlug == resumeChapter.slug) {
                                                "Lanjutkan ${resumeChapter.title}"
                                            } else {
                                                "Mulai ${resumeChapter.title}"
                                            },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (d.genres.isNotEmpty()) {
                            item(key = "genres") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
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
                                            Text(g.name, color = Color.White, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (d.synopsis.isNotBlank()) {
                            item(key = "syn") {
                                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Sinopsis", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(d.synopsis, color = Color.White.copy(alpha = 0.74f), style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp)
                                }
                            }
                        }

                        item(key = "ch_hdr") {
                            ComicSectionHeader(
                                title = "Daftar Chapter (${d.chapters.size})",
                                actionText = if (oldestFirst) "Terlama" else "Terbaru",
                                onAction = { oldestFirst = !oldestFirst },
                            )
                        }

                        items(displayedChapters, key = { it.slug }) { ch ->
                            val read = readHistory?.readChapters?.contains(ch.slug) == true
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (read) ComicAccent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.055f))
                                        .border(
                                            1.dp,
                                            if (read) ComicAccent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable { onReadChapter(d, ch) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(30.dp).clip(CircleShape).background(if (read) ComicAccent else Color.White.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (read) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = if (read) Color.Black else Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = listOfNotNull(ch.date.takeIf { it.isNotBlank() }, if (read) "Sudah dibaca" else null).joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, color = if (read) ComicAccent else Color.White.copy(alpha = 0.50f), fontSize = 11.sp)
                                    }
                                }
                                Icon(MetrolistIcons.Filled.ChevronRight, null, tint = Color.White.copy(alpha = 0.45f))
                            }
                        }

                        if (d.similar.isNotEmpty()) {
                            item(key = "similar") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ComicSectionHeader("Komik Serupa")
                                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(d.similar, key = { it.slug }) { s ->
                                            ComicPosterCard(s, onClick = { onOpenSimilar(s) })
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
private fun ComicReaderPage(
    overlay: ComicOverlay.Reader,
    onBack: () -> Unit,
    onSwitchChapterSlug: (String, String) -> Unit,
) {
    var loading by remember(overlay.chapterSlug) { mutableStateOf(true) }
    var error by remember(overlay.chapterSlug) { mutableStateOf<String?>(null) }
    var pagesData by remember(overlay.chapterSlug) { mutableStateOf<ComicChapterPages?>(null) }
    var useProxy by remember(overlay.chapterSlug) { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var retryTick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val currentPageIndex by remember { derivedStateOf { listState.firstVisibleItemIndex + 1 } }

    LaunchedEffect(overlay.chapterSlug, retryTick) {
        loading = true
        error = null
        runCatching { ComicApiClient.getChapterPages(overlay.chapterSlug) }
            .onSuccess { pagesData = it }
            .onFailure { error = it.message ?: "Gagal memuat halaman chapter" }
        loading = false
    }

    val images =
        remember(pagesData, useProxy) {
            val d = pagesData ?: return@remember emptyList()
            if (useProxy && d.proxyImages.isNotEmpty()) d.proxyImages else d.images.ifEmpty { d.proxyImages }
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { hudVisible = !hudVisible },
    ) {
        when {
            loading ->
                Box(modifier = Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
                    ComicLoader("Memuat ${overlay.chapterTitle}…")
                }
            error != null || images.isEmpty() ->
                Box(modifier = Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
                    ComicError(error ?: "Halaman chapter belum tersedia") { retryTick++ }
                }
            else ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 64.dp, bottom = 92.dp),
                ) {
                    itemsIndexed(images, key = { idx, u -> "$idx:$u" }) { _, imgUrl ->
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item(key = "end_nav") {
                        val d = pagesData
                        if (d != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Selesai membaca ${d.chapterTitle}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val prev = d.previousChapterSlug
                                    val next = d.nextChapterSlug
                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = if (prev != null) 0.12f else 0.04f))
                                                .clickable(enabled = prev != null) {
                                                    if (prev != null) onSwitchChapterSlug(prev, "Chapter Sebelumnya")
                                                }
                                                .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("← Prev", color = Color.White.copy(alpha = if (prev != null) 1f else 0.35f), fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (next != null) {
                                                        Brush.linearGradient(listOf(ComicAccent, ComicAccentAlt))
                                                    } else {
                                                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.04f)))
                                                    },
                                                )
                                                .clickable(enabled = next != null) {
                                                    if (next != null) onSwitchChapterSlug(next, "Chapter Berikutnya")
                                                }
                                                .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("Next →", color = Color.White.copy(alpha = if (next != null) 1f else 0.35f), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
        }

        // Top HUD
        AnimatedVisibility(
            visible = hudVisible || loading || error != null || images.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.90f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ComicGlassIcon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
                Column(modifier = Modifier.weight(1f)) {
                    Text(overlay.comicTitle, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text =
                            if (images.isNotEmpty()) {
                                "${overlay.chapterTitle} · Hal ${currentPageIndex.coerceIn(1, images.size)}/${images.size}"
                            } else {
                                overlay.chapterTitle
                            },
                        color = ComicAccent,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                    )
                }
                if (!pagesData?.proxyImages.isNullOrEmpty()) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (useProxy) ComicAccent else Color.White.copy(alpha = 0.14f))
                                .clickable { useProxy = !useProxy }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (useProxy) "Proxy ON" else "Proxy",
                            color = if (useProxy) Color.Black else Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Bottom HUD quick prev/next
        val d = pagesData
        AnimatedVisibility(
            visible = hudVisible && d != null && (d.previousChapterSlug != null || d.nextChapterSlug != null),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val prev = d?.previousChapterSlug
                val next = d?.nextChapterSlug
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = if (prev != null) 0.14f else 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .clickable(enabled = prev != null) {
                                if (prev != null) onSwitchChapterSlug(prev, "Chapter Sebelumnya")
                            }
                            .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("← Sebelumnya", color = Color.White.copy(alpha = if (prev != null) 1f else 0.35f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (next != null) {
                                    Brush.linearGradient(listOf(ComicAccent, ComicAccentAlt))
                                } else {
                                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.05f)))
                                },
                            )
                            .clickable(enabled = next != null) {
                                if (next != null) onSwitchChapterSlug(next, "Chapter Berikutnya")
                            }
                            .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Berikutnya →", color = Color.White.copy(alpha = if (next != null) 1f else 0.35f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ComicSectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = Color.White.copy(alpha = 0.50f), fontSize = 11.sp)
            }
        }
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                color = ComicAccent,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ComicPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) ComicAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, if (selected) ComicAccent.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(label, color = if (selected) Color.White else Color.White.copy(alpha = 0.76f), fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ComicLoader(label: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = ComicAccent, strokeWidth = 2.6.dp)
            Text(label, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ComicError(
    message: String,
    onRetry: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(message, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.bodySmall)
            Box(
                modifier = Modifier.clip(RoundedCornerShape(50)).background(ComicAccent).clickable(onClick = onRetry).padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text("Coba lagi", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun ComicEmpty(message: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.bodyMedium)
    }
}
