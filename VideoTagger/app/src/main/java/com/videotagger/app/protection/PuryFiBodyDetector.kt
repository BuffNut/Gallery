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
     * @param includeFace also return face channels (12, 13) as a single "face" category.
     */
    fun detect(frame: Bitmap, threshold: Float, bodyLabels: Set<String>, includeFace: Boolean): List<SmartProtectionDetector.Detection> = synchronized(lock) {
        check(!closed) { "PuryFi detector is closed" }
        val bodyChannels = PuryFiDecoder.BODY_CHANNELS.filter { PuryFiDecoder.CHANNELS[it] in bodyLabels }.toSet()
        val channels = if (includeFace) bodyChannels + PuryFiDecoder.FACE_CHANNELS else bodyChannels
        // Nothing selected: skip the inference entirely.
        if (channels.isEmpty()) emptyList() else runInference(frame, threshold, channels)
    }

    private fun runInference(frame: Bitmap, threshold: Float, channels: Set<Int>): List<SmartProtectionDetector.Detection> {
        preprocess(frame)
        val tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input),
            longArrayOf(1, size.toLong(), size.toLong(), 3))
        return try {
            session.run(mapOf(INPUT_NAME to tensor)).use { result ->
                val boxes = floatsOf(result.get(BOXES_OUTPUT).orElseThrow { IllegalStateException("Missing $BOXES_OUTPUT") })
                val scores = floatsOf(result.get(SCORES_OUTPUT).orElseThrow { IllegalStateException("Missing $SCORES_OUTPUT") })
                decoder.decode(boxes, scores, channels = channels, threshold = threshold).map { detection ->
                    SmartProtectionDetector.Detection(
                        label = if (detection.channel in PuryFiDecoder.FACE_CHANNELS) "face" else detection.label,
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
        const val SCORES_OUTPUT = "model/tf.__operators__.getitem_2/strided_slice:0"
    }
}
