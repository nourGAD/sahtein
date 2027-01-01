package com.nourgad.sahtein.shared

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

data class CPost(
    val id: String, val room: String, val kind: String, val text: String, val hasImage: Boolean,
    val authorCode: String, val name: String, val female: Boolean, val stage: Int, val level: Int,
    val likes: Int, val liked: Boolean, val comments: Int, val at: Long, val mine: Boolean, val pending: Boolean,
    val reports: Int = 0, val hidden: Boolean = false,
)
data class CComment(val id: String, val text: String, val name: String, val code: String, val female: Boolean, val stage: Int, val at: Long, val mine: Boolean)
data class CFeed(val rooms: List<String>, val presets: Map<String, String>, val posts: List<CPost>)
data class CProfile(val name: String, val code: String, val banned: Boolean, val blocked: Set<String>)

/** Community endpoints, shared by Android and iPhone. Errors come back as the server's error code ("offline" without network). */
class CommunityApi(private val installId: () -> String) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 40_000 }; expectSuccess = false }

    private suspend fun call(method: String, path: String, body: JsonObject? = null): Pair<Int, JsonObject?> = try {
        val id = installId()
        val r = if (method == "GET") client.get(base + path) { header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id)) }
        else client.post(base + path) {
            header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id))
            contentType(ContentType.Application.Json); setBody((body ?: JsonObject(emptyMap())).toString())
        }
        r.status.value to runCatching { Json.parseToJsonElement(r.bodyAsText()).jsonObject }.getOrNull()
    } catch (_: Exception) { 0 to null }

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.i(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: 0
    private fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: 0L
    private fun JsonObject.b(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    private fun err(p: Pair<Int, JsonObject?>) = p.second?.s("error")?.ifBlank { null } ?: if (p.first == 0) "offline" else "error"

    private fun post(j: JsonObject): CPost {
        val a = j["author"] as? JsonObject ?: JsonObject(emptyMap())
        return CPost(j.s("id"), j.s("room"), j.s("kind"), j.s("text"), j.b("hasImage"), a.s("code"), a.s("name"), a.s("gender") == "f",
            a.i("stage").coerceIn(1, 5), a.i("level"), j.i("likes"), j.b("liked"), j.i("comments"), j.l("at"), j.b("mine"), j.b("pending"),
            j.i("reports"), j.b("hidden"))
    }

    suspend fun profile(): CProfile? = call("GET", "/v1/community/profile").second?.let {
        CProfile(it.s("name"), it.s("code"), it.b("banned"), (it["blocked"] as? JsonArray).orEmpty().mapNotNull { x -> (x as? JsonPrimitive)?.contentOrNull }.toSet())
    }
    suspend fun setName(name: String, level: Int): String? = call("POST", "/v1/community/profile", buildJsonObject { put("name", name); put("level", level) }).let { if (it.first == 200) null else err(it) }

    suspend fun feed(room: String?, before: Long? = null): CFeed? {
        val q = buildList { room?.let { add("room=$it") }; before?.let { add("before=$it") } }.joinToString("&")
        val (st, j) = call("GET", "/v1/community/posts" + if (q.isBlank()) "" else "?$q")
        if (st != 200 || j == null) return null
        val presets = (j["presets"] as? JsonObject).orEmpty().mapValues { (it.value as? JsonPrimitive)?.contentOrNull.orEmpty() }
        return CFeed((j["rooms"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }, presets, j.arr("posts").map(::post))
    }

    /** null = posted; otherwise an error code (need_name, not_allowed:phone, too_many, banned…). second = pending review. */
    suspend fun publish(room: String, kind: String, text: String = "", preset: String = "", image: String? = null, female: Boolean, stage: Int): Pair<String?, Boolean> {
        val r = call("POST", "/v1/community/posts", buildJsonObject {
            put("room", room); put("kind", kind); put("text", text); put("preset", preset); put("acceptedRules", true)
            image?.let { put("image", it) }
            put("avatar", buildJsonObject { put("gender", if (female) "f" else "m"); put("stage", stage) })
        })
        return if (r.first == 200) null to (r.second?.b("pending") == true)
        else (err(r) + (r.second?.s("why")?.takeIf { it.isNotBlank() }?.let { ":$it" } ?: "")) to false
    }

    suspend fun detail(id: String): Pair<CPost, List<CComment>>? = call("GET", "/v1/community/posts/$id").let { (st, j) ->
        if (st != 200 || j == null) return null
        post(j["post"]!!.jsonObject) to j.arr("comments").map { CComment(it.s("id"), it.s("text"), it.s("name"), it.s("code"), it.s("gender") == "f", it.i("stage").coerceIn(1, 5), it.l("at"), it.b("mine")) }
    }
    suspend fun image(id: String): String? = call("GET", "/v1/community/posts/$id/image").second?.s("data")?.ifBlank { null }
    suspend fun like(id: String): Pair<Int, Boolean>? = call("POST", "/v1/community/posts/$id/like").second?.let { it.i("likes") to it.b("liked") }
    suspend fun comment(id: String, text: String, female: Boolean, stage: Int): String? =
        call("POST", "/v1/community/posts/$id/comment", buildJsonObject { put("text", text); put("avatar", buildJsonObject { put("gender", if (female) "f" else "m"); put("stage", stage) }) })
            .let { if (it.first == 200) null else err(it) + (it.second?.s("why")?.takeIf { w -> w.isNotBlank() }?.let { w -> ":$w" } ?: "") }
    suspend fun report(id: String, reason: String) = call("POST", "/v1/community/posts/$id/report", buildJsonObject { put("reason", reason) }).first == 200
    suspend fun delete(id: String) = call("POST", "/v1/community/posts/$id/delete").first == 200
    suspend fun block(code: String, unblock: Boolean = false) = call("POST", "/v1/community/block", buildJsonObject { put("code", code); put("unblock", unblock) }).first == 200

    // admin
    suspend fun queue(): List<CPost>? = call("GET", "/v1/admin/community/queue").let { (st, j) -> if (st == 200 && j != null) j.arr("posts").map(::post) else null }
    suspend fun moderate(id: String, action: String, banDays: Int? = null) = call("POST", "/v1/admin/community/posts/$id", buildJsonObject {
        put("action", action); banDays?.let { put("ban", true); put("banDays", it) }
    }).first == 200
}
