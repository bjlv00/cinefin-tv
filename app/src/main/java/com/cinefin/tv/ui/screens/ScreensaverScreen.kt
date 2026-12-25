package com.cinefin.tv.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.delay

@Composable
fun ScreensaverOverlay(
    repository: JellyfinRepository,
    onDismiss: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }

    BackHandler { onDismiss() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        items = repository.getScreensaverItems(limit = 45).getOrDefault(emptyList())
    }

    LaunchedEffect(items.size) {
        if (items.size > 1) {
            while (true) {
                delay(12_000)
                index = (index + 1) % items.size
            }
        }
    }

    val currentItem = items.getOrNull(index)
    val backdropUrl = currentItem?.let { repository.backdropImageUrl(it, maxWidth = 1920) }

    // Gentle Ken Burns drift across the full movie still
    val infinite = rememberInfiniteTransition(label = "kenBurns")
    val scale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kbScale"
    )
    val shiftX by infinite.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kbShiftX"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .onPreviewKeyEvent { ev ->
                if (ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (currentItem != null) onOpenItem(currentItem) else onDismiss()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (items.isNotEmpty()) index = (index + 1) % items.size
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (items.isNotEmpty()) index = (index - 1 + items.size) % items.size
                        true
                    }
                    else -> {
                        onDismiss()
                        true
                    }
                }
            }
    ) {
        // Full movie image, softly dimmed for dark-room comfort without hiding the frame
        Crossfade(
            targetState = backdropUrl,
            animationSpec = tween(durationMillis = 1600),
            label = "ssBackdrop"
        ) { url ->
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = currentItem?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = shiftX
                            alpha = 0.82f
                        }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(CinefinColors.Background))
            }
        }

        // Soft bottom gradient strictly behind the title so the photography stays clear
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.45f),
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )

        // Prominent clean movie title + subtle metadata
        if (currentItem != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 52.dp, vertical = 44.dp)
            ) {
                Text(
                    text = currentItem.name,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = CinefinColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val meta = listOfNotNull(
                        currentItem.directors.firstOrNull()?.name,
                        currentItem.productionYear?.toString(),
                        currentItem.countryLabel
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.titleMedium,
                            color = CinefinColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    currentItem.communityRating?.takeIf { it > 0f }?.let { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CinefinColors.Gold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = String.format("%.1f", r),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinefinColors.TextPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }
    }
}
