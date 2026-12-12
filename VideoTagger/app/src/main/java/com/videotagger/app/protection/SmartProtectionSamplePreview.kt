package com.videotagger.app.protection

import com.videotagger.app.data.activeCensorIntensity

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.videotagger.app.data.PlayerPreferencesEntity
import com.videotagger.app.applySmartProtectionTuning
import com.videotagger.app.smartProtectionCategories
import com.videotagger.app.smartProtectionCategoryThresholds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

private const val SAMPLE_ASSET = "smart_protection/sample_face.jpg"
private const val MAX_SAMPLE_DIMENSION = 1024

/**
 * Settings preview for Smart Protection. It uses only the bundled sample photo, runs the real detector on it once
 * per detection setting, and draws the result with the production censor shader. Changing a censor setting only
 * repeats the draw step.
 */
@UnstableApi
@Composable
fun SmartProtectionSamplePreview(preferences: PlayerPreferencesEntity, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val renderer = remember { SmartProtectionStillRenderer(context) }
    DisposableEffect(renderer) { onDispose { renderer.close() } }

    val sample by produceState<Bitmap?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { decodeBundledSample(context) }
    }

    val enabledCategories = preferences.smartProtectionCategories()
    val thresholds = preferences.smartProtectionCategoryThresholds()
    val usesCustomImage = preferences.smartProtectionCensorStyle == "CUSTOM_IMAGE" &&
        preferences.smartProtectionCustomImagePath.isNotBlank()
    val customImage by produceState<Bitmap?>(initialValue = null, usesCustomImage, preferences.smartProtectionCustomImagePath) {
        value = if (usesCustomImage) withContext(Dispatchers.IO) {
            runCatching { decodeBitmapFromBytes(File(preferences.smartProtectionCustomImagePath).readBytes(), 1024) }.getOrNull()
        } else null
    }

    // Detection is the expensive step, so it only reruns when a detection setting changes.
    var detections by remember { mutableStateOf<List<SmartProtectionDetector.Detection>?>(null) }
    var detectionError by remember { mutableStateOf<String?>(null) }
    val detectionKey = listOf(preferences.smartProtectionConfidence, enabledCategories, thresholds, preferences.smartProtectionFaceDetector)
    LaunchedEffect(sample, detectionKey) {
        val bitmap = sample ?: return@LaunchedEffect
        detections = null
        detectionError = null
        preferences.applySmartProtectionTuning()
        try {
            detections = SmartProtectionDetector.shared(context).detect(bitmap, preferences.smartProtectionConfidence,
                enabledCategories, thresholds).detections
        } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            detectionError = failure.message ?: "Detection failed"
        }
    }

    // Every censor setting, including the ones not saved yet, is applied immediately.
    var rendered by remember { mutableStateOf<Bitmap?>(null) }
    var renderError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sample, detections, preferences, customImage) {
        val bitmap = sample ?: return@LaunchedEffect
        val found = detections ?: return@LaunchedEffect
        val gpu = renderer.gpuState
        gpu.setRenderSettings(
            enabled = preferences.smartProtectionEnabled,
            style = preferences.smartProtectionCensorStyle,
            intensity = preferences.activeCensorIntensity(),
            color = preferences.smartProtectionCensorColor,
            reverse = preferences.smartProtectionReverseMode,
            borderEnabled = preferences.smartProtectionBorderEnabled,
            borderColor = preferences.smartProtectionBorderColor,
            borderPixels = preferences.smartProtectionBorderWidth,
            opacity = preferences.smartProtectionCustomImageOpacity,
            customScale = preferences.smartProtectionCustomImageScale,
            customPadding = preferences.smartProtectionCustomImagePadding,
            fitMode = preferences.smartProtectionCustomImageFit,
            autoRotate = preferences.smartProtectionCustomImageAutoRotate
        )
        gpu.setCustomImage(customImage)
        gpu.setDetections(found, preferences.smartProtectionAreaMode == "ACCURATE", bitmap.width, bitmap.height, 0L)
        try {
            val output = renderer.render(bitmap)
            val previous = rendered
            rendered = output
            renderError = null
            previous?.takeIf { !it.isRecycled }?.recycle()
        } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            renderError = failure.message ?: "Preview could not be drawn"
        }
    }

    Surface(modifier = modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
            val shown = rendered
            when {
                renderError != null || detectionError != null -> Text(
                    "Preview unavailable: ${renderError ?: detectionError}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center)
                shown != null -> Image(shown.asImageBitmap(), "Smart Protection sample preview",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else -> CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            }
        }
    }

    if (detections?.isEmpty() == true && preferences.smartProtectionEnabled) {
        Text("No regions were found in the sample with the current detection settings.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
    }

    DisposableEffect(Unit) {
        onDispose { rendered?.takeIf { !it.isRecycled }?.recycle() }
    }
}

private fun decodeBundledSample(context: Context): Bitmap? = runCatching {
    val bytes = context.assets.open(SAMPLE_ASSET).use { it.readBytes() }
    decodeBitmapFromBytes(bytes, MAX_SAMPLE_DIMENSION)
}.getOrNull()

private fun decodeBitmapFromBytes(bytes: ByteArray, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxDimension) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}
