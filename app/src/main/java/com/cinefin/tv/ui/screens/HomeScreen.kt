package com.cinefin.tv.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.HomeFeedData
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLandscapeCard
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    repository: JellyfinRepository,
    onOpenItem: (BaseItemDto) -> Unit,
    onPlayItem: (BaseItemDto) -> Unit,
    onOpenCollection: (BaseItemDto) -> Unit,
    onSeeAllCollections: () -> Unit,
    onSeeAllCatalog: () -> Unit,
    onOpenRandomPicker: () -> Unit,
    onOpenExplorer: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var feed by remember { mutableStateOf<HomeFeedData?>(repository.loadCachedHomeFeed()) }
    var isLoading by remember { mutableStateOf(feed == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var heroIndex by remember { mutableIntStateOf(0) }

    fun load() {
        if (feed == null) isLoading = true
        error = null
        scope.launch {
            repository.getHomeFeed()
                .onSuccess { feed = it }
                .onFailure { if (feed == null) error = it.message ?: "No se pudo cargar tu videoteca" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    // Gentle auto-rotation of hero banner
    LaunchedEffect(feed?.heroItems?.size) {
        val count = feed?.heroItems?.size ?: 0
        if (count > 1) {
            while (true) {
                delay(15000)
                heroIndex = (heroIndex + 1) % count
            }
        }
    }

    if (isLoading && feed == null) {
        CinefinLoadingView(s.homeLoading)
        return
    }
    if (error != null && feed == null) {
        CinefinErrorView(message = error ?: "Error", onRetry = { load() })
        return
    }

    val data = feed ?: return
    val currentHero = data.heroItems.getOrNull(heroIndex % data.heroItems.size.coerceAtLeast(1))
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background),
        contentPadding = PaddingValues(bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(34.dp)
    ) {
        // Editorial Filmin-style Hero Banner
        if (currentHero != null) {
            item(key = "hero") {
                EditorialHero(
                    item = currentHero,
                    backdropUrl = repository.backdropImageUrl(currentHero, maxWidth = 1920),
                    logoUrl = repository.logoImageUrl(currentHero, maxWidth = 520),
                    totalHeroes = data.heroItems.size,
                    activeIndex = heroIndex % data.heroItems.size.coerceAtLeast(1),
                    onPlay = { onPlayItem(currentHero) },
                    onDetails = { onOpenItem(currentHero) },
                    onRandom = onOpenRandomPicker,
                    onHeroFocused = {
                        scope.launch { listState.animateScrollToItem(0) }
                    }
                )
            }
        }

        // Ver más tarde (Watchlist)
        if (data.watchlistItems.isNotEmpty()) {
            item(key = "watchlist") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.watchlistTitle,
                        eyebrow = if (s.isEnglish) "YOUR LIST · ${data.watchlistItems.size} TITLES" else "TU LISTA · ${data.watchlistItems.size} TÍTULOS",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.watchlistItems, key = { "wl_${it.id}" }) { movie ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CinefinPosterCard(
                                    item = movie,
                                    imageUrl = repository.primaryImageUrl(movie, maxWidth = 380),
                                    onClick = { onOpenItem(movie) }
                                )
                                CinefinFilterChip(
                                    label = if (s.isEnglish) "× Remove" else "× Quitar",
                                    selected = false,
                                    onClick = {
                                        repository.prefs.toggleWatchlist(movie.id)
                                        feed = data.copy(watchlistItems = data.watchlistItems.filterNot { it.id == movie.id })
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recomendado para ti hoy (historial real · rotación diaria)
        if (data.recommendedItems.isNotEmpty()) {
            item(key = "daily_recommended") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = if (s.isEnglish) "Recommended for you today" else "Recomendado para ti hoy",
                        eyebrow = if (s.isEnglish) "FOR YOU · DAILY PICKS" else "PARA TI · HOY",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.recommendedItems, key = { "rec_${it.id}" }) { movie ->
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

        // Joyas por descubrir (No vistas · IMDb >= 7.7)
        if (data.hiddenGems.isNotEmpty()) {
            item(key = "hidden_gems") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.hiddenGemsTitle,
                        eyebrow = s.hiddenGemsEyebrow,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.hiddenGems, key = { "gem_${it.id}" }) { movie ->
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

        // Efemérides: "Tal día como hoy se estrenó…"
        if (data.anniversaryItems.isNotEmpty()) {
            item(key = "anniversaries") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.onThisDayTitle,
                        eyebrow = s.onThisDayEyebrow,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.anniversaryItems, key = { "ann_${it.id}" }) { movie ->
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

        // Fila estacional automática (Navidad / Halloween)
        if (!data.seasonalTitle.isNullOrBlank() && data.seasonalItems.isNotEmpty()) {
            item(key = "seasonal") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = data.seasonalTitle,
                        eyebrow = "ESPECIAL DE TEMPORADA",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.seasonalItems, key = { "sea_${it.id}" }) { movie ->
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

        // Premios del año en curso cuando toquen (Goya, Oscar, Cannes, Venecia/San Sebastián)
        if (!data.awardsTitle.isNullOrBlank() && data.awardsItems.isNotEmpty()) {
            item(key = "awards") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = data.awardsTitle,
                        eyebrow = data.awardsEyebrow ?: "PREMIOS",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.awardsItems, key = { "aw_${it.id}" }) { movie ->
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

        // Fila rotatoria con un festival distinto cada vez
        if (!data.festivalTitle.isNullOrBlank() && data.festivalItems.isNotEmpty()) {
            item(key = "festival") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = data.festivalTitle,
                        eyebrow = data.festivalSubtitle ?: "FESTIVAL",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.festivalItems, key = { "fest_${it.id}" }) { movie ->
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

        // Seguir viendo
        if (data.resumeItems.isNotEmpty()) {
            item(key = "resume") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.resumeTitle,
                        eyebrow = s.resumeEyebrow,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.resumeItems, key = { it.id }) { item ->
                            var confirmRemove by remember(item.id) { mutableStateOf(false) }
                            LaunchedEffect(confirmRemove) {
                                if (confirmRemove) {
                                    delay(4000)
                                    confirmRemove = false
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CinefinLandscapeCard(
                                    item = item,
                                    imageUrl = repository.thumbOrBackdropUrl(item, maxWidth = 640),
                                    badgeText = item.formattedRemaining,
                                    onClick = { onPlayItem(item) }
                                )
                                CinefinFilterChip(
                                    label = when {
                                        confirmRemove -> if (s.isEnglish) "Confirm remove" else "Confirmar quitar"
                                        s.isEnglish -> "× Remove"
                                        else -> "× Quitar"
                                    },
                                    selected = confirmRemove,
                                    onClick = {
                                        if (!confirmRemove) {
                                            confirmRemove = true
                                        } else {
                                            scope.launch {
                                                repository.removeFromResume(item.id)
                                                feed = data.copy(resumeItems = data.resumeItems.filterNot { it.id == item.id })
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Próximos episodios
        if (data.nextUpItems.isNotEmpty()) {
            item(key = "next_up") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.nextUpTitle,
                        eyebrow = "SERIES",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.nextUpItems, key = { it.id }) { ep ->
                            CinefinLandscapeCard(
                                item = ep,
                                imageUrl = repository.thumbOrBackdropUrl(ep, maxWidth = 640),
                                onClick = { onOpenItem(ep) }
                            )
                        }
                    }
                }
            }
        }

        // Colecciones destacadas (protagonismo absoluto)
        if (data.featuredCollections.isNotEmpty()) {
            item(key = "collections_hub") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.collectionsTitle,
                        eyebrow = if (s.isEnglish) "SELECTION" else "SELECCIÓN",
                        actionLabel = s.seeAll,
                        onActionClick = onSeeAllCollections,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.featuredCollections, key = { it.id }) { col ->
                            CinefinPosterCard(
                                item = col,
                                imageUrl = repository.primaryImageUrl(col, maxWidth = 420),
                                width = 160.dp,
                                onClick = { onOpenCollection(col) }
                            )
                        }
                    }
                }
            }
        }

        // Añadido recientemente (Películas)
        if (data.latestMovies.isNotEmpty()) {
            item(key = "latest_movies") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.latestMoviesTitle,
                        eyebrow = s.latestMoviesEyebrow,
                        actionLabel = s.exploreCatalog,
                        onActionClick = onSeeAllCatalog,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.latestMovies, key = { it.id }) { movie ->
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

        // Editorial thematic rows from user's curated collections
        data.collectionRows.forEach { (collection, items) ->
            item(key = "col_row_${collection.id}") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = collection.name,
                        eyebrow = s.featuredCollectionEyebrow,
                        actionLabel = s.viewCollection,
                        onActionClick = { onOpenCollection(collection) },
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(items, key = { "${collection.id}_${it.id}" }) { film ->
                            CinefinPosterCard(
                                item = film,
                                imageUrl = repository.primaryImageUrl(film, maxWidth = 380),
                                onClick = { onOpenItem(film) }
                            )
                        }
                    }
                }
            }
        }

        // Descubre tu filmoteca (Seis grados, Atlas, ADN cinéfilo, Historia del cine)
        item(key = "cinephile_hub") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CinefinSectionHeader(
                    title = if (s.isEnglish) "Discover your library" else "Descubre tu filmoteca",
                    eyebrow = if (s.isEnglish) "CINEPHILE EXPLORER" else "EXPLORADOR CINÉFILO",
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        CinefinButton(text = if (s.isEnglish) "Six degrees" else "Seis grados de cine", primary = false, onClick = { onOpenExplorer("sixdegrees") })
                    }
                    item {
                        CinefinButton(text = if (s.isEnglish) "Cinema Atlas" else "Atlas y Pasaporte", primary = false, onClick = { onOpenExplorer("atlas") })
                    }
                    item {
                        CinefinButton(text = if (s.isEnglish) "Cinephile DNA" else "Tu ADN cinéfilo", primary = false, onClick = { onOpenExplorer("dna") })
                    }
                    item {
                        CinefinButton(text = if (s.isEnglish) "Film History" else "Historia del cine", primary = false, onClick = { onOpenExplorer("historytimeline") })
                    }
                }
            }
        }

        // Series recientes
        if (data.latestSeries.isNotEmpty()) {
            item(key = "latest_series") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinSectionHeader(
                        title = s.latestSeriesTitle,
                        eyebrow = if (s.isEnglish) "SHOWS & DOCS" else "FICCIONES Y DOCS",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.latestSeries, key = { it.id }) { show ->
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

@Composable
private fun EditorialHero(
    item: BaseItemDto,
    backdropUrl: String?,
    logoUrl: String?,
    totalHeroes: Int,
    activeIndex: Int,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onRandom: () -> Unit,
    onHeroFocused: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(410.dp)
    ) {
        Crossfade(
            targetState = backdropUrl,
            animationSpec = tween(650),
            label = "heroBackdrop"
        ) { url ->
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CinefinColors.SurfaceElevated)
                )
            }
        }

        // Left-to-right + bottom editorial gradient scrims
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to CinefinColors.Background.copy(alpha = 0.96f),
                        0.45f to CinefinColors.Background.copy(alpha = 0.72f),
                        0.78f to Color.Transparent,
                        1.0f to CinefinColors.Background.copy(alpha = 0.25f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to CinefinColors.Background.copy(alpha = 0.35f),
                        1.0f to CinefinColors.Background
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.62f)
                .padding(start = 42.dp, bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(2.dp)
                        .background(CinefinColors.Accent)
                )
                val s = LocalStrings.current
                Text(
                    text = buildString {
                        if (item.resumePositionMs > 30_000L) {
                            append(if (s.isEnglish) "CONTINUE WATCHING" else "CONTINUAR VIENDO")
                        } else {
                            append(s.topRecentEyebrow)
                            item.communityRating?.takeIf { it > 0f }?.let {
                                append(" · IMDb ${String.format("%.1f", it)}")
                            }
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
            }

            Spacer(Modifier.height(10.dp))

            if (!logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height(64.dp)
                        .fillMaxWidth(0.75f)
                )
            } else {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                    color = CinefinColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            // Meta line: Director · Year · Country · Runtime · Rating
            val director = item.directors.firstOrNull()?.name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val metaParts = listOfNotNull(
                    director,
                    item.productionYear?.toString(),
                    item.countryLabel,
                    item.formattedRuntime
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = CinefinColors.TextPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                item.communityRating?.takeIf { it > 0f }?.let { rating ->
                    Row(
                        modifier = Modifier
                            .background(CinefinColors.SurfaceElevated.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = CinefinColors.Gold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = String.format("%.1f", rating),
                            style = MaterialTheme.typography.labelMedium.copy(color = CinefinColors.TextPrimary)
                        )
                    }
                }
            }

            if (!item.overview.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = CinefinColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.onFocusChanged { if (it.hasFocus) onHeroFocused() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val s = LocalStrings.current
                val isResuming = item.resumePositionMs > 30_000L && !item.isPlayed
                CinefinButton(
                    text = if (isResuming) "${s.continueWatchingLabel} · ${item.formattedRemaining ?: ""}".trimEnd(' ', '·') else s.play,
                    icon = Icons.Rounded.PlayArrow,
                    primary = true,
                    onClick = onPlay
                )
                CinefinButton(
                    text = s.details,
                    icon = Icons.Rounded.Info,
                    primary = false,
                    onClick = onDetails
                )
                CinefinButton(
                    text = s.random,
                    icon = Icons.Rounded.Casino,
                    primary = false,
                    onClick = onRandom
                )
            }
        }

        // Subtle slide indicators bottom-right
        if (totalHeroes > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 42.dp, bottom = 34.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(totalHeroes) { index ->
                    val isActive = index == activeIndex
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (isActive) 22.dp else 6.dp)
                            .background(
                                if (isActive) CinefinColors.Accent else Color.White.copy(alpha = 0.35f),
                                CircleShape
                            )
                    )
                }
            }
        }
    }
}
