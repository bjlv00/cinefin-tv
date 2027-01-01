package com.cinefin.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.BarChart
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
import androidx.compose.ui.unit.sp
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.api.YearSummaryData
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(
    repository: JellyfinRepository,
    onOpenItem: (BaseItemDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getFavorites(limit = 200)
                .onSuccess { items = it }
                .onFailure { error = it.message ?: if (s.isEnglish) "Could not load favorites" else "No se pudieron cargar tus favoritos" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
            .padding(top = 28.dp)
    ) {
        CinefinSectionHeader(
            title = if (s.isEnglish) "Favorites" else "Favoritos",
            eyebrow = if (s.isEnglish) "${items.size} TITLES" else "${items.size} TÍTULOS",
            modifier = Modifier.padding(horizontal = 42.dp)
        )
        Spacer(Modifier.height(18.dp))
        when {
            isLoading -> CinefinLoadingView(if (s.isEnglish) "Loading favorites…" else "Cargando favoritos…")
            error != null -> CinefinErrorView(error ?: "Error", onRetry = { load() })
            items.isEmpty() -> Text(
                text = if (s.isEnglish) "You have no favorite titles yet." else "Aún no tienes títulos marcados como favoritos.",
                style = MaterialTheme.typography.bodyMedium,
                color = CinefinColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 42.dp, vertical = 24.dp)
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(horizontal = 42.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                items(items, key = { it.id }) { dto ->
                    CinefinPosterCard(
                        item = dto,
                        imageUrl = repository.primaryImageUrl(dto, maxWidth = 380),
                        onClick = { onOpenItem(dto) }
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    repository: JellyfinRepository,
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenYearSummary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getWatchHistory(limit = 160)
                .onSuccess { items = it }
                .onFailure { error = it.message ?: "No se pudo cargar tu historial" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { load() }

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
                title = s.historyTitle,
                eyebrow = if (s.isEnglish) "${items.size} WATCHED" else "${items.size} TÍTULOS VISTOS",
                modifier = Modifier.weight(1f)
            )
            CinefinButton(
                text = s.yearSummary,
                icon = Icons.Rounded.BarChart,
                primary = true,
                onClick = onOpenYearSummary
            )
        }

        Spacer(Modifier.height(20.dp))

        when {
            isLoading && items.isEmpty() -> CinefinLoadingView("Cargando historial…")
            error != null && items.isEmpty() -> CinefinErrorView(error ?: "Error", onRetry = { load() })
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Aún no tienes títulos marcados como vistos",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextMuted
                )
            }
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

@Composable
fun YearSummaryScreen(
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onOpenPerson: (String, String) -> Unit,
    onGoHome: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var summary by remember { mutableStateOf<YearSummaryData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getYearSummary()
                .onSuccess { summary = it }
                .onFailure { error = it.message ?: "No se pudo generar tu resumen" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    if (isLoading && summary == null) {
        CinefinLoadingView("Calculando tu resumen del año…")
        return
    }
    if (error != null && summary == null) {
        CinefinErrorView(error ?: "Error", onRetry = { load() })
        return
    }
    val data = summary ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 42.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(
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
                text = if (s.isEnglish) "Home" else "Inicio",
                icon = Icons.Rounded.Home,
                primary = false,
                onClick = onGoHome
            )
            Column {
                Text(
                    text = "TU AÑO DE CINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                Text(
                    text = "Resumen ${data.year}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = CinefinColors.TextPrimary
                )
            }
        }

        // KPI Cards Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatCard("Películas", data.totalMovies.toString(), Modifier.weight(1f))
            StatCard("Horas vistas", "${data.totalHours} h", Modifier.weight(1f))
            StatCard(
                "Nota media",
                data.averageRating?.let { String.format("%.1f", it) } ?: "—",
                Modifier.weight(1f)
            )
            StatCard("Países", data.distinctCountries.toString(), Modifier.weight(1f))
        }

        // Directors & Decades side by side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Top Directors
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DIRECTORES MÁS VISTOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                val maxDir = data.topDirectors.maxOfOrNull { it.third }?.coerceAtLeast(1) ?: 1
                data.topDirectors.forEach { (id, name, count) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CinefinFilterChip(
                                label = name,
                                selected = false,
                                onClick = { onOpenPerson(id, name) }
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelLarge,
                                color = CinefinColors.Accent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(CinefinColors.SurfaceHighlight, RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(count.toFloat() / maxDir.toFloat())
                                    .background(CinefinColors.Accent, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            // Top Decades & Genres
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DÉCADAS FAVORITAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                val maxDec = data.topDecades.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                data.topDecades.forEach { (decade, count) ->
                    BarStatRow(label = decade, count = count, max = maxDec)
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "GÉNEROS PRINCIPALES",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                val maxGen = data.topGenres.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                data.topGenres.forEach { (genre, count) ->
                    BarStatRow(label = genre, count = count, max = maxGen)
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
            .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
            .padding(20.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = CinefinColors.TextMuted
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp),
            color = CinefinColors.AccentFocus
        )
    }
}

@Composable
private fun BarStatRow(label: String, count: Int, max: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = CinefinColors.TextPrimary)
            Text(text = "$count", style = MaterialTheme.typography.labelLarge, color = CinefinColors.TextSecondary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(CinefinColors.SurfaceHighlight, RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(count.toFloat() / max.toFloat())
                    .background(CinefinColors.Accent, RoundedCornerShape(2.dp))
            )
        }
    }
}
