package com.videotagger.app

import android.os.Build
import android.os.Environment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Quiet period after a change before an automatic backup is written. */
const val AUTO_BACKUP_DELAY_MS = 5_000L

/**
 * Automatic tag and settings backups in shared storage, so they survive uninstalling the app.
 * Keeps the newest [MAX_BACKUPS] files; older ones are deleted when a new one is written.
 */
object AutoBackupStore {
    const val MAX_BACKUPS = 3
    const val DISPLAY_PATH = "Documents/VideoTagger/auto-backups"
    private const val PREFIX = "auto-backup-"
    private const val SUFFIX = ".json"

    @Suppress("DEPRECATION")
    private fun directory(): File = File(Environment.getExternalStorageDirectory(), DISPLAY_PATH)

    /** Automatic backups need all-files access to reach shared storage. */
    fun canWrite(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    /** Backup files, newest first. */
    fun list(): List<File> =
        directory().listFiles { file -> file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(SUFFIX) }
            ?.sortedByDescending { it.name }
            .orEmpty()

    /** Backups that parse and look like tag backups, newest first. Damaged files are skipped. */
    fun validBackups(): List<Pair<File, JSONObject>> =
        list().mapNotNull { file -> readValid(file)?.let { file to it } }

    fun readValid(file: File): JSONObject? = runCatching {
        val json = JSONObject(file.readText(Charsets.UTF_8))
        require(json.optString("format") == "GalleryTagBackup")
        require(json.optJSONArray("tags") != null && json.optJSONArray("videos") != null)
        json
    }.getOrNull()

    /**
     * Writes [document] as the newest backup and prunes to [MAX_BACKUPS].
     * Returns false when the newest valid backup already holds the same data.
     */
    fun saveIfChanged(document: String): Boolean {
        val incoming = JSONObject(document)
        val newest = validBackups().firstOrNull()?.second
        if (newest != null) {
            if (signature(newest) == signature(incoming)) return false
            // Never replace a backup that has tags with one from an emptied library.
            if (tagCount(newest) > 0 && tagCount(incoming) == 0) return false
        }
        val dir = directory().apply { mkdirs() }
        val name = PREFIX + SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date()) + SUFFIX
        val target = File(dir, name)
        val temp = File(dir, "$name.tmp")
        temp.writeText(document, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            temp.delete()
            error("Couldn't finish the automatic backup")
        }
        list().drop(MAX_BACKUPS).forEach { it.delete() }
        return true
    }

    private fun signature(json: JSONObject): String =
        "${json.optJSONArray("tags")}|${json.optJSONArray("videos")}|${json.optJSONObject("settings")}"

    private fun tagCount(json: JSONObject): Int = json.optJSONArray("tags")?.length() ?: 0
}

@Composable
fun RestoreBackupPrompt(onRestore: () -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Restore your backup?") },
        text = { Text("Gallery found automatic backups of your tags and settings in ${AutoBackupStore.DISPLAY_PATH}. Restore the latest usable one?") },
        confirmButton = { TextButton(onClick = onRestore) { Text("Restore") } },
        dismissButton = { TextButton(onClick = onSkip) { Text("Not now") } }
    )
}
