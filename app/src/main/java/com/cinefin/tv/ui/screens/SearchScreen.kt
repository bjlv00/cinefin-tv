package com.cinefin.tv.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.api.ElementumMediaItem
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.api.SearchResults
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.remote.RemoteSearchServer
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinPersonCard
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.components.FocusMemory
import com.cinefin.tv.ui.components.LocalFocusScreenKey
import com.cinefin.tv.ui.components.dpadTextFieldNav
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

internal object SearchScreenCache {
    var query: String = ""
    var source: String? = null
    var lastExecutedKey: String = ""
    var results: SearchResults = SearchResults()
    var elMovies: List<ElementumMediaItem> = emptyList()
    var elShows: List<ElementumMediaItem> = emptyList()

    fun clear() {
        query = ""
        source = null
        lastExecutedKey = ""
        results = SearchResults()
        elMovies = emptyList()
        elShows = emptyList()
    }
}

@Composable
fun SearchScreen(
    repository: JellyfinRepository,
    remoteQuery: String = "",
    remoteUrl: String? = null,
    onConsumeRemoteQuery: () -> Unit = {},
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenCollection: (BaseItemDto) -> Unit,
    onOpenPerson: (String, String) -> Unit,
    onOpenElementumItem: (ElementumMediaItem) -> Unit = {}
) {
    val session by repository.sessionFlow.collectAsState()
    val hasElementum = session.elementumEnabled && session.elementumUrl.isNotBlank()
    var searchSource by remember(hasElementum, session.defaultSearchSource) {
        mutableStateOf(
            when {
                !hasElementum -> "jellyfin"
                SearchScreenCache.source != null -> SearchScreenCache.source!!
                session.defaultSearchSource == "elementum" -> "elementum"
                session.defaultSearchSource == "both" -> "both"
                else -> "jellyfin"
            }
        )
    }
    var query by remember { mutableStateOf(SearchScreenCache.query) }
    val s = LocalStrings.current
    var results by remember { mutableStateOf(SearchScreenCache.results) }
    var elMovies by remember { mutableStateOf(SearchScreenCache.elMovies) }
    var elShows by remember { mutableStateOf(SearchScreenCache.elShows) }
    var featuredDirectors by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(remoteQuery) {
        if (remoteQuery.isNotBlank()) {
            query = remoteQuery
            showQr = false
            onConsumeRemoteQuery()
        }
    }

    LaunchedEffect(showQr, remoteUrl) {
        if (showQr && !remoteUrl.isNullOrBlank()) {
            qrBitmap = RemoteSearchServer.generateQrBitmap(remoteUrl, 360)
        }
    }

    LaunchedEffect(Unit) {
        featuredDirectors = repository.getDirectors(limit = 24).getOrDefault(emptyList())
    }

    LaunchedEffect(query, searchSource) {
        val term = query.trim()
        SearchScreenCache.query = query
        SearchScreenCache.source = searchSource
        if (term.length < 2) {
            results = SearchResults()
            elMovies = emptyList()
            elShows = emptyList()
            SearchScreenCache.lastExecutedKey = ""
            SearchScreenCache.results = results
            SearchScreenCache.elMovies = emptyList()
            SearchScreenCache.elShows = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        val execKey = "$searchSource|$term"
        if (execKey == SearchScreenCache.lastExecutedKey) {
            results = SearchScreenCache.results
            elMovies = SearchScreenCache.elMovies
            elShows = SearchScreenCache.elShows
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320)
        when {
            searchSource == "elementum" && hasElementum -> {
                val cfg = ElementumConfig(session.elementumUrl, session.elementumUsername, session.elementumPassword)
                val lang = if (s.isEnglish) "en" else "es"
                results = SearchResults()
                coroutineScope {
                    val mDef = async { ElementumClient.search(cfg, term, "movie", lang).getOrDefault(emptyList()) }
                    val sDef = async { ElementumClient.search(cfg, term, "show", lang).getOrDefault(emptyList()) }
                    elMovies = mDef.await()
                    elShows = sDef.await()
                }
            }
            searchSource == "both" && hasElementum -> {
                val cfg = ElementumConfig(session.elementumUrl, session.elementumUsername, session.elementumPassword)
                val lang = if (s.isEnglish) "en" else "es"
                coroutineScope {
                    val jfDef = async { repository.searchAll(term).getOrDefault(SearchResults()) }
                    val mDef = async { ElementumClient.search(cfg, term, "movie", lang).getOrDefault(emptyList()) }
                    val sDef = async { ElementumClient.search(cfg, term, "show", lang).getOrDefault(emptyList()) }
                    results = jfDef.await()
                    elMovies = mDef.await()
                    elShows = sDef.await()
                }
            }
            else -> {
                elMovies = emptyList()
                elShows = emptyList()
                repository.searchAll(term).onSuccess { results = it }
            }
        }
        SearchScreenCache.lastExecutedKey = execKey
        SearchScreenCache.results = results
        SearchScreenCache.elMovies = elMovies
        SearchScreenCache.elShows = elShows
        isSearching = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
            .padding(top = 28.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 42.dp)) {
            CinefinSectionHeader(
                title = s.searchTitle,
                eyebrow = if (s.isEnglish) "MOVIES · COLLECTIONS · DIRECTORS" else "PELÍCULAS · COLECCIONES · DIRECTORES"
            )
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.searchPlaceholder) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = CinefinColors.Accent
                        )
                    },
                    trailingIcon = {
                        if (isSearching) {
                            CinefinFilmReelLoader(size = 20.dp)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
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
                        .dpadTextFieldNav(currentText = query)
                )
                if (query.isNotEmpty()) {
                    CinefinButton(
                        text = if (s.isEnglish) "Clear" else "Borrar",
                        icon = Icons.Rounded.Close,
                        primary = false,
                        onClick = { query = "" }
                    )
                }
                if (!remoteUrl.isNullOrBlank()) {
                    CinefinButton(
                        text = if (showQr) s.hideQr else s.mobileRemote,
                        icon = Icons.Rounded.QrCode2,
                        primary = showQr,
                        onClick = { showQr = !showQr }
                    )
                }
            }

            if (hasElementum) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CinefinFilterChip(
                        label = "Jellyfin",
                        selected = searchSource == "jellyfin",
                        onClick = { searchSource = "jellyfin" }
                    )
                    CinefinFilterChip(
                        label = "Elementum",
                        selected = searchSource == "elementum",
                        onClick = { searchSource = "elementum" }
                    )
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Both" else "Ambos",
                        selected = searchSource == "both",
                        onClick = { searchSource = "both" }
                    )
                }
            }

            if (showQr && !remoteUrl.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                        .border(1.dp, CinefinColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CinefinColors.TextPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "QR mando móvil",
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        } else {
                            CinefinFilmReelLoader(size = 32.dp, tint = CinefinColors.TextOnAccent)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ESCANEA CON TU MÓVIL",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinefinColors.Accent
                        )
                        Text(
                            text = "Escribe desde el móvil sin pelearte con el teclado de la tele",
                            style = MaterialTheme.typography.titleMedium,
                            color = CinefinColors.TextPrimary
                        )
                        Text(
                            text = remoteUrl,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        val hasJf = results.movies.isNotEmpty() ||
            results.series.isNotEmpty() ||
            results.collections.isNotEmpty() ||
            results.people.isNotEmpty()
        val hasEl = elMovies.isNotEmpty() || elShows.isNotEmpty()
        val hasAnyResult = when {
            searchSource == "elementum" && hasElementum -> hasEl
            searchSource == "both" && hasElementum -> hasJf || hasEl
            else -> hasJf
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            if (query.trim().length < 2) {
                if (featuredDirectors.isNotEmpty() && searchSource != "elementum") {
                    item(key = "featured_directors") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CinefinSectionHeader(
                                title = if (s.isEnglish) "Directors in your library" else "Directores en tu videoteca",
                                eyebrow = if (s.isEnglish) "BROWSE BY AUTHOR" else "EXPLORAR POR AUTOR",
                                modifier = Modifier.padding(horizontal = 42.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(featuredDirectors, key = { it.id }) { dir ->
                                    CinefinPersonCard(
                                        name = dir.name,
                                        role = "Director",
                                        imageUrl = repository.personImageUrl(
                                            dir.id,
                                            dir.imageTags["Primary"]
                                        ),
                                        personId = dir.id,
                                        onClick = { onOpenPerson(dir.id, dir.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!isSearching && !hasAnyResult) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (s.isEnglish) "No results for «${query.trim()}»" else "Sin resultados para «${query.trim()}»",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CinefinColors.TextMuted
                        )
                    }
                }
            } else {
                if ((searchSource == "elementum" || searchSource == "both") && hasElementum) {
                    if (elMovies.isNotEmpty()) {
                        item(key = "el_movies") {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                CinefinSectionHeader(
                                    title = if (s.isEnglish) "Movies (Elementum)" else "Películas (Elementum)",
                                    eyebrow = "${elMovies.size} ${if (s.isEnglish) "RESULTS" else "RESULTADOS"}",
                                    modifier = Modifier.padding(horizontal = 42.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 42.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(elMovies, key = { "elm_${it.tmdbId}" }) { elItem ->
                                        SearchElementumCard(
                                            item = elItem,
                                            onClick = { onOpenElementumItem(elItem) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (elShows.isNotEmpty()) {
                        item(key = "el_shows") {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                CinefinSectionHeader(
                                    title = if (s.isEnglish) "Series (Elementum)" else "Series (Elementum)",
                                    eyebrow = "${elShows.size} ${if (s.isEnglish) "RESULTS" else "RESULTADOS"}",
                                    modifier = Modifier.padding(horizontal = 42.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 42.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(elShows, key = { "els_${it.tmdbId}" }) { elItem ->
                                        SearchElementumCard(
                                            item = elItem,
                                            onClick = { onOpenElementumItem(elItem) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (searchSource != "elementum" || !hasElementum) {
                if (results.people.isNotEmpty()) {
                    item(key = "res_people") {
                        val rowState = rememberLazyListState()
                        val scope = rememberCoroutineScope()
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CinefinSectionHeader(
                                title = if (s.isEnglish) "Directors & cast (open filmography)" else "Directores e intérpretes (ver filmografía)",
                                eyebrow = "${results.people.size} ${if (s.isEnglish) "PROFILES" else "PERFILES"}",
                                onScrollLeft = { scope.launch { rowState.animateScrollBy(-560f) } },
                                onScrollRight = { scope.launch { rowState.animateScrollBy(560f) } },
                                modifier = Modifier.padding(horizontal = 42.dp)
                            )
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(results.people, key = { it.id }) { person ->
                                    CinefinPersonCard(
                                        name = person.name,
                                        role = if (s.isEnglish) "View profile ›" else "Ver ficha ›",
                                        imageUrl = repository.personImageUrl(
                                            person.id,
                                            person.imageTags["Primary"]
                                        ),
                                        personId = person.id,
                                        onClick = { onOpenPerson(person.id, person.name) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.collections.isNotEmpty()) {
                    item(key = "res_collections") {
                        val rowState = rememberLazyListState()
                        val scope = rememberCoroutineScope()
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CinefinSectionHeader(
                                title = "Colecciones",
                                eyebrow = "${results.collections.size} COLECCIONES",
                                onScrollLeft = { scope.launch { rowState.animateScrollBy(-620f) } },
                                onScrollRight = { scope.launch { rowState.animateScrollBy(620f) } },
                                modifier = Modifier.padding(horizontal = 42.dp)
                            )
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(results.collections, key = { it.id }) { col ->
                                    CinefinPosterCard(
                                        item = col,
                                        imageUrl = repository.primaryImageUrl(col, maxWidth = 380),
                                        onClick = { onOpenCollection(col) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.movies.isNotEmpty()) {
                    item(key = "res_movies") {
                        val rowState = rememberLazyListState()
                        val scope = rememberCoroutineScope()
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CinefinSectionHeader(
                                title = if (s.isEnglish) "Movies" else "Películas",
                                eyebrow = "${results.movies.size} ${if (s.isEnglish) "RESULTS" else "RESULTADOS"}",
                                onScrollLeft = { scope.launch { rowState.animateScrollBy(-620f) } },
                                onScrollRight = { scope.launch { rowState.animateScrollBy(620f) } },
                                modifier = Modifier.padding(horizontal = 42.dp)
                            )
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(results.movies, key = { it.id }) { movie ->
                                    CinefinPosterCard(
                                        item = movie,
                                        imageUrl = repository.primaryImageUrl(movie, maxWidth = 380),
                                        onClick = { onOpenItem(movie) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.series.isNotEmpty()) {
                    item(key = "res_series") {
                        val rowState = rememberLazyListState()
                        val scope = rememberCoroutineScope()
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CinefinSectionHeader(
                                title = "Series",
                                eyebrow = "${results.series.size} ${if (s.isEnglish) "RESULTS" else "RESULTADOS"}",
                                onScrollLeft = { scope.launch { rowState.animateScrollBy(-620f) } },
                                onScrollRight = { scope.launch { rowState.animateScrollBy(620f) } },
                                modifier = Modifier.padding(horizontal = 42.dp)
                            )
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(results.series, key = { it.id }) { show ->
                                    CinefinPosterCard(
                                        item = show,
                                        imageUrl = repository.primaryImageUrl(show, maxWidth = 380),
                                        onClick = { onOpenItem(show) }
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
}

@Composable
private fun SearchElementumCard(
    item: ElementumMediaItem,
    onClick: () -> Unit
) {
    val screenKey = LocalFocusScreenKey.current
    val itemKey = "el_${item.type}_${item.tmdbId}"
    val cardFocus = remember(screenKey, itemKey) { FocusRequester() }
    val restoreTick = FocusMemory.restoreToken.intValue
    LaunchedEffect(restoreTick, screenKey, itemKey) {
        if (FocusMemory.consumeIfMatched(screenKey, itemKey)) {
            delay(60)
            runCatching { cardFocus.requestFocus() }
        }
    }
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .width(148.dp)
            .focusRequester(cardFocus)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) FocusMemory.rememberFocused(screenKey, itemKey)
            }
            .focusable()
            .clickable(onClick = {
                FocusMemory.rememberFocused(screenKey, itemKey)
                onClick()
            }),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(CinefinColors.SurfaceElevated)
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) CinefinColors.AccentFocus else CinefinColors.Border,
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (focused) CinefinColors.AccentFocus else CinefinColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = listOfNotNull(
                item.year?.toString(),
                item.rating?.takeIf { it > 0f }?.let { "★ %.1f".format(it) }
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = CinefinColors.TextMuted,
            maxLines = 1
        )
    }
}
