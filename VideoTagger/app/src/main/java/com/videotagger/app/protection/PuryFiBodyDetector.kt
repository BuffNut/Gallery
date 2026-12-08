package com.videotagger.app.protection

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OnnxValue
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.nio.FloatBuffer

/**
 * Runs the converted PuryFi head once per frame and decodes its body-part boxes, plus the face
 * channels when PuryFi is the selected face detector. One inference serves both.
 *
 * Preprocessing (confirmed against the extension's model and the test photos, not yet against
 * the extension's own pipeline): RGB, floats in [0, 1], NHWC, direct resize to 320x320.
 */
class PuryFiBodyDetector(context: Context, modelFile: File, forceCpu: Boolean) : AutoCloseable {
    private val created = SmartProtectionSessionFactory.create(context.applicationContext, modelFile, "PuryFi", forceCpu)
    private val session: OrtSession = created.session
    val executionProvider: String = created.provider
    private val decoder = PuryFiDecoder()
    private val size = PuryFiDecoder.INPUT_SIZE
    private val pixels = IntArray(size * size)
    private val input = FloatArray(size * size * 3)
    private val lock = Any()
    @Volatile private var closed = false

    /**
     * @param threshold score threshold applied to every PuryFi class; tuned in settings, not fixed here.
     * @param bodyLabels PuryFi body labels the user enabled; only these channels are decoded.
     * @param faceLabels face labels to return ("face_female", "face_male"); empty returns no faces.
     */
    fun detect(frame: Bitmap, threshold: Float, bodyLabels: Set<String>, faceLabels: Set<String>): List<SmartProtectionDetector.Detection> = synchronized(lock) {
        check(!closed) { "PuryFi detector is closed" }
        val bodyChannels = PuryFiDecoder.BODY_CHANNELS.filter { PuryFiDecoder.CHANNELS[it] in bodyLabels }.toSet()
        val channels = bodyChannels + PuryFiDecoder.FACE_CHANNELS.filter { PuryFiDecoder.CHANNELS[it] in faceLabels }
        // Nothing selected: skip the inference entirely.
        if (channels.isEmpty()) emptyList() else runInference(frame, threshold, channels)
    }

    /** Milliseconds per stage of the last frame: preprocess, ONNX run, decode. */
    @Volatile var lastTimings: String = ""

    private fun runInference(frame: Bitmap, threshold: Float, channels: Set<Int>): List<SmartProtectionDetector.Detection> {
        val preStarted = System.nanoTime()
        preprocess(frame)
        val preMs = (System.nanoTime() - preStarted) / 1_000_000L
        val tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input),
            longArrayOf(1, size.toLong(), size.toLong(), 3))
        return try {
            val runStarted = System.nanoTime()
            session.run(mapOf(INPUT_NAME to tensor)).use { result ->
                val boxes = floatsOf(result.get(BOXES_OUTPUT).orElseThrow { IllegalStateException("Missing $BOXES_OUTPUT") })
                val scores = floatsOf(result.get(SCORES_OUTPUT).orElseThrow { IllegalStateException("Missing $SCORES_OUTPUT") })
                val runMs = (System.nanoTime() - runStarted) / 1_000_000L
                val decodeStarted = System.nanoTime()
                // Same result as decodeAgnostic(boxes, scores, channels): NMS over all classes, then the enabled ones.
                val all = decoder.decodeAgnostic(boxes, scores)
                lastTimings = "pre_ms=$preMs; run_ms=$runMs; decode_ms=${(System.nanoTime() - decodeStarted) / 1_000_000L}"
                val enabled = all.filter { it.channel in channels }
                val kept = enabled.filter { it.score >= threshold }
                lastStats = summarize(scores, channels, threshold, all.size, enabled.size, kept.size,
                    enabled.maxByOrNull { it.score })
                kept.map { detection ->
                    SmartProtectionDetector.Detection(
                        label = if (detection.channel in PuryFiDecoder.FACE_CHANNELS) PuryFiDecoder.CHANNELS[detection.channel] else detection.label,
                        confidence = detection.score,
                        left = detection.left, top = detection.top, right = detection.right, bottom = detection.bottom
                    )
                }
            }
        } finally {
            tensor.close()
        }
    }

    private fun preprocess(frame: Bitmap) {
        val scaled = if (frame.width == size && frame.height == size) frame
            else Bitmap.createScaledBitmap(frame, size, size, true)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== frame) scaled.recycle()
        for (i in pixels.indices) {
            val p = pixels[i]
            input[i * 3] = ((p shr 16) and 0xff) / 255f
            input[i * 3 + 1] = ((p shr 8) and 0xff) / 255f
            input[i * 3 + 2] = (p and 0xff) / 255f
        }
    }

    /** One-line summary of the last frame, for diagnostics. Empty until the first frame has run. */
    @Volatile var lastStats: String = ""
        private set

    private fun summarize(scores: FloatArray, channels: Set<Int>, threshold: Float, all: Int, enabled: Int, kept: Int,
                          best: PuryFiDecoder.Detection?): String {
        // Best raw score per group, so a face score cannot hide the body channels.
        var bodyMax = 0f
        var bodyChannel = -1
        var faceMax = 0f
        var faceChannel = -1
        for (anchor in 0 until PuryFiDecoder.ANCHOR_COUNT) for (channel in channels) {
            val score = scores[anchor * PuryFiDecoder.CHANNEL_COUNT + channel]
            if (channel in PuryFiDecoder.FACE_CHANNELS) {
                if (score > faceMax) { faceMax = score; faceChannel = channel }
            } else if (score > bodyMax) { bodyMax = score; bodyChannel = channel }
        }
        fun f(value: Float) = String.format(java.util.Locale.ROOT, "%.3f", value)
        fun name(channel: Int) = if (channel >= 0) PuryFiDecoder.CHANNELS[channel] else "none"
        val bestText = best?.let { "${it.label}:${f(it.score)}" } ?: "none"
        return "puryfi_threshold=${f(threshold)}; enabled_channels=${channels.size}; nms_all=$all; nms_enabled=$enabled; " +
            "kept=$kept; raw_max_body=${f(bodyMax)}:${name(bodyChannel)}; raw_max_face=${f(faceMax)}:${name(faceChannel)}; " +
            "best=$bestText"
    }

    private fun floatsOf(value: OnnxValue): FloatArray {
        val buffer = (value as OnnxTensor).floatBuffer
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    override fun close() {
        synchronized(lock) {
            if (!closed) {
                closed = true
                session.close()
            }
        }
    }

    companion object {
        /** Names from the converted ONNX file (checked with onnxruntime). */
        const val INPUT_NAME = "x:0"
        const val BOXES_OUTPUT = "model/tf.concat/concat:0"
        const val SCORES_OUTPUT = "model/tf.math.multiply/Mul:0"
    }
}
