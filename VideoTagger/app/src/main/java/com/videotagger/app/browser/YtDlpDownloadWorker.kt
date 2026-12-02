package com.videotagger.app.browser

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.ContentValues
import android.content.pm.ServiceInfo
import android.provider.MediaStore
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.chaquo.python.Python
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

class YtDlpDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val notificationId = (id.toString().hashCode() and 0x7fffffff).coerceAtLeast(1)

    override suspend fun doWork(): Result {
        val url = inputData.getString(KEY_URL) ?: return failure("Missing page URL.")
        val formatId = inputData.getString(KEY_FORMAT) ?: return failure("Missing format selection.")
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "Video" }
        val userAgent = inputData.getString(KEY_USER_AGENT).orEmpty()
        val cookieFile = inputData.getString(KEY_COOKIE_FILE).orEmpty()
        val staging = File(applicationContext.cacheDir, "yt-dlp/$id")
        staging.mkdirs()
        createNotificationChannel()
        setForeground(foregroundInfo(title, "Preparing download", 0, false))
        setProgress(Data.Builder().putString("status_text", "Extracting").putInt("progress", 0)
            .putString(KEY_TITLE, title).build())
        return try {
            val resultText = withContext(Dispatchers.IO) {
                YtDlpEngine.ensureStarted(applicationContext)
                val listener = YtDlpProgressReporter(this@YtDlpDownloadWorker, title, notificationId)
                Python.getInstance().getModule("gallery_ytdlp").callAttr(
                    "download", url, formatId, staging.absolutePath, userAgent, cookieFile, listener
                ).toString()
            }
            val result = JSONObject(resultText)
            if (!result.optBoolean("ok")) return failure(result.optString("error", "yt-dlp could not download this video."))
            val source = File(result.getString("path"))
            if (!source.isFile || source.length() <= 0L) return failure("yt-dlp did not produce a readable media file.")
            val sourceSize = source.length()
            setProgress(Data.Builder().putString("status_text", "Saving to Gallery").putInt("progress", 100).build())
            val mediaDirName = if (inputData.getString(KEY_KIND) == "Audio only") Environment.DIRECTORY_MUSIC
                else Environment.DIRECTORY_MOVIES
            val safeTitle = sanitizeFileName(result.optString("title", title)).ifBlank { "Video" }.take(90)
            val extension = source.extension.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "mp4"
            val mime = when (extension.lowercase()) {
                "m4a", "mp4", "m4v" -> if (mediaDirName == Environment.DIRECTORY_MUSIC) "audio/mp4" else "video/mp4"
                "mp3" -> "audio/mpeg"
                "aac" -> "audio/aac"
                "opus" -> "audio/opus"
                "ogg", "oga" -> "audio/ogg"
                "wav" -> "audio/wav"
                "webm" -> if (mediaDirName == Environment.DIRECTORY_MUSIC) "audio/webm" else "video/webm"
                "mkv" -> "video/x-matroska"
                else -> if (mediaDirName == Environment.DIRECTORY_MUSIC) "audio/*" else "video/*"
            }
            val filename = "${safeTitle}_${id.toString().take(8)}.$extension"
            val mediaUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (mediaDirName == Environment.DIRECTORY_MUSIC)
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$mediaDirName/GalleryDownloads")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val inserted = applicationContext.contentResolver.insert(collection, values)
                    ?: return failure("Android could not add this download to the media library.")
                try {
                    applicationContext.contentResolver.openOutputStream(inserted, "w")?.use { output ->
                        source.inputStream().use { input -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Android could not open the media library file.")
                    val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    applicationContext.contentResolver.update(inserted, ready, null, null)
                    inserted
                } catch (error: Throwable) {
                    applicationContext.contentResolver.delete(inserted, null, null)
                    throw error
                }
            } else {
                val folder = File(Environment.getExternalStoragePublicDirectory(mediaDirName), "GalleryDownloads")
                if (!folder.exists() && !folder.mkdirs()) return failure("Could not create the GalleryDownloads folder.")
                val destination = File(folder, filename)
                source.copyTo(destination, overwrite = true)
                if (destination.length() <= 0L) return failure("The saved media file is empty.")
                suspendCancellableCoroutine<android.net.Uri?> { continuation ->
                    android.media.MediaScannerConnection.scanFile(applicationContext,
                        arrayOf(destination.absolutePath), arrayOf(mime)) { _, uri ->
                            if (continuation.isActive) continuation.resume(uri)
                        }
                } ?: return failure("Android could not add this download to the media library.")
            }
            source.delete()
            applicationContext.sendBroadcast(Intent(ACTION_GALLERY_YTDLP_COMPLETE).setPackage(applicationContext.packageName))
            val completed = Data.Builder().putString("output_name", filename)
                .putString("output_uri", mediaUri?.toString())
                .putString("output_mime", mime)
                .putString("output_title", safeTitle).putString(KEY_TITLE, safeTitle).putString("output_source", "yt-dlp")
                .putString("output_url", url).putString("output_format", formatId)
                .putString("output_kind", inputData.getString(KEY_KIND).orEmpty())
                .putLong("output_size", sourceSize).build()
            if (cookieFile.isNotBlank()) File(cookieFile).delete()
            Result.success(completed)
        } catch (cancelled: CancellationException) {
            if (cookieFile.isNotBlank()) File(cookieFile).delete()
            throw cancelled
        } catch (error: Throwable) {
            failure(error.message ?: "The download failed.")
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun failure(message: String): Result {
        val result = Data.Builder().putString(KEY_ERROR, message.take(800))
        listOf(KEY_URL, KEY_FORMAT, KEY_TITLE, KEY_USER_AGENT, KEY_COOKIE_FILE, KEY_KIND).forEach { key ->
            inputData.getString(key)?.let { result.putString(key, it) }
        }
        return Result.failure(result.build())
    }

    private fun sanitizeFileName(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        .trim().trim('.').replace(Regex("\\s+"), " ")

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Video downloads", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun foregroundInfo(title: String, status: String, percent: Int, indeterminate: Boolean): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(com.videotagger.app.R.mipmap.ic_launcher)
            .setContentTitle(title).setContentText(status).setOnlyAlertOnce(true).setOngoing(true)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
            .addAction(0, "Cancel", androidx.work.WorkManager.getInstance(applicationContext).createCancelPendingIntent(id))
            .build()
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        return ForegroundInfo(notificationId, notification, serviceType)
    }

    companion object {
        const val ACTION_GALLERY_YTDLP_COMPLETE = "com.videotagger.app.action.YTDLP_DOWNLOAD_COMPLETE"
        const val TAG = "gallery-ytdlp"
        const val KEY_URL = "url"
        const val KEY_FORMAT = "format_id"
        const val KEY_TITLE = "title"
        const val KEY_USER_AGENT = "user_agent"
        const val KEY_COOKIE_FILE = "cookie_file"
        const val KEY_KIND = "kind"
        const val KEY_ERROR = "error_message"
        private const val CHANNEL_ID = "gallery_video_downloads"
    }
}

class YtDlpProgressReporter(
    private val worker: YtDlpDownloadWorker,
    private val title: String,
    private val notificationId: Int
) {
    fun onProgress(downloaded: Long, total: Long, speed: Double, eta: Long, status: String) {
        if (worker.isStopped) throw CancellationException("Download canceled")
        val progress = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
        val speedText = if (speed > 0) " · ${formatBytesPerSecond(speed)}" else ""
        val statusText = if (status == "finished") "Processing file" else "${progress}%$speedText"
        worker.setProgressAsync(Data.Builder().putString("status_text", statusText)
            .putInt("progress", progress).putLong("downloaded", downloaded).putLong("total", total)
            .putDouble("speed", speed).putLong("eta", eta)
            .putString(YtDlpDownloadWorker.KEY_TITLE, title).build())
        val context = worker.applicationContext
        val notification = NotificationCompat.Builder(context, "gallery_video_downloads")
            .setSmallIcon(com.videotagger.app.R.mipmap.ic_launcher)
            .setContentTitle(title).setContentText(statusText).setOnlyAlertOnce(true).setOngoing(true)
            .setProgress(100, progress, total <= 0L)
            .addAction(0, "Cancel", androidx.work.WorkManager.getInstance(context).createCancelPendingIntent(worker.id))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notification) }
    }

    private fun formatBytesPerSecond(value: Double): String = when {
        value >= 1024.0 * 1024 -> "%.1f MB/s".format(value / (1024.0 * 1024))
        value >= 1024.0 -> "%.0f KB/s".format(value / 1024.0)
        else -> "%.0f B/s".format(value)
    }
}
