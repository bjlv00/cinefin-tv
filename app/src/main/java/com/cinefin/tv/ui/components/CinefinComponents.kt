package com.cinefin.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinefin.tv.data.model.BaseItemDto
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.navigation.TopTab
import com.cinefin.tv.ui.theme.CinefinColors

val LocalFocusScreenKey = compositionLocalOf { "" }

object FocusMemory {
    private val lastFocused = mutableMapOf<String, String>()
    val pendingScreen = mutableStateOf<String?>(null)
    val restoreToken = mutableIntStateOf(0)

    fun rememberFocused(screenKey: String, itemKey: String) {
        if (screenKey.isNotBlank() && itemKey.isNotBlank()) {
            lastFocused[screenKey] = itemKey
        }
    }

    fun getLastFocused(screenKey: String): String? = lastFocused[screenKey]

    fun requestRestore(screenKey: String) {
        if (screenKey.isNotBlank() && lastFocused.containsKey(screenKey)) {
            pendingScreen.value = screenKey
            restoreToken.intValue += 1
        }
    }

    fun consumeIfMatched(screenKey: String, itemKey: String): Boolean {
        if (pendingScreen.value == screenKey && lastFocused[screenKey] == itemKey) {
            pendingScreen.value = null
            return true
        }
        return false
    }

    fun clear() {
        lastFocused.clear()
        pendingScreen.value = null
    }
}

fun Modifier.dpadTextFieldNav(
    currentText: String = "",
    allowLeftExitWhenEmpty: Boolean = true,
    allowRightExitWhenEmpty: Boolean = true
): Modifier = composed {
    val fm = LocalFocusManager.current
    onPreviewKeyEvent { ev ->
        if (ev.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
            when (ev.nativeKeyEvent.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                    fm.moveFocus(FocusDirection.Down)
                    true
                }
                android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                    fm.moveFocus(FocusDirection.Up)
                    true
                }
                android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (allowLeftExitWhenEmpty && currentText.isEmpty()) {
                        fm.moveFocus(FocusDirection.Left)
                        true
                    } else false
                }
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (allowRightExitWhenEmpty && currentText.isEmpty()) {
                        fm.moveFocus(FocusDirection.Right)
                        true
                    } else false
                }
                else -> false
            }
        } else false
    }
}

@Composable
fun CinefinBrandMark(
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 30.dp)
                .background(CinefinColors.AccentSoft, RoundedCornerShape(3.dp))
                .border(2.dp, CinefinColors.Accent, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(CinefinColors.Accent, CircleShape)
            )
        }
        if (expanded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CINE",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        fontSize = 16.sp
                    ),
                    color = CinefinColors.TextPrimary
                )
                Text(
                    text = "FIN",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        fontSize = 16.sp
                    ),
                    color = CinefinColors.Accent
                )
            }
        }
    }
}

