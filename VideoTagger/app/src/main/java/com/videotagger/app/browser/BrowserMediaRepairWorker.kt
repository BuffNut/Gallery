package com.videotagger.app.browser

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.videotagger.app.diagnostics.AppDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * One-time pass over browser downloads that already exist in Movies/GalleryDownloads and Music/GalleryDownloads.
 * Files that are already valid seekable MP4s are left alone. The job is marked done only after a complete pass,
 * so an interrupted run or a missing storage permission is retried on the next launch.
 */
class BrowserMediaRepairWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        AppDiagnostics.initialize(applicationContext)
        val preferences = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (preferences.getBoolean(DONE_KEY, false)) return@withContext Result.success()
        if (!canReadDownloadFolders()) return@withContext Result.success()

        var repaired = 0
        val folders = listOf(Environment.DIRECTORY_MOVIES, Environment.DIRECTORY_MUSIC)
            .map { File(Environment.getExternalStoragePublicDirectory(it), "GalleryDownloads") }
        for (folder in folders) {
            for (file in folder.listFiles().orEmpty()) {
                if (isStopped) return@withContext Result.retry()
                if (!file.isFile) continue
                // Leftovers from an interrupted repair. The original they came from is still present.
                if (file.name.startsWith(".") && file.name.endsWith(".repairing.mp4")) {
                    file.delete()
                    continue
                }
                val outcome = BrowserMediaRepair.repairInPlace(file)
                if (outcome.repaired) {
                    repaired++
                    MediaScannerConnection.scanFile(applicationContext,
                        arrayOf(file.absolutePath, outcome.file.absolutePath), null, null)
                    AppDiagnostics.recordInformation(applicationContext, "Downloads", "Repairing an existing download",
                        "A saved download was rewritten as a seekable MP4", "container=${outcome.container}; hasAudio=${outcome.hasAudio}")
                }
                outcome.reason?.let {
                    AppDiagnostics.recordWarning(applicationContext, "Downloads", "Repairing an existing download",
                        "A saved download could not be repaired and was kept as it is", it,
                        contextDetails = "container=${outcome.container}; no media content or URL recorded.")
                }
            }
        }

        preferences.edit().putBoolean(DONE_KEY, true).apply()
        if (repaired > 0) {
            applicationContext.sendBroadcast(Intent(YtDlpDownloadWorker.ACTION_GALLERY_YTDLP_COMPLETE)
                .setPackage(applicationContext.packageName))
        }
        Result.success()
    }

    private fun canReadDownloadFolders(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }

    companion object {
        const val WORK_NAME = "browser-media-repair-v1"
        const val PREFS = "gallery_browser"
        const val DONE_KEY = "browser_media_repair_v1_done"

        fun scheduleIfNeeded(context: Context) {
            val app = context.applicationContext
            if (app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DONE_KEY, false)) return
            WorkManager.getInstance(app).enqueueUniqueWork(
                WORK_NAME, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<BrowserMediaRepairWorker>().build()
            )
        }
    }
}
