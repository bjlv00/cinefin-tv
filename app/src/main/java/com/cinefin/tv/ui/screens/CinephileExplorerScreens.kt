package com.cinefin.tv.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.BaseItemPerson
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPersonCard
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.sqrt

internal val TV_COUNTRY_COORDS = mapOf(
    "EE. UU." to (39f to -98f), "Canadá" to (56f to -106f), "México" to (23f to -102f),
    "Argentina" to (-38f to -63f), "Brasil" to (-14f to -51f), "Chile" to (-33f to -70f),
    "Colombia" to (4f to -74f), "Cuba" to (21f to -78f), "Perú" to (-9f to -75f),
    "España" to (40f to -3.7f), "Portugal" to (39.5f to -8f), "Francia" to (46.5f to 2.2f),
    "Reino Unido" to (54f to -2f), "Irlanda" to (53f to -8f), "Italia" to (42.8f to 12.8f),
    "Alemania" to (51f to 10f), "RFA" to (50.5f to 8.5f), "RDA" to (52f to 13f),
    "Austria" to (47.5f to 14.5f), "Suiza" to (46.8f to 8.2f), "Bélgica" to (50.8f to 4.5f),
    "Países Bajos" to (52.2f to 5.3f), "Dinamarca" to (56f to 10f), "Suecia" to (62f to 15f),
    "Noruega" to (62f to 10f), "Finlandia" to (64f to 26f), "Islandia" to (65f to -18f),
    "Polonia" to (52f to 19f), "Checoslovaquia" to (49.8f to 15.5f), "Chequia" to (49.8f to 15.5f),
    "Hungría" to (47f to 19.5f), "Rumanía" to (46f to 25f), "Grecia" to (39f to 22f),
    "URSS" to (58f to 52f), "Rusia" to (60f to 88f), "Turquía" to (39f to 35f),
    "Irán" to (32f to 53f), "Israel" to (31.5f to 34.8f), "Egipto" to (26f to 30f),
    "Marruecos" to (32f to -6f), "Sudáfrica" to (-29f to 24f), "India" to (21f to 78f),
    "China" to (35f to 104f), "Hong Kong" to (22.3f to 114.2f), "Taiwán" to (23.7f to 121f),
    "Japón" to (36.2f to 138.2f), "Corea del Sur" to (36f to 128f), "Tailandia" to (15f to 101f),
    "Australia" to (-25f to 134f), "Nueva Zelanda" to (-41f to 174f)
)

