package com.videotagger.app.protection

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Coordinate rules for the PuryFi capture path. Pure Kotlin, so the rules can be unit-tested on the JVM.
 *
 * Extension equivalents:
 * - [pixelBox] is the extension's `$0` conversion: normalised coordinate x source size, rounded up with Math.ceil.
 * - The extension feeds the whole source frame, stretched to 320 x 320. The app captures a TextureView, which in
 *   Fit can hold the video with bars around it. [cropRegion] removes the bars so the model sees only the video.
 *
 * App-only steps, with no extension equivalent:
 * - [regionToView] and [mapToVideoFrame] convert boxes between the captured view and the video frame.
 * - Zoom shows a crop of the video, so the model sees only the visible part. That limitation is not fixed here.
 */
internal object PuryFiGeometry {
    // Media3 AspectRatioFrameLayout resize modes (androidx.media3.ui.AspectRatioFrameLayout).
    const val RESIZE_FIT = 0
    const val RESIZE_FILL = 3
    const val RESIZE_ZOOM = 4

    /** Crops smaller than this on a side are not worth a separate bitmap; the full capture is used instead. */
    private const val MIN_CROP_PIXELS = 16

    /**
     * Pixel region (x, y, width, height) of the video inside a [width] x [height] capture, or null when the capture
     * already is the video. Fill stretches the video over the view and Zoom crops it, so neither has bars to remove.
     */
    fun cropRegion(width: Int, height: Int, videoAspect: Float, resizeMode: Int): IntArray? {
        if (width <= 0 || height <= 0 || videoAspect <= 0f) return null
        if (resizeMode == RESIZE_FILL || resizeMode == RESIZE_ZOOM) return null
        val (fractionX, fractionY) = fitFractions(videoAspect, width.toFloat() / height, fit = true)
        val cropWidth = (fractionX * width).roundToInt().coerceIn(1, width)
        val cropHeight = (fractionY * height).roundToInt().coerceIn(1, height)
        if (cropWidth == width && cropHeight == height) return null
        if (cropWidth < MIN_CROP_PIXELS || cropHeight < MIN_CROP_PIXELS) return null
        return intArrayOf((width - cropWidth) / 2, (height - cropHeight) / 2, cropWidth, cropHeight)
    }

    /** Re-expresses boxes found in [region] as normalised coordinates of the full [width] x [height] capture. */
    fun regionToView(detections: List<SmartProtectionDetector.Detection>, region: IntArray,
        width: Int, height: Int): List<SmartProtectionDetector.Detection> {
        val (x, y, w, h) = region
        return detections.map { d ->
            d.copy(
                left = (x + d.left * w) / width,
                top = (y + d.top * h) / height,
                right = (x + d.right * w) / width,
                bottom = (y + d.bottom * h) / height
            )
        }
    }

    /**
     * Maps boxes from view space onto the decoded video frame. Fit letterboxes the video inside the view and Zoom
     * crops it. Fill stretches it, so the boxes already match the video.
     */
    fun mapToVideoFrame(detections: List<SmartProtectionDetector.Detection>, videoAspect: Float, viewAspect: Float,
        resizeMode: Int): List<SmartProtectionDetector.Detection> {
        if (videoAspect <= 0f || viewAspect <= 0f || resizeMode == RESIZE_FILL) return detections
        val (fractionX, fractionY) = fitFractions(videoAspect, viewAspect, fit = resizeMode != RESIZE_ZOOM)
        val originX = (1f - fractionX) / 2f
        val originY = (1f - fractionY) / 2f
        return detections.mapNotNull { d ->
            val left = ((d.left - originX) / fractionX).coerceIn(0f, 1f)
            val right = ((d.right - originX) / fractionX).coerceIn(0f, 1f)
            val top = ((d.top - originY) / fractionY).coerceIn(0f, 1f)
            val bottom = ((d.bottom - originY) / fractionY).coerceIn(0f, 1f)
            if (right <= left || bottom <= top) null else d.copy(left = left, top = top, right = right, bottom = bottom)
        }
    }

    /**
     * Extension pixel conversion: each normalised coordinate times the source width or height, rounded up.
     * Computed in double precision, as the extension does in JavaScript.
     */
    fun pixelBox(left: Float, top: Float, right: Float, bottom: Float, width: Int, height: Int): IntArray = intArrayOf(
        ceil(left.toDouble() * width).toInt(),
        ceil(top.toDouble() * height).toInt(),
        ceil(right.toDouble() * width).toInt(),
        ceil(bottom.toDouble() * height).toInt()
    )

    /** Visible fractions of the view's width and height that the video occupies. */
    private fun fitFractions(videoAspect: Float, viewAspect: Float, fit: Boolean): Pair<Float, Float> {
        val ratio = videoAspect / viewAspect
        return if ((ratio > 1f) == fit) Pair(1f, 1f / ratio) else Pair(ratio, 1f)
    }
}
