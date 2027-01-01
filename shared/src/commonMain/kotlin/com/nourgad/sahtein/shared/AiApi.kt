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
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*
import kotlin.random.Random

data class AiItem(
    val nameEn: String, val nameAr: String, val foodId: String,
    val grams: Double, val kcal: Double, val protein: Double, val carbs: Double, val fat: Double,
) {
    fun withGrams(g: Double): AiItem {
        val f = if (grams > 0) g / grams else 0.0
        return copy(grams = g, kcal = kcal * f, protein = protein * f, carbs = carbs * f, fat = fat * f)
    }
}

data class AiOption(val en: String, val ar: String)
data class AiQuestion(val id: String, val en: String, val ar: String, val options: List<AiOption>)
data class AiQuota(val used: Int, val limit: Int)
data class AiAnswer(
    val items: List<AiItem>, val questions: List<AiQuestion>,
    val noteEn: String, val noteAr: String, val session: String, val quota: AiQuota,
)

sealed interface AiResult {
    data class Ok(val answer: AiAnswer) : AiResult
    data class Resting(val quota: AiQuota) : AiResult
    data object Busy : AiResult
    data object Offline : AiResult
}

/** Talks to the Sahtein AI server (same server and limits as the Android app). */
class AiApi(private val store: LocalStore) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient {
        install(HttpTimeout) { requestTimeoutMillis = 75_000; connectTimeoutMillis = 15_000; socketTimeoutMillis = 75_000 }
        expectSuccess = false
    }

    /** Random id per install (UUID format, as the server expects), used only to count the daily AI limit. */
    val installId: String
        get() {
            val saved = store.get("install_id")
            if (saved != null && saved.length == 36) return saved
            // Older builds saved 32 hex digits without dashes: keep the same id, add the dashes.
            val hex = saved?.takeIf { it.length == 32 && it.all { c -> c in "0123456789abcdef" } }
                ?: buildString { repeat(32) { append("0123456789abcdef"[Random.nextInt(16)]) } }
            val id = "${hex.substring(0, 8)}-${hex.substring(8, 12)}-4${hex.substring(13, 16)}-a${hex.substring(17, 20)}-${hex.substring(20, 32)}"
            store.put("install_id", id)
            return id
        }

    /** Anonymous "app opened" signal for the admin usage numbers (no name, no content). */
    suspend fun ping(version: String, arabic: Boolean) = runCatching {
        client.post("$base/v1/me/ping") {
            header("x-install-id", installId); contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("platform", "ios"); put("version", version); put("lang", if (arabic) "ar" else "en") }.toString())
        }
    }

    /** Sends an Apple DeviceCheck token so the server trusts this install for a few days (silent on failure). */
    suspend fun attest(token: String): Long? = runCatching {
        val r = client.post("$base/v1/attest") {
            header("x-install-id", installId); header("x-sahtein-sig", AppSig.sign(installId)); contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("platform", "ios"); put("token", token) }.toString())
        }
        if (r.status.value == 200) Json.parseToJsonElement(r.bodyAsText()).jsonObject["until"]?.jsonPrimitive?.longOrNull else null
    }.getOrNull()

    suspend fun quota(): AiQuota? = runCatching {
        val r = client.get("$base/v1/quota") { header("x-install-id", installId) }
        if (r.status.value != 200) null
        else Json.parseToJsonElement(r.bodyAsText()).jsonObject.let { AiQuota(it.int("used"), it.int("limit", 8)) }
    }.getOrNull()

    suspend fun analyzeText(text: String, meal: String) =
        post("/v1/analyze", buildJsonObject { put("mode", "text"); put("text", text); put("meal", meal) })

    /** [label] = the photo is a nutrition facts label; the AI reads the printed numbers. */
    suspend fun analyzePhoto(jpegBase64: String, note: String, meal: String, label: Boolean = false) =
        post("/v1/analyze", buildJsonObject {
            put("mode", "photo"); put("image", jpegBase64); put("text", note); put("meal", meal); put("kind", if (label) "label" else "meal")
        })

    suspend fun refine(session: String, jpegBase64: String?, text: String, meal: String, previous: List<AiItem>, answers: List<Pair<String, String>>, label: Boolean = false) =
        post("/v1/refine", buildJsonObject {
            put("mode", if (jpegBase64 != null) "photo" else "text"); put("kind", if (label) "label" else "meal")
            put("text", text); put("meal", meal); put("session", session)
            if (jpegBase64 != null) put("image", jpegBase64)
            put("previous", buildJsonArray {
                previous.forEach { add(buildJsonObject { put("name_en", it.nameEn); put("food_id", it.foodId); put("grams", it.grams); put("kcal", it.kcal) }) }
            })
            put("answers", buildJsonArray { answers.forEach { (q, a) -> add(buildJsonObject { put("question", q); put("answer", a) }) } })
        })

    /** Tries once more after a short pause when the server says "busy" quickly. */
    private suspend fun post(path: String, body: JsonObject): AiResult {
        val first = postOnce(path, body)
        if (first !is AiResult.Busy) return first
        delay(3_000)
        return postOnce(path, body)
    }

    private suspend fun postOnce(path: String, body: JsonObject): AiResult = try {
        val r = client.post(base + path) {
            header("x-install-id", installId); header("x-sahtein-sig", AppSig.sign(installId))
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val text = r.bodyAsText()
        val j = if (text.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(text).jsonObject
        val code = r.status.value
        when {
            code == 200 -> AiResult.Ok(parse(j))
            code == 429 && j.str("error") == "ai_resting" -> AiResult.Resting(j.obj("quota").let { AiQuota(it.int("used"), it.int("limit", 8)) })
            code == 429 || code in 500..599 -> AiResult.Busy
            else -> AiResult.Offline
        }
    } catch (e: Exception) {
        if (e::class.simpleName?.contains("Timeout") == true) AiResult.Busy else AiResult.Offline
    }

    private fun parse(j: JsonObject): AiAnswer = AiAnswer(
        items = j.arr("items").map { it.jsonObject }.map {
            AiItem(it.str("name_en"), it.str("name_ar"), it.str("food_id"), it.dbl("grams"), it.dbl("kcal"), it.dbl("protein"), it.dbl("carbs"), it.dbl("fat"))
        }.filter { it.grams > 0 },
        questions = j.arr("questions").map { it.jsonObject }.map { q ->
            AiQuestion(q.str("id"), q.str("question_en"), q.str("question_ar"), q.arr("options").map { o -> o.jsonObject.let { AiOption(it.str("en"), it.str("ar")) } })
        }.filter { it.options.size >= 2 },
        noteEn = j.str("note_en"), noteAr = j.str("note_ar"), session = j.str("session"),
        quota = j.obj("quota").let { AiQuota(it.int("used"), it.int("limit", 8)) },
    )
}

private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.dbl(k: String) = (this[k] as? JsonPrimitive)?.doubleOrNull ?: 0.0
private fun JsonObject.int(k: String, def: Int = 0) = (this[k] as? JsonPrimitive)?.intOrNull ?: def
private fun JsonObject.arr(k: String) = (this[k] as? JsonArray) ?: JsonArray(emptyList())
private fun JsonObject.obj(k: String) = (this[k] as? JsonObject) ?: JsonObject(emptyMap())

/** Packaged product from Open Food Facts (free, no key). Values per 100 g. */
data class Product(val name: String, val kcal100: Double, val p100: Double, val c100: Double, val f100: Double, val servingG: Double?)

object OpenFoodFacts {
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 15_000 }; expectSuccess = false }

    suspend fun lookup(barcode: String): Product? = try {
        val code = barcode.filter { it.isDigit() }
        val r = client.get("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_ar,product_name_en,nutriments,serving_quantity") {
            header("User-Agent", "Sahtein/1.0 (iOS; contact via App Store)")
        }
        if (r.status.value != 200) null else {
            val j = Json.parseToJsonElement(r.bodyAsText()).jsonObject
            if ((j["status"] as? JsonPrimitive)?.intOrNull != 1) null else {
                val p = j.obj("product"); val n = p.obj("nutriments")
                val kcal = (n["energy-kcal_100g"] as? JsonPrimitive)?.doubleOrNull ?: (n["energy_100g"] as? JsonPrimitive)?.doubleOrNull?.div(4.184)
                if (kcal == null) null else Product(
                    listOf("product_name_ar", "product_name", "product_name_en").map { p.str(it) }.firstOrNull { it.isNotBlank() } ?: code,
                    kcal, n.dbl("proteins_100g"), n.dbl("carbohydrates_100g"), n.dbl("fat_100g"),
                    (p["serving_quantity"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it > 0 },
                )
            }
        }
    } catch (_: Exception) { null }
}