@Composable
fun ExploreHubScreen(
    onOpenSixDegrees: () -> Unit,
    onOpenAtlas: () -> Unit,
    onOpenDna: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenYearSummary: () -> Unit
) {
    val s = LocalStrings.current
    val cards = listOf(
        Triple(
            if (s.isEnglish) "01 · GRAPH" else "01 · GRAFO",
            if (s.isEnglish) "Six degrees of cinema" else "Seis grados de cine",
            Pair(if (s.isEnglish) "Find the shortest chain of directors and actors between any two films." else "Encuentra la cadena más corta de directores e intérpretes entre dos películas.", onOpenSixDegrees)
        ),
        Triple(
            if (s.isEnglish) "02 · GEOGRAPHY" else "02 · GEOGRAFÍA",
            if (s.isEnglish) "Cinema Atlas & Passport" else "Atlas y Pasaporte cinéfilo",
            Pair(if (s.isEnglish) "Nocturnal world map of your library, visited countries and pending ones." else "Mapa nocturno por país, países visitados y cinematografías pendientes.", onOpenAtlas)
        ),
        Triple(
            if (s.isEnglish) "03 · PROFILE" else "03 · PERFIL",
            if (s.isEnglish) "Your Cinephile DNA" else "Tu ADN cinéfilo",
            Pair(if (s.isEnglish) "Watch habits, favorite decades, classic ratio and directors to discover." else "Hábitos, décadas favoritas, porcentaje clásico y deudas pendientes.", onOpenDna)
        ),
        Triple(
            if (s.isEnglish) "04 · MUSEUM" else "04 · MUSEO",
            if (s.isEnglish) "History of cinema" else "Historia del cine",
            Pair(if (s.isEnglish) "Timeline from 1895 to today with your progress by era." else "Recorrido cronológico de 1895 a hoy con tu progreso por épocas.", onOpenHistory)
        ),
        Triple(
            if (s.isEnglish) "05 · REVIEW" else "05 · BALANCE",
            if (s.isEnglish) "Year in review" else "Resumen del año",
            Pair(if (s.isEnglish) "Your movies, hours, average rating and top directors this year." else "Tus películas, horas vistas, nota media y directores destacados del año.", onOpenYearSummary)
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background),
        contentPadding = PaddingValues(horizontal = 42.dp, vertical = 34.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CinefinSectionHeader(
                    title = if (s.isEnglish) "Explore your library" else "Explorar tu filmoteca",
                    eyebrow = if (s.isEnglish) "CINEPHILE EXPLORER" else "EXPLORADOR CINÉFILO"
                )
                Text(
                    text = if (s.isEnglish) "Powered by your local incremental index for instant browsing." else "Impulsado por tu índice local incremental para recorrer toda tu colección al instante.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary
                )
            }
        }
        items(cards.chunked(2)) { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { (eyebrow, title, pair) ->
                    val (desc, action) = pair
                    var focused by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        CinefinColors.Accent.copy(alpha = if (focused) 0.22f else 0.11f),
                                        CinefinColors.Surface
                                    )
                                ),
                                RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = if (focused) 2.dp else 1.dp,
                                color = if (focused) CinefinColors.AccentFocus else CinefinColors.Accent.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .onFocusChanged { focused = it.isFocused }
                            .clickable(onClick = action)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                        Text(title, style = MaterialTheme.typography.titleLarge, color = if (focused) CinefinColors.AccentFocus else CinefinColors.TextPrimary)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = CinefinColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ExplorerHeader(
    title: String,
    eyebrow: String,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onReindex: (() -> Unit)? = null,
    lastSyncAt: Long = 0L
) {
    val s = LocalStrings.current
    val stamp = remember(lastSyncAt, s.isEnglish) {
        if (lastSyncAt <= 0L) "" else java.text.SimpleDateFormat("dd MMM HH:mm", if (s.isEnglish) java.util.Locale.ENGLISH else java.util.Locale("es", "ES"))
            .format(java.util.Date(lastSyncAt))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 42.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CinefinButton(text = s.back, icon = Icons.AutoMirrored.Rounded.ArrowBack, primary = false, onClick = onBack)
            CinefinButton(text = if (s.isEnglish) "Home" else "Inicio", icon = Icons.Rounded.Home, primary = false, onClick = onGoHome)
            if (onReindex != null) {
                CinefinButton(
                    text = if (s.isEnglish) "Reindex" else "Reindexar",
                    icon = Icons.Rounded.Refresh,
                    primary = false,
                    onClick = onReindex
                )
            }
            if (stamp.isNotEmpty()) {
                Text(
                    text = "${if (s.isEnglish) "Local index" else "Índice local"}: $stamp",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.TextSecondary,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        CinefinSectionHeader(title = title, eyebrow = eyebrow)
    }
}

@Composable
private fun ExplorerErrorView(
    title: String,
    message: String,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onRetry: () -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background).padding(top = 26.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        ExplorerHeader(
            title = title,
            eyebrow = if (s.isEnglish) "LOAD ERROR" else "ERROR AL CARGAR",
            onBack = onBack,
            onGoHome = onGoHome
        )
        Column(
            modifier = Modifier
                .padding(horizontal = 42.dp)
                .fillMaxWidth()
                .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = CinefinColors.TextSecondary)
            CinefinButton(
                text = if (s.isEnglish) "Retry" else "Reintentar",
                icon = Icons.Rounded.Refresh,
                primary = true,
                onClick = onRetry
            )
        }
    }
}

// ---- #1 Six Degrees of Cinema ----
@Composable
fun SixDegreesScreen(
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenPerson: (String, String) -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var reloadKey by remember { mutableIntStateOf(0) }
    var forceFullNext by remember { mutableStateOf(false) }
    var lastSyncAt by remember { mutableStateOf(0L) }
    var progressText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var movies by remember { mutableStateOf<List<BaseItemDto>?>(null) }
    var connectedMovies by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var peopleMissing by remember { mutableStateOf(false) }
    var movieA by remember { mutableStateOf<BaseItemDto?>(null) }
    var movieB by remember { mutableStateOf<BaseItemDto?>(null) }
    var path by remember { mutableStateOf<List<String>>(emptyList()) }
    var movieMap by remember { mutableStateOf<Map<String, BaseItemDto>>(emptyMap()) }
    var personMap by remember { mutableStateOf<Map<String, BaseItemPerson>>(emptyMap()) }
    var adj by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }

    fun solve(a: BaseItemDto?, b: BaseItemDto?, graph: Map<String, List<String>>): List<String> {
        if (a == null || b == null) return emptyList()
        if (a.id == b.id) return listOf("m:${a.id}")
        val start = "m:${a.id}"
        val goal = "m:${b.id}"
        val prev = HashMap<String, String?>()
        prev[start] = null
        val q = ArrayDeque<String>()
        q.add(start)
        var visited = 0
        while (q.isNotEmpty() && visited < 150_000) {
            val cur = q.removeFirst()
            visited++
            val neighbors = graph[cur].orEmpty()
            for (nxt in neighbors) {
                if (prev.containsKey(nxt)) continue
                prev[nxt] = cur
                if (nxt == goal) {
                    val out = mutableListOf<String>()
                    var node: String? = goal
                    while (node != null) {
                        out.add(node)
                        node = prev[node]
                    }
                    return out.reversed()
                }
                q.add(nxt)
            }
        }
        return emptyList()
    }

    fun pickConnectedPair(pool: List<BaseItemDto>, graph: Map<String, List<String>>): Triple<BaseItemDto, BaseItemDto, List<String>>? {
        if (pool.size < 2) return null
        var bestA = pool.first()
        var bestB = pool[1]
        var bestPath = emptyList<String>()
        for (attempt in 0 until 30) {
            val a = pool.random()
            val b = pool.filter { it.id != a.id }.random()
            if (attempt == 0) { bestA = a; bestB = b }
            val p = solve(a, b, graph)
            if (p.isNotEmpty()) {
                val deg = (p.size - 1) / 2
                bestA = a; bestB = b; bestPath = p
                if (deg in 2..5) break
            }
        }
        return Triple(bestA, bestB, bestPath)
    }

    LaunchedEffect(reloadKey) {
        errorMsg = null
        movies = null
        progressText = ""
        val result = repository.getLibraryMoviesForInsights(forceFull = forceFullNext) { done, total ->
            progressText = "$done${if (total > done) " / $total" else ""}"
        }
        forceFullNext = false
        result.onFailure { err ->
            errorMsg = err.message ?: (if (s.isEnglish) "Could not load library." else "No se pudo cargar la biblioteca.")
        }.onSuccess { loaded ->
            lastSyncAt = repository.insightsLastSyncAt
            peopleMissing = repository.insightsPeopleMissing
            val (mMap, pMap, g, conn) = withContext(Dispatchers.Default) {
                val mm = loaded.associateBy { it.id }
                val pm = HashMap<String, BaseItemPerson>()
                val gr = HashMap<String, MutableList<String>>()
                val withPeople = ArrayList<BaseItemDto>()
                loaded.forEach { m ->
                    val mk = "m:${m.id}"
                    var hasAny = false
                    m.people.take(14).forEach { p ->
                        if (p.id.isNotBlank() && p.name.isNotBlank()) {
                            val pk = "p:${p.id}"
                            pm.putIfAbsent(p.id, p)
                            gr.getOrPut(mk) { mutableListOf() }.add(pk)
                            gr.getOrPut(pk) { mutableListOf() }.add(mk)
                            hasAny = true
                        }
                    }
                    if (hasAny) withPeople.add(m)
                }
                listOf(mm, pm, gr, withPeople)
            }
            @Suppress("UNCHECKED_CAST") val mmTyped = mMap as Map<String, BaseItemDto>
            @Suppress("UNCHECKED_CAST") val pmTyped = pMap as Map<String, BaseItemPerson>
            @Suppress("UNCHECKED_CAST") val grTyped = g as Map<String, List<String>>
            @Suppress("UNCHECKED_CAST") val connTyped = conn as List<BaseItemDto>

            movies = loaded
            connectedMovies = connTyped
            movieMap = mmTyped
            personMap = pmTyped
            adj = grTyped
            if (connTyped.size >= 2) {
                val pick = withContext(Dispatchers.Default) { pickConnectedPair(connTyped, grTyped) }
                if (pick != null) {
                    movieA = pick.first
                    movieB = pick.second
                    path = pick.third
                }
            }
            val updated = repository.syncInsightsDeltaIfStale()
            if (updated != null) {
                lastSyncAt = repository.insightsLastSyncAt
                movies = updated
            }
        }
    }

    val title = if (s.isEnglish) "Six degrees of cinema" else "Seis grados de cine"
    val err = errorMsg
    if (err != null) {
        ExplorerErrorView(
            title = title,
            message = err,
            onBack = onBack,
            onGoHome = onGoHome,
            onRetry = {
                repository.clearInsightsCache()
                reloadKey++
            }
        )
        return
    }
    val list = movies
    if (list == null) {
        val base = if (s.isEnglish) "Indexing library graph…" else "Indexando grafo de la filmoteca…"
        CinefinLoadingView(if (progressText.isNotEmpty()) "$base ($progressText)" else base)
        return
    }
    if (connectedMovies.size < 2) {
        ExplorerErrorView(
            title = title,
            message = if (peopleMissing) {
                if (s.isEnglish) "Your Jellyfin server could not return cast/director metadata for the full library."
                else "Tu servidor Jellyfin no pudo devolver los datos de reparto y dirección de toda la biblioteca."
            } else {
                if (s.isEnglish) "Not enough movies with cast/director metadata were found to build the graph."
                else "No hay suficientes películas con datos de reparto y dirección para construir el grafo."
            },
            onBack = onBack,
            onGoHome = onGoHome,
            onRetry = {
                repository.clearInsightsCache()
                reloadKey++
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background),
        contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            ExplorerHeader(
                title = title,
                eyebrow = "${connectedMovies.size} ${if (s.isEnglish) "FILMS INDEXED" else "PELÍCULAS INDEXADAS"}",
                onBack = onBack,
                onGoHome = onGoHome,
                onReindex = { forceFullNext = true; reloadKey++ },
                lastSyncAt = lastSyncAt
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CinefinButton(
                    text = if (s.isEnglish) "Random pair" else "Probar otra pareja",
                    icon = Icons.Rounded.Casino,
                    primary = true,
                    onClick = {
                        scope.launch {
                            val pick = withContext(Dispatchers.Default) { pickConnectedPair(connectedMovies, adj) }
                            if (pick != null) {
                                movieA = pick.first
                                movieB = pick.second
                                path = pick.third
                            }
                        }
                    }
                )
                val aTitle = movieA?.let { "${it.name} (${it.productionYear ?: ""})" } ?: ""
                val bTitle = movieB?.let { "${it.name} (${it.productionYear ?: ""})" } ?: ""
                Text(
                    text = "$aTitle  ⇄  $bTitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            if (path.isNotEmpty()) {
                val deg = (path.size - 1) / 2
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "$deg ${if (deg == 1) (if (s.isEnglish) "DEGREE" else "GRADO") else (if (s.isEnglish) "DEGREES OF SEPARATION" else "GRADOS DE SEPARACIÓN")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.AccentFocus,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(path.size) { idx ->
                            val node = path[idx]
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (idx > 0) {
                                    Text("→", color = CinefinColors.Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                                if (node.startsWith("m:")) {
                                    val m = movieMap[node.removePrefix("m:")]
                                    if (m != null) {
                                        CinefinPosterCard(
                                            item = m,
                                            imageUrl = repository.primaryImageUrl(m, 340),
                                            width = 148.dp,
                                            onClick = { onOpenItem(m) }
                                        )
                                    }
                                } else {
                                    val p = personMap[node.removePrefix("p:")]
                                    if (p != null) {
                                        CinefinPersonCard(
                                            name = p.name,
                                            role = if (p.type.equals("Director", true)) (if (s.isEnglish) "Director" else "Dirección") else (if (s.isEnglish) "Cast / Crew" else "Intérprete"),
                                            imageUrl = repository.personImageUrl(p.id, p.primaryImageTag),
                                            personId = p.id,
                                            onClick = { onOpenPerson(p.id, p.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = if (s.isEnglish) "No direct link found between these two films. Try another pair!" else "No hay conexión directa entre estas dos películas. ¡Prueba otra pareja!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
            }
        }
    }
}

// ---- #2 Cinema Atlas & Passport ----
private data class AtlasCountryStat(val name: String, val total: Int, val watched: Int, val items: List<BaseItemDto>)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaAtlasScreen(
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit
) {
    val s = LocalStrings.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var forceFullNext by remember { mutableStateOf(false) }
    var lastSyncAt by remember { mutableStateOf(0L) }
    var progressText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var countries by remember { mutableStateOf<List<AtlasCountryStat>?>(null) }
    var filterMode by remember { mutableStateOf("all") }
    var selectedCountry by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reloadKey) {
        errorMsg = null
        countries = null
        progressText = ""
        val buildCountries: suspend (List<BaseItemDto>) -> List<AtlasCountryStat> = { list ->
            withContext(Dispatchers.Default) {
                val map = HashMap<String, MutableList<BaseItemDto>>()
                list.forEach { m ->
                    m.normalizedCountries.toSet().forEach { c ->
                        if (c.isNotBlank()) map.getOrPut(c) { mutableListOf() }.add(m)
                    }
                }
                map.entries.map { (name, items) ->
                    AtlasCountryStat(name, items.size, items.count { it.isPlayed }, items.sortedByDescending { it.communityRating ?: 0f })
                }.sortedByDescending { it.total }
            }
        }
        val reqFull = forceFullNext
        forceFullNext = false
        repository.getLibraryMoviesForInsights(forceFull = reqFull) { done, total ->
            progressText = "$done${if (total > done) " / $total" else ""}"
        }.onFailure { err ->
            errorMsg = err.message ?: (if (s.isEnglish) "Could not load library." else "No se pudo cargar la biblioteca.")
        }.onSuccess { loaded ->
            lastSyncAt = repository.insightsLastSyncAt
            countries = buildCountries(loaded)
            val updated = repository.syncInsightsDeltaIfStale()
            if (updated != null) {
                lastSyncAt = repository.insightsLastSyncAt
                countries = buildCountries(updated)
            }
        }
    }

    val title = if (s.isEnglish) "Cinema Atlas & Passport" else "Atlas y Pasaporte cinéfilo"
    val err = errorMsg
    if (err != null) {
        ExplorerErrorView(
            title = title,
            message = err,
            onBack = onBack,
            onGoHome = onGoHome,
            onRetry = {
                repository.clearInsightsCache()
                reloadKey++
            }
        )
        return
    }
    val all = countries
    if (all == null) {
        val base = if (s.isEnglish) "Drawing world atlas…" else "Trazando atlas mundial…"
        CinefinLoadingView(if (progressText.isNotEmpty()) "$base ($progressText)" else base)
        return
    }
    val visitedCount = all.count { it.watched > 0 }
    val shown = when (filterMode) {
        "visited" -> all.filter { it.watched > 0 }
        "pending" -> all.filter { it.watched == 0 }
        else -> all
    }
    val chosen = all.firstOrNull { it.name == selectedCountry }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background),
        contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            ExplorerHeader(
                title = title,
                eyebrow = "✦ $visitedCount / ${all.size} ${if (s.isEnglish) "VISITED" else "PAÍSES VISITADOS"} · ${all.size - visitedCount} ${if (s.isEnglish) "PENDING" else "PENDIENTES"}",
                onBack = onBack,
                onGoHome = onGoHome,
                onReindex = { forceFullNext = true; reloadKey++ },
                lastSyncAt = lastSyncAt
            )
        }
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 42.dp)
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(
                        Brush.radialGradient(listOf(CinefinColors.Accent.copy(alpha = 0.08f), Color(0xFF060608))),
                        RoundedCornerShape(14.dp)
                    )
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    fun px(lat: Float, lon: Float): Offset =
                        Offset(((lon + 180f) / 360f) * size.width, ((90f - lat) / 180f) * size.height)
                    val continents = listOf(
                        listOf(60f to -150f, 70f to -80f, 40f to -70f, 15f to -90f, 20f to -120f),
                        listOf(10f to -80f, 5f to -40f, -20f to -38f, -52f to -68f, -40f to -75f, -5f to -80f),
                        listOf(62f to -10f, 65f to 35f, 38f to 30f, 36f to -10f),
                        listOf(34f to -15f, 32f to 42f, -34f to 32f, -34f to 16f, 10f to -16f),
                        listOf(68f to 40f, 66f to 145f, 22f to 140f, 8f to 96f, 16f to 62f, 34f to 36f),
                        listOf(-15f to 114f, -15f to 154f, -40f to 152f, -38f to 116f)
                    )
                    continents.forEach { pts ->
                        val p = Path()
                        pts.forEachIndexed { i, (la, lo) ->
                            val pt = px(la, lo)
                            if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
                        }
                        p.close()
                        drawPath(p, color = Color(0xFF14161D))
                        drawPath(p, color = CinefinColors.Accent.copy(alpha = 0.24f), style = Stroke(width = 1.5f))
                    }
                    all.forEach { c ->
                        val coord = TV_COUNTRY_COORDS[c.name] ?: return@forEach
                        val center = px(coord.first, coord.second)
                        val r = (4f + sqrt(c.total.toFloat()) * 2.2f).coerceIn(5f, 20f)
                        val col = if (c.watched > 0) CinefinColors.AccentFocus else CinefinColors.Accent.copy(alpha = 0.36f)
                        drawCircle(color = col.copy(alpha = 0.85f), radius = r, center = center)
                        if (selectedCountry == c.name) {
                            drawCircle(color = Color(0xFFFFF5DC), radius = r + 3f, center = center, style = Stroke(width = 2.5f))
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.padding(horizontal = 42.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CinefinFilterChip(label = "${if (s.isEnglish) "All" else "Todos"} (${all.size})", selected = filterMode == "all", onClick = { filterMode = "all" })
                CinefinFilterChip(label = "${if (s.isEnglish) "Visited" else "Visitados"} ($visitedCount)", selected = filterMode == "visited", onClick = { filterMode = "visited" })
                CinefinFilterChip(label = "${if (s.isEnglish) "Pending" else "Sin visitar"} (${all.size - visitedCount})", selected = filterMode == "pending", onClick = { filterMode = "pending" })
            }
        }
        item {
            if (shown.isEmpty()) {
                Text(
                    text = if (all.isEmpty()) {
                        if (s.isEnglish) "No production countries were found in your movie metadata."
                        else "No se encontraron países de producción en los metadatos de tus películas."
                    } else {
                        if (s.isEnglish) "No countries match this filter." else "Ningún país coincide con este filtro."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
            } else {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    shown.forEach { c ->
                        CinefinFilterChip(
                            label = "${c.name}  ${c.watched}/${c.total}",
                            selected = selectedCountry == c.name,
                            onClick = { selectedCountry = if (selectedCountry == c.name) null else c.name }
                        )
                    }
                }
            }
        }
        if (chosen != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CinefinSectionHeader(
                        title = chosen.name,
                        eyebrow = "${chosen.watched} / ${chosen.total} ${if (s.isEnglish) "WATCHED" else "VISTAS"}",
                        modifier = Modifier.padding(horizontal = 42.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(chosen.items, key = { it.id }) { m ->
                            CinefinPosterCard(item = m, imageUrl = repository.primaryImageUrl(m, 340), onClick = { onOpenItem(m) })
                        }
                    }
                }
            }
        }
    }
}

// ---- #3 Your Cinephile DNA & Blind Spots ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinephileDnaScreen(
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenYearSummary: () -> Unit,
    onOpenPerson: (String, String) -> Unit
) {
    val s = LocalStrings.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var forceFullNext by remember { mutableStateOf(false) }
    var lastSyncAt by remember { mutableStateOf(0L) }
    var progressText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf<List<BaseItemDto>?>(null) }
    var peopleMissing by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        errorMsg = null
        loaded = null
        progressText = ""
        val reqFull = forceFullNext
        forceFullNext = false
        repository.getLibraryMoviesForInsights(forceFull = reqFull) { done, total ->
            progressText = "$done${if (total > done) " / $total" else ""}"
        }.onFailure { err ->
            errorMsg = err.message ?: (if (s.isEnglish) "Could not load library." else "No se pudo cargar la biblioteca.")
        }.onSuccess {
            lastSyncAt = repository.insightsLastSyncAt
            peopleMissing = repository.insightsPeopleMissing
            loaded = it
            val updated = repository.syncInsightsDeltaIfStale()
            if (updated != null) {
                lastSyncAt = repository.insightsLastSyncAt
                peopleMissing = repository.insightsPeopleMissing
                loaded = updated
            }
        }
    }

    val title = if (s.isEnglish) "Your Cinephile DNA" else "Tu ADN cinéfilo"
    val err = errorMsg
    if (err != null) {
        ExplorerErrorView(
            title = title,
            message = err,
            onBack = onBack,
            onGoHome = onGoHome,
            onRetry = {
                repository.clearInsightsCache()
                reloadKey++
            }
        )
        return
    }
    val movies = loaded
    if (movies == null) {
        val base = if (s.isEnglish) "Analyzing your Cinephile DNA…" else "Analizando tu ADN cinéfilo…"
        CinefinLoadingView(if (progressText.isNotEmpty()) "$base ($progressText)" else base)
        return
    }
    val played = remember(movies) { movies.filter { it.isPlayed } }
    val totalHours = remember(played) { (played.sumOf { it.runTimeTicks ?: 0L } / 36_000_000_000L).toInt() }
    val avgMins = remember(played) { if (played.isEmpty()) 0 else (played.sumOf { it.runTimeTicks ?: 0L } / 600_000_000L / played.size).toInt() }
    val avgRating = remember(played) {
        val r = played.mapNotNull { it.communityRating }
        if (r.isEmpty()) "—" else String.format("%.2f", r.average())
    }
    val classicPct = remember(played) {
        if (played.isEmpty()) 0 else (played.count { (it.productionYear ?: 9999) <= 1980 } * 100) / played.size
    }
    val decades = remember(played) {
        played.mapNotNull { it.productionYear?.let { y -> "${(y / 10) * 10}s" } }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(7)
    }
    val maxDec = (decades.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
    val topDirector = remember(played) {
        played.flatMap { it.directors }.filter { it.id.isNotBlank() }
            .groupingBy { it.id to it.name }.eachCount().maxByOrNull { it.value }
    }
    val topActor = remember(played) {
        played.flatMap { it.cast }.filter { it.id.isNotBlank() }
            .groupingBy { it.id to it.name }.eachCount().maxByOrNull { it.value }
    }
    val blindSpots = remember(movies) {
        val byDir = HashMap<Pair<String, String>, Pair<Int, Int>>()
        movies.forEach { m ->
            m.directors.filter { it.id.isNotBlank() }.forEach { d ->
                val key = d.id to d.name
                val cur = byDir[key] ?: (0 to 0)
                byDir[key] = (cur.first + 1) to (cur.second + if (m.isPlayed) 1 else 0)
            }
        }
        byDir.entries.filter { it.value.first >= 4 && it.value.second == 0 }
            .sortedByDescending { it.value.first }.take(14)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background),
        contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            ExplorerHeader(
                title = title,
                eyebrow = "${played.size} / ${movies.size} ${if (s.isEnglish) "FILMS WATCHED" else "PELÍCULAS VISTAS"}",
                onBack = onBack,
                onGoHome = onGoHome,
                onReindex = { forceFullNext = true; reloadKey++ },
                lastSyncAt = lastSyncAt
            )
        }
        item {
            Row(modifier = Modifier.padding(horizontal = 42.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                @Composable
                fun StatCard(lbl: String, value: String, sub: String) {
                    Column(
                        modifier = Modifier.weight(1f).background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                            .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp)).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                        Text(value, style = MaterialTheme.typography.headlineMedium, color = CinefinColors.AccentFocus, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = CinefinColors.TextSecondary, maxLines = 1)
                    }
                }
                StatCard(if (s.isEnglish) "HOURS WATCHED" else "HORAS VISTAS", "${totalHours}h", "${if (s.isEnglish) "Avg" else "Media"}: $avgMins min")
                StatCard(if (s.isEnglish) "AVG RATING" else "NOTA MEDIA", "★ $avgRating", "${if (s.isEnglish) "Classics ≤1980" else "Clásicos ≤1980"}: $classicPct%")
                StatCard(if (s.isEnglish) "TOP DIRECTOR" else "DIRECTOR FAVORITO", topDirector?.key?.second ?: "—", "${topDirector?.value ?: 0} ${if (s.isEnglish) "films" else "películas"}")
                StatCard(if (s.isEnglish) "TOP ACTOR" else "INTÉRPRETE FAVORITO", topActor?.key?.second ?: "—", "${topActor?.value ?: 0} ${if (s.isEnglish) "films" else "películas"}")
            }
        }
        item {
            Column(
                modifier = Modifier.padding(horizontal = 42.dp).fillMaxWidth()
                    .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (s.isEnglish) "FAVORITE DECADES" else "DÉCADAS FAVORITAS", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                if (decades.isEmpty()) {
                    Text(if (s.isEnglish) "No watched movies yet." else "Aún sin películas vistas.", color = CinefinColors.TextSecondary)
                } else {
                    decades.forEach { (dec, cnt) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(dec, style = MaterialTheme.typography.bodyMedium, color = CinefinColors.TextPrimary, modifier = Modifier.width(56.dp))
                            Box(modifier = Modifier.weight(1f).height(8.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(99.dp))) {
                                Box(modifier = Modifier.fillMaxWidth((cnt.toFloat() / maxDec).coerceIn(0f, 1f)).height(8.dp).background(CinefinColors.AccentFocus, RoundedCornerShape(99.dp)))
                            }
                            Text("$cnt", style = MaterialTheme.typography.labelLarge, color = CinefinColors.Accent, modifier = Modifier.width(34.dp))
                        }
                    }
                }
            }
        }
        item {
            Column(
                modifier = Modifier.padding(horizontal = 42.dp).fillMaxWidth()
                    .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (s.isEnglish) "BLIND SPOTS · 4+ FILMS, 0 WATCHED" else "DEUDAS PENDIENTES · 4+ PELÍCULAS, 0 VISTAS", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                if (peopleMissing) {
                    Text(
                        if (s.isEnglish) "Cast and director metadata were unavailable on this server response."
                        else "Los datos de dirección y reparto no estuvieron disponibles en la respuesta del servidor.",
                        color = CinefinColors.TextSecondary
                    )
                } else if (blindSpots.isEmpty()) {
                    Text(if (s.isEnglish) "No big blind spots yet!" else "¡No tienes grandes directores sin estrenar!", color = CinefinColors.TextSecondary)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blindSpots.forEach { (dir, counts) ->
                            CinefinFilterChip(label = "${dir.second} (${counts.first})", selected = false, onClick = { onOpenPerson(dir.first, dir.second) })
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.padding(horizontal = 42.dp)) {
                CinefinButton(text = if (s.isEnglish) "Year summary" else "Resumen del año", primary = false, onClick = onOpenYearSummary)
            }
        }
    }
}

