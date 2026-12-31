package com.nourgad.sahtein.shared

import com.nourgad.sahtein.domain.RemoteConfig
import com.nourgad.sahtein.domain.Season
import com.nourgad.sahtein.domain.SocialLinks
import com.nourgad.sahtein.domain.Tx
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.*

/**
 * Seasonal banners and social links from the server, editable by the admin without a new build.
 * The last copy is cached on the phone ([load]/[save]) so it also works offline.
 */
class ConfigApi(private val installId: () -> String, private val load: () -> String?, private val save: (String) -> Unit) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 15_000 }; expectSuccess = false }

    fun cached(): RemoteConfig = load()?.let { runCatching { parse(Json.parseToJsonElement(it).jsonObject) }.getOrNull() } ?: RemoteConfig.empty

    suspend fun refresh(): RemoteConfig? = try {
        val r = client.get("$base/v1/config") { header("x-install-id", installId()) }
        if (r.status.value == 200) { val t = r.bodyAsText(); val c = parse(Json.parseToJsonElement(t).jsonObject); save(t); c } else null
    } catch (_: Exception) { null }

    /** Admin only. */
    suspend fun publish(c: RemoteConfig): Boolean = try {
        val id = installId()
        val r = client.post("$base/v1/admin/config") {
            header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id))
            contentType(ContentType.Application.Json); setBody(encode(c).toString())
        }
        if (r.status.value == 200) { save(r.bodyAsText()); true } else false
    } catch (_: Exception) { false }

    companion object {
        private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
        fun parse(j: JsonObject): RemoteConfig {
            val seasons = (j["seasons"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.map { x ->
                val bAr = x.s("buttonAr"); val bEn = x.s("buttonEn")
                Season(x.s("id"), x.s("start"), x.s("end"), x.s("emoji"),
                    Tx(x.s("titleEn").ifBlank { x.s("titleAr") }, x.s("titleAr").ifBlank { x.s("titleEn") }),
                    Tx(x.s("bodyEn").ifBlank { x.s("bodyAr") }, x.s("bodyAr").ifBlank { x.s("bodyEn") }),
                    if (bAr.isBlank() && bEn.isBlank()) null else Tx(bEn.ifBlank { bAr }, bAr.ifBlank { bEn }),
                    x.s("action"), (x["off"] as? JsonPrimitive)?.booleanOrNull ?: false)
            }
            val social = (j["social"] as? JsonObject).orEmpty().mapValues { (_, v) -> (v as? JsonPrimitive)?.contentOrNull.orEmpty() }.filterValues { it.isNotBlank() }
            return RemoteConfig(seasons, SocialLinks(social), (j["hideBuiltIn"] as? JsonPrimitive)?.booleanOrNull ?: false)
        }
        fun encode(c: RemoteConfig) = buildJsonObject {
            put("seasons", buildJsonArray {
                c.seasons.forEach { x -> add(buildJsonObject {
                    put("id", x.id); put("start", x.start); put("end", x.end); put("emoji", x.emoji)
                    put("titleAr", x.title.arM); put("titleEn", x.title.en); put("bodyAr", x.body.arM); put("bodyEn", x.body.en)
                    put("buttonAr", x.button?.arM.orEmpty()); put("buttonEn", x.button?.en.orEmpty()); put("action", x.action); put("off", x.off)
                }) }
            })
            put("social", buildJsonObject { c.social.links.forEach { (k, v) -> put(k, v) } })
            put("hideBuiltIn", c.hideBuiltIn)
        }
    }
}
