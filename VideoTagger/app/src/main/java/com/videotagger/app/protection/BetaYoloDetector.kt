package com.videotagger.app.protection

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Beta Blocker "320n" detector (YOLOv8n, Ultralytics 8.2.46, AGPL-3.0).
 *
 * Input:  images [1, 3, 320, 320] float32 in 0..1, NCHW, letterboxed (grey 114 padding).
 * Output: output0 [1, 22, 2100] float32. Rows 0..3 are cx, cy, w, h in input pixels;
 *         rows 4..21 are the 18 class scores (already sigmoid-activated in the export).
 * Labels come from the model's own metadata ("names"), see LABELS.
 *
 * Returns the same Detection type as the rest of the protection code, with coordinates normalised to 0..1 of the frame.
 */
class BetaYoloDetector(context: Context, modelFile: File, forceCpu: Boolean) : AutoCloseable {
    private val created = SmartProtectionSessionFactory.create(context.applicationContext, modelFile, "BetaYolo", forceCpu)
    private val session = created.session
    val executionProvider: String = created.provider
    private val pixels = IntArray(SIZE * SIZE)
    private val input = FloatArray(3 * SIZE * SIZE)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val lock = Any()
    @Volatile private var closed = false

    /**
     * @param threshold minimum class score kept before NMS.
     * @param enabledLabels Beta labels to return, e.g. "FEMALE_BREAST_EXPOSED". Unlisted classes are skipped entirely.
     */
    fun detect(frame: Bitmap, threshold: Float, enabledLabels: Set<String>): List<SmartProtectionDetector.Detection> {
        synchronized(lock) {
            check(!closed) { "Beta detector is closed" }
            val classes = LABELS.indices.filter { LABELS[it] in enabledLabels }.toSet()
            if (classes.isEmpty()) return emptyList()
            val view = letterbox(frame)
            val tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input),
                longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong()))
            try {
                return session.run(mapOf(INPUT_NAME to tensor)).use { result ->
                    val value = result.get(OUTPUT_NAME).orElseThrow { IllegalStateException("Missing $OUTPUT_NAME") }
                    val buffer = (value as OnnxTensor).floatBuffer
                    val out = FloatArray(buffer.remaining())
                    buffer.get(out)
                    decode(out, threshold, classes, view, frame.width, frame.height)
                }
            } finally {
                tensor.close()
            }
        }
    }

    private class LetterboxView(val scale: Float, val padX: Float, val padY: Float)

    /** Fits the frame into SIZE x SIZE keeping aspect ratio, and writes it into [input] as NCHW floats. */
    private fun letterbox(frame: Bitmap): LetterboxView {
        val scale = min(SIZE.toFloat() / frame.width, SIZE.toFloat() / frame.height)
        val drawnW = frame.width * scale
        val drawnH = frame.height * scale
        val padX = (SIZE - drawnW) / 2f
        val padY = (SIZE - drawnH) / 2f
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(114, 114, 114))
        canvas.drawBitmap(frame, null, android.graphics.RectF(padX, padY, padX + drawnW, padY + drawnH), paint)
        bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        bitmap.recycle()
        val plane = SIZE * SIZE
        for (i in 0 until plane) {
            val p = pixels[i]
            input[i] = ((p shr 16) and 0xFF) / 255f
            input[plane + i] = ((p shr 8) and 0xFF) / 255f
            input[2 * plane + i] = (p and 0xFF) / 255f
        }
        return LetterboxView(scale, padX, padY)
    }

    private class Candidate(val cls: Int, val score: Float, val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    private fun decode(out: FloatArray, threshold: Float, classes: Set<Int>, view: LetterboxView,
                       width: Int, height: Int): List<SmartProtectionDetector.Detection> {
        val anchors = out.size / CHANNELS
        val candidates = ArrayList<Candidate>()
        for (c in classes) {
            val row = (4 + c) * anchors
            for (i in 0 until anchors) {
                val score = out[row + i]
                if (score < threshold) continue
                val cx = out[i]
                val cy = out[anchors + i]
                val w = out[2 * anchors + i]
                val h = out[3 * anchors + i]
                candidates.add(Candidate(c, score, cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2))
            }
        }
        val kept = ArrayList<SmartProtectionDetector.Detection>()
        for (c in classes) {
            val sorted = candidates.filter { it.cls == c }.sortedByDescending { it.score }.take(MAX_PRE_NMS)
            val survivors = ArrayList<Candidate>()
            for (cand in sorted) {
                if (survivors.none { iou(it, cand) > NMS_IOU }) survivors.add(cand)
            }
            for (s in survivors) {
                val left = ((s.x1 - view.padX) / view.scale / width).coerceIn(0f, 1f)
                val top = ((s.y1 - view.padY) / view.scale / height).coerceIn(0f, 1f)
                val right = ((s.x2 - view.padX) / view.scale / width).coerceIn(0f, 1f)
                val bottom = ((s.y2 - view.padY) / view.scale / height).coerceIn(0f, 1f)
                if (right <= left || bottom <= top) continue
                kept.add(SmartProtectionDetector.Detection(LABELS[c], s.score, left, top, right, bottom))
            }
        }
        return kept
    }

    private fun iou(a: Candidate, b: Candidate): Float {
        val ix = max(0f, min(a.x2, b.x2) - max(a.x1, b.x1))
        val iy = max(0f, min(a.y2, b.y2) - max(a.y1, b.y1))
        val inter = ix * iy
        val union = (a.x2 - a.x1) * (a.y2 - a.y1) + (b.x2 - b.x1) * (b.y2 - b.y1) - inter
        return if (union <= 0f) 0f else inter / union
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            session.close()
        }
    }

    companion object {
        const val SIZE = 320
        const val CHANNELS = 22
        const val INPUT_NAME = "images"
        const val OUTPUT_NAME = "output0"
        const val NMS_IOU = 0.45f
        const val MAX_PRE_NMS = 300

        /** Class index order from the model metadata ("names"). Do not reorder. */
        val LABELS = listOf(
            "FEMALE_GENITALIA_COVERED", "FACE_FEMALE", "BUTTOCKS_EXPOSED", "FEMALE_BREAST_EXPOSED",
            "FEMALE_GENITALIA_EXPOSED", "MALE_BREAST_EXPOSED", "ANUS_EXPOSED", "FEET_EXPOSED",
            "BELLY_COVERED", "FEET_COVERED", "ARMPITS_COVERED", "ARMPITS_EXPOSED", "FACE_MALE",
            "BELLY_EXPOSED", "MALE_GENITALIA_EXPOSED", "ANUS_COVERED", "FEMALE_BREAST_COVERED",
            "BUTTOCKS_COVERED"
        )
    }
}
