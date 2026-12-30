package com.cinefin.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.formatEndsAtTime
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.navigation.AudioMode
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.launch

private val PICKER_DECADES = listOf(
    "Todas" to null,
    "2020s" to (2020..2029),
    "2010s" to (2010..2019),
    "2000s" to (2000..2009),
    "90s" to (1990..1999),
    "80s" to (1980..1989),
    "70s" to (1970..1979),
    "60s" to (1960..1969),
    "50s" to (1950..1959),
    "Clásico" to (1895..1949)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RandomPickerOverlay(
    repository: JellyfinRepository,
    onDismiss: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onPlayItem: (BaseItemDto, AudioMode) -> Unit
) {
    val scope = rememberCoroutineScope()
    var onlyUnwatched by remember { mutableStateOf(true) }
    var maxMinutes by remember { mutableStateOf<Int?>(null) }
    var minRating by remember { mutableStateOf<Float?>(null) }
    var selectedDecade by remember { mutableStateOf<Pair<String, IntRange?>>("Todas" to null) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var availableGenres by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }

    var pool by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var suggestion by remember { mutableStateOf<BaseItemDto?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var emptyMessage by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    LaunchedEffect(Unit) {
        val fromApi = repository.getLibraryFilters(includeItemTypes = "Movie")
            .getOrNull()?.genres?.sorted()
        availableGenres = if (!fromApi.isNullOrEmpty()) {
            fromApi
        } else {
            listOf(
                "Drama", "Comedia", "Thriller", "Crimen", "Terror",
                "Ciencia ficción", "Romance", "Aventura", "Acción",
                "Misterio", "Documental", "Historia", "Bélica", "Animación", "Fantasía", "Western", "Musical"
            )
        }
    }

    fun pickMovie(forceRefetch: Boolean = false) {
        isLoading = true
        emptyMessage = null
        scope.launch {
            val sourcePool = if (forceRefetch || pool.isEmpty()) {
                repository.getRandomMoviePool(
                    onlyUnwatched = onlyUnwatched,
                    decadeRange = selectedDecade.second,
                    genre = selectedGenre,
                    limit = 180
                ).getOrDefault(emptyList()).also { pool = it }
            } else pool

            val filtered = sourcePool.filter { dto ->
                val durOk = maxMinutes == null || (dto.runtimeMinutes ?: 999) <= maxMinutes!!
                val ratOk = minRating == null || (dto.communityRating ?: 0f) >= minRating!!
                val ctyOk = selectedCountry == null || dto.normalizedCountries.any {
                    it.equals(selectedCountry, ignoreCase = true)
                }
                durOk && ratOk && ctyOk
            }

            if (filtered.isEmpty()) {
                suggestion = null
                emptyMessage = "No encontré ninguna película con esos criterios. Prueba relajando algún filtro."
            } else {
                val otherChoices = filtered.filter { it.id != suggestion?.id }
                suggestion = (if (otherChoices.isNotEmpty()) otherChoices else filtered).random()
            }
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f)),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .background(CinefinColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 26.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "RULETA DE CINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    Text(
                        text = "¿Qué veo esta noche?",
                        style = MaterialTheme.typography.headlineLarge,
                        color = CinefinColors.TextPrimary
                    )
                }
                CinefinButton(
                    text = "Cerrar",
                    icon = Icons.Rounded.Close,
                    primary = false,
                    onClick = onDismiss
                )
            }

            // Parameter rows
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CinefinFilterChip(
                    label = if (onlyUnwatched) "Solo no vistas" else "Incluir vistas",
                    selected = onlyUnwatched,
                    onClick = {
                        onlyUnwatched = !onlyUnwatched
                        pool = emptyList()
                    }
                )
                listOf(
                    "Sin límite" to null,
                    "≤ 90 min" to 90,
                    "≤ 105 min" to 105,
                    "≤ 120 min" to 120,
                    "≤ 150 min" to 150
                ).forEach { (label, mins) ->
                    CinefinFilterChip(
                        label = label,
                        selected = maxMinutes == mins,
                        onClick = { maxMinutes = mins }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Cualquier nota" to null,
                    "IMDb ≥ 6.5" to 6.5f,
                    "IMDb ≥ 7.0" to 7.0f,
                    "IMDb ≥ 7.5" to 7.5f,
                    "IMDb ≥ 8.0" to 8.0f
                ).forEach { (label, r) ->
                    CinefinFilterChip(
                        label = label,
                        selected = minRating == r,
                        onClick = { minRating = r }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PICKER_DECADES) { pair ->
                    CinefinFilterChip(
                        label = pair.first,
                        selected = selectedDecade.first == pair.first,
                        onClick = {
                            selectedDecade = pair
                            pool = emptyList()
                        }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    CinefinFilterChip(
                        label = "Cualquier género",
                        selected = selectedGenre == null,
                        onClick = {
                            selectedGenre = null
                            pool = emptyList()
                        }
                    )
                }
                items(availableGenres) { genre ->
                    CinefinFilterChip(
                        label = genre,
                        selected = selectedGenre == genre,
                        onClick = {
                            selectedGenre = if (selectedGenre == genre) null else genre
                            pool = emptyList()
                        }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    CinefinFilterChip(
                        label = "Cualquier país",
                        selected = selectedCountry == null,
                        onClick = { selectedCountry = null }
                    )
                }
                items(listOf("España", "Francia", "Italia", "Japón", "EE. UU.", "Reino Unido", "Alemania", "Corea del Sur", "URSS")) { cty ->
                    CinefinFilterChip(
                        label = cty,
                        selected = selectedCountry == cty,
                        onClick = { selectedCountry = if (selectedCountry == cty) null else cty }
                    )
                }
            }

            CinefinButton(
                text = if (isLoading) "Buscando película…" else if (suggestion == null) "Elegir película" else "Probar otra",
                icon = Icons.Rounded.Casino,
                primary = true,
                enabled = !isLoading,
                modifier = Modifier.focusRequester(firstFocus),
                onClick = { pickMovie(forceRefetch = false) }
            )

            // Suggestion result
            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CinefinFilmReelLoader(size = 44.dp)
                }
                emptyMessage != null -> Text(
                    text = emptyMessage ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.Danger
                )
                suggestion != null -> {
                    val movie = suggestion!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CinefinColors.SurfaceElevated, RoundedCornerShape(10.dp))
                            .border(1.dp, CinefinColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(CinefinColors.Background)
                        ) {
                            AsyncImage(
                                model = repository.primaryImageUrl(movie, maxWidth = 320),
                                contentDescription = movie.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = movie.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = CinefinColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val meta = listOfNotNull(
                                    movie.directors.firstOrNull()?.name,
                                    movie.productionYear?.toString(),
                                    movie.countryLabel,
                                    movie.formattedRuntime
                                ).joinToString(" · ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CinefinColors.TextSecondary,
                                    maxLines = 1
                                )
                                movie.communityRating?.takeIf { it > 0f }?.let { r ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = CinefinColors.Gold,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = String.format("%.1f", r),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CinefinColors.TextPrimary
                                        )
                                    }
                                }
                            }
                            movie.runtimeMinutes?.let { mins ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = CinefinColors.Accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Termina a las ${formatEndsAtTime(mins)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = CinefinColors.Accent
                                    )
                                }
                            }
                            movie.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                                Text(
                                    text = ov,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CinefinColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CinefinButton(
                                    text = "En español",
                                    icon = Icons.Rounded.PlayArrow,
                                    primary = true,
                                    onClick = { onPlayItem(movie, AudioMode.SPANISH_AUDIO) }
                                )
                                CinefinButton(
                                    text = "Con subtítulos",
                                    icon = Icons.Rounded.Subtitles,
                                    primary = false,
                                    onClick = { onPlayItem(movie, AudioMode.WITH_SPANISH_SUBS) }
                                )
                                CinefinButton(
                                    text = "Ver ficha",
                                    icon = Icons.Rounded.Info,
                                    primary = false,
                                    onClick = { onOpenItem(movie) }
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
