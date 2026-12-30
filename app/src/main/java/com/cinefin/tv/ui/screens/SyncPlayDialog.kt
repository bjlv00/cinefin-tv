package com.cinefin.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.CinefinFilmReelLoader
import com.cinefin.tv.ui.components.dpadTextFieldNav
import com.cinefin.tv.ui.i18n.LocalStrings
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object SyncPlayState {
    val activeGroup = MutableStateFlow<Pair<String, String>?>(null)
}

@Composable
fun SyncPlayDialog(
    repository: JellyfinRepository,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("Cinefin") }
    var nameFocused by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    fun refresh() {
        loading = true
        scope.launch {
            groups = repository.listSyncPlayGroups()
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .background(CinefinColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                .padding(26.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JELLYFIN SYNCPLAY",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    Text(
                        text = if (s.isEnglish) "Watch together" else "Ver en grupo",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CinefinColors.TextPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CinefinButton(
                        text = if (s.isEnglish) "Refresh" else "Actualizar",
                        icon = Icons.Rounded.Refresh,
                        primary = false,
                        onClick = { refresh() }
                    )
                    CinefinButton(
                        text = s.close,
                        icon = Icons.Rounded.Close,
                        primary = false,
                        onClick = onDismiss
                    )
                }
            }

            Text(
                text = if (s.isEnglish)
                    "Create or join a Jellyfin SyncPlay group to watch in sync with other devices on the same server."
                else
                    "Crea o únete a un grupo SyncPlay de Jellyfin para ver en sincronía con otros dispositivos del mismo servidor.",
                style = MaterialTheme.typography.bodyMedium,
                color = CinefinColors.TextSecondary
            )

            // Create new group
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(CinefinColors.Background, RoundedCornerShape(8.dp))
                        .border(
                            width = if (nameFocused) 1.5.dp else 1.dp,
                            color = if (nameFocused) CinefinColors.Accent else CinefinColors.Border,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        cursorBrush = SolidColor(CinefinColors.Accent),
                        textStyle = TextStyle(color = CinefinColors.TextPrimary, fontSize = 14.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { nameFocused = it.isFocused }
                            .dpadTextFieldNav(currentText = newName)
                    )
                }
                CinefinButton(
                    text = if (s.isEnglish) "Create group" else "Crear grupo",
                    icon = Icons.Rounded.Add,
                    primary = true,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = {
                        val name = newName.trim().ifBlank { "Cinefin" }
                        scope.launch {
                            repository.createSyncPlayGroup(name)
                                .onSuccess {
                                    status = if (s.isEnglish) "Group «$name» created." else "Grupo «$name» creado."
                                    SyncPlayState.activeGroup.value = name to name
                                    refresh()
                                }
                                .onFailure {
                                    status = (if (s.isEnglish) "Error: " else "Error: ") + (it.message ?: "")
                                }
                        }
                    }
                )
            }

            // Leave current group
            CinefinButton(
                text = if (s.isEnglish) "Leave current group" else "Salir del grupo actual",
                icon = Icons.Rounded.Logout,
                primary = false,
                onClick = {
                    scope.launch {
                        repository.leaveSyncPlayGroup()
                            .onSuccess {
                                SyncPlayState.activeGroup.value = null
                                status = if (s.isEnglish) "Left SyncPlay group." else "Has salido del grupo SyncPlay."
                                refresh()
                            }
                            .onFailure {
                                status = (if (s.isEnglish) "Error: " else "Error: ") + (it.message ?: "")
                            }
                    }
                }
            )

            status?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.AccentFocus
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = if (s.isEnglish) "ACTIVE GROUPS" else "GRUPOS ACTIVOS",
                style = MaterialTheme.typography.labelSmall,
                color = CinefinColors.Accent
            )

            when {
                loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CinefinFilmReelLoader(size = 22.dp)
                    Text(
                        text = if (s.isEnglish) "Loading groups…" else "Cargando grupos…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextSecondary
                    )
                }
                groups.isEmpty() -> Text(
                    text = if (s.isEnglish) "No active SyncPlay groups right now." else "No hay grupos SyncPlay activos ahora mismo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinefinColors.TextMuted
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEach { (id, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CinefinColors.SurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, CinefinColors.Border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CinefinColors.TextPrimary
                                )
                                Text(
                                    text = id.take(12),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinefinColors.TextMuted
                                )
                            }
                            CinefinButton(
                                text = if (s.isEnglish) "Join" else "Unirse",
                                icon = Icons.Rounded.Groups,
                                primary = true,
                                onClick = {
                                    scope.launch {
                                        repository.joinSyncPlayGroup(id)
                                            .onSuccess {
                                                SyncPlayState.activeGroup.value = id to name
                                                status = if (s.isEnglish) "Joined «$name»." else "Te has unido a «$name»."
                                            }
                                            .onFailure {
                                                status = (if (s.isEnglish) "Error: " else "Error: ") + (it.message ?: "")
                                            }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    }
}
