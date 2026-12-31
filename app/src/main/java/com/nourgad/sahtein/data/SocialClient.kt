package com.nourgad.sahtein.data

import android.content.Context
import com.nourgad.sahtein.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class CoachMessage(val id: String, val text: String, val from: String, val at: Long)
data class Announcement(val id: String, val ar: String, val en: String)
data class MeInfo(
    val code: String, val admin: Boolean, val aiLimit: Int, val messages: List<CoachMessage>, val announcement: Announcement?,
)

data class FeedMeal(val name: String, val me: Boolean, val day: String, val slot: String, val kcal: Int, val items: List<Pair<String, Int>>)

data class AdminStats(
    val users: Int, val active1: Int, val active7: Int, val sharing: Int, val admins: Int,
    val aiToday: Int, val aiDailyLimit: Int, val topFoods: List<Pair<String, Int>>,
    val active30: Int = 0, val new7: Int = 0, val android: Int = 0, val ios: Int = 0, val arabic: Int = 0,
    val versions: List<Pair<String, Int>> = emptyList(),
)

data class AdminUser(
    val code: String, val name: String, val level: Int, val streak: Int, val lastSeen: Long,
    val shareAdmin: Boolean, val shareMeals: Boolean, val aiBonus: Int, val admin: Boolean,
)

data class SharedDay(
    val day: String, val kcal: Int, val target: Int, val protein: Int, val proteinTarget: Int, val water: Int,
    val onTarget: Boolean, val weight: Double?, val workouts: List<Pair<String, Int>>, val meals: List<FeedMeal>,
)

data class AdminUserDetail(val user: AdminUser, val aiLimit: Int, val days: List<SharedDay>, val messages: List<CoachMessage>)

/** Talks to our server for sharing, the group feed and the admin panel. */
class SocialClient(private val context: Context) {
    private val base = BuildConfig.AI_BASE_URL
    val configured: Boolean get() = base.startsWith("https://")

    private val installId: String by lazy {
        val prefs = context.getSharedPreferences("sahtein", Context.MODE_PRIVATE)
        prefs.getString("install_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("install_id", it).apply()
        }
    }

    // ---------- me ----------
    suspend fun me(): MeInfo? = get("/v1/me")?.let { j ->
        MeInfo(
            j.optString("code"), j.optBoolean("admin"), j.optInt("aiLimit", 8),
            messages(j.optJSONArray("messages")),
            j.optJSONObject("announcement")?.let { a -> Announcement(a.optString("id"), a.optString("ar"), a.optString("en")) },
        )
    }

    suspend fun sync(body: JSONObject): Boolean = post("/v1/me/sync", body) != null

    /** Anonymous "app opened" signal for the admin usage numbers. */
    suspend fun ping(version: String, arabic: Boolean): Boolean =
        post("/v1/me/ping", JSONObject().put("platform", "android").put("version", version).put("lang", if (arabic) "ar" else "en")) != null
    suspend fun markRead(ids: List<String>) = post("/v1/me/read", JSONObject().put("ids", JSONArray(ids)))
    suspend fun deleteShared() = post("/v1/me/delete", JSONObject()) != null

    suspend fun feed(code: String): List<FeedMeal>? = get("/v1/groups/$code/feed")?.let { j ->
        j.optJSONArray("feed").objects().map { feedMeal(it, it.optString("name"), it.optBoolean("me"), it.optString("d")) }
    }

    // ---------- admin ----------
    suspend fun claimAdmin(code: String): Boolean = post("/v1/admin/claim", JSONObject().put("code", code)) != null

    suspend fun stats(): AdminStats? = get("/v1/admin/stats")?.let { j ->
        AdminStats(
            j.optInt("users"), j.optInt("active1"), j.optInt("active7"), j.optInt("sharing"), j.optInt("admins"),
            j.optInt("aiToday"), j.optInt("aiDailyLimit"),
            j.optJSONArray("topFoods").objects().map { it.optString("name") to it.optInt("count") },
            j.optInt("active30"), j.optInt("new7"),
            j.optJSONObject("byPlatform")?.optInt("android") ?: 0, j.optJSONObject("byPlatform")?.optInt("ios") ?: 0, j.optInt("arabic"),
            j.optJSONArray("byVersion").objects().map { it.optString("version") to it.optInt("users") },
        )
    }