// ---- #5 History of Cinema Timeline (1895 -> today) ----
private data class CinemaEra(val years: String, val min: Int, val max: Int, val title: String, val subtitle: String)

@Composable
fun FilmHistoryScreen(
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit
) {
    val s = LocalStrings.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var forceFullNext by remember { mutableStateOf(false) }
    var lastSyncAt by remember { mutableStateOf(0L) }
    var progressText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf<List<BaseItemDto>?>(null) }

    LaunchedEffect(reloadKey) {
        errorMsg = null
        loaded = null
        progressText = ""
        val reqFull = forceFullNext
        forceFullNext = false
        repository.getLibraryMoviesForInsights(forceFull = reqFull) { done, total ->
            progressText = "$done${if (total > done) " / $total" else ""}"
        }.onFailure { err ->
            errorMsg = err.message ?: (if (s.isEnglish) "Could not load library." else "No se pudo cargar la biblioteca.")
        }.onSuccess {
            lastSyncAt = repository.insightsLastSyncAt
            loaded = it
            val updated = repository.syncInsightsDeltaIfStale()
            if (updated != null) {
                lastSyncAt = repository.insightsLastSyncAt
                loaded = updated
            }
        }
    }

    val title = if (s.isEnglish) "History of cinema" else "Historia del cine"
    val err = errorMsg
    if (err != null) {
        ExplorerErrorView(
            title = title,
            message = err,
            onBack = onBack,
            onGoHome = onGoHome,
            onRetry = {
                repository.clearInsightsCache()
                reloadKey++
            }
        )
        return
    }
    val movies = loaded
    if (movies == null) {
        val base = if (s.isEnglish) "Building museum timeline…" else "Construyendo línea del tiempo…"
        CinefinLoadingView(if (progressText.isNotEmpty()) "$base ($progressText)" else base)
        return
    }
    val eras = remember(s.isEnglish) {
        listOf(
            CinemaEra("1895–1929", 1895, 1929, if (s.isEnglish) "Origins & Silent Era" else "Orígenes y Cine Mudo", if (s.isEnglish) "Pure visual grammar before sound" else "La gramática pura de la imagen"),
            CinemaEra("1930–1949", 1930, 1949, if (s.isEnglish) "Golden Age & Classics" else "Época Dorada y Clásico", if (s.isEnglish) "Studios, noir and poetic realism" else "Grandes estudios, noir y realismo poético"),
            CinemaEra("1950–1959", 1950, 1959, if (s.isEnglish) "Neorealism & Modernity" else "Neorrealismo y Modernidad", if (s.isEnglish) "New masters out on the streets" else "La cámara sale a la calle"),
            CinemaEra("1960–1969", 1960, 1969, if (s.isEnglish) "Nouvelle Vague & New Waves" else "Nouvelle Vague y Nuevos Cines", if (s.isEnglish) "Rupture and global revolution" else "Ruptura formal y revolución global"),
            CinemaEra("1970–1979", 1970, 1979, if (s.isEnglish) "New Hollywood & Auteurs" else "Nuevo Hollywood y Autoría", if (s.isEnglish) "Personal epics and dark masterpieces" else "Obras personales y crudeza"),
            CinemaEra("1980–1999", 1980, 1999, if (s.isEnglish) "End of Century & Global" else "Fin de Siglo y Cine Global", if (s.isEnglish) "Indie boom, Asia and postmodernism" else "Cine independiente, Asia y posmodernidad"),
            CinemaEra("2000–2099", 2000, 2099, if (s.isEnglish) "21st Century" else "Siglo XXI y Contemporáneo", if (s.isEnglish) "Digital era and new voices" else "Era digital, festivales y nuevas miradas")
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(CinefinColors.Background),
        contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            ExplorerHeader(
                title = title,
                eyebrow = "1895 → ${Calendar.getInstance().get(Calendar.YEAR)} · ${movies.size} ${if (s.isEnglish) "FILMS" else "PELÍCULAS"}",
                onBack = onBack,
                onGoHome = onGoHome,
                onReindex = { forceFullNext = true; reloadKey++ },
                lastSyncAt = lastSyncAt
            )
        }
        if (movies.isEmpty()) {
            item {
                Text(
                    if (s.isEnglish) "No movies found in your library." else "No se encontraron películas en tu biblioteca.",
                    color = CinefinColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
            }
        } else {
            items(eras, key = { it.years }) { era ->
                val list = remember(movies, era) { movies.filter { (it.productionYear ?: 0) in era.min..era.max } }
                val watched = list.count { it.isPlayed }
                val top = remember(list) { list.sortedByDescending { it.communityRating ?: 0f }.take(12) }
                val pct = (if (list.isEmpty()) 0f else watched.toFloat() / list.size).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 42.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${era.years}  ·  $watched / ${list.size} ${if (s.isEnglish) "WATCHED" else "VISTAS"} (${(pct * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                        Text(era.title, style = MaterialTheme.typography.headlineSmall, color = CinefinColors.TextPrimary)
                        Text(era.subtitle, style = MaterialTheme.typography.bodySmall, color = CinefinColors.TextSecondary)
                        Spacer(Modifier.height(2.dp))
                        Box(modifier = Modifier.width(340.dp).height(5.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(99.dp))) {
                            Box(modifier = Modifier.fillMaxWidth(pct).height(5.dp).background(CinefinColors.AccentFocus, RoundedCornerShape(99.dp)))
                        }
                    }
                    if (top.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(top, key = { "${era.years}_${it.id}" }) { m ->
                                CinefinPosterCard(item = m, imageUrl = repository.primaryImageUrl(m, 340), onClick = { onOpenItem(m) })
                            }
                        }
                    }
                }
            }
        }
    }
}
