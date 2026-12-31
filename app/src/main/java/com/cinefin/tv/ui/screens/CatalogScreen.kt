package com.cinefin.tv.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.launch

internal enum class CatalogSort(val label: String, val sortBy: String, val sortOrder: String) {
    RECENT("Recientes", "DateCreated,SortName", "Descending"),
    RATING("Valoración", "CommunityRating,SortName", "Descending"),
    YEAR_DESC("Año ↓", "ProductionYear,SortName", "Descending"),
    YEAR_ASC("Año ↑", "ProductionYear,SortName", "Ascending"),
    TITLE("Título", "SortName", "Ascending"),
    RANDOM("Aleatorio", "Random", "Ascending")
}

private val DECADES = listOf(
    "2020s" to (2020..2029),
    "2010s" to (2010..2019),
    "2000s" to (2000..2009),
    "1990s" to (1990..1999),
    "1980s" to (1980..1989),
    "1970s" to (1970..1979),
    "1960s" to (1960..1969),
    "1950s" to (1950..1959),
    "1940s" to (1940..1949),
    "1930s" to (1930..1939),
    "Clásico (<30)" to (1895..1929)
)

internal enum class DurationFilter(val label: String, val matches: (Int?) -> Boolean) {
    NINETY("Tengo 90 min", { mins -> mins != null && mins <= 90 }),
    MEDIUM("90–120 min", { mins -> mins != null && mins in 91..120 }),
    LONG("> 120 min", { mins -> mins != null && mins > 120 })
}

private val COMMON_COUNTRIES = listOf(
    "España", "Francia", "Italia", "EE. UU.", "Reino Unido",
    "Japón", "Alemania", "Corea del Sur", "URSS", "Rusia",
    "Suecia", "Dinamarca", "Irán", "Polonia", "Bélgica",
    "México", "Argentina", "Hong Kong", "China", "Taiwán"
)

private val COMMON_LANGS = listOf(
    "Español" to listOf("spa", "es"),
    "Inglés" to listOf("eng", "en"),
    "Francés" to listOf("fra", "fre", "fr"),
    "Italiano" to listOf("ita", "it"),
    "Japonés" to listOf("jpn", "ja"),
    "Alemán" to listOf("deu", "ger", "de"),
    "Coreano" to listOf("kor", "ko"),
    "Ruso" to listOf("rus", "ru"),
    "Portugués" to listOf("por", "pt"),
    "Sueco" to listOf("swe", "sv")
)

private val LANG_COUNTRY_HINTS = mapOf(
    "Español" to setOf("España", "México", "Argentina"),
    "Inglés" to setOf("EE. UU.", "Reino Unido", "Canadá", "Australia", "Irlanda"),
    "Francés" to setOf("Francia", "Bélgica"),
    "Italiano" to setOf("Italia"),
    "Japonés" to setOf("Japón"),
    "Alemán" to setOf("Alemania", "RFA", "RDA", "Austria"),
    "Coreano" to setOf("Corea del Sur"),
    "Ruso" to setOf("URSS", "Rusia"),
    "Portugués" to setOf("Portugal", "Brasil"),
    "Sueco" to setOf("Suecia")
)

private val AWARD_REGEX = Regex("palma de oro|palme d'or|le[oó]n de oro|golden lion|oso de oro|golden bear|concha de oro|golden shell|premio oscar|premios oscar|óscar|academy award|premio goya|premios goya|globo de oro|golden globe|bafta|premio c[eé]sar|festival de cannes|cannes|venecia|venice film festival|san sebasti[aá]n|donostia|berlinale|sundance")

private fun hasAwardTv(dto: BaseItemDto): Boolean {
    val hay = "${dto.tags.joinToString(" ")} ${dto.taglines.joinToString(" ")} ${dto.overview.orEmpty()}".lowercase()
    return hay.isNotBlank() && AWARD_REGEX.containsMatchIn(hay)
}

