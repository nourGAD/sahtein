package com.nourgad.sahtein.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.ui.AppCard
import com.nourgad.sahtein.ui.LocalLang
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Parameters
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.serialization.json.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

/** iOS OAuth client ID from Google Cloud; empty hides "Sign in with Google" on iPhone. */
const val GOOGLE_IOS_CLIENT_ID = "599950855353-41aiacmsgtfrvmt664n75f4d45locd3a.apps.googleusercontent.com"

/** Optional sign-in (Apple / Google) and the account's cloud backup. */
internal class AccountApi(private val store: LocalStore, private val ai: AiApi) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 30_000 }; expectSuccess = false }

    /** The token is in the Keychain; older versions kept it in the store, so move it once. */
    private val savedToken: String? get() {
        store.get("acct_token")?.let { old -> SecureStore.put("acct_token", old); store.remove("acct_token") }
        return SecureStore.get("acct_token")
    }
    val signedIn get() = !savedToken.isNullOrBlank()
    val name get() = store.get("acct_name").orEmpty()
    val email get() = store.get("acct_email").orEmpty()
    val backupAt get() = store.get("acct_backup_at")?.toLongOrNull()

    suspend fun signIn(provider: String, idToken: String, name: String?): Boolean = try {
        val r = client.post("$base/v1/auth/$provider") {
            header("x-install-id", ai.installId); contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("idToken", idToken); put("platform", "ios"); put("name", name ?: "") }.toString())
        }
        if (r.status.value != 200) false else {
            val j = Json.parseToJsonElement(r.bodyAsText()).jsonObject
            val a = j["account"]!!.jsonObject
            SecureStore.put("acct_token", j["token"]!!.jsonPrimitive.content)
            store.put("acct_name", a["name"]?.jsonPrimitive?.contentOrNull.orEmpty())
            store.put("acct_email", a["email"]?.jsonPrimitive?.contentOrNull.orEmpty())
            (j["backups"] as? JsonObject)?.get("ios")?.jsonPrimitive?.longOrNull?.let { store.put("acct_backup_at", "$it") } ?: store.remove("acct_backup_at")
            true
        }
    } catch (_: Exception) { false }

    fun signOut() { SecureStore.put("acct_token", null); listOf("acct_token", "acct_name", "acct_email", "acct_backup_at").forEach(store::remove) }

    private suspend fun authed(method: String, path: String, body: String? = null): String? = try {
        val token = savedToken ?: return null
        val r = if (method == "GET") client.get(base + path) { header("x-install-id", ai.installId); header("authorization", "Bearer $token") }
        else client.post(base + path) {
            header("x-install-id", ai.installId); header("authorization", "Bearer $token")
            contentType(ContentType.Application.Json); setBody(body ?: "{}")
        }
        if (r.status.value == 401) signOut()
        if (r.status.value == 200) r.bodyAsText() else null
    } catch (_: Exception) { null }

    suspend fun upload(): Boolean {
        val ok = authed("POST", "/v1/account/backup", buildJsonObject { put("platform", "ios"); put("data", backupJson(store)) }.toString()) != null
        if (ok) store.put("acct_backup_at", "${Clock.System.now().toEpochMilliseconds()}")
        return ok
    }

    suspend fun autoBackupIfDue() {
        val last = backupAt ?: 0
        if (signedIn && Clock.System.now().toEpochMilliseconds() - last > 20 * 3600_000L) upload()
    }

    suspend fun restore(): Boolean {
        val text = authed("GET", "/v1/account/backup?platform=ios") ?: return false
        val data = (Json.parseToJsonElement(text) as? JsonObject)?.get("data")?.jsonPrimitive?.contentOrNull ?: return false
        val keep = listOf("acct_token", "acct_name", "acct_email", "acct_backup_at").associateWith { store.get(it) }
        val ok = restoreBackup(store, data)
        keep.forEach { (k, v) -> if (v != null) store.put(k, v) }
        return ok
    }

    suspend fun delete(): Boolean = (authed("POST", "/v1/account/delete") != null).also { if (it) signOut() }

    /** Google sign-in in a secure browser sheet (OAuth code + PKCE), then exchanges the code for an ID token. */
    @OptIn(ExperimentalEncodingApi::class)
    fun googleSignIn(onToken: (String?) -> Unit, exchange: suspend (String, String, String) -> String?) {
        if (GOOGLE_IOS_CLIENT_ID.isBlank()) return onToken(null)
        val scheme = "com.googleusercontent.apps." + GOOGLE_IOS_CLIENT_ID.removeSuffix(".apps.googleusercontent.com")
        val redirect = "$scheme:/oauth2redirect"
        val verifier = Base64.UrlSafe.encode(Random.nextBytes(32)).trimEnd('=')
        val challenge = Base64.UrlSafe.encode(AppSig.sha256(verifier.encodeToByteArray())).trimEnd('=')
        val url = "https://accounts.google.com/o/oauth2/v2/auth?client_id=$GOOGLE_IOS_CLIENT_ID&redirect_uri=" + urlEnc(redirect) +
            "&response_type=code&scope=openid%20email%20profile&code_challenge=$challenge&code_challenge_method=S256&prompt=select_account"
        webAuth(url, scheme) { back ->
            val code = back?.substringAfter("code=", "")?.substringBefore('&')?.takeIf { it.isNotBlank() }
            if (code == null) onToken(null) else kotlinx.coroutines.MainScope().launch { onToken(exchange(code, verifier, redirect)) }
        }
    }

    suspend fun exchangeGoogleCode(code: String, verifier: String, redirect: String): String? = try {
        val r = client.post("https://oauth2.googleapis.com/token") {
            setBody(FormDataContent(Parameters.build {
                append("code", decode(code)); append("client_id", GOOGLE_IOS_CLIENT_ID); append("redirect_uri", redirect)
                append("code_verifier", verifier); append("grant_type", "authorization_code")
            }))
        }
        (Json.parseToJsonElement(r.bodyAsText()) as? JsonObject)?.get("id_token")?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) { null }

    private fun urlEnc(s: String) = com.nourgad.sahtein.domain.urlEncode(s)
    private fun decode(s: String) = s.replace("%2F", "/").replace("%2f", "/")
}

