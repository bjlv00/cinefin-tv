package com.cinefin.tv.ui.screens

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.api.ElementumFileChoice
import com.cinefin.tv.data.api.ElementumPlaybackSession
import com.cinefin.tv.data.api.OpenSubtitleResult
import com.cinefin.tv.data.api.OpenSubtitlesClient
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinDpadSeekBar
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.CinefinFilterChip
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class ElPlayerPanel { NONE, AUDIO, SUBTITLES, OS_SEARCH }

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementumPlayerScreen(
    config: ElementumConfig,
    title: String,
    uri: String,
    type: String,
    tmdbId: Int,
    season: Int?,
    episode: Int?,
    streamName: String? = null,
    preferredAudioLang: String = "spa",
    preferredSubLang: String = "spa",
    subtitleStyle: String = "shadow",
    subtitleSizeSp: Float = 22f,
    subtitlePosition: String = "low",
    initialPositionMs: Long = 0L,
    savedAudioLang: String? = null,
    savedSubLang: String? = null,
    savedSubDisabled: Boolean = false,
    initialSubOffsetMs: Long = 0L,
    onSubtitleSizeChange: (Float) -> Unit = {},
    onSubtitleStyleChange: (String) -> Unit = {},
    onSubtitlePositionChange: (String) -> Unit = {},
    onTrackPrefChange: (audioLang: String?, subLang: String?, subDisabled: Boolean?) -> Unit = { _, _, _ -> },
    onSubOffsetChange: (Long) -> Unit = {},
    onSaveProgress: (posMs: Long, durMs: Long) -> Unit = { _, _ -> },
    onExit: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var session by remember { mutableStateOf<ElementumPlaybackSession?>(null) }
    var fileChoices by remember { mutableStateOf<List<ElementumFileChoice>>(emptyList()) }
    var chosenFileIndex by remember { mutableStateOf<Int?>(null) }
    var streamReadyUrl by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var posMs by remember { mutableLongStateOf(0L) }
    var durMs by remember { mutableLongStateOf(0L) }
    var hudVisible by remember { mutableStateOf(true) }
    var hudTick by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf(ElPlayerPanel.NONE) }
    var tracksVersion by remember { mutableIntStateOf(0) }
    var hasStopped by remember { mutableStateOf(false) }

    // OpenSubtitles state
    var externalSubFile by remember { mutableStateOf<File?>(null) }
    var externalSubLabel by remember { mutableStateOf<String?>(null) }
    var externalSubOffsetMs by remember(initialSubOffsetMs) { mutableLongStateOf(initialSubOffsetMs) }
    var pendingSelectExtSub by remember { mutableStateOf(false) }
    var pendingAudioId by remember { mutableStateOf<String?>(null) }
    var smartTracksApplied by remember { mutableStateOf(false) }
    var activeSubStatus by remember { mutableStateOf<String?>(null) }
    var osNotice by remember { mutableStateOf<String?>(null) }
    var osQuery by remember { mutableStateOf(title.replace(Regex("·.*$"), "").trim()) }
    var osLang by remember { mutableStateOf(preferredSubLang.ifBlank { "spa" }) }
    var osResults by remember { mutableStateOf<List<OpenSubtitleResult>>(emptyList()) }
    var osSearching by remember { mutableStateOf(false) }
    var osError by remember { mutableStateOf<String?>(null) }
    var osDownloading by remember { mutableStateOf(false) }
    var autoHashChecked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var aspectMode by remember { mutableStateOf("fit") } // fit | fill | zoom
    var liveSubSizeSp by remember(subtitleSizeSp) { mutableStateOf(subtitleSizeSp.coerceIn(14f, 36f)) }
    var liveSubStyle by remember(subtitleStyle) { mutableStateOf(subtitleStyle) }
    var liveSubPos by remember(subtitlePosition) { mutableStateOf(subtitlePosition) }

    val exoPlayer = remember {
        val httpFactory = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        // Wrap with DefaultDataSource so ExoPlayer can read BOTH http(s):// streams AND file:// OpenSubtitles SRT/VTT files
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply { playWhenReady = true }
    }

    fun normalizeIsoLang(raw: String?): String {
        return when (raw?.lowercase()?.trim()) {
            "spa", "es", "es-es", "es-419", "es-mx" -> "es"
            "eng", "en", "en-us", "en-gb" -> "en"
            "fra", "fre", "fr" -> "fr"
            "deu", "ger", "de" -> "de"
            "ita", "it" -> "it"
            "por", "pt" -> "pt"
            "jpn", "ja" -> "ja"
            "kor", "ko" -> "ko"
            else -> raw?.lowercase()?.take(2) ?: "es"
        }
    }

    fun formatReadableTrack(f: androidx.media3.common.Format, isAudio: Boolean, fallbackIdx: Int): String {
        val langName = when (normalizeIsoLang(f.language)) {
            "es" -> "Español"
            "en" -> "Inglés"
            "fr" -> "Francés"
            "de" -> "Alemán"
            "it" -> "Italiano"
            "pt" -> "Portugués"
            "ja" -> "Japonés"
            "ko" -> "Coreano"
            "ca" -> "Catalán"
            "eu" -> "Euskera"
            "gl" -> "Gallego"
            "ru" -> "Ruso"
            "zh" -> "Chino"
            else -> f.language?.uppercase()?.takeIf { it.isNotBlank() } ?: if (isAudio) "Audio ${fallbackIdx + 1}" else "Sub ${fallbackIdx + 1}"
        }
        val codec = f.sampleMimeType?.substringAfter("/")?.uppercase()
            ?.replace("E-AC3", "E-AC3")
            ?.replace("AC3", "AC3")
            ?.replace("MP4A-LATM", "AAC")
            ?.replace("SUBRIP", "SRT")
            ?.replace("VTT", "VTT")
            ?.replace("SSA", "ASS")
            ?.replace("PGSSUB", "PGS")
            ?.replace("DVBSUB", "DVB")
            ?.takeIf { it.isNotBlank() && it != "UNKNOWN" }
        val channels = if (isAudio && f.channelCount > 0) {
            when (f.channelCount) {
                8 -> "7.1"
                6 -> "5.1"
                2 -> "2.0"
                1 -> "1.0"
                else -> "${f.channelCount}ch"
            }
        } else null
        val origin = if (!isAudio && f.id == "opensubtitles_ext") "[OpenSubtitles]"
        else if (!isAudio) "[Integrado]" else null
        val extraLabel = f.label?.takeIf { it.isNotBlank() && !it.equals(langName, true) && !it.contains("OpenSubtitles", true) }
        return listOfNotNull(origin, langName, extraLabel, codec, channels).joinToString(" · ")
    }

    fun attachExternalSubtitle(file: File, label: String, lang: String) {
        val url = streamReadyUrl ?: return
        val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = exoPlayer.isPlaying
        val mime = if (file.extension.equals("vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
        val isoLang = normalizeIsoLang(lang)

        // Preserve currently selected audio track ID before replacing MediaItem
        pendingAudioId = exoPlayer.currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.let { g ->
                (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it).id }
            }

        val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file))
            .setId("opensubtitles_ext")
            .setMimeType(mime)
            .setLanguage(isoLang)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setSubtitleConfigurations(listOf(subConfig))
            .build()

        pendingSelectExtSub = true
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setPreferredTextLanguage(isoLang)
            .build()

        exoPlayer.setMediaItem(mediaItem, resumePos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
    }

    fun applyOpenSubtitle(sub: OpenSubtitleResult, autoTag: Boolean = false) {
        osDownloading = true
        scope.launch {
            OpenSubtitlesClient.downloadSubtitle(context, sub)
                .onSuccess { file ->
                    externalSubFile = file
                    externalSubLabel = "OpenSubtitles · ${sub.language.uppercase()}"
                    val savedOff = initialSubOffsetMs
                    if (savedOff != 0L) {
                        OpenSubtitlesClient.writeShiftedSrt(context, file, savedOff)
                            .onSuccess { shifted ->
                                externalSubOffsetMs = savedOff
                                attachExternalSubtitle(shifted, externalSubLabel!!, sub.language)
                            }
                            .onFailure {
                                externalSubOffsetMs = 0L
                                attachExternalSubtitle(file, externalSubLabel!!, sub.language)
                            }
                    } else {
                        externalSubOffsetMs = 0L
                        attachExternalSubtitle(file, externalSubLabel!!, sub.language)
                    }
                    osNotice = if (autoTag) {
                        if (s.isEnglish) "Exact subtitle auto-downloaded" else "Subtítulo exacto descargado"
                    } else {
                        if (s.isEnglish) "Subtitle loaded" else "Subtítulo cargado"
                    }
                    Toast.makeText(context, osNotice, Toast.LENGTH_SHORT).show()
                    panel = ElPlayerPanel.NONE
                }
                .onFailure { err ->
                    osError = err.message ?: "Error"
                    Toast.makeText(context, "OpenSubtitles: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            osDownloading = false
        }
    }

    fun shiftExternalSubtitle(deltaMs: Long) {
        val baseFile = externalSubFile ?: return
        val newOffset = if (deltaMs == 0L) 0L else externalSubOffsetMs + deltaMs
        scope.launch {
            OpenSubtitlesClient.writeShiftedSrt(context, baseFile, newOffset)
                .onSuccess { shifted ->
                    externalSubOffsetMs = newOffset
                    onSubOffsetChange(newOffset)
                    attachExternalSubtitle(shifted, externalSubLabel ?: "OpenSubtitles", osLang)
                }
        }
    }

    fun searchOpenSubtitles() {
        val q = osQuery.trim()
        if (q.isBlank()) return
        osSearching = true
        osError = null
        scope.launch {
            OpenSubtitlesClient.searchByQuery(
                query = q,
                lang = osLang,
                season = season,
                episode = episode,
                expectedRelease = streamName
            ).onSuccess { osResults = it }
                .onFailure { osError = it.message ?: "Error" }
            osSearching = false
        }
    }

    fun stopAndExit() {
        if (hasStopped) return
        hasStopped = true
        val sid = session?.id
        val finalPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val finalDur = exoPlayer.duration.coerceAtLeast(0L)
        if (finalPos >= 10_000L) onSaveProgress(finalPos, finalDur)
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        if (!sid.isNullOrBlank()) {
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching { ElementumClient.stopPlayback(config, sid) }
            }
        }
        onExit()
    }

    fun handleBack() {
        when {
            panel == ElPlayerPanel.OS_SEARCH -> panel = ElPlayerPanel.SUBTITLES
            panel != ElPlayerPanel.NONE -> panel = ElPlayerPanel.NONE
            hudVisible && streamReadyUrl != null && errorMsg == null -> hudVisible = false
            else -> stopAndExit()
        }
    }

    BackHandler { handleBack() }

    // Keep screen awake during playback
    DisposableEffect(Unit) {
        val win = (context as? Activity)?.window
        win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Stop cleanly when leaving the app (OS Home button / background)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stopAndExit()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Start & poll Elementum playback session until ready
    LaunchedEffect(uri, chosenFileIndex) {
        errorMsg = null
        streamReadyUrl = null
        fileChoices = emptyList()
        autoHashChecked = false
        val startRes = ElementumClient.startPlayback(
            cfg = config,
            uri = uri,
            type = type,
            tmdbId = tmdbId,
            season = season,
            episode = episode,
            fileIndex = chosenFileIndex
        )
        val initial = startRes.getOrElse {
            errorMsg = it.message ?: "Error"
            return@LaunchedEffect
        }
        session = initial

        var current = initial
        while (current.state != "ready" && current.state != "error" && current.state != "stopped") {
            if (current.state == "choosing_file") {
                fileChoices = current.files
                return@LaunchedEffect
            }
            delay(1000)
            val polled = ElementumClient.pollPlayback(config, current.id).getOrNull() ?: continue
            current = polled
            session = polled
        }

        when (current.state) {
            "ready" -> {
                val url = current.streamUrl
                if (url.isNullOrBlank()) {
                    errorMsg = "stream_url vacío"
                } else {
                    streamReadyUrl = url
                    exoPlayer.setMediaItem(MediaItem.fromUri(url))
                    exoPlayer.prepare()
                    val resumeTarget = maxOf(
                        if (current.resumeSeconds > 5.0) (current.resumeSeconds * 1000.0).toLong() else 0L,
                        initialPositionMs
                    )
                    if (resumeTarget > 10_000L) {
                        exoPlayer.seekTo(resumeTarget)
                    }
                }
            }
            "error" -> errorMsg = current.error ?: "Error de Elementum"
            "stopped" -> stopAndExit()
        }
    }

    // Automatic OpenSubtitles exact-match check (moviehash via HTTP Range -> exact release fallback)
    LaunchedEffect(streamReadyUrl) {
        val url = streamReadyUrl ?: return@LaunchedEffect
        if (autoHashChecked) return@LaunchedEffect
        autoHashChecked = true

        val hashPair = OpenSubtitlesClient.computeStreamHash(url)
        val exactFromHash = if (hashPair != null) {
            OpenSubtitlesClient.searchByHash(
                hashHex = hashPair.first,
                byteSize = hashPair.second,
                lang = osLang,
                expectedRelease = streamName
            ).getOrDefault(emptyList()).firstOrNull { it.isExactHashMatch }
        } else null

        if (exactFromHash != null) {
            applyOpenSubtitle(exactFromHash, autoTag = true)
            return@LaunchedEffect
        }

        // Exact release-name match fallback (strictly exact normalized name, never random guess)
        if (!streamName.isNullOrBlank()) {
            val fromQuery = OpenSubtitlesClient.searchByQuery(
                query = title,
                lang = osLang,
                season = season,
                episode = episode,
                expectedRelease = streamName
            ).getOrDefault(emptyList())
            val exactRelease = fromQuery.firstOrNull { it.isExactReleaseMatch }
            if (exactRelease != null) {
                applyOpenSubtitle(exactRelease, autoTag = true)
                return@LaunchedEffect
            }
        }

        osNotice = if (s.isEnglish) {
            "No exact subtitle match found. Use Subtitles to search."
        } else {
            "Sin coincidencia exacta en OpenSubtitles. Usa Subtítulos para buscar."
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                tracksVersion++
                // Explicitly force-select the downloaded OpenSubtitles track once ExoPlayer loads it
                if (pendingSelectExtSub) {
                    val builder = exoPlayer.trackSelectionParameters.buildUpon()
                    var matchedExt = false
                    tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.forEach { g ->
                        for (i in 0 until g.length) {
                            val fmt = g.getTrackFormat(i)
                            if (fmt.id == "opensubtitles_ext" || (fmt.label?.contains("OpenSubtitles", true) == true)) {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                builder.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                activeSubStatus = formatReadableTrack(fmt, isAudio = false, fallbackIdx = i)
                                matchedExt = true
                                break
                            }
                        }
                    }
                    // Restore user's previously chosen audio track if available
                    val prevAudioId = pendingAudioId
                    if (prevAudioId != null) {
                        tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.forEach { g ->
                            for (i in 0 until g.length) {
                                if (g.getTrackFormat(i).id == prevAudioId) {
                                    builder.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                    pendingAudioId = null
                                    break
                                }
                            }
                        }
                    }
                    if (matchedExt) {
                        pendingSelectExtSub = false
                        exoPlayer.trackSelectionParameters = builder.build()
                    }
                } else {
                    if (!smartTracksApplied && (tracks.groups.any { it.type == C.TRACK_TYPE_AUDIO } || tracks.groups.any { it.type == C.TRACK_TYPE_TEXT })) {
                        smartTracksApplied = true
                        val targetAudio = (savedAudioLang ?: preferredAudioLang).lowercase().take(2)
                        val targetSub = (savedSubLang ?: preferredSubLang).lowercase().take(2)
                        val b = exoPlayer.trackSelectionParameters.buildUpon()
                        var changed = false
                        // Pre-select preferred audio if present
                        if (targetAudio.isNotBlank()) {
                            outerAudio@ for (g in tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }) {
                                for (i in 0 until g.length) {
                                    val fl = (g.getTrackFormat(i).language ?: "").lowercase()
                                    if (fl.startsWith(targetAudio) || (targetAudio == "sp" && fl.startsWith("es")) || (targetAudio == "es" && fl.startsWith("sp"))) {
                                        b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                        changed = true
                                        break@outerAudio
                                    }
                                }
                            }
                        }
                        // Pre-select saved subtitle preference
                        if (savedSubDisabled) {
                            b.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            changed = true
                        } else if (!savedSubLang.isNullOrBlank() && targetSub.isNotBlank()) {
                            val textCandidates = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                                .flatMap { g -> (0 until g.length).map { i -> g to i } }
                            val isForcedFmt: (androidx.media3.common.Format) -> Boolean = { f ->
                                val lbl = (f.label ?: "").lowercase()
                                (f.selectionFlags and C.SELECTION_FLAG_FORCED) != 0 ||
                                    lbl.contains("forced") || lbl.contains("forzad") || lbl.contains("signs") || lbl.contains("songs")
                            }
                            val matchesTarget: (androidx.media3.common.Format) -> Boolean = { f ->
                                val fl = (f.language ?: "").lowercase()
                                fl.startsWith(targetSub) || (targetSub == "sp" && fl.startsWith("es")) || (targetSub == "es" && fl.startsWith("sp"))
                            }
                            val chosen = textCandidates.firstOrNull { (g, i) -> val f = g.getTrackFormat(i); !isForcedFmt(f) && matchesTarget(f) }
                                ?: textCandidates.firstOrNull { (g, i) -> matchesTarget(g.getTrackFormat(i)) }
                            if (chosen != null) {
                                b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(chosen.first.mediaTrackGroup, chosen.second))
                                changed = true
                            }
                        }
                        if (changed) exoPlayer.trackSelectionParameters = b.build()
                    }
                    val disabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                    activeSubStatus = if (disabled) {
                        if (s.isEnglish) "Off" else "Desactivados"
                    } else {
                        val selectedText = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                            .firstNotNullOfOrNull { g ->
                                (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { idx ->
                                    formatReadableTrack(g.getTrackFormat(idx), isAudio = false, fallbackIdx = idx)
                                }
                            }
                        selectedText ?: if (s.isEnglish) "None selected" else "Ninguna pista activa"
                    }
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY && exoPlayer.duration > 0) durMs = exoPlayer.duration
                if (state == Player.STATE_ENDED) stopAndExit()
            }
            override fun onPlayerError(error: PlaybackException) {
                errorMsg = "ExoPlayer: ${error.errorCodeName}"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Keep Elementum session alive (it stops idle sessions after 60s)
    LaunchedEffect(streamReadyUrl, session?.id) {
        val sid = session?.id ?: return@LaunchedEffect
        if (streamReadyUrl == null) return@LaunchedEffect
        var tick = 0
        while (true) {
            delay(1000)
            posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) durMs = exoPlayer.duration
            tick++
            if (tick % 10 == 0) {
                if (posMs >= 10_000L) onSaveProgress(posMs, durMs)
                ElementumClient.reportPlaybackProgress(
                    cfg = config,
                    sessionId = sid,
                    positionSeconds = posMs / 1000.0,
                    durationSeconds = durMs / 1000.0,
                    paused = !isPlaying
                )
            }
        }
    }

    LaunchedEffect(hudVisible, isPlaying, hudTick, panel) {
        if (hudVisible && isPlaying && streamReadyUrl != null && panel == ElPlayerPanel.NONE) {
            delay(4500)
            hudVisible = false
        }
    }

    LaunchedEffect(osNotice) {
        if (osNotice != null) {
            delay(5000)
            osNotice = null
        }
    }

    val popupFirstFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(panel, hudVisible, streamReadyUrl) {
        when {
            panel != ElPlayerPanel.NONE -> {
                delay(80)
                runCatching { popupFirstFocus.requestFocus() }
            }
            hudVisible && streamReadyUrl != null -> {
                delay(60)
                runCatching { playPauseFocus.requestFocus() }
            }
            else -> {
                delay(60)
                runCatching { focusRequester.requestFocus() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                        handleBack()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        hudVisible = true; hudTick++
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!hudVisible && panel == ElPlayerPanel.NONE && streamReadyUrl != null) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L))
                            hudVisible = true; hudTick++
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!hudVisible && panel == ElPlayerPanel.NONE && streamReadyUrl != null) {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 30_000L).coerceAtMost(durMs.coerceAtLeast(0L)))
                            hudVisible = true; hudTick++
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!hudVisible && panel == ElPlayerPanel.NONE && streamReadyUrl != null) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            hudVisible = true; hudTick++
                            true
                        } else false
                    }
                    else -> {
                        if (!hudVisible && streamReadyUrl != null) { hudVisible = true; hudTick++ }
                        false
                    }
                }
            }
    ) {
        if (streamReadyUrl != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        player = exoPlayer
                        subtitleView?.apply {
                            setApplyEmbeddedStyles(false)
                            setApplyEmbeddedFontSizes(false)
                            val textColor = if (subtitleStyle == "yellow") AndroidColor.parseColor("#DEC08F") else AndroidColor.parseColor("#DCD6CB")
                            val bgColor = if (subtitleStyle == "box") AndroidColor.argb(190, 6, 6, 8) else AndroidColor.TRANSPARENT
                            setStyle(
                                CaptionStyleCompat(
                                    textColor,
                                    bgColor,
                                    AndroidColor.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                    AndroidColor.BLACK,
                                    Typeface.DEFAULT_BOLD
                                )
                            )
                            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, liveSubSizeSp)
                            setBottomPaddingFraction(0.08f)
                            visibility = android.view.View.VISIBLE
                        }
                    }
                },
                update = { view ->
                    view.resizeMode = when (aspectMode) {
                        "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        "zoom" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    view.subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setApplyEmbeddedFontSizes(false)
                        val textColor = when (liveSubStyle) {
                            "yellow" -> AndroidColor.parseColor("#DEC08F")
                            "amber" -> AndroidColor.parseColor("#FFD24C")
                            else -> AndroidColor.parseColor("#DCD6CB")
                        }
                        val bgColor = if (liveSubStyle == "box") AndroidColor.argb(190, 6, 6, 8) else AndroidColor.TRANSPARENT
                        setStyle(
                            CaptionStyleCompat(
                                textColor,
                                bgColor,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                Typeface.DEFAULT_BOLD
                            )
                        )
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, liveSubSizeSp)
                        val padFrac = when (liveSubPos) {
                            "mid" -> 0.12f
                            "high" -> 0.18f
                            else -> 0.06f
                        }
                        setBottomPaddingFraction(padFrac)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Loading / buffering state from Elementum
        if (streamReadyUrl == null && fileChoices.isEmpty() && errorMsg == null) {
            val cur = session
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CinefinFilmReelLoader(size = 58.dp)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    val label = when (cur?.state) {
                        "buffering" -> "${if (s.isEnglish) "Buffering" else "Cargando buffer"} ${"%.0f".format(cur.bufferProgress)}% · ${formatBytes(cur.downloadRate)}/s · S:${cur.seeds} P:${cur.peers}"
                        else -> if (s.isEnglish) "Resolving torrent metadata…" else "Resolviendo metadatos…"
                    }
                    Text(label, color = CinefinColors.AccentFocus, fontSize = 14.sp)
                    CinefinButton(text = s.exit, icon = Icons.AutoMirrored.Rounded.ArrowBack, primary = false, onClick = ::stopAndExit)
                }
            }
        }

        if (streamReadyUrl != null && (isBuffering || osDownloading)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CinefinFilmReelLoader(size = 54.dp)
            }
        }

        // Subtle OpenSubtitles status toast pill
        osNotice?.let { notice ->
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 74.dp, end = 32.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xDD0D0E12),
                border = BorderStroke(1.dp, CinefinColors.Accent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = notice,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 12.sp,
                    color = CinefinColors.AccentFocus
                )
            }
        }

        // File selector if Elementum returns choosing_file
        if (fileChoices.isNotEmpty()) {
            Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .background(CinefinColors.Surface, RoundedCornerShape(14.dp))
                        .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        if (s.isEnglish) "Choose file to play" else "Elige el archivo a reproducir",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fileChoices, key = { it.index }) { fc ->
                            CinefinButton(
                                text = "${fc.name} (${formatBytes(fc.sizeBytes)})",
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { chosenFileIndex = fc.index }
                            )
                        }
                    }
                    CinefinButton(text = s.exit, primary = false, onClick = ::stopAndExit)
                }
            }
        }

        // Error overlay
        errorMsg?.let { msg ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(msg, color = CinefinColors.Danger, style = MaterialTheme.typography.titleMedium)
                    CinefinButton(text = s.exit, primary = true, onClick = ::stopAndExit)
                }
            }
        }

        // Player HUD
        AnimatedVisibility(
            visible = hudVisible && streamReadyUrl != null && errorMsg == null && panel == ElPlayerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
                        .padding(horizontal = 32.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CinefinButton(text = s.exit, icon = Icons.AutoMirrored.Rounded.ArrowBack, primary = false, onClick = ::stopAndExit)
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CinefinDpadSeekBar(
                        positionMs = posMs,
                        durationMs = durMs,
                        onSeek = { targetMs ->
                            exoPlayer.seekTo(targetMs)
                            posMs = targetMs
                            hudTick++
                        },
                        onInteraction = { hudTick++ },
                        formatTime = ::fmtMs,
                        stepSeconds = 15
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(fmtMs(posMs), fontSize = 12.sp, color = CinefinColors.TextSecondary)
                        Text(if (durMs > 0) "-${fmtMs((durMs - posMs).coerceAtLeast(0L))}" else "", fontSize = 12.sp, color = CinefinColors.TextSecondary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CinefinButton(
                                text = if (isPlaying) s.pause else s.play,
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                primary = true,
                                modifier = Modifier.focusRequester(playPauseFocus),
                                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play(); hudTick++ }
                            )
                            CinefinButton("-15s", { exoPlayer.seekTo((exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L)); hudTick++ }, icon = Icons.Rounded.Replay10, primary = false)
                            CinefinButton("+30s", { exoPlayer.seekTo((exoPlayer.currentPosition + 30_000L).coerceAtMost(durMs.coerceAtLeast(0L))); hudTick++ }, icon = Icons.Rounded.Forward30, primary = false)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CinefinButton("${playbackSpeed}x", {
                                val list = listOf(0.75f, 1f, 1.25f, 1.5f)
                                playbackSpeed = list[(list.indexOf(playbackSpeed) + 1) % list.size]
                                exoPlayer.setPlaybackSpeed(playbackSpeed)
                                hudTick++
                            }, primary = false)
                            CinefinButton(
                                when (aspectMode) { "fill" -> "Fill"; "zoom" -> "Zoom"; else -> "Fit" },
                                {
                                    aspectMode = when (aspectMode) { "fit" -> "fill"; "fill" -> "zoom"; else -> "fit" }
                                    hudTick++
                                },
                                primary = false
                            )
                            CinefinButton(s.audio, { panel = ElPlayerPanel.AUDIO; hudTick++ }, icon = Icons.Rounded.GraphicEq, primary = false)
                            CinefinButton(s.subtitles, { panel = ElPlayerPanel.SUBTITLES; hudTick++ }, icon = Icons.Rounded.Subtitles, primary = false)
                        }
                    }
                }
            }
        }

        // Audio / Subtitles / OpenSubtitles Search Panel
        if (panel != ElPlayerPanel.NONE) {
            val currentTracks = remember(tracksVersion) { exoPlayer.currentTracks }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(if (panel == ElPlayerPanel.OS_SEARCH) 0.88f else 0.72f)
                        .then(
                            if (panel == ElPlayerPanel.OS_SEARCH) Modifier.fillMaxHeight(0.88f)
                            else Modifier.heightIn(max = 520.dp)
                        ),
                    shape = RoundedCornerShape(14.dp),
                    color = CinefinColors.Surface,
                    border = BorderStroke(1.dp, CinefinColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (panel) {
                            ElPlayerPanel.AUDIO -> {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.audio, style = MaterialTheme.typography.headlineMedium)
                                    CinefinButton(s.close, { panel = ElPlayerPanel.NONE }, icon = Icons.Rounded.Close, primary = false, modifier = if (currentTracks.groups.none { it.type == C.TRACK_TYPE_AUDIO }) Modifier.focusRequester(popupFirstFocus) else Modifier)
                                }
                                val audioEntries = currentTracks.groups
                                    .filter { it.type == C.TRACK_TYPE_AUDIO }
                                    .flatMap { g -> (0 until g.length).map { i -> Triple(g, i, formatReadableTrack(g.getTrackFormat(i), isAudio = true, fallbackIdx = i)) } }
                                if (audioEntries.isEmpty()) {
                                    Text(if (s.isEnglish) "No alternate audio tracks." else "Sin pistas de audio alternativas.", color = CinefinColors.TextSecondary)
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(audioEntries.size) { idx ->
                                            val (g, i, lbl) = audioEntries[idx]
                                            CinefinFilterChip(
                                                label = lbl,
                                                selected = g.isTrackSelected(i),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(if (idx == 0) Modifier.focusRequester(popupFirstFocus) else Modifier),
                                                onClick = {
                                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                                        .build()
                                                    onTrackPrefChange(g.getTrackFormat(i).language, null, null)
                                                    panel = ElPlayerPanel.NONE
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            ElPlayerPanel.SUBTITLES -> {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.subtitles, style = MaterialTheme.typography.headlineMedium)
                                    CinefinButton(s.close, { panel = ElPlayerPanel.NONE }, icon = Icons.Rounded.Close, primary = false)
                                }
                                activeSubStatus?.let { status ->
                                    Text(
                                        text = "${if (s.isEnglish) "Active" else "Activa"}: $status",
                                        fontSize = 12.sp,
                                        color = CinefinColors.AccentFocus
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (s.isEnglish) "Size:" else "Tamaño:",
                                        fontSize = 13.sp,
                                        color = CinefinColors.TextSecondary,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    CinefinButton(
                                        text = "A-",
                                        primary = false,
                                        onClick = {
                                            val next = (liveSubSizeSp - 2f).coerceAtLeast(14f)
                                            liveSubSizeSp = next
                                            onSubtitleSizeChange(next)
                                        }
                                    )
                                    Text(
                                        text = "${liveSubSizeSp.toInt()} sp",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CinefinColors.AccentFocus,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    CinefinButton(
                                        text = "A+",
                                        primary = false,
                                        onClick = {
                                            val next = (liveSubSizeSp + 2f).coerceAtMost(36f)
                                            liveSubSizeSp = next
                                            onSubtitleSizeChange(next)
                                        }
                                    )
                                    listOf(
                                        "shadow" to (if (s.isEnglish) "Shadow" else "Sombra"),
                                        "box" to (if (s.isEnglish) "Box" else "Caja"),
                                        "yellow" to (if (s.isEnglish) "Amber" else "Ámbar")
                                    ).forEach { (st, lbl) ->
                                        CinefinFilterChip(lbl, liveSubStyle == st, onClick = {
                                            liveSubStyle = st
                                            onSubtitleStyleChange(st)
                                        })
                                    }
                                    listOf(
                                        "low" to (if (s.isEnglish) "Low" else "Baja"),
                                        "mid" to (if (s.isEnglish) "Mid" else "Media"),
                                        "high" to (if (s.isEnglish) "High" else "Alta")
                                    ).forEach { (pos, lbl) ->
                                        CinefinFilterChip(lbl, liveSubPos == pos, onClick = {
                                            liveSubPos = pos
                                            onSubtitlePositionChange(pos)
                                        })
                                    }
                                }
                                val textEntries = currentTracks.groups
                                    .filter { it.type == C.TRACK_TYPE_TEXT }
                                    .flatMap { g -> (0 until g.length).map { i -> Triple(g, i, formatReadableTrack(g.getTrackFormat(i), isAudio = false, fallbackIdx = i)) } }
                                if (textEntries.isNotEmpty()) {
                                    Text(
                                        text = if (s.isEnglish) "${textEntries.size} tracks available (use ↑/↓ to scroll)"
                                        else "${textEntries.size} pistas disponibles (usa ↑/↓ para desplazarte)",
                                        fontSize = 11.sp,
                                        color = CinefinColors.TextMuted
                                    )
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "sub_off") {
                                        CinefinFilterChip(
                                            label = if (s.isEnglish) "Off" else "Desactivados",
                                            selected = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT),
                                            modifier = Modifier.fillMaxWidth().focusRequester(popupFirstFocus),
                                            onClick = {
                                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                    .build()
                                                onTrackPrefChange(null, null, true)
                                                activeSubStatus = if (s.isEnglish) "Off" else "Desactivados"
                                                panel = ElPlayerPanel.NONE
                                            }
                                        )
                                    }
                                    items(textEntries.size, key = { idx -> "sub_track_$idx" }) { idx ->
                                        val (g, i, lbl) = textEntries[idx]
                                        CinefinFilterChip(
                                            label = lbl,
                                            selected = g.isTrackSelected(i),
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                                    .build()
                                                onTrackPrefChange(null, g.getTrackFormat(i).language, false)
                                                activeSubStatus = lbl
                                                panel = ElPlayerPanel.NONE
                                            }
                                        )
                                    }
                                }

                                if (externalSubFile != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${if (s.isEnglish) "SYNC OFFSET" else "DESFASE"}: ${"%+.1f".format(externalSubOffsetMs / 1000.0)}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinefinColors.Accent
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CinefinButton("-0.5s", { shiftExternalSubtitle(-500L) }, primary = false)
                                        CinefinButton("0s", { shiftExternalSubtitle(0L) }, primary = false)
                                        CinefinButton("+0.5s", { shiftExternalSubtitle(500L) }, primary = false)
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                CinefinButton(
                                    text = if (s.isEnglish) "Search on OpenSubtitles" else "Buscar en OpenSubtitles",
                                    icon = Icons.Rounded.Search,
                                    primary = true,
                                    onClick = {
                                        panel = ElPlayerPanel.OS_SEARCH
                                        if (osResults.isEmpty()) searchOpenSubtitles()
                                    }
                                )
                            }

                            ElPlayerPanel.OS_SEARCH -> {
                                val fm = LocalFocusManager.current
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("OpenSubtitles", style = MaterialTheme.typography.headlineMedium)
                                    CinefinButton(s.back, { panel = ElPlayerPanel.SUBTITLES }, icon = Icons.AutoMirrored.Rounded.ArrowBack, primary = false)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = osQuery,
                                        onValueChange = { osQuery = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { searchOpenSubtitles() }),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = CinefinColors.TextPrimary,
                                            unfocusedTextColor = CinefinColors.TextPrimary,
                                            focusedBorderColor = CinefinColors.Accent,
                                            unfocusedBorderColor = CinefinColors.Border,
                                            cursorColor = CinefinColors.Accent,
                                            focusedContainerColor = CinefinColors.Background,
                                            unfocusedContainerColor = CinefinColors.Background
                                        ),
                                        modifier = Modifier.weight(1f).focusRequester(popupFirstFocus).onPreviewKeyEvent { ev ->
                                            if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                                when (ev.nativeKeyEvent.keyCode) {
                                                    KeyEvent.KEYCODE_DPAD_DOWN -> { fm.moveFocus(FocusDirection.Down); true }
                                                    KeyEvent.KEYCODE_DPAD_UP -> { fm.moveFocus(FocusDirection.Up); true }
                                                    else -> false
                                                }
                                            } else false
                                        }
                                    )
                                    listOf("spa" to "ES", "eng" to "EN", "fra" to "FR").forEach { (code, lbl) ->
                                        CinefinFilterChip(lbl, osLang == code, onClick = {
                                            osLang = code
                                            searchOpenSubtitles()
                                        })
                                    }
                                    CinefinButton(
                                        text = if (s.isEnglish) "Search" else "Buscar",
                                        icon = Icons.Rounded.Search,
                                        primary = true,
                                        onClick = ::searchOpenSubtitles
                                    )
                                }

                                when {
                                    osSearching -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                        CinefinFilmReelLoader(size = 44.dp)
                                    }
                                    osError != null -> Text(osError ?: "Error", color = CinefinColors.Danger)
                                    osResults.isEmpty() -> Text(
                                        if (s.isEnglish) "No subtitles found." else "Sin subtítulos encontrados.",
                                        color = CinefinColors.TextSecondary
                                    )
                                    else -> LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(osResults, key = { it.id }) { sub ->
                                            var focused by remember { mutableStateOf(false) }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        if (focused) CinefinColors.AccentSoft else CinefinColors.SurfaceElevated,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .border(
                                                        width = if (focused) 1.5.dp else 0.75.dp,
                                                        color = if (focused) CinefinColors.AccentFocus else if (sub.isExactMatch) CinefinColors.Accent else CinefinColors.Border,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .onFocusChanged { focused = it.isFocused }
                                                    .focusable()
                                                    .clickable { applyOpenSubtitle(sub) }
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(sub.fileName, fontSize = 13.sp, color = CinefinColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        listOfNotNull(
                                                            sub.language.uppercase(),
                                                            sub.format.uppercase(),
                                                            "${sub.downloads} DL",
                                                            if (sub.rating > 0) "★ ${"%.1f".format(sub.rating)}" else null
                                                        ).joinToString(" · "),
                                                        fontSize = 11.sp,
                                                        color = CinefinColors.TextMuted
                                                    )
                                                }
                                                if (sub.isExactMatch) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = CinefinColors.Accent
                                                    ) {
                                                        Text(
                                                            if (s.isEnglish) "EXACT" else "EXACTO",
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = CinefinColors.TextOnAccent
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            ElPlayerPanel.NONE -> Unit
                        }
                    }
                }
            }
        }
    }
}

private fun fmtMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
