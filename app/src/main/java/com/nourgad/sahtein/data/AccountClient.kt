package com.nourgad.sahtein.data

import android.content.Context
import com.nourgad.sahtein.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Account(val name: String, val email: String, val provider: String, val cloudBackupAt: Long?)

/** Optional sign-in and the account's cloud backup. The token is kept on the phone only. */
class AccountClient(private val context: Context) {
    private val base = BuildConfig.AI_BASE_URL
    /** Account token lives in its own file, excluded from Android backup and device transfer (see backup rules). */
    private val sp: android.content.SharedPreferences get() {
        val secure = context.getSharedPreferences("sahtein_secure", Context.MODE_PRIVATE)
        val old = context.getSharedPreferences("sahtein", Context.MODE_PRIVATE)
        if (old.contains("acct_token")) { // one-time move from the old file
            secure.edit().apply {
                putString("acct_token", old.getString("acct_token", null)); putString("acct_name", old.getString("acct_name", ""))
                putString("acct_email", old.getString("acct_email", "")); putString("acct_provider", old.getString("acct_provider", ""))
                putLong("acct_backup_at", old.getLong("acct_backup_at", 0))
            }.commit()
            old.edit().remove("acct_token").remove("acct_name").remove("acct_email").remove("acct_provider").remove("acct_backup_at").apply()
        }
        return secure
    }
    val googleConfigured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank() && base.startsWith("https://")

    val signedIn: Boolean get() = !sp.getString("acct_token", null).isNullOrBlank()
    fun cached(): Account? = if (!signedIn) null else Account(
        sp.getString("acct_name", "") ?: "", sp.getString("acct_email", "") ?: "", sp.getString("acct_provider", "") ?: "",
        sp.getLong("acct_backup_at", 0).takeIf { it > 0 },
    )

    /** Sends the Google ID token to our server, which checks it and returns our own session token. */
    suspend fun signInWithGoogle(idToken: String, name: String?): Account? {
        val j = call("POST", "/v1/auth/google", JSONObject().put("idToken", idToken).put("platform", "android").put("name", name ?: "")) ?: return null
        val a = j.optJSONObject("account") ?: return null
        val at = j.optJSONObject("backups")?.optLong("android", 0) ?: 0
        sp.edit().putString("acct_token", j.optString("token")).putString("acct_name", a.optString("name"))
            .putString("acct_email", a.optString("email")).putString("acct_provider", a.optString("provider")).putLong("acct_backup_at", at).apply()
        return cached()
    }

    fun signOut() = sp.edit().remove("acct_token").remove("acct_name").remove("acct_email").remove("acct_provider").remove("acct_backup_at").apply()

    suspend fun deleteAccount(): Boolean = (call("POST", "/v1/account/delete", JSONObject()) != null).also { if (it) signOut() }

    suspend fun uploadBackup(): Boolean {
        val data = Backup.exportJson(context)
        val ok = call("POST", "/v1/account/backup", JSONObject().put("platform", "android").put("data", data)) != null
        if (ok) sp.edit().putLong("acct_backup_at", System.currentTimeMillis()).apply()
        return ok
    }

    /** Uploads at most once a day, when signed in. */
    suspend fun autoBackupIfDue() {
        if (signedIn && System.currentTimeMillis() - sp.getLong("acct_backup_at", 0) > 20 * 3600_000L) uploadBackup()
    }

    suspend fun restoreBackup(): Boolean {
        val j = call("GET", "/v1/account/backup?platform=android", null) ?: return false
        return Backup.importJson(context, j.optString("data"))
    }

    private suspend fun call(method: String, path: String, body: JSONObject?): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val conn = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("x-install-id", installId())
            sp.getString("acct_token", null)?.let { conn.setRequestProperty("authorization", "Bearer $it") }
            conn.setRequestProperty("content-type", "application/json; charset=utf-8")
            if (body != null) { conn.doOutput = true; conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) } }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            conn.disconnect()
            if (code == 401 && path.startsWith("/v1/account")) signOut()
            if (code !in 200..299) null else (if (text.isNullOrBlank()) JSONObject() else JSONObject(text))
        } catch (_: Exception) { null }
    }

    private fun installId(): String = sp.getString("install_id", null) ?: java.util.UUID.randomUUID().toString().also { sp.edit().putString("install_id", it).apply() }
}
