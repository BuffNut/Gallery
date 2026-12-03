package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import com.videotagger.app.diagnostics.AppDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/** Local YOLO11n detector. Frames and results stay in app memory; no network calls are made. */
class SmartProtectionDetector(context: Context) : AutoCloseable {
    data class Detection(
        val label: String, val confidence: Float, val left: Float, val top: Float, val right: Float, val bottom: Float,
        val mask: YoloInstanceMask? = null
    )
    data class Result(val width: Int, val height: Int, val detections: List<Detection>, val elapsedMs: Long,
                      val usedSegmentation: Boolean = false, val executionProvider: String = "CPU")

    private val appContext = context.applicationContext
    private val lock = Any()
    private var session: OrtSession? = null
    private var sessionProvider = "CPU"
    private var forceCpuProvider = false
    private var segmentationRuntime: YoloSegmentationRuntime? = null
    private var segmentationChecked = false
    private var segmentationLoadError: String? = null
    private var loadError: String? = null
    @Volatile private var closed = false

    suspend fun detect(frame: Bitmap, threshold: Float, enabledCategories: Set<String> = LABELS.toSet(),
                       categoryThresholds: Map<String, Float> = emptyMap()): Result = withContext(Dispatchers.Default) {
        check(!closed) { "Protection detector is closed" }
        val started = System.nanoTime()
        val segmenter = synchronized(lock) { loadSegmentationRuntimeIfAvailable() }
        if (segmenter != null) {
            val instances = segmenter.detect(frame, threshold, enabledCategories, categoryThresholds)
            return@withContext Result(frame.width, frame.height, instances.map { instance ->
                Detection(instance.label, instance.confidence, instance.left, instance.top,
                    instance.right, instance.bottom, instance.mask)
            }, (System.nanoTime() - started) / 1_000_000L, usedSegmentation = true,
                executionProvider = segmenter.executionProvider)
        }
        val model = synchronized(lock) { session ?: createSession().also { session = it } }
        val input = preprocess(frame)
        val tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input), longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong()))
        try {
            val output = try {
                model.run(mapOf(INPUT_NAME to tensor))
            } catch (error: OrtException) {
                val failedProvider = synchronized(lock) { sessionProvider }
                if (failedProvider == "CPU") throw error
                AppDiagnostics.recordWarning(appContext, "Smart Protection", "Running accelerated inference",
                    "Hardware provider failed during inference; retrying on CPU",
                    "provider=$failedProvider; model=${MODEL_NAME}; ${error.message.orEmpty()}")
                val cpuModel = synchronized(lock) {
                    session?.close()
                    session = null
                    forceCpuProvider = true
                    createSession().also { session = it }
                }
                cpuModel.run(mapOf(INPUT_NAME to tensor))
            }
            val detections = output.use { result ->
                val output = result.get(OUTPUT_NAME).orElseThrow { IllegalStateException("Model output '$OUTPUT_NAME' is missing") } as OnnxTensor
                val dims = output.info.shape
                require(dims.contentEquals(longArrayOf(1, 9, CANDIDATES.toLong()))) {
                    "Unexpected detector output shape: ${dims.contentToString()}"
                }
                val scores = output.floatBuffer
                decode(scores, frame.width, frame.height, threshold.coerceIn(0.05f, 0.95f), enabledCategories, categoryThresholds)
            }
            Result(frame.width, frame.height, detections, (System.nanoTime() - started) / 1_000_000L,
                executionProvider = synchronized(lock) { sessionProvider })
        } finally {
            tensor.close()
        }
    }

    fun initializationError(): String? = loadError

    private fun loadSegmentationRuntimeIfAvailable(): YoloSegmentationRuntime? {
        if (segmentationChecked) {
            segmentationLoadError?.let { throw IllegalStateException("Could not load the supplied YOLO11-seg model: $it") }
            return segmentationRuntime
        }
        val modelFile = findSegmentationModelFile()
        if (modelFile == null) {
            segmentationChecked = true
            return null
        }
        return try {
            YoloSegmentationRuntime(appContext, modelFile, LABELS).also {
                segmentationRuntime = it
                segmentationChecked = true
            }
        } catch (error: Exception) {
            segmentationChecked = true
            loadError = error.message ?: error.javaClass.simpleName
            segmentationLoadError = loadError
            throw IllegalStateException("Could not load the supplied YOLO11-seg model: $loadError", error)
        }
    }

    private fun findSegmentationModelFile(): File? {
        val file = File(appContext.filesDir, SEGMENTATION_MODEL_FILE)
        if (file.isFile && file.length() >= MIN_MODEL_BYTES) return file
        if (file.exists() && file.length() < MIN_MODEL_BYTES) throw IllegalStateException("The supplied YOLO11-seg model file is incomplete.")
        val bundled = runCatching { appContext.assets.list("smart_protection").orEmpty().contains(SEGMENTATION_ASSET_NAME) }
            .getOrDefault(false)
        if (!bundled) return null
        val directory = file.parentFile ?: throw IllegalStateException("Invalid Smart Protection model path.")
        if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("Could not create the Smart Protection model folder.")
        appContext.assets.open("smart_protection/$SEGMENTATION_ASSET_NAME").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file.takeIf { it.isFile && it.length() >= MIN_MODEL_BYTES }
            ?: throw IllegalStateException("The bundled YOLO11-seg model is missing or incomplete.")
    }

    private fun createSession(): OrtSession {
        return try {
            val file = File(appContext.filesDir, MODEL_FILE)
            if (!file.exists() || file.length() < MIN_MODEL_BYTES) {
                file.parentFile?.mkdirs()
                appContext.assets.open(ASSET_PATH).use { input -> file.outputStream().use { output -> input.copyTo(output) } }
            }
            SmartProtectionSessionFactory.create(appContext, file, "Smart Protection", forceCpuProvider).also {
                sessionProvider = it.provider
            }.session
        } catch (error: Exception) {
            loadError = error.message ?: error.javaClass.simpleName
            throw IllegalStateException("Could not load the bundled Smart Protection model: $loadError", error)
        }
    }

    private fun preprocess(source: Bitmap): FloatArray {
        val scale = min(INPUT_SIZE.toFloat() / source.width, INPUT_SIZE.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt().coerceAtLeast(1)
        val scaledHeight = (source.height * scale).toInt().coerceAtLeast(1)
        val left = (INPUT_SIZE - scaledWidth) / 2
        val top = (INPUT_SIZE - scaledHeight) / 2
        val canvasBitmap = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        try {
            Canvas(canvasBitmap).apply {
                drawColor(LETTERBOX_COLOR)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                drawBitmap(source, null, android.graphics.Rect(left, top, left + scaledWidth, top + scaledHeight), paint)
            }
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            canvasBitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
            val planeSize = INPUT_SIZE * INPUT_SIZE
            val values = FloatArray(planeSize * 3)
            for (i in pixels.indices) {
                val color = pixels[i]
                values[i] = Color.red(color) / 255f
                values[planeSize + i] = Color.green(color) / 255f
                values[planeSize * 2 + i] = Color.blue(color) / 255f
            }
            return values
        } finally {
            canvasBitmap.recycle()
        }
    }

    private fun decode(buffer: FloatBuffer, sourceWidth: Int, sourceHeight: Int, threshold: Float,
                       enabledCategories: Set<String>, categoryThresholds: Map<String, Float>): List<Detection> {
        val scale = min(INPUT_SIZE.toFloat() / sourceWidth, INPUT_SIZE.toFloat() / sourceHeight)
        val padX = (INPUT_SIZE - sourceWidth * scale) / 2f
        val padY = (INPUT_SIZE - sourceHeight * scale) / 2f
        val candidates = ArrayList<Detection>()
        for (index in 0 until CANDIDATES) {
            var classIndex = -1
            var confidence = 0f
            for (classId in LABELS.indices) {
                val score = buffer.get((4 + classId) * CANDIDATES + index)
                if (score > confidence) { confidence = score; classIndex = classId }
            }
            if (classIndex < 0) continue
            val label = LABELS[classIndex]
            if (label !in enabledCategories) continue
            if (confidence < (categoryThresholds[label] ?: threshold).coerceIn(0.05f, 0.95f)) continue
            val centerX = buffer.get(index)
            val centerY = buffer.get(CANDIDATES + index)
            val width = buffer.get(2 * CANDIDATES + index)
            val height = buffer.get(3 * CANDIDATES + index)
            val left = ((centerX - width / 2f - padX) / scale / sourceWidth).coerceIn(0f, 1f)
            val top = ((centerY - height / 2f - padY) / scale / sourceHeight).coerceIn(0f, 1f)
            val right = ((centerX + width / 2f - padX) / scale / sourceWidth).coerceIn(0f, 1f)
            val bottom = ((centerY + height / 2f - padY) / scale / sourceHeight).coerceIn(0f, 1f)
            if (right > left && bottom > top) candidates += Detection(LABELS[classIndex], confidence, left, top, right, bottom)
        }
        return nonMaximumSuppression(candidates).take(MAX_DETECTIONS)
    }

    private fun nonMaximumSuppression(items: List<Detection>): List<Detection> {
        val kept = ArrayList<Detection>()
        items.sortedByDescending { it.confidence }.forEach { candidate ->
            if (kept.none { it.label == candidate.label && intersectionOverUnion(it, candidate) > IOU_THRESHOLD }) kept += candidate
        }
        return kept
    }

    private fun intersectionOverUnion(a: Detection, b: Detection): Float {
        val intersection = max(0f, min(a.right, b.right) - max(a.left, b.left)) * max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        return intersection / (areaA + areaB - intersection).coerceAtLeast(1e-8f)
    }

    override fun close() {
        closed = true
        synchronized(lock) {
            session?.close(); session = null
            segmentationRuntime?.close(); segmentationRuntime = null
        }
    }

    companion object {
        const val MODEL_NAME = "EraX Anti-NSFW YOLO11n v1.1"
        const val MODEL_LICENSE = "Apache-2.0"
        const val SOURCE_URL = "https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1"
        const val SEGMENTATION_ASSET_NAME = "custom-yolo11-seg.onnx"
        const val SEGMENTATION_MODEL_FILE = "smart_protection/$SEGMENTATION_ASSET_NAME"
        const val INPUT_SIZE = 640
        const val LABEL_COUNT = 5
        private const val CANDIDATES = 8400
        private const val INPUT_NAME = "images"
        private const val OUTPUT_NAME = "output0"
        private const val MODEL_FILE = "smart_protection/erax-anti-nsfw-yolo11n-v1.1.onnx"
        private const val ASSET_PATH = "smart_protection/erax-anti-nsfw-yolo11n-v1.1.onnx"
        private const val MIN_MODEL_BYTES = 5_000_000L
        private const val MAX_DETECTIONS = 40
        private const val IOU_THRESHOLD = 0.45f
        private const val LETTERBOX_COLOR = 0xFF727272.toInt()
        val LABELS = listOf("anus", "make_love", "nipple", "penis", "vagina")

        fun segmentationModelAvailable(context: Context): Boolean {
            val file = File(context.applicationContext.filesDir, SEGMENTATION_MODEL_FILE)
            if (file.isFile && file.length() >= MIN_MODEL_BYTES) return true
            return runCatching { context.applicationContext.assets.list("smart_protection").orEmpty().contains(SEGMENTATION_ASSET_NAME) }
                .getOrDefault(false)
        }
    }
}
