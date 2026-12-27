package ru.russpeed.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF0B1220)
private val Panel = Color(0xFF172338)
private val Cyan = Color(0xFF48D7E8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RusspeedScreen() }
    }
}

@Composable
private fun RusspeedScreen() {
    var youtube by remember { mutableStateOf("Не проверено") }
    var discord by remember { mutableStateOf("Не проверено") }
    var checking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("Проверка измеряет доступность HTTPS-узлов и время ответа. Это не измерение игрового ping.") }
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = darkColorScheme(
        background = Navy, surface = Panel, primary = Cyan,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("RUSSPEED", style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black, color = Cyan)
                Text("СЕТЕВАЯ ДИАГНОСТИКА", color = Color.LightGray,
                    style = MaterialTheme.typography.labelLarge)
                StatusCard("YouTube", youtube, "youtube.com")
                StatusCard("Discord", discord, "discord.com")
                Button(onClick = {
                    checking = true
                    note = "Выполняется проверка…"
                    scope.launch {
                        youtube = probe("https://www.youtube.com/generate_204")
                        discord = probe("https://discord.com/api/v10/gateway")
                        checking = false
                        note = "Проверка завершена. Высокое время ответа может быть связано с сетью, DNS, маршрутом или ограничениями доступа."
                    }
                }, enabled = !checking, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Text(if (checking) "ПРОВЕРЯЕМ…" else "ПРОВЕРИТЬ СОЕДИНЕНИЕ", fontWeight = FontWeight.Bold)
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("О маршрутизации", fontWeight = FontWeight.Bold, color = Cyan)
                        Text("Эта первая сборка диагностирует доступность сервисов. Она пока не перенаправляет трафик через VPN и не обещает ускорение. Для реального изменения маршрута потребуется VPN-сервер и отдельный безопасный модуль туннеля.")
                    }
                }
                Text(note, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                Text("RUSSPEED 0.1.0 • Android 8.0+", color = Color.Gray,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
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
