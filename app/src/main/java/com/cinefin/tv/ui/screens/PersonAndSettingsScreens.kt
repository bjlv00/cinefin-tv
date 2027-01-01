package com.cinefin.tv.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.annotation.ExperimentalCoilApi
import coil.compose.AsyncImage
import coil.imageLoader
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.cinefin.tv.BuildConfig
import com.cinefin.tv.data.api.AppReleaseInfo
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.api.GitHubUpdater
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinErrorView
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.components.CinefinLoadingView
import com.cinefin.tv.ui.components.CinefinPersonCard
import com.cinefin.tv.ui.components.CinefinPosterCard
import com.cinefin.tv.ui.components.CinefinSectionHeader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.launch

@Composable
fun PersonDetailScreen(
    personId: String,
    personName: String,
    repository: JellyfinRepository,
    onBack: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onOpenPerson: (String, String) -> Unit = { _, _ -> },
    onGoHome: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var personDetail by remember { mutableStateOf<BaseItemDto?>(null) }
    var relatedDirectors by remember(personId) { mutableStateOf<List<Triple<String, String, Pair<String?, String>>>>(emptyList()) }
    var bioExpanded by remember { mutableStateOf(false) }
    var roleFilter by remember { mutableStateOf("ALL") } // ALL, DIRECTOR, WRITER, ACTOR
    var timelineMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        isLoading = true
        error = null
        scope.launch {
            coroutineScope {
                val itemsDef = async { repository.getItemsByPerson(personId) }
                val detailDef = async { repository.getPersonDetail(personId) }
                itemsDef.await()
                    .onSuccess { list ->
                        items = list
                        val directed = list.filter { m -> m.people.any { it.id == personId && it.type.equals("Director", true) } }
                        if (directed.isNotEmpty()) {
                            scope.launch {
                                relatedDirectors = repository.getRelatedDirectors(personId, directed)
                            }
                        }
                    }
                    .onFailure { error = it.message ?: "No se pudo cargar la filmografía" }
                detailDef.await().onSuccess { personDetail = it }
            }
            isLoading = false
        }
    }

    LaunchedEffect(personId) { load() }

    val asDirector = remember(items, personId) {
        items.filter { m -> m.people.any { it.id == personId && it.type.equals("Director", true) } }
    }
    val asWriter = remember(items, personId) {
        items.filter { m -> m.people.any { it.id == personId && it.type.equals("Writer", true) } }
    }
    val asActor = remember(items, personId) {
        items.filter { m -> m.people.any { it.id == personId && it.type.equals("Actor", true) } }
    }

    val displayed = when (roleFilter) {
        "DIRECTOR" -> asDirector
        "WRITER" -> asWriter
        "ACTOR" -> asActor
        else -> items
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CinefinButton(
                text = "Volver",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                primary = false,
                onClick = onBack
            )
            CinefinButton(
                text = if (s.isEnglish) "Home" else "Inicio",
                icon = Icons.Rounded.Home,
                primary = false,
                onClick = onGoHome
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FILMOGRAFÍA · ${displayed.size} TÍTULOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                Text(
                    text = personName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = CinefinColors.TextPrimary
                )
            }
            CinefinButton(
                text = if (timelineMode) "Cuadrícula" else "Cronología",
                icon = if (timelineMode) Icons.Rounded.GridView else Icons.Rounded.Timeline,
                primary = timelineMode,
                onClick = { timelineMode = !timelineMode }
            )
        }

        // Person bio header (portrait, birth/death, age, country, biography)
        personDetail?.let { p ->
            val birth = p.premiereDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val death = p.endDate?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val fmt = remember(s.isEnglish) {
                DateTimeFormatter.ofPattern("d MMM yyyy", if (s.isEnglish) Locale.ENGLISH else Locale("es", "ES"))
            }
            val metaParts = buildList {
                if (birth != null) {
                    val age = Period.between(birth, death ?: LocalDate.now()).years.takeIf { it in 0..130 }
                    val bStr = birth.format(fmt)
                    if (death != null) {
                        val dStr = death.format(fmt)
                        val suffix = age?.let { " ($it ${if (s.isEnglish) "yrs" else "años"})" } ?: ""
                        add("$bStr – $dStr$suffix")
                    } else {
                        val suffix = age?.let { " ($it ${if (s.isEnglish) "yrs" else "años"})" } ?: ""
                        add("${if (s.isEnglish) "Born" else "Nació el"} $bStr$suffix")
                    }
                }
                val place = p.productionLocations.firstOrNull()?.takeIf { it.isNotBlank() }
                if (place != null) add(place)
            }
            val bio = p.overview?.trim()?.takeIf { it.isNotBlank() }
            val photoUrl = repository.personImageUrl(personId, p.imageTags["Primary"])

            if (metaParts.isNotEmpty() || bio != null || !photoUrl.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 42.dp)
                        .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
                        .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = personName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(84.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CinefinColors.SurfaceElevated)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall,
                                color = CinefinColors.AccentFocus
                            )
                        }
                        if (bio != null) {
                            Text(
                                text = bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary,
                                maxLines = if (bioExpanded) 12 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (bio.length > 220) {
                                CinefinFilterChip(
                                    label = if (bioExpanded) {
                                        if (s.isEnglish) "Show less" else "Ver menos"
                                    } else {
                                        if (s.isEnglish) "Read more" else "Leer más"
                                    },
                                    selected = false,
                                    onClick = { bioExpanded = !bioExpanded }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Role grouping chips (Plex-style person hub)
        if (asDirector.isNotEmpty() || asWriter.isNotEmpty() || asActor.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CinefinFilterChip(
                        label = "Todo (${items.size})",
                        selected = roleFilter == "ALL",
                        onClick = { roleFilter = "ALL" }
                    )
                }
                if (asDirector.isNotEmpty()) {
                    item {
                        CinefinFilterChip(
                            label = "Como director (${asDirector.size})",
                            selected = roleFilter == "DIRECTOR",
                            onClick = { roleFilter = "DIRECTOR" }
                        )
                    }
                }
                if (asWriter.isNotEmpty()) {
                    item {
                        CinefinFilterChip(
                            label = "Como guionista (${asWriter.size})",
                            selected = roleFilter == "WRITER",
                            onClick = { roleFilter = "WRITER" }
                        )
                    }
                }
                if (asActor.isNotEmpty()) {
                    item {
                        CinefinFilterChip(
                            label = "Como intérprete (${asActor.size})",
                            selected = roleFilter == "ACTOR",
                            onClick = { roleFilter = "ACTOR" }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (relatedDirectors.isNotEmpty() && roleFilter != "ACTOR") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CinefinSectionHeader(
                    title = if (s.isEnglish) "Related directors" else "Directores relacionados",
                    eyebrow = if (s.isEnglish) "SIMILAR CINEMA" else "AFINIDAD DE GÉNERO, PAÍS Y ÉPOCA",
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 42.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    lazyRowItems(relatedDirectors, key = { it.first }) { (dId, dName, meta) ->
                        CinefinPersonCard(
                            name = dName,
                            role = meta.second.ifBlank { "Director" },
                            imageUrl = repository.personImageUrl(dId, meta.first),
                            personId = dId,
                            onClick = { onOpenPerson(dId, dName) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        when {
            isLoading && items.isEmpty() -> CinefinLoadingView("Buscando filmografía de $personName…")
            error != null && items.isEmpty() -> CinefinErrorView(error ?: "Error", onRetry = { load() })
            displayed.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No hay títulos disponibles para $personName en este rol",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextMuted
                )
            }
            timelineMode -> {
                val byYear = remember(displayed) {
                    displayed.groupBy { it.productionYear ?: 0 }.entries.sortedByDescending { it.key }
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    lazyRowItems(byYear, key = { it.key }) { (year, group) ->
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
                                lazyRowItems(group, key = { it.id }) { film ->
                                    CinefinPosterCard(
                                        item = film,
                                        imageUrl = repository.primaryImageUrl(film, maxWidth = 380),
                                        width = 148.dp,
                                        onClick = { onOpenItem(film) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayed, key = { it.id }) { film ->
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    repository: JellyfinRepository,
    onLoggedOut: () -> Unit,
    onStartScreensaver: () -> Unit,
    onOpenYearSummary: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val session by repository.sessionFlow.collectAsState()
    var cacheCleared by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showSyncPlay by remember { mutableStateOf(false) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0) }
    var updateInfo by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    val updateDownloadFocus = remember { FocusRequester() }
    val elIsConfigured = session.elementumEnabled && session.elementumUrl.isNotBlank()
    var elExpanded by remember(elIsConfigured) { mutableStateOf(!elIsConfigured) }
    var elEnabled by remember(session.elementumEnabled) { mutableStateOf(session.elementumEnabled) }
    var elUrl by remember(session.elementumUrl) { mutableStateOf(session.elementumUrl) }
    var elUser by remember(session.elementumUsername) { mutableStateOf(session.elementumUsername) }
    var elPass by remember(session.elementumPassword) { mutableStateOf(session.elementumPassword) }
    var elTesting by remember { mutableStateOf(false) }
    var elStatus by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(CinefinColors.Background)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 42.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        CinefinSectionHeader(
            title = s.settingsTitle,
            eyebrow = s.settingsEyebrow
        )

        // 0. Language switcher & general search defaults
        SettingsCard(eyebrow = s.languageSection) {
            SettingRow(s.languageLabel) {
                CinefinFilterChip(
                    label = "Español",
                    selected = session.appLanguage == "es",
                    onClick = { repository.prefs.updatePlayerSettings(appLanguage = "es") }
                )
                CinefinFilterChip(
                    label = "English",
                    selected = session.appLanguage == "en",
                    onClick = { repository.prefs.updatePlayerSettings(appLanguage = "en") }
                )
            }
            SettingRow(if (s.isEnglish) "Default search source" else "Buscador por defecto") {
                CinefinFilterChip(
                    label = "Jellyfin",
                    selected = session.defaultSearchSource != "elementum" && session.defaultSearchSource != "both",
                    onClick = { repository.prefs.updatePlayerSettings(defaultSearchSource = "jellyfin") }
                )
                CinefinFilterChip(
                    label = "Elementum",
                    selected = session.defaultSearchSource == "elementum",
                    onClick = { repository.prefs.updatePlayerSettings(defaultSearchSource = "elementum") }
                )
                CinefinFilterChip(
                    label = if (s.isEnglish) "Both" else "Ambos",
                    selected = session.defaultSearchSource == "both",
                    onClick = { repository.prefs.updatePlayerSettings(defaultSearchSource = "both") }
                )
            }
        }

        // 1. Account & Server
        SettingsCard(eyebrow = s.accountSection) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Storage, contentDescription = null, tint = CinefinColors.Accent)
                Column {
                    Text(
                        text = session.serverName.ifBlank { "Jellyfin Server" },
                        style = MaterialTheme.typography.titleLarge,
                        color = CinefinColors.TextPrimary
                    )
                    Text(
                        text = session.serverUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextSecondary
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = CinefinColors.TextMuted)
                Text(
                    text = "Usuario activo: ${session.username}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextPrimary
                )
            }
            if (session.savedProfiles.size > 1) {
                SettingRow("Cambiar perfil (Plex Home)") {
                    session.savedProfiles.forEach { profile ->
                        val isActive = profile.userId == session.userId && profile.serverUrl == session.serverUrl
                        CinefinFilterChip(
                            label = if (isActive) "${profile.username} (activo)" else profile.username,
                            selected = isActive,
                            onClick = {
                                if (!isActive) {
                                    repository.switchProfile(profile)
                                    onLoggedOut()
                                }
                            }
                        )
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinefinButton(
                    text = "Añadir otro usuario",
                    icon = Icons.Rounded.Person,
                    primary = false,
                    onClick = {
                        repository.logout(keepServerUrl = true, removeFromSaved = false)
                        onLoggedOut()
                    }
                )
                CinefinButton(
                    text = "Cerrar sesión",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    primary = false,
                    onClick = {
                        repository.logout(keepServerUrl = true, removeFromSaved = true)
                        onLoggedOut()
                    }
                )
            }
        }

        // 2. Audio (Jellyfin Android TV & Moonfin inspired)
        SettingsCard(eyebrow = "AUDIO") {
            SettingRow("Idioma de audio preferido (botón Reproducir)") {
                listOf(
                    "Español" to "spa",
                    "Original (V.O.)" to "orig",
                    "Inglés" to "eng",
                    "Francés" to "fra",
                    "Italiano" to "ita",
                    "Japonés" to "jpn"
                ).forEach { (label, code) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.preferredAudioLang == code,
                        onClick = { repository.prefs.updatePlayerSettings(preferredAudioLang = code) }
                    )
                }
            }

            SettingRow("Mezcla de canales") {
                listOf(
                    "Automático" to "auto",
                    "Estéreo 2.0 (TV)" to "stereo",
                    "Surround 5.1 / 7.1" to "surround"
                ).forEach { (label, mode) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.audioChannels == mode,
                        onClick = { repository.prefs.updatePlayerSettings(audioChannels = mode) }
                    )
                }
            }

            SettingRow("Audio Passthrough (HDMI / barra de sonido / AV)") {
                CinefinFilterChip(
                    label = "Activado (AC3 / DTS / TrueHD)",
                    selected = session.audioPassthrough,
                    onClick = { repository.prefs.updatePlayerSettings(audioPassthrough = true) }
                )
                CinefinFilterChip(
                    label = "Desactivado (decodificar en TV)",
                    selected = !session.audioPassthrough,
                    onClick = { repository.prefs.updatePlayerSettings(audioPassthrough = false) }
                )
            }

            SettingRow("Modo noche de audio (realce de diálogos)") {
                CinefinFilterChip(
                    label = "Activado (+4,5 dB voz)",
                    selected = session.audioNightMode,
                    onClick = { repository.prefs.updatePlayerSettings(audioNightMode = true) }
                )
                CinefinFilterChip(
                    label = "Normal",
                    selected = !session.audioNightMode,
                    onClick = { repository.prefs.updatePlayerSettings(audioNightMode = false) }
                )
            }
        }

        // 3. Subtitles
        SettingsCard(eyebrow = "SUBTÍTULOS") {
            SettingRow("Modo automático de subtítulos") {
                listOf(
                    "Inteligente (solo V.O.)" to "smart",
                    "Siempre activados" to "always",
                    "Solo forzados" to "forced",
                    "Desactivados" to "off"
                ).forEach { (label, mode) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.subtitleMode == mode,
                        onClick = { repository.prefs.updatePlayerSettings(subtitleMode = mode) }
                    )
                }
            }

            SettingRow("Idioma de subtítulos preferido") {
                listOf(
                    "Español" to "spa",
                    "Inglés" to "eng",
                    "Francés" to "fra",
                    "Italiano" to "ita"
                ).forEach { (label, code) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.preferredSubtitleLang == code,
                        onClick = { repository.prefs.updatePlayerSettings(preferredSubtitleLang = code) }
                    )
                }
            }

            SettingRow("Tamaño de subtítulos") {
                listOf(
                    "Pequeño" to 18f,
                    "Normal" to 22f,
                    "Grande" to 26f,
                    "Muy grande" to 31f
                ).forEach { (label, sp) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.subtitleSizeSp == sp,
                        onClick = { repository.prefs.updatePlayerSettings(subtitleSizeSp = sp) }
                    )
                }
            }

            SettingRow("Estilo de subtítulos (pensado para noche)") {
                listOf(
                    "Sombra limpia" to "shadow",
                    "Caja translúcida" to "box",
                    "Amarillo cine clásico" to "yellow"
                ).forEach { (label, style) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.subtitleStyle == style,
                        onClick = { repository.prefs.updatePlayerSettings(subtitleStyle = style) }
                    )
                }
            }
        }

        // 4. Playback & Remote
        SettingsCard(eyebrow = "REPRODUCCIÓN Y MANDO") {
            SettingRow("Reproductor predeterminado") {
                CinefinFilterChip(
                    label = "Cinefin interno (ExoPlayer)",
                    selected = !session.useExternalVlc,
                    onClick = { repository.prefs.updatePlayerSettings(useExternalVlc = false) }
                )
                CinefinFilterChip(
                    label = "VLC externo",
                    selected = session.useExternalVlc,
                    onClick = { repository.prefs.updatePlayerSettings(useExternalVlc = true) }
                )
            }

            SettingRow("Modo de streaming") {
                CinefinFilterChip(
                    label = "Direct Play (Recomendado)",
                    selected = session.preferDirectPlay,
                    onClick = { repository.prefs.updatePlayerSettings(preferDirectPlay = true) }
                )
                CinefinFilterChip(
                    label = "Transcodificar (HLS)",
                    selected = !session.preferDirectPlay,
                    onClick = { repository.prefs.updatePlayerSettings(preferDirectPlay = false) }
                )
            }

            SettingRow("Bitrate máximo para transcodificación") {
                listOf(8, 15, 25, 40, 80).forEach { mbps ->
                    CinefinFilterChip(
                        label = "$mbps Mbps",
                        selected = session.maxBitrateMbps == mbps,
                        onClick = { repository.prefs.updatePlayerSettings(maxBitrateMbps = mbps) }
                    )
                }
            }

            SettingRow("Salto al retroceder") {
                listOf(10, 15, 30).forEach { s ->
                    CinefinFilterChip(
                        label = "-$s s",
                        selected = session.skipBackSeconds == s,
                        onClick = { repository.prefs.updatePlayerSettings(skipBackSeconds = s) }
                    )
                }
            }

            SettingRow("Salto al avanzar") {
                listOf(15, 30, 60).forEach { s ->
                    CinefinFilterChip(
                        label = "+$s s",
                        selected = session.skipForwardSeconds == s,
                        onClick = { repository.prefs.updatePlayerSettings(skipForwardSeconds = s) }
                    )
                }
            }

            SettingRow("Relación de aspecto del vídeo") {
                listOf(
                    "Ajustar (original)" to "fit",
                    "Zoom (rellenar)" to "zoom",
                    "Estirar" to "fill"
                ).forEach { (label, mode) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.aspectMode == mode,
                        onClick = { repository.prefs.updatePlayerSettings(aspectMode = mode) }
                    )
                }
            }

            SettingRow("Tiempo para ocultar controles") {
                listOf(3, 5, 8, 12).forEach { s ->
                    CinefinFilterChip(
                        label = "$s s",
                        selected = session.hudTimeoutSeconds == s,
                        onClick = { repository.prefs.updatePlayerSettings(hudTimeoutSeconds = s) }
                    )
                }
            }

            SettingRow("Cuenta atrás de créditos (siguiente episodio)") {
                listOf(0, 15, 30, 45, 60, 90).forEach { sec ->
                    CinefinFilterChip(
                        label = if (sec == 0) "Off" else "$sec s",
                        selected = session.creditsCountdownSeconds == sec,
                        onClick = { repository.prefs.updatePlayerSettings(creditsCountdownSeconds = sec) }
                    )
                }
            }

            SettingRow(if (s.isEnglish) "Auto refresh rate matching (24 Hz)" else "Cambio automático de tasa de refresco (24 Hz)") {
                CinefinFilterChip(
                    label = if (s.isEnglish) "Off" else "Desactivado",
                    selected = !session.autoRefreshRate,
                    onClick = { repository.prefs.updatePlayerSettings(autoRefreshRate = false) }
                )
                CinefinFilterChip(
                    label = if (s.isEnglish) "Auto (match fps)" else "Automático (según fps)",
                    selected = session.autoRefreshRate,
                    onClick = { repository.prefs.updatePlayerSettings(autoRefreshRate = true) }
                )
            }

            SettingRow(if (s.isEnglish) "Dynamic accent color from poster" else "Color de acento según el póster") {
                CinefinFilterChip(
                    label = if (s.isEnglish) "Gold (default)" else "Dorado (por defecto)",
                    selected = !session.dynamicAccent,
                    onClick = { repository.prefs.updatePlayerSettings(dynamicAccent = false) }
                )
                CinefinFilterChip(
                    label = if (s.isEnglish) "Adaptive" else "Adaptativo",
                    selected = session.dynamicAccent,
                    onClick = { repository.prefs.updatePlayerSettings(dynamicAccent = true) }
                )
            }

            SettingRow(if (s.isEnglish) "Interface font size" else "Tamaño de letra de la interfaz") {
                listOf(
                    0.9f to if (s.isEnglish) "Small" else "Pequeño",
                    1.0f to "Normal",
                    1.15f to if (s.isEnglish) "Large" else "Grande",
                    1.3f to if (s.isEnglish) "Extra large" else "Muy grande"
                ).forEach { (sc, lbl) ->
                    CinefinFilterChip(
                        label = lbl,
                        selected = kotlin.math.abs(session.uiFontScale - sc) < 0.02f,
                        onClick = { repository.prefs.updatePlayerSettings(uiFontScale = sc) }
                    )
                }
            }
        }

        // 5. Screensaver & Maintenance
        SettingsCard(eyebrow = "SALVAPANTALLAS Y MANTENIMIENTO") {
            SettingRow("Activar salvapantallas tras inactividad") {
                listOf(
                    "Desactivado" to 0,
                    "2 min" to 2,
                    "5 min" to 5,
                    "10 min" to 10,
                    "15 min" to 15
                ).forEach { (label, mins) ->
                    CinefinFilterChip(
                        label = label,
                        selected = session.screensaverMinutes == mins,
                        onClick = { repository.prefs.updatePlayerSettings(screensaverMinutes = mins) }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinefinButton(
                    text = "Activar salvapantallas ahora",
                    icon = Icons.Rounded.Bedtime,
                    primary = false,
                    onClick = onStartScreensaver
                )
                CinefinButton(
                    text = "Ver resumen del año",
                    icon = Icons.Rounded.BarChart,
                    primary = false,
                    onClick = onOpenYearSummary
                )
                CinefinButton(
                    text = if (s.isEnglish) "Watch together (SyncPlay)" else "Ver en grupo (SyncPlay)",
                    icon = Icons.Rounded.Groups,
                    primary = false,
                    onClick = { showSyncPlay = true }
                )
                CinefinButton(
                    text = if (cacheCleared) "Caché limpiada" else "Limpiar caché de imágenes",
                    icon = Icons.Rounded.DeleteSweep,
                    primary = false,
                    onClick = {
                        val loader = context.imageLoader
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        cacheCleared = true
                    }
                )
            }

            Text(
                text = "Cinefin TV v${BuildConfig.VERSION_NAME} · ${if (s.isEnglish) "Open-source nocturnal Jellyfin client" else "Cliente editorial nocturno para Jellyfin"}",
                style = MaterialTheme.typography.bodyMedium,
                color = CinefinColors.TextMuted
            )
        }

        // 5c. Updates (GitHub Releases)
        SettingsCard(eyebrow = if (s.isEnglish) "UPDATES" else "ACTUALIZACIONES") {
            val currentVer = BuildConfig.VERSION_NAME
            Text(
                text = if (s.isEnglish) "Installed version: v$currentVer" else "Versión instalada: v$currentVer",
                style = MaterialTheme.typography.titleMedium,
                color = CinefinColors.TextPrimary
            )

            updateInfo?.let { info ->
                if (info.isNewer) {
                    Text(
                        text = if (s.isEnglish) "New version available: ${info.tagName}" else "Nueva versión disponible: ${info.tagName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.AccentFocus
                    )
                    if (info.releaseNotes.isNotBlank()) {
                        Text(
                            text = info.releaseNotes.take(360),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.TextSecondary
                        )
                    }
                } else {
                    Text(
                        text = if (s.isEnglish) "You are up to date (${info.tagName})." else "Ya tienes la última versión (${info.tagName}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.Accent
                    )
                }
            }

            if (updateDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (s.isEnglish) "Downloading APK… $updateProgress%" else "Descargando APK… $updateProgress%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.AccentFocus
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(CinefinColors.SurfaceHighlight, RoundedCornerShape(3.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((updateProgress / 100f).coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .background(CinefinColors.Accent, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }

            updateMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CinefinButton(
                    text = if (updateChecking) {
                        if (s.isEnglish) "Checking…" else "Comprobando…"
                    } else {
                        if (s.isEnglish) "Check for updates" else "Buscar actualizaciones"
                    },
                    icon = Icons.Rounded.SystemUpdate,
                    primary = false,
                    enabled = !updateChecking && !updateDownloading,
                    onClick = {
                        updateChecking = true
                        updateMessage = null
                        scope.launch {
                            GitHubUpdater.checkLatestRelease(currentVer)
                                .onSuccess { info ->
                                    updateInfo = info
                                    if (info.isNewer && info.apkUrl == null) {
                                        updateMessage = if (s.isEnglish) {
                                            "Release found, but no APK asset attached."
                                        } else {
                                            "Versión encontrada, pero sin archivo APK adjunto."
                                        }
                                    }
                                }
                                .onFailure { err ->
                                    updateMessage = (if (s.isEnglish) "Error checking updates: " else "Error al comprobar actualizaciones: ") + (err.message ?: "")
                                }
                            updateChecking = false
                        }
                    }
                )

                val availableApk = updateInfo?.takeIf { it.isNewer && !it.apkUrl.isNullOrBlank() }
                LaunchedEffect(availableApk?.apkUrl) {
                    if (availableApk != null) {
                        kotlinx.coroutines.delay(90)
                        runCatching { updateDownloadFocus.requestFocus() }
                    }
                }
                if (availableApk != null) {
                    CinefinButton(
                        text = if (updateDownloading) {
                            if (s.isEnglish) "Downloading…" else "Descargando…"
                        } else {
                            val mb = if (availableApk.apkSizeBytes > 0) " (${"%.1f".format(availableApk.apkSizeBytes / 1_048_576.0)} MB)" else ""
                            (if (s.isEnglish) "Download & install" else "Descargar e instalar") + mb
                        },
                        icon = Icons.Rounded.Download,
                        primary = true,
                        enabled = !updateDownloading,
                        modifier = Modifier.focusRequester(updateDownloadFocus),
                        onClick = {
                            val url = availableApk.apkUrl ?: return@CinefinButton
                            updateDownloading = true
                            updateProgress = 0
                            updateMessage = null
                            scope.launch {
                                GitHubUpdater.downloadApk(
                                    context = context,
                                    apkUrl = url,
                                    fileName = "Cinefin-TV-${availableApk.version}.apk",
                                    onProgress = { pct -> updateProgress = pct }
                                ).onSuccess { apkFile ->
                                    val launched = runCatching { GitHubUpdater.launchInstaller(context, apkFile) }
                                        .getOrElse {
                                            updateMessage = (if (s.isEnglish) "Could not launch installer: " else "No se pudo abrir el instalador: ") + (it.message ?: "")
                                            true
                                        }
                                    if (!launched) {
                                        updateMessage = if (s.isEnglish) {
                                            "Allow installing unknown apps for Cinefin TV and tap Download & install again."
                                        } else {
                                            "Autoriza instalar apps desconocidas para Cinefin TV y vuelve a pulsar Descargar e instalar."
                                        }
                                    }
                                }.onFailure { err ->
                                    updateMessage = (if (s.isEnglish) "Download error: " else "Error de descarga: ") + (err.message ?: "")
                                }
                                updateDownloading = false
                            }
                        }
                    )
                }
            }
        }

        // 6. License & Open Source
        SettingsCard(eyebrow = s.licenseSection) {
            Text(
                text = "GNU General Public License v3.0 (GPL-3.0)",
                style = MaterialTheme.typography.titleMedium,
                color = CinefinColors.TextPrimary
            )
            Text(
                text = "https://github.com/bjlv00/cinefin-tv",
                style = MaterialTheme.typography.bodyMedium,
                color = CinefinColors.TextSecondary
            )
            CinefinButton(
                text = s.viewLicenseButton,
                icon = Icons.Rounded.Description,
                primary = false,
                onClick = { showLicenseDialog = true }
            )
        }

        // 7. Optional standalone Elementum server (bottom & collapsible when configured)
        SettingsCard(eyebrow = if (s.isEnglish) "ELEMENTUM (OPTIONAL)" else "ELEMENTUM (OPCIONAL)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            elIsConfigured && !elExpanded -> if (s.isEnglish) "✓ Configured: ${session.elementumUrl}" else "✓ Configurado: ${session.elementumUrl}"
                            s.isEnglish -> "External Elementum server configuration"
                            else -> "Configuración del servidor externo Elementum"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (elIsConfigured) CinefinColors.AccentFocus else CinefinColors.TextPrimary
                    )
                    if (!elExpanded) {
                        Text(
                            text = if (s.isEnglish) "Hidden to keep settings clean." else "Plegado para no molestar en los ajustes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinefinColors.TextMuted
                        )
                    }
                }
                CinefinButton(
                    text = if (elExpanded) {
                        if (s.isEnglish) "Hide" else "Ocultar"
                    } else {
                        if (s.isEnglish) "Configure" else "Configurar"
                    },
                    icon = if (elExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    primary = false,
                    onClick = { elExpanded = !elExpanded }
                )
            }

            if (elExpanded) {
                Text(
                    text = if (s.isEnglish) {
                        "Separate tab from Jellyfin. The menu icon only appears when enabled and configured with your own server URL. No indexers or providers are bundled."
                    } else {
                        "Sección separada de Jellyfin. El icono del menú solo aparece si está activado y configurado con la URL de tu propio servidor. No incluye indexadores ni proveedores."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Disabled" else "Desactivado",
                        selected = !elEnabled,
                        onClick = {
                            elEnabled = false
                            repository.prefs.updateElementumSettings(enabled = false, url = elUrl, username = elUser, password = elPass)
                            elStatus = if (s.isEnglish) "Hidden from menu." else "Oculto del menú."
                        }
                    )
                    CinefinFilterChip(
                        label = if (s.isEnglish) "Enabled" else "Activado",
                        selected = elEnabled,
                        onClick = {
                            elEnabled = true
                            repository.prefs.updateElementumSettings(enabled = true, url = elUrl, username = elUser, password = elPass)
                        }
                    )
                }

                if (elEnabled) {
                    ElementumSettingField(
                        label = if (s.isEnglish) "Server URL (e.g. http://192.168.1.10:65220)" else "URL del servidor (ej. http://192.168.1.10:65220)",
                        value = elUrl,
                        onValueChange = { elUrl = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ElementumSettingField(
                            label = if (s.isEnglish) "User (optional)" else "Usuario (opcional)",
                            value = elUser,
                            onValueChange = { elUser = it },
                            modifier = Modifier.weight(1f)
                        )
                        ElementumSettingField(
                            label = if (s.isEnglish) "Password (optional)" else "Contraseña (opcional)",
                            value = elPass,
                            onValueChange = { elPass = it },
                            isPassword = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CinefinButton(
                            text = if (s.isEnglish) "Save" else "Guardar",
                            icon = Icons.Rounded.CloudQueue,
                            primary = true,
                            onClick = {
                                repository.prefs.updateElementumSettings(
                                    enabled = elEnabled && elUrl.isNotBlank(),
                                    url = elUrl,
                                    username = elUser,
                                    password = elPass
                                )
                                elStatus = if (elUrl.isNotBlank()) {
                                    elExpanded = false
                                    if (s.isEnglish) "Saved. Elementum icon is now visible in the menu." else "Guardado. El icono de Elementum ya aparece en el menú."
                                } else {
                                    if (s.isEnglish) "Enter a valid server URL to show the icon." else "Introduce una URL válida para mostrar el icono."
                                }
                            }
                        )
                        CinefinButton(
                            text = if (elTesting) {
                                if (s.isEnglish) "Testing…" else "Probando…"
                            } else {
                                if (s.isEnglish) "Test connection" else "Probar conexión"
                            },
                            primary = false,
                            enabled = !elTesting && elUrl.isNotBlank(),
                            onClick = {
                                elTesting = true
                                elStatus = null
                                val cfg = ElementumConfig(elUrl, elUser, elPass)
                                scope.launch {
                                    ElementumClient.testConnection(cfg)
                                        .onSuccess { info ->
                                            repository.prefs.updateElementumSettings(
                                                enabled = true,
                                                url = elUrl,
                                                username = elUser,
                                                password = elPass
                                            )
                                            elStatus = "OK · Elementum v${info.version} (${if (info.authRequired) "auth" else "sin auth"})"
                                        }
                                        .onFailure { err ->
                                            elStatus = (if (s.isEnglish) "Connection error: " else "Error de conexión: ") + (err.message ?: "")
                                        }
                                    elTesting = false
                                }
                            }
                        )
                    }
                }
            }

            elStatus?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.startsWith("OK") || msg.contains("Guardado") || msg.contains("Saved")) CinefinColors.AccentFocus else CinefinColors.TextSecondary
                )
            }
        }
    }

    if (showSyncPlay) {
        SyncPlayDialog(
            repository = repository,
            onDismiss = { showSyncPlay = false }
        )
    }

    if (showLicenseDialog) {
        val licenseCloseFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(80)
            runCatching { licenseCloseFocus.requestFocus() }
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showLicenseDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.88f)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .background(CinefinColors.Surface, RoundedCornerShape(14.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                    .padding(26.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.licenseTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = CinefinColors.TextPrimary
                    )
                    CinefinButton(
                        text = s.close,
                        icon = Icons.Rounded.Close,
                        primary = true,
                        modifier = Modifier.focusRequester(licenseCloseFocus),
                        onClick = { showLicenseDialog = false }
                    )
                }
                Text(
                    text = if (s.isEnglish)
                        "Cinefin TV is free software distributed under the GNU General Public License v3.0 (GPL-3.0). You may copy, redistribute, and modify it under the terms of the GPL-3.0 license.\n\nSource code: https://github.com/bjlv00/cinefin-tv\n\nThis program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE."
                    else
                        "Cinefin TV es software libre distribuido bajo la licencia GNU General Public License v3.0 (GPL-3.0). Puedes copiarlo, redistribuirlo y modificarlo bajo los términos de la licencia GPL-3.0.\n\nCódigo fuente: https://github.com/bjlv00/cinefin-tv\n\nEste programa se distribuye con la esperanza de que sea útil, pero SIN NINGUNA GARANTÍA; ni siquiera la garantía implícita de COMERCIABILIDAD o IDONEIDAD PARA UN PROPÓSITO PARTICULAR.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary
                )
                Text(
                    text = if (s.isEnglish) "THIRD-PARTY LIBRARIES (APACHE 2.0)" else "LIBRERÍAS DE TERCEROS (APACHE 2.0)",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                Text(
                    text = "• Kotlin / kotlinx.serialization / coroutines (JetBrains)\n" +
                        "• AndroidX / Jetpack Compose / Compose for TV / Media3 ExoPlayer (Google)\n" +
                        "• OkHttp & Retrofit (Square)\n" +
                        "• Coil (coil-kt)\n" +
                        "• ZXing (QR code generator)\n\n" +
                        if (s.isEnglish) "Cinefin TV is an independent client and is not officially affiliated with Jellyfin."
                        else "Cinefin TV es un cliente independiente y no está afiliado oficialmente con Jellyfin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextSecondary
                )
            }
        }
        }
    }
    }
}

@Composable
private fun ElementumSettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CinefinColors.TextMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CinefinColors.Background, RoundedCornerShape(8.dp))
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = if (focused) CinefinColors.Accent else CinefinColors.Border,
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(CinefinColors.Accent),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                textStyle = TextStyle(color = CinefinColors.TextPrimary, fontSize = 14.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (ev.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                            when (ev.nativeKeyEvent.keyCode) {
                                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    focusManager.moveFocus(FocusDirection.Down)
                                    true
                                }
                                android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                    focusManager.moveFocus(FocusDirection.Up)
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
            )
        }
    }
}

@Composable
private fun SettingsCard(
    eyebrow: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .background(CinefinColors.Surface, RoundedCornerShape(12.dp))
            .border(1.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelSmall,
            color = CinefinColors.Accent
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingRow(
    title: String,
    chips: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CinefinColors.TextPrimary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips()
        }
    }
}
