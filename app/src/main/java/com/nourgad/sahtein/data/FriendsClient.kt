package com.nourgad.sahtein.data

import android.content.Context
import com.nourgad.sahtein.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class FriendMember(
    val name: String, val points: Int, val streak: Int, val me: Boolean,
    val level: Int = 1, val onTarget7: Int = 0, val workouts7: Int = 0, val sharesMeals: Boolean = false, val id: String = "",
)
data class FriendGroup(val code: String, val title: String, val members: List<FriendMember>)

sealed interface FriendsResult<out T> {
    data class Ok<T>(val value: T) : FriendsResult<T>
    data object NotFound : FriendsResult<Nothing>
    data object Full : FriendsResult<Nothing>
    data object Offline : FriendsResult<Nothing>
}

/**
 * Friends' weekly challenge. Only a nickname, weekly points and streak are shared; no food or weight data.
 * Members are identified on the server by a hash of the random install id.
 */
class FriendsClient(private val context: Context) {
    private val base = BuildConfig.AI_BASE_URL

    val configured: Boolean get() = base.startsWith("https://")

    private val installId: String by lazy {
        val prefs = context.getSharedPreferences("sahtein", Context.MODE_PRIVATE)
        prefs.getString("install_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("install_id", it).apply()
        }
    }

    suspend fun create(name: String, title: String): FriendsResult<FriendGroup> =
        call("POST", "/v1/groups", JSONObject().put("name", name).put("title", title))

    suspend fun join(code: String, name: String): FriendsResult<FriendGroup> =
        call("POST", "/v1/groups/join", JSONObject().put("code", code).put("name", name))

    suspend fun leave(code: String): FriendsResult<FriendGroup> =
        call("POST", "/v1/groups/leave", JSONObject().put("code", code))

    suspend fun group(code: String, week: String): FriendsResult<FriendGroup> =
        call("GET", "/v1/groups/$code?week=$week", null)

    /** Sends this week's points to every group the user is in. */
    suspend fun pushScore(codes: List<String>, week: String, points: Int, streak: Int, name: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!configured || codes.isEmpty()) return@withContext false
            try {
                val body = JSONObject().put("codes", JSONArray(codes)).put("week", week).put("points", points)
                    .put("streak", streak).put("name", name)
                request("POST", "/v1/groups/score", body).first == 200
            } catch (_: Exception) {
                false
            }
        }

    private suspend fun call(method: String, path: String, body: JSONObject?): FriendsResult<FriendGroup> =
        withContext(Dispatchers.IO) {
            if (!configured) return@withContext FriendsResult.Offline
            try {
                val (code, json) = request(method, path, body)
                when (code) {
                    200 -> FriendsResult.Ok(parse(json))
                    404 -> FriendsResult.NotFound
                    409 -> FriendsResult.Full
                    else -> FriendsResult.Offline
                }
            } catch (_: Exception) {
                FriendsResult.Offline
            }
        }

    private fun parse(j: JSONObject): FriendGroup {
        val arr = j.optJSONArray("members") ?: JSONArray()
        val members = (0 until arr.length()).map {
            val m = arr.getJSONObject(it)
            FriendMember(
                m.optString("name"), m.optInt("points"), m.optInt("streak"), m.optBoolean("me"),
                m.optInt("level", 1), m.optInt("onTarget7"), m.optInt("workouts7"), m.optBoolean("sharesMeals"), m.optString("id"),
            )
        }.sortedByDescending { it.points }
        return FriendGroup(j.optString("code"), j.optString("title"), members)
    }

    private fun request(method: String, path: String, body: JSONObject?): Pair<Int, JSONObject> {
        val conn = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("x-install-id", installId)
        conn.setRequestProperty("content-type", "application/json")
        if (body != null) {
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
        conn.disconnect()
        return code to (try { JSONObject(text) } catch (_: Exception) { JSONObject() })
    }
}
