package com.cinefin.tv.ui.screens

import android.graphics.Color as AndroidColor
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.TypedValue
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.api.PlaybackPlan
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.data.model.MediaSegmentDto
import com.cinefin.tv.data.model.RemoteSubtitleInfo
import com.cinefin.tv.data.model.formatDurationMs
import com.cinefin.tv.data.model.formatEndsAtTime
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinDpadSeekBar
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import androidx.compose.material.icons.rounded.Tv
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.navigation.AudioMode
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

private enum class TrackPanelMode { NONE, AUDIO, SUBTITLES, CHAPTERS, SLEEP, REMOTE_SUBS }

private val srtTimestampRegex = Regex("""(\d{2}):(\d{2}):(\d{2}),(\d{3})""")

private fun shiftSrtText(srt: String, offsetMs: Long): String {
    return srtTimestampRegex.replace(srt) { m ->
        val h = m.groupValues[1].toLong()
        val min = m.groupValues[2].toLong()
        val s = m.groupValues[3].toLong()
        val ms = m.groupValues[4].toLong()
        val total = (h * 3_600_000L + min * 60_000L + s * 1000L + ms + offsetMs).coerceAtLeast(0L)
        val nh = total / 3_600_000L
        val nmin = (total % 3_600_000L) / 60_000L
        val ns = (total % 60_000L) / 1000L
        val nms = total % 1000L
        String.format("%02d:%02d:%02d,%03d", nh, nmin, ns, nms)
    }
}

private fun isSpanishTrack(language: String?, label: String?): Boolean {
    val l = language?.lowercase()?.trim() ?: ""
    val lbl = label?.lowercase()?.trim() ?: ""
    val codes = setOf("es", "spa", "esp", "es-es", "es-419", "es-mx", "es-ar", "es-co", "es-cl")
    return l in codes ||
        lbl.contains("español") ||
        lbl.contains("espanol") ||
        lbl.contains("spanish") ||
        lbl.contains("castellano") ||
        lbl.contains("latino")
}

private fun isForcedSubtitleTrack(label: String?, selectionFlags: Int): Boolean {
    if ((selectionFlags and C.SELECTION_FLAG_FORCED) != 0) return true
    val lbl = label?.lowercase()?.trim() ?: ""
    return lbl.contains("forced") ||
        lbl.contains("forzad") ||
        Regex("\\bforz\\b").containsMatchIn(lbl) ||
        lbl.contains("signs") ||
        lbl.contains("songs") ||
        lbl.contains("carteles") ||
        lbl.contains("letreros")
}

