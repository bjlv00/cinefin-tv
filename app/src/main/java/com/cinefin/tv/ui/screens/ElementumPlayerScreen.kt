package com.cinefin.tv.ui.screens

import android.app.Activity
import android.view.KeyEvent
import android.view.WindowManager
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.cinefin.tv.data.api.ElementumClient
import com.cinefin.tv.data.api.ElementumConfig
import com.cinefin.tv.data.api.ElementumFileChoice
import com.cinefin.tv.data.api.ElementumPlaybackSession
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun ElementumPlayerScreen(
    config: ElementumConfig,
    title: String,
    uri: String,
    type: String,
    tmdbId: Int,
    season: Int?,
    episode: Int?,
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

    val exoPlayer = remember {
        val factory = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .build()
            .apply { playWhenReady = true }
    }

    fun stopAndExit() {
        val sid = session?.id
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
        exoPlayer.stop()
        if (!sid.isNullOrBlank()) {
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching { ElementumClient.stopPlayback(config, sid) }
            }
        }
        onExit()
    }

    fun handleBack() {
        if (hudVisible && streamReadyUrl != null && errorMsg == null) hudVisible = false
        else stopAndExit()
    }

    BackHandler { handleBack() }

    // Keep screen awake during playback
    DisposableEffect(Unit) {
        val win = (context as? Activity)?.window
        win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Stop cleanly when user presses OS Home button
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
                    if (current.resumeSeconds > 5.0) {
                        exoPlayer.seekTo((current.resumeSeconds * 1000.0).toLong())
                    }
                }
            }
            "error" -> errorMsg = current.error ?: "Error de Elementum"
            "stopped" -> onExit()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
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

    // Keep Elementum session alive (it drops sessions idle > 60s)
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

    LaunchedEffect(hudVisible, isPlaying, hudTick) {
        if (hudVisible && isPlaying && streamReadyUrl != null) {
            delay(4500)
            hudVisible = false
        }
    }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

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
                    else -> {
                        if (!hudVisible && streamReadyUrl != null) { hudVisible = true; hudTick++ }
                        false
                    }
                }
            }
    ) {
        if (streamReadyUrl != null) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { useController = false; player = exoPlayer } },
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

        if (streamReadyUrl != null && isBuffering) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CinefinFilmReelLoader(size = 54.dp)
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
        AnimatedVisibility(visible = hudVisible && streamReadyUrl != null && errorMsg == null, enter = fadeIn(), exit = fadeOut()) {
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
                    val frac = if (durMs > 0) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(2.dp))) {
                        Box(Modifier.fillMaxWidth(frac).height(4.dp).background(CinefinColors.Accent, RoundedCornerShape(2.dp)))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(fmtMs(posMs), fontSize = 12.sp, color = CinefinColors.TextSecondary)
                        Text(if (durMs > 0) "-${fmtMs((durMs - posMs).coerceAtLeast(0L))}" else "", fontSize = 12.sp, color = CinefinColors.TextSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CinefinButton(
                            text = if (isPlaying) s.pause else s.play,
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play(); hudTick++ }
                        )
                        CinefinButton("-15s", { exoPlayer.seekTo((exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L)); hudTick++ }, icon = Icons.Rounded.Replay10, primary = false)
                        CinefinButton("+30s", { exoPlayer.seekTo((exoPlayer.currentPosition + 30_000L).coerceAtMost(durMs.coerceAtLeast(0L))); hudTick++ }, icon = Icons.Rounded.Forward30, primary = false)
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