@Composable
fun CinefinSidebarRail(
    selectedTab: TopTab,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier,
    showElementum: Boolean = false,
    elementumActiveCount: Int = 0
) {
    var railHasFocus by remember { mutableStateOf(false) }
    val width by animateDpAsState(
        targetValue = if (railHasFocus) 204.dp else 68.dp,
        animationSpec = tween(durationMillis = 180),
        label = "railWidth"
    )

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        CinefinColors.Surface.copy(alpha = 0.98f),
                        CinefinColors.Surface.copy(alpha = if (railHasFocus) 0.96f else 0.88f)
                    )
                )
            )
            .onFocusChanged { railHasFocus = it.hasFocus }
            .padding(vertical = 26.dp, horizontal = 12.dp),
        horizontalAlignment = if (railHasFocus) Alignment.Start else Alignment.CenterHorizontally
    ) {
        CinefinBrandMark(
            expanded = railHasFocus,
            modifier = Modifier.padding(horizontal = if (railHasFocus) 10.dp else 0.dp)
        )

        Spacer(Modifier.height(26.dp))

        val s = LocalStrings.current
        val mainTabs = buildList {
            add(Triple(TopTab.HOME, s.navHome, Icons.Rounded.Home))
            add(Triple(TopTab.COLLECTIONS, s.navCollections, Icons.Rounded.CollectionsBookmark))
            add(Triple(TopTab.CATALOG, s.navCatalog, Icons.Rounded.Movie))
            add(Triple(TopTab.EXPLORE, if (s.isEnglish) "Explore" else "Explorar", Icons.Rounded.Explore))
            add(Triple(TopTab.FAVORITES, if (s.isEnglish) "Favorites" else "Favoritos", Icons.Rounded.Favorite))
            add(Triple(TopTab.SEARCH, s.navSearch, Icons.Rounded.Search))
            add(Triple(TopTab.HISTORY, s.navHistory, Icons.Rounded.History))
            if (showElementum) {
                add(Triple(TopTab.ELEMENTUM, "Elementum", Icons.Rounded.CloudQueue))
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = if (railHasFocus) Alignment.Start else Alignment.CenterHorizontally
        ) {
            mainTabs.forEach { (tab, label, icon) ->
                val badgeCount = if (tab == TopTab.ELEMENTUM) elementumActiveCount else 0
                RailItem(
                    icon = icon,
                    label = if (badgeCount > 0) "$label ($badgeCount)" else label,
                    selected = selectedTab == tab,
                    expanded = railHasFocus,
                    showDot = badgeCount > 0,
                    onClick = { onSelectTab(tab) }
                )
            }
        }

        Spacer(Modifier.weight(1f))

        RailItem(
            icon = Icons.Rounded.Settings,
            label = s.navSettings,
            selected = selectedTab == TopTab.SETTINGS,
            expanded = railHasFocus,
            onClick = { onSelectTab(TopTab.SETTINGS) }
        )
    }
}

@Composable
private fun RailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    showDot: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> CinefinColors.Accent
            selected -> CinefinColors.AccentSoft
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "railItemBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            focused -> CinefinColors.TextOnAccent
            selected -> CinefinColors.Accent
            else -> CinefinColors.TextSecondary
        },
        animationSpec = tween(140),
        label = "railItemContent"
    )

    Row(
        modifier = Modifier
            .then(if (expanded) Modifier.fillMaxWidth() else Modifier.size(44.dp))
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = if (expanded) 12.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(if (focused) CinefinColors.TextOnAccent else CinefinColors.AccentFocus)
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CinefinSectionHeader(
    title: String,
    eyebrow: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onScrollLeft: (() -> Unit)? = null,
    onScrollRight: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            if (!eyebrow.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(2.dp)
                            .background(CinefinColors.Accent)
                    )
                    Text(
                        text = eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                }
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = CinefinColors.TextPrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onScrollLeft != null && onScrollRight != null) {
                CinefinScrollArrowButton(isLeft = true, onClick = onScrollLeft)
                CinefinScrollArrowButton(isLeft = false, onClick = onScrollRight)
            }
            if (actionLabel != null && onActionClick != null) {
                CinefinTextAction(label = actionLabel, onClick = onActionClick)
            }
        }
    }
}

