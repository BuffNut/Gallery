package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import java.nio.ByteBuffer
import java.nio.ByteOrder

private val IDENTITY_MATRIX = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

/** Immutable CPU-side snapshot consumed by the Media3 render thread. */
internal data class SmartProtectionGpuFrame(
    val enabled: Boolean = false,
    val style: String = "SOLID",
    val intensity: Int = 100,
    val color: Int = android.graphics.Color.BLACK,
    val reverse: Boolean = false,
    val opacity: Int = 100,
    val customScale: Int = 100,
    val customPadding: Int = 0,
    val maskGeneration: Int = 0,
    val maskRgba: ByteArray = ByteArray(SmartProtectionGpuState.MASK_SIZE * SmartProtectionGpuState.MASK_SIZE * 4),
    val imageGeneration: Int = 0,
    val imageWidth: Int = 1,
    val imageHeight: Int = 1,
    val imageAspect: Float = 1f,
    val imageAvailable: Boolean = false,
    val imageRgba: ByteArray = byteArrayOf(0, 0, 0, 0)
)

/**
 * Shared state between the sampled-frame detector and Media3's GL thread. The decoded video frame
 * itself stays on the GPU; only a compact detection map and a user-selected image are uploaded.
 */
/** One detection result tagged with the playback position of the frame it was found in. */
/** One detection result: up to MAX_REGIONS boxes in texture space, tagged with the frame's playback position. */
internal class SmartProtectionMaskEntry(val positionMs: Long, val count: Int, val boxes: FloatArray, val info: FloatArray)

class SmartProtectionGpuState {
    @Volatile private var frame = SmartProtectionGpuFrame()
    private var maskGeneration = 0
    private var imageGeneration = 0
    private val timeline = kotlin.collections.ArrayDeque<SmartProtectionMaskEntry>()
    private val emptyMask = SmartProtectionMaskEntry(Long.MIN_VALUE, 0, FloatArray(0), FloatArray(0))

    @Synchronized fun setRenderSettings(enabled: Boolean, style: String, intensity: Int, color: Int,
        reverse: Boolean, opacity: Int, customScale: Int, customPadding: Int) {
        frame = frame.copy(enabled = enabled, style = style, intensity = intensity.coerceIn(1, 200),
            color = color, reverse = reverse, opacity = opacity.coerceIn(0, 100),
            customScale = customScale.coerceIn(50, 200), customPadding = customPadding.coerceIn(0, 40))
    }

    /**
     * [positionMs] is the playback position of the analysed frame. Untimed calls (no position) clear the
     * timeline, which is how seeks, restarts and errors remove the protection.
     */
    @Synchronized fun setDetections(detections: List<SmartProtectionDetector.Detection>, accurate: Boolean,
        frameWidth: Int = 1, frameHeight: Int = 1, positionMs: Long = Long.MIN_VALUE) {
        if (positionMs == Long.MIN_VALUE) {
            timeline.clear()
            return
        }
        val count = minOf(detections.size, MAX_REGIONS)
        val boxes = FloatArray(count * 4)
        val info = FloatArray(count * 4)
        for (i in 0 until count) {
            val detection = detections[i]
            val left = detection.left.coerceIn(0f, 1f)
            val right = detection.right.coerceIn(left + 0.001f, 1f)
            val top = detection.top.coerceIn(0f, 1f)
            val bottom = detection.bottom.coerceIn(top + 0.001f, 1f)
            // Texture rows run bottom-up, so flip the vertical range.
            boxes[i * 4] = left
            boxes[i * 4 + 1] = 1f - bottom
            boxes[i * 4 + 2] = right
            boxes[i * 4 + 3] = 1f - top
            val aspect = (((right - left) * frameWidth) / ((bottom - top) * frameHeight)).coerceIn(0.1f, 10f)
            info[i * 4] = if (accurate && detection.label == "face") 1f else 0f
            info[i * 4 + 1] = aspect
        }
        timeline.addLast(SmartProtectionMaskEntry(positionMs, count, boxes, info))
        while (timeline.size > MAX_TIMELINE) timeline.removeFirst()
    }

    /**
     * Returns the newest detection that was made at or before the frame's presentation time. A detection
     * made from a frame up to [LOOKAHEAD_MS] ahead is accepted when nothing older exists. Frames with no
     * matching detection get no boxes.
     */
    @Synchronized internal fun maskFor(presentationTimeUs: Long): SmartProtectionMaskEntry {
        val ptsMs = presentationTimeUs / 1000L
        for (i in timeline.indices.reversed()) {
            if (timeline[i].positionMs <= ptsMs) return timeline[i]
        }
        for (entry in timeline) {
            if (entry.positionMs <= ptsMs + LOOKAHEAD_MS) return entry
        }
        return emptyMask
    }

