package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import com.videotagger.app.diagnostics.AppDiagnostics
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Benchmark knobs for the face path. Defaults are the baseline; change one at a time and compare the
 * `face_ms` and `refine_ms` values in the Smart Protection log.
 */
object SmartProtectionTuning {
    /** Body-part detector. PuryFi replaces EraX in this branch; EraX stays selectable for comparison. */
    @Volatile var bodyDetector: BodyDetectorKind = BodyDetectorKind.PURYFI
    /** Longest side of the analysed frame in pixels. Baseline is 960. */
    @Volatile var detectionMaxDimension: Int = 960
}

/** Local YOLO and ML Kit detectors. Frames and results stay on-device. */
class SmartProtectionDetector(context: Context) : AutoCloseable {
    data class Detection(
        val label: String, val confidence: Float, val left: Float, val top: Float, val right: Float, val bottom: Float,
        val mask: YoloInstanceMask? = null
    )
    data class Result(val width: Int, val height: Int, val detections: List<Detection>, val elapsedMs: Long,
                      val usedSegmentation: Boolean = false, val executionProvider: String = "CPU",
                      val segmentationNotice: String? = null, val stageTimings: String = "")

    private val appContext = context.applicationContext
    private val lock = Any()
    private val preprocessLock = Any()
    private val preprocessPixels = IntArray(INPUT_SIZE * INPUT_SIZE)
    private val preprocessValues = FloatArray(INPUT_SIZE * INPUT_SIZE * 3)
    private val preprocessPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val preprocessRect = android.graphics.Rect()
    private var preprocessBitmap: Bitmap? = null
    private var preprocessCanvas: Canvas? = null
    private var session: OrtSession? = null
    private var sessionProvider = "CPU"
    private var forceCpuProvider = false
    private val segmentationRuntimes = mutableMapOf<String, YoloSegmentationRuntime>()
    private var legacySegmentationRuntime: YoloSegmentationRuntime? = null
    private var puryFiBodyDetector: PuryFiBodyDetector? = null
    private var segmentationChecked = false
    private var segmentationLoadError: String? = null
    private var loadError: String? = null
    @Volatile private var closed = false

    suspend fun detect(frame: Bitmap, threshold: Float, enabledCategories: Set<String> = (ACTIVE_BOX_CATEGORIES + "face").toSet(),
                       categoryThresholds: Map<String, Float> = emptyMap()): Result = withContext(Dispatchers.Default) {
        check(!closed) { "Protection detector is closed" }
        val started = System.nanoTime()
        SmartProtectionModelManager.requestInstall(appContext, enabledCategories)
        val protectedByMask = LinkedHashSet<String>()
        val detections = ArrayList<Detection>()
        val providers = LinkedHashSet<String>()
        val notices = ArrayList<String>()
        var usedSegmentation = false
        var yoloMs = 0L
        var puryFiStats = ""
        val usePuryFi = SmartProtectionTuning.bodyDetector == BodyDetectorKind.PURYFI
        val segmentationSpecs = if (usePuryFi) emptyMap() else SmartProtectionModelManager.modelsFor(enabledCategories).groupBy { it.fileName }
        for ((fileName, specs) in segmentationSpecs) {
            val spec = specs.first()
            currentCoroutineContext().ensureActive()
            if (!SmartProtectionModelManager.isInstalled(appContext, spec)) continue
            try {
                val segmenter = synchronized(lock) { segmentationRuntimes[fileName] } ?: run {
                    val modelFile = SmartProtectionModelManager.ensureInstalled(appContext, spec)
                    synchronized(lock) {
                        checkOpen()
                        segmentationRuntimes[fileName] ?: YoloSegmentationRuntime(appContext, modelFile, spec.sourceClasses)
                        .also { segmentationRuntimes[fileName] = it } }
                }
                val selectedClasses = specs.flatMap { modelSpec ->
                    when (modelSpec.category) {
                        "nude_breasts" -> listOf("breast")
                        "nipple" -> listOf("nipple", "areola")
                        else -> listOf(modelSpec.category)
                    }
                }.toSet().intersect(spec.sourceClasses.toSet())
                val modelThresholds = categoryThresholds.toMutableMap().apply {
                    categoryThresholds["nude_breasts"]?.let { put("breast", it) }
                    categoryThresholds["nipple"]?.let { put("areola", it) }
                }
                currentCoroutineContext().ensureActive()
                val instances = synchronized(lock) {
                    checkOpen()
                    segmenter.detect(frame, threshold, selectedClasses, modelThresholds)
                }
                detections += instances.map { instance ->
                    Detection(when (instance.label) {
                        "breast" -> "nude_breasts"
                        "areola" -> "nipple"
                        else -> instance.label
                    },
                        instance.confidence, instance.left, instance.top,
                        instance.right, instance.bottom, instance.mask)
                }
                protectedByMask += specs.map { it.category }
                providers += segmenter.executionProvider
                usedSegmentation = true
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                val categories = specs.joinToString(", ") { it.category }
                notices += "$categories segmentation unavailable; using box detection"
                AppDiagnostics.recordWarning(appContext, "Smart Protection", "Running specialized segmentation model",
                    "A category-specific model failed; the built-in detector will cover that category instead",
                    "model=$fileName; categories=$categories; ${failure.message.orEmpty()}")
            }
        }

        val uncovered = enabledCategories - protectedByMask
        if (!usePuryFi && uncovered.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val legacy = try { synchronized(lock) { checkOpen(); loadSegmentationRuntimeIfAvailable() } } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                notices += "Legacy segmentation unavailable; using box detection"
                null
            }
            if (legacy != null) {
                try {
                    val instances = synchronized(lock) {
                        checkOpen()
                        legacy.detect(frame, threshold, uncovered, categoryThresholds)
                    }
                    detections += instances.map { instance -> Detection(instance.label, instance.confidence,
                        instance.left, instance.top, instance.right, instance.bottom, instance.mask) }
                    protectedByMask += uncovered
                    providers += legacy.executionProvider
                    usedSegmentation = true
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    notices += "Legacy segmentation failed; using box detection"
                }
            }
        }