private data class SelectableTrack(
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
    val mediaTrackGroup: androidx.media3.common.TrackGroup,
    val isForced: Boolean = false
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    itemId: String,
    title: String,
    subtitle: String?,
    startPositionMs: Long,
    seriesId: String? = null,
    audioMode: AudioMode = AudioMode.DEFAULT,
    preferredMediaSourceId: String? = null,
    repository: JellyfinRepository,
    onExit: () -> Unit,
    onOpenSeries: (String) -> Unit = {},
    onOpenPerson: (String, String) -> Unit = { _, _ -> },
    onPlayNextEpisode: (BaseItemDto) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

    val sessionSettings = repository.session
    var plan by remember { mutableStateOf<PlaybackPlan?>(null) }
    var forceTranscode by remember { mutableStateOf(!sessionSettings.preferDirectPlay) }
    var playbackSpeed by remember { mutableStateOf(1.0f) }
    var isPreparing by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var hudVisible by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var panelMode by remember { mutableStateOf(TrackPanelMode.NONE) }

    var audioTracks by remember { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var appliedInitialAudioMode by remember { mutableStateOf(false) }
    var reportedStart by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var itemInfo by remember { mutableStateOf<BaseItemDto?>(null) }
    var segments by remember { mutableStateOf<List<MediaSegmentDto>>(emptyList()) }
    var nextEpisode by remember { mutableStateOf<BaseItemDto?>(null) }
    var nextEpisodeCountdown by remember { mutableStateOf<Int?>(null) }
    var nextEpisodeCancelled by remember { mutableStateOf(false) }
    var sleepTimerMinutesLeft by remember { mutableStateOf<Int?>(null) }
    var sleepAtEndOfMovie by remember { mutableStateOf(false) }
    var subtitleOffsetMs by remember { mutableLongStateOf(0L) }
    var remoteSubResults by remember { mutableStateOf<List<RemoteSubtitleInfo>>(emptyList()) }
    var remoteSubStatus by remember { mutableStateOf<String?>(null) }
    var isSearchingRemoteSubs by remember { mutableStateOf(false) }

    LaunchedEffect(itemId, seriesId) {
        itemInfo = repository.getItemDetail(itemId).getOrNull()
        segments = repository.getMediaSegments(itemId)
        nextEpisode = seriesId?.let { repository.getNextEpisode(it, itemId) }
        nextEpisodeCountdown = null
        nextEpisodeCancelled = false
    }

    // Automatic display refresh-rate matching (23.976 / 24 / 25 / 30 fps) for Android TV
    DisposableEffect(sessionSettings.autoRefreshRate, plan?.mediaSource?.id) {
        val act = context as? android.app.Activity
        val window = act?.window
        val origModeId = window?.attributes?.preferredDisplayModeId ?: 0
        if (sessionSettings.autoRefreshRate && window != null) {
            val vStream = plan?.mediaSource?.videoStream
            val fps = vStream?.realFrameRate?.takeIf { it > 1f } ?: vStream?.averageFrameRate?.takeIf { it > 1f }
            if (fps != null) {
                runCatching {
                    @Suppress("DEPRECATION")
                    val display = act.windowManager.defaultDisplay
                    val curMode = display.mode
                    val match = display.supportedModes
                        .filter { it.physicalWidth == curMode.physicalWidth && it.physicalHeight == curMode.physicalHeight }
                        .minByOrNull { m ->
                            val r = m.refreshRate
                            val ratio = r / fps
                            val nearestInt = kotlin.math.round(ratio).coerceAtLeast(1f)
                            kotlin.math.abs(r - fps * nearestInt)
                        }
                    if (match != null && match.modeId != curMode.modeId) {
                        val lp = window.attributes
                        lp.preferredDisplayModeId = match.modeId
                        window.attributes = lp
                    }
                }
            }
        }
        onDispose {
            if (window != null && window.attributes.preferredDisplayModeId != origModeId) {
                runCatching {
                    val lp = window.attributes
                    lp.preferredDisplayModeId = origModeId
                    window.attributes = lp
                }
            }
        }
    }

    val exoPlayer = remember {
        val currentSession = repository.session
        val authHeader = buildString {
            append("MediaBrowser Client=\"Cinefin TV\", ")
            append("Device=\"Android TV\", ")
            append("DeviceId=\"${currentSession.deviceId}\", ")
            append("Version=\"1.0.0\"")
            if (currentSession.accessToken.isNotBlank()) {
                append(", Token=\"${currentSession.accessToken}\"")
            }
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setDefaultRequestProperties(mapOf("Authorization" to authHeader))

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setSeekBackIncrementMs(sessionSettings.skipBackSeconds * 1000L)
            .setSeekForwardIncrementMs(sessionSettings.skipForwardSeconds * 1000L)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Sleep timer tick (every 60s)
    LaunchedEffect(sleepTimerMinutesLeft) {
        val mins = sleepTimerMinutesLeft ?: return@LaunchedEffect
        if (mins <= 0) {
            exoPlayer.pause()
            onExit()
            return@LaunchedEffect
        }
        delay(60_000L)
        sleepTimerMinutesLeft = (mins - 1).coerceAtLeast(0)
    }

    // #7 Trigger next episode countdown near Outro or configurable creditsCountdownSeconds (unless sleep-at-end is set)
    val creditsLeadMs = sessionSettings.creditsCountdownSeconds.coerceAtLeast(0) * 1000L
    val inOutroForCountdown = remember(positionMs, durationMs, segments, creditsLeadMs) {
        if (creditsLeadMs <= 0L) false
        else segments.any { it.type.equals("Outro", true) && positionMs in it.startMs..it.endMs } ||
            (durationMs > 60_000L && positionMs >= durationMs - creditsLeadMs)
    }
    LaunchedEffect(inOutroForCountdown, nextEpisode, nextEpisodeCancelled, sleepAtEndOfMovie) {
        val next = nextEpisode
        if (inOutroForCountdown && next != null && !nextEpisodeCancelled && !sleepAtEndOfMovie) {
            for (sec in 10 downTo 1) {
                nextEpisodeCountdown = sec
                delay(1000L)
            }
            nextEpisodeCountdown = null
            onPlayNextEpisode(next)
        } else {
            nextEpisodeCountdown = null
        }
    }

    // Night dialogue boost (Audio Night Mode via LoudnessEnhancer)
    DisposableEffect(exoPlayer, sessionSettings.audioNightMode) {
        var enhancer: LoudnessEnhancer? = null
        if (sessionSettings.audioNightMode) {
            runCatching {
                val sid = exoPlayer.audioSessionId
                if (sid != C.AUDIO_SESSION_ID_UNSET && sid != 0) {
                    enhancer = LoudnessEnhancer(sid).apply {
                        setTargetGain(450) // gentle +4.5 dB boost for clearer dialogue at night
                        enabled = true
                    }
                }
            }
        }
        onDispose {
            runCatching {
                enhancer?.enabled = false
                enhancer?.release()
            }
        }
    }

    fun matchesLang(langCode: String?, label: String?, target: String): Boolean {
        val l = langCode?.lowercase()?.trim().orEmpty()
        val lbl = label?.lowercase()?.trim().orEmpty()
        return when (target) {
            "spa" -> isSpanishTrack(langCode, label)
            "eng" -> l in setOf("en", "eng", "en-us", "en-gb") || lbl.contains("english") || lbl.contains("inglés") || lbl.contains("ingles")
            "fra" -> l in setOf("fr", "fra", "fre") || lbl.contains("french") || lbl.contains("francés") || lbl.contains("frances")
            "ita" -> l in setOf("it", "ita") || lbl.contains("italian") || lbl.contains("italiano")
            "jpn" -> l in setOf("ja", "jpn") || lbl.contains("japanese") || lbl.contains("japonés") || lbl.contains("japones")
            else -> false
        }
    }

    fun extractTracks(tracks: Tracks) {
        val aList = mutableListOf<SelectableTrack>()
        val sList = mutableListOf<SelectableTrack>()
        var anySubSelected = false

        tracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                if (!group.isSupported) continue
                val fmt = group.getTrackFormat(tIdx)
                val isSelected = group.isTrackSelected(tIdx)
                val displayName = listOfNotNull(
                    fmt.label?.takeIf { it.isNotBlank() },
                    fmt.language?.takeIf { it.isNotBlank() }?.uppercase(),
                    fmt.sampleMimeType?.substringAfter("/")?.uppercase()
                ).distinct().joinToString(" · ").ifBlank { "Pista ${tIdx + 1}" }

                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> aList.add(
                        SelectableTrack(
                            label = displayName,
                            language = fmt.language,
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            selected = isSelected,
                            mediaTrackGroup = group.mediaTrackGroup
                        )
                    )
                    C.TRACK_TYPE_TEXT -> {
                        if (isSelected) anySubSelected = true
                        sList.add(
                            SelectableTrack(
                                label = displayName,
                                language = fmt.language,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                selected = isSelected,
                                mediaTrackGroup = group.mediaTrackGroup,
                                isForced = isForcedSubtitleTrack(displayName, fmt.selectionFlags)
                            )
                        )
                    }
                }
            }
        }
        audioTracks = aList
        subtitleTracks = sList
        subtitlesDisabled = !anySubSelected

        // Apply requested Spanish/Subtitled mode OR Moonfin-style global audio/subtitle preferences
        if (!appliedInitialAudioMode && (aList.isNotEmpty() || sList.isNotEmpty())) {
            appliedInitialAudioMode = true
            val builder = exoPlayer.trackSelectionParameters.buildUpon()
            when (audioMode) {
                AudioMode.SPANISH_AUDIO -> {
                    val esAudio = aList.firstOrNull { isSpanishTrack(it.language, it.label) }
                    if (esAudio != null) {
                        builder.setOverrideForType(TrackSelectionOverride(esAudio.mediaTrackGroup, esAudio.trackIndex))
                    }
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    subtitlesDisabled = true
                }
                AudioMode.WITH_SPANISH_SUBS -> {
                    val origAudio = aList.firstOrNull { !isSpanishTrack(it.language, it.label) }
                    if (origAudio != null) {
                        builder.setOverrideForType(TrackSelectionOverride(origAudio.mediaTrackGroup, origAudio.trackIndex))
                    }
                    // Always prefer COMPLETE (non-forced) subtitles when user explicitly chooses "Reproducir con subtítulos"
                    val fullSubs = sList.filterNot { it.isForced }
                    val esSub = fullSubs.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                        ?: fullSubs.firstOrNull { isSpanishTrack(it.language, it.label) }
                        ?: fullSubs.firstOrNull()
                        ?: sList.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                        ?: sList.firstOrNull { isSpanishTrack(it.language, it.label) }
                        ?: sList.firstOrNull()
                    if (esSub != null) {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        builder.setOverrideForType(TrackSelectionOverride(esSub.mediaTrackGroup, esSub.trackIndex))
                        subtitlesDisabled = false
                    }
                }
                AudioMode.DEFAULT -> {
                    val savedPref = repository.prefs.getJellyfinTrackPref(itemId, seriesId ?: itemInfo?.seriesId)
                    if (savedPref != null) {
                        val savedAudio = aList.firstOrNull { savedPref.audioLabel != null && it.label == savedPref.audioLabel }
                            ?: aList.firstOrNull { savedPref.audioLang != null && matchesLang(it.language, it.label, savedPref.audioLang) }
                        if (savedAudio != null) {
                            builder.setOverrideForType(TrackSelectionOverride(savedAudio.mediaTrackGroup, savedAudio.trackIndex))
                        }
                        if (savedPref.subDisabled) {
                            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            subtitlesDisabled = true
                        } else {
                            val savedSub = sList.firstOrNull { savedPref.subLabel != null && it.label == savedPref.subLabel }
                                ?: sList.firstOrNull { savedPref.subLang != null && matchesLang(it.language, it.label, savedPref.subLang) }
                            if (savedSub != null) {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                builder.setOverrideForType(TrackSelectionOverride(savedSub.mediaTrackGroup, savedSub.trackIndex))
                                subtitlesDisabled = false
                            }
                        }
                    } else {
                    val prefAudio = if (sessionSettings.preferredAudioLang == "orig") {
                        aList.firstOrNull { !isSpanishTrack(it.language, it.label) }
                    } else {
                        aList.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredAudioLang) }
                    }
                    if (prefAudio != null) {
                        builder.setOverrideForType(TrackSelectionOverride(prefAudio.mediaTrackGroup, prefAudio.trackIndex))
                    }
                    val chosenAudioIsSpanish = prefAudio?.let { isSpanishTrack(it.language, it.label) }
                        ?: aList.firstOrNull { it.selected }?.let { isSpanishTrack(it.language, it.label) }
                        ?: false

                    when (sessionSettings.subtitleMode) {
                        "off" -> {
                            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            subtitlesDisabled = true
                        }
                        "always" -> {
                            val fullSubs = sList.filterNot { it.isForced }
                            val sub = fullSubs.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                                ?: fullSubs.firstOrNull()
                                ?: sList.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                                ?: sList.firstOrNull()
                            if (sub != null) {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                builder.setOverrideForType(TrackSelectionOverride(sub.mediaTrackGroup, sub.trackIndex))
                                subtitlesDisabled = false
                            }
                        }
                        "smart" -> {
                            if (!chosenAudioIsSpanish) {
                                val fullSubs = sList.filterNot { it.isForced }
                                val sub = fullSubs.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                                    ?: fullSubs.firstOrNull()
                                    ?: sList.firstOrNull { matchesLang(it.language, it.label, sessionSettings.preferredSubtitleLang) }
                                    ?: sList.firstOrNull()
                                if (sub != null) {
                                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    builder.setOverrideForType(TrackSelectionOverride(sub.mediaTrackGroup, sub.trackIndex))
                                    subtitlesDisabled = false
                                }
                            } else {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                subtitlesDisabled = true
                            }
                        }
                        else -> Unit
                    }
                    }
                }
            }
            exoPlayer.trackSelectionParameters = builder.build()
        }
    }

    fun loadStream(useTranscode: Boolean, resumeMs: Long) {
        isPreparing = true
        isBuffering = true
        errorMessage = null
        reportedStart = false
        appliedInitialAudioMode = false
        scope.launch {
            val result = repository.buildPlaybackPlan(
                itemId = itemId,
                startPositionTicks = resumeMs * 10_000L,
                forceTranscode = useTranscode,
                preferredMediaSourceId = preferredMediaSourceId
            )
            result.onSuccess { newPlan ->
                plan = newPlan
                val subConfigs = newPlan.externalSubtitles.map { ext ->
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(ext.url))
                        .setMimeType(ext.mimeType)
                        .setLanguage(ext.language)
                        .setLabel(ext.label)
                        .setSelectionFlags(
                            if (ext.streamIndex == newPlan.selectedSubtitleIndex) C.SELECTION_FLAG_DEFAULT else 0
                        )
                        .build()
                }
                val itemBuilder = MediaItem.Builder()
                    .setUri(Uri.parse(newPlan.streamUrl))
                    .setSubtitleConfigurations(subConfigs)
                if (newPlan.isHls) {
                    itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }

                exoPlayer.setMediaItem(itemBuilder.build())
                exoPlayer.prepare()
                if (!newPlan.isHls && resumeMs > 1000L) {
                    exoPlayer.seekTo(resumeMs)
                }
                exoPlayer.playWhenReady = true
            }.onFailure { err ->
                errorMessage = err.message ?: "No se pudo iniciar la reproducción"
            }
            isPreparing = false
        }
    }

    fun bumpHud() {
        hudVisible = true
        hudInteractionTick++
    }

    fun reportStopAndExit() {
        val currentPlan = plan
        val posTicks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        if (currentPlan != null) {
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching { repository.reportPlaybackStopped(currentPlan, itemId, posTicks) }
            }
        }
        onExit()
    }

    // Stop playback cleanly when the user leaves the app (e.g. pressing OS Home button)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                reportStopAndExit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun handleBackAction() {
        when {
            panelMode != TrackPanelMode.NONE -> panelMode = TrackPanelMode.NONE
            showDiagnostics -> showDiagnostics = false
            nextEpisodeCountdown != null -> nextEpisodeCancelled = true
            hudVisible -> hudVisible = false
            else -> reportStopAndExit()
        }
    }

    BackHandler { handleBackAction() }

    // Listen to ExoPlayer events + SyncPlay bidirectional sync
    DisposableEffect(exoPlayer) {
        var applyingRemoteSync = false
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        if (SyncPlayState.activeGroup.value != null) {
            val ses = repository.session
            SyncPlayState.connectSocket(ses.serverUrl, ses.accessToken, ses.deviceId)
        }
        SyncPlayState.remoteCommandHandler = { cmd, ticks ->
            mainHandler.post {
                applyingRemoteSync = true
                when (cmd) {
                    "Pause" -> exoPlayer.pause()
                    "Unpause", "Play" -> exoPlayer.play()
                    "Seek" -> if (ticks != null) exoPlayer.seekTo(ticks / 10_000L)
                    "Stop" -> reportStopAndExit()
                }
                mainHandler.postDelayed({ applyingRemoteSync = false }, 250L)
            }
        }
        val listener = object : Player.Listener {
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK &&
                    !applyingRemoteSync &&
                    SyncPlayState.activeGroup.value != null
                ) {
                    val ticks = newPosition.positionMs.coerceAtLeast(0L) * 10_000L
                    scope.launch { repository.syncPlaySeek(ticks) }
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    if (!reportedStart) {
                        reportedStart = true
                        plan?.let { p ->
                            val posTicks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
                            scope.launch { repository.reportPlaybackStart(p, itemId, posTicks) }
                        }
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    val next = nextEpisode
                    if (sleepAtEndOfMovie || next == null) {
                        reportStopAndExit()
                    } else {
                        onPlayNextEpisode(next)
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!applyingRemoteSync && SyncPlayState.activeGroup.value != null) {
                    scope.launch {
                        if (playing) repository.syncPlayUnpause() else repository.syncPlayPause()
                    }
                }
                plan?.let { p ->
                    val posTicks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
                    scope.launch {
                        repository.reportPlaybackProgress(
                            plan = p,
                            itemId = itemId,
                            positionTicks = posTicks,
                            isPaused = !playing,
                            eventName = if (playing) "unpause" else "pause"
                        )
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractTracks(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!forceTranscode) {
                    // Zero-click automatic fallback to server HLS transcoding
                    errorMessage = null
                    isBuffering = true
                    forceTranscode = true
                } else {
                    errorMessage = "Error de reproducción (${error.errorCodeName})."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            SyncPlayState.remoteCommandHandler = null
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(itemId, forceTranscode) {
        val currentPos = if (plan != null) exoPlayer.currentPosition.coerceAtLeast(startPositionMs) else startPositionMs
        loadStream(forceTranscode, currentPos)
    }

    // Update progress bar every second
    LaunchedEffect(Unit) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            delay(1000)
        }
    }

    // Report playback progress to Jellyfin every 15 seconds
    LaunchedEffect(plan, isPlaying) {
        val currentPlan = plan ?: return@LaunchedEffect
        while (isPlaying) {
            delay(15_000)
            val posTicks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
            repository.reportPlaybackProgress(currentPlan, itemId, posTicks, isPaused = false)
        }
    }

    // Auto-hide HUD after configured timeout
    LaunchedEffect(hudVisible, hudInteractionTick, isPlaying, panelMode, showDiagnostics) {
        if (hudVisible && isPlaying && panelMode == TrackPanelMode.NONE && !showDiagnostics) {
            delay(sessionSettings.hudTimeoutSeconds * 1000L)
            hudVisible = false
        }
    }

    val drawerFocus = remember { FocusRequester() }
    LaunchedEffect(hudVisible) {
        if (hudVisible) {
            runCatching { playPauseFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }
    LaunchedEffect(panelMode) {
        if (panelMode != TrackPanelMode.NONE) {
            delay(80)
            runCatching { drawerFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                        handleBackAction()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        bumpHud()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        exoPlayer.seekForward()
                        bumpHud()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        exoPlayer.seekBack()
                        bumpHud()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!hudVisible) {
                            exoPlayer.seekBack()
                            bumpHud()
                            true
                        } else {
                            bumpHud()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!hudVisible) {
                            exoPlayer.seekForward()
                            bumpHud()
                            true
                        } else {
                            bumpHud()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!hudVisible) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            bumpHud()
                            true
                        } else {
                            bumpHud()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> {
                        if (!hudVisible) {
                            bumpHud()
                            true
                        } else {
                            bumpHud()
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Video Surface (ExoPlayer PlayerView)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = when (sessionSettings.aspectMode) {
                        "zoom" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    subtitleView?.apply {
                        val style = when (sessionSettings.subtitleStyle) {
                            "box" -> CaptionStyleCompat(
                                AndroidColor.rgb(221, 215, 204),
                                AndroidColor.argb(175, 8, 9, 12),
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_NONE,
                                AndroidColor.TRANSPARENT,
                                null
                            )
                            "yellow" -> CaptionStyleCompat(
                                AndroidColor.rgb(227, 199, 118),
                                AndroidColor.TRANSPARENT,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.argb(230, 0, 0, 0),
                                null
                            )
                            else -> CaptionStyleCompat(
                                AndroidColor.rgb(221, 215, 204),
                                AndroidColor.TRANSPARENT,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.argb(220, 0, 0, 0),
                                null
                            )
                        }
                        setStyle(style)
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, sessionSettings.subtitleSizeSp)
                    }
                }
            },
            update = { pv ->
                pv.subtitleView?.apply {
                    val style = when (sessionSettings.subtitleStyle) {
                        "box" -> CaptionStyleCompat(
                            AndroidColor.rgb(221, 215, 204),
                            AndroidColor.argb(175, 8, 9, 12),
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_NONE,
                            AndroidColor.TRANSPARENT,
                            null
                        )
                        "yellow" -> CaptionStyleCompat(
                            AndroidColor.rgb(227, 199, 118),
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            AndroidColor.argb(230, 0, 0, 0),
                            null
                        )
                        else -> CaptionStyleCompat(
                            AndroidColor.rgb(221, 215, 204),
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            AndroidColor.argb(220, 0, 0, 0),
                            null
                        )
                    }
                    setStyle(style)
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, sessionSettings.subtitleSizeSp)
                    val padFrac = when (sessionSettings.subtitlePosition) {
                        "mid" -> 0.12f
                        "high" -> 0.18f
                        else -> 0.06f
                    }
                    setBottomPaddingFraction(padFrac)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Moving cinema reel icon while preparing or buffering playback
        if ((isPreparing || isBuffering) && errorMessage == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isPreparing) 0.55f else 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CinefinFilmReelLoader(size = 64.dp)
                    Text(
                        text = if (isPreparing) "Preparando proyección…" else "Cargando…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextSecondary
                    )
                }
            }
        }

        // Error overlay with one-click transcoding fallback
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(48.dp)
                ) {
                    Text(
                        text = errorMessage ?: "Error",
                        style = MaterialTheme.typography.titleLarge,
                        color = CinefinColors.TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!forceTranscode) {
                            CinefinButton(
                                text = "Reintentar transcodificando (HLS)",
                                icon = Icons.Rounded.SwapHoriz,
                                primary = true,
                                onClick = { forceTranscode = true }
                            )
                        }
                        CinefinButton(
                            text = "Salir",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            primary = false,
                            onClick = { reportStopAndExit() }
                        )
                    }
                }
            }
        }

        // Skip Intro / Outro segment floating pill (Plex-style!)
        val activeSegment = remember(positionMs, segments) {
            segments.firstOrNull {
                (it.type.equals("Intro", true) || it.type.equals("Outro", true) || it.type.equals("Recap", true)) &&
                    positionMs in it.startMs..(it.endMs - 1000L)
            }
        }
        if (activeSegment != null && errorMessage == null && nextEpisodeCountdown == null) {
            val label = when {
                activeSegment.type.equals("Intro", true) -> s.skipIntro
                activeSegment.type.equals("Recap", true) -> s.skipRecap
                else -> s.skipCredits
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 36.dp, bottom = if (hudVisible) 136.dp else 44.dp)
            ) {
                CinefinButton(
                    text = label,
                    icon = Icons.Rounded.FastForward,
                    primary = true,
                    onClick = {
                        exoPlayer.seekTo(activeSegment.endMs)
                        bumpHud()
                    }
                )
            }
        }

        // Next episode 10s countdown card
        val nextEpCard = nextEpisode
        val cd = nextEpisodeCountdown
        if (nextEpCard != null && cd != null && errorMessage == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 36.dp, bottom = if (hudVisible) 136.dp else 44.dp)
                    .width(340.dp)
                    .background(CinefinColors.Surface.copy(alpha = 0.94f), RoundedCornerShape(12.dp))
                    .border(1.dp, CinefinColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SIGUIENTE EPISODIO EN ${cd}S",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
                Text(
                    text = nextEpCard.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = CinefinColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CinefinButton(
                        text = "Ver ahora",
                        icon = Icons.Rounded.SkipNext,
                        primary = true,
                        onClick = { onPlayNextEpisode(nextEpCard) }
                    )
                    CinefinButton(
                        text = "Cancelar",
                        primary = false,
                        onClick = { nextEpisodeCancelled = true }
                    )
                }
            }
        }

        // Minimal Filmin-style Player HUD
        AnimatedVisibility(
            visible = hudVisible && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top scrim + title bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 36.dp, vertical = 26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CinefinButton(
                        text = s.exit,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        primary = false,
                        onClick = { reportStopAndExit() }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = CinefinColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    val effectiveSeriesId = seriesId ?: itemInfo?.seriesId
                    if (!effectiveSeriesId.isNullOrBlank()) {
                        CinefinButton(
                            text = if (s.isEnglish) "Full series" else "Ver serie",
                            icon = Icons.Rounded.Tv,
                            primary = false,
                            onClick = {
                                scope.launch {
                                    plan?.let { p ->
                                        repository.reportPlaybackStopped(p, itemId, exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L)
                                    }
                                    onOpenSeries(effectiveSeriesId)
                                }
                            }
                        )
                    }
                    val activeSyncGroup by SyncPlayState.activeGroup.collectAsState()
                    activeSyncGroup?.let { (_, groupName) ->
                        Text(
                            text = "👥 $groupName",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = CinefinColors.AccentFocus,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                .border(0.75.dp, CinefinColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    val methodLabel = if (plan?.playMethod == "Transcode") "HLS TRANSCODE" else "DIRECT PLAY"
                    CinefinButton(
                        text = if (showDiagnostics) s.hideInfo else s.info,
                        icon = Icons.Rounded.Info,
                        primary = showDiagnostics,
                        onClick = {
                            showDiagnostics = !showDiagnostics
                            bumpHud()
                        }
                    )
                    Text(
                        text = methodLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (plan?.playMethod == "Transcode") CinefinColors.Gold else CinefinColors.Accent,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                            .border(
                                1.dp,
                                (if (plan?.playMethod == "Transcode") CinefinColors.Gold else CinefinColors.Accent)
                                    .copy(alpha = 0.6f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // Plain-language Diagnostics panel (codec, bitrate, transcode reason)
                AnimatedVisibility(
                    visible = showDiagnostics && plan != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 86.dp, end = 36.dp)
                ) {
                    val p = plan
                    if (p != null) {
                        val src = p.mediaSource
                        val vStream = src.videoStream
                        val aStream = p.audioStreams.firstOrNull { it.index == p.selectedAudioIndex }
                            ?: p.audioStreams.firstOrNull()
                        val sStream = p.subtitleStreams.firstOrNull { it.index == p.selectedSubtitleIndex }
                        val bitrateMbps = (src.bitrate ?: vStream?.bitRate)?.let {
                            String.format("%.1f Mbps", it / 1_000_000.0)
                        } ?: "Desconocido"
                        val reason = when {
                            p.playMethod == "DirectPlay" -> "Reproducción directa sin pérdida ni recodificación."
                            forceTranscode -> "Forzado manualmente a modo compatibilidad HLS."
                            !src.supportsDirectPlay -> "El contenedor o códec no es compatible de forma directa en este dispositivo."
                            else -> "Limitación de bitrate o formato de subtítulos/audio."
                        }
                        Column(
                            modifier = Modifier
                                .width(360.dp)
                                .background(CinefinColors.Surface.copy(alpha = 0.94f), RoundedCornerShape(10.dp))
                                .border(1.dp, CinefinColors.Border, RoundedCornerShape(10.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "PANEL DE DIAGNÓSTICO",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinefinColors.Accent
                            )
                            Text(
                                text = "Modo: ${if (p.playMethod == "DirectPlay") "Direct Play" else "Transcodificación HLS"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextPrimary
                            )
                            Text(
                                text = "Motivo: $reason",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary
                            )
                            Text(
                                text = "Vídeo: ${src.resolutionLabel} · ${vStream?.codec?.uppercase() ?: "—"} · ${src.container?.uppercase() ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextPrimary
                            )
                            Text(
                                text = "Bitrate: $bitrateMbps${src.sizeLabel?.let { "  ·  Tamaño: $it" } ?: ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary
                            )
                            Text(
                                text = "Audio: ${aStream?.label ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Subtítulo: ${if (subtitlesDisabled) "Desactivado" else sStream?.label ?: "Integrado / Auto"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Informative Pause card (Pausa informativa: director, year, curiosity/tagline, remaining & ends-at)
                if (!isPlaying && !isPreparing && !isBuffering && panelMode == TrackPanelMode.NONE && !showDiagnostics) {
                    val info = itemInfo
                    val remMins = ((durationMs - positionMs).coerceAtLeast(60_000L) / 60_000L).toInt()
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 36.dp, bottom = 54.dp)
                            .fillMaxWidth(0.56f)
                            .background(CinefinColors.Background.copy(alpha = 0.80f), RoundedCornerShape(12.dp))
                            .border(0.75.dp, CinefinColors.Border, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "EN PAUSA",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinefinColors.Accent
                        )
                        Text(
                            text = info?.displayTitle ?: title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = CinefinColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            info?.directors?.firstOrNull()?.name,
                            info?.productionYear?.toString(),
                            info?.countryLabel,
                            if (durationMs > 0L) "Quedan $remMins min · Termina a las ${formatEndsAtTime(remMins)}" else null
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.AccentFocus
                            )
                        }
                        val curiosity = info?.taglines?.firstOrNull()?.takeIf { it.isNotBlank() }
                            ?: info?.overview?.takeIf { it.isNotBlank() }
                        if (!curiosity.isNullOrBlank()) {
                            Text(
                                text = curiosity,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // #12 Clickable director & cast chips/avatars on pause + #6 "Seen in" chips
                        val pausePeople = remember(info?.id) {
                            (info?.directors.orEmpty().take(1) + info?.cast.orEmpty().take(5))
                        }
                        var seenByPerson by remember(itemId) { mutableStateOf<Map<String, BaseItemDto>>(emptyMap()) }
                        LaunchedEffect(itemId, info?.id) {
                            if (pausePeople.isNotEmpty()) {
                                val ids = pausePeople.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()
                                val lib = repository.getLibraryMoviesForInsights().getOrDefault(emptyList())
                                val map = HashMap<String, BaseItemDto>()
                                lib.forEach { m ->
                                    if (!m.isPlayed || m.id == itemId) return@forEach
                                    m.people.forEach { p ->
                                        if (p.id in ids && !map.containsKey(p.id)) map[p.id] = m
                                    }
                                }
                                seenByPerson = map
                            }
                        }
                        if (pausePeople.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                pausePeople.take(4).forEach { p ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CinefinFilterChip(
                                            label = p.name,
                                            selected = false,
                                            onClick = {
                                                scope.launch {
                                                    plan?.let { pl ->
                                                        repository.reportPlaybackStopped(pl, itemId, exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L)
                                                    }
                                                    onOpenPerson(p.id, p.name)
                                                }
                                            }
                                        )
                                        seenByPerson[p.id]?.let { seen ->
                                            Text(
                                                text = "${if (s.isEnglish) "Also:" else "También:"} ${seen.name}${seen.productionYear?.let { " ($it)" } ?: ""}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = CinefinColors.AccentFocus,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.width(150.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom scrim + progress + controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f))
                            )
                        )
                        .padding(horizontal = 36.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Track / Chapters / Sleep / Remote Subtitles drawer
                    if (panelMode != TrackPanelMode.NONE) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .heightIn(max = 300.dp)
                                .background(CinefinColors.Surface.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
                                .border(1.dp, CinefinColors.Border, RoundedCornerShape(10.dp))
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (panelMode) {
                                TrackPanelMode.AUDIO -> {
                                    Text("PISTAS DE AUDIO", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                                    if (audioTracks.isEmpty()) {
                                        Text("No hay pistas adicionales", color = CinefinColors.TextMuted)
                                    }
                                    audioTracks.forEachIndexed { idx, track ->
                                        CinefinFilterChip(
                                            label = track.label,
                                            selected = track.selected,
                                            modifier = if (idx == 0) Modifier.focusRequester(drawerFocus) else Modifier,
                                            onClick = {
                                                exoPlayer.trackSelectionParameters =
                                                    exoPlayer.trackSelectionParameters.buildUpon()
                                                        .setOverrideForType(TrackSelectionOverride(track.mediaTrackGroup, track.trackIndex))
                                                        .build()
                                                repository.prefs.saveJellyfinTrackPref(
                                                    itemId = itemId,
                                                    seriesId = seriesId ?: itemInfo?.seriesId,
                                                    audioLang = track.language,
                                                    audioLabel = track.label
                                                )
                                                panelMode = TrackPanelMode.NONE
                                                bumpHud()
                                            }
                                        )
                                    }
                                }
                                TrackPanelMode.SUBTITLES -> {
                                    Text("SUBTÍTULOS", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tamaño:",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = CinefinColors.TextSecondary
                                        )
                                        CinefinButton(
                                            text = "A-",
                                            primary = false,
                                            onClick = {
                                                val next = (sessionSettings.subtitleSizeSp - 2f).coerceAtLeast(14f)
                                                repository.prefs.updatePlayerSettings(subtitleSizeSp = next)
                                                bumpHud()
                                            }
                                        )
                                        Text(
                                            text = "${sessionSettings.subtitleSizeSp.toInt()} sp",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CinefinColors.AccentFocus
                                        )
                                        CinefinButton(
                                            text = "A+",
                                            primary = false,
                                            onClick = {
                                                val next = (sessionSettings.subtitleSizeSp + 2f).coerceAtMost(36f)
                                                repository.prefs.updatePlayerSettings(subtitleSizeSp = next)
                                                bumpHud()
                                            }
                                        )
                                        listOf("shadow" to "Sombra", "box" to "Caja", "yellow" to "Ámbar").forEach { (st, lbl) ->
                                            CinefinFilterChip(
                                                label = lbl,
                                                selected = sessionSettings.subtitleStyle == st,
                                                onClick = {
                                                    repository.prefs.updatePlayerSettings(subtitleStyle = st)
                                                    bumpHud()
                                                }
                                            )
                                        }
                                        listOf("low" to "Baja", "mid" to "Media", "high" to "Alta").forEach { (pos, lbl) ->
                                            CinefinFilterChip(
                                                label = lbl,
                                                selected = sessionSettings.subtitlePosition == pos,
                                                onClick = {
                                                    repository.prefs.updatePlayerSettings(subtitlePosition = pos)
                                                    bumpHud()
                                                }
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CinefinFilterChip(
                                            label = "Desactivados",
                                            selected = subtitlesDisabled,
                                            modifier = Modifier.focusRequester(drawerFocus),
                                            onClick = {
                                                exoPlayer.trackSelectionParameters =
                                                    exoPlayer.trackSelectionParameters.buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                        .build()
                                                subtitlesDisabled = true
                                                repository.prefs.saveJellyfinTrackPref(
                                                    itemId = itemId,
                                                    seriesId = seriesId ?: itemInfo?.seriesId,
                                                    subDisabled = true
                                                )
                                                panelMode = TrackPanelMode.NONE
                                                bumpHud()
                                            }
                                        )
                                        CinefinButton(
                                            text = "Buscar subtítulos",
                                            icon = Icons.Rounded.Search,
                                            primary = false,
                                            onClick = {
                                                panelMode = TrackPanelMode.REMOTE_SUBS
                                                remoteSubStatus = null
                                                isSearchingRemoteSubs = true
                                                scope.launch {
                                                    repository.searchRemoteSubtitles(itemId, sessionSettings.preferredSubtitleLang)
                                                        .onSuccess { list ->
                                                            remoteSubResults = list.take(15)
                                                            if (list.isEmpty()) remoteSubStatus = "No se encontraron subtítulos remotos (revisa el plugin OpenSubtitles en Jellyfin)."
                                                        }
                                                        .onFailure {
                                                            remoteSubResults = emptyList()
                                                            remoteSubStatus = "El servidor no devolvió subtítulos remotos."
                                                        }
                                                    isSearchingRemoteSubs = false
                                                }
                                            }
                                        )
                                    }
                                    // Live subtitle offset control for external SRT tracks
                                    val firstExternalSrt = plan?.externalSubtitles?.firstOrNull {
                                        it.mimeType == "application/x-subrip" || it.url.contains(".srt", true)
                                    }
                                    if (firstExternalSrt != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Sincronía: ${if (subtitleOffsetMs >= 0) "+" else ""}${subtitleOffsetMs / 1000.0} s",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = CinefinColors.TextSecondary
                                            )
                                            listOf(-500L to "-0.5s", 500L to "+0.5s", 0L to "0s").forEach { (delta, lbl) ->
                                                CinefinFilterChip(
                                                    label = lbl,
                                                    selected = delta == 0L && subtitleOffsetMs == 0L,
                                                    onClick = {
                                                        val newOffset = if (delta == 0L) 0L else subtitleOffsetMs + delta
                                                        subtitleOffsetMs = newOffset
                                                        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                                        val p = plan ?: return@CinefinFilterChip
                                                        scope.launch {
                                                            val shiftedUri = withContext(Dispatchers.IO) {
                                                                runCatching {
                                                                    val req = Request.Builder().url(firstExternalSrt.url).build()
                                                                    repository.okHttpClient.newCall(req).execute().use { r ->
                                                                        val raw = r.body?.string() ?: return@withContext null
                                                                        val shifted = shiftSrtText(raw, newOffset)
                                                                        val f = File(context.cacheDir, "cinefin_shifted.srt")
                                                                        f.writeText(shifted)
                                                                        Uri.fromFile(f)
                                                                    }
                                                                }.getOrNull()
                                                            }
                                                            if (shiftedUri != null) {
                                                                val subCfg = MediaItem.SubtitleConfiguration.Builder(shiftedUri)
                                                                    .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                                                                    .setLanguage(firstExternalSrt.language)
                                                                    .setLabel("${firstExternalSrt.label} (${newOffset / 1000.0}s)")
                                                                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                                                    .build()
                                                                val mi = MediaItem.Builder()
                                                                    .setUri(Uri.parse(p.streamUrl))
                                                                    .setSubtitleConfigurations(listOf(subCfg))
                                                                    .apply { if (p.isHls) setMimeType(MimeTypes.APPLICATION_M3U8) }
                                                                    .build()
                                                                exoPlayer.setMediaItem(mi)
                                                                exoPlayer.prepare()
                                                                exoPlayer.seekTo(currentPos)
                                                                exoPlayer.playWhenReady = true
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    subtitleTracks.forEach { track ->
                                        CinefinFilterChip(
                                            label = track.label,
                                            selected = !subtitlesDisabled && track.selected,
                                            onClick = {
                                                exoPlayer.trackSelectionParameters =
                                                    exoPlayer.trackSelectionParameters.buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                        .setOverrideForType(TrackSelectionOverride(track.mediaTrackGroup, track.trackIndex))
                                                        .build()
                                                subtitlesDisabled = false
                                                repository.prefs.saveJellyfinTrackPref(
                                                    itemId = itemId,
                                                    seriesId = seriesId ?: itemInfo?.seriesId,
                                                    subLang = track.language,
                                                    subLabel = track.label,
                                                    subDisabled = false
                                                )
                                                panelMode = TrackPanelMode.NONE
                                                bumpHud()
                                            }
                                        )
                                    }
                                }
                                TrackPanelMode.REMOTE_SUBS -> {
                                    Text("BUSCAR SUBTÍTULOS EN SERVIDOR", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                                    if (isSearchingRemoteSubs) {
                                        CinefinFilmReelLoader(size = 32.dp)
                                    } else {
                                        remoteSubStatus?.let {
                                            Text(it, style = MaterialTheme.typography.bodyMedium, color = CinefinColors.TextSecondary)
                                        }
                                        remoteSubResults.forEach { sub ->
                                            val label = buildList {
                                                add(sub.name.ifBlank { sub.providerName ?: "Subtítulo" })
                                                sub.format?.uppercase()?.let { add(it) }
                                                if (sub.isHashMatch == true) add("★ Exacto")
                                            }.joinToString(" · ")
                                            CinefinFilterChip(
                                                label = label,
                                                selected = false,
                                                onClick = {
                                                    remoteSubStatus = "Descargando…"
                                                    scope.launch {
                                                        repository.downloadRemoteSubtitle(itemId, sub.id)
                                                            .onSuccess {
                                                                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                                                panelMode = TrackPanelMode.NONE
                                                                loadStream(forceTranscode, pos)
                                                            }
                                                            .onFailure { err ->
                                                                remoteSubStatus = err.message ?: "Error al descargar subtítulo"
                                                            }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                TrackPanelMode.CHAPTERS -> {
                                    Text("CAPÍTULOS", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                                    val chapters = itemInfo?.chapters.orEmpty()
                                    if (chapters.isEmpty()) {
                                        Text("Este archivo no incluye capítulos", style = MaterialTheme.typography.bodyMedium, color = CinefinColors.TextMuted)
                                    }
                                    chapters.forEachIndexed { idx, ch ->
                                        val chLabel = "${formatDurationMs(ch.startPositionMs)}  ·  ${ch.name?.takeIf { it.isNotBlank() } ?: "Capítulo ${idx + 1}"}"
                                        CinefinFilterChip(
                                            label = chLabel,
                                            selected = false,
                                            modifier = if (idx == 0) Modifier.focusRequester(drawerFocus) else Modifier,
                                            onClick = {
                                                exoPlayer.seekTo(ch.startPositionMs)
                                                panelMode = TrackPanelMode.NONE
                                                bumpHud()
                                            }
                                        )
                                    }
                                }
                                TrackPanelMode.SLEEP -> {
                                    Text("TEMPORIZADOR DE SUEÑO", style = MaterialTheme.typography.labelSmall, color = CinefinColors.Accent)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CinefinFilterChip(
                                            label = "Desactivado",
                                            selected = sleepTimerMinutesLeft == null && !sleepAtEndOfMovie,
                                            modifier = Modifier.focusRequester(drawerFocus),
                                            onClick = {
                                                sleepTimerMinutesLeft = null
                                                sleepAtEndOfMovie = false
                                                panelMode = TrackPanelMode.NONE
                                            }
                                        )
                                        listOf(30, 60, 90).forEach { mins ->
                                            CinefinFilterChip(
                                                label = "$mins min",
                                                selected = sleepTimerMinutesLeft == mins,
                                                onClick = {
                                                    sleepTimerMinutesLeft = mins
                                                    sleepAtEndOfMovie = false
                                                    panelMode = TrackPanelMode.NONE
                                                }
                                            )
                                        }
                                        CinefinFilterChip(
                                            label = "Al terminar",
                                            selected = sleepAtEndOfMovie,
                                            onClick = {
                                                sleepTimerMinutesLeft = null
                                                sleepAtEndOfMovie = true
                                                panelMode = TrackPanelMode.NONE
                                            }
                                        )
                                    }
                                }
                                TrackPanelMode.NONE -> Unit
                            }
                        }
                    }

                    // D-pad interactive seek bar + time metadata
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        CinefinDpadSeekBar(
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onSeek = { targetMs ->
                                exoPlayer.seekTo(targetMs)
                                positionMs = targetMs
                                bumpHud()
                            },
                            onInteraction = { bumpHud() },
                            formatTime = ::formatDurationMs,
                            stepSeconds = sessionSettings.skipBackSeconds.coerceIn(10, 30),
                            previewContent = { previewMs ->
                                val tpMap = itemInfo?.trickplay
                                if (!tpMap.isNullOrEmpty()) {
                                    val msKey = plan?.mediaSource?.id?.takeIf { tpMap.containsKey(it) } ?: tpMap.keys.first()
                                    val byWidth = tpMap[msKey]
                                    val widthEntry = byWidth?.entries
                                        ?.sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                                        ?.firstOrNull { (it.key.toIntOrNull() ?: 0) >= 240 }
                                        ?: byWidth?.entries?.lastOrNull()
                                    if (widthEntry != null && widthEntry.value.interval > 0L) {
                                        val info = widthEntry.value
                                        val tw = info.tileWidth.coerceAtLeast(1)
                                        val th = info.tileHeight.coerceAtLeast(1)
                                        val frameIdx = (previewMs / info.interval).toInt().coerceAtLeast(0)
                                        val perSheet = tw * th
                                        val sheetIdx = frameIdx / perSheet
                                        val inSheet = frameIdx % perSheet
                                        val col = inSheet % tw
                                        val row = inSheet / tw
                                        val sheetUrl = repository.trickplayTileUrl(itemId, widthEntry.key.toIntOrNull() ?: info.width, sheetIdx, msKey)
                                        var tileBmp by remember(sheetUrl, col, row) { mutableStateOf<android.graphics.Bitmap?>(null) }
                                        LaunchedEffect(sheetUrl, col, row) {
                                            tileBmp = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    val loader = coil.ImageLoader(context)
                                                    val req = coil.request.ImageRequest.Builder(context).data(sheetUrl).allowHardware(false).build()
                                                    val full = (loader.execute(req).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                                                        ?: return@runCatching null
                                                    val cw = (full.width / tw).coerceAtLeast(1)
                                                    val ch = (full.height / th).coerceAtLeast(1)
                                                    val sx = (col * cw).coerceIn(0, (full.width - cw).coerceAtLeast(0))
                                                    val sy = (row * ch).coerceIn(0, (full.height - ch).coerceAtLeast(0))
                                                    android.graphics.Bitmap.createBitmap(full, sx, sy, cw, ch)
                                                }.getOrNull()
                                            }
                                        }
                                        tileBmp?.let { bmp ->
                                            androidx.compose.foundation.Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .width(184.dp)
                                                    .height(104.dp)
                                                    .background(Color.Black, RoundedCornerShape(6.dp))
                                                    .border(1.dp, CinefinColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDurationMs(positionMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = CinefinColors.TextPrimary
                            )
                            val remMins = ((durationMs - positionMs).coerceAtLeast(60_000L) / 60_000L).toInt()
                            Text(
                                text = if (durationMs > 0L) "-${formatDurationMs((durationMs - positionMs).coerceAtLeast(0L))} · Termina ${formatEndsAtTime(remMins)}" else "",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = CinefinColors.TextSecondary
                            )
                        }
                    }

                    // Controls row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CinefinButton(
                            text = if (isPlaying) s.pause else s.play,
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                bumpHud()
                            },
                            modifier = Modifier.focusRequester(playPauseFocus)
                        )
                        CinefinButton(
                            text = "-${sessionSettings.skipBackSeconds}s",
                            icon = Icons.Rounded.Replay10,
                            primary = false,
                            onClick = {
                                exoPlayer.seekBack()
                                bumpHud()
                            }
                        )
                        CinefinButton(
                            text = "+${sessionSettings.skipForwardSeconds}s",
                            icon = Icons.Rounded.Forward30,
                            primary = false,
                            onClick = {
                                exoPlayer.seekForward()
                                bumpHud()
                            }
                        )
                        CinefinButton(
                            text = "${playbackSpeed}x",
                            primary = playbackSpeed != 1.0f,
                            onClick = {
                                playbackSpeed = when (playbackSpeed) {
                                    1.0f -> 1.25f
                                    1.25f -> 1.5f
                                    1.5f -> 0.75f
                                    else -> 1.0f
                                }
                                exoPlayer.setPlaybackSpeed(playbackSpeed)
                                bumpHud()
                            }
                        )

                        Spacer(Modifier.weight(1f))

                        if (!itemInfo?.chapters.isNullOrEmpty()) {
                            CinefinButton(
                                text = s.chapters,
                                icon = Icons.AutoMirrored.Rounded.List,
                                primary = panelMode == TrackPanelMode.CHAPTERS,
                                onClick = {
                                    panelMode = if (panelMode == TrackPanelMode.CHAPTERS) TrackPanelMode.NONE else TrackPanelMode.CHAPTERS
                                    bumpHud()
                                }
                            )
                        }
                        CinefinButton(
                            text = when {
                                sleepAtEndOfMovie -> if (s.isEnglish) "End" else "Fin"
                                sleepTimerMinutesLeft != null -> "${sleepTimerMinutesLeft}m"
                                else -> s.sleepTimer
                            },
                            icon = Icons.Rounded.Bedtime,
                            primary = panelMode == TrackPanelMode.SLEEP || sleepTimerMinutesLeft != null || sleepAtEndOfMovie,
                            onClick = {
                                panelMode = if (panelMode == TrackPanelMode.SLEEP) TrackPanelMode.NONE else TrackPanelMode.SLEEP
                                bumpHud()
                            }
                        )
                        CinefinButton(
                            text = s.audio,
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            primary = panelMode == TrackPanelMode.AUDIO,
                            onClick = {
                                panelMode = if (panelMode == TrackPanelMode.AUDIO) TrackPanelMode.NONE else TrackPanelMode.AUDIO
                                bumpHud()
                            }
                        )
                        CinefinButton(
                            text = s.subtitles,
                            icon = Icons.Rounded.Subtitles,
                            primary = panelMode == TrackPanelMode.SUBTITLES,
                            onClick = {
                                panelMode = if (panelMode == TrackPanelMode.SUBTITLES) TrackPanelMode.NONE else TrackPanelMode.SUBTITLES
                                bumpHud()
                            }
                        )
                        CinefinButton(
                            text = if (forceTranscode) "Usar Direct Play" else "Transcodificar",
                            icon = Icons.Rounded.SwapHoriz,
                            primary = false,
                            onClick = {
                                forceTranscode = !forceTranscode
                                bumpHud()
                            }
                        )
                    }
                }
            }
        }
    }
}
