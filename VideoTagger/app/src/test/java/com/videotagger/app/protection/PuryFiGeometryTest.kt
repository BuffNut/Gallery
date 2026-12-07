package com.videotagger.app.protection

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Hand-computed expectations for the capture geometry. Values are in pixels or normalised as noted. */
class PuryFiGeometryTest {
    private val fit = PuryFiGeometry.RESIZE_FIT
    private val zoom = PuryFiGeometry.RESIZE_ZOOM
    private val fill = PuryFiGeometry.RESIZE_FILL

    private fun detection(left: Float, top: Float, right: Float, bottom: Float) =
        SmartProtectionDetector.Detection(label = "face", confidence = 1f, left = left, top = top, right = right, bottom = bottom)

    @Test
    fun fitCropsTheBarsAboveAndBelowAWideVideo() {
        // 16:9 video in a 1280 x 800 capture: the video fills the width and occupies 720 rows, centred.
        assertArrayEquals(intArrayOf(0, 40, 1280, 720), PuryFiGeometry.cropRegion(1280, 800, 16f / 9f, fit))
    }

    @Test
    fun fitCropsTheSidesOfATallVideo() {
        // 9:16 video in a 1280 x 720 capture: the video fills the height and occupies 405 columns, centred.
        assertArrayEquals(intArrayOf(437, 0, 405, 720), PuryFiGeometry.cropRegion(1280, 720, 9f / 16f, fit))
    }

    @Test
    fun matchingAspectsNeedNoCrop() {
        assertNull(PuryFiGeometry.cropRegion(1600, 900, 16f / 9f, fit))
    }

    @Test
    fun fillAndZoomNeverCrop() {
        assertNull(PuryFiGeometry.cropRegion(1280, 800, 16f / 9f, fill))
        assertNull(PuryFiGeometry.cropRegion(1280, 800, 16f / 9f, zoom))
    }

    @Test
    fun tinyCropsAreIgnored() {
        // Content would be 21 x 12 pixels: too small to be worth its own bitmap.
        assertNull(PuryFiGeometry.cropRegion(1000, 12, 16f / 9f, fit))
    }

    @Test
    fun fitMapsLetterboxedViewBoxesToVideo() {
        // 16:9 video in a 1600 x 1000 view: content spans rows 0.05 to 0.95 of the view.
        val mapped = PuryFiGeometry.mapToVideoFrame(listOf(detection(0.2f, 0.05f, 0.4f, 0.95f)),
            16f / 9f, 1.6f, fit).single()
        assertEquals(0.2f, mapped.left, 1e-5f)
        assertEquals(0f, mapped.top, 1e-5f)
        assertEquals(0.4f, mapped.right, 1e-5f)
        assertEquals(1f, mapped.bottom, 1e-5f)
    }

    @Test
    fun zoomMapsTheVisibleCropBackToVideo() {
        // Zoom shows the middle of a 16:9 video in a 1600 x 1000 view: the view's left and right edges are video
        // columns 0.05 and 0.95.
        val mapped = PuryFiGeometry.mapToVideoFrame(listOf(detection(0f, 0f, 1f, 1f)), 16f / 9f, 1.6f, zoom).single()
        assertEquals(0.05f, mapped.left, 1e-4f)
        assertEquals(0.95f, mapped.right, 1e-4f)
        assertEquals(0f, mapped.top, 1e-5f)
        assertEquals(1f, mapped.bottom, 1e-5f)
    }

    @Test
    fun fillLeavesBoxesUnchanged() {
        val input = listOf(detection(0.1f, 0.2f, 0.3f, 0.4f))
        assertEquals(input, PuryFiGeometry.mapToVideoFrame(input, 16f / 9f, 1.6f, fill))
    }

    @Test
    fun regionBoxesReturnToViewCoordinates() {
        // A box filling the whole 1280 x 720 crop at rows 40..760 of an 1280 x 800 view.
        val inView = PuryFiGeometry.regionToView(listOf(detection(0f, 0f, 1f, 1f)),
            intArrayOf(0, 40, 1280, 720), 1280, 800).single()
        assertEquals(0f, inView.left, 1e-6f)
        assertEquals(0.05f, inView.top, 1e-6f)
        assertEquals(1f, inView.right, 1e-6f)
        assertEquals(0.95f, inView.bottom, 1e-6f)
    }

    @Test
    fun pixelBoxRoundsUpLikeTheExtension() {
        // 0.25 x 10 = 2.5 rounds up to 3; 0.5 x 10 = 5 stays 5.
        assertArrayEquals(intArrayOf(5, 3, 10, 10), PuryFiGeometry.pixelBox(0.5f, 0.25f, 1f, 1f, 10, 10))
        // A float32 0.3 is slightly above 0.3, so 0.3 x 10 rounds up to 4, as in the extension's double arithmetic.
        assertArrayEquals(intArrayOf(4, 0, 0, 0), PuryFiGeometry.pixelBox(0.3f, 0f, 0f, 0f, 10, 10))
    }
}
