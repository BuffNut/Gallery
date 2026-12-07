package com.videotagger.app.protection

/**
 * Decoder for the PuryFi detection head converted to ONNX (cut before PuryFi's NMS loop).
 *
 * Confirmed from the extension and the converted model:
 * - Input: 1 x 320 x 320 x 3, RGB, float32 in [0, 1], NHWC. Image is resized directly (no letterbox).
 * - Boxes tensor: [1, 6300, 4], normalised x1, y1, x2, y2 relative to the image.
 * - Class-probability tensor: [1, 6300, 20]; channel k is class k (see [CHANNELS]).
 *
 * Not used: the second score tensor ("Mul"); its role is unverified.
 *
 * Thresholds and NMS are parameters so they can be tuned without changing this file.
 */
class PuryFiDecoder(
    private val scoreThreshold: Float = DEFAULT_SCORE_THRESHOLD,
    private val iouThreshold: Float = DEFAULT_IOU_THRESHOLD,
    private val maxDetectionsPerChannel: Int = DEFAULT_MAX_PER_CHANNEL
) {
    init {
        require(scoreThreshold in 0f..1f) { "scoreThreshold must be in [0, 1]" }
        require(iouThreshold in 0f..1f) { "iouThreshold must be in [0, 1]" }
        require(maxDetectionsPerChannel > 0) { "maxDetectionsPerChannel must be positive" }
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
     * @param boxes flat [anchors * 4] values, row-major per anchor (x1, y1, x2, y2).
     * @param scores flat [anchors * CHANNEL_COUNT] class probabilities, row-major per anchor.
     * @param channels which channels to report; defaults to body-part channels only.
     */
    fun decode(
        boxes: FloatArray,
        scores: FloatArray,
        anchors: Int = ANCHOR_COUNT,
        channels: Set<Int> = BODY_CHANNELS,
        threshold: Float = scoreThreshold
    ): List<Detection> {
        require(boxes.size == anchors * 4) { "boxes must be $anchors x 4, got ${boxes.size}" }
        require(scores.size == anchors * CHANNEL_COUNT) { "scores must be $anchors x $CHANNEL_COUNT, got ${scores.size}" }
        require(channels.all { it in 0 until CHANNEL_COUNT }) { "channel out of range" }
        val result = ArrayList<Detection>()
        for (channel in channels.sorted()) {
            if (channel in UNSUPPORTED_CHANNELS) continue
            val candidates = ArrayList<Detection>()
            for (anchor in 0 until anchors) {
                val score = scores[anchor * CHANNEL_COUNT + channel]
                if (!score.isFinite() || score < threshold) continue
                val left = boxes[anchor * 4].coerceIn(0f, 1f)
                val top = boxes[anchor * 4 + 1].coerceIn(0f, 1f)
                val right = boxes[anchor * 4 + 2].coerceIn(0f, 1f)
                val bottom = boxes[anchor * 4 + 3].coerceIn(0f, 1f)
                if (right <= left || bottom <= top) continue
                candidates += Detection(channel, CHANNELS[channel], score, left, top, right, bottom)
            }
            result += nonMaximumSuppression(candidates)
        }
        return result
    }

    /**
     * PuryFi's own post-processing from its model graph: each anchor takes its best score over the enabled
     * channels; scores below the graph floor are dropped; then class-agnostic greedy NMS (a box is suppressed
     * when IoU exceeds [iouThreshold]); the class of a kept box is its best channel. The scores are the
     * model's "Mul" output (objectness x class).
     */
    fun decodeAgnostic(boxes: FloatArray, scores: FloatArray, channels: Set<Int>,
                       maxOutput: Int = DEFAULT_MAX_OUTPUT): List<Detection> {
        require(boxes.size == ANCHOR_COUNT * 4) { "boxes must be $ANCHOR_COUNT x 4, got ${boxes.size}" }
        require(scores.size == ANCHOR_COUNT * CHANNEL_COUNT) { "scores must be $ANCHOR_COUNT x $CHANNEL_COUNT, got ${scores.size}" }
        val candidates = ArrayList<Detection>()
        for (anchor in 0 until ANCHOR_COUNT) {
            var best = -1
            var bestScore = Float.NEGATIVE_INFINITY
            for (channel in channels) {
                val score = scores[anchor * CHANNEL_COUNT + channel]
                if (score.isFinite() && score > bestScore) { bestScore = score; best = channel }
            }
            if (best < 0 || bestScore < GRAPH_SCORE_FLOOR) continue
            val left = boxes[anchor * 4].coerceIn(0f, 1f)
            val top = boxes[anchor * 4 + 1].coerceIn(0f, 1f)
            val right = boxes[anchor * 4 + 2].coerceIn(0f, 1f)
            val bottom = boxes[anchor * 4 + 3].coerceIn(0f, 1f)
            if (right <= left || bottom <= top) continue
            candidates += Detection(best, CHANNELS[best], bestScore, left, top, right, bottom)
        }
        val kept = ArrayList<Detection>()
        for (candidate in candidates.sortedByDescending { it.score }) {
            if (kept.size >= maxOutput) break
            if (kept.none { iou(it, candidate) > iouThreshold }) kept += candidate
        }
        return kept
    }

    private fun nonMaximumSuppression(candidates: List<Detection>): List<Detection> {
        val sorted = candidates.sortedByDescending { it.score }
        val kept = ArrayList<Detection>()
        for (candidate in sorted) {
            if (kept.size >= maxDetectionsPerChannel) break
            if (kept.none { iou(it, candidate) > iouThreshold }) kept += candidate
        }
        return kept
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

        /** Default for tuning only; the real value is set per deployment and tuned on test footage. */
        const val DEFAULT_SCORE_THRESHOLD = 0.6f
        const val DEFAULT_IOU_THRESHOLD = 0.5f
        const val DEFAULT_MAX_PER_CHANNEL = 40

        /** PuryFi graph constants: NMS input score floor and maximum boxes per frame (class-agnostic). */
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

        /** Face channels: handled by the face selector, never by body detection. */
        val FACE_CHANNELS: Set<Int> = setOf(12, 13)

        /** Body-part channels: every channel except the face channels. */
        val BODY_CHANNELS: Set<Int> = (0 until CHANNEL_COUNT).toSet() - FACE_CHANNELS

        /**
         * Labels from the extension's experimental set (indices 20-25). They are not in this
         * model's output, so they are never produced. Kept here only for future compatibility.
         */
        val UNSUPPORTED_LABELS: List<String> = listOf(
            "eye", "mouth", "nipple_covered", "nipple_exposed", "hand_covered", "hand_exposed"
        )

        private val UNSUPPORTED_CHANNELS: Set<Int> = emptySet()
    }
}
