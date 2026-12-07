package com.videotagger.app.protection

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Parity with the original PuryFi extension (0.8.6.3).
 *
 * Fixtures in src/test/resources/puryfi-parity were made by tools/puryfi-parity: the extension's own pipeline
 * (stretch to 320 x 320, graph NMS) ran in Chromium on each image, and the raw candidates come from the ONNX model
 * on the identical 320 x 320 RGB bytes. The expected detections are the extension's final output.
 */
class PuryFiParityTest {
    private data class Expected(
        val channel: Int, val label: String, val score: Float,
        val box: FloatArray, val pixelBox: IntArray
    )

    private class Fixture(
        val name: String, val width: Int, val height: Int,
        val boxes: FloatArray, val scores: FloatArray, val expected: List<Expected>
    )

    private fun load(name: String): Fixture {
        val text = javaClass.classLoader!!.getResourceAsStream("puryfi-parity/$name.json")!!
            .bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        val boxes = FloatArray(PuryFiDecoder.ANCHOR_COUNT * 4)
        val scores = FloatArray(PuryFiDecoder.ANCHOR_COUNT * PuryFiDecoder.CHANNEL_COUNT)
        val candidates = json.getJSONArray("candidates")
        for (i in 0 until candidates.length()) {
            val candidate = candidates.getJSONObject(i)
            val anchor = candidate.getInt("anchor")
            val box = candidate.getJSONArray("box")
            for (k in 0 until 4) boxes[anchor * 4 + k] = box.getDouble(k).toFloat()
            val channelScores = candidate.getJSONArray("scores")
            for (k in 0 until PuryFiDecoder.CHANNEL_COUNT) {
                scores[anchor * PuryFiDecoder.CHANNEL_COUNT + k] = channelScores.getDouble(k).toFloat()
            }
        }
        val expectedJson = json.getJSONArray("expected")
        val expected = (0 until expectedJson.length()).map { i ->
            val e = expectedJson.getJSONObject(i)
            val box = e.getJSONArray("box")
            val pixel = e.getJSONArray("pixelBox")
            Expected(
                channel = e.getInt("channel"),
                label = e.getString("label"),
                score = e.getDouble("score").toFloat(),
                box = FloatArray(4) { box.getDouble(it).toFloat() },
                pixelBox = IntArray(4) { pixel.getInt(it) }
            )
        }
        return Fixture(name, json.getInt("imageWidth"), json.getInt("imageHeight"), boxes, scores, expected)
    }

    private fun fixtures() = listOf("sample_face", "collage", "gradient").map { load(it) }

    @Test
    fun decodeReproducesExtensionDetections() {
        for (fixture in fixtures()) {
            val got = PuryFiDecoder().decodeAgnostic(fixture.boxes, fixture.scores)
            assertEquals("${fixture.name}: detection count", fixture.expected.size, got.size)
            fixture.expected.zip(got).forEachIndexed { i, (want, have) ->
                val where = "${fixture.name}[$i]"
                assertEquals("$where channel", want.channel, have.channel)
                assertEquals("$where label", want.label, have.label)
                assertTrue("$where score ${have.score} vs ${want.score}", abs(have.score - want.score) < TOLERANCE)
                assertTrue("$where left", abs(have.left - want.box[0]) < TOLERANCE)
                assertTrue("$where top", abs(have.top - want.box[1]) < TOLERANCE)
                assertTrue("$where right", abs(have.right - want.box[2]) < TOLERANCE)
                assertTrue("$where bottom", abs(have.bottom - want.box[3]) < TOLERANCE)
            }
        }
    }

    @Test
    fun pixelBoxesMatchExtensionRounding() {
        for (fixture in fixtures()) {
            for (detection in PuryFiDecoder().decodeAgnostic(fixture.boxes, fixture.scores)) {
                val index = fixture.expected.indexOfFirst { it.channel == detection.channel && abs(it.score - detection.score) < TOLERANCE }
                assertTrue("${fixture.name}: no expected match for channel ${detection.channel}", index >= 0)
                assertArrayEquals(
                    "${fixture.name}[$index] pixel box",
                    fixture.expected[index].pixelBox,
                    PuryFiGeometry.pixelBox(detection.left, detection.top, detection.right, detection.bottom,
                        fixture.width, fixture.height)
                )
            }
        }
    }

    @Test
    fun channelFilterRunsAfterSuppression() {
        // The extension runs NMS over every class and only then keeps the enabled ones, so filtering first would differ.
        val subsets = listOf(setOf(12), setOf(5), setOf(12, 13), setOf(0, 1, 2, 3), PuryFiDecoder.BODY_CHANNELS)
        for (fixture in fixtures()) {
            for (subset in subsets) {
                val got = PuryFiDecoder().decodeAgnostic(fixture.boxes, fixture.scores, subset)
                val want = fixture.expected.filter { it.channel in subset }
                assertEquals("${fixture.name} subset $subset", want.map { it.channel }, got.map { it.channel })
            }
        }
    }

    @Test
    fun disabledClassStillSuppresses() {
        // Two boxes at the same place: a face (0.9) and a breast class (0.8). With only the breast class enabled, the
        // face still wins NMS, so nothing is kept. Filtering before NMS would have kept the breast box.
        val boxes = FloatArray(PuryFiDecoder.ANCHOR_COUNT * 4)
        val scores = FloatArray(PuryFiDecoder.ANCHOR_COUNT * PuryFiDecoder.CHANNEL_COUNT)
        for (anchor in 0..1) {
            boxes.fill(0.2f, anchor * 4, anchor * 4 + 4)
            boxes[anchor * 4 + 2] = 0.6f
            boxes[anchor * 4 + 3] = 0.6f
        }
        scores[12] = 0.9f // anchor 0, face_female
        scores[PuryFiDecoder.CHANNEL_COUNT + 5] = 0.8f // anchor 1, female_breast_covered
        val decoder = PuryFiDecoder()
        assertEquals(listOf(12), decoder.decodeAgnostic(boxes, scores).map { it.channel })
        assertEquals(emptyList<Int>(), decoder.decodeAgnostic(boxes, scores, setOf(5)).map { it.channel })
    }

    @Test
    fun channelNamesMatchExtensionClassTable() {
        // Extension class-table enum names, indexed 0-19 (background bundle, class table `ae`).
        val extensionNames = listOf(
            "BELLY_EXPOSED", "BELLY_COVERED", "BUTTOCKS_EXPOSED", "BUTTOCKS_COVERED",
            "FEMALE_BREAST_EXPOSED", "FEMALE_BREAST_COVERED", "FEMALE_GENITALIA_EXPOSED", "FEMALE_GENITALIA_COVERED",
            "MALE_GENITALIA_COVERED", "MALE_GENITALIA_EXPOSED", "MALE_BREAST_EXPOSED", "MALE_BREAST_COVERED",
            "FACE_FEMALE", "FACE_MALE", "FEET_COVERED", "FEET_EXPOSED",
            "ARMPITS_COVERED", "ARMPITS_EXPOSED", "ANUS_COVERED", "ANUS_EXPOSED"
        )
        assertEquals(extensionNames.map { it.lowercase() }, PuryFiDecoder.CHANNELS)
    }

    private companion object {
        const val TOLERANCE = 1e-3f
    }
}
