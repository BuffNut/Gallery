package com.videotagger.app.protection

/**
 * Decoder for the PuryFi detection head converted to ONNX (cut before PuryFi's NMS loop).
 *
 * Confirmed against the extension (background bundle, `$0` and `R0`/`M0` helpers) and the converted model:
 * - Input: 1 x 320 x 320 x 3, RGB, float32 in [0, 1], NHWC. The frame is stretched to 320 x 320 (no letterbox).
 * - Boxes tensor [1, 6300, 4]: normalised x1, y1, x2, y2 relative to the source image.
 * - "Mul" score tensor [1, 6300, 20]: objectness x class. This is the score PuryFi's own NMS uses.
 * - Channel k is class k (see [CHANNELS]); the extension's class table agrees with this order.
 *
 * Order of operations, matching the extension: NMS runs over all 20 channels, then the result is filtered to the
 * channels the user enabled. Filtering first would let a suppressed-by-disabled-class box survive, which the
 * extension never shows.
 *
 * Thresholds are parameters so they can be tuned without changing this file.
 */
class PuryFiDecoder(
    private val iouThreshold: Float = DEFAULT_IOU_THRESHOLD
) {
    init {
        require(iouThreshold in 0f..1f) { "iouThreshold must be in [0, 1]" }
    }

    data class Detection(
        val channel: Int,
        val label: String,
        val score: Float,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    /**
     * PuryFi's post-processing from its model graph, in the extension's order:
     * 1. each anchor takes its best score over all channels and the argmax channel as its class;
     * 2. anchors whose best score is below [GRAPH_SCORE_FLOOR] are dropped;
     * 3. class-agnostic greedy NMS: a box is suppressed when its IoU with a kept box exceeds [iouThreshold];
     * 4. at most [maxOutput] boxes survive (the graph's max_output_size);
     * 5. only then, keep the boxes whose channel is in [keepChannels].
     *
     * Boxes are returned as the graph gives them: normalised xyxy, not clamped, not dropped for zero area.
     * The extension does not clamp either, and clipping happens when the box is drawn.
     *
     * @param boxes flat [anchors * 4] normalised x1, y1, x2, y2.
     * @param scores flat [anchors * CHANNEL_COUNT] "Mul" scores, row-major per anchor.
     */
    fun decodeAgnostic(boxes: FloatArray, scores: FloatArray, keepChannels: Set<Int> = ALL_CHANNELS,
                       maxOutput: Int = DEFAULT_MAX_OUTPUT): List<Detection> {
        require(boxes.size == ANCHOR_COUNT * 4) { "boxes must be $ANCHOR_COUNT x 4, got ${boxes.size}" }
        require(scores.size == ANCHOR_COUNT * CHANNEL_COUNT) { "scores must be $ANCHOR_COUNT x $CHANNEL_COUNT, got ${scores.size}" }
        // Primitive arrays and one sort over packed keys (score bits, then lower anchor first on ties),
        // so the same boxes are kept as the object-based version, with fewer allocations per frame.
        val keys = LongArray(ANCHOR_COUNT)
        val bestChannel = IntArray(ANCHOR_COUNT)
        val bestScore = FloatArray(ANCHOR_COUNT)
        var count = 0
        for (anchor in 0 until ANCHOR_COUNT) {
            val base = anchor * CHANNEL_COUNT
            var best = -1
            var top = Float.NEGATIVE_INFINITY
            for (channel in 0 until CHANNEL_COUNT) {
                val score = scores[base + channel]
                if (score.isFinite() && score > top) { top = score; best = channel }
            }
            if (best < 0 || top < GRAPH_SCORE_FLOOR) continue
            bestChannel[anchor] = best
            bestScore[anchor] = top
            keys[count++] = (java.lang.Float.floatToIntBits(top).toLong() shl 32) or (ANCHOR_COUNT - anchor).toLong()
        }
        java.util.Arrays.sort(keys, 0, count)
        val keptAnchors = IntArray(maxOutput)
        var keptCount = 0
        for (i in count - 1 downTo 0) {
            if (keptCount >= maxOutput) break
            val anchor = ANCHOR_COUNT - (keys[i] and 0xFFFFFFFFL).toInt()
            var suppressed = false
            for (k in 0 until keptCount) {
                if (boxIou(boxes, anchor, keptAnchors[k]) > iouThreshold) { suppressed = true; break }
            }
            if (!suppressed) keptAnchors[keptCount++] = anchor
        }
        val kept = ArrayList<Detection>(keptCount)
        for (k in 0 until keptCount) {
            val anchor = keptAnchors[k]
            val channel = bestChannel[anchor]
            if (channel !in keepChannels) continue
            kept += Detection(channel, CHANNELS[channel], bestScore[anchor],
                boxes[anchor * 4], boxes[anchor * 4 + 1], boxes[anchor * 4 + 2], boxes[anchor * 4 + 3])
        }
        return kept
    }

    private fun boxIou(boxes: FloatArray, a: Int, b: Int): Float {
        val ax1 = boxes[a * 4]; val ay1 = boxes[a * 4 + 1]; val ax2 = boxes[a * 4 + 2]; val ay2 = boxes[a * 4 + 3]
        val bx1 = boxes[b * 4]; val by1 = boxes[b * 4 + 1]; val bx2 = boxes[b * 4 + 2]; val by2 = boxes[b * 4 + 3]
        val interWidth = (minOf(ax2, bx2) - maxOf(ax1, bx1)).coerceAtLeast(0f)
        val interHeight = (minOf(ay2, by2) - maxOf(ay1, by1)).coerceAtLeast(0f)
        val inter = interWidth * interHeight
        val union = (ax2 - ax1) * (ay2 - ay1) + (bx2 - bx1) * (by2 - by1) - inter
        return if (union <= 0f) 0f else inter / union
    }

    private fun iou(a: Detection, b: Detection): Float {
        val interWidth = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0f)
        val interHeight = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0f)
        val inter = interWidth * interHeight
        val union = (a.right - a.left) * (a.bottom - a.top) + (b.right - b.left) * (b.bottom - b.top) - inter
        return if (union <= 0f) 0f else inter / union
    }

    companion object {
        const val INPUT_SIZE = 320
        const val ANCHOR_COUNT = 6300
        const val CHANNEL_COUNT = 20

        /** Default for NMS suppression, from the graph's iou_threshold constant. */
        const val DEFAULT_IOU_THRESHOLD = 0.5f

        /** Graph constants: NMS input score floor and maximum boxes per frame (class-agnostic). */
        const val GRAPH_SCORE_FLOOR = 0.4f
        const val DEFAULT_MAX_OUTPUT = 100

        /** Channel index -> label, from the extension's class-index table (indices 0-19). */
        val CHANNELS: List<String> = listOf(
            "belly_exposed", "belly_covered",
            "buttocks_exposed", "buttocks_covered",
            "female_breast_exposed", "female_breast_covered",
            "female_genitalia_exposed", "female_genitalia_covered",
            "male_genitalia_covered", "male_genitalia_exposed",
            "male_breast_exposed", "male_breast_covered",
            "face_female", "face_male",
            "feet_covered", "feet_exposed",
            "armpits_covered", "armpits_exposed",
            "anus_covered", "anus_exposed"
        )

        val ALL_CHANNELS: Set<Int> = (0 until CHANNEL_COUNT).toSet()

        /** Face channels: handled by the face selector, never by body detection. */
        val FACE_CHANNELS: Set<Int> = setOf(12, 13)

        /** Body-part channels: every channel except the face channels. */
        val BODY_CHANNELS: Set<Int> = ALL_CHANNELS - FACE_CHANNELS

        /**
         * Labels from the extension's experimental set (indices 20-25). They are not in this
         * model's output, so they are never produced. Kept here only for future compatibility.
         */
        val UNSUPPORTED_LABELS: List<String> = listOf(
            "eye", "mouth", "nipple_covered", "nipple_exposed", "hand_covered", "hand_exposed"
        )
    }
}
