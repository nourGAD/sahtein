package com.nourgad.sahtein.data

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.coroutines.resume

/**
 * Play Integrity: proves to the AI server that this is the real app from Google Play on a real phone.
 * Runs at most every day or two; failures are silent (the server then treats the install as unverified).
 */
object Attest {
    /** Google Cloud project linked in Play Console → App integrity (sahtein-514719). */
    private const val CLOUD_PROJECT_NUMBER = 599950855353L
    private const val BASE = "https://sahtein-ai-599950855353.europe-west1.run.app"

    private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }; addOnFailureListener { c.resume(null) }
    }

    private fun sha256(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun refreshIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences("sahtein", Context.MODE_PRIVATE)
        if (prefs.getLong("attest_until", 0) > System.currentTimeMillis() + 86_400_000L) return
        val installId = prefs.getString("install_id", null) ?: return
        val day = LocalDate.now(ZoneOffset.UTC).toString()
        val manager = IntegrityManagerFactory.createStandard(context.applicationContext)
        val provider = manager.prepareIntegrityToken(PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(CLOUD_PROJECT_NUMBER).build()).awaitOrNull() ?: return
        val token = provider.request(StandardIntegrityTokenRequest.builder().setRequestHash(sha256("${installId.lowercase()}:$day")).build())
            .awaitOrNull()?.token() ?: return
        val until = withContext(Dispatchers.IO) {
            runCatching {
                val conn = URL("$BASE/v1/attest").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.connectTimeout = 15_000; conn.readTimeout = 20_000; conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json")
                conn.setRequestProperty("x-install-id", installId)
                conn.setRequestProperty("x-sahtein-sig", com.nourgad.sahtein.shared.AppSig.sign(installId))
                conn.outputStream.use { it.write(JSONObject().put("platform", "android").put("token", token).toString().toByteArray()) }
                if (conn.responseCode == 200) JSONObject(conn.inputStream.bufferedReader().readText()).optLong("until") else null
            }.getOrNull()
        } ?: return
        prefs.edit().putLong("attest_until", until).apply()
    }
}
