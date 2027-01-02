package com.cinefin.tv

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.local.ElementumContinueItem
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.remote.RemoteSearchServer
import com.cinefin.tv.ui.components.CinefinSidebarRail
import com.cinefin.tv.ui.navigation.AppDestination
import com.cinefin.tv.ui.navigation.AudioMode
import com.cinefin.tv.ui.navigation.CinefinNavigator
import com.cinefin.tv.ui.navigation.TopTab
import com.cinefin.tv.ui.screens.CatalogScreen
import com.cinefin.tv.ui.screens.CollectionDetailScreen
import com.cinefin.tv.ui.screens.CollectionsScreen
import com.cinefin.tv.ui.screens.DetailScreen
import com.cinefin.tv.ui.screens.ElementumPlayerScreen
import com.cinefin.tv.ui.screens.ElementumScreen
import com.cinefin.tv.ui.screens.HistoryScreen
import com.cinefin.tv.ui.screens.HomeScreen
import com.cinefin.tv.ui.screens.LoginScreen
import com.cinefin.tv.ui.screens.PersonDetailScreen
import com.cinefin.tv.ui.screens.PlayerScreen
import com.cinefin.tv.ui.screens.RandomPickerOverlay
import com.cinefin.tv.ui.screens.ScreensaverOverlay
import com.cinefin.tv.ui.screens.SearchScreen
import com.cinefin.tv.ui.screens.SettingsScreen
import com.cinefin.tv.ui.screens.YearSummaryScreen
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.i18n.stringsFor
import com.cinefin.tv.ui.theme.CinefinColors
import com.cinefin.tv.ui.theme.CinefinTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val lastInteractionMs = mutableLongStateOf(SystemClock.elapsedRealtime())

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInteractionMs.longValue = SystemClock.elapsedRealtime()
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastInteractionMs.longValue = SystemClock.elapsedRealtime()
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val repository = (application as CinefinApp).repository

        setContent {
            CinefinTheme {
                CinefinRoot(
                    repository = repository,
                    lastInteractionMs = lastInteractionMs.longValue,
                    onUserActivity = { lastInteractionMs.longValue = SystemClock.elapsedRealtime() }
                )
            }
        }
    }
}

