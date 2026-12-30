package com.cinefin.tv.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.components.dpadTextFieldNav
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.launch

private enum class CollectionSort(val label: String, val sortBy: String, val sortOrder: String) {
    ALPHA("A – Z", "SortName", "Ascending"),
    RECENT("Recientes", "DateCreated", "Descending"),
    RANDOM("Aleatorio", "Random", "Ascending")
}

@Composable
fun CollectionsScreen(
    repository: JellyfinRepository,
    onOpenCollection: (BaseItemDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var collections by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var sort by remember { mutableStateOf(CollectionSort.ALPHA) }
    var filterQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getAllCollections(sortBy = sort.sortBy, sortOrder = sort.sortOrder)
                .onSuccess { collections = it }
                .onFailure { error = it.message ?: "No se pudieron cargar las colecciones" }
            isLoading = false
        }
    }

    LaunchedEffect(sort) { load() }

    val filtered = remember(collections, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) collections
        else collections.filter { it.name.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
            .padding(top = 28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 42.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CinefinSectionHeader(
                title = s.collectionsTitle,
                eyebrow = if (s.isEnglish) "${filtered.size} COLLECTIONS" else "${filtered.size} COLECCIONES",
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Filtrar colección…") },
                singleLine = true,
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
                    .width(260.dp)
                    .dpadTextFieldNav(currentText = filterQuery)
            )
        }

        Spacer(Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(CollectionSort.entries) { option ->
                CinefinFilterChip(
                    label = option.label,
                    selected = sort == option,
                    onClick = { sort = option }
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        when {
            isLoading && collections.isEmpty() -> CinefinLoadingView("Cargando colecciones…")
            error != null && collections.isEmpty() -> CinefinErrorView(error ?: "Error", onRetry = { load() })
            filtered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No hay colecciones que coincidan con «$filterQuery»",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextMuted
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(horizontal = 42.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { col ->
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

private enum class CollectionItemSort(val label: String, val sortBy: String, val sortOrder: String) {
    YEAR_ASC("Año ↑", "ProductionYear,SortName", "Ascending"),
    YEAR_DESC("Año ↓", "ProductionYear,SortName", "Descending"),
    TITLE("Título", "SortName", "Ascending"),
    RATING("Valoración", "CommunityRating,SortName", "Descending")
}

@Composable
fun CollectionDetailScreen(
    collectionId: String,
    initialTitle: String,
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onGoHome: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var collection by remember { mutableStateOf<BaseItemDto?>(null) }
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var sort by remember { mutableStateOf(CollectionItemSort.YEAR_ASC) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            if (collection == null) {
                collection = repository.getItemDetail(collectionId).getOrNull()
            }
            repository.getCollectionItems(
                collectionId = collectionId,
                sortBy = sort.sortBy,
                sortOrder = sort.sortOrder
            ).onSuccess { items = it }
                .onFailure { error = it.message ?: "Error al cargar los títulos de la colección" }
            isLoading = false
        }
    }

    LaunchedEffect(collectionId, sort) { load() }

    val backdrop = collection?.let { repository.backdropImageUrl(it, maxWidth = 1600) }
        ?: items.firstOrNull { it.hasBackdrop }?.let { repository.backdropImageUrl(it, maxWidth = 1600) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
    ) {
        if (!backdrop.isNullOrBlank()) {
            AsyncImage(
                model = backdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, CinefinColors.Background)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CinefinButton(
                    text = "Volver",
                    icon = Icons.Rounded.ArrowBack,
                    primary = false,
                    onClick = onBack
                )
                CinefinButton(
                    text = "Inicio",
                    icon = Icons.Rounded.Home,
                    primary = false,
                    onClick = onGoHome
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COLECCIÓN · ${items.size} TÍTULOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    Text(
                        text = collection?.name ?: initialTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = CinefinColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            collection?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(CollectionItemSort.entries) { option ->
                    CinefinFilterChip(
                        label = option.label,
                        selected = sort == option,
                        onClick = { sort = option }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when {
                isLoading && items.isEmpty() -> CinefinLoadingView("Cargando títulos de la colección…")
                error != null && items.isEmpty() -> CinefinErrorView(error ?: "Error", onRetry = { load() })
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items, key = { it.id }) { film ->
                        CinefinPosterCard(
                            item = film,
                            imageUrl = repository.primaryImageUrl(film, maxWidth = 380),
                            width = 152.dp,
                            onClick = { onOpenItem(film) }
                        )
                    }
                }
            }
        }
    }
}
