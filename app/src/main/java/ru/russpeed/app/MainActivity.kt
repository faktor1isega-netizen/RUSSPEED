package ru.russpeed.app

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF0B1220)
private val Panel = Color(0xFF172338)
private val Cyan = Color(0xFF48D7E8)
private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val DISCORD_PACKAGE = "com.discord"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RusspeedScreen() }
    }
}

private class RusspeedTunnel : Tunnel {
    @Volatile var currentState: Tunnel.State = Tunnel.State.DOWN
    override fun getName(): String = "russpeed"
    override fun onStateChange(newState: Tunnel.State) { currentState = newState }
}

@Composable
private fun RusspeedScreen() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()
    val backend = remember { GoBackend(context) }
    val tunnel = remember { RusspeedTunnel() }

    var youtube by remember { mutableStateOf("Не проверено") }
    var discord by remember { mutableStateOf("Не проверено") }
    var checking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var configText by remember {
        mutableStateOf(runCatching {
            context.openFileInput("profile.conf").bufferedReader().use { it.readText() }
        }.getOrDefault(""))
    }
    var message by remember {
        mutableStateOf("Импортируйте личный WireGuard .conf профиль. Без сервера и его ключей туннель не подключится.")
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == android.app.Activity.RESULT_OK) {
            scope.launch {
                busy = true
                message = "Подключаем защищённый туннель…"
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val cfg = parseSelectiveConfig(configText)
                        backend.setState(tunnel, Tunnel.State.UP, cfg)
                    }
                }
                connected = result.isSuccess
                message = if (result.isSuccess) {
                    "Туннель включён. Через него направлены только YouTube и Discord."
                } else {
                    "Не удалось подключиться: ${result.exceptionOrNull()?.message ?: "проверьте профиль и сервер"}"
                }
                busy = false
            }
        } else {
            message = "Разрешение Android VPN не предоставлено."
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Не удалось прочитать файл")
                    }
                }
                imported.onSuccess { raw ->
                    val validation = validateProfile(raw)
                    if (validation != null) {
                        message = validation
                    } else {
                        configText = raw
                        context.openFileOutput("profile.conf", android.content.Context.MODE_PRIVATE)
                            .bufferedWriter().use { it.write(raw) }
                        message = "Профиль сохранён в закрытой памяти приложения. Включение затронет только два выбранных приложения."
                    }
                }.onFailure { message = "Ошибка импорта: ${it.message}" }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Navy, surface = Panel, primary = Cyan,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("RUSSPEED", style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black, color = Cyan)
                Text("YOUTUBE + DISCORD • SPLIT TUNNEL", color = Color.LightGray,
                    style = MaterialTheme.typography.labelLarge)

                Card(colors = CardDefaults.cardColors(containerColor = Panel),
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("СОСТОЯНИЕ VPN", color = Cyan, fontWeight = FontWeight.Bold)
                        Text(if (connected) "ПОДКЛЮЧЕНО" else "ОТКЛЮЧЕНО",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold)
                        Text(if (configText.isBlank()) "WireGuard профиль не добавлен" else "WireGuard профиль импортирован")
                    }
                }

                StatusCard("YouTube", youtube, "com.google.android.youtube")
                StatusCard("Discord", discord, "com.discord")

                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/octet-stream", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("ИМПОРТИРОВАТЬ WIREGUARD-ПРОФИЛЬ (.CONF)") }

                Button(
                    onClick = {
                        if (configText.isBlank()) {
                            message = "Сначала импортируйте WireGuard .conf профиль от вашего VPN-сервера."
                        } else {
                            val permissionIntent = VpnService.prepare(context)
                            if (permissionIntent != null) {
                                vpnPermissionLauncher.launch(permissionIntent)
                            } else {
                                scope.launch {
                                    busy = true
                                    message = "Подключаем защищённый туннель…"
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val cfg = parseSelectiveConfig(configText)
                                            backend.setState(tunnel, Tunnel.State.UP, cfg)
                                        }
                                    }
                                    connected = result.isSuccess
                                    message = if (result.isSuccess) {
                                        "Туннель включён. Через него направлены только YouTube и Discord."
                                    } else {
                                        "Не удалось подключиться: ${result.exceptionOrNull()?.message ?: "проверьте профиль и сервер"}"
                                    }
                                    busy = false
                                }
                            }
                        }
                    },
                    enabled = !busy && !connected,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text(if (busy) "ПОДКЛЮЧАЕМ…" else "ПОДКЛЮЧИТЬ YOUTUBE + DISCORD", fontWeight = FontWeight.Bold) }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            busy = true
                            val result = withContext(Dispatchers.IO) {
                                runCatching { backend.setState(tunnel, Tunnel.State.DOWN, null) }
                            }
                            connected = false
                            busy = false
                            message = if (result.isSuccess) "VPN отключён." else "Ошибка отключения: ${result.exceptionOrNull()?.message}"
                        }
                    },
                    enabled = connected && !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("ОТКЛЮЧИТЬ VPN") }

                OutlinedButton(
                    onClick = {
                        checking = true
                        scope.launch {
                            youtube = probe("https://www.youtube.com/generate_204")
                            discord = probe("https://discord.com/api/v10/gateway")
                            checking = false
                        }
                    },
                    enabled = !checking,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (checking) "ПРОВЕРЯЕМ…" else "ПРОВЕРИТЬ ДОСТУПНОСТЬ СЕРВИСОВ") }

                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ВАЖНО", color = Cyan, fontWeight = FontWeight.Bold)
                        Text("Приложение использует WireGuard и направляет через туннель только YouTube и Discord. Нужен действующий профиль от VPN-сервера. Встроенного сервера или бесплатного трафика в приложении нет; скорость и доступность зависят от сервера и сети.")
                    }
                }
                Text(message, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                Text("RUSSPEED 0.2.0 • Android 8.0+", color = Color.Gray,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun validateProfile(raw: String): String? {
    if (!raw.contains("[Interface]", ignoreCase = true) ||
        !raw.contains("[Peer]", ignoreCase = true) ||
        !Regex("(?im)^\\s*PrivateKey\\s*=").containsMatchIn(raw) ||
        !Regex("(?im)^\\s*PublicKey\\s*=").containsMatchIn(raw) ||
        !Regex("(?im)^\\s*Endpoint\\s*=").containsMatchIn(raw)
    ) return "Файл не похож на полноценный WireGuard-клиентский профиль."
    if (!Regex("(?im)^\\s*AllowedIPs\\s*=.*(?:0\\.0\\.0\\.0/0|::/0)").containsMatchIn(raw)) {
        return "В профиле нет маршрута по умолчанию (0.0.0.0/0 или ::/0). Для выборочной маршрутизации приложений нужен full-tunnel профиль."
    }
    return null
}

private fun parseSelectiveConfig(raw: String): Config {
    validateProfile(raw)?.let { error(it) }
    val packages = listOf(YOUTUBE_PACKAGE, DISCORD_PACKAGE)
    val interfacePattern = Regex("(?is)(\\[Interface\\][^\\[]*)")
    val match = interfacePattern.find(raw) ?: error("Не найдена секция [Interface].")
    val section = match.value
    val includedLine = "IncludedApplications = ${packages.joinToString(", ")}"
    val updatedSection = if (Regex("(?im)^\\s*IncludedApplications\\s*=").containsMatchIn(section)) {
        Regex("(?im)^\\s*IncludedApplications\\s*=.*$").replace(section, includedLine)
    } else {
        section.trimEnd() + "\\n" + includedLine + "\\n"
    }
    val updated = raw.replaceRange(match.range, updatedSection)
    return Config.parse(ByteArrayInputStream(updated.toByteArray(Charsets.UTF_8)))
}

@Composable
private fun StatusCard(title: String, result: String, host: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(result, color = Cyan, style = MaterialTheme.typography.titleMedium)
            Text(host, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private suspend fun probe(address: String): String = withContext(Dispatchers.IO) {
    try {
        val start = System.currentTimeMillis()
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            requestMethod = "GET"
            instanceFollowRedirects = true
        }
        val code = connection.responseCode
        val elapsed = System.currentTimeMillis() - start
        connection.disconnect()
        "Доступен • ${elapsed} мс • HTTP $code"
    } catch (e: Exception) {
        "Нет ответа • ${e.javaClass.simpleName}"
    }
}