    @Synchronized fun setCustomImage(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) {
            imageGeneration++
            frame = frame.copy(imageGeneration = imageGeneration, imageWidth = 1, imageHeight = 1, imageAspect = 1f,
                imageAvailable = false, imageRgba = byteArrayOf(0, 0, 0, 0))
            return
        }
        val scale = minOf(1f, MAX_IMAGE_DIMENSION / bitmap.width.toFloat(), MAX_IMAGE_DIMENSION / bitmap.height.toFloat())
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (width == bitmap.width && height == bitmap.height) bitmap
            else Bitmap.createScaledBitmap(bitmap, width, height, true)
        val argb = IntArray(width * height)
        scaled.getPixels(argb, 0, width, 0, 0, width, height)
        if (scaled !== bitmap) scaled.recycle()
        val rgba = ByteArray(argb.size * 4)
        // Reverse rows to match OpenGL's texture origin and preserve transparent PNG pixels.
        for (y in 0 until height) for (x in 0 until width) {
            val color = argb[y * width + x]
            val index = ((height - 1 - y) * width + x) * 4
            rgba[index] = (color ushr 16).toByte()
            rgba[index + 1] = (color ushr 8).toByte()
            rgba[index + 2] = color.toByte()
            rgba[index + 3] = (color ushr 24).toByte()
        }
        imageGeneration++
        frame = frame.copy(imageGeneration = imageGeneration, imageWidth = width, imageHeight = height,
            imageAspect = width.toFloat() / height, imageAvailable = true, imageRgba = rgba)
    }

    internal fun snapshot(): SmartProtectionGpuFrame = frame

    companion object {
        const val MASK_SIZE = 256
        private const val MAX_REGIONS = 40
        private const val MAX_TIMELINE = 8
        private const val LOOKAHEAD_MS = 100L
        private const val MAX_IMAGE_DIMENSION = 1024
    }
}

@UnstableApi
@OptIn(UnstableApi::class)
class SmartProtectionGpuEffect(private val state: SmartProtectionGpuState) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        try { SmartProtectionGpuProgram(context, state, useHdr) }
        catch (failure: Exception) { throw VideoFrameProcessingException(failure) }
}

@UnstableApi
@OptIn(UnstableApi::class)
private class SmartProtectionGpuProgram(
    context: Context,
    private val state: SmartProtectionGpuState,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 3) {
    private val program = GlProgram(context, "smart_protection/shaders/censor_vertex.glsl",
        "smart_protection/shaders/censor_fragment.glsl")
    private val vertices = floatArrayOf(-1f, -1f, 0f, 1f, -1f, 1f, 0f, 1f,
        1f, -1f, 0f, 1f, 1f, 1f, 0f, 1f)
    private val textureIds = IntArray(2)
    private var textureWidth = 1
    private var textureHeight = 1
    private var uploadedImageGeneration = -1
    private var configured = false

    init {
        GLES20.glGenTextures(2, textureIds, 0)
        textureIds.forEach { texture ->
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4))
        }
        GlUtil.checkGlError()
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        textureWidth = inputWidth.coerceAtLeast(1)
        textureHeight = inputHeight.coerceAtLeast(1)
        if (!configured) {
            program.setBufferAttribute("aFramePosition", vertices, 4)
            configured = true
        }
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val snapshot = state.snapshot()
        val entry = state.maskFor(presentationTimeUs)
        if (snapshot.imageGeneration != uploadedImageGeneration) {
            uploadTexture(textureIds[1], snapshot.imageWidth, snapshot.imageHeight, snapshot.imageRgba)
            uploadedImageGeneration = snapshot.imageGeneration
        }
        program.use()
        program.setSamplerTexIdUniform("uVideo", inputTexId, 0)
        program.setSamplerTexIdUniform("uCustomImage", textureIds[1], 2)
        program.setIntUniform("uBoxCount", entry.count)
        for (i in 0 until entry.count) {
            program.setFloatsUniform("uBoxes[$i]", floatArrayOf(entry.boxes[i * 4], entry.boxes[i * 4 + 1],
                entry.boxes[i * 4 + 2], entry.boxes[i * 4 + 3]))
            program.setFloatsUniform("uBoxInfo[$i]", floatArrayOf(entry.info[i * 4], entry.info[i * 4 + 1], 0f, 0f))
        }
        program.setFloatsUniform("uTexelSize", floatArrayOf(1f / textureWidth, 1f / textureHeight))
        program.setFloatUniform("uBlockPixels", (2f + snapshot.intensity * 0.22f).coerceIn(2f, 46f))
        program.setFloatUniform("uBlurRadius", (1f + snapshot.intensity * 0.075f).coerceIn(1f, 16f))
        program.setFloatUniform("uImageAspect", snapshot.imageAspect)
        program.setFloatsUniform("uTransformationMatrix", IDENTITY_MATRIX)
        program.setFloatsUniform("uTexTransformationMatrix", IDENTITY_MATRIX)
        program.setFloatUniform("uVideoAspect", textureWidth.toFloat() / textureHeight)
        program.setFloatUniform("uImageScale", (snapshot.customScale / 100f) * (1f + snapshot.customPadding / 50f))
        program.setIntUniform("uEffect", when (snapshot.style) {
            "PIXELATE" -> 1
            "BLUR" -> 2
            "CUSTOM_IMAGE" -> if (snapshot.imageAvailable) 3 else 0
            else -> 0
        })
        val argb = snapshot.color
        program.setFloatsUniform("uSolidColor", floatArrayOf(
            ((argb ushr 16) and 0xff) / 255f, ((argb ushr 8) and 0xff) / 255f,
            (argb and 0xff) / 255f, 1f))
        program.setFloatUniform("uOpacity", snapshot.opacity / 100f)
        program.setIntUniform("uEnabled", if (snapshot.enabled) 1 else 0)
        program.setIntUniform("uReverse", if (snapshot.reverse) 1 else 0)
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun uploadTexture(textureId: Int, width: Int, height: Int, bytes: ByteArray) {
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { position(0) }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GlUtil.checkGlError()
    }

    override fun release() {
        runCatching { program.delete() }
        GLES20.glDeleteTextures(textureIds.size, textureIds, 0)
        super.release()
    }
}
