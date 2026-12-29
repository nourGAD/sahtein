package com.nourgad.sahtein.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.nourgad.sahtein.BuildConfig
import com.nourgad.sahtein.data.AccountClient
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Optional Google sign-in with cloud backup and restore. */
@Composable
fun AccountCard(onRestored: () -> Unit) {
    val ctx = LocalContext.current
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    val client = remember { AccountClient(ctx.applicationContext) }
    var account by remember { mutableStateOf(client.cached()) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    AppCard {
        Text("👤 " + l.pick("Account", "الحساب"), style = MaterialTheme.typography.titleMedium)
        val a = account
        if (a == null) {
            Text(l.pick("Optional: sign in to keep a cloud backup and get your data back on a new phone.",
                "اختياري: سجّل دخول عشان نحفظ نسخة من بياناتك على السحابة وترجعلك لو غيّرت موبايلك."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (client.googleConfigured) Button(enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), onClick = {
                busy = true
                scope.launch {
                    try {
                        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                        val res = CredentialManager.create(ctx).getCredential(ctx, GetCredentialRequest.Builder().addCredentialOption(option).build())
                        val cred = res.credential
                        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                            val g = GoogleIdTokenCredential.createFrom(cred.data)
                            account = client.signInWithGoogle(g.idToken, g.displayName)
                            if (account == null) toast(l.pick("Couldn't sign in. Check your internet.", "ماقدرناش نسجّل الدخول. اتأكد من النت."))
                            else if ((account?.cloudBackupAt ?: 0) == 0L) client.uploadBackup().also { account = client.cached() }
                        }
                    } catch (e: Exception) {
                        if (e !is androidx.credentials.exceptions.GetCredentialCancellationException)
                            toast(l.pick("Google sign-in isn't available on this phone.", "تسجيل الدخول بجوجل مش متاح على الموبايل ده."))
                    }
                    busy = false
                }
            }) { Text(l.pick("Sign in with Google", "سجّل دخول بجوجل")) }
            else Text(l.pick("Sign-in is coming soon.", "تسجيل الدخول جاي قريب."), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(a.name.ifBlank { a.email }, fontWeight = FontWeight.SemiBold)
            if (a.email.isNotBlank() && a.name.isNotBlank()) Text(a.email, style = MaterialTheme.typography.bodySmall)
            Text(
                a.cloudBackupAt?.let { l.pick("Last cloud backup: ", "آخر نسخة على السحابة: ") + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }
                    ?: l.pick("No cloud backup yet.", "لسه مفيش نسخة على السحابة."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(l.pick("Backed up automatically once a day.", "بيتحفظ لوحده مرة كل يوم."), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = {
                    busy = true
                    scope.launch { toast(if (client.uploadBackup()) l.pick("Backed up ✅", "اتحفظت ✅") else l.pick("Backup failed.", "الحفظ ماتمّش.")); account = client.cached(); busy = false }
                }, modifier = Modifier.weight(1f)) { Text(l.pick("Back up now", "احفظ دلوقتي")) }
                OutlinedButton(enabled = !busy && a.cloudBackupAt != null, onClick = {
                    busy = true
                    scope.launch {
                        val ok = client.restoreBackup()
                        toast(if (ok) l.pick("Restored ✅", "اترجّعت ✅") else l.pick("Restore failed.", "الاسترجاع ماتمّش."))
                        busy = false
                        if (ok) onRestored()
                    }
                }, modifier = Modifier.weight(1f)) { Text(l.pick("Restore", "رجّع النسخة")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { client.signOut(); account = null }) { Text(l.pick("Sign out", "تسجيل خروج")) }
                TextButton(onClick = { confirmDelete = true }) { Text(l.pick("Delete account", "امسح حسابي"), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(l.pick("Delete your account?", "تمسح حسابك؟")) },
        text = { Text(l.pick("This deletes your account and cloud backup from our server. Data on this phone stays.", "ده هيمسح حسابك والنسخة اللي على السيرفر. البيانات اللي على الموبايل هتفضل.")) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; scope.launch { if (client.deleteAccount()) { account = null; toast(l.pick("Account deleted.", "الحساب اتمسح.")) } } }) {
            Text(l.pick("Delete", "امسح"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(l.pick("Cancel", "إلغاء")) } },
    )
}
