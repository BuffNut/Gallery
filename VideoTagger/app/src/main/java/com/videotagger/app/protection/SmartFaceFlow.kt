package com.videotagger.app.protection

import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.video.DISOpticalFlow

/**
 * Dense optical flow between two consecutive grey frames, using OpenCV's DIS optical flow (ultrafast preset).
 * Frames are small (see FLOW_WIDTH in the GPU effect), so this runs once per displayed frame.
 */
internal class SmartFaceFlow {
    private var dis: DISOpticalFlow? = null
    private val openCvLoaded by lazy { OpenCVLoader.initLocal() }

    /**
     * Flow from [before] to [after] (8-bit grey, [w] x [h], rows top to bottom). Returns dx, dy per pixel, interleaved,
     * in grid pixels: content at (x, y) in [before] is at (x + dx, y + dy) in [after].
     * Throws if OpenCV is not available.
     */
    fun estimate(before: ByteArray, after: ByteArray, w: Int, h: Int): FloatArray {
        check(openCvLoaded) { "OpenCV did not load" }
        val tracker = dis ?: DISOpticalFlow.create(DISOpticalFlow.PRESET_ULTRAFAST).also { dis = it }
        val first = Mat(h, w, CvType.CV_8UC1)
        val second = Mat(h, w, CvType.CV_8UC1)
        val out = Mat()
        try {
            first.put(0, 0, before)
            second.put(0, 0, after)
            tracker.calc(first, second, out)
            val field = FloatArray(w * h * 2)
            out.get(0, 0, field)
            return field
        } finally {
            first.release()
            second.release()
            out.release()
        }
    }
}
