package com.videotagger.app.protection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Renders one still bitmap through the production censor shader ([SmartProtectionGpuEffect]) into an offscreen
 * EGL pbuffer and reads the result back. All GL work runs on one dedicated thread, because the EGL context
 * and the shader program belong to that thread.
 */
@UnstableApi
class SmartProtectionStillRenderer(context: Context) {
    val gpuState = SmartProtectionGpuState()
    private val appContext = context.applicationContext
    private val glExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "smart-protection-still").apply { isDaemon = true }
    }
    private val glDispatcher = glExecutor.asCoroutineDispatcher()

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglConfig: EGLConfig? = null
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var program: androidx.media3.effect.BaseGlShaderProgram? = null
    private var released = false

    /** Renders [source] with the current settings in [gpuState]. Returns an upright ARGB bitmap. */
    suspend fun render(source: Bitmap): Bitmap = withContext(glDispatcher) {
        check(!released) { "Still renderer was released" }
        renderOnGlThread(source)
    }

    /** Frees GL resources. Safe to call from any thread; the work runs on the GL thread and then shuts it down. */
    fun close() {
        if (released) return
        released = true
        glExecutor.execute { releaseOnGlThread() }
        glExecutor.shutdown()
    }

    private fun renderOnGlThread(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        ensureEgl(width, height)

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        // The censor shader reads frame textures bottom-up, the same layout the mask and custom image use.
        val uploaded = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(uploaded).drawBitmap(source, Matrix().apply { preScale(1f, -1f); postTranslate(0f, height.toFloat()) }, null)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, uploaded, 0)
        uploaded.recycle()

        val shader = program ?: SmartProtectionGpuEffect(gpuState).toGlShaderProgram(appContext, false)
            .also { program = it }
        shader.configure(width, height)
        GLES20.glViewport(0, 0, width, height)
        shader.drawFrame(textures[0], 0L)
        GLES20.glFinish()

        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        GLES20.glDeleteTextures(1, textures, 0)
        pixels.rewind()
        val raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(pixels)

        // OpenGL rows start at the bottom; flip so the bitmap is upright.
        val upright = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(upright).drawBitmap(raw, Matrix().apply { preScale(1f, -1f); postTranslate(0f, height.toFloat()) }, null)
        raw.recycle()
        return upright
    }

    private fun ensureEgl(width: Int, height: Int) {
        if (display == EGL14.EGL_NO_DISPLAY) {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "EGL initialise failed" }
            val configAttributes = intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, count, 0) && count[0] > 0) {
                "No EGL config for an offscreen ES2 surface"
            }
            eglConfig = configs[0]
            eglContext = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            check(eglContext != EGL14.EGL_NO_CONTEXT) { "EGL context creation failed" }
        }
        if (surface == EGL14.EGL_NO_SURFACE || surfaceWidth != width || surfaceHeight != height) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            surface = EGL14.eglCreatePbufferSurface(display, eglConfig, intArrayOf(
                EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "EGL pbuffer creation failed" }
            surfaceWidth = width
            surfaceHeight = height
        }
        check(EGL14.eglMakeCurrent(display, surface, surface, eglContext)) { "eglMakeCurrent failed" }
    }

    private fun releaseOnGlThread() {
        if (display == EGL14.EGL_NO_DISPLAY) return
        if (eglContext != EGL14.EGL_NO_CONTEXT && surface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(display, surface, surface, eglContext)
        }
        program?.release()
        program = null
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        surface = EGL14.EGL_NO_SURFACE
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
        eglContext = EGL14.EGL_NO_CONTEXT
        display = EGL14.EGL_NO_DISPLAY
    }
}
