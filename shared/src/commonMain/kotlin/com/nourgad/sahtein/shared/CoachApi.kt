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

data class CoachLink(val code: String, val name: String)
data class CoachMe(val code: String, val isCoach: Boolean, val coachUntil: Long, val coachName: String, val coach: CoachLink?)
data class ClientSummary(
    val code: String, val name: String, val streak: Int, val lastSync: Long, val daysLogged: Int, val onTarget: Int,
    val avgKcal: Int, val target: Int, val avgProtein: Int, val proteinTarget: Int, val weight: Double, val weightChange: Double,
    val workouts: Int, val note: String,
)
data class ClientMeal(val slot: String, val kcal: Int, val items: List<Pair<String, Int>>)
data class ClientDay(val date: String, val kcal: Int, val target: Int, val protein: Int, val proteinTarget: Int, val water: Int,
                     val onTarget: Boolean, val weight: Double, val workouts: List<Pair<String, Int>>, val meals: List<ClientMeal>)
data class ClientDetail(val summary: ClientSummary, val days: List<ClientDay>, val messages: List<Pair<String, Long>>)
data class CoachClients(val coachName: String, val coachUntil: Long, val clients: List<ClientSummary>)

/** Coach plan endpoints, shared by Android and iPhone. Returns null (or an error code) when offline. */
class CoachApi(private val installId: () -> String) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 25_000 }; expectSuccess = false }

    private suspend fun call(method: String, path: String, body: JsonObject? = null): Pair<Int, JsonObject?> = try {
        val id = installId()
        val r = if (method == "GET") client.get(base + path) { header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id)) }
        else client.post(base + path) {
            header("x-install-id", id); header("x-sahtein-sig", AppSig.sign(id))
            contentType(ContentType.Application.Json); setBody((body ?: JsonObject(emptyMap())).toString())
        }
        val text = r.bodyAsText()
        r.status.value to (runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull())
    } catch (_: Exception) { 0 to null }

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.i(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: 0
    private fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: 0L
    private fun JsonObject.d(k: String) = (this[k] as? JsonPrimitive)?.doubleOrNull ?: 0.0
    private fun JsonObject.b(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    private fun summary(j: JsonObject) = ClientSummary(j.s("code"), j.s("name"), j.i("streak"), j.l("lastSync"), j.i("daysLogged"), j.i("onTarget"),
        j.i("avgKcal"), j.i("target"), j.i("avgProtein"), j.i("proteinTarget"), j.d("weight"), j.d("weightChange"), j.i("workouts"), j.s("note"))

    suspend fun me(): CoachMe? = call("GET", "/v1/me").second?.let { j ->
        val c = j["coach"] as? JsonObject
        CoachMe(j.s("code"), j.b("isCoach"), j.l("coachUntil"), j.s("coachName"), c?.let { CoachLink(it.s("code"), it.s("name")) })
    }

    /** "" unlinks. Returns the coach on success, or an error: no_coach, coach_full, bad_code, offline. */
    suspend fun link(code: String): Pair<CoachLink?, String?> {
        val (st, j) = call("POST", "/v1/me/coach-link", buildJsonObject { put("code", code) })
        if (st == 200) return ((j?.get("coach") as? JsonObject)?.let { CoachLink(it.s("code"), it.s("name")) }) to null
        return null to (j?.s("error")?.ifBlank { null } ?: "offline")
    }

    /** null + "not_coach" when the plan is not active. */
    suspend fun clients(): Pair<CoachClients?, String?> {
        val (st, j) = call("GET", "/v1/me/clients")
        if (st == 200 && j != null) return CoachClients(j.s("coachName"), j.l("coachUntil"), j.arr("clients").map(::summary)) to null
        return null to (j?.s("error")?.ifBlank { null } ?: "offline")
    }

    suspend fun client(code: String): ClientDetail? = call("GET", "/v1/me/clients/$code").let { (st, j) ->
        if (st != 200 || j == null) return null
        ClientDetail(summary(j), j.arr("days").map { d ->
            ClientDay(d.s("d"), d.i("kcal"), d.i("target"), d.i("protein"), d.i("proteinTarget"), d.i("water"), d.b("onTarget"), d.d("weight"),
                d.arr("workouts").map { it.s("n") to it.i("sets") },
                d.arr("meals").map { m -> ClientMeal(m.s("slot"), m.i("kcal"), m.arr("items").map { it.s("n").substringBefore('|') to it.i("k") }) })
        }.sortedByDescending { it.date }, j.arr("messages").map { it.s("text") to it.l("at") })
    }

    suspend fun send(code: String, message: String? = null, note: String? = null): Boolean =
        call("POST", "/v1/me/clients/$code", buildJsonObject { message?.let { put("message", it) }; note?.let { put("note", it) } }).first == 200
}
