package com.videotagger.app.protection

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.videotagger.app.data.GalleryDatabase
import com.videotagger.app.smartProtectionCategories
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/** User-started capture feasibility spike. Frames are sampled in memory and never saved. */
class SystemProtectionCaptureService : android.app.Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val analyzing = AtomicBoolean(false)
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var detector: SmartProtectionDetector? = null
    private var lastSampleMs = 0L
    private var sampleCount = 0
    @Volatile private var paused = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == ACTION_PAUSE) { paused = true; display?.setSurface(null); updateNotification("Paused · capture is not analyzing frames"); return START_NOT_STICKY }
        if (intent?.action == ACTION_RESUME) { paused = false; reader?.surface?.let { display?.setSurface(it) }; updateNotification("Capture resumed"); return START_NOT_STICKY }
        startCapture(intent)
        return START_NOT_STICKY
    }

    private fun startCapture(intent: Intent?) {
        if (projection != null) return
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        if (resultCode != Activity.RESULT_OK || data == null) { stopSelf(); return }
        createChannel()
        val notification = notification("Waiting for screen frames")
        if (Build.VERSION.SDK_INT >=  Q) startForeground(NOTIFICATION_ID, notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(NOTIFICATION_ID, notification)
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data).also { p ->
                p.registerCallback(object : MediaProjection.Callback() { override fun onStop() = stopSelf() }, null)
            }
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION") (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val scale = minOf(1f, 540f / maxOf(metrics.widthPixels, metrics.heightPixels))
            val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(1)
            val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(1)
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2).also { source ->
                source.setOnImageAvailableListener(::onImageAvailable, null)
                display = projection?.createVirtualDisplay("GalleryProtection", width, height, metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, source.surface, null, null)
            }
        } catch (failure: Exception) {
            updateNotification("Capture could not start: ${failure.javaClass.simpleName}")
            stopSelf()
        }
    }

    private fun onImageAvailable(source: ImageReader) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (paused || now - lastSampleMs < SAMPLE_INTERVAL_MS || !analyzing.compareAndSet(false, true)) return
        lastSampleMs = now
        val image = try { source.acquireLatestImage() } catch (_: Exception) { null } ?: run { analyzing.set(false); return }
        scope.launch {
            var bitmap: Bitmap? = null
            try {
                val plane = image.planes[0]; val buffer = plane.buffer
                val pixelStride = plane.pixelStride; val rowStride = plane.rowStride
                val paddedWidth = rowStride / pixelStride
                val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(buffer)
                bitmap = Bitmap.createBitmap(padded, 0, 0, image.width, image.height).also { if (it !== padded) padded.recycle() }
                val prefs = GalleryDatabase.get(applicationContext).playerPreferencesDao().observe().first()
                if (prefs?.smartProtectionEnabled == true) {
                    val result = (detector ?: SmartProtectionDetector.shared(applicationContext).also { detector = it })
                        .detect(bitmap!!, prefs.smartProtectionConfidence, prefs.smartProtectionCategories(), prefs.smartProtectionCategoryThresholds())
                    sampleCount++
                    val message = "Capture active · $sampleCount samples · ${result.elapsedMs} ms inference · ${result.detections.size} regions"
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(message))
                } else getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID,
                    notification("Capture active · enable Smart Protection in Settings"))
            } catch (failure: Exception) {
                updateNotification("Frame analysis failed: ${failure.javaClass.simpleName}")
            }
            finally { bitmap?.recycle(); image.close(); analyzing.set(false) }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "System-wide protection", NotificationManager.IMPORTANCE_LOW))
    }
    private fun notification(text: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("Gallery protection session")
        .setContentText(text).setOngoing(true)
        .addAction(0, if (paused) "Resume" else "Pause", PendingIntent.getService(this, 2,
            Intent(this, SystemProtectionCaptureService::class.java).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        .addAction(0, "Stop", PendingIntent.getService(this, 1,
            Intent(this, SystemProtectionCaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    override fun onDestroy() {
        reader?.setOnImageAvailableListener(null, null); display?.release(); reader?.close(); projection?.stop()
        detector = null; scope.cancel(); super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        const val ACTION_START = "com.videotagger.app.protection.START_CAPTURE"
        const val ACTION_STOP = "com.videotagger.app.protection.STOP_CAPTURE"
        const val ACTION_PAUSE = "com.videotagger.app.protection.PAUSE_CAPTURE"
        const val ACTION_RESUME = "com.videotagger.app.protection.RESUME_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        private const val CHANNEL_ID = "system_protection"
        private const val NOTIFICATION_ID = 7401
        private const val SAMPLE_INTERVAL_MS = 500L
        private const val Q = 29
    }
}