@Composable
internal fun AccountCardIos(api: AccountApi, onRestored: () -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(api.signedIn) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }

    fun afterSignIn(ok: Boolean) {
        busy = false; signedIn = ok
        msg = if (ok) null else l.pick("Couldn't sign in. Check your internet.", "ماقدرناش نسجّل الدخول. اتأكد من النت.")
        if (ok && api.backupAt == null) scope.launch { api.upload(); tick++ }
    }

    AppCard {
        Text("👤 " + l.pick("Account", "الحساب"), style = MaterialTheme.typography.titleMedium)
        if (!signedIn) {
            Text(l.pick("Optional: sign in to keep a cloud backup and get your data back on a new iPhone.",
                "اختياري: سجّل دخول عشان نحفظ نسخة من بياناتك على السحابة وترجعلك لو غيّرت الآيفون."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), onClick = {
                busy = true
                AppleSignIn.start { token, name -> if (token == null) busy = false else scope.launch { afterSignIn(api.signIn("apple", token, name)) } }
            }) { Text(" " + l.pick("Sign in with Apple", "سجّل دخول بـApple")) }
            if (GOOGLE_IOS_CLIENT_ID.isNotBlank()) OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                busy = true
                api.googleSignIn({ token -> if (token == null) busy = false else scope.launch { afterSignIn(api.signIn("google", token, null)) } }, api::exchangeGoogleCode)
            }) { Text(l.pick("Sign in with Google", "سجّل دخول بجوجل")) }
        } else {
            key(tick) {
                Text(api.name.ifBlank { api.email.ifBlank { l.pick("Signed in", "مسجّل دخول") } }, fontWeight = FontWeight.SemiBold)
                if (api.email.isNotBlank() && api.name.isNotBlank()) Text(api.email, style = MaterialTheme.typography.bodySmall)
                Text(api.backupAt?.let { l.pick("Cloud backup: saved", "النسخة على السحابة: محفوظة") + " (${dayLabel(it / 86_400_000L)})" }
                    ?: l.pick("No cloud backup yet.", "لسه مفيش نسخة على السحابة."), style = MaterialTheme.typography.bodySmall)
            }
            Text(l.pick("Backed up automatically once a day.", "بيتحفظ لوحده مرة كل يوم."), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { busy = true; scope.launch { msg = if (api.upload()) l.pick("Backed up ✅", "اتحفظت ✅") else l.pick("Backup failed.", "الحفظ ماتمّش."); tick++; busy = false } },
                    modifier = Modifier.weight(1f)) { Text(l.pick("Back up now", "احفظ دلوقتي")) }
                OutlinedButton(enabled = !busy && api.backupAt != null, onClick = {
                    busy = true
                    scope.launch { val ok = api.restore(); msg = if (ok) l.pick("Restored ✅", "اترجّعت ✅") else l.pick("Restore failed.", "الاسترجاع ماتمّش."); busy = false; if (ok) onRestored() }
                }, modifier = Modifier.weight(1f)) { Text(l.pick("Restore", "رجّع النسخة")) }
            }
            Row {
                TextButton(onClick = { api.signOut(); signedIn = false }) { Text(l.pick("Sign out", "تسجيل خروج")) }
                TextButton(onClick = { confirmDelete = true }) { Text(l.pick("Delete account", "امسح حسابي"), color = MaterialTheme.colorScheme.error) }
            }
        }
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(l.pick("Delete your account?", "تمسح حسابك؟")) },
        text = { Text(l.pick("This deletes your account and cloud backup from our server. Data on this iPhone stays.", "ده هيمسح حسابك والنسخة اللي على السيرفر. البيانات اللي على الآيفون هتفضل.")) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; scope.launch { if (api.delete()) signedIn = false } }) { Text(l.pick("Delete", "امسح"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(l.pick("Cancel", "إلغاء")) } },
    )
}
