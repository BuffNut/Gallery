package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import com.videotagger.app.diagnostics.AppDiagnostics
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import java.nio.ByteBuffer
import java.nio.ByteOrder

private val IDENTITY_MATRIX = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

/** Immutable CPU-side snapshot consumed by the Media3 render thread. */
internal data class SmartProtectionGpuFrame(
    val enabled: Boolean = false,
    val style: String = "SOLID",
    val intensity: Int = 100,
    val color: Int = android.graphics.Color.BLACK,
    val reverse: Boolean = false,
    val opacity: Int = 100,
    val customScale: Int = 100,
    val customPadding: Int = 0,
    val borderEnabled: Boolean = false,
    val borderColor: Int = -1,
    val borderPixels: Int = 4,
    val fitMode: Int = 0,
    val autoRotate: Boolean = true,
    val maskGeneration: Int = 0,
    val maskRgba: ByteArray = ByteArray(SmartProtectionGpuState.MASK_SIZE * SmartProtectionGpuState.MASK_SIZE * 4),
    val imageGeneration: Int = 0,
    val imageWidth: Int = 1,
    val imageHeight: Int = 1,
    val imageAspect: Float = 1f,
    val imageAvailable: Boolean = false,
    val imageRgba: ByteArray = byteArrayOf(0, 0, 0, 0)
)

/**
 * Shared state between the sampled-frame detector and Media3's GL thread. The decoded video frame
 * itself stays on the GPU; only a compact detection map and a user-selected image are uploaded.
 */
/** One detection result tagged with the playback position of the frame it was found in. */
/**
 * One detection result. Faces are drawn as boxes (and ellipses in accurate mode). Other categories keep their
 * per-pixel masks in a grid. [id] changes with each result so the GPU side uploads the grid only when it changes.
 */
internal class SmartProtectionMaskEntry(val positionMs: Long, val id: Int, val count: Int, val boxes: FloatArray,
    val info: FloatArray, val grid: ByteArray, val faces: List<SmartProtectionDetector.Detection> = emptyList(),
    val bodyGrid: ByteArray = grid, val frameWidth: Int = 1, val frameHeight: Int = 1, val accurate: Boolean = false)

/** Dense optical flow of one displayed frame against the frame before: dx, dy per pixel of a [w] x [h] grid. */
internal class SmartFlowFrame(val positionMs: Long, val w: Int, val h: Int, val field: FloatArray)

class SmartProtectionGpuState {
    private val inputRequests = java.util.concurrent.ConcurrentLinkedQueue<java.util.concurrent.CompletableFuture<Bitmap>>()

    /**
     * Asks the GL effect for the next input frame, before any censor is drawn on it. The detector reads this
     * instead of the TextureView, which shows the censored output.
     */
    fun requestInputFrame(): java.util.concurrent.CompletableFuture<Bitmap> {
        val future = java.util.concurrent.CompletableFuture<Bitmap>()
        inputRequests.add(future)
        return future
    }

    internal fun takeInputRequest(): java.util.concurrent.CompletableFuture<Bitmap>? = inputRequests.poll()

    /** Presentation time (ms) of the frame most recently drawn by the GPU effect; -1 until the first frame. */
    @Volatile var latestPresentationMs: Long = -1L
        private set

    fun notePresentation(ptsMs: Long) {
        latestPresentationMs = ptsMs
    }

    /** Increases on each seek or video change. Results captured under an older value are discarded. */
    private val interpolationSteps = 32f
    private var interpolationKey = Long.MIN_VALUE
    private var interpolated: SmartProtectionMaskEntry? = null
    private var scratchGrid: ByteArray? = null
    private var rebuilds = 0L
    private var rebuildNanos = 0L

    @Volatile var currentGeneration: Int = 0
        private set

    /** Wall-clock time after which the mask is cleared; Long.MAX_VALUE while results are arriving normally. */
    private var clearDeadlineMs = Long.MAX_VALUE

    @Synchronized fun bumpGeneration() {
        currentGeneration++
    }

    /** After an inference failure, keeps the last mask for [holdMs], then clears it until a new result arrives. */
    @Synchronized fun holdThenClear(holdMs: Long) {
        clearDeadlineMs = System.currentTimeMillis() + holdMs
    }

    @Volatile private var frame = SmartProtectionGpuFrame()
    private var maskGeneration = 0
    private var imageGeneration = 0
    private val timeline = kotlin.collections.ArrayDeque<SmartProtectionMaskEntry>()
    private var entryCounter = 0
    private val emptyMask = SmartProtectionMaskEntry(Long.MIN_VALUE, -1, 0, FloatArray(0), FloatArray(0),
        ByteArray(MASK_SIZE * MASK_SIZE * 4))

    @Synchronized fun setRenderSettings(enabled: Boolean, style: String, intensity: Int, color: Int,
        reverse: Boolean, opacity: Int, customScale: Int, customPadding: Int,
        borderEnabled: Boolean = false, borderColor: Int = -1, borderPixels: Int = 4,
        fitMode: String = "FIT", autoRotate: Boolean = true) {
        frame = frame.copy(enabled = enabled, style = style, intensity = intensity.coerceIn(1, 200),
            color = color, reverse = reverse, opacity = opacity.coerceIn(0, 100),
            customScale = customScale.coerceIn(50, 200), customPadding = customPadding.coerceIn(0, 40),
            borderEnabled = borderEnabled, borderColor = borderColor, borderPixels = borderPixels.coerceIn(1, 24),
            fitMode = when (fitMode) { "FILL" -> 1; "STRETCH" -> 2; else -> 0 }, autoRotate = autoRotate)
    }

