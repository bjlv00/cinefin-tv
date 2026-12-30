package com.cinefin.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.api.ElementumEpisode
import com.cinefin.tv.data.api.ElementumGenre
import com.cinefin.tv.data.api.ElementumMediaDetail
import com.cinefin.tv.data.api.ElementumMediaItem
import com.cinefin.tv.data.api.ElementumPerson
import com.cinefin.tv.data.api.ElementumPersonCredits
import com.cinefin.tv.data.api.ElementumStream
import com.cinefin.tv.data.api.ElementumTorrent
import com.cinefin.tv.data.local.ElementumContinueItem
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class ElementumTab { DISCOVER, SEARCH, FAVORITES, QUEUE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementumScreen(
    config: ElementumConfig,
    favorites: List<ElementumMediaItem> = emptyList(),
    continueItems: List<ElementumContinueItem> = emptyList(),
    jellyfinTmdbIds: Set<String> = emptySet(),
    preferredAudioLang: String = "spa",
    activeTorrentsCount: Int = 0,
    initialItem: ElementumMediaItem? = null,
    onConsumeInitialItem: () -> Unit = {},
    onToggleFavorite: (ElementumMediaItem) -> Unit = {},
    onPlayStream: (
        title: String,
        uri: String,
        type: String,
        tmdbId: Int,
        season: Int?,
        episode: Int?,
        streamName: String?,
        posterUrl: String?,
        year: Int?,
        rating: Float?
    ) -> Unit
) {
    val s = LocalStrings.current
    val lang = if (s.isEnglish) "en" else "es"
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(ElementumTab.DISCOVER) }
    var selectedItem by remember { mutableStateOf<ElementumMediaItem?>(null) }
    var selectedPerson by remember { mutableStateOf<ElementumPerson?>(null) }

    LaunchedEffect(initialItem) {
        if (initialItem != null) {
            selectedItem = initialItem
            onConsumeInitialItem()
        }
    }

    // Genre & year filter state
    var showExtraFilters by remember { mutableStateOf(false) }
    var movieGenres by remember { mutableStateOf<List<ElementumGenre>>(emptyList()) }
    var showGenres by remember { mutableStateOf<List<ElementumGenre>>(emptyList()) }
    var selectedGenreId by remember { mutableStateOf<Int?>(null) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var genreMedia by remember { mutableStateOf("movies") } // movies | shows

    // Discover state (with pagination / infinite scroll)
    var discoverFilter by remember { mutableStateOf("movies_popular") }
    var discoverItems by remember { mutableStateOf<List<ElementumMediaItem>>(emptyList()) }
    var discoverLoading by remember { mutableStateOf(false) }
    var discoverLoadingMore by remember { mutableStateOf(false) }
    var discoverPage by remember { mutableIntStateOf(1) }
    var discoverTotalPages by remember { mutableIntStateOf(0) }
    var discoverHasMore by remember { mutableStateOf(false) }
    var discoverGen by remember { mutableIntStateOf(0) }
    var discoverError by remember { mutableStateOf<String?>(null) }
    val discoverGridState = rememberLazyGridState()

    // Search state (with pagination / infinite scroll)
    var query by remember { mutableStateOf("") }
    var searchType by remember { mutableStateOf("movie") } // movie | show
    var searchItems by remember { mutableStateOf<List<ElementumMediaItem>>(emptyList()) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchLoadingMore by remember { mutableStateOf(false) }
    var searchPage by remember { mutableIntStateOf(1) }
    var searchTotalPages by remember { mutableIntStateOf(0) }
    var searchHasMore by remember { mutableStateOf(false) }
    var searchGen by remember { mutableIntStateOf(0) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    val searchGridState = rememberLazyGridState()

    // Queue state
    var torrents by remember { mutableStateOf<List<ElementumTorrent>>(emptyList()) }
    var queueLoading by remember { mutableStateOf(false) }
    var queueError by remember { mutableStateOf<String?>(null) }
    var queueRefreshTick by remember { mutableIntStateOf(0) }

    fun currentDiscoverParams(): Triple<String, String, Int?> {
        val g = selectedGenreId
        if (g != null && g > 0) return Triple(genreMedia, "by_genre", g)
        return when (discoverFilter) {
            "movies_trending" -> Triple("movies", "trending", null)
            "movies_top" -> Triple("movies", "top_rated", null)
            "movies_docs" -> Triple("movies", "by_genre", 99)
            "shows_popular" -> Triple("shows", "popular", null)
            "shows_on_air" -> Triple("shows", "on_the_air", null)
            "shows_docs" -> Triple("shows", "by_genre", 99)
            else -> Triple("movies", "popular", null)
        }
    }

    fun loadDiscover(reset: Boolean = true) {
        if (!reset && (discoverLoading || discoverLoadingMore || !discoverHasMore)) return
        val targetPage = if (reset) 1 else discoverPage + 1
        val gen = if (reset) ++discoverGen else discoverGen
        if (reset) {
            discoverLoading = true
            discoverError = null
            discoverHasMore = false
            discoverTotalPages = 0
            discoverPage = 1
            discoverItems = emptyList()
        } else {
            discoverLoadingMore = true
        }
        val (media, list, genre) = currentDiscoverParams()
        val yearParam = if (list == "by_genre") selectedYear else null
        scope.launch {
            if (reset) runCatching { discoverGridState.scrollToItem(0) }
            ElementumClient.getListPage(config, media, list, lang = lang, page = targetPage, genre = genre, year = yearParam)
                .onSuccess { pageRes ->
                    if (gen != discoverGen) return@onSuccess
                    val existingKeys = if (reset) HashSet<String>() else discoverItems.mapTo(HashSet()) { "${it.type}-${it.tmdbId}" }
                    val added = pageRes.items.filter { existingKeys.add("${it.type}-${it.tmdbId}") }
                    discoverItems = if (reset) pageRes.items else discoverItems + added
                    discoverPage = pageRes.page
                    discoverTotalPages = pageRes.totalPages
                    discoverHasMore = pageRes.hasMore && (reset || added.isNotEmpty())
                }
                .onFailure {
                    if (gen != discoverGen) return@onFailure
                    if (reset) discoverError = it.message ?: "Error"
                    else discoverHasMore = false
                }
            if (gen == discoverGen) {
                discoverLoading = false
                discoverLoadingMore = false
            }
        }
    }

    fun runSearch(reset: Boolean = true) {
        val q = query.trim()
        if (q.length < 2) return
        if (!reset && (searchLoading || searchLoadingMore || !searchHasMore)) return
        val targetPage = if (reset) 1 else searchPage + 1
        val gen = if (reset) ++searchGen else searchGen
        if (reset) {
            searchLoading = true
            searchError = null
            hasSearched = true
            searchHasMore = false
            searchTotalPages = 0
            searchPage = 1
            searchItems = emptyList()
        } else {
            searchLoadingMore = true
        }
        scope.launch {
            if (reset) runCatching { searchGridState.scrollToItem(0) }
            ElementumClient.searchPage(config, q, searchType, lang = lang, page = targetPage)
                .onSuccess { pageRes ->
                    if (gen != searchGen) return@onSuccess
                    val existingKeys = if (reset) HashSet<String>() else searchItems.mapTo(HashSet()) { "${it.type}-${it.tmdbId}" }
                    val added = pageRes.items.filter { existingKeys.add("${it.type}-${it.tmdbId}") }
                    searchItems = if (reset) pageRes.items else searchItems + added
                    searchPage = pageRes.page
                    searchTotalPages = pageRes.totalPages
                    searchHasMore = pageRes.hasMore && (reset || added.isNotEmpty())
                }
                .onFailure {
                    if (gen != searchGen) return@onFailure
                    if (reset) searchError = it.message ?: "Error"
                    else searchHasMore = false
                }
            if (gen == searchGen) {
                searchLoading = false
                searchLoadingMore = false
            }
        }
    }

    fun loadQueue() {
        queueLoading = true
        queueError = null
        scope.launch {
            ElementumClient.getTorrents(config)
                .onSuccess { torrents = it }
                .onFailure { queueError = it.message ?: "Error" }
            queueLoading = false
        }
    }

    LaunchedEffect(config.normalizedBase, lang) {
        if (config.isConfigured) {
            ElementumClient.getGenres(config, "movies", lang).onSuccess { movieGenres = it }
            ElementumClient.getGenres(config, "shows", lang).onSuccess { showGenres = it }
        }
    }

    LaunchedEffect(discoverFilter, selectedGenreId, selectedYear, genreMedia, config.normalizedBase) {
        if (config.isConfigured && activeTab == ElementumTab.DISCOVER) loadDiscover()
    }

    LaunchedEffect(activeTab, queueRefreshTick) {
        if (config.isConfigured && activeTab == ElementumTab.QUEUE) {
            loadQueue()
            while (activeTab == ElementumTab.QUEUE) {
                delay(4000)
                ElementumClient.getTorrents(config).onSuccess { torrents = it }
            }
        }
    }

    LaunchedEffect(query, searchType, activeTab) {
        if (activeTab != ElementumTab.SEARCH) return@LaunchedEffect
        val q = query.trim()
        if (q.length < 2) return@LaunchedEffect
        delay(420)
        runSearch()
    }

    Box(modifier = Modifier.fillMaxSize().background(CinefinColors.Background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 42.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                CinefinSectionHeader(
                    title = "Elementum",
                    eyebrow = if (s.isEnglish) "EXTERNAL SERVER" else "SERVIDOR EXTERNO",
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Discover" else "Descubrir",
                        selected = activeTab == ElementumTab.DISCOVER,
                        onClick = { activeTab = ElementumTab.DISCOVER; if (discoverItems.isEmpty()) loadDiscover() }
                    )
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Search" else "Buscar",
                        selected = activeTab == ElementumTab.SEARCH,
                        onClick = { activeTab = ElementumTab.SEARCH }
                    )
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Favorites" else "Favoritos",
                        selected = activeTab == ElementumTab.FAVORITES,
                        onClick = { activeTab = ElementumTab.FAVORITES }
                    )
                    CinefinFilterChip(
                        label = if (activeTorrentsCount > 0) {
                            "${if (s.isEnglish) "Queue" else "Cola"} ($activeTorrentsCount)"
                        } else if (s.isEnglish) "Queue" else "Cola",
                        selected = activeTab == ElementumTab.QUEUE,
                        onClick = { activeTab = ElementumTab.QUEUE }
                    )
                }
            }

            when (activeTab) {
                ElementumTab.DISCOVER -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Popular movies" else "Películas populares",
                            selected = selectedGenreId == null && discoverFilter == "movies_popular",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "movies_popular" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Trending" else "Tendencias",
                            selected = selectedGenreId == null && discoverFilter == "movies_trending",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "movies_trending" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Top rated" else "Mejor valoradas",
                            selected = selectedGenreId == null && discoverFilter == "movies_top",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "movies_top" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Documentaries" else "Documentales",
                            selected = selectedGenreId == null && discoverFilter == "movies_docs",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "movies_docs" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Popular series" else "Series populares",
                            selected = selectedGenreId == null && discoverFilter == "shows_popular",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "shows_popular" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "On the air" else "En emisión",
                            selected = selectedGenreId == null && discoverFilter == "shows_on_air",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "shows_on_air" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Docuseries" else "Docuseries",
                            selected = selectedGenreId == null && discoverFilter == "shows_docs",
                            onClick = { selectedGenreId = null; selectedYear = null; discoverFilter = "shows_docs" }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Genre / Year" else "Género / Año",
                            selected = showExtraFilters || selectedGenreId != null,
                            onClick = { showExtraFilters = !showExtraFilters }
                        )
                    }

                    if (showExtraFilters || selectedGenreId != null) {
                        val activeGenres = if (genreMedia == "shows") showGenres else movieGenres
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    CinefinFilterChip(
                                        label = if (s.isEnglish) "Movies" else "Películas",
                                        selected = genreMedia == "movies",
                                        onClick = { genreMedia = "movies"; selectedGenreId = null }
                                    )
                                }
                                item {
                                    CinefinFilterChip(
                                        label = "Series",
                                        selected = genreMedia == "shows",
                                        onClick = { genreMedia = "shows"; selectedGenreId = null }
                                    )
                                }
                                itemsIndexed(activeGenres, key = { idx, g -> "${genreMedia}-g-${g.id}-$idx" }) { _, g ->
                                    CinefinFilterChip(
                                        label = g.name,
                                        selected = selectedGenreId == g.id,
                                        onClick = {
                                            selectedGenreId = if (selectedGenreId == g.id) null else g.id
                                            if (selectedGenreId == null) selectedYear = null
                                        }
                                    )
                                }
                            }
                            if (selectedGenreId != null) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        CinefinFilterChip(
                                            label = if (s.isEnglish) "All years" else "Todos los años",
                                            selected = selectedYear == null,
                                            onClick = { selectedYear = null }
                                        )
                                    }
                                    items(listOf(2026, 2025, 2024, 2023, 2022, 2021, 2020, 2015, 2010, 2000, 1990)) { yr ->
                                        CinefinFilterChip(
                                            label = "$yr",
                                            selected = selectedYear == yr,
                                            onClick = { selectedYear = if (selectedYear == yr) null else yr }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (continueItems.isNotEmpty() && selectedGenreId == null && discoverItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (s.isEnglish) "CONTINUE WATCHING" else "SEGUIR VIENDO",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinefinColors.Accent
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(continueItems, key = { idx, it -> "cont-${it.type}-${it.tmdbId}-$idx" }) { _, ci ->
                                    val prog = if (ci.durationMs > 0L) (ci.positionMs.toFloat() / ci.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                    val epTag = if (ci.season != null && ci.episode != null) "T${ci.season}E${ci.episode} · " else ""
                                    var cFocused by remember { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier
                                            .width(240.dp)
                                            .background(
                                                if (cFocused) CinefinColors.AccentSoft else CinefinColors.Surface,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                if (cFocused) 2.dp else 0.75.dp,
                                                if (cFocused) CinefinColors.AccentFocus else CinefinColors.Border,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .onFocusChanged { cFocused = it.isFocused }
                                            .clickable {
                                                selectedItem = ElementumMediaItem(
                                                    tmdbId = ci.tmdbId,
                                                    type = if (ci.type == "episode") "show" else ci.type,
                                                    title = ci.title,
                                                    year = ci.year,
                                                    overview = null,
                                                    rating = ci.rating,
                                                    posterUrl = ci.posterUrl,
                                                    backdropUrl = null
                                                )
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ci.posterUrl?.let { url ->
                                            AsyncImage(
                                                model = url,
                                                contentDescription = ci.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.width(36.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(4.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(ci.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = CinefinColors.TextPrimary)
                                            val mins = (ci.positionMs / 60_000L).toInt()
                                            Text("${epTag}${mins} min", fontSize = 10.sp, color = CinefinColors.AccentFocus)
                                            if (prog > 0f) {
                                                Box(Modifier.fillMaxWidth().height(3.dp).background(CinefinColors.SurfaceHighlight, RoundedCornerShape(2.dp))) {
                                                    Box(Modifier.fillMaxWidth(prog).height(3.dp).background(CinefinColors.Accent, RoundedCornerShape(2.dp)))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when {
                        discoverLoading && discoverItems.isEmpty() -> CinefinLoadingView(if (s.isEnglish) "Connecting to Elementum…" else "Conectando con Elementum…")
                        discoverError != null && discoverItems.isEmpty() -> CinefinErrorView(discoverError ?: "Error", onRetry = { loadDiscover(reset = true) })
                        else -> ElementumGrid(
                            items = discoverItems,
                            jellyfinTmdbIds = jellyfinTmdbIds,
                            gridState = discoverGridState,
                            loadingMore = discoverLoadingMore,
                            hasMore = discoverHasMore,
                            currentPage = discoverPage,
                            totalPages = discoverTotalPages,
                            onLoadMore = { loadDiscover(reset = false) },
                            onSelect = { selectedItem = it }
                        )
                    }
                }

                ElementumTab.SEARCH -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val elFocusManager = LocalFocusManager.current
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(if (s.isEnglish) "Search title in Elementum…" else "Buscar título en Elementum…")
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = CinefinColors.Accent)
                            },
                            trailingIcon = {
                                if (searchLoading) CinefinFilmReelLoader(size = 20.dp)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CinefinColors.TextPrimary,
                                unfocusedTextColor = CinefinColors.TextPrimary,
                                focusedBorderColor = CinefinColors.Accent,
                                unfocusedBorderColor = CinefinColors.Border,
                                cursorColor = CinefinColors.Accent,
                                focusedContainerColor = CinefinColors.SurfaceElevated,
                                unfocusedContainerColor = CinefinColors.SurfaceElevated
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                        when (ev.nativeKeyEvent.keyCode) {
                                            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                elFocusManager.moveFocus(FocusDirection.Down)
                                                true
                                            }
                                            android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                                elFocusManager.moveFocus(FocusDirection.Up)
                                                true
                                            }
                                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                if (query.isEmpty()) {
                                                    elFocusManager.moveFocus(FocusDirection.Left)
                                                    true
                                                } else false
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                        )
                        CinefinFilterChip(
                            label = if (s.isEnglish) "Movies" else "Películas",
                            selected = searchType == "movie",
                            onClick = { searchType = "movie"; if (query.trim().length >= 2) runSearch() }
                        )
                        CinefinFilterChip(
                            label = "Series",
                            selected = searchType == "show",
                            onClick = { searchType = "show"; if (query.trim().length >= 2) runSearch() }
                        )
                        if (query.isNotEmpty()) {
                            CinefinButton(
                                text = s.clear,
                                icon = Icons.Rounded.Close,
                                primary = false,
                                onClick = { query = ""; searchItems = emptyList(); hasSearched = false; searchError = null }
                            )
                        }
                        CinefinButton(
                            text = if (s.isEnglish) "Search" else "Buscar",
                            icon = Icons.Rounded.Search,
                            primary = true,
                            onClick = ::runSearch
                        )
                    }

                    when {
                        searchLoading && searchItems.isEmpty() -> CinefinLoadingView(if (s.isEnglish) "Searching…" else "Buscando…")
                        searchError != null && searchItems.isEmpty() -> CinefinErrorView(searchError ?: "Error", onRetry = { runSearch(reset = true) })
                        hasSearched && searchItems.isEmpty() -> Text(
                            text = if (s.isEnglish) "No results found." else "Sin resultados.",
                            color = CinefinColors.TextSecondary
                        )
                        else -> ElementumGrid(
                            items = searchItems,
                            jellyfinTmdbIds = jellyfinTmdbIds,
                            gridState = searchGridState,
                            loadingMore = searchLoadingMore,
                            hasMore = searchHasMore,
                            currentPage = searchPage,
                            totalPages = searchTotalPages,
                            onLoadMore = { runSearch(reset = false) },
                            onSelect = { selectedItem = it }
                        )
                    }
                }

                ElementumTab.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (s.isEnglish) "No Elementum favorites yet. Open a title and tap Favorite."
                                else "Aún no tienes favoritos en Elementum. Abre una ficha y pulsa Favorito.",
                                color = CinefinColors.TextSecondary
                            )
                        }
                    } else {
                        ElementumGrid(favorites, jellyfinTmdbIds = jellyfinTmdbIds) { selectedItem = it }
                    }
                }

                ElementumTab.QUEUE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CinefinButton(
                            text = if (s.isEnglish) "Refresh" else "Actualizar",
                            icon = Icons.Rounded.Refresh,
                            primary = false,
                            onClick = { queueRefreshTick++ }
                        )
                        Text(
                            text = "${torrents.size} ${if (s.isEnglish) "items" else "elementos"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.TextMuted
                        )
                    }

                    when {
                        queueLoading && torrents.isEmpty() -> CinefinLoadingView(if (s.isEnglish) "Loading queue…" else "Cargando cola…")
                        queueError != null && torrents.isEmpty() -> CinefinErrorView(queueError ?: "Error", onRetry = ::loadQueue)
                        torrents.isEmpty() -> Text(
                            text = if (s.isEnglish) "No active torrents on your Elementum server." else "No hay torrents activos en tu servidor Elementum.",
                            color = CinefinColors.TextSecondary
                        )
                        else -> LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            itemsIndexed(torrents, key = { idx, it -> "${it.infoHash}-$idx" }) { _, tor ->
                                val isPaused = tor.status.contains("pause", ignoreCase = true)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CinefinColors.Surface, RoundedCornerShape(10.dp))
                                        .border(1.dp, CinefinColors.Border, RoundedCornerShape(10.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tor.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "${"%.1f".format(tor.progress)}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CinefinColors.AccentFocus
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .background(CinefinColors.SurfaceHighlight, RoundedCornerShape(3.dp))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((tor.progress / 100f).coerceIn(0f, 1f))
                                                .height(5.dp)
                                                .background(CinefinColors.Accent, RoundedCornerShape(3.dp))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = listOfNotNull(
                                                tor.status.ifBlank { null },
                                                formatBytes(tor.sizeBytes).takeIf { tor.sizeBytes > 0 },
                                                "${formatBytes(tor.downloadRate)}/s".takeIf { tor.downloadRate > 0 },
                                                "S:${tor.seeds} P:${tor.peers}"
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CinefinColors.TextMuted
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CinefinButton(
                                                text = if (isPaused) (if (s.isEnglish) "Resume" else "Reanudar") else (if (s.isEnglish) "Pause" else "Pausar"),
                                                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                                primary = false,
                                                onClick = {
                                                    scope.launch {
                                                        if (isPaused) ElementumClient.resumeTorrent(config, tor.infoHash)
                                                        else ElementumClient.pauseTorrent(config, tor.infoHash)
                                                        loadQueue()
                                                    }
                                                }
                                            )
                                            CinefinButton(
                                                text = if (s.isEnglish) "Delete" else "Eliminar",
                                                icon = Icons.Rounded.Delete,
                                                primary = false,
                                                onClick = {
                                                    scope.launch {
                                                        ElementumClient.deleteTorrent(config, tor.infoHash, deleteFiles = false)
                                                        loadQueue()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stream selector overlay when an item is clicked
        selectedItem?.let { item ->
            val isFav = favorites.any { it.type == item.type && it.tmdbId == item.tmdbId }
            val inJellyfin = jellyfinTmdbIds.contains("${item.type}-${item.tmdbId}")
            ElementumStreamSelectorOverlay(
                item = item,
                config = config,
                lang = lang,
                preferredAudioLang = preferredAudioLang,
                isFavorite = isFav,
                inJellyfin = inJellyfin,
                onToggleFavorite = { onToggleFavorite(item) },
                onOpenPerson = { person -> selectedPerson = person },
                onDismiss = { selectedItem = null },
                onSelectStream = { stream, season, episode ->
                    selectedItem = null
                    val displayTitle = if (season != null && episode != null) {
                        "${item.title} · T${season}E${episode}"
                    } else item.title
                    onPlayStream(
                        displayTitle,
                        stream.uri,
                        if (item.type == "show") "episode" else "movie",
                        item.tmdbId,
                        season,
                        episode,
                        stream.name,
                        item.posterUrl,
                        item.year,
                        item.rating
                    )
                }
            )
        }

        // Person filmography overlay when clicking director/cast
        selectedPerson?.let { person ->
            ElementumPersonCreditsOverlay(
                person = person,
                config = config,
                lang = lang,
                jellyfinTmdbIds = jellyfinTmdbIds,
                onDismiss = { selectedPerson = null },
                onSelectItem = { creditItem ->
                    selectedPerson = null
                    selectedItem = creditItem
                }
            )
        }
    }
}

@Composable
private fun ElementumGrid(
    items: List<ElementumMediaItem>,
    jellyfinTmdbIds: Set<String> = emptySet(),
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    loadingMore: Boolean = false,
    hasMore: Boolean = false,
    currentPage: Int = 1,
    totalPages: Int = 0,
    onLoadMore: (() -> Unit)? = null,
    onSelect: (ElementumMediaItem) -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current

    if (onLoadMore != null) {
        LaunchedEffect(gridState, hasMore, loadingMore, items.size) {
            snapshotFlow {
                val info = gridState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                last to info.totalItemsCount
            }
                .distinctUntilChanged()
                .collect { (last, total) ->
                    if (hasMore && !loadingMore && total > 0 && last >= total - 8) {
                        onLoadMore()
                    }
                }
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(146.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp)
    ) {
        itemsIndexed(items, key = { idx, it -> "${it.type}-${it.tmdbId}-$idx" }) { _, item ->
            var focused by remember { mutableStateOf(false) }
            val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(130), label = "elCard")
            Column(
                modifier = Modifier
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelect(item) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CinefinColors.SurfaceElevated)
                        .border(
                            width = if (focused) 2.dp else 0.75.dp,
                            color = if (focused) CinefinColors.AccentFocus else CinefinColors.Border,
                            shape = RoundedCornerShape(8.dp)
                        )
                ) {
                    if (item.posterUrl != null) {
                        val req = remember(item.posterUrl) {
                            ImageRequest.Builder(context)
                                .data(item.posterUrl)
                                .size(342, 513)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 3)
                        }
                    }
                    if (jellyfinTmdbIds.contains("${item.type}-${item.tmdbId}")) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xDD060608),
                            border = BorderStroke(1.dp, CinefinColors.Accent)
                        ) {
                            Text(
                                text = "Jellyfin",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinefinColors.AccentFocus
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 13.sp,
                    color = if (focused) CinefinColors.AccentFocus else CinefinColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    item.year?.let {
                        Text("$it", fontSize = 11.sp, color = CinefinColors.TextMuted)
                    }
                    item.rating?.let {
                        Text("★ ${"%.1f".format(it)}", fontSize = 11.sp, color = CinefinColors.Gold, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (loadingMore || (!hasMore && items.isNotEmpty() && totalPages > 1)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (loadingMore) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CinefinFilmReelLoader(size = 24.dp)
                            Text(
                                text = if (s.isEnglish) "Loading page ${currentPage + 1}…" else "Cargando página ${currentPage + 1}…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary
                            )
                        }
                    } else {
                        Text(
                            text = if (s.isEnglish) "Page $currentPage of $totalPages · ${items.size} titles"
                            else "Página $currentPage de $totalPages · ${items.size} títulos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ElementumStreamSelectorOverlay(
    item: ElementumMediaItem,
    config: ElementumConfig,
    lang: String,
    preferredAudioLang: String,
    isFavorite: Boolean,
    inJellyfin: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenPerson: (ElementumPerson) -> Unit,
    onDismiss: () -> Unit,
    onSelectStream: (ElementumStream, Int?, Int?) -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<ElementumMediaDetail?>(null) }
    var seasons by remember { mutableStateOf<List<Int>>(emptyList()) }
    var selectedSeason by remember { mutableStateOf<Int?>(null) }
    var episodes by remember { mutableStateOf<List<ElementumEpisode>>(emptyList()) }
    var selectedEpisode by remember { mutableStateOf<Int?>(null) }
    var streams by remember { mutableStateOf<List<ElementumStream>>(emptyList()) }
    var streamFilter by remember { mutableStateOf("all") } // all | 4k | 1080p | es | seeds10
    var loadingStreams by remember { mutableStateOf(false) }
    var streamError by remember { mutableStateOf<String?>(null) }
    val closeFocus = remember { FocusRequester() }
    val seasonsRowState = rememberLazyListState()
    val episodesRowState = rememberLazyListState()

    BackHandler { onDismiss() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { closeFocus.requestFocus() }
    }

    fun streamMatchesLang(st: ElementumStream, code: String): Boolean {
        val hay = "${st.language.orEmpty()} ${st.name}".lowercase()
        return when (code.lowercase().take(2)) {
            "es", "sp" -> hay.contains("spa") || hay.contains("spanish") || hay.contains("castellano") ||
                hay.contains("latino") || Regex("\\bes\\b|\\besp\\b").containsMatchIn(hay)
            "en" -> hay.contains("eng") || hay.contains("english")
            else -> false
        }
    }

    fun streamResRank(st: ElementumStream): Int {
        val hay = "${st.resolution.orEmpty()} ${st.name}".lowercase()
        return when {
            hay.contains("2160") || hay.contains("4k") || hay.contains("uhd") -> 3
            hay.contains("1080") -> 2
            hay.contains("720") -> 1
            else -> 0
        }
    }

    val filteredStreams = remember(streams, streamFilter, preferredAudioLang) {
        val base = when (streamFilter) {
            "4k" -> streams.filter { streamResRank(it) == 3 }
            "1080p" -> streams.filter { streamResRank(it) == 2 }
            "es" -> streams.filter { streamMatchesLang(it, "es") }
            "seeds10" -> streams.filter { it.seeds >= 10 }
            else -> streams
        }
        base.sortedWith(
            compareByDescending<ElementumStream> { streamMatchesLang(it, preferredAudioLang) }
                .thenByDescending { streamResRank(it) }
                .thenByDescending { it.seeds }
        )
    }

    fun loadStreams(season: Int? = null, episode: Int? = null) {
        loadingStreams = true
        streamError = null
        streams = emptyList()
        scope.launch {
            val res = if (item.type == "show" && season != null && episode != null) {
                ElementumClient.getEpisodeStreams(config, item.tmdbId, season, episode)
            } else {
                ElementumClient.getMovieStreams(config, item.tmdbId)
            }
            res.onSuccess { streams = it }
                .onFailure { streamError = it.message ?: "Error" }
            loadingStreams = false
        }
    }

    LaunchedEffect(item.tmdbId, item.type) {
        val mediaPath = if (item.type == "show") "shows" else "movies"
        scope.launch {
            ElementumClient.getMediaDetail(config, mediaPath, item.tmdbId, lang).onSuccess { detail = it }
        }
        if (item.type == "movie") {
            loadStreams()
        } else {
            val list = ElementumClient.getShowSeasons(config, item.tmdbId, lang).getOrDefault(listOf(1))
            seasons = list
            val firstSeason = list.firstOrNull() ?: 1
            selectedSeason = firstSeason
            val eps = ElementumClient.getSeasonEpisodes(config, item.tmdbId, firstSeason, lang).getOrDefault(emptyList())
            episodes = eps
            val firstEp = eps.firstOrNull()?.episode
            if (firstEp != null) {
                selectedEpisode = firstEp
                loadStreams(firstSeason, firstEp)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.90f))
            .padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(14.dp),
            color = CinefinColors.Surface,
            border = BorderStroke(1.dp, CinefinColors.Border)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    item.posterUrl?.let { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(88.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            item.year?.let { Text("$it", color = CinefinColors.TextSecondary, fontSize = 13.sp) }
                            item.rating?.let {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Rounded.Star, null, tint = CinefinColors.Gold, modifier = Modifier.size(14.dp))
                                    Text("%.1f".format(it), color = CinefinColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (inJellyfin) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = CinefinColors.AccentSoft,
                                    border = BorderStroke(1.dp, CinefinColors.Accent)
                                ) {
                                    Text(
                                        text = if (s.isEnglish) "In your Jellyfin" else "En tu Jellyfin",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CinefinColors.AccentFocus
                                    )
                                }
                            }
                        }
                        item.overview?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        val people = buildList {
                            detail?.director?.let { add(it to (if (s.isEnglish) "Dir." else "Dir.")) }
                            detail?.cast?.take(5)?.forEach { add(it to "") }
                        }
                        if (people.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(people, key = { idx, p -> "p-${p.first.tmdbId}-$idx" }) { _, (person, prefix) ->
                                    CinefinFilterChip(
                                        label = if (prefix.isNotBlank()) "$prefix ${person.name}" else person.name,
                                        selected = false,
                                        onClick = { onOpenPerson(person) }
                                    )
                                }
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CinefinButton(text = s.close, icon = Icons.Rounded.Close, primary = false, modifier = Modifier.focusRequester(closeFocus), onClick = onDismiss)
                        CinefinButton(
                            text = if (isFavorite) s.inFavorites else s.favorite,
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            primary = isFavorite,
                            onClick = onToggleFavorite
                        )
                    }
                }

                if (item.type == "show" && seasons.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (seasons.size > 5) {
                            CinefinFilterChip("‹", false, onClick = {
                                scope.launch {
                                    val target = (seasonsRowState.firstVisibleItemIndex - 3).coerceAtLeast(0)
                                    seasonsRowState.animateScrollToItem(target)
                                }
                            })
                        }
                        LazyRow(
                            state = seasonsRowState,
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasons) { sn ->
                                CinefinFilterChip(
                                    label = if (s.isEnglish) "Season $sn" else "Temporada $sn",
                                    selected = selectedSeason == sn,
                                    onClick = {
                                        selectedSeason = sn
                                        scope.launch {
                                            val eps = ElementumClient.getSeasonEpisodes(config, item.tmdbId, sn, lang).getOrDefault(emptyList())
                                            episodes = eps
                                            val firstEp = eps.firstOrNull()?.episode
                                            selectedEpisode = firstEp
                                            runCatching { episodesRowState.scrollToItem(0) }
                                            if (firstEp != null) loadStreams(sn, firstEp)
                                        }
                                    }
                                )
                            }
                        }
                        if (seasons.size > 5) {
                            CinefinFilterChip("›", false, onClick = {
                                scope.launch {
                                    val target = (seasonsRowState.firstVisibleItemIndex + 3).coerceAtMost((seasons.size - 1).coerceAtLeast(0))
                                    seasonsRowState.animateScrollToItem(target)
                                }
                            })
                        }
                    }
                    if (episodes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (episodes.size > 3) {
                                CinefinFilterChip("‹", false, onClick = {
                                    scope.launch {
                                        val target = (episodesRowState.firstVisibleItemIndex - 3).coerceAtLeast(0)
                                        episodesRowState.animateScrollToItem(target)
                                    }
                                })
                            }
                            LazyRow(
                                state = episodesRowState,
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(episodes, key = { idx, it -> "${it.season}-${it.episode}-$idx" }) { _, ep ->
                                    CinefinFilterChip(
                                        label = "E${ep.episode} · ${ep.title.take(18)}",
                                        selected = selectedEpisode == ep.episode,
                                        onClick = {
                                            selectedEpisode = ep.episode
                                            loadStreams(selectedSeason, ep.episode)
                                        }
                                    )
                                }
                            }
                            if (episodes.size > 3) {
                                CinefinFilterChip("›", false, onClick = {
                                    scope.launch {
                                        val target = (episodesRowState.firstVisibleItemIndex + 3).coerceAtMost((episodes.size - 1).coerceAtLeast(0))
                                        episodesRowState.animateScrollToItem(target)
                                    }
                                })
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (s.isEnglish) "AVAILABLE STREAMS (${filteredStreams.size}/${streams.size})" else "FUENTES DISPONIBLES (${filteredStreams.size}/${streams.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    if (streams.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "all" to (if (s.isEnglish) "All" else "Todas"),
                                "4k" to "4K",
                                "1080p" to "1080p",
                                "es" to "ES",
                                "seeds10" to "≥10 S"
                            ).forEach { (key, lbl) ->
                                CinefinFilterChip(
                                    label = lbl,
                                    selected = streamFilter == key,
                                    onClick = { streamFilter = key }
                                )
                            }
                        }
                    }
                }

                when {
                    loadingStreams -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CinefinFilmReelLoader(size = 46.dp)
                                Text(
                                    if (s.isEnglish) "Querying your Elementum server…" else "Consultando tu servidor Elementum…",
                                    color = CinefinColors.TextSecondary
                                )
                            }
                        }
                    }
                    streamError != null -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            CinefinErrorView(streamError ?: "Error", onRetry = { loadStreams(selectedSeason, selectedEpisode) })
                        }
                    }
                    streams.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                if (s.isEnglish) "No streams returned by your server." else "Tu servidor no ha devuelto fuentes.",
                                color = CinefinColors.TextSecondary
                            )
                        }
                    }
                    filteredStreams.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                if (s.isEnglish) "No streams match this filter." else "Ninguna fuente coincide con este filtro.",
                                color = CinefinColors.TextSecondary
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(filteredStreams, key = { idx, st -> "${st.uri.hashCode()}-$idx" }) { _, st ->
                                var focused by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (focused) CinefinColors.AccentSoft else CinefinColors.SurfaceElevated,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = if (focused) 1.5.dp else 0.75.dp,
                                            color = if (focused) CinefinColors.AccentFocus else CinefinColors.Border,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .clickable { onSelectStream(st, selectedSeason, selectedEpisode) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = CinefinColors.AccentFocus)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = st.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                st.resolution,
                                                st.rip,
                                                st.codec,
                                                st.audio,
                                                st.language,
                                                st.provider
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 12.sp,
                                            color = CinefinColors.Accent
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (st.sizeBytes > 0) {
                                            Text(formatBytes(st.sizeBytes), fontSize = 12.sp, color = CinefinColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                        }
                                        Text("S:${st.seeds} · P:${st.peers}", fontSize = 11.sp, color = CinefinColors.TextMuted)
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
private fun ElementumPersonCreditsOverlay(
    person: ElementumPerson,
    config: ElementumConfig,
    lang: String,
    jellyfinTmdbIds: Set<String>,
    onDismiss: () -> Unit,
    onSelectItem: (ElementumMediaItem) -> Unit
) {
    val s = LocalStrings.current
    var credits by remember { mutableStateOf<ElementumPersonCredits?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showType by remember { mutableStateOf("movies") }
    val pCloseFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { pCloseFocus.requestFocus() }
    }

    LaunchedEffect(person.tmdbId) {
        loading = true
        error = null
        ElementumClient.getPersonCredits(config, person.tmdbId, lang)
            .onSuccess {
                credits = it
                if (it.movies.isEmpty() && it.shows.isNotEmpty()) showType = "shows"
            }
            .onFailure { error = it.message ?: "Error" }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.90f),
            shape = RoundedCornerShape(14.dp),
            color = CinefinColors.Surface,
            border = BorderStroke(1.dp, CinefinColors.Border)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (s.isEnglish) "FILMOGRAPHY" else "FILMOGRAFÍA",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinefinColors.Accent
                        )
                        Text(person.name, style = MaterialTheme.typography.headlineMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        credits?.let { c ->
                            CinefinFilterChip(
                                label = "${if (s.isEnglish) "Movies" else "Películas"} (${c.movies.size})",
                                selected = showType == "movies",
                                onClick = { showType = "movies" }
                            )
                            CinefinFilterChip(
                                label = "Series (${c.shows.size})",
                                selected = showType == "shows",
                                onClick = { showType = "shows" }
                            )
                        }
                        CinefinButton(text = s.close, icon = Icons.Rounded.Close, primary = false, modifier = Modifier.focusRequester(pCloseFocus), onClick = onDismiss)
                    }
                }
                when {
                    loading -> CinefinLoadingView(if (s.isEnglish) "Loading filmography…" else "Cargando filmografía…")
                    error != null -> CinefinErrorView(error ?: "Error", onRetry = onDismiss)
                    else -> {
                        val list = if (showType == "shows") credits?.shows.orEmpty() else credits?.movies.orEmpty()
                        if (list.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(if (s.isEnglish) "No titles found." else "Sin títulos.", color = CinefinColors.TextSecondary)
                            }
                        } else {
                            ElementumGrid(items = list, jellyfinTmdbIds = jellyfinTmdbIds, onSelect = onSelectItem)
                        }
                    }
                }
            }
        }
    }
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}
