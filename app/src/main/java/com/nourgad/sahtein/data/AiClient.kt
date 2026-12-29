package com.nourgad.sahtein.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.nourgad.sahtein.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class AiItem(
    val nameEn: String,
    val nameAr: String,
    val foodId: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val confidence: Double,
) {
    /** Scales nutrition when the user changes the grams. */
    fun withGrams(g: Double): AiItem {
        val f = if (grams > 0) g / grams else 0.0
        return copy(grams = g, kcal = kcal * f, protein = protein * f, carbs = carbs * f, fat = fat * f)
    }
}

data class AiOption(val en: String, val ar: String)
data class AiQuestion(val id: String, val en: String, val ar: String, val options: List<AiOption>)
data class AiQuota(val used: Int, val limit: Int, val available: Boolean)

data class AiAnswer(
    val items: List<AiItem>,
    val questions: List<AiQuestion>,
    val noteEn: String,
    val noteAr: String,
    val totalLow: Int,
    val totalHigh: Int,
    val session: String,
    val quota: AiQuota,
)

sealed interface AiResult {
    data class Ok(val answer: AiAnswer) : AiResult
    /** Daily limit reached (whole app or this user): show "come back tomorrow" and fall back. */
    data class Resting(val quota: AiQuota) : AiResult
    data object Busy : AiResult
    data object Offline : AiResult
    data object NotConfigured : AiResult
}

/** Talks to the Sahtein AI server (Cloud Run). The Gemini key never lives in the app. */
class AiClient(private val context: Context) {
    private val base = BuildConfig.AI_BASE_URL

    val configured: Boolean get() = base.startsWith("https://")

    /** Random id per install, used only to count the daily AI limit. */
    val installId: String by lazy {
        val prefs = context.getSharedPreferences("sahtein", Context.MODE_PRIVATE)
        prefs.getString("install_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("install_id", it).apply()
        }
    }