internal object CatalogScreenCache {
    var filterKey: String = ""
    var items: List<BaseItemDto> = emptyList()
    var canLoadMore: Boolean = true
    var selectedLibrary: BaseItemDto? = null
    var selectedGenre: String? = null
    var selectedDecade: Pair<String, IntRange>? = null
    var selectedCountry: String? = null
    var selectedOrigLang: String? = null
    var awardsOnly: Boolean = false
    var timelineMode: Boolean = false
    var selectedDuration: DurationFilter? = null
    var selectedSort: CatalogSort = CatalogSort.RECENT
    var onlyFavorites: Boolean = false
    var showFilters: Boolean = false

    fun clear() {
        filterKey = ""
        items = emptyList()
        canLoadMore = true
        selectedLibrary = null
        selectedGenre = null
        selectedDecade = null
        selectedCountry = null
        selectedOrigLang = null
        awardsOnly = false
        timelineMode = false
        selectedDuration = null
        selectedSort = CatalogSort.RECENT
        onlyFavorites = false
        showFilters = false
    }
}

@Composable
fun CatalogScreen(
    repository: JellyfinRepository,
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenPerson: (String, String) -> Unit,
    onOpenRandomPicker: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    var libraries by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedLibrary by remember { mutableStateOf(CatalogScreenCache.selectedLibrary) }

    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var directors by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }

    var selectedGenre by remember { mutableStateOf(CatalogScreenCache.selectedGenre) }
    var selectedDecade by remember { mutableStateOf(CatalogScreenCache.selectedDecade) }
    var selectedCountry by remember { mutableStateOf(CatalogScreenCache.selectedCountry) }
    var selectedOrigLang by remember { mutableStateOf(CatalogScreenCache.selectedOrigLang) }
    var awardsOnly by remember { mutableStateOf(CatalogScreenCache.awardsOnly) }
    var timelineMode by remember { mutableStateOf(CatalogScreenCache.timelineMode) }
    var selectedDuration by remember { mutableStateOf(CatalogScreenCache.selectedDuration) }
    var selectedSort by remember { mutableStateOf(CatalogScreenCache.selectedSort) }
    var onlyFavorites by remember { mutableStateOf(CatalogScreenCache.onlyFavorites) }
    var showFilters by remember { mutableStateOf(CatalogScreenCache.showFilters) }

    var items by remember { mutableStateOf(CatalogScreenCache.items) }
    var isLoading by remember { mutableStateOf(CatalogScreenCache.items.isEmpty()) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var canLoadMore by remember { mutableStateOf(CatalogScreenCache.canLoadMore) }
    var error by remember { mutableStateOf<String?>(null) }

    val hasLocalFilter = selectedCountry != null || selectedDuration != null || selectedOrigLang != null || awardsOnly
    val pageSize = if (hasLocalFilter) 240 else 60
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    fun activeItemTypes(lib: BaseItemDto?): String? = when (lib?.collectionType?.lowercase()) {
        "movies" -> "Movie"
        "tvshows" -> "Series"
        "boxsets" -> "BoxSet"
        null -> "Movie,Series"
        else -> null
    }

    fun yearsParam(): String? = selectedDecade?.second?.joinToString(",")

    fun loadFirstPage() {
        isLoading = true
        error = null
        canLoadMore = true
        scope.launch {
            repository.getLibraryItems(
                parentId = selectedLibrary?.id,
                includeItemTypes = activeItemTypes(selectedLibrary),
                sortBy = selectedSort.sortBy,
                sortOrder = selectedSort.sortOrder,
                genres = selectedGenre,
                years = yearsParam(),
                isFavorite = if (onlyFavorites) true else null,
                startIndex = 0,
                limit = pageSize
            ).onSuccess { result ->
                items = result
                canLoadMore = result.size >= pageSize
            }.onFailure { err ->
                error = err.message ?: "Error al cargar el catálogo"
            }
            isLoading = false
        }
    }

    fun loadMore() {
        if (isLoading || isLoadingMore || !canLoadMore || selectedSort == CatalogSort.RANDOM) return
        isLoadingMore = true
        scope.launch {
            repository.getLibraryItems(
                parentId = selectedLibrary?.id,
                includeItemTypes = activeItemTypes(selectedLibrary),
                sortBy = selectedSort.sortBy,
                sortOrder = selectedSort.sortOrder,
                genres = selectedGenre,
                years = yearsParam(),
                isFavorite = if (onlyFavorites) true else null,
                startIndex = items.size,
                limit = pageSize
            ).onSuccess { result ->
                items = (items + result).distinctBy { it.id }
                canLoadMore = result.size >= pageSize
            }
            isLoadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        libraries = repository.getLibraries().getOrDefault(emptyList())
        directors = repository.getDirectors(limit = 30).getOrDefault(emptyList())
    }

    LaunchedEffect(selectedLibrary) {
        val filters = repository.getLibraryFilters(
            parentId = selectedLibrary?.id,
            includeItemTypes = activeItemTypes(selectedLibrary)
        ).getOrNull()
        genres = filters?.genres?.sorted() ?: emptyList()
    }

    LaunchedEffect(selectedLibrary, selectedGenre, selectedDecade, selectedCountry, selectedOrigLang, awardsOnly, selectedDuration, selectedSort, onlyFavorites, timelineMode, showFilters) {
        CatalogScreenCache.selectedLibrary = selectedLibrary
        CatalogScreenCache.selectedGenre = selectedGenre
        CatalogScreenCache.selectedDecade = selectedDecade
        CatalogScreenCache.selectedCountry = selectedCountry
        CatalogScreenCache.selectedOrigLang = selectedOrigLang
        CatalogScreenCache.awardsOnly = awardsOnly
        CatalogScreenCache.selectedDuration = selectedDuration
        CatalogScreenCache.selectedSort = selectedSort
        CatalogScreenCache.onlyFavorites = onlyFavorites
        CatalogScreenCache.timelineMode = timelineMode
        CatalogScreenCache.showFilters = showFilters
        val key = "${selectedLibrary?.id}|$selectedGenre|${selectedDecade?.first}|$selectedCountry|$selectedOrigLang|$awardsOnly|$selectedDuration|$selectedSort|$onlyFavorites"
        if (key == CatalogScreenCache.filterKey && CatalogScreenCache.items.isNotEmpty()) {
            items = CatalogScreenCache.items
            canLoadMore = CatalogScreenCache.canLoadMore
            isLoading = false
        } else {
            CatalogScreenCache.filterKey = key
            loadFirstPage()
        }
    }

    LaunchedEffect(items, canLoadMore) {
        CatalogScreenCache.items = items
        CatalogScreenCache.canLoadMore = canLoadMore
    }

    val displayedItems = remember(items, selectedCountry, selectedOrigLang, awardsOnly, selectedDuration) {
        items.filter { dto ->
            val countryOk = selectedCountry == null || dto.normalizedCountries.any {
                it.equals(selectedCountry, ignoreCase = true)
            }
            val durationOk = selectedDuration == null || selectedDuration!!.matches(dto.runtimeMinutes)
            val langOk = selectedOrigLang == null || run {
                val codes = COMMON_LANGS.firstOrNull { it.first == selectedOrigLang }?.second.orEmpty()
                val audioStreams = dto.mediaSources.firstOrNull()?.mediaStreams.orEmpty().filter { it.type.equals("Audio", true) }
                if (audioStreams.isNotEmpty()) {
                    audioStreams.any { st -> codes.any { c -> st.language?.lowercase()?.startsWith(c) == true } }
                } else {
                    val hints = LANG_COUNTRY_HINTS[selectedOrigLang].orEmpty()
                    dto.normalizedCountries.any { it in hints }
                }
            }
            val awardOk = !awardsOnly || hasAwardTv(dto)
            countryOk && durationOk && langOk && awardOk
        }
    }

    val availableCountries = remember(items) {
        (COMMON_COUNTRIES + items.flatMap { it.normalizedCountries }).distinct()
    }

    val activeFilterCount = listOfNotNull(
        selectedGenre,
        selectedDecade,
        selectedCountry,
        selectedOrigLang,
        if (awardsOnly) "award" else null,
        selectedDuration,
        if (onlyFavorites) "fav" else null
    ).size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
            .padding(top = 28.dp)
    ) {
        // Header + Filter toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 42.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CinefinSectionHeader(
                title = selectedLibrary?.name ?: s.catalogAll,
                eyebrow = buildString {
                    append("${displayedItems.size}${if (canLoadMore && !hasLocalFilter) "+" else ""} ${if (s.isEnglish) "TITLES" else "TÍTULOS"}")
                    selectedDecade?.let { append(" · ${it.first.uppercase()}") }
                    selectedCountry?.let { append(" · ${it.uppercase()}") }
                    selectedDuration?.let { append(" · ${it.label.uppercase()}") }
                    selectedGenre?.let { append(" · ${it.uppercase()}") }
                },
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CinefinButton(
                    text = if (timelineMode) (if (s.isEnglish) "Grid" else "Cuadrícula") else (if (s.isEnglish) "Timeline" else "Cronología"),
                    icon = if (timelineMode) Icons.Rounded.GridView else Icons.Rounded.Timeline,
                    primary = timelineMode,
                    onClick = { timelineMode = !timelineMode }
                )
                CinefinButton(
                    text = s.random,
                    icon = Icons.Rounded.Casino,
                    primary = false,
                    onClick = onOpenRandomPicker
                )
                if (activeFilterCount > 0) {
                    CinefinButton(
                        text = "${s.clear} ($activeFilterCount)",
                        icon = Icons.Rounded.Close,
                        primary = false,
                        onClick = {
                            selectedGenre = null
                            selectedDecade = null
                            selectedCountry = null
                            selectedOrigLang = null
                            awardsOnly = false
                            selectedDuration = null
                            onlyFavorites = false
                        }
                    )
                }
                CinefinButton(
                    text = if (showFilters) s.hideFilters else s.filters,
                    icon = Icons.Rounded.FilterList,
                    primary = showFilters || activeFilterCount > 0,
                    onClick = { showFilters = !showFilters }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Libraries & Sort row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                CinefinFilterChip(
                    label = "Todo",
                    selected = selectedLibrary == null,
                    onClick = { selectedLibrary = null }
                )
            }
            items(libraries, key = { it.id }) { lib ->
                CinefinFilterChip(
                    label = lib.name,
                    selected = selectedLibrary?.id == lib.id,
                    onClick = { selectedLibrary = lib }
                )
            }
            item {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(CinefinColors.Border)
                )
                Spacer(Modifier.width(10.dp))
            }
            item {
                CinefinFilterChip(
                    label = "★ Favoritos",
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites }
                )
            }
            item {
                CinefinFilterChip(
                    label = if (s.isEnglish) "Award / festival" else "Con premio / festival",
                    selected = awardsOnly,
                    onClick = { awardsOnly = !awardsOnly }
                )
            }
            items(CatalogSort.entries) { option ->
                CinefinFilterChip(
                    label = option.label,
                    selected = selectedSort == option,
                    onClick = { selectedSort = option }
                )
            }
        }

        // Expandable Filmin-style Filters drawer (Decades, Genres, Directors)
        AnimatedVisibility(visible = showFilters) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 42.dp, vertical = 14.dp)
                    .background(CinefinColors.Surface, RoundedCornerShape(10.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(10.dp))
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilterRowSection(
                    label = "DÉCADA",
                    items = DECADES.map { it.first },
                    selected = selectedDecade?.first,
                    onSelect = { label ->
                        selectedDecade = if (selectedDecade?.first == label) null
                        else DECADES.firstOrNull { it.first == label }
                    }
                )
                FilterRowSection(
                    label = "DURACIÓN",
                    items = DurationFilter.entries.map { it.label },
                    selected = selectedDuration?.label,
                    onSelect = { label ->
                        selectedDuration = if (selectedDuration?.label == label) null
                        else DurationFilter.entries.firstOrNull { it.label == label }
                    }
                )
                FilterRowSection(
                    label = "PAÍS",
                    items = availableCountries,
                    selected = selectedCountry,
                    onSelect = { country ->
                        selectedCountry = if (selectedCountry == country) null else country
                    }
                )
                FilterRowSection(
                    label = if (s.isEnglish) "ORIGINAL LANGUAGE" else "IDIOMA ORIGINAL",
                    items = COMMON_LANGS.map { it.first },
                    selected = selectedOrigLang,
                    onSelect = { lang ->
                        selectedOrigLang = if (selectedOrigLang == lang) null else lang
                    }
                )
                if (genres.isNotEmpty()) {
                    FilterRowSection(
                        label = "GÉNERO",
                        items = genres,
                        selected = selectedGenre,
                        onSelect = { genre ->
                            selectedGenre = if (selectedGenre == genre) null else genre
                        }
                    )
                }
                if (directors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DIRECTORES",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinefinColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(directors, key = { it.id }) { dir ->
                                CinefinFilterChip(
                                    label = dir.name,
                                    selected = false,
                                    onClick = { onOpenPerson(dir.id, dir.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when {
            isLoading && items.isEmpty() -> CinefinLoadingView("Explorando catálogo…")
            error != null && items.isEmpty() -> CinefinErrorView(error ?: "Error", onRetry = { loadFirstPage() })
            displayedItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No se encontraron títulos con los filtros seleccionados",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextMuted
                )
            }
            timelineMode -> {
                val byYear = remember(displayedItems) {
                    displayedItems.groupBy { it.productionYear ?: 0 }
                        .entries
                        .sortedByDescending { it.key }
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(byYear, key = { it.key }) { (year, group) ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (year > 0) "$year" else "S/F",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = CinefinColors.AccentFocus
                                )
                                Text(
                                    text = "${group.size} ${if (group.size == 1) "título" else "títulos"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinefinColors.TextMuted
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(group, key = { it.id }) { item ->
                                    CinefinPosterCard(
                                        item = item,
                                        imageUrl = repository.primaryImageUrl(item, maxWidth = 380),
                                        width = 148.dp,
                                        onClick = { onOpenItem(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                LaunchedEffect(gridState, canLoadMore, isLoadingMore, items.size) {
                    androidx.compose.runtime.snapshotFlow {
                        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        val total = gridState.layoutInfo.totalItemsCount
                        total > 0 && last >= total - 12
                    }.collect { nearEnd ->
                        if (nearEnd && canLoadMore && !isLoadingMore && !isLoading) {
                            loadMore()
                        }
                    }
                }
                LaunchedEffect(displayedItems.size, items.size, canLoadMore, isLoadingMore, isLoading) {
                    if (!isLoading && !isLoadingMore && canLoadMore && displayedItems.size < 18 && items.size < 2500) {
                        loadMore()
                    }
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(displayedItems, key = { _, it -> it.id }) { index, item ->
                        if (index >= displayedItems.size - 12 && canLoadMore && !isLoadingMore) {
                            LaunchedEffect(items.size) { loadMore() }
                        }
                        CinefinPosterCard(
                            item = item,
                            imageUrl = repository.primaryImageUrl(item, maxWidth = 380),
                            width = 152.dp,
                            onClick = { onOpenItem(item) }
                        )
                    }
                    if (isLoadingMore) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CinefinFilmReelLoader(size = 28.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRowSection(
    label: String,
    items: List<String>,
    selected: String?,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CinefinColors.TextMuted,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items) { item ->
                CinefinFilterChip(
                    label = item,
                    selected = selected == item,
                    onClick = { onSelect(item) }
                )
            }
        }
    }
}