@Composable
fun CinefinScrollArrowButton(
    isLeft: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (focused) CinefinColors.Accent else CinefinColors.SurfaceElevated,
        label = "arrowBg"
    )
    val fg by animateColorAsState(
        if (focused) CinefinColors.TextOnAccent else CinefinColors.Accent,
        label = "arrowFg"
    )
    val borderColor by animateColorAsState(
        if (focused) CinefinColors.AccentFocus else CinefinColors.Border,
        label = "arrowBorder"
    )
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isLeft) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = if (isLeft) "Anterior" else "Siguiente",
            tint = fg,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun CinefinDpadSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onInteraction: () -> Unit = {},
    formatTime: (Long) -> String,
    stepSeconds: Int = 15,
    modifier: Modifier = Modifier,
    previewContent: (@Composable (Long) -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPosMs by remember { mutableLongStateOf(positionMs) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(positionMs, scrubbing) {
        if (!scrubbing) {
            scrubPosMs = positionMs
        }
    }

    val displayPos = if (scrubbing) scrubPosMs else positionMs
    val fraction = if (durationMs > 0L) (displayPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val trackHeight by animateDpAsState(if (focused || scrubbing) 10.dp else 5.dp, label = "seekTrackH")
    val thumbSize by animateDpAsState(if (focused || scrubbing) 20.dp else 0.dp, label = "seekThumb")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused && scrubbing) {
                    onSeek(scrubPosMs)
                    scrubbing = false
                }
            }
            .focusable()
            .onKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                if (durationMs <= 0L) return@onKeyEvent false
                when (native.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        val isRight = native.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                        if (native.action == android.view.KeyEvent.ACTION_DOWN) {
                            onInteraction()
                            val rep = native.repeatCount
                            val jumpSec = when {
                                rep >= 20 -> 120
                                rep >= 10 -> 60
                                rep >= 4 -> 30
                                else -> stepSeconds.coerceAtLeast(10)
                            }
                            val delta = (if (isRight) 1L else -1L) * jumpSec * 1000L
                            val base = if (scrubbing) scrubPosMs else positionMs
                            scrubbing = true
                            scrubPosMs = (base + delta).coerceIn(0L, durationMs)
                            // If single tap, wait briefly for UP; UP commits immediately.
                            true
                        } else if (native.action == android.view.KeyEvent.ACTION_UP) {
                            if (scrubbing) {
                                onSeek(scrubPosMs)
                                scrubbing = false
                                onInteraction()
                            }
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                    android.view.KeyEvent.KEYCODE_ENTER -> {
                        if (native.action == android.view.KeyEvent.ACTION_DOWN && scrubbing) {
                            onSeek(scrubPosMs)
                            scrubbing = false
                            onInteraction()
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (native.action == android.view.KeyEvent.ACTION_DOWN) {
                            onInteraction()
                            focusManager.moveFocus(FocusDirection.Down)
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                        if (native.action == android.view.KeyEvent.ACTION_DOWN) {
                            onInteraction()
                            focusManager.moveFocus(FocusDirection.Up)
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .padding(vertical = 8.dp)
    ) {
        if (focused || scrubbing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                previewContent?.invoke(displayPos)
                Text(
                    text = if (scrubbing) "⇄ ${formatTime(displayPos)} / ${formatTime(durationMs)}" else "◀ ▶  ${formatTime(displayPos)} / ${formatTime(durationMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = CinefinColors.TextOnAccent,
                    modifier = Modifier
                        .background(CinefinColors.AccentFocus, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L && size.width > 0) {
                            val targetFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeek((targetFrac * durationMs).toLong())
                            onInteraction()
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .background(
                        if (focused) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.22f),
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        width = if (focused) 1.dp else 0.dp,
                        color = if (focused) CinefinColors.AccentFocus.copy(alpha = 0.7f) else Color.Transparent,
                        shape = RoundedCornerShape(6.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(
                            if (focused || scrubbing) CinefinColors.AccentFocus else CinefinColors.Accent,
                            RoundedCornerShape(6.dp)
                        )
                )
            }
            if (thumbSize > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .wrapContentWidth(Alignment.End)
                ) {
                    Box(
                        modifier = Modifier
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(CinefinColors.AccentFocus)
                            .border(2.dp, CinefinColors.TextOnAccent, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun CinefinTextAction(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val color = if (focused) CinefinColors.TextOnAccent else CinefinColors.Accent
    val bg = if (focused) CinefinColors.Accent else Color.Transparent
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (focused) CinefinColors.Accent else CinefinColors.Accent.copy(alpha = 0.35f),
                shape = RoundedCornerShape(20.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
fun CinefinButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && enabled) 1.04f else 1f,
        animationSpec = tween(120),
        label = "btnScale"
    )

    val bg = when {
        !enabled -> CinefinColors.SurfaceElevated.copy(alpha = 0.5f)
        primary && focused -> CinefinColors.AccentFocus
        primary -> CinefinColors.Accent
        focused -> CinefinColors.AccentSoft
        else -> CinefinColors.SurfaceElevated.copy(alpha = 0.92f)
    }

    val fg = when {
        !enabled -> CinefinColors.TextMuted
        primary -> CinefinColors.TextOnAccent
        focused -> CinefinColors.AccentFocus
        else -> CinefinColors.TextPrimary
    }

    val border = when {
        focused && primary -> BorderStroke(2.dp, CinefinColors.TextPrimary.copy(alpha = 0.55f))
        focused -> BorderStroke(2.dp, CinefinColors.AccentFocus)
        !primary -> BorderStroke(1.dp, CinefinColors.Border)
        else -> null
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CinefinFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> CinefinColors.Accent
        selected -> CinefinColors.AccentSoft
        else -> CinefinColors.SurfaceElevated
    }
    val fg = when {
        focused -> CinefinColors.TextOnAccent
        selected -> CinefinColors.Accent
        else -> CinefinColors.TextSecondary
    }
    val borderColor = when {
        focused -> CinefinColors.Accent
        selected -> CinefinColors.Accent.copy(alpha = 0.7f)
        else -> CinefinColors.Border
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun CinefinPosterCard(
    item: BaseItemDto,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 152.dp,
    showSubtitle: Boolean = true
) {
    val screenKey = LocalFocusScreenKey.current
    val itemKey = "poster_${item.id}"
    val cardFocus = remember(screenKey, itemKey) { FocusRequester() }
    val restoreTick = FocusMemory.restoreToken.intValue
    LaunchedEffect(restoreTick, screenKey, itemKey) {
        if (FocusMemory.consumeIfMatched(screenKey, itemKey)) {
            kotlinx.coroutines.delay(60)
            runCatching { cardFocus.requestFocus() }
        }
    }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        animationSpec = tween(140),
        label = "posterScale"
    )

    Column(
        modifier = modifier
            .width(width)
            .focusRequester(cardFocus)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) FocusMemory.rememberFocused(screenKey, itemKey)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    FocusMemory.rememberFocused(screenKey, itemKey)
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .scale(scale)
                .clip(RoundedCornerShape(6.dp))
                .background(CinefinColors.SurfaceElevated)
                .border(
                    width = if (focused) 2.5.dp else 0.5.dp,
                    color = if (focused) CinefinColors.Accent else CinefinColors.Border.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(6.dp)
                )
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                EditorialPlaceholder(title = item.name, year = item.productionYear)
            }

            // Subtle top-right badges (watched / favorite)
            if (item.isPlayed || item.isFavorite) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.isFavorite) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(Color.Black.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Favorite,
                                contentDescription = "Favorito",
                                tint = CinefinColors.Accent,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                    if (item.isPlayed) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(CinefinColors.Accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Vista",
                                tint = CinefinColors.TextOnAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            // Thin editorial progress bar at bottom
            val progress = item.playedPercentage
            if (progress > 0.02f && !item.isPlayed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(CinefinColors.Accent)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = item.displayTitle,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (focused) CinefinColors.Accent else CinefinColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (showSubtitle) {
            val meta = buildList {
                item.productionYear?.let { add(it.toString()) }
                item.countryLabel?.let { if (size < 2) add(it) }
                if (item.isCollection && item.childCount != null) add("${item.childCount} títulos")
            }.joinToString(" · ")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = CinefinColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                item.communityRating?.takeIf { it > 0f }?.let { rating ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = CinefinColors.Gold,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = String.format("%.1f", rating),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = CinefinColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CinefinLandscapeCard(
    item: BaseItemDto,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 264.dp,
    badgeText: String? = null,
    subtitleOverride: String? = null
) {
    val screenKey = LocalFocusScreenKey.current
    val itemKey = "land_${item.id}"
    val cardFocus = remember(screenKey, itemKey) { FocusRequester() }
    val restoreTick = FocusMemory.restoreToken.intValue
    LaunchedEffect(restoreTick, screenKey, itemKey) {
        if (FocusMemory.consumeIfMatched(screenKey, itemKey)) {
            kotlinx.coroutines.delay(60)
            runCatching { cardFocus.requestFocus() }
        }
    }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1f,
        animationSpec = tween(140),
        label = "landScale"
    )

    Column(
        modifier = modifier
            .width(width)
            .focusRequester(cardFocus)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) FocusMemory.rememberFocused(screenKey, itemKey)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    FocusMemory.rememberFocused(screenKey, itemKey)
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .scale(scale)
                .clip(RoundedCornerShape(8.dp))
                .background(CinefinColors.SurfaceElevated)
                .border(
                    width = if (focused) 2.5.dp else 0.5.dp,
                    color = if (focused) CinefinColors.Accent else CinefinColors.Border.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                EditorialPlaceholder(title = item.name, year = item.productionYear)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = CinefinColors.AccentFocus,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(Color(0xC2090A0D), RoundedCornerShape(4.dp))
                        .border(0.75.dp, CinefinColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = if (focused) CinefinColors.Accent else CinefinColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = subtitleOverride ?: buildList {
                    if (item.isEpisode) add(item.name)
                    item.formattedRemaining?.let { add(it) }
                        ?: item.productionYear?.let { add(it.toString()) }
                }.joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = CinefinColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val progress = item.playedPercentage
            if (progress > 0.02f && !item.isPlayed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(CinefinColors.Accent)
                    )
                }
            }
        }
    }
}

@Composable
fun CinefinPersonCard(
    name: String,
    role: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    personId: String? = null
) {
    val screenKey = LocalFocusScreenKey.current
    val itemKey = "person_${personId?.takeIf { it.isNotBlank() } ?: name}"
    val cardFocus = remember(screenKey, itemKey) { FocusRequester() }
    val restoreTick = FocusMemory.restoreToken.intValue
    LaunchedEffect(restoreTick, screenKey, itemKey) {
        if (FocusMemory.consumeIfMatched(screenKey, itemKey)) {
            kotlinx.coroutines.delay(60)
            runCatching { cardFocus.requestFocus() }
        }
    }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = tween(120),
        label = "personScale"
    )
    Column(
        modifier = modifier
            .width(106.dp)
            .focusRequester(cardFocus)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) FocusMemory.rememberFocused(screenKey, itemKey)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    FocusMemory.rememberFocused(screenKey, itemKey)
                    onClick()
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(CinefinColors.SurfaceElevated)
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) CinefinColors.Accent else CinefinColors.Border,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = name,
                    tint = CinefinColors.TextMuted,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (focused) CinefinColors.Accent else CinefinColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!role.isNullOrBlank()) {
            Text(
                text = role,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                color = CinefinColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EditorialPlaceholder(title: String, year: Int?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF141822), Color(0xFF0C1216))
                )
            )
            .padding(12.dp)
    ) {
        Icon(
            Icons.Rounded.Bookmark,
            contentDescription = null,
            tint = CinefinColors.Accent.copy(alpha = 0.25f),
            modifier = Modifier
                .size(20.dp)
                .align(Alignment.TopStart)
        )
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                color = CinefinColors.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            year?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = CinefinColors.Accent
                )
            }
        }
    }
}

@Composable
fun CinefinFilmReelLoader(
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    tint: Color = CinefinColors.Accent
) {
    val infinite = rememberInfiniteTransition(label = "filmReel")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reelRotation"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reelPulse"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = rotation
                alpha = pulse
            }
    ) {
        val radius = this.size.minDimension / 2f
        val stroke = radius * 0.11f
        val innerRing = radius * 0.88f

        // Outer cinema reel rim
        drawCircle(
            color = tint.copy(alpha = 0.9f),
            radius = innerRing,
            style = Stroke(width = stroke)
        )
        // Subtle inner guide ring
        drawCircle(
            color = tint.copy(alpha = 0.3f),
            radius = radius * 0.24f,
            style = Stroke(width = stroke * 0.7f)
        )
        // Center axle dot
        drawCircle(
            color = tint,
            radius = radius * 0.11f
        )
        // 5 classic sprocket holes arranged evenly around the reel
        val holeDistance = radius * 0.54f
        val holeRadius = radius * 0.145f
        for (i in 0 until 5) {
            val angleRad = Math.toRadians((i * 72.0) - 90.0)
            val cx = center.x + (Math.cos(angleRad) * holeDistance).toFloat()
            val cy = center.y + (Math.sin(angleRad) * holeDistance).toFloat()
            drawCircle(
                color = tint.copy(alpha = 0.82f),
                radius = holeRadius,
                center = Offset(cx, cy),
                style = Stroke(width = stroke * 0.75f)
            )
        }
    }
}

@Composable
fun CinefinLoadingView(
    message: String = "Cargando catálogo…",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CinefinFilmReelLoader(size = 54.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = CinefinColors.TextSecondary
            )
        }
    }
}

@Composable
fun CinefinErrorView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = CinefinColors.Danger,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = CinefinColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            CinefinButton(text = "Reintentar", onClick = onRetry, primary = true)
        }
    }
}
