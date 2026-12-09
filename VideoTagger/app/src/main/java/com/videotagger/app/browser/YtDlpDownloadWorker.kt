package com.videotagger.app.browser

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.ContentValues
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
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
import com.videotagger.app.data.GalleryDatabase
import com.videotagger.app.data.VideoSourceEntity
import com.videotagger.app.data.VideoSourceKeys
import com.videotagger.app.diagnostics.AppDiagnostics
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
        AppDiagnostics.initialize(applicationContext)
        val url = inputData.getString(KEY_URL) ?: return failure("Missing page URL.")
        val formatId = inputData.getString(KEY_FORMAT) ?: return failure("Missing format selection.")
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "Video" }
        val userAgent = inputData.getString(KEY_USER_AGENT).orEmpty()
        val referer = inputData.getString(KEY_REFERER).orEmpty()
        val cookieFile = inputData.getString(KEY_COOKIE_FILE).orEmpty()
        val staging = File(applicationContext.cacheDir, "yt-dlp/$id")
        var retryScheduled = false
        val parsedUrl = runCatching { android.net.Uri.parse(url) }.getOrNull()
        if (parsedUrl == null || parsedUrl.scheme !in setOf("http", "https") || parsedUrl.host.isNullOrBlank()) return failure("The selected media page has an invalid web address.")
        if (formatId.length > 256 || formatId.isBlank()) return failure("The selected video format is invalid.")
        return try {
            val connectivity = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (!online) {
                if (runAttemptCount == 0) AppDiagnostics.recordWarning(applicationContext, "Downloads", "Starting background transfer",
                    "Waiting for a working internet connection", contextDetails = "The worker is retryable; no URL or credentials are recorded.")
                setProgress(Data.Builder().putString("status_text", "Waiting for a working internet connection")
                    .putInt("progress", 0).putString(KEY_TITLE, title).build())
                if (runAttemptCount >= MAX_NETWORK_RETRIES) return failure("No working internet connection is available after several retries.")
                retryScheduled = true
                return Result.retry()
            }
            if (!staging.exists() && !staging.mkdirs()) return failure("Could not create a temporary download folder.")
            createNotificationChannel()
            setForeground(foregroundInfo(title, "Preparing download", 0, true))
            setProgress(Data.Builder().putString("status_text", "Reading video information")
                .putInt("progress", 0).putString(KEY_TITLE, title).build())
            val resultText = withContext(Dispatchers.IO) {
                YtDlpEngine.ensureStarted(applicationContext)
                val listener = YtDlpProgressReporter(this@YtDlpDownloadWorker, title, notificationId)
                Python.getInstance().getModule("gallery_ytdlp").callAttr(
                    "download", url, formatId, staging.absolutePath, userAgent, cookieFile, listener, referer
                ).toString()
            }
            val result = JSONObject(resultText)
            if (!result.optBoolean("ok")) {
                val message = result.optString("error", "yt-dlp could not download this video.")
                if (isRetryableNetworkError(message) && runAttemptCount < MAX_NETWORK_RETRIES) {
                    AppDiagnostics.recordWarning(applicationContext, "Downloads", "Downloading selected media",
                        "A temporary network failure will be retried", details = message)
                    setProgress(Data.Builder().putString("status_text", "Network error; retrying")
                        .putInt("progress", 0).putString(KEY_TITLE, title).build())
                    retryScheduled = true
                    return Result.retry()
                }
                return failure(message)
            }
            val downloadedSource = File(result.getString("path"))
            if (!downloadedSource.isFile || downloadedSource.length() <= 0L) return failure("yt-dlp did not produce a readable media file.")
            // Audio fetched separately by yt-dlp when the chosen format had no sound.
            val audioSource = result.optString("audio_path").takeIf { it.isNotBlank() }?.let { File(it) }
                ?.takeIf { it.isFile && it.length() > 0L }
            setProgress(Data.Builder().putString("status_text", "Checking video structure")
                .putInt("progress", 99).putString(KEY_TITLE, title).build())
            // Works from the bytes, not the file name, so a TS stream saved as ".mp4" is detected and repaired.
            val repair = withContext(Dispatchers.IO) {
                BrowserMediaRepair.prepareStaging(downloadedSource, audioSource, staging, "output")
            }
            val mediaWarning = repair.reason
            if (mediaWarning != null) AppDiagnostics.recordWarning(applicationContext, "Downloads",
                "Checking downloaded media", "The saved file may not seek or play correctly", mediaWarning,
                contextDetails = "workId=$id; container=${repair.container}; no media content or URL was recorded.")
            if (!repair.hasAudio && repair.hasVideo) AppDiagnostics.recordWarning(applicationContext, "Downloads",
                "Checking downloaded media", "No audio track was detected in this download",
                contextDetails = "workId=$id; no media content or URL was recorded.")
            val source = repair.file
            val sourceSize = source.length()
            setProgress(Data.Builder().putString("status_text", "Saving to Gallery").putInt("progress", 100).build())
            val mediaDirName = if (inputData.getString(KEY_KIND) == "Audio only") Environment.DIRECTORY_MUSIC
                else Environment.DIRECTORY_MOVIES
            val safeTitle = sanitizeFileName(result.optString("title", title)).ifBlank { "Video" }.take(90)
            // Name by what the bytes are: repaired output is MP4; an unrepaired MPEG-TS keeps its real .ts type.
            val extension = when {
                repair.repaired && mediaDirName == Environment.DIRECTORY_MUSIC -> "m4a"
                repair.repaired -> "mp4"
                repair.container == MediaContainer.MPEG_TS -> "ts"
                else -> source.extension.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "mp4"
            }
            val mime = when (extension.lowercase()) {
                "ts", "m2ts", "mts" -> "video/mp2t"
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
                .putString(KEY_THUMBNAIL, inputData.getString(KEY_THUMBNAIL))
                .putLong("output_size", sourceSize).putString("output_warning", mediaWarning.orEmpty()).build()
            if (cookieFile.isNotBlank()) File(cookieFile).delete()
            AppDiagnostics.recordInformation(applicationContext, "Downloads", "Saving downloaded media",
                "Download completed and was added to the media library", "bytes=$sourceSize; kind=${inputData.getString(KEY_KIND).orEmpty()}")
            persistSourceLink(mediaUri, filename)
            Result.success(completed)
        } catch (cancelled: CancellationException) {
            AppDiagnostics.recordInformation(applicationContext, "Downloads", "Download worker", "Transfer cancelled by user or system")
            throw cancelled
        } catch (error: Throwable) {
            Log.e(LOG_TAG, "Download worker failed for work $id", error)
            if (isRetryableNetworkError(error.message.orEmpty()) && runAttemptCount < MAX_NETWORK_RETRIES) {
                setProgress(Data.Builder().putString("status_text", "Network error; retrying")
                    .putInt("progress", 0).putString(KEY_TITLE, title).build())
                retryScheduled = true
                return Result.retry()
            }
            failure(error.message ?: "The download failed.")
        } finally {
            staging.deleteRecursively()
            if (!retryScheduled && cookieFile.isNotBlank()) File(cookieFile).delete()
        }
    }

    /** Keeps the page the download came from, so "View source" can open it later. */
    private suspend fun persistSourceLink(mediaUri: android.net.Uri?, filename: String) {
        val referer = inputData.getString(KEY_REFERER).orEmpty().trim()
        if (!referer.startsWith("https://") && !referer.startsWith("http://")) return
        runCatching {
            val key = mediaUri?.let(VideoSourceKeys::forUri) ?: VideoSourceKeys.forName(filename)
            GalleryDatabase.get(applicationContext).videoSourceDao()
                .upsert(VideoSourceEntity(key, referer.take(2048), "in-app browser", System.currentTimeMillis()))
        }.onFailure { error -> Log.w(LOG_TAG, "Could not record the source link", error) }
    }

    private fun failure(message: String): Result {
        inputData.getString(KEY_COOKIE_FILE)?.takeIf { it.isNotBlank() }?.let { File(it).delete() }
        if (message.isNotBlank()) Log.e(LOG_TAG, "Download failed: $message")
        AppDiagnostics.recordError(applicationContext, "Downloads", "yt-dlp background transfer", "Download failed: $message",
            contextDetails = "workId=$id; attempt=$runAttemptCount; selected kind=${inputData.getString(KEY_KIND).orEmpty()}; media address and cookies omitted.")
        val result = Data.Builder().putString(KEY_ERROR, message.take(800))
        listOf(KEY_URL, KEY_FORMAT, KEY_TITLE, KEY_USER_AGENT, KEY_REFERER, KEY_COOKIE_FILE, KEY_KIND, KEY_THUMBNAIL).forEach { key ->
            inputData.getString(key)?.let { result.putString(key, it) }
        }
        return Result.failure(result.build())
    }

    private fun isRetryableNetworkError(message: String): Boolean = RETRYABLE_NETWORK_ERROR.containsMatchIn(message)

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
        const val KEY_REFERER = "referer"
        const val KEY_COOKIE_FILE = "cookie_file"
        const val KEY_KIND = "kind"
        const val KEY_THUMBNAIL = "thumbnail_url"
        const val KEY_ERROR = "error_message"
        private const val MAX_NETWORK_RETRIES = 5
        private val RETRYABLE_NETWORK_ERROR = Regex(
            """(?i)(timed?\s*out|timeout|connection reset|connection refused|temporarily unavailable|network is unreachable|name or service not known|unable to resolve|temporary failure in name resolution|http error 5\d\d|server returned 5\d\d|429 too many requests)"""
        )
        private const val CHANNEL_ID = "gallery_video_downloads"
        private const val LOG_TAG = "GalleryYtDlp"
    }
}

class YtDlpProgressReporter(
    private val worker: YtDlpDownloadWorker,
    private val title: String,
    private val notificationId: Int
) {
    fun onProgress(downloaded: Long, total: Long, speed: Double, eta: Long, status: String) {
        val preferences = worker.applicationContext.getSharedPreferences("gallery_browser", Context.MODE_PRIVATE)
        val pauseKey = "yt_paused_${worker.id}"
        while (preferences.getBoolean(pauseKey, false)) {
            if (worker.isStopped) throw CancellationException("Download canceled")
            worker.setProgressAsync(Data.Builder().putString("status_text", "Paused")
                .putInt("progress", if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0)
                .putLong("downloaded", downloaded).putLong("total", total).putDouble("speed", 0.0)
                .putLong("eta", eta).putString(YtDlpDownloadWorker.KEY_TITLE, title).build())
            android.os.SystemClock.sleep(250L)
        }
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
