package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import com.videotagger.app.diagnostics.AppDiagnostics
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
/**
 * One detection result. Faces are drawn as boxes (and ellipses in accurate mode). Other categories keep their
 * per-pixel masks in a grid. [id] changes with each result so the GPU side uploads the grid only when it changes.
 */
internal class SmartProtectionMaskEntry(val positionMs: Long, val id: Int, val count: Int, val boxes: FloatArray,
    val info: FloatArray, val grid: ByteArray)

class SmartProtectionGpuState {
    @Volatile private var frame = SmartProtectionGpuFrame()
    private var maskGeneration = 0
    private var imageGeneration = 0
    private val timeline = kotlin.collections.ArrayDeque<SmartProtectionMaskEntry>()
    private var entryCounter = 0
    private val emptyMask = SmartProtectionMaskEntry(Long.MIN_VALUE, -1, 0, FloatArray(0), FloatArray(0),
        ByteArray(MASK_SIZE * MASK_SIZE * 4))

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
        val faces = detections.filter { it.label == "face" }.take(MAX_REGIONS)
        val others = detections.filter { it.label != "face" }
        val count = faces.size
        val boxes = FloatArray(count * 4)
        val info = FloatArray(count * 4)
        faces.forEachIndexed { i, detection ->
            // Each box is applied a few hundred ms after the frame it came from, and faces are small and move.
            // A margin around the detected face keeps it covered in that gap.
            val marginX = (detection.right - detection.left) * FACE_MARGIN
            val marginY = (detection.bottom - detection.top) * FACE_MARGIN
            val left = (detection.left - marginX).coerceIn(0f, 1f)
            val right = (detection.right + marginX).coerceIn(left + 0.001f, 1f)
            val top = (detection.top - marginY).coerceIn(0f, 1f)
            val bottom = (detection.bottom + marginY).coerceIn(top + 0.001f, 1f)
            // Texture rows run bottom-up, so flip the vertical range.
            boxes[i * 4] = left
            boxes[i * 4 + 1] = 1f - bottom
            boxes[i * 4 + 2] = right
            boxes[i * 4 + 3] = 1f - top
            val aspect = (((right - left) * frameWidth) / ((bottom - top) * frameHeight)).coerceIn(0.1f, 10f)
            info[i * 4] = if (accurate) 1f else 0f
            info[i * 4 + 1] = aspect
        }
        entryCounter++
        timeline.addLast(SmartProtectionMaskEntry(positionMs, entryCounter, count, boxes, info,
            paintGrid(others, accurate, frameWidth, frameHeight)))
        while (timeline.size > MAX_TIMELINE) timeline.removeFirst()
    }

    /** Paints per-pixel masks for non-face categories into a MASK_SIZE grid (rows bottom-up). */
    private fun paintGrid(detections: List<SmartProtectionDetector.Detection>, accurate: Boolean,
        frameWidth: Int, frameHeight: Int): ByteArray {
        val size = MASK_SIZE
        val pixels = ByteArray(size * size * 4)
        detections.take(MAX_REGIONS).forEach { detection ->
            val left = (detection.left.coerceIn(0f, 1f) * size).toInt().coerceIn(0, size - 1)
            val right = (detection.right.coerceIn(0f, 1f) * size).toInt().coerceIn(left + 1, size)
            val top = (detection.top.coerceIn(0f, 1f) * size).toInt().coerceIn(0, size - 1)
            val bottom = (detection.bottom.coerceIn(0f, 1f) * size).toInt().coerceIn(top + 1, size)
            val aspect = (((detection.right - detection.left).coerceAtLeast(0.001f) * frameWidth) /
                ((detection.bottom - detection.top).coerceAtLeast(0.001f) * frameHeight)).coerceIn(0.1f, 10f)
            val mask = detection.mask?.takeIf { accurate && it.width > 0 && it.height > 0 && it.alpha.size == it.width * it.height }
            for (y in top until bottom) for (x in left until right) {
                val localX = ((x + 0.5f - left) / (right - left)).coerceIn(0f, 1f)
                val localY = ((y + 0.5f - top) / (bottom - top)).coerceIn(0f, 1f)
                val alpha = if (mask == null) 255 else {
                    val mx = (localX * mask.width).toInt().coerceIn(0, mask.width - 1)
                    val my = (localY * mask.height).toInt().coerceIn(0, mask.height - 1)
                    mask.alpha[my * mask.width + mx].toInt() and 0xff
                }
                // GL texture row zero is the bottom row; detector coordinates start at the top.
                val index = ((size - 1 - y) * size + x) * 4
                val existingAlpha = pixels[index].toInt() and 0xff
                if (alpha >= existingAlpha) {
                    pixels[index] = alpha.toByte()
                    pixels[index + 1] = (localX * 255f).toInt().toByte()
                    pixels[index + 2] = (localY * 255f).toInt().toByte()
                    pixels[index + 3] = ((aspect / 10f) * 255f).toInt().toByte()
                }
            }
        }
        return pixels
    }

    /**
     * Returns the newest detection that was made at or before the frame's presentation time. A detection
     * made from a frame up to [LOOKAHEAD_MS] ahead is accepted when nothing older exists. Frames with no
     * matching detection get no boxes.
     */
    @Synchronized internal fun maskFor(presentationTimeUs: Long): SmartProtectionMaskEntry {
        val ptsMs = presentationTimeUs / 1000L
        for (i in timeline.indices.reversed()) {
            if (timeline[i].positionMs <= ptsMs) {
                val previous = timeline[i]
                // Between two samples, face boxes move linearly toward the next sample. Until the next sample
                // exists, the last one is held, as before.
                val next = timeline.getOrNull(i + 1) ?: return previous
                return interpolateBetween(previous, next, ptsMs)
            }
        }
        for (entry in timeline) {
            if (entry.positionMs <= ptsMs + LOOKAHEAD_MS) return entry
        }
        return emptyMask
    }

    /**
     * Moves each face box of [a] toward its best IoU match in [b] by the frame's position between the two samples.
     * Faces with no match in [b] are held at their [a] position. Body-part grids cannot be blended cheaply, so
     * they stay on [a]'s grid for the whole interval.
     */
    private fun interpolateBetween(a: SmartProtectionMaskEntry, b: SmartProtectionMaskEntry,
        ptsMs: Long): SmartProtectionMaskEntry {
        val span = b.positionMs - a.positionMs
        if (span <= 0L || a.count == 0 || b.count == 0) return a
        val t = ((ptsMs - a.positionMs).toFloat() / span).coerceIn(0f, 1f)
        val boxes = a.boxes.copyOf()
        val info = a.info.copyOf()
        val used = BooleanArray(b.count)
        for (i in 0 until a.count) {
            var best = -1
            var bestIou = 0.1f
            for (j in 0 until b.count) {
                if (used[j]) continue
                val iou = boxIou(a.boxes, i, b.boxes, j)
                if (iou >= bestIou) { bestIou = iou; best = j }
            }
            if (best < 0) continue
            used[best] = true
            for (k in 0 until 4) {
                boxes[i * 4 + k] = a.boxes[i * 4 + k] + (b.boxes[best * 4 + k] - a.boxes[i * 4 + k]) * t
                info[i * 4 + k] = a.info[i * 4 + k] + (b.info[best * 4 + k] - a.info[i * 4 + k]) * t
            }
        }
        return SmartProtectionMaskEntry(a.positionMs, a.id, a.count, boxes, info, a.grid)
    }

    private fun boxIou(a: FloatArray, ai: Int, b: FloatArray, bi: Int): Float {
        val interW = (minOf(a[ai * 4 + 2], b[bi * 4 + 2]) - maxOf(a[ai * 4], b[bi * 4])).coerceAtLeast(0f)
        val interH = (minOf(a[ai * 4 + 3], b[bi * 4 + 3]) - maxOf(a[ai * 4 + 1], b[bi * 4 + 1])).coerceAtLeast(0f)
        val inter = interW * interH
        val areaA = (a[ai * 4 + 2] - a[ai * 4]) * (a[ai * 4 + 3] - a[ai * 4 + 1])
        val areaB = (b[bi * 4 + 2] - b[bi * 4]) * (b[bi * 4 + 3] - b[bi * 4 + 1])
        val union = areaA + areaB - inter
        return if (union <= 0f) 0f else inter / union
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

        /** Extra room on each side of a face box, as a fraction of the face's width and height. */
        private const val FACE_MARGIN = 0.15f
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
    private val appContext = context.applicationContext
    private val program = GlProgram(context, "smart_protection/shaders/censor_vertex.glsl",
        "smart_protection/shaders/censor_fragment.glsl")
    private var framesDrawn = 0L
    private val missingUniforms = LinkedHashSet<String>()
    private val vertices = floatArrayOf(-1f, -1f, 0f, 1f, -1f, 1f, 0f, 1f,
        1f, -1f, 0f, 1f, 1f, 1f, 0f, 1f)
    private val textureIds = IntArray(2)
    private var textureWidth = 1
    private var textureHeight = 1
    private var uploadedImageGeneration = -1
    private var uploadedEntryId = -2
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

    /** Program currently bound by Media3 (program.use() ran first). */
    private fun currentGlProgramId(): Int {
        val id = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, id, 0)
        return id[0]
    }

    /** Skips a uniform the compiled shader does not have (optimised out or not an element). */
    private fun setVec4Direct(programId: Int, name: String, value: FloatArray) {
        val location = GLES20.glGetUniformLocation(programId, name)
        if (location >= 0) GLES20.glUniform4fv(location, 1, value, 0) else missingUniforms += name.substringBefore('[')
    }

    /**
     * Diagnostics for black output. Records the first frames and then every 300th: GL errors,
     * the centre pixel of the framebuffer that was drawn into, and uniforms the shader lacks.
     */
    private fun reportFrame(inputTexId: Int, enabled: Boolean, style: String, boxCount: Int) {
        framesDrawn++
        if (framesDrawn > 5 && framesDrawn % 300 != 0L) return
        val errors = generateSequence { GLES20.glGetError() }.takeWhile { it != GLES20.GL_NO_ERROR }
            .map { "0x%04x".format(it) }.toList()
        val pixel = ByteBuffer.allocateDirect(4)
        GLES20.glReadPixels(textureWidth / 2, textureHeight / 2, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
        val centre = (0 until 4).joinToString(",") { (pixel.get(it).toInt() and 0xff).toString() }
        // Input frame the effect received, read through a temporary framebuffer (then the previous binding is restored).
        val previousFramebuffer = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, it, 0) }[0]
        val inputFramebuffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, inputFramebuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, inputTexId, 0)
        val inputStatus = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        val inputPixel = ByteBuffer.allocateDirect(4)
        if (inputStatus == GLES20.GL_FRAMEBUFFER_COMPLETE) {
            GLES20.glReadPixels(textureWidth / 2, textureHeight / 2, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, inputPixel)
        }
        val inputCentre = (0 until 4).joinToString(",") { (inputPixel.get(it).toInt() and 0xff).toString() }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer)
        GLES20.glDeleteFramebuffers(1, intArrayOf(inputFramebuffer), 0)
        val inputErrors = generateSequence { GLES20.glGetError() }.takeWhile { it != GLES20.GL_NO_ERROR }
            .map { "0x%04x".format(it) }.toList()
        // Draw state: the vertex shader places every vertex at uTransformationMatrix * aFramePosition.
        val glProgramId = currentGlProgramId()
        val matrix = FloatArray(16)
        GLES20.glGetUniformfv(glProgramId, GLES20.glGetUniformLocation(glProgramId, "uTransformationMatrix"), matrix, 0)
        val positionLocation = GLES20.glGetAttribLocation(glProgramId, "aFramePosition")
        val positionEnabled = IntArray(1).also { GLES20.glGetVertexAttribiv(positionLocation, GLES20.GL_VERTEX_ATTRIB_ARRAY_ENABLED, it, 0) }[0]
        val viewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
        val colorMask = BooleanArray(4).also { GLES20.glGetBooleanv(GLES20.GL_COLOR_WRITEMASK, it, 0) }
        val drawState = "program=$glProgramId; matrix_diag=${matrix[0]},${matrix[5]},${matrix[10]},${matrix[15]}; " +
            "position_loc=$positionLocation; position_enabled=$positionEnabled; viewport=${viewport.joinToString("x")}; " +
            "blend=${GLES20.glIsEnabled(GLES20.GL_BLEND)}; scissor=${GLES20.glIsEnabled(GLES20.GL_SCISSOR_TEST)}; " +
            "colour_mask=${colorMask.joinToString(",")}"
        AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU censor frame",
            "GPU censor frame sample",
            "frame=$framesDrawn; input_tex=$inputTexId; size=${textureWidth}x${textureHeight}; enabled=$enabled; " +
                "style=$style; boxes=$boxCount; centre_rgba=$centre; gl_errors=${errors.ifEmpty { listOf("none") }.joinToString(",")}; " +
                "input_status=0x${inputStatus.toString(16)}; input_centre_rgba=$inputCentre; input_gl_errors=${inputErrors.ifEmpty { listOf("none") }.joinToString(",")}; " +
                "previous_fbo=$previousFramebuffer; $drawState; " +
                "missing_uniforms=${missingUniforms.joinToString(",").ifEmpty { "none" }}")
    }

    private var lastEntryLogMs = 0L

    /**
     * Diagnostics for detections on screen. Logs, at most every 2 s, the frames drawn with a detection entry:
     * the frame time, the entry's time, its box count and how many mask cells it paints.
     */
    private fun reportEntry(entry: SmartProtectionMaskEntry, presentationTimeUs: Long) {
        val now = System.currentTimeMillis()
        if (now - lastEntryLogMs < 2_000L) return
        lastEntryLogMs = now
        val painted = (0 until entry.grid.size / 4).count { entry.grid[it * 4] != 0.toByte() }
        AppDiagnostics.recordInformation(appContext, "Smart Protection", "GPU censor entry",
            "A detection is applied to a drawn frame",
            "frame_pts_ms=${presentationTimeUs / 1000L}; entry_pos_ms=${entry.positionMs}; boxes=${entry.count}; " +
                "mask_cells=$painted; entry_id=${entry.id}; " +
                "box0_permille_lrbt=" + (if (entry.count > 0) (0 until 4).joinToString(",") {
                    (entry.boxes[it] * 1000f).toInt().toString()
                } else "none"))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val snapshot = state.snapshot()
        val entry = state.maskFor(presentationTimeUs)
        if (entry.id >= 0) reportEntry(entry, presentationTimeUs)
        if (entry.id != uploadedEntryId) {
            uploadTexture(textureIds[0], SmartProtectionGpuState.MASK_SIZE, SmartProtectionGpuState.MASK_SIZE, entry.grid)
            uploadedEntryId = entry.id
        }
        if (snapshot.imageGeneration != uploadedImageGeneration) {
            uploadTexture(textureIds[1], snapshot.imageWidth, snapshot.imageHeight, snapshot.imageRgba)
            uploadedImageGeneration = snapshot.imageGeneration
        }
        program.use()
        program.setSamplerTexIdUniform("uVideo", inputTexId, 0)
        program.setSamplerTexIdUniform("uDetectionMap", textureIds[0], 1)
        program.setSamplerTexIdUniform("uCustomImage", textureIds[1], 2)
        program.setIntUniform("uBoxCount", entry.count)
        // Array elements are set directly on the bound program: Media3's name map does not contain
        // every element (uBoxes[i]), so its setter threw a NullPointerException mid-playback.
        val glProgramId = currentGlProgramId()
        for (i in 0 until entry.count) {
            setVec4Direct(glProgramId, "uBoxes[$i]", floatArrayOf(entry.boxes[i * 4], entry.boxes[i * 4 + 1],
                entry.boxes[i * 4 + 2], entry.boxes[i * 4 + 3]))
            setVec4Direct(glProgramId, "uBoxInfo[$i]", floatArrayOf(entry.info[i * 4], entry.info[i * 4 + 1], 0f, 0f))
        }
        program.setFloatsUniform("uTexelSize", floatArrayOf(1f / textureWidth, 1f / textureHeight))
        program.setFloatUniform("uBlockPixels", (2f + snapshot.intensity * 0.22f).coerceIn(2f, 46f))
        program.setFloatUniform("uBlurRadius", (1f + snapshot.intensity * 0.075f).coerceIn(1f, 16f))
        program.setFloatUniform("uImageAspect", snapshot.imageAspect)
        // Matrices stay on Media3's setter: the direct call left uTransformationMatrix at zero,
        // which collapsed every vertex and drew nothing (black output).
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
        reportFrame(inputTexId, snapshot.enabled, snapshot.style, entry.count)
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