        currentCoroutineContext().ensureActive()
        // Faces come from PuryFi's own face channels, so they stay in the box categories.
        val boxCategories = enabledCategories - protectedByMask
        val yoloStarted = System.nanoTime()
        if (usePuryFi) {
            val includeFace = "face" in enabledCategories
            val puryFiStarted = System.nanoTime()
            val puryFiResults = synchronized(lock) {
                checkOpen()
                val detector = puryFiBodyDetector ?: loadPuryFiBodyDetector().also { puryFiBodyDetector = it }
                providers += detector.executionProvider
                val puryFiBodyLabels = enabledCategories.filterTo(HashSet()) { it in PuryFiCategories.ALL_LABELS }
                detector.detect(frame, threshold, puryFiBodyLabels, includeFace)
            }
            detections += puryFiResults
            puryFiStats = puryFiBodyDetector?.lastStats.orEmpty()
            yoloMs = (System.nanoTime() - puryFiStarted) / 1_000_000L
        }
        if (!usePuryFi && boxCategories.isNotEmpty()) {
            val input = preprocess(frame)
            val tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(input), longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong()))
            try {
                currentCoroutineContext().ensureActive()
                val output = synchronized(lock) {
                    checkOpen()
                    val model = session ?: createSession().also { session = it }
                    try {
                        model.run(mapOf(INPUT_NAME to tensor))
                    } catch (error: OrtException) {
                        if (sessionProvider == "CPU") throw error
                        AppDiagnostics.recordWarning(appContext, "Smart Protection", "Running accelerated inference",
                            "Hardware provider failed during inference; retrying on CPU",
                            "provider=$sessionProvider; model=${MODEL_NAME}; ${error.message.orEmpty()}")
                        session?.close()
                        session = null
                        forceCpuProvider = true
                        createSession().also { session = it }.run(mapOf(INPUT_NAME to tensor))
                    }
                }
                output.use { result ->
                    val tensorOutput = result.get(OUTPUT_NAME).orElseThrow { IllegalStateException("Model output '$OUTPUT_NAME' is missing") } as OnnxTensor
                    val dims = tensorOutput.info.shape
                    require(dims.contentEquals(longArrayOf(1, 9, CANDIDATES.toLong()))) {
                        "Unexpected detector output shape: ${dims.contentToString()}"
                    }
                    detections += decode(tensorOutput.floatBuffer, frame.width, frame.height,
                        threshold.coerceIn(0.05f, 0.95f), boxCategories, categoryThresholds)
                }
                providers += synchronized(lock) { sessionProvider }
            } finally { tensor.close() }
        }
        yoloMs = (System.nanoTime() - yoloStarted) / 1_000_000L
        val activeSegmentationModels = SmartProtectionModelManager.modelsFor(enabledCategories)
            .distinctBy { it.fileName }
            .filterNot { SmartProtectionModelManager.isInstalled(appContext, it) }
        if (activeSegmentationModels.isNotEmpty()) {
            val progress = SmartProtectionModelManager.progress.value
            notices += if (progress.error != null) "Segmentation model install failed; box detection remains active"
                else "Installing ${activeSegmentationModels.size} segmentation model(s); box detection remains active"
        }
        Result(frame.width, frame.height, detections, (System.nanoTime() - started) / 1_000_000L,
            usedSegmentation = usedSegmentation, executionProvider = providers.joinToString(" + ").ifBlank { "CPU" },
            segmentationNotice = notices.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · "),
            stageTimings = "yolo_ms=$yoloMs" +
                if (puryFiStats.isNotEmpty()) "; $puryFiStats" else "")
    }

    fun initializationError(): String? = loadError

    private fun checkOpen() {
        if (closed) throw kotlinx.coroutines.CancellationException("Protection detector is closed")
    }

    private fun loadSegmentationRuntimeIfAvailable(): YoloSegmentationRuntime? {
        if (segmentationChecked) {
            segmentationLoadError?.let { throw IllegalStateException("Could not load the supplied YOLO11-seg model: $it") }
            return legacySegmentationRuntime
        }
        val modelFile = findSegmentationModelFile()
        if (modelFile == null) {
            segmentationChecked = true
            return null
        }
        return try {
            YoloSegmentationRuntime(appContext, modelFile, LABELS).also {
                legacySegmentationRuntime = it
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

    private fun loadPuryFiBodyDetector(): PuryFiBodyDetector {
        val file = File(appContext.filesDir, PURYFI_MODEL_FILE)
        if (!file.isFile || file.length() != PURYFI_MODEL_BYTES) {
            file.parentFile?.mkdirs()
            appContext.assets.open(PURYFI_ASSET_PATH).use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        }
        return PuryFiBodyDetector(appContext, file, forceCpuProvider)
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

    private fun preprocess(source: Bitmap): FloatArray = synchronized(preprocessLock) {
        val scale = min(INPUT_SIZE.toFloat() / source.width, INPUT_SIZE.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt().coerceAtLeast(1)
        val scaledHeight = (source.height * scale).toInt().coerceAtLeast(1)
        val left = (INPUT_SIZE - scaledWidth) / 2
        val top = (INPUT_SIZE - scaledHeight) / 2
        val bitmap = preprocessBitmap ?: Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
            .also { preprocessBitmap = it; preprocessCanvas = Canvas(it) }
        val canvas = preprocessCanvas ?: Canvas(bitmap).also { preprocessCanvas = it }
        canvas.drawColor(LETTERBOX_COLOR)
        preprocessRect.set(left, top, left + scaledWidth, top + scaledHeight)
        canvas.drawBitmap(source, null, preprocessRect, preprocessPaint)
        bitmap.getPixels(preprocessPixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val planeSize = INPUT_SIZE * INPUT_SIZE
        for (i in preprocessPixels.indices) {
            val color = preprocessPixels[i]
            preprocessValues[i] = Color.red(color) / 255f
            preprocessValues[planeSize + i] = Color.green(color) / 255f
            preprocessValues[planeSize * 2 + i] = Color.blue(color) / 255f
        }
        preprocessValues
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
            puryFiBodyDetector?.close(); puryFiBodyDetector = null
            session?.close(); session = null
            segmentationRuntimes.values.forEach { it.close() }
            segmentationRuntimes.clear()
            legacySegmentationRuntime?.close(); legacySegmentationRuntime = null
        }
        synchronized(preprocessLock) {
            preprocessBitmap?.takeIf { !it.isRecycled }?.recycle()
            preprocessBitmap = null
            preprocessCanvas = null
        }
    }

    companion object {
        @Volatile private var sharedDetector: SmartProtectionDetector? = null

        /** One detector for every overlay, so the segmentation models load once rather than on each overlay restart. */
        fun shared(context: Context): SmartProtectionDetector = synchronized(this) {
            sharedDetector?.takeIf { !it.closed } ?: SmartProtectionDetector(context.applicationContext).also { sharedDetector = it }
        }

        const val MODEL_NAME = "EraX Anti-NSFW YOLO11n v1.1"
        const val MODEL_LICENSE = "Apache-2.0"
        const val SOURCE_URL = "https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1"
        const val SEGMENTATION_ASSET_NAME = "custom-yolo11-seg.onnx"
        const val SEGMENTATION_MODEL_FILE = "smart_protection/$SEGMENTATION_ASSET_NAME"
        const val INPUT_SIZE = 640
        const val LABEL_COUNT = 5
        const val PURYFI_ASSET_PATH = "smart_protection/puryfi/puryfi-body-320.onnx"
        const val PURYFI_MODEL_FILE = "smart_protection/puryfi-body-320.onnx"
        const val PURYFI_MODEL_BYTES = 28_517_911L
        private const val CANDIDATES = 8400
        private const val INPUT_NAME = "images"
        private const val OUTPUT_NAME = "output0"
        private const val MODEL_FILE = "smart_protection/erax-anti-nsfw-yolo11n-v1.1.onnx"
        private const val ASSET_PATH = "smart_protection/erax-anti-nsfw-yolo11n-v1.1.onnx"
        private const val MIN_MODEL_BYTES = 5_000_000L
        private const val MAX_DETECTIONS = 40
        private const val MAX_FACE_MASK_DIMENSION = 512
        private const val MAX_FACE_MASK_PIXELS = MAX_FACE_MASK_DIMENSION.toLong() * MAX_FACE_MASK_DIMENSION
        private const val IOU_THRESHOLD = 0.45f
        private const val LETTERBOX_COLOR = 0xFF727272.toInt()
        /** Model output slot 1 is retained only to preserve the trained class indices; it is disabled in Gallery. */
        val LABELS = listOf("anus", "__disabled_class_1", "nipple", "penis", "vagina")
        private val ACTIVE_BOX_CATEGORIES = listOf("nipple", "penis", "vagina")

        fun segmentationModelAvailable(context: Context): Boolean {
            val file = File(context.applicationContext.filesDir, SEGMENTATION_MODEL_FILE)
            if (file.isFile && file.length() >= MIN_MODEL_BYTES) return true
            return runCatching { context.applicationContext.assets.list("smart_protection").orEmpty().contains(SEGMENTATION_ASSET_NAME) }
                .getOrDefault(false)
        }
    }
}