    suspend fun users(q: String): List<AdminUser>? =
        get("/v1/admin/users?q=" + URLEncoder.encode(q, "UTF-8"))?.let { j -> j.optJSONArray("users").objects().map(::user) }

    suspend fun user(code: String): AdminUserDetail? = get("/v1/admin/users/$code")?.let { j ->
        AdminUserDetail(
            user(j), j.optInt("aiLimit"),
            j.optJSONArray("days").objects().map { d ->
                SharedDay(
                    d.optString("d"), d.optInt("kcal"), d.optInt("target"), d.optInt("protein"), d.optInt("proteinTarget"),
                    d.optInt("water"), d.optBoolean("onTarget"), d.optDouble("weight").takeIf { !it.isNaN() && it > 0 },
                    d.optJSONArray("workouts").objects().map { it.optString("n") to it.optInt("sets") },
                    d.optJSONArray("meals").objects().map { feedMeal(it, "", false, d.optString("d")) },
                )
            }.reversed(),
            messages(j.optJSONArray("messages")),
        )
    }

    suspend fun updateUser(code: String, aiBonus: Int? = null, admin: Boolean? = null, message: String? = null, coachDays: Int? = null): Boolean {
        val b = JSONObject()
        coachDays?.let { b.put("coachDays", it) }
        aiBonus?.let { b.put("aiBonus", it) }
        admin?.let { b.put("admin", it) }
        message?.let { b.put("message", it) }
        return post("/v1/admin/users/$code", b) != null
    }

    /** Signed-in accounts (admin only): total and the most recent ones (name, email, platform, last seen). */
    suspend fun accounts(): Pair<Int, List<List<String>>>? = get("/v1/admin/accounts")?.let { j ->
        j.optInt("total") to j.optJSONArray("accounts").objects().map {
            listOf(it.optString("name"), it.optString("email"), it.optString("provider"), it.optString("platform"), it.optLong("lastSeen").toString())
        }
    }

    suspend fun announce(ar: String, en: String): Boolean = post("/v1/admin/announce", JSONObject().put("ar", ar).put("en", en)) != null

    // ---------- helpers ----------
    private fun user(j: JSONObject) = AdminUser(
        j.optString("code"), j.optString("name"), j.optInt("level", 1), j.optInt("streak"), j.optLong("lastSeen"),
        j.optBoolean("shareAdmin"), j.optBoolean("shareMeals"), j.optInt("aiBonus"), j.optBoolean("admin"),
    )

    private fun feedMeal(m: JSONObject, name: String, me: Boolean, day: String) = FeedMeal(
        name, me, day, m.optString("slot"), m.optInt("kcal"),
        m.optJSONArray("items").objects().map { it.optString("n") to it.optInt("k") },
    )

    private fun messages(a: JSONArray?) = a.objects().map {
        CoachMessage(it.optString("id"), it.optString("text"), it.optString("from"), it.optLong("at"))
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private suspend fun get(path: String): JSONObject? = call("GET", path, null)
    private suspend fun post(path: String, body: JSONObject): JSONObject? = call("POST", path, body)

    private suspend fun call(method: String, path: String, body: JSONObject?): JSONObject? = withContext(Dispatchers.IO) {
        if (!configured) return@withContext null
        try {
            val conn = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("x-install-id", installId)
            conn.setRequestProperty("content-type", "application/json; charset=utf-8")
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            conn.disconnect()
            if (code !in 200..299) null else (if (text.isNullOrBlank()) JSONObject() else JSONObject(text))
        } catch (_: Exception) {
            null
        }
    }
}
