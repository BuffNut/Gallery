package com.videotagger.app.protection

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** A source-frame crop sampled at the model mask resolution, binary alpha in row-major order. */
data class YoloInstanceMask(val left: Int, val top: Int, val width: Int, val height: Int, val alpha: ByteArray)

/** A YOLO segmentation candidate after class filtering, NMS and prototype reconstruction. */
data class YoloSegmentationInstance(
    val label: String,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val mask: YoloInstanceMask
)

/**
 * Decoder for the raw Ultralytics YOLO11-seg ONNX head: a rank-3 detection tensor containing
 * xywh, class scores and mask coefficients plus a rank-4 prototype tensor. Names, orientations,
 * candidate count and coefficient count are supplied from the ONNX session at runtime rather
 * than fixed to a particular n/s/m export.
 *
 * This class does not choose or download a model. The checked-in NSFW model is detection-only and
 * cannot produce prototypes; callers must provide a compatible segmentation export.
 */
class YoloSegmentationDecoder(
    private val labels: List<String>,
    private val inputWidth: Int,
    private val inputHeight: Int,
    private val maskThreshold: Float = 0.5f,
    private val iouThreshold: Float = 0.45f,
    private val maxInstances: Int = 12,
    private val prototypeChannelsFirst: Boolean? = null
) {
    fun decode(
        detectionValues: FloatArray,
        detectionShape: LongArray,
        prototypeValues: FloatArray,
        prototypeShape: LongArray,
        sourceWidth: Int,
        sourceHeight: Int,
        confidenceThreshold: Float,
        enabledCategories: Set<String>,
        categoryThresholds: Map<String, Float> = emptyMap()
    ): List<YoloSegmentationInstance> {
        require(labels.isNotEmpty() && inputWidth > 0 && inputHeight > 0 && sourceWidth > 0 && sourceHeight > 0)
        val proto = prototypeLayout(prototypeShape)
        require(product(prototypeShape) == prototypeValues.size.toLong()) { "Prototype tensor data does not match its shape." }
        require(product(detectionShape) == detectionValues.size.toLong()) { "Detection tensor data does not match its shape." }
        val det = detectionLayout(detectionShape, proto.channels)
        require(det.channels == 4 + labels.size + proto.channels) {
            "Segmentation head has ${det.channels} channels, expected 4 box + ${labels.size} classes + ${proto.channels} masks."
        }

        val scale = min(inputWidth.toFloat() / sourceWidth, inputHeight.toFloat() / sourceHeight)
        val padX = (inputWidth - sourceWidth * scale) / 2f
        val padY = (inputHeight - sourceHeight * scale) / 2f
        val candidates = ArrayList<Candidate>()
        val threshold = confidenceThreshold.coerceIn(0.01f, 0.99f)
        for (index in 0 until det.count) {
            var classIndex = -1
            var score = Float.NEGATIVE_INFINITY
            for (classId in labels.indices) {
                val value = detectionValues[det.index(4 + classId, index)]
                if (value.isFinite() && value > score) { classIndex = classId; score = value }
            }
            if (classIndex < 0 || labels[classIndex] !in enabledCategories) continue
            val labelThreshold = (categoryThresholds[labels[classIndex]] ?: threshold).coerceIn(0.01f, 0.99f)
            if (score < labelThreshold) continue
            val centerX = detectionValues[det.index(0, index)]
            val centerY = detectionValues[det.index(1, index)]
            val boxWidth = detectionValues[det.index(2, index)]
            val boxHeight = detectionValues[det.index(3, index)]
            if (!centerX.isFinite() || !centerY.isFinite() || !boxWidth.isFinite() || !boxHeight.isFinite() ||
                boxWidth <= 0f || boxHeight <= 0f) continue
            val left = ((centerX - boxWidth / 2f - padX) / scale / sourceWidth).coerceIn(0f, 1f)
            val top = ((centerY - boxHeight / 2f - padY) / scale / sourceHeight).coerceIn(0f, 1f)
            val right = ((centerX + boxWidth / 2f - padX) / scale / sourceWidth).coerceIn(0f, 1f)
            val bottom = ((centerY + boxHeight / 2f - padY) / scale / sourceHeight).coerceIn(0f, 1f)
            if (right <= left || bottom <= top) continue
            val coefficients = FloatArray(proto.channels) { coefficient ->
                detectionValues[det.index(4 + labels.size + coefficient, index)]
            }
            if (coefficients.any { !it.isFinite() }) continue
            candidates += Candidate(classIndex, score, left, top, right, bottom, coefficients)
        }

        val selected = nonMaximumSuppression(candidates.sortedByDescending { it.score }.take(MAX_NMS_CANDIDATES))
            .take(maxInstances.coerceIn(1, 40))
        return selected.mapNotNull { candidate ->
            val mask = reconstructMask(candidate, proto, prototypeValues, sourceWidth, sourceHeight, scale, padX, padY)
                ?: return@mapNotNull null
            YoloSegmentationInstance(labels[candidate.classIndex], candidate.score,
                candidate.left, candidate.top, candidate.right, candidate.bottom, mask)
        }
    }

    private fun reconstructMask(
        candidate: Candidate,
        proto: ProtoLayout,
        values: FloatArray,
        sourceWidth: Int,
        sourceHeight: Int,
        scale: Float,
        padX: Float,
        padY: Float
    ): YoloInstanceMask? {
        val left = floor(candidate.left * sourceWidth).toInt().coerceIn(0, sourceWidth - 1)
        val top = floor(candidate.top * sourceHeight).toInt().coerceIn(0, sourceHeight - 1)
        val right = floor(candidate.right * sourceWidth).toInt().coerceIn(left + 1, sourceWidth)
        val bottom = floor(candidate.bottom * sourceHeight).toInt().coerceIn(top + 1, sourceHeight)
        val cropWidth = right - left
        val cropHeight = bottom - top
        val modelBoxWidth = cropWidth * scale
        val modelBoxHeight = cropHeight * scale
        val width = (modelBoxWidth / inputWidth * proto.width).toInt().coerceIn(1, proto.width)
        val height = (modelBoxHeight / inputHeight * proto.height).toInt().coerceIn(1, proto.height)
        val pixelCount = width.toLong() * height
        if (pixelCount <= 0 || pixelCount > MAX_MASK_PIXELS) return null
        val alpha = ByteArray(pixelCount.toInt())
        for (y in 0 until height) {
            val sourceY = top + (y + 0.5f) * cropHeight / height
            val modelY = (sourceY * scale + padY).coerceIn(0f, inputHeight - 0.001f)
            val protoY = (modelY / inputHeight * proto.height - 0.5f).coerceIn(0f, (proto.height - 1).toFloat())
            val y0 = floor(protoY).toInt()
            val y1 = min(y0 + 1, proto.height - 1)
            val fy = protoY - y0
            for (x in 0 until width) {
                val sourceX = left + (x + 0.5f) * cropWidth / width
                val modelX = (sourceX * scale + padX).coerceIn(0f, inputWidth - 0.001f)
                val protoX = (modelX / inputWidth * proto.width - 0.5f).coerceIn(0f, (proto.width - 1).toFloat())
                val x0 = floor(protoX).toInt()
                val x1 = min(x0 + 1, proto.width - 1)
                val fx = protoX - x0
                var logit = 0f
                for (channel in 0 until proto.channels) {
                    val topValue = values[proto.index(channel, y0, x0)] * (1f - fx) + values[proto.index(channel, y0, x1)] * fx
                    val bottomValue = values[proto.index(channel, y1, x0)] * (1f - fx) + values[proto.index(channel, y1, x1)] * fx
                    val value = topValue * (1f - fy) + bottomValue * fy
                    logit += candidate.coefficients[channel] * value
                }
                val probability = if (logit >= 0f) 1f / (1f + exp(-logit)) else {
                    val exponent = exp(logit); exponent / (1f + exponent)
                }
                if (probability >= maskThreshold) alpha[y * width + x] = 0xff.toByte()
            }
        }
        if (alpha.none { it != 0.toByte() }) return null
        return YoloInstanceMask(left, top, width, height, alpha)
    }

    private fun nonMaximumSuppression(items: List<Candidate>): List<Candidate> {
        val kept = ArrayList<Candidate>()
        items.sortedByDescending { it.score }.forEach { candidate ->
            if (kept.none { it.classIndex == candidate.classIndex && iou(it, candidate) > iouThreshold }) kept += candidate
        }
        return kept
    }

    private fun iou(a: Candidate, b: Candidate): Float {
        val overlap = max(0f, min(a.right, b.right) - max(a.left, b.left)) *
            max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        return overlap / (areaA + areaB - overlap).coerceAtLeast(1e-8f)
    }

    private fun detectionLayout(shape: LongArray, maskChannels: Int): DetectionLayout {
        require(shape.size == 3 && shape[0] == 1L) { "Expected a single-image rank-3 detection tensor; got ${shape.contentToString()}." }
        val first = shape[1].toIntOrNull() ?: error("Invalid detection tensor dimensions.")
        val second = shape[2].toIntOrNull() ?: error("Invalid detection tensor dimensions.")
        val expectedChannels = 4 + labels.size + maskChannels
        return when {
            first == expectedChannels && second > first -> DetectionLayout(first, second, channelsFirst = true)
            second == expectedChannels && first > second -> DetectionLayout(second, first, channelsFirst = false)
            else -> error("Could not identify detection channels in ${shape.contentToString()} (expected $expectedChannels).")
        }
    }

    private fun prototypeLayout(shape: LongArray): ProtoLayout {
        require(shape.size == 4 && shape[0] == 1L) { "Expected a single-image rank-4 prototype tensor; got ${shape.contentToString()}." }
        val dims = shape.drop(1).map { it.toIntOrNull() ?: error("Invalid prototype dimensions.") }
        val candidates = listOf(
            ProtoLayout(dims[0], dims[2], dims[1], channelsFirst = true),
            ProtoLayout(dims[2], dims[0], dims[1], channelsFirst = false)
        ).filter { it.channels in 1..MAX_MASK_CHANNELS && it.width > 1 && it.height > 1 &&
            it.channels < min(it.width, it.height) }
        if (prototypeChannelsFirst != null) return candidates.firstOrNull { it.channelsFirst == prototypeChannelsFirst }
            ?: error("Configured prototype channel order does not match ${shape.contentToString()}.")
        return candidates.singleOrNull()
            ?: error("Prototype tensor layout is ambiguous or unsupported: ${shape.contentToString()}; provide its channel order from model metadata.")
    }

    private fun product(shape: LongArray): Long {
        require(shape.isNotEmpty() && shape.all { it > 0 }) { "Tensor has dynamic or invalid dimensions: ${shape.contentToString()}." }
        return shape.fold(1L) { total, dimension -> Math.multiplyExact(total, dimension) }
            .also { require(it <= MAX_TENSOR_ELEMENTS) { "Tensor exceeds the supported memory limit." } }
    }

    private data class Candidate(
        val classIndex: Int, val score: Float,
        val left: Float, val top: Float, val right: Float, val bottom: Float,
        val coefficients: FloatArray
    )

    private data class DetectionLayout(val channels: Int, val count: Int, val channelsFirst: Boolean) {
        fun index(channel: Int, candidate: Int): Int =
            if (channelsFirst) channel * count + candidate else candidate * channels + channel
    }

    private data class ProtoLayout(val channels: Int, val height: Int, val width: Int, val channelsFirst: Boolean) {
        fun index(channel: Int, y: Int, x: Int): Int =
            if (channelsFirst) (channel * height + y) * width + x else (y * width + x) * channels + channel
    }

    private fun Long.toIntOrNull(): Int? = takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()

    companion object {
        private const val MAX_MASK_CHANNELS = 512
        private const val MAX_MASK_PIXELS = 4_000_000L
        private const val MAX_TENSOR_ELEMENTS = 20_000_000L
        private const val MAX_NMS_CANDIDATES = 1000
    }
}
