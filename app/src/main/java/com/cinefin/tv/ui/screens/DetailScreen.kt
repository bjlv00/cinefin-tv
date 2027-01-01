package com.cinefin.tv.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.ExternalRatings
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.formatEndsAtTime
import java.net.URLEncoder
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLandscapeCard
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPersonCard
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.navigation.AudioMode
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    itemId: String,
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onPlay: (BaseItemDto, Long, AudioMode, String?) -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenCollection: (BaseItemDto) -> Unit,
    onOpenPerson: (String, String) -> Unit,
    onGoHome: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val session by repository.sessionFlow.collectAsState()
    var item by remember { mutableStateOf<BaseItemDto?>(null) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var showTrailer by remember { mutableStateOf(false) }
    var showSyncPlay by remember { mutableStateOf(false) }
    val playEsFocus = remember { FocusRequester() }
    val playSubsFocus = remember { FocusRequester() }
    val backBtnFocus = remember { FocusRequester() }
    var initialFocusDone by remember(itemId) { mutableStateOf(false) }
    var collections by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var moreByDirector by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var directorForRow by remember { mutableStateOf<Pair<String, String>?>(null) }
    var filmAffinityRating by remember { mutableStateOf<String?>(null) }
    var similar by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var specialFeatures by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var dynamicAccentColor by remember(itemId) { mutableStateOf<Color?>(null) }
    var seasons by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var allEpisodes by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSeasonKey by remember { mutableStateOf<String?>(null) } // season.id or "S<num>" or "ALL"
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingSeries by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun seasonKeyForEpisode(ep: BaseItemDto, sList: List<BaseItemDto>): String {
        val byId = ep.seasonId?.takeIf { sid -> sList.any { it.id == sid } }
        if (byId != null) return byId
        val num = ep.parentIndexNumber ?: 1
        val byNum = sList.firstOrNull { (it.indexNumber ?: 1) == num }?.id
        return byNum ?: "S$num"
    }

    val effectiveSeasons = remember(seasons, allEpisodes) {
        if (seasons.isNotEmpty()) {
            seasons.map { it.id to it.name }
        } else {
            allEpisodes
                .mapNotNull { it.parentIndexNumber }
                .distinct()
                .sorted()
                .map { n -> "S$n" to if (n == 0) "Especiales" else "Temporada $n" }
        }
    }

    val episodesBySeason = remember(effectiveSeasons, allEpisodes, seasons) {
        val map = LinkedHashMap<String, List<BaseItemDto>>()
        effectiveSeasons.forEach { (k, _) -> map[k] = emptyList() }
        allEpisodes.groupBy { seasonKeyForEpisode(it, seasons) }.forEach { (k, eps) ->
            map[k] = eps.sortedWith(compareBy<BaseItemDto> { it.parentIndexNumber ?: 0 }.thenBy { it.indexNumber ?: 0 })
        }
        map
    }

    val visibleEpisodes = remember(selectedSeasonKey, episodesBySeason, allEpisodes) {
        when (selectedSeasonKey) {
            "ALL" -> allEpisodes.sortedWith(compareBy<BaseItemDto> { it.parentIndexNumber ?: 0 }.thenBy { it.indexNumber ?: 0 })
            null -> emptyList()
            else -> episodesBySeason[selectedSeasonKey].orEmpty()
        }
    }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getItemDetail(itemId)
                .onSuccess { dto ->
                    item = dto
                    selectedSourceId = dto.mediaSources.firstOrNull()?.id
                    isLoading = false

                    // Fetch FilmAffinity rating asynchronously without blocking
                    val imdbId = dto.providerIds.entries.firstOrNull { it.key.equals("Imdb", ignoreCase = true) }?.value
                    val faId = dto.providerIds.entries.firstOrNull { it.key.equals("FilmAffinity", ignoreCase = true) }?.value
                    if (!imdbId.isNullOrBlank() || !faId.isNullOrBlank()) {
                        scope.launch {
                            filmAffinityRating = ExternalRatings.getFilmAffinityRating(imdbId, faId)
                        }
                    }

                    // For Series: fetch seasons + ALL episodes in parallel in one single batch call (0ms tab switching!)
                    if (dto.isSeries) {
                        isLoadingSeries = true
                        scope.launch {
                            coroutineScope {
                                val sDef = async { repository.getSeasons(dto.id).getOrDefault(emptyList()) }
                                val epDef = async { repository.getEpisodes(dto.id, seasonId = null).getOrDefault(emptyList()) }
                                val sList = sDef.await()
                                val epList = epDef.await().sortedWith(
                                    compareBy<BaseItemDto> { it.parentIndexNumber ?: 0 }.thenBy { it.indexNumber ?: 0 }
                                )
                                seasons = sList
                                allEpisodes = epList
                                val nextEp = epList.firstOrNull { !it.isPlayed } ?: epList.firstOrNull()
                                selectedSeasonKey = when {
                                    nextEp != null -> seasonKeyForEpisode(nextEp, sList)
                                    sList.isNotEmpty() -> sList.first().id
                                    epList.isNotEmpty() -> "S${epList.first().parentIndexNumber ?: 1}"
                                    else -> null
                                }
                                isLoadingSeries = false
                            }
                        }
                    }

                    // Fetch secondary strips in parallel without blocking header/episodes
                    scope.launch {
                        similar = repository.getSimilarItems(itemId).getOrDefault(emptyList())
                    }
                    scope.launch {
                        specialFeatures = repository.getSpecialFeatures(itemId).getOrDefault(emptyList())
                    }
                    scope.launch {
                        collections = repository.getCollectionsForItem(itemId).getOrDefault(emptyList())
                    }
                    val mainDirector = dto.directors.firstOrNull()
                    if (mainDirector != null && mainDirector.id.isNotBlank()) {
                        directorForRow = mainDirector.id to mainDirector.name
                        scope.launch {
                            moreByDirector = repository.getItemsByPerson(mainDirector.id)
                                .getOrDefault(emptyList())
                                .filter { it.id != dto.id }
                                .take(24)
                        }
                    } else {
                        directorForRow = null
                        moreByDirector = emptyList()
                    }
                }
                .onFailure { err ->
                    error = err.message ?: "Error al cargar la ficha"
                    isLoading = false
                }
        }
    }

    LaunchedEffect(itemId) { load() }

    // Smart initial focus: Movie -> Play in Spanish; non-Spanish Series -> Play with Subtitles; 0-episode fallback -> Back
    LaunchedEffect(item?.id, allEpisodes.size, isLoadingSeries) {
        val dtoNow = item ?: return@LaunchedEffect
        if (initialFocusDone) return@LaunchedEffect
        if (dtoNow.isSeries && allEpisodes.isEmpty() && isLoadingSeries) return@LaunchedEffect
        val isSpanish = dtoNow.productionLocations.any {
            val l = it.lowercase()
            l.contains("spain") || l.contains("españa") || l.contains("mexico") ||
                l.contains("méxico") || l.contains("argentina")
        }
        val target = when {
            dtoNow.isSeries && allEpisodes.isEmpty() -> backBtnFocus
            dtoNow.isSeries && !isSpanish -> playSubsFocus
            else -> playEsFocus
        }
        kotlinx.coroutines.delay(90)
        runCatching { target.requestFocus() }
        initialFocusDone = true
    }

    if (isLoading && item == null) {
        CinefinLoadingView("Abriendo ficha…")
        return
    }
    if (error != null && item == null) {
        CinefinErrorView(error ?: "Error", onRetry = { load() })
        return
    }

    val dto = item ?: return
    val backdropUrl = repository.backdropImageUrl(dto, maxWidth = 1920)
    val posterUrl = repository.primaryImageUrl(dto, maxWidth = 520)

    LaunchedEffect(posterUrl, backdropUrl, session.dynamicAccent) {
        if (!session.dynamicAccent) { dynamicAccentColor = null; return@LaunchedEffect }
        val srcUrl = posterUrl ?: backdropUrl ?: return@LaunchedEffect
        val sampled = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val loader = coil.ImageLoader(context)
                val req = coil.request.ImageRequest.Builder(context)
                    .data(srcUrl)
                    .size(48, 48)
                    .allowHardware(false)
                    .build()
                val bmp = (loader.execute(req).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                var rSum = 0.0; var gSum = 0.0; var bSum = 0.0; var wSum = 0.0
                for (y in 0 until bmp.height step 2) {
                    for (x in 0 until bmp.width step 2) {
                        val px = bmp.getPixel(x, y)
                        val r = android.graphics.Color.red(px)
                        val g = android.graphics.Color.green(px)
                        val b = android.graphics.Color.blue(px)
                        val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
                        val sat = if (mx > 0) (mx - mn).toDouble() / mx else 0.0
                        val lum = (r + g + b) / 3.0
                        val w = if (lum in 28.0..235.0) (0.4 + sat * 2.5) else 0.05
                        rSum += r * w; gSum += g * w; bSum += b * w; wSum += w
                    }
                }
                if (wSum > 0) Color((rSum / wSum).toInt().coerceIn(0, 255), (gSum / wSum).toInt().coerceIn(0, 255), (bSum / wSum).toInt().coerceIn(0, 255))
                else null
            }.getOrNull()
        }
        dynamicAccentColor = sampled
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinefinColors.Background)
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to CinefinColors.Background.copy(alpha = 0.25f),
                            0.65f to CinefinColors.Background.copy(alpha = 0.85f),
                            1.0f to CinefinColors.Background
                        )
                    )
            )
        }
        dynamicAccentColor?.let { tint ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(tint.copy(alpha = 0.30f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(320f, 220f),
                            radius = 780f
                        )
                    )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(30.dp)
        ) {
            item(key = "top_back") {
                Row(
                    modifier = Modifier.padding(horizontal = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CinefinButton(
                        text = s.back,
                        icon = Icons.Rounded.ArrowBack,
                        primary = false,
                        modifier = Modifier.focusRequester(backBtnFocus),
                        onClick = onBack
                    )
                    CinefinButton(
                        text = if (s.isEnglish) "Home" else "Inicio",
                        icon = Icons.Rounded.Home,
                        primary = false,
                        onClick = onGoHome
                    )
                    if (dto.isEpisode && !dto.seriesId.isNullOrBlank()) {
                        CinefinButton(
                            text = if (s.isEnglish) {
                                dto.seriesName?.let { "Full series: $it" } ?: "Go to full series"
                            } else {
                                dto.seriesName?.let { "Ver serie completa: $it" } ?: "Ver toda la serie"
                            },
                            icon = Icons.Rounded.Tv,
                            primary = true,
                            onClick = {
                                onOpenItem(
                                    BaseItemDto(
                                        id = dto.seriesId,
                                        name = dto.seriesName ?: "Serie",
                                        type = "Series"
                                    )
                                )
                            }
                        )
                    }
                }
            }

            item(key = "hero_detail") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(34.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Poster
                    Box(
                        modifier = Modifier
                            .width(210.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CinefinColors.SurfaceElevated)
                            .border(1.dp, CinefinColors.Border, RoundedCornerShape(8.dp))
                    ) {
                        if (!posterUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = dto.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Editorial metadata column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (dto.genres.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                dto.genres.take(4).forEach { genre ->
                                    Text(
                                        text = genre.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinefinColors.Accent,
                                        modifier = Modifier
                                            .background(CinefinColors.AccentSoft, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = dto.displayTitle,
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                            color = CinefinColors.TextPrimary
                        )

                        if (!dto.originalTitle.isNullOrBlank() &&
                            !dto.originalTitle.equals(dto.name, ignoreCase = true)
                        ) {
                            Text(
                                text = dto.originalTitle,
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = CinefinColors.TextMuted
                            )
                        }

                        // Metadata strip + IMDb / Rotten Tomatoes / FilmAffinity ratings
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val meta = listOfNotNull(
                                dto.productionYear?.toString(),
                                dto.countryLabel,
                                dto.formattedRuntime,
                                dto.officialRating
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CinefinColors.TextPrimary.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            dto.runtimeMinutes?.let { mins ->
                                val remMins = if (dto.resumePositionMs > 30_000L && !dto.isPlayed) {
                                    ((mins * 60_000L - dto.resumePositionMs).coerceAtLeast(60_000L) / 60_000L).toInt()
                                } else mins
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(CinefinColors.SurfaceElevated, RoundedCornerShape(4.dp))
                                        .border(0.75.dp, CinefinColors.Border, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = CinefinColors.Accent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${s.endsAt} ${formatEndsAtTime(remMins)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                        color = CinefinColors.TextSecondary
                                    )
                                }
                            }
                            dto.communityRating?.takeIf { it > 0f }?.let { r ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(CinefinColors.SurfaceElevated, RoundedCornerShape(4.dp))
                                        .border(0.75.dp, CinefinColors.Border, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "IMDb",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = CinefinColors.TextMuted
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = CinefinColors.Gold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = String.format("%.1f", r),
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = CinefinColors.TextPrimary
                                    )
                                }
                            }
                            dto.criticRating?.takeIf { it > 0f }?.let { rt ->
                                val rtInt = rt.toInt()
                                val rtColor = if (rtInt >= 60) CinefinColors.Danger else CinefinColors.TextSecondary
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(CinefinColors.SurfaceElevated, RoundedCornerShape(4.dp))
                                        .border(0.75.dp, CinefinColors.Border, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "RT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = rtColor
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "$rtInt%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = CinefinColors.TextPrimary
                                    )
                                }
                            }
                            filmAffinityRating?.let { fa ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(CinefinColors.SurfaceElevated, RoundedCornerShape(4.dp))
                                        .border(0.75.dp, CinefinColors.Accent.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "FA",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = CinefinColors.Accent
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = fa,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = CinefinColors.TextPrimary
                                    )
                                }
                            }
                        }

                        // Subtle award badges detected in tags/synopsis
                        val awardBadges = remember(dto.id, dto.tags, dto.overview, dto.taglines) {
                            extractAwardBadges(dto)
                        }
                        if (awardBadges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                awardBadges.forEach { badge ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .background(CinefinColors.AccentSoft, RoundedCornerShape(4.dp))
                                            .border(0.75.dp, CinefinColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = CinefinColors.Gold,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = CinefinColors.AccentFocus
                                        )
                                    }
                                }
                            }
                        }

                        // Clickable Series link for Episodes
                        if (dto.isEpisode && !dto.seriesId.isNullOrBlank()) {
                            CinefinFilterChip(
                                label = "↗ ${dto.seriesName ?: "Serie"}${dto.parentIndexNumber?.let { " · T$it" } ?: ""}${dto.indexNumber?.let { "·E$it" } ?: ""}",
                                selected = true,
                                onClick = {
                                    onOpenItem(
                                        BaseItemDto(
                                            id = dto.seriesId,
                                            name = dto.seriesName ?: "Serie",
                                            type = "Series"
                                        )
                                    )
                                }
                            )
                        }

                        // Clickable Directors
                        if (dto.directors.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = s.directedBy,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CinefinColors.TextMuted,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                dto.directors.forEach { dir ->
                                    CinefinFilterChip(
                                        label = dir.name,
                                        selected = false,
                                        onClick = { onOpenPerson(dir.id, dir.name) }
                                    )
                                }
                            }
                        }

                        // Synopsis
                        if (!dto.overview.isNullOrBlank()) {
                            Text(
                                text = dto.overview,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                                color = CinefinColors.TextSecondary,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Audio / Subtitle tracks summary
                        val activeSource = dto.mediaSources.firstOrNull { it.id == selectedSourceId }
                            ?: dto.mediaSources.firstOrNull()
                        val streams = activeSource?.mediaStreams.orEmpty().ifEmpty { dto.mediaStreams }
                        val audioLangs = streams.filter { it.type.equals("Audio", true) }
                            .mapNotNull { it.displayLanguage ?: it.language?.uppercase() }
                            .distinct()
                        val subLangs = streams.filter { it.type.equals("Subtitle", true) }
                            .mapNotNull { it.displayLanguage ?: it.language?.uppercase() }
                            .distinct()

                        if (audioLangs.isNotEmpty() || subLangs.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                if (audioLangs.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VolumeUp,
                                            contentDescription = null,
                                            tint = CinefinColors.TextMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = audioLangs.take(4).joinToString(", "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CinefinColors.TextSecondary
                                        )
                                    }
                                }
                                if (subLangs.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Subtitles,
                                            contentDescription = null,
                                            tint = CinefinColors.TextMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = subLangs.take(4).joinToString(", "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CinefinColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Version selector if multiple copies exist
                        if (dto.mediaSources.size > 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "VERSIÓN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinefinColors.Accent
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(dto.mediaSources, key = { it.id }) { src ->
                                        CinefinFilterChip(
                                            label = src.summaryLabel,
                                            selected = (selectedSourceId ?: dto.mediaSources.first().id) == src.id,
                                            onClick = { selectedSourceId = src.id }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Action buttons
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (dto.isSeries) {
                                val nextEp = allEpisodes.firstOrNull { !it.isPlayed } ?: allEpisodes.firstOrNull()
                                if (nextEp != null) {
                                    val epLabel = "T${nextEp.parentIndexNumber ?: 1}·E${nextEp.indexNumber ?: 1}"
                                    CinefinButton(
                                        text = if (nextEp.resumePositionMs > 30_000L)
                                            "Continuar en español ($epLabel)"
                                        else if (s.isEnglish) "Play ($epLabel)" else "Reproducir ($epLabel)",
                                        icon = Icons.Rounded.PlayArrow,
                                        primary = true,
                                        modifier = Modifier.focusRequester(playEsFocus),
                                        onClick = { onPlay(nextEp, nextEp.resumePositionMs, AudioMode.SPANISH_AUDIO, null) }
                                    )
                                    CinefinButton(
                                        text = s.playWithSubs,
                                        icon = Icons.Rounded.Subtitles,
                                        primary = false,
                                        modifier = Modifier.focusRequester(playSubsFocus),
                                        onClick = { onPlay(nextEp, nextEp.resumePositionMs, AudioMode.WITH_SPANISH_SUBS, null) }
                                    )
                                }
                            } else {
                                val resumable = dto.resumePositionMs > 30_000L && !dto.isPlayed
                                val startPos = if (resumable) dto.resumePositionMs else 0L
                                CinefinButton(
                                    text = if (resumable) "${s.continueWatchingLabel} · ${dto.formattedRemaining ?: ""}".trimEnd(' ', '·')
                                    else s.playSpanish,
                                    icon = Icons.Rounded.PlayArrow,
                                    primary = true,
                                    modifier = Modifier.focusRequester(playEsFocus),
                                    onClick = { onPlay(dto, startPos, AudioMode.SPANISH_AUDIO, selectedSourceId) }
                                )
                                CinefinButton(
                                    text = s.playWithSubs,
                                    icon = Icons.Rounded.Subtitles,
                                    primary = false,
                                    modifier = Modifier.focusRequester(playSubsFocus),
                                    onClick = { onPlay(dto, startPos, AudioMode.WITH_SPANISH_SUBS, selectedSourceId) }
                                )
                                if (resumable) {
                                    CinefinButton(
                                        text = s.fromStart,
                                        icon = Icons.Rounded.Replay,
                                        primary = false,
                                        onClick = { onPlay(dto, 0L, AudioMode.DEFAULT, selectedSourceId) }
                                    )
                                }
                            }

                            // In-app Trailer player (resolves direct Jellyfin trailer or searches YouTube)
                            CinefinButton(
                                text = s.trailer,
                                icon = Icons.Rounded.SmartDisplay,
                                primary = false,
                                onClick = { showTrailer = true }
                            )

                            CinefinButton(
                                text = if (s.isEnglish) "Watch together" else "Ver en grupo",
                                icon = Icons.Rounded.Groups,
                                primary = false,
                                onClick = { showSyncPlay = true }
                            )

                            val inWatchlist = dto.id in session.watchlistIds
                            CinefinButton(
                                text = if (inWatchlist) s.inWatchlist else s.watchLater,
                                icon = if (inWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                primary = false,
                                onClick = { repository.prefs.toggleWatchlist(dto.id) }
                            )

                            CinefinButton(
                                text = if (dto.isFavorite) s.inFavorites else s.favorite,
                                icon = if (dto.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                primary = false,
                                onClick = {
                                    scope.launch {
                                        repository.toggleFavorite(dto.id, dto.isFavorite).onSuccess { newFav ->
                                            item = dto.copy(
                                                userData = (dto.userData ?: com.cinefin.tv.data.model.UserItemDataDto())
                                                    .copy(isFavorite = newFav)
                                            )
                                        }
                                    }
                                }
                            )

                            CinefinButton(
                                text = if (dto.isPlayed) s.watched else s.markWatched,
                                icon = Icons.Rounded.CheckCircle,
                                primary = false,
                                onClick = {
                                    scope.launch {
                                        repository.togglePlayed(dto.id, dto.isPlayed).onSuccess { newPlayed ->
                                            item = dto.copy(
                                                userData = (dto.userData ?: com.cinefin.tv.data.model.UserItemDataDto())
                                                    .copy(played = newPlayed)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // #1 Double Feature (Movies)
            if (dto.isMovie) {
                val doubleFeature = similar.firstOrNull { it.isMovie && !it.isPlayed }
                    ?: moreByDirector.firstOrNull { it.isMovie && !it.isPlayed }
                    ?: similar.firstOrNull { it.isMovie }
                if (doubleFeature != null) {
                    item(key = "double_feature") {
                        val totalMins = (dto.runtimeMinutes ?: 0) + (doubleFeature.runtimeMinutes ?: 0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 42.dp)
                                .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                                .border(1.dp, CinefinColors.Accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            val dfPoster = repository.primaryImageUrl(doubleFeature, maxWidth = 220)
                            if (!dfPoster.isNullOrBlank()) {
                                AsyncImage(
                                    model = dfPoster,
                                    contentDescription = doubleFeature.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (s.isEnglish) "SUGGESTED DOUBLE FEATURE" else "DOBLE SESIÓN SUGERIDA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinefinColors.Accent
                                )
                                Text(
                                    text = "${dto.name} + ${doubleFeature.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CinefinColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dfMeta = listOfNotNull(
                                    doubleFeature.productionYear?.toString(),
                                    doubleFeature.countryLabel,
                                    if (totalMins > 0) "${totalMins / 60}h ${totalMins % 60}m · ${if (s.isEnglish) "Both end at" else "Terminan juntas a las"} ${formatEndsAtTime(totalMins)}" else null
                                ).joinToString(" · ")
                                if (dfMeta.isNotBlank()) {
                                    Text(dfMeta, style = MaterialTheme.typography.bodyMedium, color = CinefinColors.AccentFocus)
                                }
                            }
                            CinefinButton(
                                text = if (s.isEnglish) "Details" else "Ver ficha",
                                primary = false,
                                onClick = { onOpenItem(doubleFeature) }
                            )
                        }
                    }
                }
            }

            // Seasons & Episodes (Series) — single fast batch load, instant 0ms switching, all seasons & episodes
            if (dto.isSeries) {
                item(key = "seasons") {
                    val seasonTabsState = rememberLazyListState()
                    val epRowState = rememberLazyListState()
                    val totalWatched = remember(allEpisodes) { allEpisodes.count { it.isPlayed } }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = if (s.isEnglish) "Seasons & episodes" else "Temporadas y episodios",
                            eyebrow = when {
                                isLoadingSeries -> if (s.isEnglish) "LOADING EPISODES…" else "CARGANDO EPISODIOS…"
                                effectiveSeasons.isNotEmpty() -> "${effectiveSeasons.size} ${if (s.isEnglish) "SEASONS" else "TEMPORADAS"} · ${allEpisodes.size} EP. · $totalWatched ${if (s.isEnglish) "WATCHED" else "VISTOS"}"
                                else -> "SERIES"
                            },
                            actionLabel = if (selectedSeasonKey != null && selectedSeasonKey != "ALL" && visibleEpisodes.isNotEmpty()) {
                                val allSeasonPlayed = visibleEpisodes.all { it.isPlayed }
                                if (allSeasonPlayed) (if (s.isEnglish) "Mark season unwatched" else "Marcar temp. no vista")
                                else (if (s.isEnglish) "Mark season watched" else "Marcar temp. vista")
                            } else null,
                            onActionClick = if (selectedSeasonKey != null && selectedSeasonKey != "ALL" && visibleEpisodes.isNotEmpty()) ({
                                val targets = visibleEpisodes
                                val allSeasonPlayed = targets.all { it.isPlayed }
                                scope.launch {
                                    coroutineScope {
                                        targets.map { ep ->
                                            async { repository.togglePlayed(ep.id, allSeasonPlayed) }
                                        }.forEach { it.await() }
                                    }
                                    val ids = targets.map { it.id }.toSet()
                                    allEpisodes = allEpisodes.map { ep ->
                                        if (ep.id in ids) ep.copy(userData = (ep.userData ?: com.cinefin.tv.data.model.UserItemDataDto()).copy(played = !allSeasonPlayed))
                                        else ep
                                    }
                                }
                            }) else null,
                            onScrollLeft = if (visibleEpisodes.isNotEmpty()) ({ scope.launch { epRowState.animateScrollBy(-680f) } }) else null,
                            onScrollRight = if (visibleEpisodes.isNotEmpty()) ({ scope.launch { epRowState.animateScrollBy(680f) } }) else null,
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        // #7 Prominent Next Episode banner on Series
                        val nextEpBanner = remember(allEpisodes) { allEpisodes.firstOrNull { !it.isPlayed } ?: allEpisodes.firstOrNull() }
                        if (nextEpBanner != null && !isLoadingSeries) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 42.dp)
                                    .background(CinefinColors.Surface, RoundedCornerShape(10.dp))
                                    .border(1.dp, CinefinColors.Accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = if (s.isEnglish) "NEXT EPISODE" else "PRÓXIMO EPISODIO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinefinColors.Accent
                                    )
                                    Text(
                                        text = "T${nextEpBanner.parentIndexNumber ?: 1}·E${nextEpBanner.indexNumber ?: 1} — ${nextEpBanner.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CinefinColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                CinefinButton(
                                    text = if (nextEpBanner.resumePositionMs > 30_000L) s.continueWatchingLabel else s.play,
                                    icon = Icons.Rounded.PlayArrow,
                                    primary = true,
                                    onClick = { onPlay(nextEpBanner, nextEpBanner.resumePositionMs, AudioMode.DEFAULT, null) }
                                )
                            }
                        }
                        if (isLoadingSeries && allEpisodes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 42.dp, vertical = 18.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = if (s.isEnglish) "Loading all seasons and episodes…" else "Cargando todas las temporadas y capítulos…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CinefinColors.TextSecondary
                                )
                            }
                        } else if (effectiveSeasons.isNotEmpty()) {
                            LazyRow(
                                state = seasonTabsState,
                                contentPadding = PaddingValues(horizontal = 42.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(effectiveSeasons, key = { it.first }) { (sKey, sName) ->
                                    val sEps = episodesBySeason[sKey].orEmpty()
                                    val sWatched = sEps.count { it.isPlayed }
                                    val countTag = if (sEps.isNotEmpty()) " ($sWatched/${sEps.size})" else ""
                                    CinefinFilterChip(
                                        label = "$sName$countTag",
                                        selected = selectedSeasonKey == sKey,
                                        onClick = { selectedSeasonKey = sKey }
                                    )
                                }
                                if (effectiveSeasons.size > 1 && allEpisodes.isNotEmpty()) {
                                    item(key = "ALL") {
                                        CinefinFilterChip(
                                            label = if (s.isEnglish) "All (${allEpisodes.size})" else "Todas (${allEpisodes.size})",
                                            selected = selectedSeasonKey == "ALL",
                                            onClick = { selectedSeasonKey = "ALL" }
                                        )
                                    }
                                }
                            }
                            if (visibleEpisodes.isNotEmpty()) {
                                LazyRow(
                                    state = epRowState,
                                    contentPadding = PaddingValues(horizontal = 42.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(visibleEpisodes, key = { it.id }) { ep ->
                                        val code = if (selectedSeasonKey == "ALL") {
                                            "T${ep.parentIndexNumber ?: 1}·E${ep.indexNumber ?: 1}"
                                        } else {
                                            ep.indexNumber?.let { "Ep. $it" } ?: "Ep."
                                        }
                                        CinefinLandscapeCard(
                                            item = ep,
                                            imageUrl = repository.thumbOrBackdropUrl(ep, maxWidth = 640),
                                            badgeText = when {
                                                ep.isPlayed -> if (s.isEnglish) "WATCHED" else "VISTO"
                                                ep.resumePositionMs > 30_000L -> if (s.isEnglish) "RESUME" else "CONTINUAR"
                                                else -> code
                                            },
                                            subtitleOverride = listOfNotNull(
                                                code,
                                                ep.name.takeIf { it.isNotBlank() },
                                                ep.formattedRuntime
                                            ).joinToString(" · "),
                                            onClick = { onPlay(ep, ep.resumePositionMs, AudioMode.SPANISH_AUDIO, null) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Extras & SpecialFeatures (Criterion-style bonus content)
            if (specialFeatures.isNotEmpty()) {
                item(key = "special_features") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = if (s.isEnglish) "Extras & special features" else "Extras y contenido adicional",
                            eyebrow = "${specialFeatures.size} EXTRAS",
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(specialFeatures, key = { "sf_${it.id}" }) { extra ->
                                com.cinefin.tv.ui.components.CinefinLandscapeCard(
                                    item = extra,
                                    imageUrl = repository.backdropImageUrl(extra, maxWidth = 480)
                                        ?: repository.primaryImageUrl(extra, maxWidth = 480),
                                    subtitleOverride = extra.runtimeMinutes?.let { "$it min" } ?: "Extra",
                                    onClick = { onPlay(extra, 0L, AudioMode.DEFAULT, null) }
                                )
                            }
                        }
                    }
                }
            }

            // Cast & Crew (ALL cast members + horizontal scroll buttons)
            if (dto.cast.isNotEmpty()) {
                item(key = "cast") {
                    val castRowState = rememberLazyListState()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.castTitle,
                            eyebrow = "${dto.cast.size} ${if (s.isEnglish) "ACTORS" else "INTÉRPRETES"}",
                            onScrollLeft = { scope.launch { castRowState.animateScrollBy(-620f) } },
                            onScrollRight = { scope.launch { castRowState.animateScrollBy(620f) } },
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            state = castRowState,
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(dto.cast, key = { "${it.id}_${it.role}_${it.name}" }) { person ->
                                CinefinPersonCard(
                                    name = person.name,
                                    role = person.role,
                                    imageUrl = repository.personImageUrl(person.id, person.primaryImageTag),
                                    personId = person.id,
                                    onClick = { onOpenPerson(person.id, person.name) }
                                )
                            }
                        }
                    }
                }
            }

            // 1. Similar films (Afines)
            if (similar.isNotEmpty()) {
                item(key = "similar") {
                    val simRowState = rememberLazyListState()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.similarTitle,
                            eyebrow = s.similarEyebrow,
                            onScrollLeft = { scope.launch { simRowState.animateScrollBy(-620f) } },
                            onScrollRight = { scope.launch { simRowState.animateScrollBy(620f) } },
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            state = simRowState,
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(similar, key = { it.id }) { sim ->
                                CinefinPosterCard(
                                    item = sim,
                                    imageUrl = repository.primaryImageUrl(sim, maxWidth = 380),
                                    onClick = { onOpenItem(sim) }
                                )
                            }
                        }
                    }
                }
            }

            // 2. More films by the same director
            val dirInfo = directorForRow
            if (dirInfo != null && moreByDirector.isNotEmpty()) {
                item(key = "more_by_director") {
                    val dirRowState = rememberLazyListState()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = "${s.moreByDirector} ${dirInfo.second}",
                            eyebrow = s.moreByDirectorEyebrow,
                            actionLabel = s.viewFilmography,
                            onActionClick = { onOpenPerson(dirInfo.first, dirInfo.second) },
                            onScrollLeft = { scope.launch { dirRowState.animateScrollBy(-620f) } },
                            onScrollRight = { scope.launch { dirRowState.animateScrollBy(620f) } },
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            state = dirRowState,
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(moreByDirector, key = { "dir_${it.id}" }) { film ->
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

            // 3. Collections containing this film (last!)
            if (collections.isNotEmpty()) {
                item(key = "in_collections") {
                    val colRowState = rememberLazyListState()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.inCollectionsTitle,
                            eyebrow = s.collectionsTitle.uppercase(),
                            onScrollLeft = { scope.launch { colRowState.animateScrollBy(-620f) } },
                            onScrollRight = { scope.launch { colRowState.animateScrollBy(620f) } },
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            state = colRowState,
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(collections, key = { it.id }) { col ->
                                CinefinPosterCard(
                                    item = col,
                                    imageUrl = repository.primaryImageUrl(col, maxWidth = 380),
                                    width = 148.dp,
                                    onClick = { onOpenCollection(col) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTrailer) {
            TrailerPlayerOverlay(
                title = dto.name,
                year = dto.productionYear,
                director = dto.directors.firstOrNull()?.name,
                remoteTrailerUrls = dto.remoteTrailers.mapNotNull { it.url },
                onDismiss = { showTrailer = false }
            )
        }

        if (showSyncPlay) {
            SyncPlayDialog(
                repository = repository,
                onDismiss = { showSyncPlay = false }
            )
        }
    }
}

private fun extractAwardBadges(dto: BaseItemDto): List<String> {
    val haystack = buildString {
        append(dto.tags.joinToString(" "))
        append(" ")
        append(dto.taglines.joinToString(" "))
        append(" ")
        append(dto.overview.orEmpty())
    }.lowercase()

    if (haystack.isBlank()) return emptyList()

    val rules = listOf(
        "Palma de Oro" to listOf("palma de oro", "palme d'or", "palme dor"),
        "León de Oro" to listOf("león de oro", "leon de oro", "golden lion"),
        "Oso de Oro" to listOf("oso de oro", "golden bear"),
        "Concha de Oro" to listOf("concha de oro", "golden shell"),
        "Oscar" to listOf("premio oscar", "premios oscar", "óscar", "academy award", "ganadora del oscar", "ganador del oscar", "oscar a la mejor", "oscar al mejor"),
        "Goya" to listOf("premio goya", "premios goya", "ganadora del goya", "ganador del goya", "goya a la mejor", "goya al mejor"),
        "Globo de Oro" to listOf("globo de oro", "globos de oro", "golden globe"),
        "BAFTA" to listOf("bafta"),
        "César" to listOf("premio césar", "premios césar", "cesar award"),
        "Cannes" to listOf("festival de cannes", "cannes"),
        "Venecia" to listOf("festival de venecia", "mostra de venecia", "venice film festival"),
        "San Sebastián" to listOf("festival de san sebastián", "san sebastian", "donostia")
    )

    val matched = mutableListOf<String>()
    for ((label, patterns) in rules) {
        if (patterns.any { haystack.contains(it) }) {
            if (label == "Cannes" && matched.contains("Palma de Oro")) continue
            if (label == "Venecia" && matched.contains("León de Oro")) continue
            if (label == "San Sebastián" && matched.contains("Concha de Oro")) continue
            matched.add(label)
            if (matched.size >= 4) break
        }
    }
    return matched
}