    /**
     * [positionMs] is the playback position of the analysed frame. Untimed calls (no position) clear the
     * timeline, which is how seeks, restarts and errors remove the protection.
     */
    @Synchronized fun setDetections(detections: List<SmartProtectionDetector.Detection>, accurate: Boolean,
        frameWidth: Int = 1, frameHeight: Int = 1, positionMs: Long = Long.MIN_VALUE) {
        clearDeadlineMs = Long.MAX_VALUE
        if (positionMs == Long.MIN_VALUE) {
            timeline.clear()
            return
        }
        // Faces share the mask grid with body parts. The body grid is kept apart so interpolated frames can repaint faces.
        val faces = detections.filter { it.label.startsWith("face") }.take(MAX_REGIONS).map { padBox(it, SmartProtectionTuning.facePaddingFraction) }
        val others = detections.filter { !it.label.startsWith("face") }.take(MAX_REGIONS).map { padBox(it, SmartProtectionTuning.bodyPaddingFraction) }
        val bodyGrid = paintGrid(ByteArray(MASK_SIZE * MASK_SIZE * 4), others, accurate, frameWidth, frameHeight)
        val grid = paintGrid(bodyGrid.copyOf(), faces, accurate, frameWidth, frameHeight)
        entryCounter++
        val boxFaces = boxedFaces(faces, accurate)
        val faceBoxes = FloatArray(boxFaces.size * 4)
        val faceInfo = FloatArray(boxFaces.size * 4)
        boxFaces.forEachIndexed { index, face ->
            // The shader consumes texture-space coordinates with origin at bottom-left.
            val boxOffset = index * 4
            faceBoxes[boxOffset] = face.left
            faceBoxes[boxOffset + 1] = 1f - face.bottom
            faceBoxes[boxOffset + 2] = face.right
            faceBoxes[boxOffset + 3] = 1f - face.top
            faceInfo[boxOffset] = 1f // Face regions use an ellipse, matching the face censor mask.
            faceInfo[boxOffset + 1] = (((face.right - face.left).coerceAtLeast(0.001f) * frameWidth) /
                ((face.bottom - face.top).coerceAtLeast(0.001f) * frameHeight)).coerceIn(0.1f, 10f)
        }
        timeline.addLast(SmartProtectionMaskEntry(positionMs, entryCounter, boxFaces.size, faceBoxes, faceInfo, grid,
            faces = faces, bodyGrid = bodyGrid, frameWidth = frameWidth, frameHeight = frameHeight, accurate = accurate))
        while (timeline.size > MAX_TIMELINE) timeline.removeFirst()
    }

    /**
     * Faces that get an ellipse box. In accurate mode a face with a contour mask is drawn only as its
     * segmentation, so it gets no box; faces without a contour keep the box as a fallback.
     */
    private fun boxedFaces(faces: List<SmartProtectionDetector.Detection>, accurate: Boolean) =
        if (accurate) faces.filter { it.mask == null } else faces

    /** Paints per-pixel masks for non-face categories into a MASK_SIZE grid (rows bottom-up). */
    private fun paintGrid(pixels: ByteArray, detections: List<SmartProtectionDetector.Detection>, accurate: Boolean,
        frameWidth: Int, frameHeight: Int): ByteArray {
        val size = MASK_SIZE
        detections.take(MAX_REGIONS).forEach { detection ->
            val left = (detection.left.coerceIn(0f, 1f) * size).toInt().coerceIn(0, size - 1)
            val right = (detection.right.coerceIn(0f, 1f) * size).toInt().coerceIn(left + 1, size)
            val top = (detection.top.coerceIn(0f, 1f) * size).toInt().coerceIn(0, size - 1)
            val bottom = (detection.bottom.coerceIn(0f, 1f) * size).toInt().coerceIn(top + 1, size)
            val aspect = (((detection.right - detection.left).coerceAtLeast(0.001f) * frameWidth) /
                ((detection.bottom - detection.top).coerceAtLeast(0.001f) * frameHeight)).coerceIn(0.1f, 10f)
            val mask = detection.mask?.takeIf { accurate && it.width > 0 && it.height > 0 && it.alpha.size == it.width * it.height }
            for (y in top until bottom) for (x in left until right) {
                val localX = ((x + 0.5f - left) / (right - left)).coerceIn(0f, 1f)
                val localY = ((y + 0.5f - top) / (bottom - top)).coerceIn(0f, 1f)
                val alpha = if (mask == null) 255 else {
                    val mx = (localX * mask.width).toInt().coerceIn(0, mask.width - 1)
                    val my = (localY * mask.height).toInt().coerceIn(0, mask.height - 1)
                    mask.alpha[my * mask.width + mx].toInt() and 0xff
                }
                // GL texture row zero is the bottom row; detector coordinates start at the top.
                val index = ((size - 1 - y) * size + x) * 4
                val existingAlpha = pixels[index].toInt() and 0xff
                if (alpha >= existingAlpha) {
                    pixels[index] = alpha.toByte()
                    pixels[index + 1] = (localX * 255f).toInt().toByte()
                    pixels[index + 2] = (localY * 255f).toInt().toByte()
                    pixels[index + 3] = ((aspect / 10f) * 255f).toInt().toByte()
                }
            }
        }
        return pixels
    }

    /**
     * Returns the newest detection that was made at or before the frame's presentation time. A detection
     * made from a frame up to [LOOKAHEAD_MS] ahead is accepted when nothing older exists. Frames with no
     * matching detection get no boxes.
     */
    @Synchronized internal fun rebuildSummary(): String =
        "mask_rebuilds=$rebuilds; mask_rebuild_ms_total=${rebuildNanos / 1_000_000L}"

    @Synchronized internal fun timelineSummary(): String =
        if (timeline.isEmpty()) "timeline=empty"
        else "timeline_entries=${timeline.size}; first_pos_ms=${timeline.first().positionMs}; last_pos_ms=${timeline.last().positionMs}"

    private val flowFrames = ArrayDeque<SmartFlowFrame>()
    private var predictionCounter = 0

