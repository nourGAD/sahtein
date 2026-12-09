package com.nourgad.sahtein.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Daily automatic backup into a folder the user picked once (e.g. Google Drive or Downloads), so data survives
 * uninstalling, a new phone or a factory reset. Android's own cloud backup runs too; this one is under the user's control.
 */
object AutoBackup {
    private const val FILE = "sahtein-backup.json"
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    private fun sp(c: Context) = c.getSharedPreferences("sahtein_backup", Context.MODE_PRIVATE)
    fun folder(c: Context): Uri? = sp(c).getString("folder", null)?.let(Uri::parse)
    fun lastAt(c: Context): Long = sp(c).getLong("last", 0)

    fun setFolder(c: Context, uri: Uri?) {
        val old = folder(c)
        if (old == uri) return
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        // Keep the previous permission until the new folder is successfully authorized.
        if (uri != null) c.contentResolver.takePersistableUriPermission(uri, flags)
        old?.let { runCatching { c.contentResolver.releasePersistableUriPermission(it, flags) } }
        sp(c).edit().putString("folder", uri?.toString()).putLong("last", 0).apply()
    }

    fun folderName(c: Context): String? = runCatching { folder(c)?.let { DocumentFile.fromTreeUri(c, it)?.name } }.getOrNull()

    /** Writes the backup when a day has passed since the last one (or now when [force]). Returns true on success. */
    suspend fun runIfDue(c: Context, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val tree = folder(c) ?: return@withContext false
        if (!force && System.currentTimeMillis() - lastAt(c) < DAY_MS) return@withContext false
        if (AppDb.get(c).dao().profileNow() == null) return@withContext false
        try {
            val dir = DocumentFile.fromTreeUri(c, tree) ?: return@withContext false
            val file = find(dir) ?: dir.createFile("application/json", FILE) ?: return@withContext false
            Backup.export(c, file.uri)
            sp(c).edit().putLong("last", System.currentTimeMillis()).apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** The backup file in the chosen folder, for restoring on a new install. */
    fun existing(c: Context, tree: Uri): Uri? = DocumentFile.fromTreeUri(c, tree)?.let(::find)?.uri

    // Some storage apps add ".json" themselves, others keep the name as given.
    private fun find(dir: DocumentFile): DocumentFile? =
        dir.findFile(FILE) ?: dir.findFile("$FILE.json") ?: dir.findFile(FILE.removeSuffix(".json"))
}
