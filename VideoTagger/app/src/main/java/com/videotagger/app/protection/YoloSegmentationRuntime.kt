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
import ai.onnxruntime.TensorInfo
import com.videotagger.app.diagnostics.AppDiagnostics
import java.io.File
import java.nio.FloatBuffer

/** ONNX Runtime adapter which discovers the actual exported YOLO segmentation tensor names/shapes. */
class YoloSegmentationRuntime(context: Context, private val modelFile: File, private val labels: List<String>) : AutoCloseable {
    private val appContext = context.applicationContext
    private val environment = OrtEnvironment.getEnvironment()
    private var session: OrtSession
    var executionProvider: String = "CPU"
        private set
    private val inputName: String
    private val inputWidth: Int
    private val inputHeight: Int

    init {
        require(modelFile.isFile && modelFile.length() >= MIN_MODEL_BYTES) { "Segmentation ONNX model is missing or too small." }
        require(labels.isNotEmpty()) { "Segmentation model class list is empty." }
        val loaded = SmartProtectionSessionFactory.create(appContext, modelFile, "Smart Protection segmentation")
        session = loaded.session
        executionProvider = loaded.provider
        val input = session.inputInfo.entries.singleOrNull()
            ?: run { session.close(); error("Segmentation model must have exactly one input tensor.") }
        inputName = input.key
        val shape = (input.value.info as? TensorInfo)?.shape
            ?: run { session.close(); error("Segmentation model input is not a tensor.") }
        require(shape.size == 4 && shape[0] in setOf(1L, -1L) && shape[1] == 3L) {
            "Unsupported segmentation input shape ${shape.contentToString()}; expected NCHW RGB."
        }
        inputHeight = shape[2].takeIf { it > 0 }?.toInt() ?: DEFAULT_INPUT_SIZE
        inputWidth = shape[3].takeIf { it > 0 }?.toInt() ?: DEFAULT_INPUT_SIZE
        require(inputWidth in 64..2048 && inputHeight in 64..2048) {
            "Unsupported segmentation input resolution ${inputWidth}x${inputHeight}."
        }
    }

    fun detect(frame: Bitmap, threshold: Float, enabledCategories: Set<String>,
               categoryThresholds: Map<String, Float>): List<YoloSegmentationInstance> {
        require(frame.width > 0 && frame.height > 0)
        val pixels = preprocess(frame)
        val tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(pixels),
            longArrayOf(1, 3, inputHeight.toLong(), inputWidth.toLong()))
        try {
            val output = try {
                session.run(mapOf(inputName to tensor))
            } catch (error: OrtException) {
                if (executionProvider == "CPU") throw error
                AppDiagnostics.recordWarning(appContext, "Smart Protection", "Running accelerated segmentation",
                    "Hardware provider failed during inference; retrying on CPU",
                    "provider=$executionProvider; ${error.message.orEmpty()}")
                session.close()
                val cpuSession = SmartProtectionSessionFactory.create(appContext, modelFile,
                    "Smart Protection segmentation", forceCpu = true)
                session = cpuSession.session
                executionProvider = cpuSession.provider
                session.run(mapOf(inputName to tensor))
            }
            output.use {
                var detectionTensor: OnnxTensor? = null
                var prototypeTensor: OnnxTensor? = null
                var detectionShape: LongArray? = null
                var prototypeShape: LongArray? = null
                for (name in session.outputInfo.keys) {
                    val candidate = output.get(name).orElse(null) as? OnnxTensor ?: continue
                    when (candidate.info.shape.size) {
                        3 -> if (detectionTensor == null) { detectionTensor = candidate; detectionShape = candidate.info.shape }
                        4 -> if (prototypeTensor == null) { prototypeTensor = candidate; prototypeShape = candidate.info.shape }
                    }
                }
                val det = detectionTensor ?: error("Segmentation model has no rank-3 detection output.")
                val proto = prototypeTensor ?: error("Segmentation model has no rank-4 prototype output.")
                return YoloSegmentationDecoder(labels, inputWidth, inputHeight).decode(
                    det.floatBuffer.toFloatArray(), detectionShape ?: det.info.shape,
                    proto.floatBuffer.toFloatArray(), prototypeShape ?: proto.info.shape,
                    frame.width, frame.height, threshold, enabledCategories, categoryThresholds
                )
            }
        } finally { tensor.close() }
    }

    private fun preprocess(source: Bitmap): FloatArray {
        val scale = minOf(inputWidth.toFloat() / source.width, inputHeight.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt().coerceAtLeast(1)
        val scaledHeight = (source.height * scale).toInt().coerceAtLeast(1)
        val left = (inputWidth - scaledWidth) / 2
        val top = (inputHeight - scaledHeight) / 2
        val letterboxed = Bitmap.createBitmap(inputWidth, inputHeight, Bitmap.Config.ARGB_8888)
        try {
            Canvas(letterboxed).apply {
                drawColor(LETTERBOX_COLOR)
                drawBitmap(source, null, android.graphics.Rect(left, top, left + scaledWidth, top + scaledHeight),
                    Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
            }
            val pixels = IntArray(inputWidth * inputHeight)
            letterboxed.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)
            val planeSize = inputWidth * inputHeight
            return FloatArray(planeSize * 3).also { values ->
                for (index in pixels.indices) {
                    val color = pixels[index]
                    values[index] = Color.red(color) / 255f
                    values[planeSize + index] = Color.green(color) / 255f
                    values[planeSize * 2 + index] = Color.blue(color) / 255f
                }
            }
        } finally { letterboxed.recycle() }
    }

    private fun FloatBuffer.toFloatArray(): FloatArray = duplicate().let { buffer ->
        FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    override fun close() = session.close()

    companion object {
        private const val MIN_MODEL_BYTES = 5_000_000L
        private const val DEFAULT_INPUT_SIZE = 640
        private const val LETTERBOX_COLOR = 0xFF727272.toInt()
    }
}