@Composable
private fun CinefinRoot(
    repository: com.cinefin.tv.data.api.JellyfinRepository,
    lastInteractionMs: Long,
    onUserActivity: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by repository.sessionFlow.collectAsState()
    val navigator = remember { CinefinNavigator(AppDestination.Main(TopTab.HOME)) }
    var showScreensaver by remember { mutableStateOf(false) }
    var showRandomPicker by remember { mutableStateOf(false) }
    var pendingRemoteQuery by remember { mutableStateOf("") }

    // Clear in-memory caches & SyncPlay connection whenever active account/server changes
    val accountKey = "${session.serverUrl}|${session.userId}"
    val prevAccountKey = remember { mutableStateOf(accountKey) }
    LaunchedEffect(accountKey) {
        if (prevAccountKey.value != accountKey) {
            prevAccountKey.value = accountKey
            com.cinefin.tv.ui.screens.CatalogScreenCache.clear()
            com.cinefin.tv.ui.screens.SearchScreenCache.clear()
            com.cinefin.tv.ui.components.FocusMemory.clear()
            repository.clearInsightsCache()
            com.cinefin.tv.ui.screens.SyncPlayState.activeGroup.value = null
            com.cinefin.tv.ui.screens.SyncPlayState.disconnectSocket()
        }
    }

    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scaledDensity = androidx.compose.runtime.remember(baseDensity, session.uiFontScale) {
        androidx.compose.ui.unit.Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * session.uiFontScale.coerceIn(0.85f, 1.4f)
        )
    }
    CompositionLocalProvider(
        LocalStrings provides stringsFor(session.appLanguage),
        androidx.compose.ui.platform.LocalDensity provides scaledDensity
    ) {

    // Tiny embedded HTTP server for QR mobile remote search
    val remoteServer = remember {
        RemoteSearchServer(
            onSearchQuery = { q ->
                scope.launch {
                    showScreensaver = false
                    showRandomPicker = false
                    pendingRemoteQuery = q
                    navigator.selectTab(TopTab.SEARCH)
                    onUserActivity()
                }
            },
            onCommand = { cmd ->
                scope.launch {
                    showRandomPicker = false
                    when (cmd) {
                        "home" -> {
                            showScreensaver = false
                            navigator.selectTab(TopTab.HOME)
                        }
                        "collections" -> {
                            showScreensaver = false
                            navigator.selectTab(TopTab.COLLECTIONS)
                        }
                        "catalog" -> {
                            showScreensaver = false
                            navigator.selectTab(TopTab.CATALOG)
                        }
                        "screensaver" -> showScreensaver = true
                    }
                    onUserActivity()
                }
            }
        )
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(session.isAuthenticated, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> if (session.isAuthenticated) remoteServer.start()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> remoteServer.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (session.isAuthenticated) remoteServer.start()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            remoteServer.stop()
        }
    }

        if (!session.isAuthenticated) {
            LoginScreen(
                repository = repository,
                onLoginSuccess = { navigator.selectTab(TopTab.HOME) }
            )
            return@CompositionLocalProvider
        }

    val current = navigator.current
    val showRail = current is AppDestination.Main

    // Automatic inactivity screensaver (paused during any playback & reset on exit)
    val isInPlayer = current is AppDestination.Player || current is AppDestination.ElementumPlayer
    LaunchedEffect(current) {
        onUserActivity()
        if (isInPlayer && showScreensaver) showScreensaver = false
    }
    LaunchedEffect(lastInteractionMs, session.screensaverMinutes, current, showScreensaver, showRandomPicker) {
        val mins = session.screensaverMinutes
        if (mins <= 0 || isInPlayer || showScreensaver || showRandomPicker) return@LaunchedEffect
        val timeoutMs = mins * 60_000L
        while (true) {
            val idle = SystemClock.elapsedRealtime() - lastInteractionMs
            if (idle >= timeoutMs) {
                showScreensaver = true
                break
            }
            delay(5_000L)
        }
    }

    val elementumConfig = remember(session.elementumUrl, session.elementumUsername, session.elementumPassword) {
        ElementumConfig(
            baseUrl = session.elementumUrl,
            username = session.elementumUsername,
            password = session.elementumPassword
        )
    }

    // Active Elementum torrents counter (lightweight background poll only when Elementum is enabled)
    var activeTorrentsCount by remember { mutableStateOf(0) }
    LaunchedEffect(session.elementumEnabled, elementumConfig.normalizedBase) {
        if (!session.elementumEnabled || !elementumConfig.isConfigured) {
            activeTorrentsCount = 0
            return@LaunchedEffect
        }
        while (true) {
            ElementumClient.getTorrents(elementumConfig)
                .onSuccess { list ->
                    activeTorrentsCount = list.count { !it.status.contains("pause", true) && it.progress < 100f }
                }
            delay(15_000L)
        }
    }

    // Jellyfin library TMDB IDs (to badge items in Elementum that are already in your library)
    var jellyfinTmdbIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingElementumItem by remember { mutableStateOf<com.cinefin.tv.data.api.ElementumMediaItem?>(null) }
    LaunchedEffect(session.userId, session.serverUrl, session.elementumEnabled) {
        if (session.isAuthenticated && session.elementumEnabled) {
            jellyfinTmdbIds = repository.getLibraryTmdbIds()
        }
    }

    if (current is AppDestination.ElementumPlayer) {
        val savedPref = remember(current.type, current.tmdbId) {
            repository.prefs.getElementumTrackPref(current.type, current.tmdbId)
        }
        val savedOffset = remember(current.type, current.tmdbId, current.season, current.episode) {
            repository.prefs.getElementumSubOffset(current.type, current.tmdbId, current.season, current.episode)
        }
        val resumeMs = remember(current.type, current.tmdbId, current.season, current.episode) {
            repository.prefs.getElementumResumePosition(current.type, current.tmdbId, current.season, current.episode)
        }
        ElementumPlayerScreen(
            config = elementumConfig,
            title = current.title,
            uri = current.uri,
            type = current.type,
            tmdbId = current.tmdbId,
            season = current.season,
            episode = current.episode,
            streamName = current.streamName,
            preferredAudioLang = session.preferredAudioLang,
            preferredSubLang = session.preferredSubtitleLang,
            subtitleStyle = session.subtitleStyle,
            subtitleSizeSp = session.subtitleSizeSp,
            subtitlePosition = session.subtitlePosition,
            initialPositionMs = resumeMs,
            savedAudioLang = savedPref?.audioLang,
            savedSubLang = savedPref?.subLang,
            savedSubDisabled = savedPref?.subDisabled ?: false,
            initialSubOffsetMs = savedOffset,
            onSubtitleSizeChange = { size -> repository.prefs.updatePlayerSettings(subtitleSizeSp = size) },
            onSubtitleStyleChange = { style -> repository.prefs.updatePlayerSettings(subtitleStyle = style) },
            onSubtitlePositionChange = { pos -> repository.prefs.updatePlayerSettings(subtitlePosition = pos) },
            onTrackPrefChange = { aLang, sLang, sDis ->
                repository.prefs.saveElementumTrackPref(current.type, current.tmdbId, aLang, sLang, sDis)
            },
            onSubOffsetChange = { off ->
                repository.prefs.saveElementumSubOffset(current.type, current.tmdbId, current.season, current.episode, off)
            },
            onSaveProgress = { posMs, durMs ->
                repository.prefs.saveElementumProgress(
                    ElementumContinueItem(
                        tmdbId = current.tmdbId,
                        type = current.type,
                        title = current.title.replace(Regex(" · T\\d+E\\d+$"), ""),
                        season = current.season,
                        episode = current.episode,
                        positionMs = posMs,
                        durationMs = durMs,
                        posterUrl = current.posterUrl,
                        year = current.year,
                        rating = current.rating
                    )
                )
            },
            onExit = { navigator.pop() }
        )
        return@CompositionLocalProvider
    }

    BackHandler(
        enabled = !showScreensaver && !showRandomPicker &&
            navigator.backStack.size > 1 &&
            current !is AppDestination.Player &&
            current !is AppDestination.ElementumPlayer
    ) {
        navigator.pop()
    }

    fun openItem(item: BaseItemDto) {
        if (item.isCollection) {
            navigator.navigate(AppDestination.CollectionDetail(item.id, item.name))
        } else {
            navigator.navigate(AppDestination.Detail(item.id))
        }
    }

    fun playItem(
        item: BaseItemDto,
        startMs: Long = item.resumePositionMs,
        audioMode: AudioMode = AudioMode.DEFAULT,
        mediaSourceId: String? = null
    ) {
        // Optional external VLC playback
        if (session.useExternalVlc) {
            scope.launch {
                val planRes = repository.buildPlaybackPlan(
                    itemId = item.id,
                    startPositionTicks = startMs.coerceAtLeast(0L) * 10_000L,
                    forceTranscode = false,
                    preferredMediaSourceId = mediaSourceId
                )
                planRes.onSuccess { plan ->
                    val uri = Uri.parse(plan.streamUrl)
                    val vlcIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "video/*")
                        setPackage("org.videolan.vlc")
                        putExtra("title", item.displayTitle)
                        putExtra("position", startMs.coerceAtLeast(0L))
                        if (audioMode == AudioMode.WITH_SPANISH_SUBS) {
                            plan.externalSubtitles.firstOrNull()?.let { ext ->
                                putExtra("subtitles_location", Uri.parse(ext.url))
                            }
                        }
                    }
                    try {
                        context.startActivity(vlcIntent)
                    } catch (_: ActivityNotFoundException) {
                        val fallback = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "video/*")
                            putExtra("title", item.displayTitle)
                        }
                        runCatching { context.startActivity(fallback) }
                            .onFailure {
                                Toast.makeText(context, "VLC no está instalado en este dispositivo", Toast.LENGTH_SHORT).show()
                            }
                    }
                }.onFailure {
                    Toast.makeText(context, "No se pudo abrir en VLC: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }

        val subtitle = buildList {
            if (item.isEpisode && !item.seriesName.isNullOrBlank()) add(item.name)
            item.productionYear?.let { add(it.toString()) }
            item.directors.firstOrNull()?.name?.let { add(it) }
        }.joinToString(" · ").ifBlank { null }

        // Ensure pressing Back during playback returns to the title's detail page,
        // or keeps the parent Series detail page when playing an episode from it.
        val curDest = navigator.current
        val onParentSeries = item.isEpisode && !item.seriesId.isNullOrBlank() &&
            curDest is AppDestination.Detail && curDest.itemId == item.seriesId
        if (!onParentSeries && (curDest !is AppDestination.Detail || curDest.itemId != item.id)) {
            navigator.navigate(AppDestination.Detail(item.id))
        }

        navigator.navigate(
            AppDestination.Player(
                itemId = item.id,
                title = item.displayTitle,
                subtitle = subtitle,
                startPositionMs = startMs.coerceAtLeast(0L),
                seriesId = item.seriesId,
                audioMode = audioMode,
                mediaSourceId = mediaSourceId
            )
        )
    }

    if (current is AppDestination.Player) {
        PlayerScreen(
            itemId = current.itemId,
            title = current.title,
            subtitle = current.subtitle,
            startPositionMs = current.startPositionMs,
            seriesId = current.seriesId,
            audioMode = current.audioMode,
            preferredMediaSourceId = current.mediaSourceId,
            repository = repository,
            onExit = { navigator.pop() },
            onOpenSeries = { sid ->
                navigator.replaceTop(AppDestination.Detail(sid))
            },
            onOpenPerson = { pid, pname ->
                navigator.replaceTop(AppDestination.PersonDetail(pid, pname))
            },
            onPlayNextEpisode = { nextEp ->
                navigator.replaceTop(
                    AppDestination.Player(
                        itemId = nextEp.id,
                        title = nextEp.displayTitle,
                        subtitle = nextEp.name,
                        startPositionMs = 0L,
                        seriesId = nextEp.seriesId ?: current.seriesId,
                        audioMode = current.audioMode
                    )
                )
            }
        )
        return@CompositionLocalProvider
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(CinefinColors.Background)
        ) {
            if (showRail) {
                val activeTab = (current as? AppDestination.Main)?.tab ?: TopTab.HOME
                CinefinSidebarRail(
                    selectedTab = activeTab,
                    onSelectTab = { navigator.selectTab(it) },
                    showElementum = session.elementumEnabled && session.elementumUrl.isNotBlank(),
                    elementumActiveCount = activeTorrentsCount
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                val saveableHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                val screenKey = remember(current) {
                    when (current) {
                        is AppDestination.Main -> "tab_${current.tab.name}"
                        is AppDestination.Detail -> "detail_${current.itemId}"
                        is AppDestination.CollectionDetail -> "col_${current.collectionId}"
                        is AppDestination.PersonDetail -> "person_${current.personId}"
                        AppDestination.YearSummary -> "year_summary"
                        AppDestination.SixDegrees -> "six_degrees"
                        AppDestination.CinemaAtlas -> "cinema_atlas"
                        AppDestination.CinephileDna -> "cinephile_dna"
                        AppDestination.FilmHistory -> "film_history"
                        is AppDestination.Player -> "player_${current.itemId}"
                        is AppDestination.ElementumPlayer -> "elplayer_${current.tmdbId}"
                    }
                }
                val lastKey = remember { mutableStateOf(screenKey) }
                LaunchedEffect(screenKey) {
                    val prev = lastKey.value
                    val isSubpageExit = prev.startsWith("detail_") ||
                        prev.startsWith("col_") ||
                        prev.startsWith("person_") ||
                        prev.startsWith("player_") ||
                        prev.startsWith("elplayer_") ||
                        prev == "year_summary" ||
                        prev == "six_degrees" ||
                        prev == "cinema_atlas" ||
                        prev == "cinephile_dna" ||
                        prev == "film_history"
                    if (prev != screenKey && isSubpageExit) {
                        val stillInStack = navigator.backStack.any { dest ->
                            val k = when (dest) {
                                is AppDestination.Main -> "tab_${dest.tab.name}"
                                is AppDestination.Detail -> "detail_${dest.itemId}"
                                is AppDestination.CollectionDetail -> "col_${dest.collectionId}"
                                is AppDestination.PersonDetail -> "person_${dest.personId}"
                                AppDestination.YearSummary -> "year_summary"
                                AppDestination.SixDegrees -> "six_degrees"
                                AppDestination.CinemaAtlas -> "cinema_atlas"
                                AppDestination.CinephileDna -> "cinephile_dna"
                                AppDestination.FilmHistory -> "film_history"
                                is AppDestination.Player -> "player_${dest.itemId}"
                                is AppDestination.ElementumPlayer -> "elplayer_${dest.tmdbId}"
                            }
                            k == prev
                        }
                        if (!stillInStack) saveableHolder.removeState(prev)
                        com.cinefin.tv.ui.components.FocusMemory.requestRestore(screenKey)
                    }
                    lastKey.value = screenKey
                }
                saveableHolder.SaveableStateProvider(screenKey) {
                    CompositionLocalProvider(com.cinefin.tv.ui.components.LocalFocusScreenKey provides screenKey) {
                when (current) {
                    is AppDestination.Main -> when (current.tab) {
                        TopTab.HOME -> HomeScreen(
                            repository = repository,
                            onOpenItem = ::openItem,
                            onPlayItem = { playItem(it) },
                            onOpenCollection = { col ->
                                navigator.navigate(AppDestination.CollectionDetail(col.id, col.name))
                            },
                            onSeeAllCollections = { navigator.selectTab(TopTab.COLLECTIONS) },
                            onSeeAllCatalog = { navigator.selectTab(TopTab.CATALOG) },
                            onOpenRandomPicker = { showRandomPicker = true },
                            onOpenExplorer = { dest ->
                                when (dest) {
                                    "sixdegrees" -> navigator.navigate(AppDestination.SixDegrees)
                                    "atlas" -> navigator.navigate(AppDestination.CinemaAtlas)
                                    "dna" -> navigator.navigate(AppDestination.CinephileDna)
                                    "historytimeline" -> navigator.navigate(AppDestination.FilmHistory)
                                }
                            }
                        )
                        TopTab.COLLECTIONS -> CollectionsScreen(
                            repository = repository,
                            onOpenCollection = { col ->
                                navigator.navigate(AppDestination.CollectionDetail(col.id, col.name))
                            }
                        )
                        TopTab.CATALOG -> CatalogScreen(
                            repository = repository,
                            onOpenItem = ::openItem,
                            onOpenPerson = { id, name ->
                                navigator.navigate(AppDestination.PersonDetail(id, name))
                            },
                            onOpenRandomPicker = { showRandomPicker = true }
                        )
                        TopTab.EXPLORE -> com.cinefin.tv.ui.screens.ExploreHubScreen(
                            onOpenSixDegrees = { navigator.navigate(AppDestination.SixDegrees) },
                            onOpenAtlas = { navigator.navigate(AppDestination.CinemaAtlas) },
                            onOpenDna = { navigator.navigate(AppDestination.CinephileDna) },
                            onOpenHistory = { navigator.navigate(AppDestination.FilmHistory) },
                            onOpenYearSummary = { navigator.navigate(AppDestination.YearSummary) }
                        )
                        TopTab.SEARCH -> SearchScreen(
                            repository = repository,
                            remoteQuery = pendingRemoteQuery,
                            remoteUrl = remoteServer.url,
                            onConsumeRemoteQuery = { pendingRemoteQuery = "" },
                            onOpenItem = ::openItem,
                            onOpenCollection = { col ->
                                navigator.navigate(AppDestination.CollectionDetail(col.id, col.name))
                            },
                            onOpenPerson = { id, name ->
                                navigator.navigate(AppDestination.PersonDetail(id, name))
                            },
                            onOpenElementumItem = { elItem ->
                                pendingElementumItem = elItem
                                navigator.selectTab(TopTab.ELEMENTUM)
                            }
                        )
                        TopTab.HISTORY -> HistoryScreen(
                            repository = repository,
                            onOpenItem = ::openItem,
                            onOpenYearSummary = { navigator.navigate(AppDestination.YearSummary) }
                        )
                        TopTab.FAVORITES -> com.cinefin.tv.ui.screens.FavoritesScreen(
                            repository = repository,
                            onOpenItem = ::openItem
                        )
                        TopTab.ELEMENTUM -> ElementumScreen(
                            config = elementumConfig,
                            favorites = remember(session.elementumFavoritesJson) { repository.prefs.getElementumFavorites() },
                            continueItems = remember(session.elementumContinueJson) { repository.prefs.getElementumContinue() },
                            jellyfinTmdbIds = jellyfinTmdbIds,
                            preferredAudioLang = session.preferredAudioLang,
                            activeTorrentsCount = activeTorrentsCount,
                            initialItem = pendingElementumItem,
                            onConsumeInitialItem = { pendingElementumItem = null },
                            onToggleFavorite = { repository.prefs.toggleElementumFavorite(it) },
                            onPlayStream = { title, uri, type, tmdbId, season, episode, streamName, posterUrl, year, rating ->
                                navigator.navigate(
                                    AppDestination.ElementumPlayer(
                                        title = title,
                                        uri = uri,
                                        type = type,
                                        tmdbId = tmdbId,
                                        season = season,
                                        episode = episode,
                                        streamName = streamName,
                                        posterUrl = posterUrl,
                                        year = year,
                                        rating = rating
                                    )
                                )
                            }
                        )
                        TopTab.SETTINGS -> SettingsScreen(
                            repository = repository,
                            onLoggedOut = { navigator.selectTab(TopTab.HOME) },
                            onStartScreensaver = { showScreensaver = true },
                            onOpenYearSummary = { navigator.navigate(AppDestination.YearSummary) }
                        )
                    }

                    is AppDestination.Detail -> DetailScreen(
                        itemId = current.itemId,
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onPlay = { dto, startMs, mode, sourceId -> playItem(dto, startMs, mode, sourceId) },
                        onOpenItem = ::openItem,
                        onOpenCollection = { col ->
                            navigator.navigate(AppDestination.CollectionDetail(col.id, col.name))
                        },
                        onOpenPerson = { id, name ->
                            navigator.navigate(AppDestination.PersonDetail(id, name))
                        }
                    )

                    is AppDestination.CollectionDetail -> CollectionDetailScreen(
                        collectionId = current.collectionId,
                        initialTitle = current.title,
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenItem = ::openItem
                    )

                    is AppDestination.PersonDetail -> PersonDetailScreen(
                        personId = current.personId,
                        personName = current.name,
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenItem = ::openItem,
                        onOpenPerson = { id, name ->
                            navigator.navigate(AppDestination.PersonDetail(id, name))
                        }
                    )

                    is AppDestination.SixDegrees -> com.cinefin.tv.ui.screens.SixDegreesScreen(
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenItem = ::openItem,
                        onOpenPerson = { id, name -> navigator.navigate(AppDestination.PersonDetail(id, name)) }
                    )

                    is AppDestination.CinemaAtlas -> com.cinefin.tv.ui.screens.CinemaAtlasScreen(
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenItem = ::openItem
                    )

                    is AppDestination.CinephileDna -> com.cinefin.tv.ui.screens.CinephileDnaScreen(
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenYearSummary = { navigator.navigate(AppDestination.YearSummary) },
                        onOpenPerson = { id, name -> navigator.navigate(AppDestination.PersonDetail(id, name)) }
                    )

                    is AppDestination.FilmHistory -> com.cinefin.tv.ui.screens.FilmHistoryScreen(
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenItem = ::openItem
                    )

                    AppDestination.YearSummary -> YearSummaryScreen(
                        repository = repository,
                        onBack = { navigator.pop() },
                        onGoHome = { navigator.selectTab(TopTab.HOME) },
                        onOpenPerson = { id, name ->
                            navigator.navigate(AppDestination.PersonDetail(id, name))
                        }
                    )

                    is AppDestination.Player -> Unit
                    is AppDestination.ElementumPlayer -> Unit
                }
                    }
                }
            }
        }

        if (showRandomPicker) {
            RandomPickerOverlay(
                repository = repository,
                onDismiss = { showRandomPicker = false },
                onOpenItem = { movie ->
                    showRandomPicker = false
                    openItem(movie)
                },
                onPlayItem = { movie, mode ->
                    showRandomPicker = false
                    playItem(movie, 0L, mode)
                }
            )
        }

        if (showScreensaver) {
            ScreensaverOverlay(
                repository = repository,
                onDismiss = {
                    showScreensaver = false
                    onUserActivity()
                },
                onOpenItem = { item ->
                    showScreensaver = false
                    onUserActivity()
                    openItem(item)
                }
            )
        }
    }
    }
}