    /** Keeps the flow of recent displayed frames, so face boxes can follow the motion after the newest sample. */
    @Synchronized internal fun addFlowFrame(frame: SmartFlowFrame) {
        flowFrames.addLast(frame)
        while (flowFrames.size > MAX_FLOW_FRAMES) flowFrames.removeFirst()
    }

    /** Moves [faces] by the flow of the frames shown after [fromMs] up to [toMs]. Null if no frame covers the gap. */
    private fun flowReplay(faces: List<SmartProtectionDetector.Detection>, fromMs: Long, toMs: Long): List<SmartProtectionDetector.Detection>? {
        var moved = faces
        var used = false
        for (frame in flowFrames) {
            if (frame.positionMs <= fromMs || frame.positionMs > toMs) continue
            used = true
            moved = moved.map { moveByFlow(it, frame) }
        }
        return if (used) moved else null
    }

    private fun moveByFlow(d: SmartProtectionDetector.Detection, frame: SmartFlowFrame): SmartProtectionDetector.Detection {
        val x0 = (d.left * frame.w).toInt().coerceIn(0, frame.w - 1)
        val x1 = (d.right * frame.w).toInt().coerceIn(x0, frame.w - 1)
        val y0 = (d.top * frame.h).toInt().coerceIn(0, frame.h - 1)
        val y1 = (d.bottom * frame.h).toInt().coerceIn(y0, frame.h - 1)
        var sumX = 0f
        var sumY = 0f
        var count = 0
        for (y in y0..y1) for (x in x0..x1) {
            val index = (y * frame.w + x) * 2
            sumX += frame.field[index]
            sumY += frame.field[index + 1]
            count++
        }
        if (count == 0) return d
        val dx = sumX / count / frame.w
        val dy = sumY / count / frame.h
        val width = d.right - d.left
        val height = d.bottom - d.top
        val left = (d.left + dx).coerceIn(0f, 1f - width)
        val top = (d.top + dy).coerceIn(0f, 1f - height)
        return d.copy(left = left, top = top, right = left + width, bottom = top + height)
    }

    private fun nextPredictionId(): Int = -(2 + (predictionCounter++ and 0xFFFFF))

    /**
     * The body mask of [a], moved to [toMs] by the motion measured since [a]. A coarse grid of points follows the flow of
     * each displayed frame. Each mask cell is then taken from where the motion says its content came from.
     */
    private fun warpBodyGrid(a: SmartProtectionMaskEntry, toMs: Long): ByteArray {
        val frames = flowFrames.filter { it.positionMs > a.positionMs && it.positionMs <= toMs }
        if (frames.isEmpty()) return a.bodyGrid
        val n = WARP_GRID
        val shiftX = FloatArray(n * n)
        val shiftY = FloatArray(n * n)
        for (frame in frames) {
            for (j in 0 until n) for (i in 0 until n) {
                val k = j * n + i
                val u = ((i + 0.5f) / n + shiftX[k]).coerceIn(0f, 1f)
                val v = ((j + 0.5f) / n + shiftY[k]).coerceIn(0f, 1f)
                val fx = (u * frame.w).toInt().coerceIn(0, frame.w - 1)
                val fy = (v * frame.h).toInt().coerceIn(0, frame.h - 1)
                val index = (fy * frame.w + fx) * 2
                shiftX[k] += frame.field[index] / frame.w
                shiftY[k] += frame.field[index + 1] / frame.h
            }
        }
        val size = SmartProtectionGpuState.MASK_SIZE
        val out = ByteArray(a.bodyGrid.size)
        for (row in 0 until size) {
            // Texture rows start at the bottom; detector rows start at the top (see paintGrid).
            val y = size - 1 - row
            for (x in 0 until size) {
                val u = (x + 0.5f) / size
                val v = (y + 0.5f) / size
                val gx = (u * n - 0.5f).coerceIn(0f, n - 1f)
                val gy = (v * n - 0.5f).coerceIn(0f, n - 1f)
                val x0 = gx.toInt()
                val y0 = gy.toInt()
                val x1 = minOf(x0 + 1, n - 1)
                val y1 = minOf(y0 + 1, n - 1)
                val tx = gx - x0
                val ty = gy - y0
                val k00 = y0 * n + x0
                val k10 = y0 * n + x1
                val k01 = y1 * n + x0
                val k11 = y1 * n + x1
                val moveX = (shiftX[k00] * (1 - tx) + shiftX[k10] * tx) * (1 - ty) +
                    (shiftX[k01] * (1 - tx) + shiftX[k11] * tx) * ty
                val moveY = (shiftY[k00] * (1 - tx) + shiftY[k10] * tx) * (1 - ty) +
                    (shiftY[k01] * (1 - tx) + shiftY[k11] * tx) * ty
                // This cell's content came from one motion step back.
                val sx = ((u - moveX) * size).toInt().coerceIn(0, size - 1)
                val sy = ((v - moveY) * size).toInt().coerceIn(0, size - 1)
                System.arraycopy(a.bodyGrid, ((size - 1 - sy) * size + sx) * 4, out, (row * size + x) * 4, 4)
            }
        }
        return out
    }

    private fun measuredSample(last: SmartProtectionMaskEntry, faces: List<SmartProtectionDetector.Detection>,
        atMs: Long): SmartProtectionMaskEntry = SmartProtectionMaskEntry(atMs, nextPredictionId(), 0, FloatArray(0),
        FloatArray(0), last.grid, faces = faces, bodyGrid = last.bodyGrid, frameWidth = last.frameWidth,
        frameHeight = last.frameHeight, accurate = last.accurate)

