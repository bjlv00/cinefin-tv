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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
    onOpenPerson: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val session by repository.sessionFlow.collectAsState()
    var item by remember { mutableStateOf<BaseItemDto?>(null) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var showTrailer by remember { mutableStateOf(false) }
    var collections by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var moreByDirector by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var directorForRow by remember { mutableStateOf<Pair<String, String>?>(null) }
    var filmAffinityRating by remember { mutableStateOf<String?>(null) }
    var similar by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var seasons by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSeason by remember { mutableStateOf<BaseItemDto?>(null) }
    var episodes by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            repository.getItemDetail(itemId)
                .onSuccess { dto ->
                    item = dto
                    selectedSourceId = dto.mediaSources.firstOrNull()?.id
                    collections = repository.getCollectionsForItem(itemId).getOrDefault(emptyList())
                    similar = repository.getSimilarItems(itemId).getOrDefault(emptyList())

                    val mainDirector = dto.directors.firstOrNull()
                    if (mainDirector != null && mainDirector.id.isNotBlank()) {
                        directorForRow = mainDirector.id to mainDirector.name
                        moreByDirector = repository.getItemsByPerson(mainDirector.id)
                            .getOrDefault(emptyList())
                            .filter { it.id != dto.id }
                            .take(18)
                    } else {
                        directorForRow = null
                        moreByDirector = emptyList()
                    }

                    // Load FilmAffinity rating asynchronously without blocking the detail screen
                    val imdbId = dto.providerIds.entries.firstOrNull { it.key.equals("Imdb", ignoreCase = true) }?.value
                    val faId = dto.providerIds.entries.firstOrNull { it.key.equals("FilmAffinity", ignoreCase = true) }?.value
                    if (!imdbId.isNullOrBlank() || !faId.isNullOrBlank()) {
                        scope.launch {
                            filmAffinityRating = ExternalRatings.getFilmAffinityRating(imdbId, faId)
                        }
                    }
                    if (dto.isSeries) {
                        val sList = repository.getSeasons(dto.id).getOrDefault(emptyList())
                        seasons = sList
                        val initial = sList.firstOrNull()
                        selectedSeason = initial
                        if (initial != null) {
                            episodes = repository.getEpisodes(dto.id, initial.id).getOrDefault(emptyList())
                        }
                    }
                }
                .onFailure { err -> error = err.message ?: "Error al cargar la ficha" }
            isLoading = false
        }
    }

    LaunchedEffect(itemId) { load() }

    LaunchedEffect(selectedSeason) {
        val s = selectedSeason
        val dto = item
        if (s != null && dto != null && dto.isSeries) {
            episodes = repository.getEpisodes(dto.id, s.id).getOrDefault(emptyList())
        }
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 26.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(30.dp)
        ) {
            item(key = "top_back") {
                Box(modifier = Modifier.padding(horizontal = 42.dp)) {
                    CinefinButton(
                        text = s.back,
                        icon = Icons.Rounded.ArrowBack,
                        primary = false,
                        onClick = onBack
                    )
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
                                val nextEp = episodes.firstOrNull { !it.isPlayed } ?: episodes.firstOrNull()
                                if (nextEp != null) {
                                    val epLabel = "T${nextEp.parentIndexNumber ?: 1}·E${nextEp.indexNumber ?: 1}"
                                    CinefinButton(
                                        text = if (nextEp.resumePositionMs > 30_000L)
                                            "Continuar en español ($epLabel)"
                                        else "En español ($epLabel)",
                                        icon = Icons.Rounded.PlayArrow,
                                        primary = true,
                                        onClick = { onPlay(nextEp, nextEp.resumePositionMs, AudioMode.SPANISH_AUDIO, null) }
                                    )
                                    CinefinButton(
                                        text = "Con subtítulos",
                                        icon = Icons.Rounded.Subtitles,
                                        primary = false,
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
                                    onClick = { onPlay(dto, startPos, AudioMode.SPANISH_AUDIO, selectedSourceId) }
                                )
                                CinefinButton(
                                    text = s.playWithSubs,
                                    icon = Icons.Rounded.Subtitles,
                                    primary = false,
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

            // Seasons & Episodes (Series)
            if (dto.isSeries && seasons.isNotEmpty()) {
                item(key = "seasons") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = "Episodios",
                            eyebrow = "TEMPORADAS",
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(seasons, key = { it.id }) { season ->
                                CinefinFilterChip(
                                    label = season.name,
                                    selected = selectedSeason?.id == season.id,
                                    onClick = { selectedSeason = season }
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(episodes, key = { it.id }) { ep ->
                                CinefinLandscapeCard(
                                    item = ep,
                                    imageUrl = repository.thumbOrBackdropUrl(ep, maxWidth = 640),
                                    badgeText = if (ep.isPlayed) "VISTO" else null,
                                    subtitleOverride = listOfNotNull(
                                        ep.indexNumber?.let { "Ep. $it" },
                                        ep.formattedRuntime
                                    ).joinToString(" · "),
                                    onClick = { onPlay(ep, ep.resumePositionMs, AudioMode.SPANISH_AUDIO, null) }
                                )
                            }
                        }
                    }
                }
            }

            // Cast & Crew
            if (dto.cast.isNotEmpty()) {
                item(key = "cast") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.castTitle,
                            eyebrow = if (s.isEnglish) "ACTORS" else "INTÉRPRETES",
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 42.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(dto.cast.take(20), key = { "${it.id}_${it.role}" }) { person ->
                                CinefinPersonCard(
                                    name = person.name,
                                    role = person.role,
                                    imageUrl = repository.personImageUrl(person.id, person.primaryImageTag),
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
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.similarTitle,
                            eyebrow = s.similarEyebrow,
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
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
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = "${s.moreByDirector} ${dirInfo.second}",
                            eyebrow = s.moreByDirectorEyebrow,
                            actionLabel = s.viewFilmography,
                            onActionClick = { onOpenPerson(dirInfo.first, dirInfo.second) },
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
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
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CinefinSectionHeader(
                            title = s.inCollectionsTitle,
                            eyebrow = s.collectionsTitle.uppercase(),
                            modifier = Modifier.padding(horizontal = 42.dp)
                        )
                        LazyRow(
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
