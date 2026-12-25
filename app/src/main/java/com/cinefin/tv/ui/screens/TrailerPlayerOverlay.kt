package com.cinefin.tv.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cinefin.tv.data.api.ExternalRatings
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.theme.CinefinColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TrailerPlayerOverlay(
    title: String,
    year: Int?,
    director: String?,
    remoteTrailerUrls: List<String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var videoId by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler { onDismiss() }

    LaunchedEffect(title, year, remoteTrailerUrls) {
        isLoading = true
        errorMessage = null
        val resolved = ExternalRatings.resolveTrailerVideoId(
            title = title,
            year = year,
            director = director,
            remoteTrailerUrls = remoteTrailerUrls
        )
        if (resolved != null) {
            videoId = resolved
        } else {
            errorMessage = "No se encontró un tráiler en YouTube para «$title»."
        }
        isLoading = false
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    fun openExternal(id: String) {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$id"))
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id"))
        try {
            context.startActivity(appIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(webIntent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    "No hay app de YouTube ni navegador instalado",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CinefinFilmReelLoader(size = 58.dp)
                    Text(
                        text = "Buscando tráiler de $title…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextSecondary
                    )
                }
            }
            errorMessage != null -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = errorMessage ?: "Error",
                        style = MaterialTheme.typography.titleLarge,
                        color = CinefinColors.TextPrimary
                    )
                    CinefinButton(
                        text = "Volver",
                        icon = Icons.Rounded.ArrowBack,
                        primary = true,
                        onClick = onDismiss
                    )
                }
            }
            videoId != null -> {
                val id = videoId!!
                val embedHtml = """
                    <!doctype html>
                    <html>
                    <head>
                    <meta name="viewport" content="width=device-width,initial-scale=1">
                    <style>
                      html,body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
                      iframe { width:100%; height:100%; border:0; }
                    </style>
                    </head>
                    <body>
                    <iframe
                      src="https://www.youtube-nocookie.com/embed/$id?autoplay=1&rel=0&modestbranding=1&playsinline=1&fs=1&hl=es"
                      allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                      allowfullscreen>
                    </iframe>
                    </body>
                    </html>
                """.trimIndent()

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.BLACK)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                userAgentString =
                                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            }
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadDataWithBaseURL(
                                "https://www.youtube-nocookie.com",
                                embedHtml,
                                "text/html",
                                "utf-8",
                                null
                            )
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Minimal top overlay bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent)
                    )
                )
                .padding(horizontal = 32.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CinefinButton(
                text = "Cerrar",
                icon = Icons.Rounded.ArrowBack,
                primary = false,
                onClick = onDismiss
            )
            Text(
                text = "Tráiler · $title",
                style = MaterialTheme.typography.titleLarge,
                color = CinefinColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            videoId?.let { id ->
                CinefinButton(
                    text = "Abrir en YouTube",
                    icon = Icons.Rounded.OpenInNew,
                    primary = false,
                    onClick = { openExternal(id) }
                )
            }
        }
    }
}