    @Synchronized internal fun maskFor(presentationTimeUs: Long): SmartProtectionMaskEntry {
        if (System.currentTimeMillis() >= clearDeadlineMs) return emptyMask
        val ptsMs = presentationTimeUs / 1000L
        for (i in timeline.indices.reversed()) {
            if (timeline[i].positionMs <= ptsMs) {
                val previous = timeline[i]
                // Between two samples, face boxes move linearly toward the next sample. After the newest sample,
                // the boxes keep moving on their last velocity for up to EXTRAPOLATE_MAX_MS, then hold.
                val next = timeline.getOrNull(i + 1)
                if (next == null) {
                    val prior = timeline.getOrNull(i - 1) ?: return previous
                    // Follow the measured motion up to EXTRAPOLATE_MAX_MS; without flow, use the velocity guess.
                    val target = minOf(ptsMs, previous.positionMs + EXTRAPOLATE_MAX_MS)
                    val measured = flowReplay(previous.faces, previous.positionMs, target)
                    if (measured != null) return interpolateBetween(previous, measuredSample(previous, measured, target), ptsMs)
                    return interpolateBetween(previous, predictAfter(prior, previous), ptsMs)
                }
                return interpolateBetween(previous, next, ptsMs)
            }
        }
        for (entry in timeline) {
            if (entry.positionMs <= ptsMs + LOOKAHEAD_MS) return entry
        }
        return emptyMask
    }

    /**
     * A virtual next sample for the newest one: each face of [last] moved along its velocity measured from [prior],
     * [EXTRAPOLATE_MAX_MS] ahead. Faces with no match in [prior] are kept where they are. Its negative id keeps the
     * interpolation cache apart from real samples.
     */
    private fun predictAfter(prior: SmartProtectionMaskEntry, last: SmartProtectionMaskEntry): SmartProtectionMaskEntry {
        val span = (last.positionMs - prior.positionMs).toFloat()
        val ahead = EXTRAPOLATE_MAX_MS.toFloat()
        val used = BooleanArray(prior.faces.size)
        val predicted = last.faces.map { face ->
            var best = -1
            var bestIou = 0.1f
            for (j in prior.faces.indices) {
                if (used[j]) continue
                val iou = detectionIou(face, prior.faces[j])
                if (iou >= bestIou) { bestIou = iou; best = j }
            }
            if (best < 0 || span <= 0f) face else {
                used[best] = true
                val old = prior.faces[best]
                val vx = ((face.left + face.right) - (old.left + old.right)) / 2f / span
                val vy = ((face.top + face.bottom) - (old.top + old.bottom)) / 2f / span
                val width = face.right - face.left
                val height = face.bottom - face.top
                val left = (face.left + vx * ahead).coerceIn(0f, 1f - width)
                val top = (face.top + vy * ahead).coerceIn(0f, 1f - height)
                face.copy(left = left, top = top, right = left + width, bottom = top + height)
            }
        }
        return SmartProtectionMaskEntry(last.positionMs + EXTRAPOLATE_MAX_MS, nextPredictionId(), 0, FloatArray(0),
            FloatArray(0), last.grid, faces = predicted, bodyGrid = last.bodyGrid, frameWidth = last.frameWidth,
            frameHeight = last.frameHeight, accurate = last.accurate)
    }

    /**
     * Moves each face box of [a] toward its best IoU match in [b] by the frame's position between the two samples.
     * Faces with no match in [b] are held at their [a] position. Body-part grids cannot be blended cheaply, so
     * they stay on [a]'s grid for the whole interval.
     */
    private fun interpolateBetween(a: SmartProtectionMaskEntry, b: SmartProtectionMaskEntry,
        ptsMs: Long): SmartProtectionMaskEntry {
        val span = b.positionMs - a.positionMs
        if (span <= 0L || a.faces.isEmpty() || b.faces.isEmpty()) return a
        val t = ((ptsMs - a.positionMs).toFloat() / span).coerceIn(0f, 1f)
        // Interpolated masks only change every 1/interpolationSteps of a sample interval; reuse the last one.
        val step = Math.round(t * interpolationSteps)
        val key = ((a.id.toLong() * 100_000L + b.id) * 64L) + step
        interpolated?.let { if (key == interpolationKey) return it }
        val used = BooleanArray(b.faces.size)
        val moved = a.faces.map { face ->
            var best = -1
            var bestIou = 0.1f
            for (j in b.faces.indices) {
                if (used[j]) continue
                val iou = detectionIou(face, b.faces[j])
                if (iou >= bestIou) { bestIou = iou; best = j }
            }
            if (best < 0) face else {
                used[best] = true
                val other = b.faces[best]
                face.copy(
                    left = face.left + (other.left - face.left) * t,
                    top = face.top + (other.top - face.top) * t,
                    right = face.right + (other.right - face.right) * t,
                    bottom = face.bottom + (other.bottom - face.bottom) * t
                )
            }
        }
        val size = SmartProtectionGpuState.MASK_SIZE * SmartProtectionGpuState.MASK_SIZE * 4
        val grid = scratchGrid?.takeIf { it.size == size } ?: ByteArray(size).also { scratchGrid = it }
        val started = System.nanoTime()
        System.arraycopy(warpBodyGrid(a, minOf(ptsMs, a.positionMs + EXTRAPOLATE_MAX_MS)), 0, grid, 0, size)
        paintGrid(grid, moved, a.accurate, a.frameWidth, a.frameHeight)
        rebuildNanos += System.nanoTime() - started
        rebuilds++
        val boxFaces = boxedFaces(moved, a.accurate)
        val faceBoxes = FloatArray(boxFaces.size * 4)
        val faceInfo = FloatArray(boxFaces.size * 4)
        boxFaces.forEachIndexed { index, face ->
            val offset = index * 4
            faceBoxes[offset] = face.left
            faceBoxes[offset + 1] = 1f - face.bottom
            faceBoxes[offset + 2] = face.right
            faceBoxes[offset + 3] = 1f - face.top
            faceInfo[offset] = 1f
            faceInfo[offset + 1] = (((face.right - face.left).coerceAtLeast(0.001f) * a.frameWidth) /
                ((face.bottom - face.top).coerceAtLeast(0.001f) * a.frameHeight)).coerceIn(0.1f, 10f)
        }
        val entry = SmartProtectionMaskEntry(a.positionMs, a.id, boxFaces.size, faceBoxes, faceInfo, grid, faces = moved,
            bodyGrid = a.bodyGrid, frameWidth = a.frameWidth, frameHeight = a.frameHeight, accurate = a.accurate)
        interpolated = entry
        interpolationKey = key
        return entry
    }

