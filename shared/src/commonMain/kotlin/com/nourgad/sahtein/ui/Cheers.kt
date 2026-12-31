package com.nourgad.sahtein.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.shared.AppSig
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Preset encouragements between friends in a challenge group (no free text). */
class CheersApi(private val installId: () -> String) {
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 15_000 }; expectSuccess = false }
    /** 200 ok, 429 daily limit, 0 offline. */
    suspend fun send(groupCode: String, memberId: String, kind: String): Int = try {
        val id = installId()
        client.post("https://sahtein-ai-599950855353.europe-west1.run.app/v1/groups/cheer") {
            header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id)); contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("code", groupCode); put("to", memberId); put("kind", kind) }.toString())
        }.status.value
    } catch (_: Exception) { 0 }
}

private val kinds = listOf(
    "clap" to ("👏 Keep going!" to "👏 كمّل يا بطل!"), "fire" to ("🔥 Great streak!" to "🔥 التزامك جامد"),
    "gym" to ("💪 Time to train!" to "💪 يلا على التمرين!"), "water" to ("💧 Drink water!" to "💧 اشرب ماية"),
    "star" to ("⭐ Proud of you!" to "⭐ فخور بيك"),
)

/** 👏 button next to a friend; opens the preset list and sends one. */
@Composable
fun CheerButton(api: CheersApi, groupCode: String, memberId: String, name: String) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    TextButton(onClick = { open = true; status = null }, enabled = memberId.isNotBlank()) { Text("👏") }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(l.pick("Cheer $name", "شجّع $name")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                kinds.forEach { (k, t) ->
                    OutlinedButton(onClick = {
                        scope.launch {
                            status = when (api.send(groupCode, memberId, k)) {
                                200 -> { open = false; null }
                                429 -> l.pick("That's enough cheers for today 🙂", "كفاية تشجيع النهارده 🙂")
                                else -> l.pick("No connection", "مفيش نت")
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (l.arabic) t.second else t.first) }
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(l.pick("Close", "اقفل")) } },
    )
}
