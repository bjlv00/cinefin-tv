package com.cinefin.tv.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.ui.components.CinefinBrandMark
import com.cinefin.tv.ui.components.CinefinButton
import com.cinefin.tv.ui.components.dpadTextFieldNav
import com.cinefin.tv.ui.theme.CinefinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    repository: JellyfinRepository,
    onLoginSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var serverUrl by remember { mutableStateOf(repository.session.serverUrl.ifBlank { "http://192.168.1." }) }
    var serverConnected by remember { mutableStateOf(false) }
    var serverName by remember { mutableStateOf("") }
    var serverVersion by remember { mutableStateOf("") }
    var quickConnectEnabled by remember { mutableStateOf(false) }

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var useQuickConnect by remember { mutableStateOf(false) }
    var quickConnectCode by remember { mutableStateOf<String?>(null) }
    var quickConnectSecret by remember { mutableStateOf<String?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun connectToServer() {
        val cleaned = serverUrl.trim()
        if (cleaned.isBlank()) {
            errorMessage = "Introduce la dirección de tu servidor Jellyfin"
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            val result = repository.testServer(cleaned)
            result.onSuccess { info ->
                serverUrl = repository.normalizeServerUrl(cleaned)
                serverName = info.serverName ?: "Jellyfin"
                serverVersion = info.version ?: ""
                quickConnectEnabled = repository.isQuickConnectEnabled(serverUrl)
                serverConnected = true
            }.onFailure { err ->
                errorMessage = "No se pudo conectar: ${err.message ?: "revisa la URL y la red"}"
            }
            isLoading = false
        }
    }

    fun performPasswordLogin() {
        if (username.isBlank()) {
            errorMessage = "Introduce tu usuario"
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            val result = repository.login(serverUrl, username, password)
            result.onSuccess {
                onLoginSuccess()
            }.onFailure { err ->
                errorMessage = "Error de acceso: ${err.message ?: "usuario o contraseña incorrectos"}"
            }
            isLoading = false
        }
    }

    // Poll Quick Connect automatically when active
    LaunchedEffect(useQuickConnect, quickConnectSecret) {
        val secret = quickConnectSecret
        if (useQuickConnect && !secret.isNullOrBlank()) {
            while (true) {
                delay(2500)
                val status = repository.checkQuickConnect(serverUrl, secret).getOrNull()
                if (status?.authenticated == true) {
                    isLoading = true
                    val auth = repository.completeQuickConnectLogin(serverUrl, secret, serverName)
                    auth.onSuccess {
                        onLoginSuccess()
                    }.onFailure { err ->
                        errorMessage = "Error completando Quick Connect: ${err.message}"
                        useQuickConnect = false
                    }
                    isLoading = false
                    break
                }
            }
        }
    }

    fun startQuickConnect() {
        isLoading = true
        errorMessage = null
        scope.launch {
            val result = repository.initiateQuickConnect(serverUrl)
            result.onSuccess { qc ->
                quickConnectCode = qc.code
                quickConnectSecret = qc.secret
                useQuickConnect = true
            }.onFailure { err ->
                errorMessage = "Quick Connect no disponible: ${err.message}"
            }
            isLoading = false
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = CinefinColors.TextPrimary,
        unfocusedTextColor = CinefinColors.TextPrimary,
        focusedBorderColor = CinefinColors.Accent,
        unfocusedBorderColor = CinefinColors.Border,
        focusedLabelColor = CinefinColors.Accent,
        unfocusedLabelColor = CinefinColors.TextSecondary,
        cursorColor = CinefinColors.Accent,
        focusedContainerColor = CinefinColors.Background.copy(alpha = 0.7f),
        unfocusedContainerColor = CinefinColors.Background.copy(alpha = 0.5f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1610), CinefinColors.Background, Color(0xFF040406)),
                    radius = 1200f
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 64.dp, vertical = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(56.dp)
        ) {
            // Left editorial branding column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                CinefinBrandMark(expanded = true)
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "Tu videoteca\nde autor,\nen el salón.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 42.sp,
                        lineHeight = 48.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CinefinColors.TextPrimary
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Conecta tu servidor Jellyfin y disfruta de una experiencia ligera, editorial y centrada en tus colecciones y directores.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinefinColors.TextSecondary
                )
                Spacer(Modifier.height(24.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.dp)
                            .background(CinefinColors.Accent)
                    )
                    Text(
                        text = "DIRECT PLAY · COLECCIONES · SUBTÍTULOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                }
            }

            // Right authentication panel
            Column(
                modifier = Modifier
                    .width(420.dp)
                    .background(CinefinColors.Surface.copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                    .border(1.dp, CinefinColors.Border, RoundedCornerShape(14.dp))
                    .padding(32.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!serverConnected) {
                    Text(
                        text = "CONECTAR SERVIDOR",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    Text(
                        text = "Dirección de Jellyfin",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CinefinColors.TextPrimary
                    )
                    Text(
                        text = "Ejemplo: http://192.168.1.50:8096 o https://cine.tudominio.com",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("URL del servidor") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { connectToServer() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .dpadTextFieldNav(currentText = serverUrl, allowRightExitWhenEmpty = false)
                    )

                    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.Danger
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    CinefinButton(
                        text = if (isLoading) "Conectando…" else "Continuar",
                        icon = if (isLoading) null else Icons.Rounded.Link,
                        enabled = !isLoading,
                        onClick = { connectToServer() },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (useQuickConnect && quickConnectCode != null) {
                    Text(
                        text = "QUICK CONNECT",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinefinColors.Accent
                    )
                    Text(
                        text = "Introduce este código en tu móvil o web",
                        style = MaterialTheme.typography.titleLarge,
                        color = CinefinColors.TextPrimary
                    )
                    Text(
                        text = "En Jellyfin → Ajustes → Quick Connect → Autorizar",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CinefinColors.TextSecondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CinefinColors.Background, RoundedCornerShape(10.dp))
                            .border(1.5.dp, CinefinColors.Accent, RoundedCornerShape(10.dp))
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = quickConnectCode ?: "",
                            style = MaterialTheme.typography.displayLarge.copy(
                                letterSpacing = 8.sp,
                                fontSize = 38.sp
                            ),
                            color = CinefinColors.Accent,
                            textAlign = TextAlign.Center
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CinefinColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Esperando autorización en $serverName…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.TextSecondary
                        )
                    }
                    CinefinButton(
                        text = "Usar usuario y contraseña",
                        icon = Icons.Rounded.ArrowBack,
                        primary = false,
                        onClick = {
                            useQuickConnect = false
                            quickConnectCode = null
                            quickConnectSecret = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = CinefinColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "$serverName${if (serverVersion.isNotBlank()) " · v$serverVersion" else ""}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinefinColors.Accent
                        )
                    }
                    Text(
                        text = "Iniciar sesión",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CinefinColors.TextPrimary
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Usuario") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .dpadTextFieldNav(currentText = username, allowRightExitWhenEmpty = false)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Contraseña") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { performPasswordLogin() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .dpadTextFieldNav(currentText = password, allowRightExitWhenEmpty = false)
                    )

                    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinefinColors.Danger
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    CinefinButton(
                        text = if (isLoading) "Entrando…" else "Entrar",
                        icon = Icons.Rounded.Login,
                        enabled = !isLoading,
                        onClick = { performPasswordLogin() },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (quickConnectEnabled) {
                        CinefinButton(
                            text = "Acceder con Quick Connect",
                            icon = Icons.Rounded.QrCode2,
                            primary = false,
                            enabled = !isLoading,
                            onClick = { startQuickConnect() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    CinefinButton(
                        text = "Cambiar servidor",
                        icon = Icons.Rounded.ArrowBack,
                        primary = false,
                        enabled = !isLoading,
                        onClick = {
                            serverConnected = false
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