    /** Widens a box by [padding] (a fraction of its size) on each side, clamped to the frame. */
    private fun padBox(detection: SmartProtectionDetector.Detection, padding: Float): SmartProtectionDetector.Detection {
        val marginX = (detection.right - detection.left) * padding
        val marginY = (detection.bottom - detection.top) * padding
        return detection.copy(
            left = (detection.left - marginX).coerceIn(0f, 1f),
            top = (detection.top - marginY).coerceIn(0f, 1f),
            right = (detection.right + marginX).coerceIn(0f, 1f),
            bottom = (detection.bottom + marginY).coerceIn(0f, 1f)
        )
    }

    private fun detectionIou(a: SmartProtectionDetector.Detection, b: SmartProtectionDetector.Detection): Float {
        val inter = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0f) *
            (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0f)
        val union = (a.right - a.left) * (a.bottom - a.top) + (b.right - b.left) * (b.bottom - b.top) - inter
        return if (union <= 0f) 0f else inter / union
    }

    private fun boxIou(a: FloatArray, ai: Int, b: FloatArray, bi: Int): Float {
        val interW = (minOf(a[ai * 4 + 2], b[bi * 4 + 2]) - maxOf(a[ai * 4], b[bi * 4])).coerceAtLeast(0f)
        val interH = (minOf(a[ai * 4 + 3], b[bi * 4 + 3]) - maxOf(a[ai * 4 + 1], b[bi * 4 + 1])).coerceAtLeast(0f)
        val inter = interW * interH
        val areaA = (a[ai * 4 + 2] - a[ai * 4]) * (a[ai * 4 + 3] - a[ai * 4 + 1])
        val areaB = (b[bi * 4 + 2] - b[bi * 4]) * (b[bi * 4 + 3] - b[bi * 4 + 1])
        val union = areaA + areaB - inter
        return if (union <= 0f) 0f else inter / union
    }

    @Synchronized fun setCustomImage(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) {
            imageGeneration++
            frame = frame.copy(imageGeneration = imageGeneration, imageWidth = 1, imageHeight = 1, imageAspect = 1f,
                imageAvailable = false, imageRgba = byteArrayOf(0, 0, 0, 0))
            return
        }
        val scale = minOf(1f, MAX_IMAGE_DIMENSION / bitmap.width.toFloat(), MAX_IMAGE_DIMENSION / bitmap.height.toFloat())
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (width == bitmap.width && height == bitmap.height) bitmap
            else Bitmap.createScaledBitmap(bitmap, width, height, true)
        val argb = IntArray(width * height)
        scaled.getPixels(argb, 0, width, 0, 0, width, height)
        if (scaled !== bitmap) scaled.recycle()
        val rgba = ByteArray(argb.size * 4)
        // Reverse rows to match OpenGL's texture origin and preserve transparent PNG pixels.
        for (y in 0 until height) for (x in 0 until width) {
            val color = argb[y * width + x]
            val index = ((height - 1 - y) * width + x) * 4
            rgba[index] = (color ushr 16).toByte()
            rgba[index + 1] = (color ushr 8).toByte()
            rgba[index + 2] = color.toByte()
            rgba[index + 3] = (color ushr 24).toByte()
        }
        imageGeneration++
        frame = frame.copy(imageGeneration = imageGeneration, imageWidth = width, imageHeight = height,
            imageAspect = width.toFloat() / height, imageAvailable = true, imageRgba = rgba)
    }

    internal fun snapshot(): SmartProtectionGpuFrame = frame

    companion object {
        const val MASK_SIZE = 256
        private const val MAX_REGIONS = 40

        /** Extra room on each side of a face box, as a fraction of the face's width and height. */
        private const val MAX_TIMELINE = 8
        /** Displayed frames of flow kept for replay: about 1.5 s at 30 fps. */
        private const val MAX_FLOW_FRAMES = 48
        private const val LOOKAHEAD_MS = 100L
        /** How far past the newest sample the face boxes may keep moving on their velocity before holding. */
        private const val EXTRAPOLATE_MAX_MS = 350L
        /** Coarse grid of points that follow the motion of the body mask, per side. */
        private const val WARP_GRID = 32
        private const val MAX_IMAGE_DIMENSION = 1024
    }
}

@UnstableApi
@OptIn(UnstableApi::class)
class SmartProtectionGpuEffect(private val state: SmartProtectionGpuState) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        try { SmartProtectionGpuProgram(context, state, useHdr) }
        catch (failure: Exception) { throw VideoFrameProcessingException(failure) }
}

