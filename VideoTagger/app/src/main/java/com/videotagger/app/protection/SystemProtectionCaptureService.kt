package com.videotagger.app.protection

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.videotagger.app.data.GalleryDatabase
import com.videotagger.app.smartProtectionCategories
import com.videotagger.app.smartProtectionCategoryThresholds
import com.videotagger.app.withLockedProtection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Screen-capture protection: samples the screen through MediaProjection, detects on a copy of each frame in which
 * our own overlay has been masked out, and draws censor regions over the screen. Frames are never saved.
 */
class SystemProtectionCaptureService : android.app.Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val analyzing = AtomicBoolean(false)
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var detector: SmartProtectionDetector? = null
    private var sampleCount = 0
    private var customImagePath = ""
    private var customImageBitmap: Bitmap? = null
    @Volatile private var paused = false
    private var censorView: CensorOverlayView? = null
    private val tracker = SmartProtectionTracker(maxAgeMs = TRACK_MAX_AGE_MS)
    @Volatile private var lastDetections = emptyList<SmartProtectionDetector.Detection>()
    // Overlay rectangles drawn during earlier updates. A frame can be captured before a redraw lands, so these are
    // masked as well as the current ones. Only touched inside analyze(), which is serialized by `analyzing`.
    private val recentOverlayRects = ArrayDeque<List<RectF>>()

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(NOTIFICATION_ID, notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(NOTIFICATION_ID, notification)
        try {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                updateNotification("Allow Gallery to display the censor overlay, then restart protection")
                stopSelf(); return
            }
            attachCensorOverlay()
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data).also { p ->
                p.registerCallback(object : MediaProjection.Callback() { override fun onStop() = stopSelf() }, null)
            }
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION") (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val scale = minOf(1f, CAPTURE_MAX_DIMENSION / maxOf(metrics.widthPixels, metrics.heightPixels))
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
        // Every image is acquired, even the ones skipped below: an unclosed image keeps its buffer, and with two
        // buffers the reader would stall the capture.
        val image = try { source.acquireLatestImage() } catch (_: IllegalStateException) { null } ?: return
        // No fixed interval: the next frame is analysed as soon as the previous analysis finishes, so the censor
        // trails the screen by one detection instead of by the interval plus the detection.
        if (paused || !analyzing.compareAndSet(false, true)) {
            image.close()
            return
        }
        scope.launch { analyze(image) }
    }

    private suspend fun analyze(image: Image) {
        var frame: Bitmap? = null
        var detectorFrame: Bitmap? = null
        try {
            val captured = imageToBitmap(image)
            frame = captured
            val db = GalleryDatabase.get(applicationContext)
            val savedPrefs = db.playerPreferencesDao().observe().first()
            val activeLock = db.smartProtectionLockDao().observe().first()?.takeIf { it.active }
            val prefs = savedPrefs?.withLockedProtection(activeLock)
            if (prefs?.smartProtectionEnabled != true) {
                lastDetections = emptyList(); tracker.clear(); recentOverlayRects.clear()
                runOnMain { censorView?.setCensors(emptyList(), "SOLID", Color.BLACK) }
                updateNotification("Capture active · enable Smart Protection in Settings")
                return
            }
            val style = prefs.smartProtectionCensorStyle
            val padding = paddingFraction(style, prefs.smartProtectionCustomImagePadding)

            // Mask what the overlay shows now and what it showed over the recent updates. The mask is applied to a
            // copy, so the untouched frame still feeds the censor patches.
            val drawnNow = lastDetections.map { overlayBounds(it, padding) }
            val masked = captured.copy(Bitmap.Config.ARGB_8888, true)
            detectorFrame = masked
            Canvas(masked).apply {
                val paint = Paint().apply { color = Color.GRAY; this.style = Paint.Style.FILL }
                val w = masked.width.toFloat(); val h = masked.height.toFloat()
                (recentOverlayRects.flatten() + drawnNow).forEach { r ->
                    drawRect((r.left - MASK_MARGIN).coerceAtLeast(0f) * w, (r.top - MASK_MARGIN).coerceAtLeast(0f) * h,
                        (r.right + MASK_MARGIN).coerceAtMost(1f) * w, (r.bottom + MASK_MARGIN).coerceAtMost(1f) * h, paint)
                }
            }

            val result = (detector ?: SmartProtectionDetector.shared(applicationContext).also { detector = it })
                .detect(masked, prefs.smartProtectionConfidence, prefs.smartProtectionCategories(), prefs.smartProtectionCategoryThresholds())
            val next = tracker.update(lastDetections, result.detections.take(MAX_OVERLAY_REGIONS), SystemClock.elapsedRealtime()) { d ->
                d.confidence >= (prefs.smartProtectionCategoryThresholds()[d.label] ?: prefs.smartProtectionConfidence)
            }
            recentOverlayRects.addLast(drawnNow)
            while (recentOverlayRects.size > MASK_HISTORY_UPDATES) recentOverlayRects.removeFirst()
            lastDetections = next

            val customPath = prefs.smartProtectionCustomImagePath
            var previousCustomImage: Bitmap? = null
            val nextCustomImage = if (style == "CUSTOM_IMAGE") {
                if (customPath != customImagePath) {
                    val decoded = decodeCustomImage(customPath)
                    previousCustomImage = customImageBitmap
                    customImagePath = customPath
                    customImageBitmap = decoded
                }
                customImageBitmap
            } else null
            val patches = createCensorPatches(captured, next, style, prefs.smartProtectionCensorIntensity)
            runOnMain {
                censorView?.setCensors(patches, style, prefs.smartProtectionCensorColor, nextCustomImage,
                    prefs.smartProtectionCustomImageScale, prefs.smartProtectionCustomImagePadding,
                    prefs.smartProtectionCustomImageOpacity)
                previousCustomImage?.takeIf { it !== nextCustomImage && !it.isRecycled }?.recycle()
            }
            sampleCount++
            updateNotification("Active · $sampleCount samples · ${result.elapsedMs} ms · ${next.size} censored regions")
        } catch (failure: Exception) {
            updateNotification("Frame analysis failed: ${failure.javaClass.simpleName}")
        } finally {
            detectorFrame?.recycle()
            frame?.recycle()
            image.close()
            analyzing.set(false)
        }
    }

    /** Copies an RGBA image into an upright bitmap, dropping the row padding the reader adds. */
    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val paddedWidth = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        if (paddedWidth == image.width) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        padded.recycle()
        return cropped
    }

    private fun attachCensorOverlay() {
        if (censorView != null) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = CensorOverlayView(this)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
        // NO_LIMITS lets the overlay cover the status and navigation bars, which the display capture includes.
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(view, params)
        censorView = view
    }

    private fun runOnMain(block: () -> Unit) { android.os.Handler(mainLooper).post(block) }

    private fun decodeCustomImage(path: String): Bitmap? {
        if (path.isBlank()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 1024) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        }.getOrNull()
    }

    private fun createCensorPatches(frame: Bitmap, detections: List<SmartProtectionDetector.Detection>, style: String,
        intensity: Int): List<CensorPatch> {
        if (style !in setOf("BLUR", "PIXELATE")) return detections.map { CensorPatch(it, null) }
        val factor = (intensity / 6).coerceIn(5, 28)
        return detections.map { d ->
            val left = (d.left * frame.width).toInt().coerceIn(0, frame.width - 1)
            val top = (d.top * frame.height).toInt().coerceIn(0, frame.height - 1)
            val right = (d.right * frame.width).toInt().coerceIn(left + 1, frame.width)
            val bottom = (d.bottom * frame.height).toInt().coerceIn(top + 1, frame.height)
            val crop = Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
            val small = Bitmap.createScaledBitmap(crop, (crop.width / factor).coerceAtLeast(1),
                (crop.height / factor).coerceAtLeast(1), false)
            if (crop !== frame) crop.recycle()
            val expanded = Bitmap.createScaledBitmap(small, right - left, bottom - top, style == "BLUR")
            small.recycle()
            CensorPatch(d, expanded)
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
        runCatching { censorView?.let { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) } }
        censorView = null; lastDetections = emptyList(); tracker.clear(); recentOverlayRects.clear()
        reader?.setOnImageAvailableListener(null, null); display?.release(); reader?.close(); projection?.stop()
        detector = null
        customImageBitmap?.takeIf { !it.isRecycled }?.recycle(); customImageBitmap = null; customImagePath = ""
        scope.cancel(); super.onDestroy()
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
        private const val CAPTURE_MAX_DIMENSION = 360f
        private const val MAX_OVERLAY_REGIONS = 32
        // Three earlier updates plus the current one cover the capture-to-draw latency at the detection rate.
        private const val MASK_HISTORY_UPDATES = 3
        private const val MASK_MARGIN = 0.01f
        // Tracks keep coasting for two seconds after their last match while masked, so a censored face is not
        // re-detected and re-censored in a loop. Time-based, so it does not shrink when checks run faster.
        private const val TRACK_MAX_AGE_MS = 2_000L
    }

    private class CensorOverlayView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        @Volatile private var censors = emptyList<CensorPatch>()
        @Volatile private var style = "SOLID"
        @Volatile private var color = Color.BLACK
        @Volatile private var customImage: Bitmap? = null
        @Volatile private var customScale = 100
        @Volatile private var customPadding = 0
        @Volatile private var customOpacity = 100
        fun setCensors(value: List<CensorPatch>, style: String, color: Int, customImage: Bitmap? = null,
            customScale: Int = 100, customPadding: Int = 0, customOpacity: Int = 100) {
            val old = censors; censors = value; this.style = style; this.color = color
            old.forEach { if (it.recyclePatch) it.patch?.takeIf { b -> !b.isRecycled }?.recycle() }
            this.customImage = customImage
            this.customScale = customScale.coerceIn(25, 300)
            this.customPadding = customPadding.coerceIn(0, 100)
            this.customOpacity = customOpacity.coerceIn(0, 100)
            postInvalidate()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.color = color
            val padding = paddingFraction(style, customPadding)
            censors.forEach { censor ->
                val normalized = overlayBounds(censor.detection, padding)
                val bounds = RectF(normalized.left * width, normalized.top * height,
                    normalized.right * width, normalized.bottom * height)
                val patch = censor.patch
                if (style in setOf("BLUR", "PIXELATE") && patch != null && !patch.isRecycled)
                    canvas.drawBitmap(patch, null, bounds, paint)
                else if (style == "CUSTOM_IMAGE" && customImage?.isRecycled == false) {
                    val image = customImage!!
                    val fit = minOf(bounds.width() / image.width, bounds.height() / image.height) * customScale / 100f
                    val drawWidth = image.width * fit
                    val drawHeight = image.height * fit
                    val imageBounds = RectF(bounds.centerX() - drawWidth / 2f, bounds.centerY() - drawHeight / 2f,
                        bounds.centerX() + drawWidth / 2f, bounds.centerY() + drawHeight / 2f)
                    paint.alpha = customOpacity * 255 / 100
                    canvas.drawBitmap(image, null, imageBounds, paint)
                    paint.alpha = 255
                } else canvas.drawRoundRect(bounds, 8f, 8f, paint)
            }
        }
    }

    private data class CensorPatch(val detection: SmartProtectionDetector.Detection, val patch: Bitmap?,
        val recyclePatch: Boolean = true)
}

/** Edge padding around a detection, as a fraction of its size. Shared by the overlay and the mask. */
internal fun paddingFraction(style: String, customPadding: Int): Float =
    if (style == "CUSTOM_IMAGE") customPadding.coerceIn(0, 100) / 100f else 0.02f

/** The area a censor covers for one detection, in normalised screen coordinates. */
internal fun overlayBounds(d: SmartProtectionDetector.Detection, paddingFraction: Float): RectF {
    val padX = (d.right - d.left) * paddingFraction
    val padY = (d.bottom - d.top) * paddingFraction
    return RectF((d.left - padX).coerceAtLeast(0f), (d.top - padY).coerceAtLeast(0f),
        (d.right + padX).coerceAtMost(1f), (d.bottom + padY).coerceAtMost(1f))
}