    suspend fun quota(): AiQuota? = withContext(Dispatchers.IO) {
        if (!configured) return@withContext null
        try {
            val (code, json) = request("GET", "/v1/quota", null)
            if (code == 200) AiQuota(json.optInt("used"), json.optInt("limit", 8), json.optBoolean("available", true)) else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun billingEnabled(): Boolean = withContext(Dispatchers.IO) {
        if (!configured) return@withContext false
        runCatching { val (code, j) = request("GET", "/v1/billing/status", null); code == 200 && j.optBoolean("enabled") }.getOrDefault(false)
    }

    suspend fun verifySubscription(token: String): Boolean = withContext(Dispatchers.IO) {
        if (!configured) return@withContext false
        runCatching { val (code, j) = request("POST", "/v1/billing/verify", JSONObject().put("token", token)); code == 200 && j.optBoolean("active") }.getOrDefault(false)
    }

    suspend fun coachTopic(question: String): String? = withContext(Dispatchers.IO) {
        if (!configured || question.trim().length !in 2..400) return@withContext null
        try {
            val (code, result) = request("POST", "/v1/coach", JSONObject().put("question", question.trim()))
            if (code == 200) result.optString("topic").takeIf { it in setOf("meals", "shopping", "recovery", "strength", "hydration", "support") } else null
        } catch (_: Exception) { null }
    }

    /** [label] = the photo is a product's nutrition facts label; the AI reads the printed numbers. */
    suspend fun analyzePhoto(jpegBase64: String, note: String, meal: String, label: Boolean = false): AiResult =
        post("/v1/analyze", JSONObject().put("mode", "photo").put("image", jpegBase64).put("text", note).put("meal", meal)
            .put("kind", if (label) "label" else "meal"))

    suspend fun analyzeText(text: String, meal: String): AiResult =
        post("/v1/analyze", JSONObject().put("mode", "text").put("text", text).put("meal", meal))

    suspend fun refine(
        session: String, jpegBase64: String?, text: String, meal: String,
        previous: List<AiItem>, answers: List<Pair<String, String>>, label: Boolean = false,
    ): AiResult {
        val body = JSONObject()
            .put("mode", if (jpegBase64 != null) "photo" else "text")
            .put("kind", if (label) "label" else "meal")
            .put("text", text).put("meal", meal).put("session", session)
            .put("previous", JSONArray(previous.map {
                JSONObject().put("name_en", it.nameEn).put("food_id", it.foodId).put("grams", it.grams).put("kcal", it.kcal)
            }))
            .put("answers", JSONArray(answers.map { (q, a) -> JSONObject().put("question", q).put("answer", a) }))
        if (jpegBase64 != null) body.put("image", jpegBase64)
        return post("/v1/refine", body)
    }

    /** Tries once more after a short pause when the server says "busy" quickly (e.g. a per-minute limit). */
    private suspend fun post(path: String, body: JSONObject): AiResult {
        val started = System.currentTimeMillis()
        val first = postOnce(path, body)
        if (first !is AiResult.Busy || System.currentTimeMillis() - started > 15_000) return first
        kotlinx.coroutines.delay(3_000)
        return postOnce(path, body)
    }

    private suspend fun postOnce(path: String, body: JSONObject): AiResult = withContext(Dispatchers.IO) {
        if (!configured) return@withContext AiResult.NotConfigured
        try {
            val (code, json) = request("POST", path, body)
            when {
                code == 200 -> AiResult.Ok(parse(json))
                code == 429 && json.optString("error") == "ai_resting" -> {
                    val q = json.optJSONObject("quota")
                    AiResult.Resting(AiQuota(q?.optInt("used") ?: 0, q?.optInt("limit") ?: 8, false))
                }
                code == 429 || code in 500..599 -> AiResult.Busy
                else -> AiResult.Offline
            }
        } catch (_: java.net.SocketTimeoutException) {
            AiResult.Busy // the server answered too slowly: "try again", not "no internet"
        } catch (_: Exception) {
            AiResult.Offline
        }
    }

    private fun request(method: String, path: String, body: JSONObject?): Pair<Int, JSONObject> {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 75_000
            conn.setRequestProperty("x-install-id", installId)
            conn.setRequestProperty("x-sahtein-sig", com.nourgad.sahtein.shared.AppSig.sign(installId))
            conn.setRequestProperty("accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return code to (if (text.isBlank()) JSONObject() else JSONObject(text))
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(j: JSONObject): AiAnswer {
        val items = j.optJSONArray("items").objects().map {
            AiItem(
                it.optString("name_en"), it.optString("name_ar"), it.optString("food_id"),
                it.optDouble("grams", 0.0), it.optDouble("kcal", 0.0), it.optDouble("protein", 0.0),
                it.optDouble("carbs", 0.0), it.optDouble("fat", 0.0), it.optDouble("confidence", 0.5),
            )
        }.filter { it.grams > 0 }
        val questions = j.optJSONArray("questions").objects().map { q ->
            AiQuestion(
                q.optString("id"), q.optString("question_en"), q.optString("question_ar"),
                q.optJSONArray("options").objects().map { AiOption(it.optString("en"), it.optString("ar")) },
            )
        }.filter { it.options.size >= 2 }
        val q = j.optJSONObject("quota")
        return AiAnswer(
            items, questions, j.optString("note_en"), j.optString("note_ar"),
            j.optInt("total_low"), j.optInt("total_high"), j.optString("session"),
            AiQuota(q?.optInt("used") ?: 0, q?.optInt("limit") ?: 8, true),
        )
    }

    companion object {
        /** Loads a photo, fixes rotation, shrinks it to max 1024 px and returns base64 JPEG. */
        fun encodePhoto(context: Context, uri: Uri, maxSide: Int = 1024): String? {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // With inJustDecodeBounds decodeStream always returns null, so check the size instead of the result.
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSide && bounds.outHeight / (sample * 2) >= maxSide) sample *= 2
            val bmp = cr.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val rotation = try {
                cr.openInputStream(uri)?.use {
                    when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }
            val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
            val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
            val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            val bytes = ByteArrayOutputStream().use { s -> out.compress(Bitmap.CompressFormat.JPEG, 82, s); s.toByteArray() }
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }
}

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** Open Food Facts lookup for packaged products (free, no key). */
object OpenFoodFacts {
    data class Product(val name: String, val kcal100: Double, val p100: Double, val c100: Double, val f100: Double, val servingG: Double?)

    suspend fun lookup(barcode: String): Product? = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://world.openfoodfacts.org/api/v2/product/${barcode.filter { it.isDigit() }}.json" +
                "?fields=product_name,product_name_ar,product_name_en,nutriments,serving_quantity")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "Sahtein/0.2 (Android; contact via Play Store)")
            val text = try {
                if (conn.responseCode != 200) return@withContext null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val j = JSONObject(text)
            if (j.optInt("status") != 1) return@withContext null
            val p = j.getJSONObject("product")
            val n = p.optJSONObject("nutriments") ?: return@withContext null
            val kcal = n.optDouble("energy-kcal_100g", Double.NaN).let {
                if (it.isNaN()) n.optDouble("energy_100g", Double.NaN) / 4.184 else it
            }
            if (kcal.isNaN()) return@withContext null
            val name = listOf("product_name_ar", "product_name", "product_name_en").map { p.optString(it) }.firstOrNull { it.isNotBlank() }
                ?: barcode
            Product(
                name, kcal, n.optDouble("proteins_100g", 0.0), n.optDouble("carbohydrates_100g", 0.0), n.optDouble("fat_100g", 0.0),
                p.optDouble("serving_quantity", Double.NaN).takeIf { !it.isNaN() && it > 0 },
            )
        } catch (_: Exception) {
            null
        }
    }
}