@UnstableApi
@OptIn(UnstableApi::class)
private class SmartProtectionGpuProgram(
    context: Context,
    private val state: SmartProtectionGpuState,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 3) {
    private val appContext = context.applicationContext
    private val program = GlProgram(context, "smart_protection/shaders/censor_vertex.glsl",
        "smart_protection/shaders/censor_fragment.glsl")
    private var framesDrawn = 0L
    private val missingUniforms = LinkedHashSet<String>()
    private val vertices = floatArrayOf(-1f, -1f, 0f, 1f, -1f, 1f, 0f, 1f,
        1f, -1f, 0f, 1f, 1f, 1f, 0f, 1f)
    private val textureIds = IntArray(2)
    private var textureWidth = 1
    private var textureHeight = 1
    private var uploadedImageGeneration = -1
    private var uploadedEntry: SmartProtectionMaskEntry? = null
    private var configured = false

    private val flowEstimator = SmartFaceFlow()
    private var flowDisabled = false
    private var previousGray: ByteArray? = null

    /** Grey copy of the input frame, [FLOW_WIDTH] px wide, upright, one byte per pixel. */
    private fun readGray(inputTexId: Int): ByteArray {
        val width = FLOW_WIDTH
        val height = kotlin.math.round(FLOW_WIDTH * textureHeight.toFloat() / textureWidth).toInt().coerceAtLeast(1)
        val previousFramebuffer = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, it, 0) }[0]
        val previousViewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
        val framebuffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]
        val target = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, target)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "flow framebuffer incomplete" }
            GLES20.glViewport(0, 0, width, height)
            readbackProgram().use()
            readbackProgram().setSamplerTexIdUniform("uSource", inputTexId, 0)
            readbackProgram().bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            val raw = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, raw)
            raw.rewind()
            val bytes = ByteArray(width * height * 4)
            raw.get(bytes)
            val gray = ByteArray(width * height)
            for (row in 0 until height) {
                // GL rows start at the bottom; row 0 of the grey copy is the top of the frame.
                val source = (height - 1 - row) * width
                for (x in 0 until width) gray[row * width + x] = bytes[(source + x) * 4]
            }
            return gray
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer)
            GLES20.glViewport(previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3])
            GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
            GLES20.glDeleteTextures(1, intArrayOf(target), 0)
        }
    }

    /** Computes this frame's flow against the previous one. Any failure turns motion tracking off for the run. */
    private fun updateFlow(inputTexId: Int, presentationTimeUs: Long) {
        if (flowDisabled) return
        try {
            val gray = readGray(inputTexId)
            val before = previousGray
            previousGray = gray
            if (before == null) return
            val height = gray.size / FLOW_WIDTH
            val field = flowEstimator.estimate(before, gray, FLOW_WIDTH, height)
            state.addFlowFrame(SmartFlowFrame(presentationTimeUs / 1000L, FLOW_WIDTH, height, field))
        } catch (failure: Throwable) {
            flowDisabled = true
            previousGray = null
            AppDiagnostics.recordWarning(appContext, "Smart Protection", "Motion tracking",
                "Frame motion tracking is off for this run; boxes fall back to velocity",
                failure.message ?: failure.javaClass.simpleName)
        }
    }

    /** Created on the GL thread the first time a readback is requested; null until then. */
    private var readbackProgramOrNull: GlProgram? = null

    private fun readbackProgram(): GlProgram = readbackProgramOrNull ?: GlProgram(READBACK_VERTEX_GLSL, READBACK_FRAGMENT_GLSL)
        .also {
            it.setBufferAttribute("aReadbackPosition", vertices, 4)
            readbackProgramOrNull = it
        }

    init {
        GLES20.glGenTextures(2, textureIds, 0)
        textureIds.forEach { texture ->
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4))
        }
        GlUtil.checkGlError()
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        textureWidth = inputWidth.coerceAtLeast(1)
        textureHeight = inputHeight.coerceAtLeast(1)
        if (!configured) {
            program.setBufferAttribute("aFramePosition", vertices, 4)
            configured = true
        }
        return Size(inputWidth, inputHeight)
    }

    /** Program currently bound by Media3 (program.use() ran first). */
    private fun currentGlProgramId(): Int {
        val id = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, id, 0)
        return id[0]
    }

    /** Skips a uniform the compiled shader does not have (optimised out or not an element). */
    private fun setVec4Direct(programId: Int, name: String, value: FloatArray) {
        val location = GLES20.glGetUniformLocation(programId, name)
        if (location >= 0) GLES20.glUniform4fv(location, 1, value, 0) else missingUniforms += name.substringBefore('[')
    }

    /**
     * Diagnostics for black output. Records the first frames and then every 300th: GL errors,
     * the centre pixel of the framebuffer that was drawn into, and uniforms the shader lacks.
     */
    private fun reportFrame(inputTexId: Int, enabled: Boolean, style: String, boxCount: Int) {
        framesDrawn++
        if (framesDrawn > 5 && framesDrawn % 300 != 0L) return
        val errors = generateSequence { GLES20.glGetError() }.takeWhile { it != GLES20.GL_NO_ERROR }
            .map { "0x%04x".format(it) }.toList()
        val pixel = ByteBuffer.allocateDirect(4)
        GLES20.glReadPixels(textureWidth / 2, textureHeight / 2, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
        val centre = (0 until 4).joinToString(",") { (pixel.get(it).toInt() and 0xff).toString() }
        // Input frame the effect received, read through a temporary framebuffer (then the previous binding is restored).
        val previousFramebuffer = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, it, 0) }[0]
        val inputFramebuffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, inputFramebuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, inputTexId, 0)
        val inputStatus = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        val inputPixel = ByteBuffer.allocateDirect(4)
        if (inputStatus == GLES20.GL_FRAMEBUFFER_COMPLETE) {
            GLES20.glReadPixels(textureWidth / 2, textureHeight / 2, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, inputPixel)
        }
        val inputCentre = (0 until 4).joinToString(",") { (inputPixel.get(it).toInt() and 0xff).toString() }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer)
        GLES20.glDeleteFramebuffers(1, intArrayOf(inputFramebuffer), 0)
        val inputErrors = generateSequence { GLES20.glGetError() }.takeWhile { it != GLES20.GL_NO_ERROR }
            .map { "0x%04x".format(it) }.toList()
        // Draw state: the vertex shader places every vertex at uTransformationMatrix * aFramePosition.
        val glProgramId = currentGlProgramId()
        val matrix = FloatArray(16)
        GLES20.glGetUniformfv(glProgramId, GLES20.glGetUniformLocation(glProgramId, "uTransformationMatrix"), matrix, 0)
        val positionLocation = GLES20.glGetAttribLocation(glProgramId, "aFramePosition")
        val positionEnabled = IntArray(1).also { GLES20.glGetVertexAttribiv(positionLocation, GLES20.GL_VERTEX_ATTRIB_ARRAY_ENABLED, it, 0) }[0]
        val viewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
        val colorMask = BooleanArray(4).also { GLES20.glGetBooleanv(GLES20.GL_COLOR_WRITEMASK, it, 0) }
        val drawState = "program=$glProgramId; matrix_diag=${matrix[0]},${matrix[5]},${matrix[10]},${matrix[15]}; " +
            "position_loc=$positionLocation; position_enabled=$positionEnabled; viewport=${viewport.joinToString("x")}; " +
            "blend=${GLES20.glIsEnabled(GLES20.GL_BLEND)}; scissor=${GLES20.glIsEnabled(GLES20.GL_SCISSOR_TEST)}; " +
            "colour_mask=${colorMask.joinToString(",")}"
        AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU censor frame",
            "GPU censor frame sample",
            "frame=$framesDrawn; input_tex=$inputTexId; size=${textureWidth}x${textureHeight}; enabled=$enabled; " +
                "style=$style; boxes=$boxCount; centre_rgba=$centre; gl_errors=${errors.ifEmpty { listOf("none") }.joinToString(",")}; " +
                "input_status=0x${inputStatus.toString(16)}; input_centre_rgba=$inputCentre; input_gl_errors=${inputErrors.ifEmpty { listOf("none") }.joinToString(",")}; " +
                "previous_fbo=$previousFramebuffer; $drawState; " +
                "missing_uniforms=${missingUniforms.joinToString(",").ifEmpty { "none" }}")
    }

    private var lastEntryLogMs = 0L
    private var firstFrameLogged = false
    private var timingLogs = 0
    private var lastTimingLogMs = 0L

    /**
     * Diagnostics for detections on screen. Logs, at most every 2 s, the frames drawn with a detection entry:
     * the frame time, the entry's time, its box count and how many mask cells it paints.
     */
    private fun reportEntry(entry: SmartProtectionMaskEntry, presentationTimeUs: Long) {
        val now = System.currentTimeMillis()
        if (now - lastEntryLogMs < 2_000L) return
        lastEntryLogMs = now
        val painted = (0 until entry.grid.size / 4).count { entry.grid[it * 4] != 0.toByte() }
        AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU censor entry",
            "A detection is applied to a drawn frame",
            "frame_pts_ms=${presentationTimeUs / 1000L}; entry_pos_ms=${entry.positionMs}; boxes=${entry.count}; " +
                "mask_cells=$painted; entry_id=${entry.id}; " +
                "box0_permille_lrbt=" + (if (entry.count > 0) (0 until 4).joinToString(",") {
                    (entry.boxes[it] * 1000f).toInt().toString()
                } else "none"))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        state.takeInputRequest()?.let { request ->
            try {
                request.complete(readInputFrame(inputTexId))
            } catch (failure: Throwable) {
                request.completeExceptionally(failure)
            }
        }
        updateFlow(inputTexId, presentationTimeUs)
        val snapshot = state.snapshot()
        val entry = state.maskFor(presentationTimeUs)
        state.notePresentation(presentationTimeUs / 1000L)
        val nowMs = System.currentTimeMillis()
        if (timingLogs < 15 && nowMs - lastTimingLogMs >= 2_000L) {
            timingLogs++
            lastTimingLogMs = nowMs
            AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU frame timing",
                "Frame timestamp while the censor effect runs", "frame_pts_ms=${presentationTimeUs / 1000L}; " +
                    "entry_found=${entry.id >= 0}; " + state.timelineSummary() + "; " + state.rebuildSummary())
        }
        if (!firstFrameLogged) {
            firstFrameLogged = true
            AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU first frame",
                "First frame drawn by the censor effect", "frame_pts_ms=${presentationTimeUs / 1000L}; " +
                    state.timelineSummary())
        }
        if (entry.id >= 0) reportEntry(entry, presentationTimeUs)
        if (entry !== uploadedEntry) {
            uploadTexture(textureIds[0], SmartProtectionGpuState.MASK_SIZE, SmartProtectionGpuState.MASK_SIZE, entry.grid)
            uploadedEntry = entry
        }
        if (snapshot.imageGeneration != uploadedImageGeneration) {
            uploadTexture(textureIds[1], snapshot.imageWidth, snapshot.imageHeight, snapshot.imageRgba)
            uploadedImageGeneration = snapshot.imageGeneration
        }
        program.use()
        program.setSamplerTexIdUniform("uVideo", inputTexId, 0)
        program.setSamplerTexIdUniform("uDetectionMap", textureIds[0], 1)
        program.setSamplerTexIdUniform("uCustomImage", textureIds[1], 2)
        program.setIntUniform("uBoxCount", entry.count)
        // Array elements are set directly on the bound program: Media3's name map does not contain
        // every element (uBoxes[i]), so its setter threw a NullPointerException mid-playback.
        val glProgramId = currentGlProgramId()
        for (i in 0 until entry.count) {
            setVec4Direct(glProgramId, "uBoxes[$i]", floatArrayOf(entry.boxes[i * 4], entry.boxes[i * 4 + 1],
                entry.boxes[i * 4 + 2], entry.boxes[i * 4 + 3]))
            setVec4Direct(glProgramId, "uBoxInfo[$i]", floatArrayOf(entry.info[i * 4], entry.info[i * 4 + 1], 0f, 0f))
        }
        program.setFloatsUniform("uTexelSize", floatArrayOf(1f / textureWidth, 1f / textureHeight))
        program.setFloatUniform("uBlockPixels", (2f + snapshot.intensity * 0.22f).coerceIn(2f, 46f))
        program.setFloatUniform("uBlurRadius", (1f + snapshot.intensity * 0.075f).coerceIn(1f, 16f))
        program.setFloatUniform("uImageAspect", snapshot.imageAspect)
        program.setFloatsUniform("uImageTexelSize", floatArrayOf(1f / snapshot.imageWidth.coerceAtLeast(1),
            1f / snapshot.imageHeight.coerceAtLeast(1)))
        // Matrices stay on Media3's setter: the direct call left uTransformationMatrix at zero,
        // which collapsed every vertex and drew nothing (black output).
        program.setFloatsUniform("uTransformationMatrix", IDENTITY_MATRIX)
        program.setFloatsUniform("uTexTransformationMatrix", IDENTITY_MATRIX)
        program.setFloatUniform("uVideoAspect", textureWidth.toFloat() / textureHeight)
        program.setFloatUniform("uImageScale", (snapshot.customScale / 100f) * (1f + snapshot.customPadding / 50f))
        program.setIntUniform("uEffect", when (snapshot.style) {
            "PIXELATE" -> 1
            "BLUR" -> 2
            "CUSTOM_IMAGE" -> if (snapshot.imageAvailable) 3 else 0
            else -> 0
        })
        val argb = snapshot.color
        program.setFloatsUniform("uSolidColor", floatArrayOf(
            ((argb ushr 16) and 0xff) / 255f, ((argb ushr 8) and 0xff) / 255f,
            (argb and 0xff) / 255f, 1f))
        program.setFloatUniform("uOpacity", snapshot.opacity / 100f)
        program.setIntUniform("uFitMode", snapshot.fitMode)
        program.setIntUniform("uAutoRotate", if (snapshot.autoRotate) 1 else 0)
        program.setIntUniform("uEnabled", if (snapshot.enabled) 1 else 0)
        program.setIntUniform("uReverse", if (snapshot.reverse) 1 else 0)
        // The border is drawn around face boxes only, and not in reverse mode, where the boxes are the uncensored area.
        program.setIntUniform("uBorderOn", if (snapshot.enabled && snapshot.borderEnabled && !snapshot.reverse) 1 else 0)
        program.setFloatUniform("uBorderPixels", snapshot.borderPixels.toFloat())
        val border = snapshot.borderColor
        program.setFloatsUniform("uBorderColor", floatArrayOf(((border ushr 16) and 0xff) / 255f,
            ((border ushr 8) and 0xff) / 255f, (border and 0xff) / 255f, ((border ushr 24) and 0xff) / 255f))
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        reportFrame(inputTexId, snapshot.enabled, snapshot.style, entry.count)
        GlUtil.checkGlError()
    }

    private fun uploadTexture(textureId: Int, width: Int, height: Int, bytes: ByteArray) {
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { position(0) }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GlUtil.checkGlError()
    }

    /** Copies the input frame, scaled down to at most [READBACK_MAX_DIMENSION] px, into an upright bitmap. */
    private fun readInputFrame(inputTexId: Int): Bitmap {
        val scale = minOf(1f, READBACK_MAX_DIMENSION / kotlin.math.max(textureWidth, textureHeight).toFloat())
        val width = (textureWidth * scale).let { kotlin.math.round(it).toInt() }.coerceAtLeast(1)
        val height = (textureHeight * scale).let { kotlin.math.round(it).toInt() }.coerceAtLeast(1)
        val previousFramebuffer = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, it, 0) }[0]
        val previousViewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
        val framebuffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]
        val target = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
        try {
            // Small target texture: the GPU does the downscale, so only width x height pixels leave the GPU.
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, target)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "readback framebuffer incomplete" }
            GLES20.glViewport(0, 0, width, height)
            readbackProgram().use()
            readbackProgram().setSamplerTexIdUniform("uSource", inputTexId, 0)
            readbackProgram().bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            val raw = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, raw)
            // GL rows start at the bottom; flip them so the bitmap is upright.
            val rowBytes = width * 4
            val bytes = ByteArray(width * height * 4)
            raw.rewind()
            val rowBuffer = ByteArray(rowBytes)
            for (row in 0 until height) {
                raw.get(rowBuffer)
                System.arraycopy(rowBuffer, 0, bytes, (height - 1 - row) * rowBytes, rowBytes)
            }
            return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.copyPixelsFromBuffer(ByteBuffer.wrap(bytes)) }
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer)
            GLES20.glViewport(previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3])
            GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
            GLES20.glDeleteTextures(1, intArrayOf(target), 0)
        }
    }

    override fun release() {
        runCatching { program.delete() }
        runCatching { readbackProgramOrNull?.delete() }
        GLES20.glDeleteTextures(textureIds.size, textureIds, 0)
        super.release()
    }
}

/** Longest side, in pixels, of the input frame that is read back for detection. */
private const val READBACK_MAX_DIMENSION = 960f

/** Width of the grey copy that optical flow runs on; the height follows the video's aspect. */
private const val FLOW_WIDTH = 160

/** Plain copy of a texture, used to downscale the input frame before readback. */
private const val READBACK_VERTEX_GLSL = """
#version 100
attribute vec4 aReadbackPosition;
varying vec2 vReadbackCoord;
void main() {
  gl_Position = aReadbackPosition;
  vReadbackCoord = aReadbackPosition.xy * 0.5 + 0.5;
}
"""

private const val READBACK_FRAGMENT_GLSL = """
#version 100
precision mediump float;
uniform sampler2D uSource;
varying vec2 vReadbackCoord;
void main() {
  gl_FragColor = texture2D(uSource, vReadbackCoord);
}
"""
