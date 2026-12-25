package com.videotagger.app

import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.app.DownloadManager
import android.widget.Toast
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.webkit.WebViewCompat
import androidx.webkit.WebMessageCompat
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Bundle
import android.provider.Settings
import android.provider.DocumentsContract
import android.util.LruCache
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.view.Window
import java.security.MessageDigest
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import java.util.WeakHashMap
import java.text.DateFormat
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.room.withTransaction
import com.videotagger.app.data.FolderSourceEntity
import com.videotagger.app.data.GalleryDatabase
import com.videotagger.app.data.activeCensorIntensity
import com.videotagger.app.data.customImagePathList
import com.videotagger.app.data.withActiveCensorIntensity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.compose.material.icons.filled.Link
import com.videotagger.app.data.VideoSourceKeys
import com.videotagger.app.data.PlaybackPositionEntity
import com.videotagger.app.data.PlayerPreferencesEntity
import com.videotagger.app.data.SmartProtectionLockEntity
import com.videotagger.app.data.ShortsFilterRuleEntity
import com.videotagger.app.data.ShortsPreferencesEntity
import com.videotagger.app.data.ShortsWatchedEntity
import com.videotagger.app.data.TagEntity
import com.videotagger.app.data.VideoEntity
import com.videotagger.app.data.GalleryPreferencesEntity
import com.videotagger.app.browser.BrowserMediaRepair
import com.videotagger.app.browser.BrowserMediaRepairWorker
import com.videotagger.app.browser.YtDlpDownloadWorker
import com.videotagger.app.browser.YtDlpEngine
import com.videotagger.app.browser.YtDlpExtraction
import com.videotagger.app.browser.YtDlpFormat
import com.videotagger.app.protection.SmartProtectionDetector
import com.videotagger.app.protection.SmartProtectionTuning
import com.videotagger.app.protection.BodyDetectorKind
import com.videotagger.app.protection.PuryFiCategories
import com.videotagger.app.protection.FaceDetectorKind
import com.videotagger.app.protection.SmartProtectionGpuEffect
import com.videotagger.app.protection.SmartProtectionGpuState
import com.videotagger.app.protection.SmartProtectionModelManager
import com.videotagger.app.protection.SmartProtectionSamplePreview
import com.videotagger.app.protection.PuryFiGeometry
import com.videotagger.app.diagnostics.AppDiagnostics
import com.videotagger.app.diagnostics.DiagnosticEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.roundToInt

private data class FolderSource(val uri: Uri, val name: String)
private data class SubfolderOption(val uri: Uri, val name: String, val depth: Int, val included: Boolean)
@Composable
private fun ViewSourceDialog(url: String, onDismiss: () -> Unit, onInAppBrowser: () -> Unit,
    onExternalBrowser: () -> Unit, onOpenInApp: (String) -> Unit) {
    val context = LocalContext.current
    val appTarget = remember(url) { sourceAppFor(context, url) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("View source") },
        text = {
            Column {
                Text(url, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = onInAppBrowser, modifier = Modifier.fillMaxWidth()) { Text("In-app browser") }
                TextButton(onClick = onExternalBrowser, modifier = Modifier.fillMaxWidth()) { Text("External browser") }
                appTarget?.let { (packageName, label) ->
                    TextButton(onClick = { onOpenInApp(packageName) }, modifier = Modifier.fillMaxWidth()) { Text("Open in $label") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

/** Package names of apps that open ordinary web links, i.e. browsers. */
private fun browserPackageNames(context: Context): Set<String> =
    context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
        PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName }.toSet()

/** A non-browser app that handles this link, if one is installed. */
private fun sourceAppFor(context: Context, url: String): Pair<String, String>? {
    val browsers = browserPackageNames(context)
    val pm = context.packageManager
    val app = pm.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE),
        PackageManager.MATCH_DEFAULT_ONLY)
        .firstOrNull { it.activityInfo.packageName !in browsers && it.activityInfo.packageName != context.packageName }
        ?: return null
    return app.activityInfo.packageName to app.loadLabel(pm).toString()
}

private fun openSourceExternally(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
    (browserPackageNames(context) - context.packageName).firstOrNull()?.let { intent.setPackage(it) }
    launchSourceIntent(context, intent)
}

private fun openSourceInApp(context: Context, url: String, packageName: String) {
    launchSourceIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(packageName))
}

private fun launchSourceIntent(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this link.", Toast.LENGTH_SHORT).show()
    }
}

/** Looks up a video's source: the database, then the downloader's sources.json, then the post ID in the file name. */
private suspend fun resolveVideoSource(context: Context, entry: VideoEntry): String? = withContext(Dispatchers.IO) {
    val dao = GalleryDatabase.get(context).videoSourceDao()
    dao.get(VideoSourceKeys.forUri(entry.uri))?.let { return@withContext it.sourceUrl }
    dao.get(VideoSourceKeys.forName(entry.name))?.let { return@withContext it.sourceUrl }
    scriptSourceFor(entry) ?: rebuiltSourceFor(entry.name)
}

/** Folder videos downloaded by the script: its _xvd/sources.json next to the video. */
private fun scriptSourceFor(entry: VideoEntry): String? {
    val folder = entry.parentUri?.takeIf { it.scheme == "file" }?.path ?: return null
    val file = File(folder, "_xvd/sources.json")
    if (!file.isFile) return null
    return runCatching {
        JSONObject(file.readText()).optJSONObject("videos")?.optJSONObject(entry.name)?.optString("url")
    }.getOrNull()?.takeIf { it.startsWith("https://") }
}

/** The script names its files x_<postId>_<mediaId>.mp4, so the post link can be rebuilt from the name. */
private fun rebuiltSourceFor(fileName: String): String? =
    Regex("^x_(\\d{5,19})_").find(fileName)?.groupValues?.get(1)?.let { "https://x.com/i/status/$it" }

private data class VideoEntry(
    val name: String,
    val uri: Uri,
    val sourceUri: Uri,
    val sourceName: String,
    val modified: Long,
    val size: Long,
    val tagIds: Set<Long> = emptySet(),
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val hasAudio: Boolean? = null,
    val aspectRatio: Float? = null,
    val automaticTags: Set<String> = emptySet(),
    val parentUri: Uri? = null,
    val contentHash: String? = null,
    val mimeType: String? = null,
    val bitrate: Int? = null,
    val frameRate: Float? = null,
    val hidden: Boolean = false,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val audioBitrate: Int? = null
)

private data class VideoMetadata(
    val durationMs: Long?, val width: Int?, val height: Int?, val hasAudio: Boolean?,
    val aspectRatio: Float?, val automaticTags: Set<String>, val mimeType: String? = null,
    val bitrate: Int? = null, val frameRate: Float? = null, val videoCodec: String? = null,
    val audioCodec: String? = null, val audioBitrate: Int? = null
)
private fun VideoEntry.withMetadata(metadata: VideoMetadata): VideoEntry = copy(
    durationMs = metadata.durationMs,
    width = metadata.width,
    height = metadata.height,
    hasAudio = metadata.hasAudio,
    aspectRatio = metadata.aspectRatio,
    automaticTags = metadata.automaticTags,
    mimeType = metadata.mimeType,
    bitrate = metadata.bitrate,
    frameRate = metadata.frameRate,
    videoCodec = metadata.videoCodec,
    audioCodec = metadata.audioCodec,
    audioBitrate = metadata.audioBitrate
)
private data class TrackMetadata(val videoCodec: String?, val audioCodec: String?, val frameRate: Float?, val audioBitrate: Int?)
private data class DuplicateGroup(val size: Long, val videos: List<VideoEntry>)

private fun protectionConfigurationJson(preferences: PlayerPreferencesEntity): String = JSONObject()
    .put("smartProtectionEnabled", true)
    .put("smartProtectionConfidence", preferences.smartProtectionConfidence)
    .put("smartProtectionSamplingIntervalMs", preferences.smartProtectionSamplingIntervalMs)
    .put("smartProtectionAnusConfidence", preferences.smartProtectionAnusConfidence ?: JSONObject.NULL)
    .put("smartProtectionNudeBreastsConfidence", preferences.smartProtectionNudeBreastsConfidence ?: JSONObject.NULL)
    .put("smartProtectionNippleConfidence", preferences.smartProtectionNippleConfidence ?: JSONObject.NULL)
    .put("smartProtectionPenisConfidence", preferences.smartProtectionPenisConfidence ?: JSONObject.NULL)
    .put("smartProtectionVaginaConfidence", preferences.smartProtectionVaginaConfidence ?: JSONObject.NULL)
    .put("protectAnus", preferences.protectAnus)
    .put("protectNudeBreasts", preferences.protectNudeBreasts)
    .put("protectNipple", preferences.protectNipple)
    .put("protectPenis", preferences.protectPenis)
    .put("protectVagina", preferences.protectVagina)
    .put("protectFace", preferences.protectFace)
    .put("protectFemaleFace", preferences.protectFemaleFace)
    .put("protectMaleFace", preferences.protectMaleFace)
    .put("smartProtectionFaceDetector", preferences.smartProtectionFaceDetector)
    .put("smartProtectionPuryFiThreshold", preferences.smartProtectionPuryFiThreshold)
    .put("smartProtectionPuryFiCategories", preferences.smartProtectionPuryFiCategories)
    .put("smartProtectionFacePadding", preferences.smartProtectionFacePadding)
    .put("smartProtectionBodyPadding", preferences.smartProtectionBodyPadding)
    .put("smartProtectionBorderEnabled", preferences.smartProtectionBorderEnabled)
    .put("smartProtectionBorderColor", preferences.smartProtectionBorderColor)
    .put("smartProtectionBorderWidth", preferences.smartProtectionBorderWidth)
    .put("smartProtectionCensorStyle", preferences.smartProtectionCensorStyle)
    .put("smartProtectionAreaMode", preferences.smartProtectionAreaMode)
    .put("smartProtectionCensorIntensity", preferences.smartProtectionCensorIntensity)
    .put("smartProtectionBlurIntensity", preferences.smartProtectionBlurIntensity)
    .put("smartProtectionPixelIntensity", preferences.smartProtectionPixelIntensity)
    .put("smartProtectionCensorColor", preferences.smartProtectionCensorColor)
    .put("smartProtectionCustomImagePath", preferences.smartProtectionCustomImagePath)
    .put("smartProtectionCustomImageMode", preferences.smartProtectionCustomImageMode)
    .put("smartProtectionCustomImageFolderUri", preferences.smartProtectionCustomImageFolderUri)
    .put("smartProtectionCustomImageRotation", preferences.smartProtectionCustomImageRotation)
    .put("smartProtectionCustomImageIntervalSeconds", preferences.smartProtectionCustomImageIntervalSeconds)
    .put("smartProtectionCustomImageScale", preferences.smartProtectionCustomImageScale)
    .put("smartProtectionCustomImagePadding", preferences.smartProtectionCustomImagePadding)
    .put("smartProtectionCustomImageOpacity", preferences.smartProtectionCustomImageOpacity)
    .put("smartProtectionReverseMode", preferences.smartProtectionReverseMode)
    .toString()

private fun PlayerPreferencesEntity.withLockedProtection(lock: SmartProtectionLockEntity?): PlayerPreferencesEntity {
    if (lock?.active != true) return this
    val config = runCatching { JSONObject(lock.configurationJson) }.getOrNull()
    if (config == null) return copy(smartProtectionEnabled = true, protectAnus = true, protectNudeBreasts = true,
        protectNipple = true, protectPenis = true, protectVagina = true, protectFace = true,
        smartProtectionCensorStyle = "SOLID", smartProtectionReverseMode = false,
        smartProtectionCensorColor = android.graphics.Color.BLACK)
    fun nullableFloat(key: String, current: Float?): Float? = if (!config.has(key) || config.isNull(key)) current
        else config.optDouble(key, current?.toDouble() ?: 0.45).toFloat().coerceIn(0.01f, 0.99f)
    return copy(
        smartProtectionEnabled = true,
        smartProtectionConfidence = config.optDouble("smartProtectionConfidence", smartProtectionConfidence.toDouble()).toFloat().coerceIn(0.01f, 0.99f),
        smartProtectionSamplingIntervalMs = config.optInt("smartProtectionSamplingIntervalMs", smartProtectionSamplingIntervalMs).coerceIn(-1, 2000),
        smartProtectionAnusConfidence = nullableFloat("smartProtectionAnusConfidence", smartProtectionAnusConfidence),
        smartProtectionNudeBreastsConfidence = nullableFloat("smartProtectionNudeBreastsConfidence", smartProtectionNudeBreastsConfidence),
        smartProtectionNippleConfidence = nullableFloat("smartProtectionNippleConfidence", smartProtectionNippleConfidence),
        smartProtectionPenisConfidence = nullableFloat("smartProtectionPenisConfidence", smartProtectionPenisConfidence),
        smartProtectionVaginaConfidence = nullableFloat("smartProtectionVaginaConfidence", smartProtectionVaginaConfidence),
        protectAnus = config.optBoolean("protectAnus", protectAnus),
        protectNudeBreasts = config.optBoolean("protectNudeBreasts", protectNudeBreasts),
        protectNipple = config.optBoolean("protectNipple", protectNipple),
        protectPenis = config.optBoolean("protectPenis", protectPenis),
        protectVagina = config.optBoolean("protectVagina", protectVagina),
        protectFace = config.optBoolean("protectFace", protectFace),
        protectFemaleFace = config.optBoolean("protectFemaleFace", protectFemaleFace),
        protectMaleFace = config.optBoolean("protectMaleFace", protectMaleFace),
        smartProtectionFaceDetector = config.optString("smartProtectionFaceDetector", smartProtectionFaceDetector)
            .takeIf { it == "ML_KIT" || it == "PURYFI" } ?: "ML_KIT",
        smartProtectionPuryFiThreshold = config.optDouble("smartProtectionPuryFiThreshold", smartProtectionPuryFiThreshold.toDouble()).toFloat().coerceIn(0.01f, 1f),
        smartProtectionPuryFiCategories = PuryFiCategories.format(PuryFiCategories.parse(
            config.optString("smartProtectionPuryFiCategories", smartProtectionPuryFiCategories))),
        smartProtectionFacePadding = config.optInt("smartProtectionFacePadding", smartProtectionFacePadding).coerceIn(0, 100),
        smartProtectionBodyPadding = config.optInt("smartProtectionBodyPadding", smartProtectionBodyPadding).coerceIn(0, 100),
        smartProtectionBorderEnabled = config.optBoolean("smartProtectionBorderEnabled", smartProtectionBorderEnabled),
        smartProtectionBorderColor = config.optInt("smartProtectionBorderColor", smartProtectionBorderColor),
        smartProtectionBorderWidth = config.optInt("smartProtectionBorderWidth", smartProtectionBorderWidth).coerceIn(1, 24),
        smartProtectionCensorStyle = config.optString("smartProtectionCensorStyle", smartProtectionCensorStyle)
            .takeIf { it in setOf("SOLID", "BLUR", "PIXELATE", "CUSTOM_IMAGE") } ?: "SOLID",
        smartProtectionAreaMode = config.optString("smartProtectionAreaMode", smartProtectionAreaMode)
            .takeIf { it in setOf("BOX", "ACCURATE") } ?: "ACCURATE",
        smartProtectionCensorIntensity = config.optInt("smartProtectionCensorIntensity", smartProtectionCensorIntensity).coerceIn(1, 200),
        smartProtectionBlurIntensity = config.optInt("smartProtectionBlurIntensity", smartProtectionBlurIntensity).coerceIn(1, 200),
        smartProtectionPixelIntensity = config.optInt("smartProtectionPixelIntensity", smartProtectionPixelIntensity).coerceIn(1, 200),
        smartProtectionCensorColor = config.optInt("smartProtectionCensorColor", smartProtectionCensorColor),
        smartProtectionCustomImagePath = config.optString("smartProtectionCustomImagePath", smartProtectionCustomImagePath),
        smartProtectionCustomImageMode = "SINGLE",
        smartProtectionCustomImageFolderUri = "",
        smartProtectionCustomImageRotation = config.optString("smartProtectionCustomImageRotation", smartProtectionCustomImageRotation),
        smartProtectionCustomImageIntervalSeconds = config.optInt("smartProtectionCustomImageIntervalSeconds", smartProtectionCustomImageIntervalSeconds).coerceIn(5, 3600),
        smartProtectionCustomImageScale = config.optInt("smartProtectionCustomImageScale", smartProtectionCustomImageScale).coerceIn(25, 300),
        smartProtectionCustomImagePadding = config.optInt("smartProtectionCustomImagePadding", smartProtectionCustomImagePadding).coerceIn(0, 100),
        smartProtectionCustomImageOpacity = config.optInt("smartProtectionCustomImageOpacity", smartProtectionCustomImageOpacity).coerceIn(1, 100),
        smartProtectionReverseMode = config.optBoolean("smartProtectionReverseMode", smartProtectionReverseMode)
    )
}

private fun PlayerPreferencesEntity.preserveProtectionFrom(source: PlayerPreferencesEntity): PlayerPreferencesEntity = copy(
    brightnessSwipe = source.brightnessSwipe, volumeSwipe = source.volumeSwipe, horizontalSeek = source.horizontalSeek,
    doubleTapSeek = source.doubleTapSeek, doubleTapSeconds = source.doubleTapSeconds,
    volumeWarning = source.volumeWarning, volumeWarningThreshold = source.volumeWarningThreshold,
    disableWarningWhenHeadphones = source.disableWarningWhenHeadphones,
    playerControlVisibility = source.playerControlVisibility,
    showPlayerFileName = source.showPlayerFileName, showPlayerSourceFolder = source.showPlayerSourceFolder,
    showPlayerTags = source.showPlayerTags, showPlayerMetadata = source.showPlayerMetadata,
    showPlayerProgress = source.showPlayerProgress
)

private fun createLockPasswordHash(password: String): Pair<String, String> {
    val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
    val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 180_000, 256)
    return try {
        val hash = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP) to
            android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP)
    } finally { spec.clearPassword() }
}

private fun verifyLockPassword(password: String, lock: SmartProtectionLockEntity): Boolean = runCatching {
    val salt = android.util.Base64.decode(lock.passwordSalt, android.util.Base64.NO_WRAP)
    val expected = android.util.Base64.decode(lock.passwordHash, android.util.Base64.NO_WRAP)
    val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 180_000, 256)
    try {
        val actual = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        java.security.MessageDigest.isEqual(expected, actual)
    } finally { spec.clearPassword() }
}.getOrDefault(false)
private enum class LibraryTab { FOLDERS, SHORTS, TAGS, QUEUE, BROWSER }
private const val SCAN_METADATA_PARALLELISM = 2
private enum class OrientationFilter { ANY, PORTRAIT, LANDSCAPE, SQUARE }
private enum class AudioFilter { ANY, WITH_AUDIO, WITHOUT_AUDIO }
private enum class ResolutionFilter(val minHeight: Int) { ANY(0), HD(720), FULL_HD(1080), UHD(2160) }
private fun videoMatchesResolution(video: VideoEntry, filters: Set<ResolutionFilter>): Boolean {
    if (filters.isEmpty()) return true
    if (video.width == null || video.height == null) return false
    val shortSide = minOf(video.width, video.height)
    val longSide = max(video.width, video.height)
    return filters.any { filter -> when (filter) {
        ResolutionFilter.ANY -> true
        ResolutionFilter.UHD -> longSide >= 3840 || shortSide >= filter.minHeight
        else -> shortSide >= filter.minHeight
    } }
}
private fun videoResolutionLabel(video: VideoEntry): String? = video.width?.let { width ->
    video.height?.let { height -> "${max(width, height)}p" }
}
private fun resolutionFilterSet(serialized: String): Set<ResolutionFilter> = serialized.split('|')
    .mapNotNull { value -> ResolutionFilter.entries.firstOrNull { it.name == value } }.toSet()
private enum class AspectFilter { ANY, WIDE, STANDARD, TALL }
private const val MAX_DURATION_FILTER_SECONDS = 60 * 60L
private fun durationFilterSeconds(position: Float): Long = kotlin.math.exp(
    kotlin.math.ln(MAX_DURATION_FILTER_SECONDS.toDouble()) * position.coerceIn(0f, 1f)
).roundToLong().coerceIn(1L, MAX_DURATION_FILTER_SECONDS)
private fun formatFilterDuration(seconds: Long, isMaximum: Boolean = false): String = when {
    isMaximum && seconds >= MAX_DURATION_FILTER_SECONDS -> "60m+"
    seconds < 60 -> "${seconds}s"
    seconds % 60L == 0L -> "${seconds / 60L}m"
    else -> "%dm %02ds".format(seconds / 60L, seconds % 60L)
}
private fun constrainVideoPan(offset: Offset, scale: Float, width: Float, height: Float): Offset {
    val maxX = (width * (scale - 1f) / 2f).coerceAtLeast(0f)
    val maxY = (height * (scale - 1f) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

private enum class LibrarySort(val label: String) {
    NAME_ASC("Name · A to Z"), NAME_DESC("Name · Z to A"),
    NEWEST("Date · Newest first"), OLDEST("Date · Oldest first"),
    LARGEST("Size · Largest first"), SMALLEST("Size · Smallest first"),
    DURATION("Duration · Longest first"), RESOLUTION("Resolution · Highest first")
}

private enum class LibraryLayout { LIST, GRID }

private enum class PlayerCustomControl(val label: String, val defaultVisibility: String) {
    REPEAT("Repeat / Play Next", "ALWAYS"),
    ORIENTATION("Portrait / Landscape", "ALWAYS"),
    TAGS("Tags", "ALWAYS"),
    QUEUE("Queue", "ALWAYS"),
    PREVIOUS("Previous video", "EXPANDED"),
    NEXT("Next video", "EXPANDED"),
    FIT("Fit / Fill", "EXPANDED"),
    LOCK("Lock", "EXPANDED"),
    SPEED("Playback speed", "EXPANDED"),
    SETTINGS("Player settings", "EXPANDED")
}

private fun PlayerPreferencesEntity.controlVisibility(control: PlayerCustomControl): String =
    runCatching { JSONObject(playerControlVisibility).optString(control.name) }.getOrNull()
        ?.takeIf { it in setOf("ALWAYS", "EXPANDED", "HIDDEN") }
        ?: control.defaultVisibility

private fun PlayerPreferencesEntity.withControlVisibility(control: PlayerCustomControl, visibility: String): PlayerPreferencesEntity {
    val settings = runCatching { JSONObject(playerControlVisibility) }.getOrDefault(JSONObject())
    settings.put(control.name, visibility)
    return copy(playerControlVisibility = settings.toString())
}

private fun mediaVolumePercent(context: android.content.Context): Int {
    val audio = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    val maximum = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maximum).toInt()
}

private fun hasExternalAudioOutput(context: android.content.Context): Boolean = runCatching {
    val audio = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
        device.isSink && device.type !in setOf(
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_TELEPHONY
        )
    }
}.getOrDefault(false)

private object PlaybackScreenOnRequests {
    private data class Request(val wasAlreadySet: Boolean, val owners: MutableSet<Any> = mutableSetOf())
    private val requests = WeakHashMap<Window, Request>()

    fun update(window: Window, owner: Any, active: Boolean) = synchronized(requests) {
        if (active) {
            val request = requests.getOrPut(window) {
                Request(window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0)
            }
            request.owners.add(owner)
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            val request = requests[window] ?: return@synchronized
            request.owners.remove(owner)
            if (request.owners.isEmpty()) {
                if (request.wasAlreadySet) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                requests.remove(window)
            }
        }
    }
}

@Composable
private fun KeepScreenAwakeDuringPlayback(active: Boolean) {
    val activity = LocalContext.current as? ComponentActivity
    val window = activity?.window
    val owner = remember(window) { Any() }
    SideEffect { window?.let { PlaybackScreenOnRequests.update(it, owner, active) } }
    DisposableEffect(window, owner) {
        onDispose { window?.let { PlaybackScreenOnRequests.update(it, owner, false) } }
    }
}

@Composable
private fun rememberExternalAudioOutputConnected(): Boolean {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager }
    var connected by remember(audio) { mutableStateOf(hasExternalAudioOutput(context)) }
    DisposableEffect(audio, context) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                connected = hasExternalAudioOutput(context)
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                connected = hasExternalAudioOutput(context)
            }
        }
        audio.registerAudioDeviceCallback(callback, null)
        connected = hasExternalAudioOutput(context)
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }
    return connected
}

private fun providerSupportsTrash(context: android.content.Context, uri: Uri): Boolean {
    if (Build.VERSION.SDK_INT < 37 || uri.scheme != "content") return false
    val trashFlag = runCatching { DocumentsContract.Document::class.java.getField("FLAG_SUPPORTS_TRASH").getInt(null) }
        .getOrNull() ?: return false
    val methodAvailable = runCatching {
        DocumentsContract::class.java.getMethod("trashDocument", android.content.ContentResolver::class.java, Uri::class.java)
    }.isSuccess
    if (!methodAvailable) return false
    return runCatching {
        context.contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_FLAGS), null, null, null)?.use { cursor ->
            cursor.moveToFirst() && (cursor.getInt(0) and trashFlag) != 0
        } ?: false
    }.getOrDefault(false)
}

private object ThumbnailCache {
    private const val MAX_THUMBNAIL_DIMENSION = 480
    private val foregroundDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(3)
    private val prefetchDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val writesSinceTrim = java.util.concurrent.atomic.AtomicInteger()
    private class LoadLock {
        val mutex = kotlinx.coroutines.sync.Mutex()
        var users = 0
    }
    private val loadLocks = HashMap<String, LoadLock>()
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 24 / 1024).toInt().coerceIn(16 * 1024, 48 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }

    private fun retainLoadLock(key: String): LoadLock = synchronized(loadLocks) {
        loadLocks.getOrPut(key) { LoadLock() }.also { it.users++ }
    }

    private fun releaseLoadLock(key: String, lock: LoadLock) = synchronized(loadLocks) {
        lock.users--
        if (lock.users == 0 && loadLocks[key] === lock) loadLocks.remove(key)
    }

    private fun decodeCachedThumbnail(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_THUMBNAIL_DIMENSION) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        return fitThumbnail(decoded)
    }

    private fun fitThumbnail(bitmap: Bitmap): Bitmap {
        val largestDimension = max(bitmap.width, bitmap.height)
        if (largestDimension <= MAX_THUMBNAIL_DIMENSION) return bitmap
        val scale = MAX_THUMBNAIL_DIMENSION.toFloat() / largestDimension
        val scaled = Bitmap.createScaledBitmap(bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    suspend fun load(context: android.content.Context, video: VideoEntry, key: String, prefetchOnly: Boolean): Bitmap? =
        withContext(if (prefetchOnly) prefetchDispatcher else foregroundDispatcher) {
            val loadLock = retainLoadLock(key)
            try {
                loadLock.mutex.withLock { loadUncached(context, video, key) }
            } finally {
                releaseLoadLock(key, loadLock)
            }
        }

    private suspend fun loadUncached(context: android.content.Context, video: VideoEntry, key: String): Bitmap? {
        cache.get(key)?.let { return it }
        val directory = File(context.cacheDir, "video-thumbnails").apply { if (!exists()) mkdirs() }
        val diskFile = File(directory, "${key.sha256()}.jpg")
        if (diskFile.isFile) {
            val diskBitmap = runCatching { decodeCachedThumbnail(diskFile) }.getOrNull()
            if (diskBitmap != null) {
                diskFile.setLastModified(System.currentTimeMillis())
                cache.put(key, diskBitmap)
                return diskBitmap
            }
            diskFile.delete()
        }
        coroutineContext.ensureActive()
        val providerThumbnail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { context.contentResolver.loadThumbnail(video.uri, android.util.Size(MAX_THUMBNAIL_DIMENSION, MAX_THUMBNAIL_DIMENSION), null) }
                .getOrNull()?.let(::fitThumbnail)
        } else null
        val decoded = providerThumbnail ?: runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (video.uri.scheme == "file") retriever.setDataSource(video.uri.path!!)
                else retriever.setDataSource(context, video.uri)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val sourceWidth = if (rotation % 180 != 0) height else width
                val sourceHeight = if (rotation % 180 != 0) width else height
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && sourceWidth != null && sourceHeight != null &&
                    sourceWidth > 0 && sourceHeight > 0) {
                    val scale = minOf(1f, MAX_THUMBNAIL_DIMENSION.toFloat() / max(sourceWidth, sourceHeight))
                    retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        (sourceWidth * scale).toInt().coerceAtLeast(1), (sourceHeight * scale).toInt().coerceAtLeast(1))
                } else {
                    retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { source ->
                        val scale = minOf(1f, MAX_THUMBNAIL_DIMENSION.toFloat() / max(source.width, source.height))
                        if (scale >= 1f) source else Bitmap.createScaledBitmap(source,
                            (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true)
                            .also { if (it !== source) source.recycle() }
                    }
                }
            } finally { retriever.release() }
        }.getOrNull()?.let(::fitThumbnail)
        coroutineContext.ensureActive()
        decoded?.let { bitmap ->
            cache.put(key, bitmap)
            val temp = File(directory, "${diskFile.name}.tmp")
            runCatching {
                FileOutputStream(temp).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
                    output.fd.sync()
                }
                if (!temp.renameTo(diskFile)) temp.delete()
            }
            if (writesSinceTrim.incrementAndGet() >= 24) {
                writesSinceTrim.set(0)
                trimDiskCache(directory)
            }
        }
        return decoded
    }

    private fun trimDiskCache(directory: File) {
        val files = directory.listFiles()?.filter { it.isFile && it.extension == "jpg" } ?: return
        var total = files.sumOf { it.length() }
        if (total <= 160L * 1024 * 1024) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= 128L * 1024 * 1024) return
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun String.sha256(): String = MessageDigest.getInstance("SHA-256").digest(toByteArray())
        .joinToString("") { "%02x".format(it) }
}

class MainActivity : ComponentActivity() {
    private lateinit var database: GalleryDatabase
    private var browserDownloadReceiverRegistered = false
    private val browserDownloadReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            if (!::database.isInitialized) return
            if (intent.action == YtDlpDownloadWorker.ACTION_GALLERY_YTDLP_COMPLETE) {
                if (hasAllFilesAccess) scanVideos()
                return
            }
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id < 0) return
            val preferences = getSharedPreferences("gallery_browser", MODE_PRIVATE)
            val isOurs = preferences.getString("download_ids", "").orEmpty().split(',').any { it.toLongOrNull() == id }
            if (!isOurs) return
            lifecycleScope.launch {
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val outcome = runCatching { manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                    if (!cursor.moveToFirst()) null else cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) to
                        cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                } }.getOrNull()
                val successful = outcome?.first == DownloadManager.STATUS_SUCCESSFUL
                if (!successful) AppDiagnostics.recordWarning(this@MainActivity, "Downloads", "Completing direct browser transfer",
                    "Download did not complete successfully", contextDetails = "download_id=$id; status=${outcome?.first}; system_reason=${outcome?.second}.")
                if (successful) {
                    // Direct downloads: repair in place, only after the repaired copy has been verified.
                    val localPath = runCatching { manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) else null
                    } }.getOrNull()
                    val file = localPath?.let { Uri.parse(it).path }?.let { File(it) }
                    if (file != null && file.isFile) {
                        val repair = withContext(Dispatchers.IO) { BrowserMediaRepair.repairInPlace(file) }
                        if (repair.repaired) MediaScannerConnection.scanFile(this@MainActivity,
                            arrayOf(file.absolutePath, repair.file.absolutePath), null, null)
                        repair.reason?.let { AppDiagnostics.recordWarning(this@MainActivity, "Downloads",
                            "Checking completed browser download", "The download was kept as it was saved", it,
                            contextDetails = "download_id=$id; no media content or URL was recorded.") }
                    }
                }
                if (successful && hasAllFilesAccess) scanVideos()
            }
        }
    }
    private var sources by mutableStateOf<List<FolderSource>>(emptyList())
    private var videoItems by mutableStateOf<List<VideoEntry>>(emptyList())
    private var duplicateGroups by mutableStateOf<List<DuplicateGroup>>(emptyList())
    private var isFindingDuplicates by mutableStateOf(false)
    private var operationNotice by mutableStateOf<String?>(null)
    private var backupProgressText by mutableStateOf<String?>(null)
    private var tags by mutableStateOf<List<TagEntity>>(emptyList())
    private var playbackPositions by mutableStateOf<Map<String, Long>>(emptyMap())
    private var shortsPreferences by mutableStateOf(ShortsPreferencesEntity())
    private var shortsFilterRules by mutableStateOf<List<ShortsFilterRuleEntity>>(emptyList())
    private var watchedShorts by mutableStateOf<Set<String>>(emptySet())
    private var playerPreferences by mutableStateOf(PlayerPreferencesEntity())
    private var smartProtectionLock by mutableStateOf<SmartProtectionLockEntity?>(null)
    private var smartProtectionLockLoaded by mutableStateOf(false)
    private var smartProtectionLockMessage by mutableStateOf<String?>(null)
    private var smartProtectionLockTicker: Job? = null
    private var galleryPreferences by mutableStateOf(GalleryPreferencesEntity())
    private var isScanning by mutableStateOf(false)
    private var scannedCount by mutableIntStateOf(0)
    private var scanError by mutableStateOf<String?>(null)
    private var hasAllFilesAccess by mutableStateOf(false)
    private var playingQueue by mutableStateOf<List<VideoEntry>>(emptyList())
    private var playingIndex by mutableIntStateOf(-1)
    private var queuedVideos by mutableStateOf<List<VideoEntry>>(emptyList())
    private var isPlayingCustomQueue by mutableStateOf(false)
    private var scanJob: Job? = null
    private var scanGeneration = 0
    private var tagBackupJob: Job? = null
    private var autoBackupJob: Job? = null
    private var autoBackupReady = false
    private var restorePromptVisible by mutableStateOf(false)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
            val source = sourceFor(uri)
            if (sources.none { it.uri == uri }) {
                lifecycleScope.launch {
                    database.folderSourceDao().upsert(FolderSourceEntity(uri.toString(), source.name))
                    sources = (sources + source).distinctBy { it.uri }
                    scanVideos()
                }
            }
        }
    }

    private val protectionCensorFolderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val persisted = runCatching { contentResolver.takePersistableUriPermission(uri, flags); true }.getOrDefault(false)
            val folder = DocumentFile.fromTreeUri(this, uri)
            if (!persisted || folder?.isDirectory != true) {
                Toast.makeText(this, "Could not keep access to that image folder. Choose another folder.", Toast.LENGTH_LONG).show()
            } else {
                savePlayerPreferences(playerPreferences.copy(
                    smartProtectionCustomImageMode = "FOLDER",
                    smartProtectionCustomImageFolderUri = uri.toString(),
                    smartProtectionCensorStyle = "CUSTOM_IMAGE"
                ))
            }
        }
    }

    private val tagBackupCreator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) exportTagBackup(uri)
    }
    private val tagBackupOpener = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importTagBackup(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppDiagnostics.initialize(this)
        super.onCreate(savedInstanceState)
        BrowserMediaRepairWorker.scheduleIfNeeded(this)
        if (AppDiagnostics.consumeCrashNotice(this)) {
            Toast.makeText(this, "Gallery saved a crash report. Open Settings → Diagnostics & Crash Reports to review it.", Toast.LENGTH_LONG).show()
        }
        database = GalleryDatabase.get(this)
        lifecycleScope.launch { checkForRestorePrompt() }
        AppDiagnostics.recordInformation(this, "App", "Application startup", "Gallery started successfully")
        val downloadFilter = android.content.IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE).apply {
            addAction(YtDlpDownloadWorker.ACTION_GALLERY_YTDLP_COMPLETE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(browserDownloadReceiver, downloadFilter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else registerReceiver(browserDownloadReceiver, downloadFilter)
        browserDownloadReceiverRegistered = true
        setContent {
            val enforcedPlayerPreferences = playerPreferences.withLockedProtection(smartProtectionLock)
            val palette = galleryPaletteFor(galleryPreferences.accentName).let { if (galleryPreferences.amoledBlack) it.amoled() else it }
            CompositionLocalProvider(LocalGalleryPalette provides palette) {
            MaterialTheme(
                colorScheme = palette.colorScheme(),
                shapes = MaterialTheme.shapes.copy(
                    small = RoundedCornerShape(8.dp),
                    medium = RoundedCornerShape(12.dp),
                    large = RoundedCornerShape(16.dp),
                    extraLarge = RoundedCornerShape(20.dp)
                ),
                typography = MaterialTheme.typography.copy(
                    headlineMedium = MaterialTheme.typography.headlineMedium.copy(fontSize = 25.sp, fontWeight = FontWeight.SemiBold),
                    titleLarge = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    titleMedium = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            ) {
                val baseDensity = LocalDensity.current
                val densityScale = when (galleryPreferences.density) { "COMPACT" -> 0.92f; "SPACIOUS" -> 1.08f; else -> 1f }
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density * densityScale, baseDensity.fontScale)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        if (restorePromptVisible) RestoreBackupPrompt(
                            onRestore = { answerRestorePrompt(true) },
                            onSkip = { answerRestorePrompt(false) })
                        if (!smartProtectionLockLoaded) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                        } else {
                        LibraryScreen(
                            sources = sources,
                            videos = videoItems,
                            tags = tags,
                            isScanning = isScanning,
                            scannedCount = scannedCount,
                            scanError = scanError,
                            hasAllFilesAccess = hasAllFilesAccess,
                            onAddInternalStorage = ::addInternalStorage,
                            onAddFolder = { folderPicker.launch(null) },
                            onChooseProtectionFolder = { protectionCensorFolderPicker.launch(null) },
                            onRemoveFolder = ::removeSource,
                            onLoadSubfolders = ::loadSubfolders,
                            onSetSubfolderIncluded = ::setSubfolderIncluded,
                            onRescan = ::scanVideos,
                            onCreateTag = ::createTag,
                            onRenameTag = ::renameTag,
                            onDeleteTag = ::deleteTag,
                            onEditTags = ::editTags,
                            shortsPreferences = shortsPreferences,
                            shortsFilterRules = shortsFilterRules,
                            watchedShorts = watchedShorts,
                            playbackPositions = playbackPositions,
                            onSavePosition = ::savePlaybackPosition,
                            onMarkShortWatched = ::markShortWatched,
                            onResetShortsWatched = ::resetShortsWatched,
                            onSaveShortsPreferences = ::saveShortsPreferences,
                            onSaveShortsRule = ::saveShortsRule,
                            onClearShortsRule = ::clearShortsRule,
                            duplicateGroups = duplicateGroups,
                            isFindingDuplicates = isFindingDuplicates,
                            operationNotice = operationNotice,
                            onClearOperationNotice = { operationNotice = null },
                            onRenameVideo = ::renameVideo,
                            onMoveVideos = ::moveVideos,
                            onDeleteVideos = ::deleteVideos,
                            onTrashVideos = ::trashVideos,
                            onSetVideoHidden = ::setVideoHidden,
                            onFindDuplicates = ::findDuplicates,
                            onRequestTagBackupExport = { tagBackupCreator.launch("gallery-backup.json") },
                            onRequestTagBackupImport = { tagBackupOpener.launch(arrayOf("application/json", "text/*")) },
                            backupProgressText = backupProgressText,
                            onCancelTagBackup = ::cancelTagBackup,
                            playerPreferences = enforcedPlayerPreferences,
                            smartProtectionLock = smartProtectionLock,
                            smartProtectionLockMessage = smartProtectionLockMessage,
                            onStartProtectionLock = ::startProtectionLock,
                            onUnlockProtectionLock = ::requestProtectionUnlock,
                            onSavePlayerPreferences = ::savePlayerPreferences,
                            galleryPreferences = galleryPreferences,
                            onSaveGalleryPreferences = ::saveGalleryPreferences,
                            pendingQueue = queuedVideos,
                            onSetPendingQueue = { queuedVideos = it.distinctBy { video -> video.uri.toString() } },
                            onPlayQueue = {
                                if (queuedVideos.isNotEmpty()) {
                                    playingQueue = queuedVideos
                                    playingIndex = 0
                                    isPlayingCustomQueue = true
                                }
                            },
                            visible = playingIndex !in playingQueue.indices,
                            onPlay = { queue, index ->
                                playingQueue = queue
                                playingIndex = index
                                isPlayingCustomQueue = false
                            }
                        )
                    if (playingIndex in playingQueue.indices) {
                        InAppVideoPlayer(
                                videos = playingQueue,
                                allVideos = videoItems,
                                tags = tags,
                                startIndex = playingIndex,
                                playbackPositions = playbackPositions,
                                preferences = enforcedPlayerPreferences,
                                volumeWarningEnabled = enforcedPlayerPreferences.volumeWarning,
                                volumeWarningThreshold = enforcedPlayerPreferences.volumeWarningThreshold,
                                isCustomQueue = isPlayingCustomQueue,
                                manualQueue = queuedVideos,
                                onSetManualQueue = { queuedVideos = it.distinctBy { video -> video.uri.toString() } },
                                onPlayManualQueue = {
                                    if (queuedVideos.isNotEmpty()) {
                                        playingQueue = queuedVideos
                                        playingIndex = 0
                                        isPlayingCustomQueue = true
                                    }
                                },
                                onQueueChange = { queue, index ->
                                    if (isPlayingCustomQueue) {
                                        playingQueue = queue
                                        playingIndex = index
                                        queuedVideos = queue
                                    } else queuedVideos = queue.distinctBy { video -> video.uri.toString() }
                                },
                                onSavePosition = ::savePlaybackPosition,
                                onSavePlayerPreferences = ::savePlayerPreferences,
                                onChooseProtectionFolder = { protectionCensorFolderPicker.launch(null) },
                                onEditTags = ::editTags,
                                onCreateTag = ::createTag,
                                onClose = {
                                    playingIndex = -1
                                    if (!isPlayingCustomQueue) playingQueue = emptyList()
                                }
                            )
                        }
                    }
                }
                }
            }
            }
        }
        }
        observeDatabase()
        hasAllFilesAccess = allFilesAccessGranted()
        lifecycleScope.launch {
            ensureBrowserDownloadsSource()
            migrateLegacySourcesAndScan()
        }
    }

    private suspend fun ensureBrowserDownloadsSource() {
        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "GalleryDownloads")
        val sourceUri = Uri.fromFile(directory).toString()
        if (allFilesAccessGranted()) {
            if (!directory.exists()) directory.mkdirs()
            database.folderSourceDao().upsert(FolderSourceEntity(sourceUri, "Browser downloads"))
        } else {
            database.folderSourceDao().delete(sourceUri)
        }
        kotlinx.coroutines.delay(250)
    }

    override fun onResume() {
        super.onResume()
        if (::database.isInitialized) startProtectionLockTicker()
        val granted = allFilesAccessGranted()
        if (hasAllFilesAccess != granted) {
            hasAllFilesAccess = granted
            if (::database.isInitialized) lifecycleScope.launch {
                ensureBrowserDownloadsSource()
                sources = database.folderSourceDao().getAll().map { FolderSource(Uri.parse(it.uri), it.name) }
                scanVideos()
            }
        }
    }

    override fun onStop() {
        scheduleAutoBackup(delayMs = 0L)
        super.onStop()
    }

    override fun onPause() {
        smartProtectionLockTicker?.cancel()
        smartProtectionLockTicker = null
        super.onPause()
    }

    override fun onDestroy() {
        smartProtectionLockTicker?.cancel()
        if (browserDownloadReceiverRegistered) {
            runCatching { unregisterReceiver(browserDownloadReceiver) }
            browserDownloadReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun allFilesAccessGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    private fun addInternalStorage() {
        if (!allFilesAccessGranted()) {
            requestAllFilesAccess()
            return
        }
        val root = Environment.getExternalStorageDirectory()
        val uri = Uri.fromFile(root)
        if (sources.any { it.uri == uri }) return
        val source = FolderSource(uri, "Internal storage")
        lifecycleScope.launch {
            database.folderSourceDao().upsert(FolderSourceEntity(uri.toString(), source.name))
            sources = (sources + source).distinctBy { it.uri }
            scanVideos()
        }
    }

    private fun sourceFor(uri: Uri): FolderSource = FolderSource(
        uri = uri,
        name = if (uri.scheme == "file") File(uri.path ?: "").name.ifBlank { "Internal storage" }
            else DocumentFile.fromTreeUri(this, uri)?.name?.takeIf { it.isNotBlank() } ?: "Selected folder"
    )

    private fun loadLegacySources(): List<FolderSource> {
        val stored = getSharedPreferences("gallery_library", MODE_PRIVATE)
            .getStringSet("source_uris", emptySet()).orEmpty()
        return stored.mapNotNull { value ->
            val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return@mapNotNull null
            runCatching { sourceFor(uri) }.getOrNull()
        }.sortedBy { it.name.lowercase() }
    }

    private fun removeSource(source: FolderSource) {
        lifecycleScope.launch {
            database.folderSourceDao().delete(source.uri.toString())
            database.folderRuleDao().deleteForSource(source.uri.toString())
            database.folderPlaybackSettingsDao().delete(source.uri.toString())
            database.videoDao().markSourceUnavailable(source.uri.toString())
            sources = sources.filterNot { it.uri == source.uri }
            scanVideos()
        }
        runCatching {
            contentResolver.releasePersistableUriPermission(source.uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    private fun observeDatabase() {
        lifecycleScope.launch {
            var cleanedLockImages = false
            database.smartProtectionLockDao().observe().collect { lock ->
                smartProtectionLock = lock?.takeIf { it.active }
                smartProtectionLockLoaded = true
                smartProtectionLockMessage = null
                if (!cleanedLockImages) {
                    cleanedLockImages = true
                    val activeImagePath = lock?.takeIf { it.active }?.customImagePath.orEmpty()
                    lifecycleScope.launch(Dispatchers.IO) {
                        File(filesDir, "locked-censor").listFiles()?.filter { it.absolutePath != activeImagePath }?.forEach { stale -> stale.delete() }
                    }
                }
            }
        }
        lifecycleScope.launch {
            database.folderSourceDao().observeAll().collect { rows ->
                sources = rows.map { FolderSource(Uri.parse(it.uri), it.name) }
            }
        }
        lifecycleScope.launch {
            database.tagDao().observeAll().collect { tags = it }
        }
        lifecycleScope.launch {
            combine(database.videoDao().observeAvailable(), database.tagDao().observeAssignments()) { videoRows, assignments ->
                val tagMap = assignments.groupBy { it.videoUri }.mapValues { (_, refs) -> refs.map { it.tagId }.toSet() }
                videoRows.map { row ->
                    VideoEntry(row.name, Uri.parse(row.uri), Uri.parse(row.sourceUri), row.sourceName,
                        row.modified, row.size, tagMap[row.uri].orEmpty(), row.durationMs, row.width, row.height,
                        row.hasAudio, row.aspectRatio, row.automaticTags.split('|').filter { it.isNotBlank() }.toSet(),
                        row.parentUri?.let(Uri::parse), row.contentHash, row.mimeType, row.bitrate, row.frameRate,
                        row.hidden, row.videoCodec, row.audioCodec, row.audioBitrate)
                }
            }.collect { videoItems = it }
        }
        lifecycleScope.launch {
            database.playbackPositionDao().observeAll().collect { rows ->
                playbackPositions = rows.associate { it.videoUri to it.positionMs }
            }
        }
        lifecycleScope.launch {
            database.shortsDao().observeWatched().collect { rows -> watchedShorts = rows.map { it.videoUri }.toSet() }
        }
        lifecycleScope.launch {
            database.shortsDao().observePreferences().collect { row ->
                if (row == null) {
                    val defaults = ShortsPreferencesEntity()
                    database.shortsDao().savePreferences(defaults)
                    shortsPreferences = defaults
                } else shortsPreferences = row
            }
        }
        lifecycleScope.launch {
            database.shortsDao().observeRules().collect { shortsFilterRules = it }
        }
        lifecycleScope.launch {
            database.playerPreferencesDao().observe().collect { row ->
                if (row == null) {
                    val defaults = PlayerPreferencesEntity()
                    database.playerPreferencesDao().save(defaults)
                    playerPreferences = defaults
                } else playerPreferences = row
            }
        }
        lifecycleScope.launch {
            database.galleryPreferencesDao().observe().collect { row ->
                if (row == null) {
                    val defaults = GalleryPreferencesEntity()
                    database.galleryPreferencesDao().save(defaults)
                    galleryPreferences = defaults
                } else galleryPreferences = row
            }
        }
        lifecycleScope.launch {
        }
    }

    private suspend fun migrateLegacySourcesAndScan() {
        val existing = database.folderSourceDao().getAll()
        if (existing.isEmpty()) {
            val legacy = loadLegacySources()
            if (legacy.isNotEmpty()) {
                database.folderSourceDao().upsertAll(legacy.map { FolderSourceEntity(it.uri.toString(), it.name) })
            }
        }
        sources = database.folderSourceDao().getAll().map { FolderSource(Uri.parse(it.uri), it.name) }
        scanVideos()
    }

    private fun createTag(name: String) {
        scheduleAutoBackup()
        val normalized = name.trim()
        if (normalized.isNotEmpty()) lifecycleScope.launch {
            database.tagDao().insert(TagEntity(name = normalized))
        }
    }

    private fun renameTag(id: Long, name: String) {
        scheduleAutoBackup()
        val normalized = name.trim()
        if (normalized.isNotEmpty()) lifecycleScope.launch {
            runCatching { database.tagDao().rename(id, normalized) }
        }
    }

    private fun deleteTag(id: Long) {
        scheduleAutoBackup()
        lifecycleScope.launch { database.tagDao().deleteById(id) }
    }

    private fun loadSubfolders(source: FolderSource, callback: (List<SubfolderOption>) -> Unit) {
        lifecycleScope.launch {
            val rules = database.folderRuleDao().getAll().filter { it.sourceUri == source.uri.toString() }
                .associate { it.folderUri to it.included }
            val folders = runCatching { withContext(Dispatchers.IO) {
                val result = mutableListOf<SubfolderOption>()
                if (source.uri.scheme == "file") {
                    if (!allFilesAccessGranted()) throw SecurityException("All files access was revoked")
                    suspend fun walk(folder: File, depth: Int, inherited: Boolean) {
                        folder.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }?.forEach { child ->
                            coroutineContext.ensureActive()
                            val uri = Uri.fromFile(child)
                            val included = rules[uri.toString()] ?: inherited
                            result += SubfolderOption(uri, child.name, depth, included)
                            walk(child, depth + 1, included)
                        }
                    }
                    walk(File(source.uri.path ?: error("Invalid storage path")), 0, true)
                } else {
                    val root = DocumentFile.fromTreeUri(this@MainActivity, source.uri)
                    suspend fun walk(folder: DocumentFile, depth: Int, inherited: Boolean) {
                        folder.listFiles().filter { it.isDirectory }.sortedBy { it.name?.lowercase().orEmpty() }.forEach { child ->
                            coroutineContext.ensureActive()
                            val included = rules[child.uri.toString()] ?: inherited
                            result += SubfolderOption(child.uri, child.name ?: "Unnamed folder", depth, included)
                            walk(child, depth + 1, included)
                        }
                    }
                    if (root != null && root.canRead()) runCatching { walk(root, 0, true) }
                }
                result
            } }.getOrDefault(emptyList())
            callback(folders)
        }
    }

    private fun setSubfolderIncluded(source: FolderSource, folderUri: Uri, included: Boolean, callback: (List<SubfolderOption>) -> Unit) {
        lifecycleScope.launch {
            database.folderRuleDao().upsert(com.videotagger.app.data.FolderRuleEntity(
                source.uri.toString(), folderUri.toString(), included
            ))
            scanVideos()
            loadSubfolders(source, callback)
        }
    }

    private fun savePlaybackPosition(videoUri: String, positionMs: Long) {
        lifecycleScope.launch {
            if (positionMs > 0) database.playbackPositionDao().upsert(PlaybackPositionEntity(videoUri, positionMs))
            else database.playbackPositionDao().delete(videoUri)
        }
    }

    private fun startProtectionLockTicker() {
        if (smartProtectionLockTicker?.isActive == true) return
        smartProtectionLockTicker = lifecycleScope.launch {
            var previousInAppElapsed = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(1_000L)
                val lock = runCatching { database.smartProtectionLockDao().get() }.getOrNull()
                    ?.takeIf { it.active } ?: continue
                val nowElapsed = SystemClock.elapsedRealtime()
                val bootCount = runCatching {
                    android.provider.Settings.Global.getInt(contentResolver, "boot_count", -1)
                }.getOrDefault(-1)
                val sameBoot = lock.lastElapsedRealtimeMs > 0L && nowElapsed >= lock.lastElapsedRealtimeMs &&
                    (lock.bootCount < 0 || bootCount < 0 || lock.bootCount == bootCount)
                val remainingBeforeElapsed = if (lock.timerMode == "GLOBAL" && lock.lastElapsedRealtimeMs <= 0L &&
                    lock.expiresAtEpochMs != null) {
                    // Convert pre-migration timers once. New timers never consult wall-clock time.
                    minOf(lock.remainingMs, (lock.expiresAtEpochMs - System.currentTimeMillis()).coerceIn(0L, lock.durationMs))
                } else lock.remainingMs
                val elapsed = when (lock.timerMode) {
                    "GLOBAL" -> if (sameBoot) (nowElapsed - lock.lastElapsedRealtimeMs).coerceAtLeast(0L) else 0L
                    "IN_APP" -> (nowElapsed - previousInAppElapsed).coerceIn(0L, 2_000L)
                    else -> {
                        smartProtectionLockMessage = "The saved lock timer mode is invalid. Protection remains locked until the password is verified."
                        previousInAppElapsed = nowElapsed
                        continue
                    }
                }
                previousInAppElapsed = nowElapsed
                val remaining = remainingBeforeElapsed - elapsed
                if (remaining <= 0L) {
                    clearProtectionLock(lock)
                    return@launch
                }
                val updated = lock.copy(remainingMs = remaining, expiresAtEpochMs = null,
                    lastElapsedRealtimeMs = nowElapsed, bootCount = bootCount)
                runCatching { database.smartProtectionLockDao().save(updated) }
                    .onSuccess { smartProtectionLock = updated }
                    .onFailure { smartProtectionLockMessage = "Could not update the lock timer. Protection remains locked." }
            }
        }
    }

    private suspend fun clearProtectionLock(lock: SmartProtectionLockEntity) {
        database.smartProtectionLockDao().clear()
        smartProtectionLock = null
        smartProtectionLockMessage = null
        val path = lock.customImagePath
        if (path.isNotBlank()) withContext(Dispatchers.IO) {
            val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return@withContext
            val lockedDirectory = File(filesDir, "locked-censor").canonicalFile
            if (file.parentFile == lockedDirectory) file.delete()
        }
    }

    private fun requestProtectionUnlock(password: String, onResult: (Boolean) -> Unit) {
        val lock = smartProtectionLock?.takeIf { it.active } ?: run { onResult(false); return }
        lifecycleScope.launch {
            val matches = withContext(Dispatchers.IO) { verifyLockPassword(password, lock) }
            if (matches) clearProtectionLock(lock)
            smartProtectionLockMessage = if (matches) null else "That password is incorrect. The lock is still active."
            onResult(matches)
        }
    }

    private fun copyLockedCensorImage(preferences: PlayerPreferencesEntity): String? {
        if (preferences.smartProtectionCensorStyle != "CUSTOM_IMAGE") return ""
        val sourceFile = preferences.smartProtectionCustomImagePath.takeIf { it.isNotBlank() }
            ?.let(::File)?.takeIf { it.isFile && it.canRead() }
        val sourceUri = if (sourceFile == null && preferences.smartProtectionCustomImageMode == "FOLDER") {
            scanCustomCensorFolderImages(this, preferences.smartProtectionCustomImageFolderUri).firstOrNull()
        } else null
        if (sourceFile == null && sourceUri == null) return null
        val mime = sourceFile?.extension?.lowercase()?.let { ext ->
            when (ext) { "png" -> "image/png"; "webp" -> "image/webp"; "jpg", "jpeg" -> "image/jpeg"; else -> null }
        } ?: sourceUri?.let { contentResolver.getType(it) }
        val extension = when (mime?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val folder = File(filesDir, "locked-censor").apply { if (!exists()) mkdirs() }
        val copy = File(folder, "${java.util.UUID.randomUUID()}.$extension")
        val copied = runCatching {
            val input = sourceFile?.inputStream() ?: contentResolver.openInputStream(sourceUri!!)
                ?: error("The selected censor image could not be opened")
            input.use { source ->
                java.io.FileOutputStream(copy).use { output ->
                    source.copyTo(output)
                    output.fd.sync()
                }
            }
            check(copy.length() > 0L) { "The selected censor image was empty" }
            copy.absolutePath
        }.getOrNull()
        if (copied == null) copy.delete()
        return copied
    }

    private fun startProtectionLock(durationMs: Long, timerMode: String, password: String,
        configuration: PlayerPreferencesEntity) {
        if (smartProtectionLock?.active == true) return
        smartProtectionLockMessage = null
        if (configuration.smartProtectionCategories().isEmpty()) {
            smartProtectionLockMessage = "Enable at least one PuryFi or face category before starting a lock."
            return
        }
        if (durationMs !in 60_000L..86_400_000L || timerMode !in setOf("IN_APP", "GLOBAL")) {
            smartProtectionLockMessage = "Choose a valid lock duration and timer mode."
            return
        }
        if (password.isEmpty()) {
            smartProtectionLockMessage = "Enter a password to unlock Smart Protection."
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val passwordHash = createLockPasswordHash(password)
                val imagePath = copyLockedCensorImage(configuration) ?: return@withContext null
                var frozen = configuration.copy(smartProtectionEnabled = true)
                if (frozen.smartProtectionCensorStyle == "CUSTOM_IMAGE") {
                    frozen = frozen.copy(smartProtectionCustomImagePath = imagePath,
                        smartProtectionCustomImageMode = "SINGLE", smartProtectionCustomImageFolderUri = "",
                        smartProtectionCustomImageRotation = "MANUAL")
                }
                val elapsedAnchor = SystemClock.elapsedRealtime()
                val bootCount = runCatching { android.provider.Settings.Global.getInt(contentResolver, "boot_count", -1) }.getOrDefault(-1)
                SmartProtectionLockEntity(
                    active = true,
                    timerMode = timerMode,
                    durationMs = durationMs,
                    remainingMs = durationMs,
                    expiresAtEpochMs = null,
                    lastElapsedRealtimeMs = elapsedAnchor,
                    bootCount = bootCount,
                    passwordSalt = passwordHash.first,
                    passwordHash = passwordHash.second,
                    configurationJson = protectionConfigurationJson(frozen),
                    customImagePath = imagePath
                )
            }
            if (result == null) {
                smartProtectionLockMessage = "The selected custom censor image is unavailable. Choose a readable image before locking."
                return@launch
            }
            runCatching { database.smartProtectionLockDao().save(result) }
                .onSuccess {
                    smartProtectionLock = result
                    smartProtectionLockMessage = null
                    startProtectionLockTicker()
                }
                .onFailure { error ->
                    result.customImagePath.takeIf { it.isNotBlank() }?.let { path -> withContext(Dispatchers.IO) { File(path).delete() } }
                    smartProtectionLockMessage = "Could not save the lock: ${error.message ?: "storage error"}"
                }
        }
    }

    private fun savePlayerPreferences(requestedPreferences: PlayerPreferencesEntity) {
        scheduleAutoBackup()
        val locked = smartProtectionLock?.active == true
        val preferences = if (locked) playerPreferences.preserveProtectionFrom(requestedPreferences) else requestedPreferences
        val previousFolder = if (locked) "" else playerPreferences.smartProtectionCustomImageFolderUri
        val nextFolder = preferences.smartProtectionCustomImageFolderUri
        val previousCensorImage = if (locked) "" else playerPreferences.smartProtectionCustomImagePath
        if (previousFolder.isNotBlank() && previousFolder != nextFolder) {
            runCatching {
                val oldUri = Uri.parse(previousFolder)
                contentResolver.persistedUriPermissions.filter { it.uri == oldUri }.forEach { permission ->
                    var flags = 0
                    if (permission.isReadPermission) flags = flags or Intent.FLAG_GRANT_READ_URI_PERMISSION
                    if (permission.isWritePermission) flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    if (flags != 0) contentResolver.releasePersistableUriPermission(permission.uri, flags)
                }
            }
        }
        playerPreferences = preferences
        lifecycleScope.launch {
            database.playerPreferencesDao().save(preferences)
            if (previousCensorImage.isNotBlank() && previousCensorImage != preferences.smartProtectionCustomImagePath) {
                withContext(Dispatchers.IO) { File(previousCensorImage).delete() }
            }
        }
    }

    private fun saveGalleryPreferences(preferences: GalleryPreferencesEntity) {
        scheduleAutoBackup()
        galleryPreferences = preferences
        lifecycleScope.launch { database.galleryPreferencesDao().save(preferences) }
    }

    private fun setVideoHidden(uri: String, hidden: Boolean) {
        lifecycleScope.launch { database.videoDao().setHidden(uri, hidden) }
        operationNotice = if (hidden) "Hidden from Gallery. The file remains on disk." else "Video restored to Gallery."
    }

    private fun exportTagBackup(destination: Uri) {
        tagBackupJob?.cancel()
        tagBackupJob = lifecycleScope.launch {
            backupProgressText = "Preparing tag backup…"
            try {
                val (document, availableCount) = buildTagBackupDocument()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(destination)?.use { it.write(document.toByteArray(Charsets.UTF_8)) }
                        ?: error("Couldn't create the backup file")
                }
                operationNotice = "Tag backup saved with fingerprints for $availableCount available tagged videos."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                operationNotice = "Couldn't save the tag backup. Check that the selected destination is writable."
            } finally { backupProgressText = null; tagBackupJob = null }
        }
    }

    /** Builds the tag and settings backup document. Returns it with the count of available tagged videos. */
    private suspend fun buildTagBackupDocument(): Pair<String, Int> {
        val rows = database.videoDao().getAll()
        val assigned = database.tagDao().getAllAssignments().groupBy { it.videoUri }
        val allTags = database.tagDao().getAll()
        val tagsById = allTags.associate { it.id to it.name }
        val taggedRows = rows.filter { !assigned[it.uri].isNullOrEmpty() }
        val records = JSONArray()
        taggedRows.forEachIndexed { index, row ->
            coroutineContext.ensureActive()
            val hash = (if (row.available) row.contentHash ?: hashVideoCancellable(Uri.parse(row.uri)) else row.contentHash)
                ?: if (row.available) error("Fingerprint unavailable for ${row.name}; backup canceled to avoid an unreliable restore") else null
            if (hash != null && hash != row.contentHash) database.videoDao().updateContentHash(row.uri, hash)
            val assignedNames = JSONArray()
            assigned[row.uri].orEmpty().mapNotNull { tagsById[it.tagId] }.forEach { assignedNames.put(it) }
            records.put(JSONObject().put("uri", row.uri).put("sha256", hash ?: "")
                .put("name", row.name).put("size", row.size).put("durationMs", row.durationMs ?: JSONObject.NULL)
                .put("source", row.sourceName).put("tags", assignedNames))
            backupProgressText = "Checking tagged videos · ${index + 1} of ${taggedRows.size}"
        }
        val pending = runCatching { JSONArray(getSharedPreferences("gallery_library", MODE_PRIVATE)
            .getString("pending_tag_restore", "[]") ?: "[]") }.getOrDefault(JSONArray())
        for (i in 0 until pending.length()) records.put(pending.get(i))
        val document = JSONObject().put("format", "GalleryTagBackup").put("version", 2)
            .put("createdAt", System.currentTimeMillis()).put("tags", JSONArray().also { array -> allTags.forEach { array.put(it.name) } })
            .put("videos", records).put("settings", preferencesBackupJson(tagsById)).toString(2)
        return document to taggedRows.count { it.available }
    }

    private fun preferencesBackupJson(tagNamesById: Map<Long, String>): JSONObject {
        val gallery = galleryPreferences
        val player = playerPreferences
        val shorts = shortsPreferences
        val galleryJson = JSONObject()
            .put("automaticTagsEnabled", gallery.automaticTagsEnabled)
            .put("automaticResolutionTags", gallery.automaticResolutionTags)
            .put("automaticOrientationTags", gallery.automaticOrientationTags)
            .put("automaticAudioTags", gallery.automaticAudioTags)
            .put("automaticAspectRatioTags", gallery.automaticAspectRatioTags)
            .put("showGridFilename", gallery.showGridFilename)
            .put("showGridDuration", gallery.showGridDuration)
            .put("showPreviewResolutionBadge", gallery.showPreviewResolutionBadge)
            .put("fastScrollHideDelayMs", gallery.fastScrollHideDelayMs)
            .put("fastScrollAlwaysVisible", gallery.fastScrollAlwaysVisible)
            .put("defaultLayout", gallery.defaultLayout)
            .put("sortOrder", gallery.sortOrder)
            .put("showGridInformation", gallery.showGridInformation)
            .put("showGridModifiedDate", gallery.showGridModifiedDate)
            .put("showGridResolution", gallery.showGridResolution)
            .put("showGridSize", gallery.showGridSize)
            .put("gridColumns", gallery.gridColumns)
            .put("thumbnailSizeDp", gallery.thumbnailSizeDp)
            .put("gridSpacingDp", gallery.gridSpacingDp)
            .put("thumbnailRadiusDp", gallery.thumbnailRadiusDp)
            .put("accentName", gallery.accentName)
            .put("amoledBlack", gallery.amoledBlack)
            .put("density", gallery.density)
        val playerJson = JSONObject()
            .put("brightnessSwipe", player.brightnessSwipe)
            .put("volumeSwipe", player.volumeSwipe)
            .put("horizontalSeek", player.horizontalSeek)
            .put("doubleTapSeek", player.doubleTapSeek)
            .put("doubleTapSeconds", player.doubleTapSeconds)
            .put("volumeWarning", player.volumeWarning)
            .put("volumeWarningThreshold", player.volumeWarningThreshold)
            .put("disableWarningWhenHeadphones", player.disableWarningWhenHeadphones)
            .put("smartProtectionEnabled", player.smartProtectionEnabled)
            .put("smartProtectionConfidence", player.smartProtectionConfidence.toDouble())
            .put("smartProtectionSamplingIntervalMs", player.smartProtectionSamplingIntervalMs)
            .put("smartProtectionAreaMode", player.smartProtectionAreaMode)
            .put("smartProtectionCustomImageOpacity", player.smartProtectionCustomImageOpacity)
            .put("smartProtectionBorderEnabled", player.smartProtectionBorderEnabled)
            .put("smartProtectionBorderColor", player.smartProtectionBorderColor)
            .put("smartProtectionBorderWidth", player.smartProtectionBorderWidth)
            .put("smartProtectionCustomImageFit", player.smartProtectionCustomImageFit)
            .put("smartProtectionCustomImageAutoRotate", player.smartProtectionCustomImageAutoRotate)
            .put("smartProtectionPerformanceOverlay", player.smartProtectionPerformanceOverlay)
                .put("smartProtectionCustomImageMode", player.smartProtectionCustomImageMode)
                .put("smartProtectionCustomImageRotation", player.smartProtectionCustomImageRotation)
                .put("smartProtectionCustomImageIntervalSeconds", player.smartProtectionCustomImageIntervalSeconds)
            .put("smartProtectionAnusConfidence", player.smartProtectionAnusConfidence ?: JSONObject.NULL)
            .put("smartProtectionNudeBreastsConfidence", player.smartProtectionNudeBreastsConfidence ?: JSONObject.NULL)
            .put("smartProtectionNippleConfidence", player.smartProtectionNippleConfidence ?: JSONObject.NULL)
            .put("smartProtectionPenisConfidence", player.smartProtectionPenisConfidence ?: JSONObject.NULL)
            .put("smartProtectionVaginaConfidence", player.smartProtectionVaginaConfidence ?: JSONObject.NULL)
            .put("smartProtectionFaceDetector", player.smartProtectionFaceDetector)
            .put("smartProtectionPuryFiCategories", player.smartProtectionPuryFiCategories)
            .put("smartProtectionPuryFiThreshold", player.smartProtectionPuryFiThreshold.toDouble())
            .put("protectFace", player.protectFace)
            .put("protectFemaleFace", player.protectFemaleFace)
            .put("protectMaleFace", player.protectMaleFace)
            .put("smartProtectionFacePadding", player.smartProtectionFacePadding)
            .put("smartProtectionBodyPadding", player.smartProtectionBodyPadding)
            .put("playerControlVisibility", player.playerControlVisibility)
            .put("showPlayerFileName", player.showPlayerFileName)
            .put("showPlayerSourceFolder", player.showPlayerSourceFolder)
            .put("showPlayerTags", player.showPlayerTags)
            .put("showPlayerMetadata", player.showPlayerMetadata)
            .put("showPlayerProgress", player.showPlayerProgress)
        val shortsJson = JSONObject()
            .put("maxDurationMs", shorts.maxDurationMs)
            .put("orientation", shorts.orientation)
            .put("excludeWatched", shorts.excludeWatched)
            .put("shuffle", shorts.shuffle)
            .put("scaling", shorts.scaling)
            .put("resolutionFilters", shorts.resolutionFilters)
        val tagRules = JSONArray()
        val sourceNamesByUri = sources.associate { it.uri.toString() to it.name }
        val folderRules = JSONArray()
        shortsFilterRules.filter { it.targetType == "TAG" }.forEach { rule ->
            tagNamesById[rule.targetId.toLongOrNull()]?.let { tagName ->
                tagRules.put(JSONObject().put("tag", tagName).put("included", rule.included))
            }
        }
        shortsFilterRules.filter { it.targetType == "FOLDER" }.forEach { rule ->
            sourceNamesByUri[rule.targetId]?.let { folderName ->
                folderRules.put(JSONObject().put("folder", folderName).put("included", rule.included))
            }
        }
        return JSONObject().put("gallery", galleryJson).put("player", playerJson)
            .put("shorts", shortsJson).put("shortsTagRules", tagRules)
            .put("shortsFolderRules", folderRules)
    }

    private suspend fun restorePreferencesBackup(settings: JSONObject) {
        val galleryJson = settings.optJSONObject("gallery")
        val playerJson = settings.optJSONObject("player")
        val shortsJson = settings.optJSONObject("shorts")
        fun JSONObject.bool(key: String, current: Boolean) = if (has(key)) optBoolean(key, current) else current
        fun JSONObject.int(key: String, current: Int) = if (has(key)) optInt(key, current) else current
        fun JSONObject.long(key: String, current: Long) = if (has(key)) optLong(key, current) else current
        fun JSONObject.float(key: String, current: Float) = if (has(key)) optDouble(key, current.toDouble()).toFloat() else current
        fun JSONObject.nullableFloat(key: String, current: Float?): Float? = when {
            !has(key) -> current
            isNull(key) -> null
            else -> optDouble(key, current?.toDouble() ?: 0.9).toFloat().coerceIn(0.5f, 0.99f)
        }
        fun JSONObject.string(key: String, current: String) = if (has(key)) optString(key, current) else current

        val oldGallery = galleryPreferences
        val nextGallery = galleryJson?.let { json -> oldGallery.copy(
            automaticTagsEnabled = json.bool("automaticTagsEnabled", oldGallery.automaticTagsEnabled),
            automaticResolutionTags = json.bool("automaticResolutionTags", oldGallery.automaticResolutionTags),
            automaticOrientationTags = json.bool("automaticOrientationTags", oldGallery.automaticOrientationTags),
            automaticAudioTags = json.bool("automaticAudioTags", oldGallery.automaticAudioTags),
            automaticAspectRatioTags = json.bool("automaticAspectRatioTags", oldGallery.automaticAspectRatioTags),
            showGridFilename = json.bool("showGridFilename", oldGallery.showGridFilename),
            showGridDuration = json.bool("showGridDuration", oldGallery.showGridDuration),
            showPreviewResolutionBadge = json.bool("showPreviewResolutionBadge", oldGallery.showPreviewResolutionBadge),
            fastScrollHideDelayMs = json.int("fastScrollHideDelayMs", oldGallery.fastScrollHideDelayMs).coerceIn(500, 5000),
            fastScrollAlwaysVisible = json.bool("fastScrollAlwaysVisible", oldGallery.fastScrollAlwaysVisible),
            defaultLayout = json.string("defaultLayout", oldGallery.defaultLayout).takeIf { it in setOf("GRID", "LIST") } ?: oldGallery.defaultLayout,
            sortOrder = json.string("sortOrder", oldGallery.sortOrder).takeIf { value -> LibrarySort.entries.any { it.name == value } } ?: oldGallery.sortOrder,
            showGridInformation = json.bool("showGridInformation", oldGallery.showGridInformation),
            showGridModifiedDate = json.bool("showGridModifiedDate", oldGallery.showGridModifiedDate),
            showGridResolution = json.bool("showGridResolution", oldGallery.showGridResolution),
            showGridSize = json.bool("showGridSize", oldGallery.showGridSize),
            gridColumns = json.int("gridColumns", oldGallery.gridColumns).let { if (it in setOf(0, 2, 3, 4)) it else oldGallery.gridColumns },
            thumbnailSizeDp = json.int("thumbnailSizeDp", oldGallery.thumbnailSizeDp).coerceIn(64, 250),
            gridSpacingDp = json.int("gridSpacingDp", oldGallery.gridSpacingDp).coerceIn(0, 24),
            thumbnailRadiusDp = json.int("thumbnailRadiusDp", oldGallery.thumbnailRadiusDp).coerceIn(0, 32),
            accentName = json.string("accentName", oldGallery.accentName).takeIf { isGalleryPaletteId(it) } ?: oldGallery.accentName,
            amoledBlack = json.bool("amoledBlack", oldGallery.amoledBlack),
            density = json.string("density", oldGallery.density).takeIf { it in setOf("COMPACT", "COMFORTABLE", "SPACIOUS") } ?: oldGallery.density
        ) } ?: oldGallery

        val oldPlayer = playerPreferences
        val nextPlayer = playerJson?.let { json -> oldPlayer.copy(
            brightnessSwipe = json.bool("brightnessSwipe", oldPlayer.brightnessSwipe),
            volumeSwipe = json.bool("volumeSwipe", oldPlayer.volumeSwipe),
            horizontalSeek = json.bool("horizontalSeek", oldPlayer.horizontalSeek),
            doubleTapSeek = json.bool("doubleTapSeek", oldPlayer.doubleTapSeek),
            doubleTapSeconds = json.int("doubleTapSeconds", oldPlayer.doubleTapSeconds).coerceIn(1, 120),
            volumeWarning = json.bool("volumeWarning", oldPlayer.volumeWarning),
            volumeWarningThreshold = json.int("volumeWarningThreshold", oldPlayer.volumeWarningThreshold).coerceIn(1, 99),
            disableWarningWhenHeadphones = json.bool("disableWarningWhenHeadphones", oldPlayer.disableWarningWhenHeadphones),
            smartProtectionEnabled = json.bool("smartProtectionEnabled", oldPlayer.smartProtectionEnabled),
            smartProtectionConfidence = json.float("smartProtectionConfidence", oldPlayer.smartProtectionConfidence).coerceIn(0.4f, 0.99f),
            smartProtectionSamplingIntervalMs = json.int("smartProtectionSamplingIntervalMs", oldPlayer.smartProtectionSamplingIntervalMs)
                .takeIf { it == -1 || it == 0 || it in 50..1000 } ?: oldPlayer.smartProtectionSamplingIntervalMs,
            smartProtectionAreaMode = json.string("smartProtectionAreaMode", oldPlayer.smartProtectionAreaMode)
                .takeIf { it in setOf("BOX", "ACCURATE") } ?: oldPlayer.smartProtectionAreaMode,
            smartProtectionCustomImageOpacity = json.int("smartProtectionCustomImageOpacity", oldPlayer.smartProtectionCustomImageOpacity).coerceIn(0, 100),
            smartProtectionBorderEnabled = json.bool("smartProtectionBorderEnabled", oldPlayer.smartProtectionBorderEnabled),
            smartProtectionBorderColor = json.int("smartProtectionBorderColor", oldPlayer.smartProtectionBorderColor),
            smartProtectionBorderWidth = json.int("smartProtectionBorderWidth", oldPlayer.smartProtectionBorderWidth).coerceIn(1, 24),
            smartProtectionCustomImageFit = json.string("smartProtectionCustomImageFit", oldPlayer.smartProtectionCustomImageFit),
            smartProtectionCustomImageAutoRotate = json.bool("smartProtectionCustomImageAutoRotate", oldPlayer.smartProtectionCustomImageAutoRotate),
            smartProtectionPerformanceOverlay = json.bool("smartProtectionPerformanceOverlay", oldPlayer.smartProtectionPerformanceOverlay),
            // SAF grants are device-local and deliberately excluded from backups. Never restore
            // folder mode without a usable persisted folder URI on this installation.
            smartProtectionCustomImageMode = json.string("smartProtectionCustomImageMode", oldPlayer.smartProtectionCustomImageMode)
                .takeIf { it in setOf("SINGLE", "FOLDER") }
                ?.takeIf { it != "FOLDER" || oldPlayer.smartProtectionCustomImageFolderUri.isNotBlank() }
                ?: if (oldPlayer.smartProtectionCustomImageFolderUri.isNotBlank()) oldPlayer.smartProtectionCustomImageMode else "SINGLE",
            smartProtectionCustomImageRotation = json.string("smartProtectionCustomImageRotation", oldPlayer.smartProtectionCustomImageRotation)
                .takeIf { it in setOf("EVERY_5_SECONDS", "EVERY_10_SECONDS", "EVERY_30_SECONDS", "EVERY_MINUTE", "EVERY_VIDEO", "EVERY_SESSION", "MANUAL", "CUSTOM_INTERVAL") }
                ?: oldPlayer.smartProtectionCustomImageRotation,
            smartProtectionCustomImageIntervalSeconds = json.int("smartProtectionCustomImageIntervalSeconds", oldPlayer.smartProtectionCustomImageIntervalSeconds).coerceIn(5, 3600),
            smartProtectionAnusConfidence = json.nullableFloat("smartProtectionAnusConfidence", oldPlayer.smartProtectionAnusConfidence),
            smartProtectionNudeBreastsConfidence = json.nullableFloat("smartProtectionNudeBreastsConfidence", oldPlayer.smartProtectionNudeBreastsConfidence),
            smartProtectionNippleConfidence = json.nullableFloat("smartProtectionNippleConfidence", oldPlayer.smartProtectionNippleConfidence),
            smartProtectionPenisConfidence = json.nullableFloat("smartProtectionPenisConfidence", oldPlayer.smartProtectionPenisConfidence),
            smartProtectionVaginaConfidence = json.nullableFloat("smartProtectionVaginaConfidence", oldPlayer.smartProtectionVaginaConfidence),
            smartProtectionFaceDetector = json.string("smartProtectionFaceDetector", oldPlayer.smartProtectionFaceDetector)
                .takeIf { it == "ML_KIT" || it == "PURYFI" } ?: oldPlayer.smartProtectionFaceDetector,
            smartProtectionPuryFiCategories = PuryFiCategories.format(PuryFiCategories.parse(
                json.string("smartProtectionPuryFiCategories", oldPlayer.smartProtectionPuryFiCategories))),
            smartProtectionPuryFiThreshold = json.float("smartProtectionPuryFiThreshold", oldPlayer.smartProtectionPuryFiThreshold).coerceIn(0.5f, 0.99f),
            protectFace = json.bool("protectFace", oldPlayer.protectFace),
            protectFemaleFace = json.bool("protectFemaleFace", oldPlayer.protectFemaleFace),
            protectMaleFace = json.bool("protectMaleFace", oldPlayer.protectMaleFace),
            smartProtectionFacePadding = json.int("smartProtectionFacePadding", oldPlayer.smartProtectionFacePadding).coerceIn(0, 50),
            smartProtectionBodyPadding = json.int("smartProtectionBodyPadding", oldPlayer.smartProtectionBodyPadding).coerceIn(0, 50),
            playerControlVisibility = json.string("playerControlVisibility", oldPlayer.playerControlVisibility).take(10000),
            showPlayerFileName = json.bool("showPlayerFileName", oldPlayer.showPlayerFileName),
            showPlayerSourceFolder = json.bool("showPlayerSourceFolder", oldPlayer.showPlayerSourceFolder),
            showPlayerTags = json.bool("showPlayerTags", oldPlayer.showPlayerTags),
            showPlayerMetadata = json.bool("showPlayerMetadata", oldPlayer.showPlayerMetadata),
            showPlayerProgress = json.bool("showPlayerProgress", oldPlayer.showPlayerProgress)
        ) } ?: oldPlayer

        val oldShorts = shortsPreferences
        val nextShorts = shortsJson?.let { json -> oldShorts.copy(
            maxDurationMs = json.long("maxDurationMs", oldShorts.maxDurationMs).coerceAtLeast(1L),
            orientation = json.string("orientation", oldShorts.orientation).takeIf { it in setOf("VERTICAL", "HORIZONTAL", "BOTH") } ?: oldShorts.orientation,
            excludeWatched = json.bool("excludeWatched", oldShorts.excludeWatched),
            shuffle = json.bool("shuffle", oldShorts.shuffle),
            scaling = json.string("scaling", oldShorts.scaling).takeIf { it in setOf("FIT", "STRETCH") } ?: oldShorts.scaling,
            resolutionFilters = json.string("resolutionFilters", oldShorts.resolutionFilters)
        ) } ?: oldShorts

        database.withTransaction {
            database.galleryPreferencesDao().save(nextGallery)
            database.playerPreferencesDao().save(if (smartProtectionLock?.active == true) playerPreferences.preserveProtectionFrom(nextPlayer) else nextPlayer)
            database.shortsDao().savePreferences(nextShorts)
            val savedTagRules = settings.optJSONArray("shortsTagRules")
            if (savedTagRules != null) {
                database.shortsDao().getAllRules().filter { it.targetType == "TAG" }
                    .forEach { database.shortsDao().clearRule(it.targetType, it.targetId) }
                val idsByName = database.tagDao().getAll().associate { it.name.lowercase() to it.id }
                for (i in 0 until savedTagRules.length()) {
                    val rule = savedTagRules.optJSONObject(i) ?: continue
                    val id = idsByName[rule.optString("tag").lowercase()] ?: continue
                    database.shortsDao().saveRule(ShortsFilterRuleEntity("TAG", id.toString(), rule.optBoolean("included", true)))
                }
            }
            val savedFolderRules = settings.optJSONArray("shortsFolderRules")
            if (savedFolderRules != null) {
                database.shortsDao().getAllRules().filter { it.targetType == "FOLDER" }
                    .forEach { database.shortsDao().clearRule(it.targetType, it.targetId) }
                for (i in 0 until savedFolderRules.length()) {
                    val rule = savedFolderRules.optJSONObject(i) ?: continue
                    sources.filter { it.name.equals(rule.optString("folder"), ignoreCase = true) }.forEach { source ->
                        database.shortsDao().saveRule(ShortsFilterRuleEntity("FOLDER", source.uri.toString(), rule.optBoolean("included", true)))
                    }
                }
            }
        }
        galleryPreferences = nextGallery
        playerPreferences = if (smartProtectionLock?.active == true) playerPreferences.preserveProtectionFrom(nextPlayer) else nextPlayer
        shortsPreferences = nextShorts
        shortsFilterRules = database.shortsDao().getAllRules()
    }

    private fun importTagBackup(source: Uri) {
        tagBackupJob?.cancel()
        tagBackupJob = lifecycleScope.launch {
            backupProgressText = "Reading tag backup…"
            try {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(source)?.bufferedReader()?.use { JSONObject(it.readText()) }
                        ?: error("Couldn't read the selected backup")
                }
                applyTagBackup(json)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                operationNotice = "Couldn't import this file. Select a valid Gallery tag backup."
            } finally { backupProgressText = null; tagBackupJob = null }
        }
    }

    /** Restores tags and settings from a parsed backup. Throws when the backup can't be applied. */
    private suspend fun applyTagBackup(json: JSONObject) {
        require(json.optString("format") == "GalleryTagBackup") { "Not a Gallery tag backup" }
        val importedTags = json.optJSONArray("tags") ?: JSONArray()
        for (i in 0 until importedTags.length()) database.tagDao().insert(TagEntity(name = importedTags.getString(i)))
        val tagIds = database.tagDao().getAll().associate { it.name.lowercase() to it.id }
        val activeRows = database.videoDao().getAll().filter { it.available }
        val byUri = activeRows.associateBy { it.uri }
        val importedVideos = json.optJSONArray("videos") ?: JSONArray()
        val previousPending = runCatching { JSONArray(getSharedPreferences("gallery_library", MODE_PRIVATE)
            .getString("pending_tag_restore", "[]") ?: "[]") }.getOrDefault(JSONArray())
        val restoreCandidates = JSONArray()
        val seenCandidates = mutableSetOf<String>()
        (0 until previousPending.length()).mapNotNull { previousPending.optJSONObject(it) }
            .plus((0 until importedVideos.length()).mapNotNull { importedVideos.optJSONObject(it) })
            .forEach { candidate ->
                val key = candidate.optString("sha256").ifBlank { candidate.optString("uri") }
                if (seenCandidates.add(key)) restoreCandidates.put(candidate)
            }
        val expectedHashes = (0 until restoreCandidates.length()).mapNotNull { index ->
            restoreCandidates.optJSONObject(index)?.optString("sha256")?.takeIf { it.isNotBlank() }
        }.toSet()
        val candidateSizes = (0 until restoreCandidates.length()).mapNotNull { index ->
            restoreCandidates.optJSONObject(index)?.takeIf { it.optString("sha256").isNotBlank() }
                ?.optLong("size", -1L)?.takeIf { it >= 0L }
        }.toSet()
        val rowsToIndex = activeRows.filter { row ->
            expectedHashes.isNotEmpty() && (
                row.contentHash?.let { it in expectedHashes } == true || candidateSizes.isEmpty() || row.size in candidateSizes
            )
        }
        val currentHashes = HashMap<String, String>()
        val byHash = HashMap<String, MutableList<VideoEntity>>()
        rowsToIndex.forEachIndexed { index, row ->
            val hash = row.contentHash ?: hashVideoCancellable(Uri.parse(row.uri))?.also {
                database.videoDao().updateContentHash(row.uri, it)
            }
            if (!hash.isNullOrBlank()) {
                currentHashes[row.uri] = hash
                byHash.getOrPut(hash) { mutableListOf() }.add(row)
            }
            if (index % 10 == 0 || index == rowsToIndex.lastIndex) backupProgressText = "Matching library videos · ${index + 1} of ${rowsToIndex.size}"
        }
        val unresolved = JSONArray()
        var restoredCount = 0
        for (i in 0 until restoreCandidates.length()) {
            coroutineContext.ensureActive()
            val record = restoreCandidates.getJSONObject(i)
            val savedHash = record.optString("sha256")
            val uriCandidate = byUri[record.optString("uri")]
            val target = if (savedHash.isBlank()) null
                else uriCandidate?.takeIf { currentHashes[it.uri] == savedHash }
                    ?: byHash[savedHash]?.singleOrNull()
            val names = record.optJSONArray("tags") ?: JSONArray()
            if (target == null) {
                unresolved.put(record)
                continue
            }
            val ids = (0 until names.length()).mapNotNull { tagIds[names.optString(it).lowercase()] }.toSet()
            if (ids.isNotEmpty()) database.tagDao().editAssignments(listOf(target.uri), ids.toList(), true)
            restoredCount++
        }
        getSharedPreferences("gallery_library", MODE_PRIVATE).edit()
            .putString("pending_tag_restore", unresolved.toString()).apply()
        val restoredSettings = json.optJSONObject("settings") != null
        json.optJSONObject("settings")?.let { restorePreferencesBackup(it) }
        operationNotice = if (restoredSettings)
            "Restored tags for $restoredCount videos and app settings. ${unresolved.length()} unmatched video records were kept for later recovery."
        else "Restored tags for $restoredCount videos. This older backup has no saved app settings. ${unresolved.length()} unmatched video records were kept for later recovery."
    }

    private fun scheduleAutoBackup(delayMs: Long = AUTO_BACKUP_DELAY_MS) {
        autoBackupJob?.cancel()
        autoBackupJob = lifecycleScope.launch {
            if (delayMs > 0) delay(delayMs)
            writeAutoBackup()
        }
    }

    private suspend fun writeAutoBackup() {
        if (!autoBackupReady || tagBackupJob?.isActive == true || !AutoBackupStore.canWrite()) return
        try {
            val (document, _) = buildTagBackupDocument()
            withContext(Dispatchers.IO) { AutoBackupStore.saveIfChanged(document) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Best effort: the next change or leaving the app tries again.
        } finally { backupProgressText = null }
    }

    /** Runs on launch: offers to restore when the library is empty and an automatic backup exists. */
    private suspend fun checkForRestorePrompt() {
        val alreadyAnswered = getSharedPreferences("gallery_library", MODE_PRIVATE).getBoolean("auto_restore_handled", false)
        val hasBackups = withContext(Dispatchers.IO) { AutoBackupStore.validBackups().isNotEmpty() }
        val libraryEmpty = database.tagDao().getAll().isEmpty()
        if (!alreadyAnswered && hasBackups && libraryEmpty) restorePromptVisible = true
        else autoBackupReady = true
    }

    private fun answerRestorePrompt(restore: Boolean) {
        restorePromptVisible = false
        getSharedPreferences("gallery_library", MODE_PRIVATE).edit().putBoolean("auto_restore_handled", true).apply()
        if (restore) restoreLatestAutoBackup() else autoBackupReady = true
    }

    /** Restores the newest backup that can be read and applied, falling back to older ones. */
    private fun restoreLatestAutoBackup() {
        tagBackupJob?.cancel()
        tagBackupJob = lifecycleScope.launch {
            backupProgressText = "Restoring automatic backup…"
            try {
                val backups = withContext(Dispatchers.IO) { AutoBackupStore.validBackups() }
                var restored: java.io.File? = null
                for ((file, json) in backups) {
                    try {
                        applyTagBackup(json)
                        restored = file
                        break
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        continue
                    }
                }
                operationNotice = when {
                    restored != null -> "Restored tags and settings from ${restored.name}."
                    backups.isEmpty() -> "No automatic backups were found."
                    else -> "No automatic backup could be restored. Damaged backups were skipped."
                }
            } finally {
                backupProgressText = null
                tagBackupJob = null
                autoBackupReady = true
            }
        }
    }

    private suspend fun hashVideoCancellable(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = contentResolver.openInputStream(uri) ?: return@withContext null
            input.use {
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val count = it.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        } catch (_: CancellationException) { throw CancellationException() }
        catch (_: Exception) { null }
    }

    private fun cancelTagBackup() {
        tagBackupJob?.cancel()
        tagBackupJob = null
        backupProgressText = null
    }

    private fun saveShortsPreferences(preferences: ShortsPreferencesEntity) {
        scheduleAutoBackup()
        shortsPreferences = preferences
        lifecycleScope.launch { database.shortsDao().savePreferences(preferences) }
    }

    private fun saveShortsRule(rule: ShortsFilterRuleEntity) {
        lifecycleScope.launch { database.shortsDao().saveRule(rule) }
    }

    private fun clearShortsRule(type: String, id: String) {
        lifecycleScope.launch { database.shortsDao().clearRule(type, id) }
    }

    private fun markShortWatched(video: VideoEntry) {
        lifecycleScope.launch { database.shortsDao().markWatched(ShortsWatchedEntity(video.uri.toString(), System.currentTimeMillis())) }
    }

    private fun resetShortsWatched(onComplete: () -> Unit) {
        lifecycleScope.launch {
            database.shortsDao().resetWatched()
            onComplete()
        }
    }


    private fun renameVideo(video: VideoEntry, requestedName: String) {
        lifecycleScope.launch {
            runCatching {
                val newUri = withContext(Dispatchers.IO) {
                    if (video.uri.scheme == "file") {
                        val oldFile = File(video.uri.path ?: error("Invalid file path"))
                        require(requestedName.isNotBlank() && requestedName == File(requestedName).name) { "Enter a valid file name." }
                        val destination = File(oldFile.parentFile, requestedName)
                        require(!destination.exists()) { "A file with that name already exists." }
                        check(oldFile.renameTo(destination)) { "Android couldn't rename this file." }
                        Uri.fromFile(destination)
                    } else DocumentsContract.renameDocument(contentResolver, video.uri, requestedName)
                        ?: error("The folder provider declined the rename.")
                }
                val actualName = if (newUri.scheme == "file") File(newUri.path ?: "").name
                    else DocumentFile.fromSingleUri(this@MainActivity, newUri)?.name ?: requestedName
                withContext(Dispatchers.IO) {
                    updateVideoReference(video, newUri, actualName, video.parentUri, null)
                }
                operationNotice = "Renamed to $actualName."
                scanVideos()
            }.onFailure { operationNotice = "Couldn't rename this video: ${it.message ?: "provider error"}" }
        }
    }

    private fun moveVideos(videoUris: Set<String>, destination: FolderSource) {
        lifecycleScope.launch {
            var moved = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                val targetParent = if (destination.uri.scheme == "file") destination.uri else runCatching {
                    DocumentsContract.buildDocumentUriUsingTree(
                        destination.uri, DocumentsContract.getTreeDocumentId(destination.uri)
                    )
                }.getOrNull()
                videoUris.forEach { key ->
                    val video = videoItems.firstOrNull { it.uri.toString() == key }
                    val sourceParent = video?.parentUri
                    if (video == null || sourceParent == null || targetParent == null ||
                        video.uri.authority != targetParent.authority || (video.uri.scheme == "file") != (targetParent.scheme == "file")) {
                        failed++
                    } else if (video.uri.scheme == "file") {
                        val sourceFile = File(video.uri.path ?: "")
                        val destinationFile = File(targetParent.path ?: "", sourceFile.name)
                        val newUri = runCatching {
                            require(!destinationFile.exists()) { "A file with that name already exists." }
                            java.nio.file.Files.move(sourceFile.toPath(), destinationFile.toPath())
                            Uri.fromFile(destinationFile)
                        }.getOrNull()
                        if (newUri == null) failed++
                        else runCatching { updateVideoReference(video, newUri, video.name, targetParent, destination) }
                            .onSuccess { moved++ }.onFailure { failed++ }
                    } else {
                        val newUri = runCatching {
                            DocumentsContract.moveDocument(contentResolver, video.uri, sourceParent, targetParent)
                        }.getOrNull()
                        if (newUri == null) failed++
                        else {
                            runCatching { updateVideoReference(video, newUri, video.name, targetParent, destination) }
                                .onSuccess { moved++ }.onFailure { failed++ }
                        }
                    }
                }
            }
            operationNotice = if (failed == 0) "Moved $moved video${if (moved == 1) "" else "s"}."
                else "Moved $moved; $failed couldn't be moved by the selected folder provider."
            scanVideos()
        }
    }

    private suspend fun updateVideoReference(
        video: VideoEntry,
        newUri: Uri,
        newName: String,
        newParentUri: Uri?,
        destination: FolderSource?
    ) {
        val oldUri = video.uri.toString()
        val old = database.videoDao().getByUri(oldUri) ?: return
        val newRow = old.copy(
            uri = newUri.toString(),
            sourceUri = destination?.uri?.toString() ?: old.sourceUri,
            sourceName = destination?.name ?: old.sourceName,
            name = newName,
            parentUri = newParentUri?.toString(),
            available = true
        )
        database.withTransaction {
            if (oldUri != newUri.toString()) {
                val assignedTags = database.tagDao().getAssignedTagIds(oldUri)
                val position = database.playbackPositionDao().get(oldUri)
                val watched = database.shortsDao().getWatched(oldUri)
                database.videoDao().upsertAll(listOf(newRow))
                database.tagDao().deleteAssignmentsForVideo(oldUri)
                if (assignedTags.isNotEmpty()) database.tagDao().insertAssignments(
                    assignedTags.map { com.videotagger.app.data.VideoTagCrossRef(newUri.toString(), it) }
                )
                position?.let { database.playbackPositionDao().upsert(it.copy(videoUri = newUri.toString())) }
                watched?.let { database.shortsDao().markWatched(it.copy(videoUri = newUri.toString())) }
                database.playbackPositionDao().delete(oldUri)
                database.shortsDao().deleteWatched(oldUri)
                database.videoDao().deleteByUri(oldUri)
            } else database.videoDao().upsertAll(listOf(newRow))
        }
    }

    private fun deleteVideos(videoUris: Set<String>) {
        lifecycleScope.launch {
            var deleted = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                videoUris.forEach { key ->
                    val uri = Uri.parse(key)
                    val success = if (uri.scheme == "file") {
                        val file = File(uri.path ?: "")
                        file.delete()
                    } else runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }.getOrDefault(false)
                    if (success) deleted++ else failed++
                }
            }
            operationNotice = if (failed == 0) "Deleted $deleted video${if (deleted == 1) "" else "s"}."
                else "Deleted $deleted; $failed couldn't be deleted by the selected folder provider."
            scanVideos()
        }
    }

    private fun trashVideos(videoUris: Set<String>) {
        lifecycleScope.launch {
            var trashed = 0
            var unsupported = 0
            withContext(Dispatchers.IO) {
                videoUris.forEach { key ->
                    val uri = Uri.parse(key)
                    val success = runCatching {
                        if (Build.VERSION.SDK_INT < 37 || uri.scheme != "content") false
                        else {
                            val method = DocumentsContract::class.java.getMethod("trashDocument", android.content.ContentResolver::class.java, Uri::class.java)
                            method.invoke(null, contentResolver, uri) != null
                        }
                    }.getOrDefault(false)
                    if (success) trashed++ else unsupported++
                }
            }
            operationNotice = if (unsupported == 0) "Moved $trashed video${if (trashed == 1) "" else "s"} to Trash."
                else "Moved $trashed to Trash. The selected provider doesn't support Trash for $unsupported file${if (unsupported == 1) "" else "s"}; those files were left untouched."
            scanVideos()
        }
    }

    private fun findDuplicates() {
        if (isFindingDuplicates) return
        lifecycleScope.launch {
            isFindingDuplicates = true
            duplicateGroups = emptyList()
            operationNotice = null
            try {
                val candidates = videoItems.filterNot { it.hidden }.groupBy { it.size }.values.filter { it.size > 1 }.flatten()
                val fingerprints = withContext(Dispatchers.IO) {
                    candidates.mapNotNull { video ->
                        coroutineContext.ensureActive()
                        val hash = video.contentHash ?: hashVideo(video.uri) ?: return@mapNotNull null
                        if (video.contentHash == null) database.videoDao().updateContentHash(video.uri.toString(), hash)
                        hash to video
                    }
                }
                duplicateGroups = fingerprints.groupBy { it.first }.values.filter { it.size > 1 }
                    .map { matches -> DuplicateGroup(matches.first().second.size, matches.map { it.second }) }
                    .sortedByDescending { it.size }
                operationNotice = if (duplicateGroups.isEmpty()) "No exact file duplicates were found."
                    else "Found ${duplicateGroups.size} duplicate group${if (duplicateGroups.size == 1) "" else "s"}. Review them before taking any action."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                operationNotice = "Couldn't finish duplicate detection. Check folder access and try again."
            } finally {
                isFindingDuplicates = false
            }
        }
    }

    private fun hashVideo(uri: Uri): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = contentResolver.openInputStream(uri) ?: return null
        input.use {
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    } catch (_: Exception) { null }

    private fun editTags(videoUris: Set<String>, tagIds: Set<Long>, add: Boolean) {
        scheduleAutoBackup()
        if (videoUris.isNotEmpty() && tagIds.isNotEmpty()) lifecycleScope.launch {
            database.tagDao().editAssignments(videoUris.toList(), tagIds.toList(), add)
        }
    }

    private fun scanVideos() {
        scanJob?.cancel()
        val generation = ++scanGeneration
        scanJob = lifecycleScope.launch {
            isScanning = true
            scannedCount = 0
            scanError = null
            if (sources.isEmpty()) {
                database.videoDao().markAllUnavailable()
                if (generation == scanGeneration) isScanning = false
                return@launch
            }
            try {
                val scanSources = sources
                val oldVideos = database.videoDao().getAll().associateBy { it.uri }
                val folderRules = database.folderRuleDao().getAll().groupBy { it.sourceUri }
                    .mapValues { (_, rows) -> rows.associate { it.folderUri to it.included } }
                val result = withContext(Dispatchers.IO) {
                    val found = LinkedHashMap<String, VideoEntry>()
                    val pendingMetadata = ArrayList<Pair<String, Boolean>>()
                    scanSources.forEach { source ->
                        coroutineContext.ensureActive()
                        val sourceRules = folderRules[source.uri.toString()].orEmpty()
                        if (source.uri.scheme == "file") {
                            if (!allFilesAccessGranted()) throw SecurityException("All files access was revoked")
                            val root = File(source.uri.path ?: error("Invalid storage path"))
                            if (!root.canRead()) throw SecurityException("Storage access is unavailable")
                            suspend fun walk(folder: File, inheritedIncluded: Boolean) {
                                coroutineContext.ensureActive()
                                if (!folder.canRead()) throw SecurityException("Storage folder is unreadable")
                                val folderUri = Uri.fromFile(folder)
                                val included = if (folder.absolutePath == root.absolutePath) inheritedIncluded
                                    else sourceRules[folderUri.toString()] ?: inheritedIncluded
                                (folder.listFiles() ?: throw IllegalStateException("Storage folder could not be listed")).forEach { file ->
                                    coroutineContext.ensureActive()
                                    if (file.isDirectory) {
                                        walk(file, included)
                                    } else if (included && isVideoFile(file)) {
                                        val uri = Uri.fromFile(file)
                                        val uriKey = uri.toString()
                                        val modified = file.lastModified()
                                        val size = file.length()
                                        val previous = oldVideos[uriKey]
                                        val unchanged = previous != null && previous.modified == modified && previous.size == size
                                        val metadata = if (unchanged) metadataFrom(previous) else null
                                        val entry = VideoEntry(
                                            name = file.name ?: "Unnamed video",
                                            uri = uri,
                                            sourceUri = source.uri,
                                            sourceName = source.name,
                                            modified = modified,
                                            size = size,
                                            durationMs = metadata?.durationMs,
                                            width = metadata?.width,
                                            height = metadata?.height,
                                            hasAudio = metadata?.hasAudio,
                                            aspectRatio = metadata?.aspectRatio,
                                            automaticTags = metadata?.automaticTags.orEmpty(),
                                            parentUri = folderUri,
                                            contentHash = if (unchanged) previous?.contentHash else null,
                                            mimeType = metadata?.mimeType, bitrate = metadata?.bitrate, frameRate = metadata?.frameRate,
                                            hidden = previous?.hidden ?: false,
                                            videoCodec = metadata?.videoCodec, audioCodec = metadata?.audioCodec,
                                            audioBitrate = metadata?.audioBitrate
                                        )
                                        if (found.putIfAbsent(uriKey, entry) == null && metadata == null) {
                                            pendingMetadata += uriKey to true
                                        }
                                        if (found.size % 25 == 0) {
                                            withContext(Dispatchers.Main) { scannedCount = found.size }
                                        }
                                    }
                                }
                            }
                            walk(root, true)
                        } else {
                            val root = DocumentFile.fromTreeUri(this@MainActivity, source.uri)
                                ?: throw SecurityException("Selected folder is unavailable")
                            if (!root.canRead()) throw SecurityException("Selected folder is unreadable")
                            run {
                                suspend fun walk(folder: DocumentFile, inheritedIncluded: Boolean) {
                                    coroutineContext.ensureActive()
                                    if (!folder.canRead()) throw SecurityException("Selected folder is unreadable")
                                    val included = if (folder.uri == root.uri) inheritedIncluded
                                        else sourceRules[folder.uri.toString()] ?: inheritedIncluded
                                    folder.listFiles().forEach { file ->
                                        coroutineContext.ensureActive()
                                        if (file.isDirectory) {
                                            walk(file, included)
                                        } else if (included && isVideo(file)) {
                                            val documentId = runCatching { DocumentsContract.getDocumentId(file.uri) }
                                                .getOrNull()?.takeIf { it.isNotBlank() }
                                            val key = if (documentId != null) "${file.uri.authority}:$documentId"
                                                else file.uri.toString()
                                            val uriKey = file.uri.toString()
                                            val modified = file.lastModified()
                                            val size = file.length()
                                            val previous = oldVideos[uriKey]
                                            val unchanged = previous != null && previous.modified == modified && previous.size == size
                                            val metadata = if (unchanged) metadataFrom(previous) else null
                                            val entry = VideoEntry(
                                                name = file.name ?: "Unnamed video", uri = file.uri,
                                                sourceUri = source.uri, sourceName = source.name, modified = modified, size = size,
                                                durationMs = metadata?.durationMs, width = metadata?.width, height = metadata?.height,
                                                hasAudio = metadata?.hasAudio, aspectRatio = metadata?.aspectRatio,
                                                automaticTags = metadata?.automaticTags.orEmpty(), parentUri = folder.uri,
                                                contentHash = if (unchanged) previous?.contentHash else null,
                                                mimeType = metadata?.mimeType, bitrate = metadata?.bitrate, frameRate = metadata?.frameRate,
                                                hidden = previous?.hidden ?: false,
                                                videoCodec = metadata?.videoCodec, audioCodec = metadata?.audioCodec,
                                                audioBitrate = metadata?.audioBitrate
                                            )
                                            if (found.putIfAbsent(key, entry) == null && metadata == null) {
                                                pendingMetadata += key to false
                                            }
                                            if (found.size % 25 == 0) withContext(Dispatchers.Main) { scannedCount = found.size }
                                        }
                                    }
                                }
                                try {
                                    walk(root, true)
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: SecurityException) {
                                    throw error
                                } catch (error: Exception) {
                                    throw IllegalStateException("Selected folder could not be fully scanned", error)
                                }
                            }
                        }
                    }
                    // Saves what has been found so far, so videos appear before their metadata is read.
                    suspend fun persist() {
                    val entities = found.values.map { video -> VideoEntity(
                        uri = video.uri.toString(),
                        sourceUri = video.sourceUri.toString(),
                        sourceName = video.sourceName,
                        name = video.name,
                        modified = video.modified,
                        size = video.size,
                        durationMs = video.durationMs,
                        width = video.width,
                        height = video.height,
                        hasAudio = video.hasAudio,
                        aspectRatio = video.aspectRatio,
                        automaticTags = video.automaticTags.sorted().joinToString("|"),
                        parentUri = video.parentUri?.toString(),
                        contentHash = video.contentHash,
                        mimeType = video.mimeType,
                        bitrate = video.bitrate,
                        frameRate = video.frameRate,
                        hidden = video.hidden,
                        videoCodec = video.videoCodec,
                        audioCodec = video.audioCodec,
                        audioBitrate = video.audioBitrate
                    ) }
                    val changedEntities = entities.filter { row ->
                        val previous = oldVideos[row.uri]
                        previous == null || row.copy(available = previous.available) != previous
                    }
                    database.videoDao().reconcileScan(changedEntities, entities.map { it.uri })
                    }

                    suspend fun readPendingMetadata(pendingKeys: List<String>, concurrency: Int) {
                        pendingKeys.chunked(concurrency).forEach { batch ->
                            coroutineScope {
                                batch.map { key -> async {
                                    val entry = found[key] ?: return@async null
                                    key to entry.withMetadata(readVideoMetadata(this@MainActivity, entry.uri))
                                } }.awaitAll().filterNotNull().forEach { (key, entry) -> found[key] = entry }
                            }
                            persist()
                        }
                    }
                    persist()
                    readPendingMetadata(pendingMetadata.filter { it.second }.map { it.first }, concurrency = SCAN_METADATA_PARALLELISM)
                    readPendingMetadata(pendingMetadata.filterNot { it.second }.map { it.first }, concurrency = 1)
                    found.values.toList()
                }
                scannedCount = result.size
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                scanError = if (sources.any { it.uri.scheme == "file" } && !allFilesAccessGranted())
                    "All files access was revoked. Re-enable it in Android settings to scan internal storage."
                else "Folder access was revoked. Remove and add the folder again."
            } catch (error: Exception) {
                scanError = "Couldn't finish scanning the selected folders. Try rescanning."
            } finally {
                if (generation == scanGeneration) isScanning = false
            }
        }
    }

    private fun isVideo(file: DocumentFile): Boolean = file.isFile && (
        file.type?.startsWith("video/") == true ||
            file.name?.substringAfterLast('.', "")?.lowercase()?.let {
                it in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "mpeg", "mpg")
            } == true
        )
}

private fun readVideoMetadata(context: android.content.Context, uri: Uri): VideoMetadata {
    val retriever = MediaMetadataRetriever()
    return try {
        if (uri.scheme == "file") retriever.setDataSource(uri.path!!) else retriever.setDataSource(context, uri)
        val tracks = readTrackMetadata(context, uri)
        fun intValue(key: Int) = retriever.extractMetadata(key)?.toIntOrNull()
        var width = intValue(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        var height = intValue(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val rotation = intValue(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0
        if (rotation % 180 != 0) {
            val originalWidth = width
            width = height
            height = originalWidth
        }
        val audio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)?.let { it.equals("yes", true) }
        VideoMetadata(
            durationMs = intValue(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong(),
            width = width,
            height = height,
            hasAudio = audio,
            aspectRatio = if (width != null && height != null && height != 0) width.toFloat() / height else null,
            automaticTags = automaticMetadataTags(width, height, audio),
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull(),
            frameRate = tracks.frameRate, videoCodec = tracks.videoCodec, audioCodec = tracks.audioCodec,
            audioBitrate = tracks.audioBitrate
        )
    } catch (_: Exception) {
        VideoMetadata(null, null, null, null, null, emptySet())
    } finally {
        runCatching { retriever.release() }
    }
}

private fun readTrackMetadata(context: android.content.Context, uri: Uri): TrackMetadata {
    val extractor = MediaExtractor()
    return try {
        if (uri.scheme == "file") {
            java.io.FileInputStream(uri.path!!).use { extractor.setDataSource(it.fd) }
        } else {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { extractor.setDataSource(it.fileDescriptor) }
                ?: return TrackMetadata(null, null, null, null)
        }
        var videoCodec: String? = null
        var audioCodec: String? = null
        var frameRate: Float? = null
        var audioBitrate: Int? = null
        for (index in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) {
                videoCodec = mime.substringAfter('/').uppercase()
                frameRate = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrNull()
            } else if (mime.startsWith("audio/")) {
                audioCodec = mime.substringAfter('/').uppercase()
                audioBitrate = runCatching { format.getInteger(MediaFormat.KEY_BIT_RATE) }.getOrNull()
            }
        }
        TrackMetadata(videoCodec, audioCodec, frameRate, audioBitrate)
    } catch (_: Exception) { TrackMetadata(null, null, null, null) }
    finally { runCatching { extractor.release() } }
}

private fun isVideoFile(file: File): Boolean = file.isFile && file.extension.lowercase() in
    setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "mpeg", "mpg")

private fun metadataFrom(video: VideoEntity): VideoMetadata {
    val tags = automaticMetadataTags(video.width, video.height, video.hasAudio)
    return VideoMetadata(video.durationMs, video.width, video.height, video.hasAudio,
        video.aspectRatio ?: if (video.width != null && video.height != null && video.height != 0)
            video.width.toFloat() / video.height else null,
        tags, video.mimeType, video.bitrate, video.frameRate, video.videoCodec, video.audioCodec, video.audioBitrate)
}

private fun automaticMetadataTags(width: Int?, height: Int?, hasAudio: Boolean?): Set<String> = buildSet {
    if (width != null && height != null && width > 0 && height > 0) {
        val shortSide = minOf(width, height)
        add(when {
            shortSide >= 2160 || max(width, height) >= 3840 -> "4K"
            shortSide >= 1440 -> "1440p"
            shortSide >= 1080 -> "1080p"
            shortSide >= 720 -> "720p"
            else -> "${shortSide}p"
        })
        add(when {
            height > width -> "Portrait"
            width > height -> "Landscape"
            else -> "Square"
        })
        add("Aspect ${formatAspectRatio(width.toFloat() / height)}")
    }
    hasAudio?.let { add(if (it) "With audio" else "No audio") }
}

private fun formatAspectRatio(value: Float): String {
    val common = listOf(1f to "1:1", 4f / 3f to "4:3", 3f / 2f to "3:2", 16f / 9f to "16:9", 18f / 9f to "18:9", 21f / 9f to "21:9", 9f / 16f to "9:16")
    return common.minByOrNull { kotlin.math.abs(it.first - value) }
        ?.takeIf { kotlin.math.abs(it.first - value) < 0.035f }?.second
        ?: "%.2f:1".format(value)
}

@Composable
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
private fun LibraryScreen(
    sources: List<FolderSource>,
    videos: List<VideoEntry>,
    tags: List<TagEntity>,
    isScanning: Boolean,
    scannedCount: Int,
    scanError: String?,
    hasAllFilesAccess: Boolean,
    onAddInternalStorage: () -> Unit,
    onAddFolder: () -> Unit,
    onChooseProtectionFolder: () -> Unit,
    onRemoveFolder: (FolderSource) -> Unit,
    onLoadSubfolders: (FolderSource, (List<SubfolderOption>) -> Unit) -> Unit,
    onSetSubfolderIncluded: (FolderSource, Uri, Boolean, (List<SubfolderOption>) -> Unit) -> Unit,
    onRescan: () -> Unit,
    onCreateTag: (String) -> Unit,
    onRenameTag: (Long, String) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onEditTags: (Set<String>, Set<Long>, Boolean) -> Unit,
    shortsPreferences: ShortsPreferencesEntity,
    shortsFilterRules: List<ShortsFilterRuleEntity>,
    watchedShorts: Set<String>,
    playbackPositions: Map<String, Long>,
    onSavePosition: (String, Long) -> Unit,
    onMarkShortWatched: (VideoEntry) -> Unit,
    onResetShortsWatched: (() -> Unit) -> Unit,
    onSaveShortsPreferences: (ShortsPreferencesEntity) -> Unit,
    onSaveShortsRule: (ShortsFilterRuleEntity) -> Unit,
    onClearShortsRule: (String, String) -> Unit,
    duplicateGroups: List<DuplicateGroup>,
    isFindingDuplicates: Boolean,
    operationNotice: String?,
    onClearOperationNotice: () -> Unit,
    onRenameVideo: (VideoEntry, String) -> Unit,
    onMoveVideos: (Set<String>, FolderSource) -> Unit,
    onDeleteVideos: (Set<String>) -> Unit,
    onTrashVideos: (Set<String>) -> Unit,
    onSetVideoHidden: (String, Boolean) -> Unit,
    onFindDuplicates: () -> Unit,
    onRequestTagBackupExport: () -> Unit,
    onRequestTagBackupImport: () -> Unit,
    backupProgressText: String?,
    onCancelTagBackup: () -> Unit,
    playerPreferences: PlayerPreferencesEntity,
    smartProtectionLock: SmartProtectionLockEntity?,
    smartProtectionLockMessage: String?,
    onStartProtectionLock: (Long, String, String, PlayerPreferencesEntity) -> Unit,
    onUnlockProtectionLock: (String, (Boolean) -> Unit) -> Unit,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    galleryPreferences: GalleryPreferencesEntity,
    onSaveGalleryPreferences: (GalleryPreferencesEntity) -> Unit,
    pendingQueue: List<VideoEntry>,
    onSetPendingQueue: (List<VideoEntry>) -> Unit,
    onPlayQueue: () -> Unit,
    visible: Boolean,
    onPlay: (List<VideoEntry>, Int) -> Unit
) {
    // The Shorts player and its censor state live here, not in ShortsFeed, so switching library tabs keeps them.
    val shortsContext = LocalContext.current
    val shortsGpuState = remember { SmartProtectionGpuState() }
    val shortsPlayer = remember { ExoPlayer.Builder(shortsContext).build().apply {
        setVideoEffects(listOf(SmartProtectionGpuEffect(shortsGpuState)))
    } }
    DisposableEffect(shortsPlayer) { onDispose { shortsPlayer.release() } }
    var selectedSource by remember { mutableStateOf<Uri?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sort by remember(galleryPreferences.sortOrder) {
        mutableStateOf(LibrarySort.entries.firstOrNull { it.name == galleryPreferences.sortOrder } ?: LibrarySort.NAME_ASC)
    }
    var layout by remember(galleryPreferences.defaultLayout) {
        mutableStateOf(LibraryLayout.entries.firstOrNull { it.name == galleryPreferences.defaultLayout } ?: LibraryLayout.GRID)
    }
    var showManageSources by remember { mutableStateOf(false) }
    var showFileActions by remember { mutableStateOf(false) }
    var showRenameVideo by remember { mutableStateOf(false) }
    var showMoveVideos by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showDuplicateResults by remember { mutableStateOf(false) }
    var duplicateActionVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var duplicateActionType by remember { mutableStateOf("") }
    var showAppSettings by remember { mutableStateOf(false) }
    var settingsPage by remember { mutableStateOf<String?>(null) }
    var showFilterPanel by remember { mutableStateOf(false) }
    var showLayoutPanel by remember { mutableStateOf(false) }
    var showQueueManager by remember { mutableStateOf(false) }
    var tagsSection by remember { mutableStateOf("MANUAL") }
    var showHiddenVideos by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(LibraryTab.FOLDERS) }
    var browserImmersive by remember { mutableStateOf(false) }
    var browserOpenRequest by remember { mutableStateOf<String?>(null) }
    var sourceChoice by remember { mutableStateOf<String?>(null) }
    val sourceContext = LocalContext.current
    val sourceScope = rememberCoroutineScope()
    var folderContentsOpen by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showTagFilter by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var subfolderSource by remember { mutableStateOf<FolderSource?>(null) }
    var subfolderOptions by remember { mutableStateOf<List<SubfolderOption>>(emptyList()) }
    var subfoldersLoading by remember { mutableStateOf(false) }
    var tileSizeDp by remember(galleryPreferences.thumbnailSizeDp) { mutableIntStateOf(galleryPreferences.thumbnailSizeDp) }
    var showTileMenu by remember { mutableStateOf(false) }
    var showManageTags by remember { mutableStateOf(false) }
    var showAssignTags by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    val gridScrollState = rememberLazyGridState()
    val listScrollState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
    var selectedTagIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var requireAllTags by remember { mutableStateOf(false) }
    var orientationFilters by remember { mutableStateOf<Set<OrientationFilter>>(emptySet()) }
    var audioFilter by remember { mutableStateOf(AudioFilter.ANY) }
    var resolutionFilters by remember { mutableStateOf<Set<ResolutionFilter>>(emptySet()) }
    var aspectFilters by remember { mutableStateOf<Set<AspectFilter>>(emptySet()) }
    var durationSliderRange by remember { mutableStateOf(0f..1f) }
    var newTagName by remember { mutableStateOf("") }
    var tagError by remember { mutableStateOf<String?>(null) }
    var renameTagTarget by remember { mutableStateOf<TagEntity?>(null) }
    var renameTagDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TagEntity?>(null) }
    val activeTagFilter = selectedTagIds
    val selectedVideos = videos.filter { it.uri.toString() in selectedVideoUris }
    val visibleVideos = videos.filterNot { it.hidden }
    val selectedScheme = selectedVideos.map { it.uri.scheme }.distinct().singleOrNull()
    val selectedAuthority = selectedVideos.map { it.uri.authority }.distinct().singleOrNull()
    val moveTargets = when (selectedScheme) {
        "file" -> sources.filter { it.uri.scheme == "file" }
        "content" -> if (selectedAuthority == null) emptyList() else sources.filter { it.uri.authority == selectedAuthority }
        else -> emptyList()
    }
    val selectedFilterCount = listOf(
        orientationFilters.isNotEmpty(),
        aspectFilters.isNotEmpty(),
        audioFilter != AudioFilter.ANY,
        resolutionFilters.isNotEmpty(),
        durationSliderRange.start > 0.0001f || durationSliderRange.endInclusive < 0.9999f
    ).count { it } + activeTagFilter.size

    val matchingVideos = remember(videos, searchQuery, sort, activeTagFilter, requireAllTags,
        orientationFilters, audioFilter, resolutionFilters, aspectFilters, durationSliderRange) {
        val query = searchQuery.trim()
        val durationMinimumSeconds = durationFilterSeconds(durationSliderRange.start)
        val durationMaximumSeconds = durationFilterSeconds(durationSliderRange.endInclusive)
        val durationFilterActive = durationSliderRange.start > 0.0001f || durationSliderRange.endInclusive < 0.9999f
        visibleVideos.asSequence()
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
            .filter { activeTagFilter.isEmpty() || if (requireAllTags) it.tagIds.containsAll(activeTagFilter)
                else it.tagIds.any(activeTagFilter::contains) }
            .filter { video ->
                val width = video.width
                val height = video.height
                orientationFilters.isEmpty() || (width != null && height != null && orientationFilters.any { filter -> when (filter) {
                    OrientationFilter.ANY -> true
                    OrientationFilter.PORTRAIT -> height > width
                    OrientationFilter.LANDSCAPE -> width > height
                    OrientationFilter.SQUARE -> width == height
                } })
            }
            .filter { video -> when (audioFilter) {
                AudioFilter.ANY -> true
                AudioFilter.WITH_AUDIO -> video.hasAudio == true
                AudioFilter.WITHOUT_AUDIO -> video.hasAudio == false
            } }
            .filter { video ->
                videoMatchesResolution(video, resolutionFilters)
            }
            .filter { video ->
                if (!durationFilterActive) true
                else video.durationMs?.let { duration ->
                    val seconds = duration / 1000.0
                    seconds >= durationMinimumSeconds &&
                        (durationSliderRange.endInclusive >= 0.9999f || seconds <= durationMaximumSeconds)
                } ?: false
            }
            .filter { video ->
                val ratio = video.aspectRatio
                aspectFilters.isEmpty() || (ratio != null && aspectFilters.any { filter -> when (filter) {
                    AspectFilter.ANY -> true
                    AspectFilter.WIDE -> ratio >= 1.8f
                    AspectFilter.STANDARD -> ratio in 1.2f..1.8f
                    AspectFilter.TALL -> ratio < 0.9f
                } })
            }
            .let { sequence -> when (sort) {
                LibrarySort.NAME_ASC -> sequence.sortedBy { it.name.lowercase() }
                LibrarySort.NAME_DESC -> sequence.sortedByDescending { it.name.lowercase() }
                LibrarySort.NEWEST -> sequence.sortedByDescending { it.modified }
                LibrarySort.OLDEST -> sequence.sortedBy { it.modified }
                LibrarySort.LARGEST -> sequence.sortedByDescending { it.size }
                LibrarySort.SMALLEST -> sequence.sortedBy { it.size }
                LibrarySort.DURATION -> sequence.sortedByDescending { it.durationMs ?: -1L }
                LibrarySort.RESOLUTION -> sequence.sortedByDescending { (it.width ?: 0).toLong() * (it.height ?: 0).toLong() }
            } }.toList()
    }
    val displayedVideos = remember(matchingVideos, selectedSource) {
        matchingVideos.filter { selectedSource == null || it.sourceUri == selectedSource }
    }

    BackHandler(enabled = visible && currentTab == LibraryTab.FOLDERS && folderContentsOpen) {
        folderContentsOpen = false
        selectedSource = null
        selectionMode = false
        selectedVideoUris = emptySet()
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().alpha(if (visible) 1f else 0f)) {
      Column(Modifier.fillMaxSize()) {
        if (currentTab != LibraryTab.SHORTS && currentTab != LibraryTab.BROWSER && settingsPage != "tagsNested") Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentTab == LibraryTab.FOLDERS && folderContentsOpen) {
                IconButton(onClick = {
                    folderContentsOpen = false
                    selectedSource = null
                    selectionMode = false
                    selectedVideoUris = emptySet()
                }) { Icon(Icons.Default.ArrowBack, contentDescription = "Back to folders") }
            }
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(
                    when (currentTab) {
                        LibraryTab.FOLDERS -> if (folderContentsOpen) sources.firstOrNull { it.uri == selectedSource }?.name ?: "All videos" else "Gallery"
                        LibraryTab.SHORTS -> "Shorts"
                        LibraryTab.TAGS -> "Tags"
                        LibraryTab.QUEUE -> "Queue"
                        LibraryTab.BROWSER -> "Browser"
                    },
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when (currentTab) {
                        LibraryTab.FOLDERS -> if (folderContentsOpen) formatVideoStats(displayedVideos)
                            else "${sources.size} folders · ${formatVideoStats(visibleVideos)}"
                        LibraryTab.SHORTS -> "Swipe to browse"
                        LibraryTab.TAGS -> "Organize your videos"
                        LibraryTab.QUEUE -> "${formatVideoStats(pendingQueue)} · Manual order"
                        LibraryTab.BROWSER -> "Browse the web"
                    },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (currentTab == LibraryTab.FOLDERS && folderContentsOpen && !selectionMode) IconButton(onClick = { showSearch = !showSearch }) {
                Icon(Icons.Default.Search, contentDescription = "Search videos")
            }
            if (currentTab == LibraryTab.FOLDERS && folderContentsOpen && !selectionMode) IconButton(onClick = { selectionMode = true }) {
                Icon(Icons.Default.Checklist, contentDescription = "Select videos")
            }
            if (currentTab == LibraryTab.FOLDERS && !folderContentsOpen) IconButton(
                onClick = onRescan, enabled = sources.isNotEmpty() && !isScanning
            ) { Icon(Icons.Default.Refresh, contentDescription = "Rescan folders") }
            IconButton(onClick = { showAppSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }

        sourceChoice?.let { url ->
            ViewSourceDialog(url = url,
                onDismiss = { sourceChoice = null },
                onInAppBrowser = { browserOpenRequest = url; currentTab = LibraryTab.BROWSER; sourceChoice = null },
                onExternalBrowser = { openSourceExternally(sourceContext, url); sourceChoice = null },
                onOpenInApp = { packageName -> openSourceInApp(sourceContext, url, packageName); sourceChoice = null })
        }
        if (selectionMode) {
            var selectionMenu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${selectedVideoUris.size}", style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    modifier = Modifier.widthIn(min = 28.dp))
                TextButton(onClick = {
                    selectedVideoUris = if (displayedVideos.all { it.uri.toString() in selectedVideoUris }) emptySet()
                        else displayedVideos.map { it.uri.toString() }.toSet()
                    if (selectedVideoUris.isEmpty()) selectionMode = false
                }) { Text(if (displayedVideos.isNotEmpty() && displayedVideos.all { it.uri.toString() in selectedVideoUris }) "Clear" else "All") }
                TextButton(onClick = { showAssignTags = true }, enabled = selectedVideoUris.isNotEmpty()) { Icon(Icons.Default.Label, "Tags") }
                TextButton(onClick = {
                    val additions = displayedVideos.filter { it.uri.toString() in selectedVideoUris }
                    onSetPendingQueue((pendingQueue + additions).distinctBy { it.uri.toString() })
                    selectionMode = false
                    selectedVideoUris = emptySet()
                }, enabled = selectedVideoUris.isNotEmpty()) { Icon(Icons.Default.QueueMusic, "Queue") }
                IconButton(onClick = {
                    val entry = displayedVideos.firstOrNull { it.uri.toString() in selectedVideoUris } ?: return@IconButton
                    sourceScope.launch {
                        val url = resolveVideoSource(sourceContext, entry)
                        if (url == null) Toast.makeText(sourceContext, "No source link is recorded for this video.", Toast.LENGTH_SHORT).show()
                        else sourceChoice = url
                    }
                }, enabled = selectedVideoUris.size == 1) { Icon(Icons.Default.Link, "Source") }
                Box {
                    IconButton(onClick = { selectionMenu = true }, enabled = selectedVideoUris.isNotEmpty()) { Icon(Icons.Default.MoreVert, "More actions") }
                    DropdownMenu(expanded = selectionMenu, onDismissRequest = { selectionMenu = false }) {
                        DropdownMenuItem(text = { Text("File actions") }, onClick = { selectionMenu = false; showFileActions = true })
                    }
                }
                TextButton(onClick = { selectionMode = false; selectedVideoUris = emptySet() }) { Text("Done") }
            }
        } else if (showSearch && currentTab == LibraryTab.FOLDERS && folderContentsOpen) {
            OutlinedTextField(
                value = searchQuery, onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                singleLine = true, placeholder = { Text("Search videos") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp)
            )
        }

        if (currentTab == LibraryTab.FOLDERS && !folderContentsOpen) {
            val filtersActive = selectedFilterCount > 0 || searchQuery.isNotBlank()
            val folderRows = sources.map { source -> source to matchingVideos.filter { it.sourceUri == source.uri } }
                .filter { (_, folderVideos) -> !filtersActive || folderVideos.isNotEmpty() }
            val hiddenFolderCount = sources.size - folderRows.size
            Column(Modifier.weight(1f).fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Folders", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showManageSources = true }) { Text("Manage") }
                    TextButton(onClick = onAddFolder) { Text("+ Add") }
                }
                if (layout == LibraryLayout.GRID) {
                    LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            FolderGridCard(name = "All videos", detail = formatVideoStats(matchingVideos),
                                thumbnail = matchingVideos.firstOrNull(),
                                onClick = { selectedSource = null; folderContentsOpen = true })
                        }
                        items(folderRows, key = { it.first.uri.toString() }) { (source, folderVideos) ->
                            FolderGridCard(name = source.name, detail = formatVideoStats(folderVideos),
                                thumbnail = folderVideos.firstOrNull(),
                                onClick = { selectedSource = source.uri; folderContentsOpen = true })
                        }
                        if (hiddenFolderCount > 0) item(span = { GridItemSpan(2) }) { FolderHiddenHint(hiddenFolderCount) }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        item {
                            FolderBrowseRow(
                                name = "All videos", detail = "${formatVideoStats(matchingVideos)} · All folders", thumbnail = matchingVideos.firstOrNull(),
                                onClick = { selectedSource = null; folderContentsOpen = true }
                            )
                        }
                        items(folderRows, key = { it.first.uri.toString() }) { (source, folderVideos) ->
                            FolderBrowseRow(
                                name = source.name,
                                detail = "${formatVideoStats(folderVideos)} · Local folder",
                                thumbnail = folderVideos.firstOrNull(),
                                onClick = { selectedSource = source.uri; folderContentsOpen = true }
                            )
                        }
                        if (hiddenFolderCount > 0) item { FolderHiddenHint(hiddenFolderCount) }
                    }
                }
            }
        } else if (currentTab == LibraryTab.TAGS) {
            Column(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp, top = if (settingsPage == "tagsNested") 76.dp else 10.dp)) {
                AnimatedSegmentedControl(
                    options = listOf("MANUAL" to "Manual", "AUTOMATIC" to "Automatic"),
                    selected = tagsSection,
                    onSelect = { tagsSection = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.animation.Crossfade(targetState = tagsSection, label = "tagSection") { section ->
                    if (section == "MANUAL") Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Manual tags", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showManageTags = true }) { Text("Manage") }
                        }
                        NewTagField(tags.map { it.name }, onCreateTag, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                        if (tags.isEmpty()) Text("Create tags to organize your videos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            tags.forEach { tag ->
                                val count = visibleVideos.count { tag.id in it.tagIds }
                                Surface(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable {
                                    selectedTagIds = selectedTagIds + tag.id
                                    selectedSource = null
                                    folderContentsOpen = true
                                    currentTab = LibraryTab.FOLDERS
                                }, color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Label, null, tint = MaterialTheme.colorScheme.primary)
                                        Text(tag.name, Modifier.weight(1f).padding(start = 10.dp))
                                        Text("$count", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    } else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        Text("Automatic tags", style = MaterialTheme.typography.titleMedium)
                        Text("Choose which video details Gallery turns into tags.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                        SettingsSwitchCard("Automatic tags", "Generate tags from video properties.", Icons.Default.Label,
                            galleryPreferences.automaticTagsEnabled) { onSaveGalleryPreferences(galleryPreferences.copy(automaticTagsEnabled = it)) }
                        SettingsSwitchCard("Resolution", "Tag videos by their image dimensions.", Icons.Default.Tune,
                            galleryPreferences.automaticResolutionTags) { onSaveGalleryPreferences(galleryPreferences.copy(automaticResolutionTags = it)) }
                        SettingsSwitchCard("Orientation", "Tag videos as portrait, landscape, or square.", Icons.Default.GridView,
                            galleryPreferences.automaticOrientationTags) { onSaveGalleryPreferences(galleryPreferences.copy(automaticOrientationTags = it)) }
                        SettingsSwitchCard("Audio presence", "Tag whether a video contains audio.", Icons.Default.PlayArrow,
                            galleryPreferences.automaticAudioTags) { onSaveGalleryPreferences(galleryPreferences.copy(automaticAudioTags = it)) }
                        SettingsSwitchCard("Aspect ratio", "Tag videos by their width-to-height ratio.", Icons.Default.Tune,
                            galleryPreferences.automaticAspectRatioTags) { onSaveGalleryPreferences(galleryPreferences.copy(automaticAspectRatioTags = it)) }
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        val automaticTags = videos.flatMap { automaticTagLabels(it, galleryPreferences) }.toSortedSet()
                        Text("Available tags", style = MaterialTheme.typography.titleSmall)
                        Text(if (automaticTags.isEmpty()) "No automatic tags available." else automaticTags.joinToString(" · "),
                            Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        } else if (currentTab == LibraryTab.BROWSER) {
            BrowserScreen(Modifier.weight(1f).fillMaxWidth(), immersive = browserImmersive,
                onImmersiveChange = { browserImmersive = it },
                onClose = { browserImmersive = false; currentTab = LibraryTab.FOLDERS },
                openRequest = browserOpenRequest, onOpenRequestHandled = { browserOpenRequest = null })
        } else if (currentTab == LibraryTab.SHORTS) {
            ShortsFeed(
                player = shortsPlayer, smartProtectionGpuState = shortsGpuState,
                sources = sources, videos = videos, tags = tags,
                preferences = shortsPreferences, filterRules = shortsFilterRules,
                playerPreferences = playerPreferences,
                onSavePlayerPreferences = onSavePlayerPreferences,
                onChooseProtectionFolder = onChooseProtectionFolder,
                pendingQueue = pendingQueue,
                onSetPendingQueue = onSetPendingQueue,
                galleryPreferences = galleryPreferences,
                onSaveGalleryPreferences = onSaveGalleryPreferences,
                isActive = visible,
                watchedUris = watchedShorts, playbackPositions = playbackPositions,
                onSavePosition = onSavePosition, onMarkWatched = onMarkShortWatched,
                onResetWatched = onResetShortsWatched,
                onSavePreferences = onSaveShortsPreferences, onSaveRule = onSaveShortsRule,
                onClearRule = onClearShortsRule,
                onClose = { currentTab = LibraryTab.FOLDERS },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else if (currentTab == LibraryTab.QUEUE) {
            Column(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(formatVideoStats(pendingQueue, "queued"), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { showQueueManager = true }) { Icon(Icons.Default.Add, null); Text("Add videos") }
                    TextButton(onClick = onPlayQueue, enabled = pendingQueue.isNotEmpty()) { Icon(Icons.Default.PlayArrow, null); Text("Play") }
                }
                if (pendingQueue.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Videos you add will appear here in playback order.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    itemsIndexed(pendingQueue, key = { _, video -> video.uri.toString() }) { index, video ->
                        key(video.uri.toString()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(
                                MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}", Modifier.width(28.dp), style = MaterialTheme.typography.labelMedium)
                                VideoThumbnail(video, Modifier.size(width = 56.dp, height = 46.dp).clip(RoundedCornerShape(8.dp)))
                                Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                                    Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { val changed = pendingQueue.toMutableList(); val item = changed.removeAt(index); changed.add(index - 1, item); onSetPendingQueue(changed) }, enabled = index > 0) {
                                    Icon(Icons.Default.ArrowUpward, "Move up")
                                }
                                IconButton(onClick = { val changed = pendingQueue.toMutableList(); val item = changed.removeAt(index); changed.add(index + 1, item); onSetPendingQueue(changed) }, enabled = index < pendingQueue.lastIndex) {
                                    Icon(Icons.Default.ArrowDownward, "Move down")
                                }
                                IconButton(onClick = { onSetPendingQueue(pendingQueue.filterIndexed { i, _ -> i != index }) }) {
                                    Icon(Icons.Default.Close, "Remove from queue")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)) {
                if (tags.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = activeTagFilter.isNotEmpty(),
                            onClick = { showTagFilter = true },
                            label = { Text(if (activeTagFilter.isEmpty()) "Filter by tags" else "Tags · ${activeTagFilter.size}") },
                            leadingIcon = { Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        if (activeTagFilter.isNotEmpty()) TextButton(onClick = { selectedTagIds = emptySet() }) {
                            Text("Clear")
                        }
                    }
                }

                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryPillButton(Icons.Default.Tune, "Filters", selectedFilterCount) { showFilterPanel = true }
                    Box {
                        LibraryPillButton(Icons.Default.Sort, librarySortShortLabel(sort), 0) { showSortMenu = true }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            LibrarySort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = {
                                    sort = option
                                    onSaveGalleryPreferences(galleryPreferences.copy(sortOrder = option.name))
                                    showSortMenu = false
                                })
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("${displayedVideos.size}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { showLayoutPanel = true }) {
                        Icon(if (layout == LibraryLayout.GRID) Icons.Default.GridView else Icons.Default.List, contentDescription = "Layout")
                    }
                }

                if (isScanning) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                    Text("Scanning folders… $scannedCount found", Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                scanError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                operationNotice?.let { notice ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(notice, Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onClearOperationNotice) { Text("Dismiss") }
                    }
                }
                backupProgressText?.let { progress ->
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(progress, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = onCancelTagBackup) { Text("Cancel") }
                    }
                }

                if (displayedVideos.isEmpty()) {
                    Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text(if (sources.isEmpty()) "Add a folder to start your library." else "No videos match this view.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (sources.isEmpty()) TextButton(onClick = onAddFolder) { Text("Add video folder") }
                    }
                } else if (layout == LibraryLayout.GRID) {
                    Box(Modifier.weight(1f)) {
                    LazyVerticalGrid(columns = if (galleryPreferences.gridColumns > 0) GridCells.Fixed(galleryPreferences.gridColumns)
                        else GridCells.Adaptive(minSize = tileSizeDp.dp),
                        state = gridScrollState,
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(galleryPreferences.gridSpacingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(galleryPreferences.gridSpacingDp.dp),
                        modifier = Modifier.fillMaxSize()) {
                        items(displayedVideos, key = { it.uri.toString() }) { video ->
                            val selected = video.uri.toString() in selectedVideoUris
                            Card(Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    if (selectionMode) {
                                        selectedVideoUris = if (selected) selectedVideoUris - video.uri.toString()
                                            else selectedVideoUris + video.uri.toString()
                                        if (selectedVideoUris.isEmpty()) selectionMode = false
                                    } else onPlay(displayedVideos, displayedVideos.indexOf(video))
                                },
                                onLongClick = { selectionMode = true; selectedVideoUris = selectedVideoUris + video.uri.toString() }
                            ), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                                Column {
                                    Box {
                                        VideoThumbnail(video, Modifier.fillMaxWidth().height((tileSizeDp * 1.34f).dp)
                                            .clip(RoundedCornerShape(galleryPreferences.thumbnailRadiusDp.dp)))
                                        if (galleryPreferences.showGridInformation && galleryPreferences.showGridDuration) video.durationMs?.let { duration ->
                                            Surface(Modifier.align(Alignment.BottomEnd).padding(6.dp), color = Color.Black.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(6.dp)) {
                                                Text(formatTime(duration), Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        if (galleryPreferences.showPreviewResolutionBadge) videoResolutionLabel(video)?.let { resolution ->
                                            Surface(Modifier.align(Alignment.BottomStart).padding(6.dp), color = Color.Black.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(6.dp)) {
                                                Text("#$resolution", Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        val imageTag = if (galleryPreferences.showGridInformation) tags.firstOrNull { it.id in video.tagIds }?.name
                                            ?: automaticTagLabels(video, galleryPreferences).firstOrNull() else null
                                        imageTag?.let { tag -> Surface(Modifier.align(Alignment.BottomStart).padding(6.dp),
                                            color = Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(6.dp)) {
                                            Text("#$tag", Modifier.padding(horizontal = 6.dp, vertical = 3.dp), maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        } }
                                        if (selected) Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(50)) { Text("✓", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = MaterialTheme.colorScheme.onPrimary) }
                                    }
                                    if (galleryPreferences.showGridInformation) Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        if (galleryPreferences.showGridFilename) Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(video.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelLarge)
                                            IconButton(onClick = { selectedVideoUris = setOf(video.uri.toString()); showAssignTags = true },
                                                modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Default.Label, contentDescription = "Edit tags", modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (selectedSource == null) Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        VideoTagLabels(video, tags)
                                        VideoAutomaticTags(video, galleryPreferences)
                                        if (galleryPreferences.showGridResolution) Text(video.width?.let { w -> video.height?.let { h -> "${w}×${h}" } }.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (galleryPreferences.showGridSize) Text(formatBytes(video.size),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (galleryPreferences.showGridModifiedDate) Text(DateFormat.getDateInstance().format(Date(video.modified)),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    val gridMaxFirst = (displayedVideos.size - gridScrollState.layoutInfo.visibleItemsInfo.size).coerceAtLeast(0)
                    FastScrollRail(displayedVideos.size, gridScrollState.layoutInfo.visibleItemsInfo.size, gridMaxFirst,
                        if (gridMaxFirst == 0) 0f else gridScrollState.firstVisibleItemIndex.toFloat() / gridMaxFirst,
                        galleryPreferences.fastScrollHideDelayMs, galleryPreferences.fastScrollAlwaysVisible,
                        gridScrollState.isScrollInProgress,
                        onSeek = { index -> scrollScope.launch { gridScrollState.scrollToItem(index.coerceIn(0, gridMaxFirst)) } },
                        modifier = Modifier.align(Alignment.CenterEnd))
                    }
                } else {
                    Box(Modifier.weight(1f)) {
                    LazyColumn(state = listScrollState, modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(displayedVideos, key = { it.uri.toString() }) { video ->
                            val selected = video.uri.toString() in selectedVideoUris
                            Card(Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    if (selectionMode) {
                                        selectedVideoUris = if (selected) selectedVideoUris - video.uri.toString()
                                            else selectedVideoUris + video.uri.toString()
                                        if (selectedVideoUris.isEmpty()) selectionMode = false
                                    } else onPlay(displayedVideos, displayedVideos.indexOf(video))
                                },
                                onLongClick = { selectionMode = true; selectedVideoUris = selectedVideoUris + video.uri.toString() }
                            ), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(width = (tileSizeDp * 0.72f).dp, height = (tileSizeDp * 0.54f).dp)
                                        .clip(RoundedCornerShape(galleryPreferences.thumbnailRadiusDp.dp))) {
                                        VideoThumbnail(video, Modifier.fillMaxSize())
                                        if (galleryPreferences.showPreviewResolutionBadge) videoResolutionLabel(video)?.let { resolution ->
                                            Surface(Modifier.align(Alignment.BottomStart).padding(4.dp), color = Color.Black.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(5.dp)) {
                                                Text("#$resolution", Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                    }
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        if (galleryPreferences.showGridInformation && galleryPreferences.showGridFilename) Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                        if (galleryPreferences.showGridInformation) Text(buildList {
                                            if (selectedSource == null) add(video.sourceName)
                                            if (galleryPreferences.showGridDuration) video.durationMs?.let { add(formatTime(it)) }
                                            if (galleryPreferences.showGridResolution) video.width?.let { w -> video.height?.let { h -> add("${w}×${h}") } }
                                            if (galleryPreferences.showGridSize) add(formatBytes(video.size))
                                            if (galleryPreferences.showGridModifiedDate) add(DateFormat.getDateInstance().format(Date(video.modified)))
                                            if (isEmpty()) add("Video")
                                        }.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (galleryPreferences.showGridInformation) {
                                        VideoTagLabels(video, tags)
                                        VideoAutomaticTags(video, galleryPreferences)
                                        }
                                        if (galleryPreferences.showGridInformation) VideoMetadataLabel(video, galleryPreferences)
                                    }
                                    IconButton(onClick = { selectedVideoUris = setOf(video.uri.toString()); showAssignTags = true }) {
                                        Icon(Icons.Default.Label, contentDescription = "Edit tags", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    val listMaxFirst = (displayedVideos.size - listScrollState.layoutInfo.visibleItemsInfo.size).coerceAtLeast(0)
                    FastScrollRail(displayedVideos.size, listScrollState.layoutInfo.visibleItemsInfo.size, listMaxFirst,
                        if (listMaxFirst == 0) 0f else listScrollState.firstVisibleItemIndex.toFloat() / listMaxFirst,
                        galleryPreferences.fastScrollHideDelayMs, galleryPreferences.fastScrollAlwaysVisible,
                        listScrollState.isScrollInProgress,
                        onSeek = { index -> scrollScope.launch { listScrollState.scrollToItem(index.coerceIn(0, listMaxFirst)) } },
                        modifier = Modifier.align(Alignment.CenterEnd))
                    }
                }
            }
        }

        if (currentTab != LibraryTab.SHORTS && currentTab != LibraryTab.BROWSER && !(showAppSettings && settingsPage != null)) FloatingNavBar(
            items = listOf(
                FloatingNavItem("Folders", Icons.Default.Folder),
                FloatingNavItem("Shorts", Icons.Default.PlayArrow, enabled = videos.isNotEmpty()),
                FloatingNavItem("Queue", Icons.Default.QueueMusic),
                FloatingNavItem("Browser", Icons.Default.Public),
                FloatingNavItem("Settings", Icons.Default.Settings),
            ),
            selectedIndex = when {
                showAppSettings -> 4
                currentTab == LibraryTab.FOLDERS -> 0
                currentTab == LibraryTab.SHORTS -> 1
                currentTab == LibraryTab.QUEUE -> 2
                currentTab == LibraryTab.BROWSER -> 3
                else -> -1 // Tags is opened from Settings, so no bar item is selected
            },
            onSelect = { index ->
                if (index != 4) { showAppSettings = false; settingsPage = null }
                when (index) {
                    0 -> { currentTab = LibraryTab.FOLDERS; folderContentsOpen = false; selectionMode = false; selectedVideoUris = emptySet() }
                    1 -> { currentTab = LibraryTab.SHORTS; selectionMode = false }
                    2 -> { currentTab = LibraryTab.QUEUE; selectionMode = false }
                    3 -> { currentTab = LibraryTab.BROWSER; selectionMode = false }
                    else -> { if (showAppSettings) settingsPage = null else showAppSettings = true }
                }
                Unit
            },
        )
      }
      if (currentTab == LibraryTab.FOLDERS && folderContentsOpen && displayedVideos.isNotEmpty() && !selectionMode) {
          FloatingActionButton(
              onClick = { onPlay(displayedVideos.shuffled(), 0) },
              modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 116.dp),
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
          ) {
              Icon(Icons.Default.Shuffle, contentDescription = "Shuffle videos")
          }
      }
      if (visible && showQueueManager) PlaybackQueueDialog(
          videos = pendingQueue, allVideos = videos, currentIndex = -1,
          onChange = onSetPendingQueue, onPlay = { showQueueManager = false; onPlayQueue() },
          onDismiss = { showQueueManager = false }
      )
    }

    if (visible) {
    if (showFilterPanel) ModalBottomSheet(onDismissRequest = { showFilterPanel = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 22.dp)) {
            Text("Filters", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Changes apply immediately.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Video properties", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = {
                    orientationFilters = emptySet(); audioFilter = AudioFilter.ANY
                    resolutionFilters = emptySet(); aspectFilters = emptySet()
                    durationSliderRange = 0f..1f; selectedTagIds = emptySet(); requireAllTags = false
                }) { Text("Clear all") }
            }
            MultiFilterRow("Orientation", listOf(OrientationFilter.PORTRAIT to "Portrait",
                OrientationFilter.LANDSCAPE to "Landscape", OrientationFilter.SQUARE to "Square"), orientationFilters) { filter ->
                orientationFilters = if (filter in orientationFilters) orientationFilters - filter else orientationFilters + filter
            }
            MultiFilterRow("Resolution", listOf(ResolutionFilter.HD to "HD 720p+",
                ResolutionFilter.FULL_HD to "1080p+", ResolutionFilter.UHD to "UHD 2160p+"), resolutionFilters) { filter ->
                resolutionFilters = if (filter in resolutionFilters) resolutionFilters - filter else resolutionFilters + filter
            }
            QuickFilterRow("Audio", AudioFilter.entries.map { it to when (it) {
                AudioFilter.ANY -> "Any"; AudioFilter.WITH_AUDIO -> "With audio"; AudioFilter.WITHOUT_AUDIO -> "No audio"
            } }, audioFilter) { audioFilter = it }
            MultiFilterRow("Aspect ratio", listOf(AspectFilter.WIDE to "Wide", AspectFilter.STANDARD to "Standard",
                AspectFilter.TALL to "Tall"), aspectFilters) { filter ->
                aspectFilters = if (filter in aspectFilters) aspectFilters - filter else aspectFilters + filter
            }
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Duration", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${formatFilterDuration(durationFilterSeconds(durationSliderRange.start))} – ${formatFilterDuration(durationFilterSeconds(durationSliderRange.endInclusive), true)}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (durationSliderRange.start > 0.0001f || durationSliderRange.endInclusive < 0.9999f) {
                        TextButton(onClick = { durationSliderRange = 0f..1f }) { Text("Reset") }
                    }
                }
                RangeSlider(value = durationSliderRange, onValueChange = { durationSliderRange = it },
                    valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("1s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("60m+", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (tags.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text("Tags", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { showFilterPanel = false; showTagFilter = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Label, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(if (activeTagFilter.isEmpty()) "Choose tags" else "${activeTagFilter.size} selected · edit tags")
                }
            }
        }
    }

    if (showLayoutPanel) ModalBottomSheet(onDismissRequest = { showLayoutPanel = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
            Text("Layout", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Changes apply immediately.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(LibraryLayout.GRID to "Grid", LibraryLayout.LIST to "List").forEachIndexed { index, (option, label) ->
                    SegmentedButton(selected = layout == option, onClick = {
                        layout = option
                        onSaveGalleryPreferences(galleryPreferences.copy(defaultLayout = option.name))
                    },
                        shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(label) }
                }
            }
            Text("Preview size", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(92 to "Compact", 108 to "Comfortable", 136 to "Large").forEach { (size, label) ->
                    FilterChip(selected = galleryPreferences.thumbnailSizeDp == size ||
                        (label == "Comfortable" && galleryPreferences.thumbnailSizeDp !in setOf(92, 136)),
                        onClick = {
                            tileSizeDp = size
                            onSaveGalleryPreferences(galleryPreferences.copy(thumbnailSizeDp = size))
                        }, label = { Text(label) })
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Adaptive", 2 to "2 columns", 3 to "3 columns", 4 to "4 columns").forEach { (columns, title) ->
                    FilterChip(selected = galleryPreferences.gridColumns == columns,
                        onClick = { onSaveGalleryPreferences(galleryPreferences.copy(gridColumns = columns)) }, label = { Text(title) })
                }
            }
        }
    }
    if (showTagFilter) {
        AlertDialog(
            onDismissRequest = { showTagFilter = false },
            title = { Text("Filter by tags") },
            text = {
                Column(Modifier.heightIn(max = 480.dp)) {
                    Text("Show videos matching", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !requireAllTags, onClick = { requireAllTags = false },
                            label = { Text("Any selected") })
                        FilterChip(selected = requireAllTags, onClick = { requireAllTags = true },
                            label = { Text("All selected") })
                    }
                    Text(if (selectedTagIds.isEmpty()) "No tags selected · all videos" else "${selectedTagIds.size} selected",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        tags.forEach { tag ->
                            Row(Modifier.fillMaxWidth().clickable {
                                selectedTagIds = if (tag.id in selectedTagIds) selectedTagIds - tag.id else selectedTagIds + tag.id
                            }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = tag.id in selectedTagIds, onCheckedChange = { checked ->
                                    selectedTagIds = if (checked) selectedTagIds + tag.id else selectedTagIds - tag.id
                                })
                                Text(tag.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    TextButton(onClick = { selectedTagIds = emptySet() }) { Text("Clear selection") }
                }
            },
            confirmButton = { TextButton(onClick = { showTagFilter = false }) { Text("Done") } }
        )
    }

    if (showFileActions) AlertDialog(
        onDismissRequest = { showFileActions = false },
        title = { Text("File actions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${selectedVideos.size} selected")
                if (selectedVideos.size == 1) OutlinedButton(onClick = {
                    renameTarget = selectedVideos.single()
                    renameDraft = selectedVideos.single().name
                    showFileActions = false
                    showRenameVideo = true
                }, modifier = Modifier.fillMaxWidth()) { Text("Rename") }
                OutlinedButton(onClick = { showFileActions = false; showMoveVideos = true },
                    enabled = selectedVideos.isNotEmpty() && selectedAuthority != null && selectedVideos.all { it.parentUri != null },
                    modifier = Modifier.fillMaxWidth()) { Text("Move to a source folder") }
                OutlinedButton(onClick = { showFileActions = false; showDeleteConfirmation = true },
                    enabled = selectedVideos.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Delete selected") }
            }
        },
        confirmButton = { TextButton(onClick = { showFileActions = false }) { Text("Cancel") } }
    )

    if (showRenameVideo) AlertDialog(
        onDismissRequest = { showRenameVideo = false },
        title = { Text("Rename video") },
        text = {
            Column {
                Text("Enter the full file name, including its extension.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), label = { Text("File name") })
            }
        },
        confirmButton = { TextButton(onClick = {
            val target = renameTarget
            val newName = renameDraft.trim()
            if (target != null && newName.isNotEmpty()) {
                onRenameVideo(target, newName)
                selectionMode = false
                selectedVideoUris = emptySet()
                showRenameVideo = false
            }
        }, enabled = renameDraft.trim().isNotEmpty() && renameDraft.trim() != renameTarget?.name) { Text("Rename") } },
        dismissButton = { TextButton(onClick = { showRenameVideo = false }) { Text("Cancel") } }
    )

    if (showMoveVideos) AlertDialog(
        onDismissRequest = { showMoveVideos = false },
        title = { Text("Move ${selectedVideos.size} video${if (selectedVideos.size == 1) "" else "s"}") },
        text = {
            if (moveTargets.isEmpty()) Text("No destination source is available through the same document provider.")
            else Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                Text("Choose a source folder. The selected provider must support moves.", style = MaterialTheme.typography.bodySmall)
                moveTargets.forEach { destination ->
                    TextButton(onClick = {
                        onMoveVideos(selectedVideos.map { it.uri.toString() }.toSet(), destination)
                        selectionMode = false
                        selectedVideoUris = emptySet()
                        showMoveVideos = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Folder, contentDescription = null)
                        Text(destination.name, Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showMoveVideos = false }) { Text("Cancel") } }
    )

    if (showDeleteConfirmation) AlertDialog(
        onDismissRequest = { showDeleteConfirmation = false },
        title = { Text("Delete ${selectedVideos.size} video${if (selectedVideos.size == 1) "" else "s"}?") },
        text = { Text(if (selectedVideos.any { it.uri.scheme == "file" })
            "Deleting files from Internal storage permanently removes them. This cannot be undone."
        else "Gallery asks the document provider to move files to trash when supported. Otherwise it permanently deletes the selected files. This cannot be undone.") },
        confirmButton = { TextButton(onClick = {
            onDeleteVideos(selectedVideos.map { it.uri.toString() }.toSet())
            selectionMode = false
            selectedVideoUris = emptySet()
            showDeleteConfirmation = false
        }) { Text("Delete files") } },
        dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") } }
    )

    if (showDuplicateResults) AlertDialog(
        onDismissRequest = { showDuplicateResults = false },
        title = { Text("Duplicate review") },
        text = {
            when {
                isFindingDuplicates -> Column(Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Files with the same size are being compared by SHA-256 content hash.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CircularProgressIndicator()
                }
                duplicateGroups.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gallery compares files with matching sizes, then uses SHA-256 to confirm identical contents. File names do not need to match.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(operationNotice ?: "No exact file duplicates were found.")
                }
                else -> Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Gallery compares files with matching sizes, then groups identical SHA-256 contents. Review copies here; nothing is deleted automatically.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    duplicateGroups.forEachIndexed { index, group ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${group.videos.size} copies · ${formatBytes(group.size)}",
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                group.videos.forEach { video ->
                                    val context = LocalContext.current
                                    val canMoveToTrash by produceState(false, video.uri) {
                                        value = withContext(Dispatchers.IO) { providerSupportsTrash(context, video.uri) }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        VideoThumbnail(video, Modifier.size(width = 48.dp, height = 38.dp).clip(RoundedCornerShape(8.dp)))
                                        Column(Modifier.weight(1f).padding(start = 9.dp).clickable {
                                            onPlay(videos, videos.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0))
                                        }) {
                                            Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                                            Text("${video.sourceName} · ${video.uri.path.orEmpty()}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { duplicateActionVideo = video; duplicateActionType = "MENU" }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Actions for ${video.name}")
                                        }
                                    }
                                    if (duplicateActionVideo?.uri == video.uri && duplicateActionType == "MENU") {
                                        TextButton(onClick = {
                                            onPlay(videos, videos.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0))
                                            duplicateActionVideo = null
                                        }) { Text("Preview / play") }
                                        TextButton(onClick = {
                                            onSetVideoHidden(video.uri.toString(), true)
                                            duplicateActionVideo = null
                                        }) { Text("Hide from Gallery") }
                                        if (canMoveToTrash) TextButton(onClick = {
                                            duplicateActionType = "TRASH_CONFIRM"
                                        }) { Text("Move to Trash") }
                                        TextButton(onClick = { duplicateActionType = "DELETE_CONFIRM" }) { Text("Delete permanently", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showDuplicateResults = false }) { Text("Done") } }
    )

    val duplicateTarget = duplicateActionVideo
    if (duplicateTarget != null && duplicateActionType in setOf("DELETE_CONFIRM", "TRASH_CONFIRM")) AlertDialog(
        onDismissRequest = { duplicateActionVideo = null; duplicateActionType = "" },
        title = { Text(if (duplicateActionType == "DELETE_CONFIRM") "Delete permanently?" else "Move to Trash?") },
        text = { Text(if (duplicateActionType == "DELETE_CONFIRM") "This permanently deletes ${duplicateTarget.name}. This cannot be undone."
            else "Move ${duplicateTarget.name} to the Android Trash? The file will be recoverable if the provider supports it.") },
        confirmButton = { TextButton(onClick = {
            if (duplicateActionType == "DELETE_CONFIRM") onDeleteVideos(setOf(duplicateTarget.uri.toString()))
            else onTrashVideos(setOf(duplicateTarget.uri.toString()))
            duplicateActionVideo = null; duplicateActionType = ""
        }) { Text(if (duplicateActionType == "DELETE_CONFIRM") "Delete permanently" else "Move to Trash") } },
        dismissButton = { TextButton(onClick = { duplicateActionVideo = null; duplicateActionType = "" }) { Text("Cancel") } }
    )

    LaunchedEffect(currentTab) {
        if (currentTab == LibraryTab.BROWSER || currentTab == LibraryTab.SHORTS) { showAppSettings = false; settingsPage = null }
        if (currentTab != LibraryTab.TAGS && settingsPage == "tagsNested") settingsPage = null
    }
    val tagsOpenedFromSettings = settingsPage == "tagsNested" && !showAppSettings && currentTab == LibraryTab.TAGS
    BackHandler(enabled = tagsOpenedFromSettings) { showAppSettings = true; settingsPage = null; currentTab = LibraryTab.FOLDERS }
    if (tagsOpenedFromSettings) Box(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp).background(MaterialTheme.colorScheme.background), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { showAppSettings = true; settingsPage = null; currentTab = LibraryTab.FOLDERS }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back to settings")
            }
            Text("Tags", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
    if (showAppSettings) GallerySettingsDialog(
        onDismiss = { showAppSettings = false },
        page = settingsPage,
        onPageChange = { settingsPage = it },
        sampleVideos = videos.filterNot { it.hidden }.take(30),
        galleryPreferences = galleryPreferences, onSaveGalleryPreferences = onSaveGalleryPreferences,
        playerPreferences = playerPreferences, onSavePlayerPreferences = onSavePlayerPreferences,
        smartProtectionLock = smartProtectionLock, smartProtectionLockMessage = smartProtectionLockMessage,
        onStartProtectionLock = onStartProtectionLock, onUnlockProtectionLock = onUnlockProtectionLock,
        onChooseProtectionFolder = onChooseProtectionFolder,
        shortsPreferences = shortsPreferences, onSaveShortsPreferences = onSaveShortsPreferences,
        onFindDuplicates = { showAppSettings = false; showDuplicateResults = true; onFindDuplicates() },
        isFindingDuplicates = isFindingDuplicates,
        onManageHiddenVideos = { showAppSettings = false; showHiddenVideos = true },
        hiddenVideoCount = videos.count { it.hidden },
        onExportTags = onRequestTagBackupExport, onImportTags = onRequestTagBackupImport,
        onOpenShorts = { showAppSettings = false; currentTab = LibraryTab.SHORTS },
        onOpenTags = { showAppSettings = false; settingsPage = "tagsNested"; currentTab = LibraryTab.TAGS; selectionMode = false }
    )
    if (showHiddenVideos) AlertDialog(
        onDismissRequest = { showHiddenVideos = false },
        title = { Text("Hidden videos") },
        text = {
            val hidden = videos.filter { it.hidden }
            if (hidden.isEmpty()) Text("No videos are hidden.")
            else Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                hidden.forEach { video ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(video.sourceName, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onSetVideoHidden(video.uri.toString(), false) }) { Text("Unhide") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showHiddenVideos = false }) { Text("Done") } }
    )

    if (showManageSources) {
        AlertDialog(
            onDismissRequest = { showManageSources = false },
            title = { Text("Folder sources") },
            text = {
                Column {
                    if (sources.isEmpty()) Text("No folders added yet.")
                    sources.forEach { source ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(source.name, Modifier.weight(1f).padding(horizontal = 8.dp), maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                subfolderSource = source
                                subfolderOptions = emptyList()
                                subfoldersLoading = true
                                onLoadSubfolders(source) { subfolderOptions = it; subfoldersLoading = false }
                            }) { Text("Folders") }
                            IconButton(onClick = { onRemoveFolder(source); if (selectedSource == source.uri) selectedSource = null }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${source.name}")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onAddFolder, modifier = Modifier.fillMaxWidth()) { Text("Add folder") }
                    Spacer(Modifier.height(4.dp))
                    Text(if (hasAllFilesAccess) "Scan shared internal storage directly." else
                        "For whole-device scanning, grant All files access in Android settings. Selected folders work without it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = onAddInternalStorage, modifier = Modifier.fillMaxWidth()) {
                        Text(if (hasAllFilesAccess) "Add shared storage" else "Grant shared storage access")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManageSources = false }) { Text("Done") } }
        )
    }

    subfolderSource?.let { source ->
        AlertDialog(
            onDismissRequest = { subfolderSource = null },
            title = { Text("Subfolders · ${source.name}") },
            text = {
                if (subfoldersLoading) Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else if (subfolderOptions.isEmpty()) Text("No subfolders found.")
                else Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text("Included folders are scanned. Excluded folders are skipped.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    subfolderOptions.forEach { option ->
                        Row(Modifier.fillMaxWidth().padding(start = (option.depth * 14).dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(option.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(checked = option.included, onCheckedChange = { included ->
                                subfoldersLoading = true
                                onSetSubfolderIncluded(source, option.uri, included) { subfolderOptions = it; subfoldersLoading = false }
                            })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { subfolderSource = null }) { Text("Done") } }
        )
    }

    if (showManageTags) {
        AlertDialog(
            onDismissRequest = { showManageTags = false },
            title = { Text("Manage tags") },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newTagName,
                            onValueChange = { newTagName = it; tagError = null },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("New tag") }
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            val normalized = newTagName.trim()
                            if (normalized.isEmpty()) tagError = "Enter a tag name."
                            else if (tags.any { it.name.equals(normalized, ignoreCase = true) }) tagError = "That tag already exists."
                            else { onCreateTag(normalized); newTagName = ""; tagError = null }
                        }) { Text("Add") }
                    }
                    tagError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(8.dp))
                    if (tags.isEmpty()) Text("Create tags to organize videos.")
                    else Column(Modifier.verticalScroll(rememberScrollState())) {
                        tags.forEach { tag ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(tag.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(onClick = { renameTagTarget = tag; renameTagDraft = tag.name }) { Text("Rename") }
                                TextButton(onClick = { deleteTarget = tag }) { Text("Delete") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManageTags = false }) { Text("Done") } }
        )
    }

    if (showAssignTags) {
        val oneVideo = selectedVideoUris.size == 1
        val existingTagIds = videos.firstOrNull { it.uri.toString() in selectedVideoUris }?.tagIds.orEmpty()
        val unionTagIds = selectedVideos.flatMap { it.tagIds }.toSet()
        var assignmentTagIds by remember(showAssignTags, selectedVideoUris) {
            mutableStateOf(if (oneVideo) existingTagIds else unionTagIds)
        }
        AlertDialog(
            onDismissRequest = { showAssignTags = false },
            title = { Text(if (oneVideo) "Edit video tags" else "Tags for ${selectedVideoUris.size} videos") },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    NewTagField(tags.map { it.name }, onCreateTag, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    if (!oneVideo) {
                        Text("Checked tags will be assigned to every selected video; unchecked tags will be removed.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (tags.isEmpty()) Text("Create tags first using the Tags button.")
                    else if (oneVideo) Text("Checked tags will be assigned to this video.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Column(Modifier.verticalScroll(rememberScrollState())) {
                        tags.forEach { tag ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = tag.id in assignmentTagIds, onCheckedChange = { checked ->
                                    assignmentTagIds = if (checked) assignmentTagIds + tag.id else assignmentTagIds - tag.id
                                })
                                Column(Modifier.weight(1f)) {
                                    Text(tag.name)
                                    val assignedCount = selectedVideos.count { tag.id in it.tagIds }
                                    if (assignedCount in 1 until selectedVideos.size) Text("Assigned to $assignedCount of ${selectedVideos.size}",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (tags.isNotEmpty() && oneVideo) Column(Modifier.verticalScroll(rememberScrollState())) {
                        tags.forEach { tag ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = tag.id in assignmentTagIds, onCheckedChange = { checked ->
                                    assignmentTagIds = if (checked) assignmentTagIds + tag.id else assignmentTagIds - tag.id
                                })
                                Text(tag.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (oneVideo) {
                        val toAdd = assignmentTagIds - existingTagIds
                        val toRemove = existingTagIds - assignmentTagIds
                        if (toAdd.isNotEmpty()) onEditTags(selectedVideoUris, toAdd, true)
                        if (toRemove.isNotEmpty()) onEditTags(selectedVideoUris, toRemove, false)
                    } else selectedVideos.forEach { video ->
                        val add = assignmentTagIds - video.tagIds
                        val remove = video.tagIds - assignmentTagIds
                        if (add.isNotEmpty()) onEditTags(setOf(video.uri.toString()), add, true)
                        if (remove.isNotEmpty()) onEditTags(setOf(video.uri.toString()), remove, false)
                    }
                    showAssignTags = false
                }) { Text(if (oneVideo) "Save tags" else "Apply to ${selectedVideos.size} videos") }
            },
            dismissButton = { TextButton(onClick = { showAssignTags = false }) { Text("Cancel") } }
        )
    }

    renameTagTarget?.let { tag ->
        AlertDialog(
            onDismissRequest = { renameTagTarget = null },
            title = { Text("Rename tag") },
            text = { OutlinedTextField(value = renameTagDraft, onValueChange = { renameTagDraft = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val normalized = renameTagDraft.trim()
                    if (normalized.isNotEmpty() && tags.none { it.id != tag.id && it.name.equals(normalized, true) }) {
                        onRenameTag(tag.id, normalized)
                        renameTagTarget = null
                    } else tagError = "Enter a unique tag name."
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTagTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${tag.name}?") },
            text = { Text("This removes the tag from all videos. The videos and files are not deleted.") },
            confirmButton = { TextButton(onClick = { onDeleteTag(tag.id); deleteTarget = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
    }
}

@Composable
private fun VideoTagLabels(video: VideoEntry, tags: List<TagEntity>) {
    val names = tags.filter { it.id in video.tagIds }.map { it.name }
    if (names.isNotEmpty()) {
        Text(names.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

private fun automaticTagLabels(video: VideoEntry, preferences: GalleryPreferencesEntity): Set<String> {
    if (!preferences.automaticTagsEnabled) return emptySet()
    return video.automaticTags.filterTo(mutableSetOf()) { label ->
        when {
            label == "With audio" || label == "No audio" -> preferences.automaticAudioTags
            label == "Portrait" || label == "Landscape" || label == "Square" -> preferences.automaticOrientationTags
            label.startsWith("Aspect ") -> preferences.automaticAspectRatioTags
            else -> preferences.automaticResolutionTags
        }
    }
}

@Composable
private fun VideoAutomaticTags(video: VideoEntry, preferences: GalleryPreferencesEntity) {
    val labels = automaticTagLabels(video, preferences)
    if (labels.isNotEmpty()) {
        Text("Auto · ${labels.sorted().joinToString(" · ")}", maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun VideoMetadataLabel(video: VideoEntry, preferences: GalleryPreferencesEntity) {
    val resolution = if (preferences.showGridResolution && video.width != null && video.height != null) "${max(video.width, video.height)}p" else null
    val orientation = if (!preferences.showGridResolution) null else when {
        video.width == null || video.height == null -> null
        video.height > video.width -> "Portrait"
        video.width > video.height -> "Landscape"
        else -> "Square"
    }
    val duration = if (preferences.showGridDuration) video.durationMs?.let { ms -> "%d:%02d".format(ms / 60000, (ms / 1000) % 60) } else null
    val ratio = if (preferences.showGridResolution) video.aspectRatio?.let { "${formatAspectRatio(it)} ratio" } else null
    val labels = listOfNotNull(resolution, orientation, ratio, duration, video.videoCodec,
        video.frameRate?.let { "%.0f fps".format(it) }, video.bitrate?.let { formatBytes(it.toLong()) + "/s" },
        video.hasAudio?.let { if (it) "Audio" else "Silent" })
    if (labels.isNotEmpty()) Text(labels.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun VideoThumbnail(
    video: VideoEntry,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    prefetchOnly: Boolean = false
) {
    val context = LocalContext.current
    val itemKey = "${video.uri}:${video.modified}:${video.size}"
    val bitmap by produceState<Bitmap?>(initialValue = ThumbnailCache.get(itemKey), key1 = itemKey) {
        if (value == null) {
            value = ThumbnailCache.load(context, video, itemKey, prefetchOnly)
        }
    }
    key(itemKey) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(bitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale)
            } else {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GallerySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    fill: Color = MaterialTheme.colorScheme.primary,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        track = { state ->
            val range = state.valueRange
            val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
            val fraction = ((state.value - range.start) / span).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(fill))
            }
        },
        thumb = {
            Box(Modifier.size(17.dp).shadow(3.dp, RoundedCornerShape(50)).background(LocalGalleryPalette.current.text, RoundedCornerShape(50)))
        },
    )
}

@Composable
private fun FolderGridCard(name: String, detail: String, thumbnail: VideoEntry?, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                if (thumbnail != null) VideoThumbnail(thumbnail, Modifier.fillMaxSize())
                else Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(detail, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FolderHiddenHint(count: Int) {
    Text("$count ${if (count == 1) "folder" else "folders"} hidden: no videos match the current filters",
        Modifier.fillMaxWidth().padding(vertical = 10.dp), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FolderBrowseRow(
    name: String,
    detail: String,
    thumbnail: VideoEntry?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (thumbnail != null) {
                VideoThumbnail(thumbnail, Modifier.size(56.dp).clip(RoundedCornerShape(11.dp)))
            } else {
                Surface(Modifier.size(56.dp), shape = RoundedCornerShape(11.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> "%.0f MB".format(bytes / (1024.0 * 1024))
    else -> "%.0f KB".format(bytes / 1024.0)
}

private fun formatResolutionHeight(format: YtDlpFormat): Int? {
    val quality = format.quality.ifBlank { format.formatNote }
    Regex("(?i)(?:^|[^0-9])(\\d{2,4})\\s*[x×]\\s*(\\d{2,4})(?:$|[^0-9])")
        .find(quality)?.groupValues?.getOrNull(2)?.toIntOrNull()?.let { return it }
    Regex("(?i)(\\d{3,4})\\s*p\\b").find(quality)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return null
}

private fun formatResolutionDimensions(format: YtDlpFormat): Pair<Int, Int>? {
    val quality = format.quality.ifBlank { format.formatNote }
    return Regex("(?i)(\\d{2,4})\\s*[x×]\\s*(\\d{2,4})").find(quality)?.let { match ->
        val width = match.groupValues[1].toIntOrNull() ?: return@let null
        val height = match.groupValues[2].toIntOrNull() ?: return@let null
        width to height
    }
}

private fun formatResolutionKey(format: YtDlpFormat): String = formatResolutionDimensions(format)?.let { "${it.first}x${it.second}" }
    ?: formatResolutionHeight(format)?.let { "${it}p" }
    ?: format.quality.ifBlank { format.formatNote }.ifBlank { "unknown-resolution" }

private fun formatResolutionLabel(format: YtDlpFormat): String = formatResolutionDimensions(format)?.let { "${it.first}×${it.second}" }
    ?: formatResolutionHeight(format)?.let { "${it}p" }
    ?: format.quality.ifBlank { format.formatNote }.ifBlank { "Resolution unavailable" }

/** Applies the PuryFi body detector and the chosen face detector, and returns the threshold for this mode. */
private fun PlayerPreferencesEntity.puryFiLabels(): Set<String> = PuryFiCategories.parse(smartProtectionPuryFiCategories)

private fun PlayerPreferencesEntity.withPuryFiLabel(label: String, enabled: Boolean): PlayerPreferencesEntity {
    val labels = puryFiLabels().toMutableSet()
    if (enabled) labels.add(label) else labels.remove(label)
    return copy(smartProtectionPuryFiCategories = PuryFiCategories.format(labels))
}

internal fun PlayerPreferencesEntity.smartProtectionCategories(): Set<String> = buildSet {
    addAll(puryFiLabels())
    if (protectFace) add("face")
    if (protectFace && protectFemaleFace) add("face_female")
    if (protectFace && protectMaleFace) add("face_male")
}

/** Applies detector routing and returns the existing "Detection sensitivity" value used for PuryFi. */
internal fun PlayerPreferencesEntity.applySmartProtectionTuning(): Float {
    SmartProtectionTuning.bodyDetector = BodyDetectorKind.PURYFI
    SmartProtectionTuning.facePaddingFraction = smartProtectionFacePadding / 100f
    SmartProtectionTuning.bodyPaddingFraction = smartProtectionBodyPadding / 100f
    SmartProtectionTuning.faceDetector = if (smartProtectionFaceDetector == "PURYFI") FaceDetectorKind.PURYFI else FaceDetectorKind.ML_KIT
    return smartProtectionConfidence
}

internal fun PlayerPreferencesEntity.smartProtectionCategoryThresholds(): Map<String, Float> = buildMap {
    smartProtectionAnusConfidence?.let { put("anus", it) }
    smartProtectionNudeBreastsConfidence?.let { put("nude_breasts", it) }
    smartProtectionNippleConfidence?.let { put("nipple", it) }
    smartProtectionPenisConfidence?.let { put("penis", it) }
    smartProtectionVaginaConfidence?.let { put("vagina", it) }
}

private data class SmartOverlaySettings(
    val confidence: Float,
    val categoryThresholds: Map<String, Float>,
    val enabledCategories: Set<String>,
    val areaMode: String,
    val samplingIntervalMs: Int,
    val resizeMode: Int
)

@Composable
private fun SmartProtectionOverlay(
    gpuState: SmartProtectionGpuState,
    texture: TextureView?,
    playbackPlayer: Player,
    samplingIntervalMs: Int,
    enabled: Boolean,
    confidence: Float,
    categoryThresholds: Map<String, Float>,
    enabledCategories: Set<String>,
    censorStyle: String,
    areaMode: String,
    censorIntensity: Int,
    censorColor: Int,
    reverseMode: Boolean,
    borderEnabled: Boolean = false,
    borderColor: Int = -1,
    borderWidth: Int = 4,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    customImagePath: String,
    customImageScale: Int,
    customImagePadding: Int,
    customImageOpacity: Int,
    customImageMode: String,
    customImageFolderUri: String,
    customImageRotation: String,
    customImageIntervalSeconds: Int,
    customImageRefreshToken: Int,
    customImagePaths: String = "",
    customImageFit: String = "FIT",
    customImageAutoRotate: Boolean = true,
    videoKey: String,
    showStatus: Boolean,
    performanceBottomPadding: Dp = 64.dp,
) {
    val context = LocalContext.current
    val detector = remember(context) { SmartProtectionDetector.shared(context) }
    SideEffect {
        gpuState.setRenderSettings(enabled, censorStyle, censorIntensity, censorColor, reverseMode, customImageOpacity,
            customImageScale, customImagePadding, borderEnabled = borderEnabled, borderColor = borderColor,
            borderPixels = borderWidth, fitMode = customImageFit, autoRotate = customImageAutoRotate)
    }
    val modelProgress by SmartProtectionModelManager.progress.collectAsState()
    var customCensorBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var folderCensorImages by remember(customImageFolderUri, customImagePaths) { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedFolderCensorImage by remember(customImageFolderUri, customImagePaths) { mutableStateOf<Uri?>(null) }
    var invalidFolderCensorImages by remember(customImageFolderUri, customImagePaths) { mutableStateOf<Set<Uri>>(emptySet()) }
    val multiCensorImages = remember(customImagePaths) { customImagePaths.split('\n').filter { it.isNotBlank() }.map { Uri.fromFile(File(it)) } }
    val rotatingMode = customImageMode == "FOLDER" || customImageMode == "MULTIPLE"
    val rotatingImages = if (customImageMode == "MULTIPLE") multiCensorImages else folderCensorImages
    var detections by remember { mutableStateOf<List<SmartProtectionDetector.Detection>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var analyzed by remember { mutableStateOf(false) }
    var inferenceTimeMs by remember { mutableLongStateOf(0L) }
    var segmentationNotice by remember { mutableStateOf<String?>(null) }
    val lastProtectionErrorLog = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val lastInferenceLog = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    LaunchedEffect(customImageFolderUri) {
        invalidFolderCensorImages = emptySet()
        folderCensorImages = withContext(Dispatchers.IO) { scanCustomCensorFolderImages(context, customImageFolderUri) }
    }
    LaunchedEffect(customImageMode, rotatingImages, customImageRotation, customImageIntervalSeconds,
        if (customImageRotation == "EVERY_VIDEO") videoKey else "playback-session", customImageRefreshToken) {
        if (!rotatingMode || rotatingImages.isEmpty()) {
            selectedFolderCensorImage = null
            return@LaunchedEffect
        }
        fun selectNext() {
            val current = selectedFolderCensorImage
            val valid = rotatingImages.filterNot { it in invalidFolderCensorImages }
            val candidates = valid.filterNot { it == current }
            selectedFolderCensorImage = (candidates.ifEmpty { valid }).randomOrNull()
        }
        selectNext()
        val intervalMs = when (customImageRotation) {
            "EVERY_5_SECONDS" -> 5_000L
            "EVERY_10_SECONDS" -> 10_000L
            "EVERY_30_SECONDS" -> 30_000L
            "EVERY_MINUTE" -> 60_000L
            "CUSTOM_INTERVAL" -> customImageIntervalSeconds.coerceIn(5, 3600) * 1000L
            else -> null
        }
        if (intervalMs != null && rotatingImages.size > 1) while (isActive) {
            delay(intervalMs)
            selectNext()
        }
    }
    LaunchedEffect(customImagePath, customImageMode, selectedFolderCensorImage) {
        val selectedUri = selectedFolderCensorImage.takeIf { rotatingMode }
        val decoded = withContext(Dispatchers.IO) {
            selectedUri?.let { decodeCustomCensorBitmap(context, it, 1024) }
                ?: customImagePath.takeIf { it.isNotBlank() }?.let { decodeCustomCensorBitmap(it, 1024) }
        }
        if (selectedUri != null && decoded == null) {
            invalidFolderCensorImages = invalidFolderCensorImages + selectedUri
            selectedFolderCensorImage = rotatingImages.filterNot { it in invalidFolderCensorImages }.randomOrNull()
        }
        if (isActive) {
            val previous = customCensorBitmap
            customCensorBitmap = decoded
            gpuState.setCustomImage(decoded)
            if (previous != null && previous !== decoded && !previous.isRecycled) previous.recycle()
        } else decoded?.recycle()
    }
    DisposableEffect(detector) { onDispose {
        gpuState.setDetections(emptyList(), accurate = false)
        gpuState.setCustomImage(null)
        customCensorBitmap?.takeIf { !it.isRecycled }?.recycle()
    } }
    DisposableEffect(playbackPlayer) {
        AppDiagnostics.recordInformation(context, "Smart Protection", "Overlay entered",
            "The censor overlay entered composition", "player=${System.identityHashCode(playbackPlayer)}")
        onDispose {
            AppDiagnostics.recordInformation(context, "Smart Protection", "Overlay left",
                "The censor overlay left composition", "player=${System.identityHashCode(playbackPlayer)}")
        }
    }
    // Settings, texture and video size are read live through rememberUpdatedState, so changing them doesn't restart the loop.
    // The loop restarts only when the player, enabled state or video changes.
    val latestTexture = rememberUpdatedState(texture)
    var videoAspectState by remember(playbackPlayer) { mutableFloatStateOf(videoAspectOf(playbackPlayer.videoSize)) }
    DisposableEffect(playbackPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoAspectState = videoAspectOf(videoSize)
                logVideoSize(context, playbackPlayer, "onVideoSizeChanged", videoSize)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                logVideoSize(context, playbackPlayer, "onPlaybackStateChanged=$playbackState", playbackPlayer.videoSize)
            }
        }
        playbackPlayer.addListener(listener)
        videoAspectState = videoAspectOf(playbackPlayer.videoSize)
        logVideoSize(context, playbackPlayer, "listenerAttached", playbackPlayer.videoSize)
        onDispose { playbackPlayer.removeListener(listener) }
    }
    val latestVideoAspect = rememberUpdatedState(videoAspectState)
    val resetKey = remember { mutableStateOf<String?>(null) }
    val latestSettings = rememberUpdatedState(SmartOverlaySettings(confidence, categoryThresholds, enabledCategories,
        areaMode, samplingIntervalMs, resizeMode))
    LaunchedEffect(playbackPlayer, enabled, videoKey) {
        val settings by latestSettings
        val loopId = java.util.UUID.randomUUID().toString().take(6)
        val loopStartedAt = System.currentTimeMillis()
        AppDiagnostics.recordInformation(context, "Smart Protection", "Detection loop started",
            "A detection loop started", "loop=$loopId; texture=${System.identityHashCode(texture)}; player=${System.identityHashCode(playbackPlayer)}")
        // Clear the censor only when the video or the enabled state changes, not on every loop start.
        if (!enabled || resetKey.value != videoKey) {
            resetKey.value = videoKey
            detections = emptyList()
            gpuState.setDetections(emptyList(), settings.areaMode == "ACCURATE")
            error = null
            analyzed = false
            inferenceTimeMs = 0L
            if (!enabled) return@LaunchedEffect
        }
        val tracks = mutableListOf<SmartTrack>()
        var lastAnalyzedPositionMs = Long.MIN_VALUE
        var lastObservedPositionMs = Long.MIN_VALUE
        var adaptiveCaptureMaxDimension = 960
        val pool = SmartFramePool()
        // Latest-frame queue with one slot: a newer capture drops the waiting frame, which goes back to the pool.
        val frames = Channel<SmartCapturedFrame>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST) { dropped ->
            dropped.bitmap.recycle()
        }
        // Detection runs off the main thread; capture keeps sampling while it works.
        var samples = 0
        var misses = 0
        var firstSampleLogged = false
        var errorCount = 0
        var sizeWaitLogged = false
        val worker = launch(Dispatchers.Default) {
            for (captured in frames) {
                try {
                    val frame = captured.bitmap
                    // Like the extension, the model sees only the video: bars around a Fit video are cropped away first.
                    val region = PuryFiGeometry.cropRegion(frame.width, frame.height, captured.videoAspect, captured.resizeMode)
                    val modelInput = if (region == null) frame
                        else Bitmap.createBitmap(frame, region[0], region[1], region[2], region[3])
                    val result = try {
                        // Detections a little below the setting are kept, but only to continue an existing track.
                        detector.detect(modelInput, (settings.confidence - TRACK_KEEP_MARGIN).coerceAtLeast(0.05f),
                            settings.enabledCategories, settings.categoryThresholds)
                    } finally {
                        if (modelInput !== frame) modelInput.recycle()
                    }
                    val inView = if (region == null) result.detections
                        else PuryFiGeometry.regionToView(result.detections, region, frame.width, frame.height)
                    val refineStarted = System.nanoTime()
                    // Masks are not shrunk: shrinking uncovered body parts. Only the detector output is used.
                    val refinedDetections = mergeDuplicateFaces(inView)
                    val refineMs = (System.nanoTime() - refineStarted) / 1_000_000L
                    samples++
                    if (refinedDetections.isEmpty()) misses++
                    val previous = detections
                    val smoothed = smoothCensorDetections(previous, refinedDetections)
                    updateSmartTracks(tracks, smoothed, captured.positionMs) { detection ->
                        detection.confidence >= (settings.categoryThresholds[detection.label] ?: settings.confidence)
                    }
                    // Boxes lead the face's motion, so the censor covers where it is going, not only where it was.
                    // Merged again here: a coasting track and a new detection of the same face must not both be drawn.
                    val currentDetections = mergeDuplicateFaces(tracks.map { leadBox(it.detection, it.velocityX, it.velocityY) })
                    // Tagged with the frame's playback position so the GPU effect shows it on the matching frame.
                    val videoSpace = PuryFiGeometry.mapToVideoFrame(currentDetections, captured.videoAspect,
                        frame.width.toFloat() / frame.height, captured.resizeMode)
                    if (captured.generation == gpuState.currentGeneration) {
                        gpuState.setDetections(videoSpace, settings.areaMode == "ACCURATE", frame.width, frame.height, captured.positionMs)
                    }
                    if (!firstSampleLogged) {
                        firstSampleLogged = true
                        AppDiagnostics.recordInformation(context, "Smart Protection", "First sample",
                            "First detection sample of this run", "sample_pos_ms=${captured.positionMs}; loop=$loopId; player=${System.identityHashCode(playbackPlayer)}")
                    }
                    withContext(Dispatchers.Main) {
                        detections = currentDetections
                        inferenceTimeMs = result.elapsedMs
                        segmentationNotice = result.segmentationNotice
                        error = null
                        analyzed = true
                    }
                    val now = System.currentTimeMillis()
                    val last = lastInferenceLog.get()
                    if (now - last >= 3_000L && lastInferenceLog.compareAndSet(last, now)) {
                        AppDiagnostics.recordInformation(context, "Smart Protection", "YOLO inference timing",
                            "A local frame inference completed",
                            "model=${if (result.usedSegmentation) SmartProtectionDetector.SEGMENTATION_ASSET_NAME else SmartProtectionDetector.MODEL_NAME}; segmentation=${result.usedSegmentation}; provider=${result.executionProvider}; elapsed_ms=${result.elapsedMs}; ${result.stageTimings}; refine_ms=$refineMs; samples=$samples; misses=$misses; errors=$errorCount; frame=${frame.width}x${frame.height}; crop=${region?.joinToString("x") ?: "full"}; view_aspect=${"%.3f".format(frame.width.toFloat() / frame.height)}; video_aspect=${"%.3f".format(captured.videoAspect)}; resize=${captured.resizeMode}; confidence=${settings.confidence}; enabled_categories=${settings.enabledCategories.size}; loop=$loopId")
                    }
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    errorCount++
                    tracks.clear()
                    gpuState.holdThenClear(SMART_ERROR_HOLD_MS)
                    withContext(Dispatchers.Main) {
                        error = failure.message ?: "Detector could not analyze this frame"
                        detections = emptyList()
                        analyzed = true
                    }
                    gpuState.setDetections(emptyList(), settings.areaMode == "ACCURATE", 1, 1, captured.positionMs)
                    val now = System.currentTimeMillis()
                    val last = lastProtectionErrorLog.get()
                    if (now - last >= 60_000L && lastProtectionErrorLog.compareAndSet(last, now)) {
                        AppDiagnostics.recordError(context, "Smart Protection", "Running detector",
                            "Local model inference failed", failure,
                            contextDetails = "model=${SmartProtectionDetector.MODEL_NAME}; confidence=${settings.confidence}; enabled_categories=${settings.enabledCategories.joinToString(",")}")
                    }
                    delay(1200)
                } finally {
                    captured.bitmap.recycle()
                }
            }
        }
        try {
            while (isActive) {
                val surface = latestTexture.value
                if (surface != null && surface.isAvailable && surface.width > 0 && surface.height > 0) {
                    val positionMs = playbackPlayer.currentPosition.coerceAtLeast(0L)
                    val positionDelta = if (lastObservedPositionMs == Long.MIN_VALUE) 0L else positionMs - lastObservedPositionMs
                    val seekDiscontinuity = lastObservedPositionMs != Long.MIN_VALUE &&
                        (positionDelta < -120L || positionDelta > 2_000L)
                    if (seekDiscontinuity) {
                        detections = emptyList()
                        gpuState.bumpGeneration()
                        gpuState.setDetections(emptyList(), settings.areaMode == "ACCURATE")
                        tracks.clear()
                    }
                    lastObservedPositionMs = positionMs
                    val adaptive = settings.samplingIntervalMs == -1
                    if (adaptive) {
                        adaptiveCaptureMaxDimension = when {
                            adaptiveCaptureMaxDimension == 960 && inferenceTimeMs > 650L -> 800
                            adaptiveCaptureMaxDimension == 800 && inferenceTimeMs > 650L -> 640
                            adaptiveCaptureMaxDimension == 640 && inferenceTimeMs < 350L -> 800
                            adaptiveCaptureMaxDimension == 800 && inferenceTimeMs < 350L -> 960
                            else -> adaptiveCaptureMaxDimension
                        }
                    }
                    val maxDimension = if (adaptive) adaptiveCaptureMaxDimension else SmartProtectionTuning.detectionMaxDimension
                    val ratio = minOf(1f, maxDimension / max(surface.width, surface.height).toFloat())
                    val frameWidth = (surface.width * ratio).roundToInt().coerceAtLeast(1)
                    val frameHeight = (surface.height * ratio).roundToInt().coerceAtLeast(1)
                    val intervalMs = when {
                        settings.samplingIntervalMs == 0 -> 0L
                        adaptive -> inferenceTimeMs.coerceIn(100L, 1_000L)
                        else -> settings.samplingIntervalMs.coerceIn(50, 1_000).toLong()
                    }
                    val due = lastAnalyzedPositionMs == Long.MIN_VALUE || seekDiscontinuity ||
                        (intervalMs == 0L && positionMs != lastAnalyzedPositionMs) ||
                        positionMs - lastAnalyzedPositionMs >= intervalMs
                    // No sample is taken until the aspect is known: from the size callback, or from the decoded format.
                    val sampleAspect: Float? = latestVideoAspect.value.takeIf { it > 0f } ?: formatAspectOf(playbackPlayer)
                    if (sampleAspect == null && !sizeWaitLogged && System.currentTimeMillis() - loopStartedAt > 5000L) {
                        sizeWaitLogged = true
                        AppDiagnostics.recordWarning(context, "Smart Protection", "Waiting for video size",
                            "Sampling is paused until the decoder reports a video size",
                            "player=${System.identityHashCode(playbackPlayer)}; state=${playbackPlayer.playbackState}; size=${playbackPlayer.videoSize.width}x${playbackPlayer.videoSize.height}")
                    }
                    if (due && sampleAspect != null) {
                        try {
                            // The uncensored frame from the GPU effect: the TextureView shows the censor, which the model must not see.
                            val request = gpuState.requestInputFrame()
                            val filled = withContext(Dispatchers.IO) {
                                runCatching { request.get(1, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull()
                            }
                            if (filled == null) {
                                request.cancel(true)
                            } else {
                                lastAnalyzedPositionMs = positionMs
                                val videoAspect: Float = sampleAspect
                                if (!frames.trySend(SmartCapturedFrame(filled, gpuState.latestPresentationMs.takeIf { it >= 0L } ?: positionMs, videoAspect, settings.resizeMode,
                                    gpuState.currentGeneration)).isSuccess) filled.recycle()
                            }
                        } catch (failure: Exception) {
                            if (failure is kotlinx.coroutines.CancellationException) throw failure
                            val now = System.currentTimeMillis()
                            val last = lastProtectionErrorLog.get()
                            if (now - last >= 60_000L && lastProtectionErrorLog.compareAndSet(last, now)) {
                                AppDiagnostics.recordError(context, "Smart Protection", "Extracting video frame",
                                    "Could not capture a frame for local analysis", failure,
                                    contextDetails = "model=${SmartProtectionDetector.MODEL_NAME}; frame=${frameWidth}x${frameHeight}")
                            }
                        }
                    }
                }
                delay(50)
            }
        } finally {
            AppDiagnostics.recordInformation(context, "Smart Protection", "Detection loop stopped",
                "A detection loop stopped", "loop=$loopId")
            frames.cancel()
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { worker.join() }
            pool.close()
        }
    }
    if (enabled) {
        Box(Modifier.fillMaxSize()) {
            if (showStatus) {
                val message = when {
                    rotatingMode && rotatingImages.isEmpty() && customImagePath.isNotBlank() ->
                        "Censor images unavailable · using saved image"
                    rotatingMode && rotatingImages.isEmpty() ->
                        "Censor images empty or unavailable · using solid mask"
                    rotatingMode && selectedFolderCensorImage == null && customImagePath.isNotBlank() ->
                        "Censor images could not be opened · using saved image"
                    rotatingMode && selectedFolderCensorImage == null ->
                        "Censor images could not be opened · using solid mask"
                    modelProgress.installing -> "Installing ${modelProgress.modelName} segmentation · ${modelProgress.percent}% · box protection active"
                    modelProgress.error != null -> "Segmentation model install failed · box protection active"
                    segmentationNotice != null -> segmentationNotice!!.take(100)
                    error != null -> "Smart Protection: ${error!!.take(80)}"
                    detections.isNotEmpty() -> "Protected · ${detections.size} region${if (detections.size == 1) "" else "s"} · ${inferenceTimeMs}ms"
                    analyzed -> "Smart Protection active · no regions detected"
                    else -> "Analyzing video locally…"
                }
                if (message != null) Surface(
                    Modifier.align(Alignment.BottomEnd).padding(end = 64.dp, bottom = performanceBottomPadding),
                    shape = RoundedCornerShape(14.dp), color = Color.Black.copy(alpha = 0.75f)
                ) { Text(message, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Color.White, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun decodeCustomCensorBitmap(path: String, maxDimension: Int): Bitmap? {
    val file = File(path)
    if (!file.isFile || file.length() !in 1..16_777_216L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) return null
    var sample = 1
    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    })
}

private fun scanCustomCensorFolderImages(context: android.content.Context, folderUri: String): List<Uri> {
    if (folderUri.isBlank()) return emptyList()
    val root = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) }.getOrNull()
        ?.takeIf { it.isDirectory } ?: return emptyList()
    return runCatching {
        root.listFiles().asSequence().filter { file ->
            file.isFile && (file.length() == 0L || file.length() in 1..16_777_216L) &&
                file.name?.substringAfterLast('.', "")?.lowercase() in setOf("png", "jpg", "jpeg", "webp")
        }.sortedBy { it.name?.lowercase().orEmpty() }.map { it.uri }.toList()
    }.getOrDefault(emptyList())
}

private fun decodeCustomCensorBitmap(context: android.content.Context, uri: Uri, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) return null
    var sample = 1
    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) sample *= 2
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input -> BitmapFactory.decodeStream(input, null,
            BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }) }
    }.getOrNull()
}

private fun persistCustomCensorImage(context: android.content.Context, uri: Uri): String? {
    val extension = when (context.contentResolver.getType(uri)?.lowercase()) {
        "image/png" -> "png"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/webp" -> "webp"
        else -> return null
    }
    val directory = File(context.filesDir, "smart_protection/censor_images")
    if (!directory.exists() && !directory.mkdirs()) return null
    val temp = File(directory, "${java.util.UUID.randomUUID()}.tmp")
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().buffered().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > 16_777_216L) throw IllegalArgumentException("Choose an image smaller than 16 MB.")
                    output.write(buffer, 0, read)
                }
            }
        } ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(temp.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0 || options.outWidth > 8192 || options.outHeight > 8192) {
            throw IllegalArgumentException("Choose a valid PNG, JPG, or WebP image.")
        }
        val target = File(directory, "${java.util.UUID.randomUUID()}.$extension")
        if (!temp.renameTo(target)) throw IllegalStateException("Could not save the selected censor image.")
        target.absolutePath
    } catch (error: Exception) {
        null
    } finally { temp.delete() }
}

private fun logVideoSize(context: Context, player: Player, event: String, videoSize: androidx.media3.common.VideoSize) {
    AppDiagnostics.recordInformation(context, "Smart Protection", "Video size", "Video size event",
        "event=$event; width=${videoSize.width}; height=${videoSize.height}; pixel_ratio=${videoSize.pixelWidthHeightRatio}; " +
            "rotation=${videoSize.unappliedRotationDegrees}; state=${player.playbackState}; player=${System.identityHashCode(player)}; " +
            "time=${System.currentTimeMillis()}")
}

/** Aspect from the decoded track's format, used only when the size callback has not reported one. */
private fun formatAspectOf(player: Player): Float? {
    val format = (player as? ExoPlayer)?.videoFormat ?: return null
    if (format.width <= 0 || format.height <= 0) return null
    val pixelRatio = if (format.pixelWidthHeightRatio > 0f) format.pixelWidthHeightRatio else 1f
    val aspect = format.width.toFloat() * pixelRatio / format.height
    return if (format.rotationDegrees % 180 != 0) 1f / aspect else aspect
}

/** Display aspect of the decoded video (width/height, pixel ratio and rotation applied); 0 when unknown. */
private fun videoAspectOf(videoSize: androidx.media3.common.VideoSize): Float {
    if (videoSize.width <= 0 || videoSize.height <= 0) return 0f
    val pixelRatio = if (videoSize.pixelWidthHeightRatio > 0f) videoSize.pixelWidthHeightRatio else 1f
    val aspect = videoSize.width.toFloat() * pixelRatio / videoSize.height
    return if (videoSize.unappliedRotationDegrees % 180 != 0) 1f / aspect else aspect
}

private class SmartCapturedFrame(val bitmap: Bitmap, val positionMs: Long, val videoAspect: Float, val resizeMode: Int,
    val generation: Int = 0)

/** Reuses capture bitmaps so each sample doesn't allocate a new full-frame bitmap. */
private class SmartFramePool(private val maxFree: Int = 3) {
    private val free = kotlin.collections.ArrayDeque<Bitmap>()
    private var closed = false

    @Synchronized fun obtain(width: Int, height: Int): Bitmap {
        while (free.isNotEmpty()) {
            val bitmap = free.removeFirst()
            if (!bitmap.isRecycled && bitmap.width == width && bitmap.height == height) return bitmap
            if (!bitmap.isRecycled) bitmap.recycle()
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    }

    @Synchronized fun release(bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        if (!closed && free.size < maxFree) free.addLast(bitmap) else bitmap.recycle()
    }

    @Synchronized fun close() {
        closed = true
        while (free.isNotEmpty()) free.removeFirst().takeIf { !it.isRecycled }?.recycle()
    }
}

/**
 * One box per face. Overlapping face detections (the same face found twice, for example with and without an ML Kit
 * contour) collapse into one: the detection with a contour mask wins, otherwise the most confident. Other labels are kept.
 */
private fun mergeDuplicateFaces(detections: List<SmartProtectionDetector.Detection>): List<SmartProtectionDetector.Detection> {
    val faces = detections.filter { it.label.startsWith("face") }
        .sortedWith(compareByDescending<SmartProtectionDetector.Detection> { it.mask != null }.thenByDescending { it.confidence })
    val keptFaces = ArrayList<SmartProtectionDetector.Detection>()
    for (face in faces) {
        if (keptFaces.none { it.label == face.label && overlapOfSmaller(it, face) > 0.6f }) keptFaces += face
    }
    return detections.filterNot { it.label.startsWith("face") } + keptFaces
}

/** Share of the smaller box that the other box covers. */
private fun overlapOfSmaller(a: SmartProtectionDetector.Detection, b: SmartProtectionDetector.Detection): Float {
    val intersection = maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left)) *
        maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
    val smaller = minOf((a.right - a.left) * (a.bottom - a.top), (b.right - b.left) * (b.bottom - b.top))
    return intersection / smaller.coerceAtLeast(1e-8f)
}

/** After an inference failure, the last censor mask is held this long, then cleared until a new result arrives. */
private const val SMART_ERROR_HOLD_MS = 500L

private fun smoothCensorDetections(
    previous: List<SmartProtectionDetector.Detection>,
    current: List<SmartProtectionDetector.Detection>
): List<SmartProtectionDetector.Detection> = current.map { detection ->
    val match = previous.asSequence().filter { it.label == detection.label }
        .maxByOrNull { old -> censorBoxIou(old, detection) }
        ?.takeIf { censorBoxIou(it, detection) >= 0.5f }
    if (match == null || detection.mask != null) detection else detection.copy(
        left = detection.left * 0.72f + match.left * 0.28f,
        top = detection.top * 0.72f + match.top * 0.28f,
        right = detection.right * 0.72f + match.right * 0.28f,
        bottom = detection.bottom * 0.72f + match.bottom * 0.28f
    )
}

/** How far below the setting a detection may score and still continue a track that is already censored. */
private const val TRACK_KEEP_MARGIN = 0.2f

/** How far ahead of its motion a censor box reaches, in milliseconds of travel at the track's velocity. */
private const val TRACK_LEAD_MS = 150L

/** How long a face track keeps moving on its own after its last detection. Time based, not per check. */
private const val TRACK_MAX_COAST_MS = 400L

/** While a face is lost, its speed halves every this many milliseconds, so the box slows down instead of sliding on. */
private const val COAST_HALF_LIFE_MS = 150.0

/** Fastest a track may move, in frame widths or heights per millisecond (1.5 widths per second). */
private const val MAX_TRACK_SPEED = 0.0015f

/** [velocityX]/[velocityY] are per millisecond. [predictedAtMs] is the time [detection] was last moved to; [seenAtMs] the last real match. */
private class SmartTrack(var detection: SmartProtectionDetector.Detection, var velocityX: Float,
    var velocityY: Float, var predictedAtMs: Long, var seenAtMs: Long, var seen: SmartProtectionDetector.Detection)

private fun moveDetection(d: SmartProtectionDetector.Detection, dx: Float, dy: Float): SmartProtectionDetector.Detection {
    val width = d.right - d.left
    val height = d.bottom - d.top
    val left = (d.left + dx).coerceIn(0f, 1f - width)
    val top = (d.top + dy).coerceIn(0f, 1f - height)
    return d.copy(left = left, top = top, right = left + width, bottom = top + height)
}

/**
 * Keeps a track per face. Each new detection is matched against the track's predicted position, which moves the
 * last box along its velocity to [nowMs]. A matched detection updates the track and its velocity. An unmatched track
 * keeps moving on its velocity until [TRACK_MAX_COAST_MS] has passed since its last match. A new track starts only from
 * a detection that passes [startsTrack].
 */
private fun updateSmartTracks(tracks: MutableList<SmartTrack>,
    detections: List<SmartProtectionDetector.Detection>,
    nowMs: Long,
    startsTrack: (SmartProtectionDetector.Detection) -> Boolean): List<SmartProtectionDetector.Detection> {
    val unmatched = detections.toMutableList()
    val next = ArrayList<SmartTrack>(detections.size + tracks.size)
    for (track in tracks) {
        val elapsed = (nowMs - track.predictedAtMs).coerceIn(0L, TRACK_MAX_COAST_MS).toFloat()
        val predicted = moveDetection(track.detection, track.velocityX * elapsed, track.velocityY * elapsed)
        val best = unmatched.filter { it.label == predicted.label }.maxByOrNull { censorBoxIou(predicted, it) }
        if (best != null && censorBoxIou(predicted, best) >= 0.1f) {
            unmatched.remove(best)
            // Velocity is measured from the last real detection, not from a coasted (predicted) box.
            val old = track.seen
            val dt = (nowMs - track.seenAtMs).coerceAtLeast(1L).toFloat()
            track.velocityX = (((best.left + best.right) - (old.left + old.right)) / 2f / dt).coerceIn(-MAX_TRACK_SPEED, MAX_TRACK_SPEED)
            track.velocityY = (((best.top + best.bottom) - (old.top + old.bottom)) / 2f / dt).coerceIn(-MAX_TRACK_SPEED, MAX_TRACK_SPEED)
            // ML Kit sometimes drops the contour for a frame. Keep the outline of the same face instead of falling back to a box.
            val carriedMask = if (best.mask == null) track.seen.mask?.takeIf { censorBoxIou(track.seen, best) >= 0.5f } else null
            track.detection = if (carriedMask != null) best.copy(mask = carriedMask) else best
            track.seen = best
            track.predictedAtMs = nowMs
            track.seenAtMs = nowMs
            next += track
        } else if (nowMs - track.seenAtMs <= TRACK_MAX_COAST_MS) {
            val decay = Math.pow(0.5, elapsed / COAST_HALF_LIFE_MS).toFloat()
            track.velocityX *= decay
            track.velocityY *= decay
            track.detection = predicted
            track.predictedAtMs = nowMs
            next += track
        }
    }
    for (detection in unmatched) if (startsTrack(detection)) next += SmartTrack(detection, 0f, 0f, nowMs, nowMs, detection)
    tracks.clear()
    tracks += next
    return next.map { it.detection }
}

/** Stretches the edge of [d] that faces its motion by [TRACK_LEAD_MS] of travel. [vx]/[vy] are per millisecond. */
private fun leadBox(d: SmartProtectionDetector.Detection, vx: Float, vy: Float): SmartProtectionDetector.Detection {
    val dx = vx * TRACK_LEAD_MS
    val dy = vy * TRACK_LEAD_MS
    return d.copy(
        left = if (dx < 0f) (d.left + dx).coerceAtLeast(0f) else d.left,
        right = if (dx > 0f) (d.right + dx).coerceAtMost(1f) else d.right,
        top = if (dy < 0f) (d.top + dy).coerceAtLeast(0f) else d.top,
        bottom = if (dy > 0f) (d.bottom + dy).coerceAtMost(1f) else d.bottom
    )
}

private fun censorBoxIou(a: SmartProtectionDetector.Detection, b: SmartProtectionDetector.Detection): Float {
    val intersection = maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left)) *
        maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
    val areaA = (a.right - a.left) * (a.bottom - a.top)
    val areaB = (b.right - b.left) * (b.bottom - b.top)
    return intersection / (areaA + areaB - intersection).coerceAtLeast(1e-8f)
}

@Composable
@OptIn(UnstableApi::class)
private fun InAppVideoPlayer(
    videos: List<VideoEntry>,
    allVideos: List<VideoEntry>,
    isCustomQueue: Boolean,
    manualQueue: List<VideoEntry>,
    onSetManualQueue: (List<VideoEntry>) -> Unit,
    onPlayManualQueue: () -> Unit,
    onQueueChange: (List<VideoEntry>, Int) -> Unit,
    tags: List<TagEntity>,
    startIndex: Int,
    playbackPositions: Map<String, Long>,
    preferences: PlayerPreferencesEntity,
    volumeWarningEnabled: Boolean,
    volumeWarningThreshold: Int,
    onSavePosition: (String, Long) -> Unit,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    onChooseProtectionFolder: () -> Unit,
    onEditTags: (Set<String>, Set<Long>, Boolean) -> Unit,
    onCreateTag: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var inPlayerCensorFolderCount by remember(preferences.smartProtectionCustomImageFolderUri) { mutableIntStateOf(0) }
    LaunchedEffect(preferences.smartProtectionCustomImageFolderUri) {
        inPlayerCensorFolderCount = withContext(Dispatchers.IO) {
            scanCustomCensorFolderImages(context, preferences.smartProtectionCustomImageFolderUri).size
        }
    }
    val inPlayerCensorImageScope = rememberCoroutineScope()
    val inPlayerCensorImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) inPlayerCensorImageScope.launch {
            val savedPath = withContext(Dispatchers.IO) { persistCustomCensorImage(context, uri) }
            if (savedPath != null) {
                onSavePlayerPreferences(preferences.copy(smartProtectionCustomImagePath = savedPath,
                    smartProtectionCustomImageMode = "SINGLE", smartProtectionCensorStyle = "CUSTOM_IMAGE"))
            } else Toast.makeText(context, "Could not save this censor image.", Toast.LENGTH_LONG).show()
        }
    }
    val externalAudioConnected = rememberExternalAudioOutputConnected()
    val latestPlayerPreferences = rememberUpdatedState(preferences)
    val latestExternalAudioConnected = rememberUpdatedState(externalAudioConnected)
    val activity = context as? ComponentActivity
    val originalRequestedOrientation = remember { activity?.requestedOrientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    val animationScope = rememberCoroutineScope()
    val queueState = remember { mutableStateOf(videos) }
    val customQueueState = rememberUpdatedState(isCustomQueue)
    LaunchedEffect(videos) { queueState.value = videos }
    var transitioningVideo by remember { mutableStateOf(false) }
    var playerDragOffset by remember { mutableFloatStateOf(0f) }
    var playerViewportWidth by remember { mutableFloatStateOf(1f) }
    var playerTransitionPreviewIndex by remember { mutableIntStateOf(-1) }
    var pinnedPlayerPreview by remember { mutableStateOf(false) }
    var playerFrameReady by remember { mutableStateOf(false) }
    val originalScreenBrightness = remember { activity?.window?.attributes?.screenBrightness ?: -1f }
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var videoZoom by remember(currentIndex) { mutableFloatStateOf(1f) }
    var videoPan by remember(currentIndex) { mutableStateOf(Offset.Zero) }
    var controlsVisible by remember { mutableStateOf(true) }
    var bottomPanelPx by remember { mutableIntStateOf(0) }
    val bottomPanelDp = with(LocalDensity.current) { bottomPanelPx.toDp() }
    val sessionStartedAt = remember { SystemClock.elapsedRealtime() }
    var sessionElapsedMs by remember { mutableLongStateOf(0L) }
    var sessionTimerVisible by remember { mutableStateOf(false) }
    LaunchedEffect(sessionStartedAt) {
        while (isActive) {
            sessionElapsedMs = (SystemClock.elapsedRealtime() - sessionStartedAt).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    var controlsExpanded by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    KeepScreenAwakeDuringPlayback(isPlaying)
    var playerTextureView by remember { mutableStateOf<TextureView?>(null) }
    val smartProtectionGpuState = remember { SmartProtectionGpuState() }
    fun updatePlayerVideoBounds(playerView: PlayerView) {
        val texture = playerView.videoSurfaceView as? TextureView
        playerTextureView = texture
    }
    var fillMode by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var repeatCurrent by remember { mutableStateOf(false) }
    val repeatCurrentState = rememberUpdatedState(repeatCurrent)
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showPlayerSettings by remember { mutableStateOf(false) }
    var switchSettings by remember { mutableStateOf(SwitchSourceStore.load(context)) }
    var switchPosition by remember { mutableIntStateOf(-1) }
    val protectionPreferences = if (switchPosition >= 0) preferences.withSwitchProtection(switchSettings) else preferences
    var customImageRefreshToken by remember { mutableIntStateOf(0) }
    var showPlayerTagPicker by remember { mutableStateOf(false) }
    var showPlaybackQueue by remember { mutableStateOf(false) }
    var showPlaybackEnded by remember { mutableStateOf(false) }
    var playbackErrorMessage by remember { mutableStateOf<String?>(null) }
    val configuration = LocalConfiguration.current
    val portraitOrientation = configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    var seekFeedback by remember { mutableStateOf("") }
    var seekFeedbackForward by remember { mutableStateOf(true) }
    var volumeWarningShown by remember { mutableStateOf(false) }
    var showVolumeWarning by remember { mutableStateOf(false) }
    var playerTagIds by remember(currentIndex) { mutableStateOf(queueState.value.getOrNull(currentIndex)?.tagIds.orEmpty()) }
    val savedPositions = remember { mutableStateMapOf<String, Long>().apply { putAll(playbackPositions) } }
    LaunchedEffect(playbackPositions) { playbackPositions.forEach { (uri, pos) -> savedPositions[uri] = pos } }

    val player = remember { ExoPlayer.Builder(context).build().apply {
        playWhenReady = true
        setVideoEffects(listOf(SmartProtectionGpuEffect(smartProtectionGpuState)))
    } }

    fun loadVideo(index: Int) {
        if (index !in queueState.value.indices) return
        val leavingSwitch = switchPosition >= 0
        switchPosition = -1
        if (!leavingSwitch && player.currentMediaItem != null && currentIndex in queueState.value.indices && player.playbackState != Player.STATE_ENDED) {
            val currentUri = queueState.value[currentIndex].uri.toString()
            val currentPosition = player.currentPosition.coerceAtLeast(0L)
            savedPositions[currentUri] = currentPosition
            onSavePosition(currentUri, currentPosition)
        }
        currentIndex = index
        playerFrameReady = false
        playerTransitionPreviewIndex = index
        pinnedPlayerPreview = true
        val video = queueState.value[index]
        try {
            player.setMediaItem(MediaItem.fromUri(video.uri))
            player.prepare()
        } catch (error: Exception) {
            AppDiagnostics.recordError(context, "Video Player", "Loading local video", "Playback initialization failed", error,
                contextDetails = "playback_state=${player.playbackState}; position_ms=${player.currentPosition.coerceAtLeast(0L)}")
            playbackErrorMessage = "This video could not be opened. See Settings → Diagnostics & Crash Reports for details."
            controlsVisible = true
            playerFrameReady = true
            pinnedPlayerPreview = false
            playerTransitionPreviewIndex = -1
            return
        }
        player.repeatMode = if (repeatCurrentState.value)
            Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(playbackSpeed)
        val savedTarget = savedPositions[video.uri.toString()] ?: 0L
        if (savedTarget > 0L) {
            // Seek only once the player is READY: a seek issued straight after prepare() was lost on device.
            val seekListener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState != Player.STATE_READY) return
                    player.removeListener(this)
                    if (player.currentMediaItem?.localConfiguration?.uri != video.uri) return
                    val beforeMs = player.currentPosition
                    player.seekTo(savedTarget)
                    AppDiagnostics.recordInformation(context, "Smart Protection", "Seek to saved position",
                        "The video opened at a saved position",
                        "target_ms=$savedTarget; before_ms=$beforeMs; player=${System.identityHashCode(player)}")
                }
            }
            player.addListener(seekListener)
        } else {
            player.seekTo(0L)
        }
        val currentVolume = mediaVolumePercent(context)
        val latestPreferences = latestPlayerPreferences.value
        val suppressForExternalAudio = latestPreferences.disableWarningWhenHeadphones && latestExternalAudioConnected.value
        val warn = latestPreferences.volumeWarning && !suppressForExternalAudio && !volumeWarningShown &&
            currentVolume > 0 && currentVolume >= latestPreferences.volumeWarningThreshold
        if (warn) {
            volumeWarningShown = true
            showVolumeWarning = true
        }
        player.playWhenReady = !warn
        controlsVisible = false
    }

    LaunchedEffect(externalAudioConnected, currentIndex, preferences.volumeWarning,
        preferences.disableWarningWhenHeadphones, preferences.volumeWarningThreshold) {
        val suppress = externalAudioConnected && preferences.disableWarningWhenHeadphones
        if (suppress && showVolumeWarning) {
            showVolumeWarning = false
            player.play()
        } else if (!suppress && preferences.volumeWarning && !volumeWarningShown &&
            mediaVolumePercent(context) > 0 && mediaVolumePercent(context) >= preferences.volumeWarningThreshold &&
            currentIndex in queueState.value.indices) {
            volumeWarningShown = true
            showVolumeWarning = true
            player.pause()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val video = queueState.value.getOrNull(currentIndex) ?: return
                    val mode = (if (repeatCurrentState.value) PlaybackEndAction.REPEAT else PlaybackEndStore.load(context)).name
                    when (mode) {
                        "REPEAT" -> { player.seekTo(0); player.play() }
                        "STOP" -> controlsVisible = true
                        else -> if (currentIndex < queueState.value.lastIndex) {
                            savedPositions[video.uri.toString()] = 0L
                            onSavePosition(video.uri.toString(), 0L)
                            loadVideo(currentIndex + 1)
                        } else {
                            controlsVisible = true
                            showPlaybackEnded = true
                        }
                    }
                }
            }
            override fun onRenderedFirstFrame() {
                val renderedUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                val expectedUri = queueState.value.getOrNull(currentIndex)?.uri?.toString()
                if (renderedUri != null && renderedUri == expectedUri) {
                    playerFrameReady = true
                    pinnedPlayerPreview = false
                    playerTransitionPreviewIndex = -1
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                val failedVideo = queueState.value.getOrNull(currentIndex)
                AppDiagnostics.recordError(context, "Video Player", "Decoding or playing media", "Video playback failed", error,
                    contextDetails = "error_code=${error.errorCodeName}; playback_state=${player.playbackState}; position_ms=${player.currentPosition.coerceAtLeast(0L)}; automatic_skip=${currentIndex < queueState.value.lastIndex}")
                if (currentIndex < queueState.value.lastIndex) {
                    failedVideo?.let { playbackErrorMessage = "Skipped unavailable video: ${it.name}" }
                    loadVideo(currentIndex + 1)
                } else {
                    player.pause()
                    controlsVisible = true
                    playerFrameReady = true
                    pinnedPlayerPreview = false
                    playerTransitionPreviewIndex = -1
                    playbackErrorMessage = failedVideo?.let { "Couldn't play ${it.name}. It may have been moved, deleted, or become unavailable." }
                        ?: "This video is unavailable."
                }
            }
        }
        player.addListener(listener)
        loadVideo(startIndex)
        onDispose {
            if (switchPosition < 0 && currentIndex in queueState.value.indices) {
                val uri = queueState.value[currentIndex].uri.toString()
                val pos = player.currentPosition.coerceAtLeast(0L)
                savedPositions[uri] = pos
                onSavePosition(uri, pos)
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, controlsLocked, showSpeedMenu) {
        if (controlsVisible && isPlaying && !showSpeedMenu) { delay(3500); controlsVisible = false }
    }
    LaunchedEffect(player) {
        while (true) {
            if (!isSeeking) {
                position = player.currentPosition.coerceAtLeast(0L)
                duration = max(player.duration, 0L)
                seekValue = if (duration > 0) position.toFloat() / duration else 0f
            }
            delay(250)
        }
    }
    LaunchedEffect(player, currentIndex, isPlaying) {
        while (true) {
            if (isPlaying && switchPosition < 0 && currentIndex in queueState.value.indices && player.currentPosition > 0) {
                val uri = queueState.value[currentIndex].uri.toString()
                val currentPosition = player.currentPosition.coerceAtLeast(0L)
                savedPositions[uri] = currentPosition
                onSavePosition(uri, currentPosition)
            }
            delay(2000)
        }
    }

    BackHandler { onClose() }
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).hide(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
            )
            WindowInsetsControllerCompat(window, window.decorView).systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { window ->
                val attributes = window.attributes
                attributes.screenBrightness = originalScreenBrightness
                window.attributes = attributes
                WindowInsetsControllerCompat(window, window.decorView).show(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                )
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
            activity?.requestedOrientation = originalRequestedOrientation
        }
    }

                Box(Modifier.fillMaxSize().background(Color.Black)) {
        listOf(currentIndex - 1, currentIndex + 1).filter { it in queueState.value.indices }.forEach { index ->
        VideoThumbnail(queueState.value[index], Modifier.size(1.dp).alpha(0f), prefetchOnly = true)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = videoZoom; scaleY = videoZoom
                translationX = videoPan.x + if (videoZoom <= 1.001f) playerDragOffset else 0f
                translationY = videoPan.y
            },
            factory = { viewContext -> (android.view.LayoutInflater.from(viewContext)
                .inflate(R.layout.player_view_texture, null, false) as PlayerView).apply {
                useController = false
                resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                setPlayer(player)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                updatePlayerVideoBounds(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePlayerVideoBounds(this) }
                (videoSurfaceView as? TextureView)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePlayerVideoBounds(this) }
            } },
                update = {
                it.player = player
                it.resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                updatePlayerVideoBounds(it)
            }
        )
        SmartProtectionOverlay(
            gpuState = smartProtectionGpuState,
            texture = playerTextureView,
            playbackPlayer = player,
            samplingIntervalMs = protectionPreferences.smartProtectionSamplingIntervalMs,
            resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT,
            enabled = protectionPreferences.smartProtectionEnabled,
            confidence = protectionPreferences.applySmartProtectionTuning(),
            categoryThresholds = protectionPreferences.smartProtectionCategoryThresholds(),
            enabledCategories = protectionPreferences.smartProtectionCategories(),
            censorStyle = protectionPreferences.smartProtectionCensorStyle,
            areaMode = protectionPreferences.smartProtectionAreaMode,
            censorIntensity = protectionPreferences.activeCensorIntensity(),
            censorColor = protectionPreferences.smartProtectionCensorColor,
            reverseMode = protectionPreferences.smartProtectionReverseMode,
            borderEnabled = protectionPreferences.smartProtectionBorderEnabled,
            borderColor = protectionPreferences.smartProtectionBorderColor,
            borderWidth = protectionPreferences.smartProtectionBorderWidth,
            customImagePath = protectionPreferences.smartProtectionCustomImagePath,
            customImageScale = protectionPreferences.smartProtectionCustomImageScale,
            customImagePadding = protectionPreferences.smartProtectionCustomImagePadding,
            customImageOpacity = protectionPreferences.smartProtectionCustomImageOpacity,
            customImageMode = protectionPreferences.smartProtectionCustomImageMode,
            customImageFolderUri = protectionPreferences.smartProtectionCustomImageFolderUri,
            customImageRotation = protectionPreferences.smartProtectionCustomImageRotation,
            customImageIntervalSeconds = protectionPreferences.smartProtectionCustomImageIntervalSeconds,
            customImagePaths = protectionPreferences.smartProtectionCustomImagePaths,
            customImageFit = protectionPreferences.smartProtectionCustomImageFit,
            customImageAutoRotate = protectionPreferences.smartProtectionCustomImageAutoRotate,
            customImageRefreshToken = customImageRefreshToken,
            videoKey = queueState.value.getOrNull(currentIndex)?.uri?.toString().orEmpty(),
            showStatus = protectionPreferences.smartProtectionPerformanceOverlay, performanceBottomPadding = bottomPanelDp + 8.dp
        )
        val transitionPreview = playerTransitionPreviewIndex.takeIf { it in queueState.value.indices }
        if (transitionPreview != null && (playerDragOffset != 0f || pinnedPlayerPreview && !playerFrameReady)) {
            val previewTranslation = if (pinnedPlayerPreview) 0f
                else if (playerDragOffset < 0f) playerViewportWidth + playerDragOffset
                else -playerViewportWidth + playerDragOffset
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = previewTranslation }
                .background(Color.Black)) {
                VideoThumbnail(queueState.value[transitionPreview], Modifier.fillMaxSize(), ContentScale.Fit)
            }
        }
        Box(Modifier.fillMaxSize()
            .pointerInput(currentIndex, preferences, controlsLocked, transitioningVideo) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var hadMultiplePointers = false
                    var dragStarted = false
                    var totalMovement = Offset.Zero
                    var volumeRemainder = 0f
                    playerViewportWidth = size.width.toFloat()
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount > 1) hadMultiplePointers = true
                        if (hadMultiplePointers && pressedCount > 0) {
                            val centroid = event.calculateCentroid()
                            val oldScale = videoZoom
                            val newScale = (oldScale * event.calculateZoom()).coerceIn(1f, 5f)
                            val factor = newScale / oldScale
                            val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                            videoPan = if (newScale <= 1.001f) Offset.Zero else constrainVideoPan(
                                videoPan + event.calculatePan() + (fromCenter - videoPan) * (1f - factor),
                                newScale, size.width.toFloat(), size.height.toFloat())
                            videoZoom = newScale
                            event.changes.filter { it.pressed || it.previousPressed }.forEach { it.consume() }
                        } else {
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                val delta = change.position - change.previousPosition
                                if (videoZoom > 1.001f) {
                                    videoPan = constrainVideoPan(videoPan + delta, videoZoom, size.width.toFloat(), size.height.toFloat())
                                    change.consume()
                                } else {
                                    totalMovement += delta
                                    if (totalMovement.getDistance() > viewConfiguration.touchSlop) dragStarted = true
                                    if (dragStarted && !controlsLocked && !hadMultiplePointers) {
                                        if (preferences.horizontalSeek && kotlin.math.abs(totalMovement.x) > kotlin.math.abs(totalMovement.y)) {
                                            val next = if (totalMovement.x < 0f) currentIndex + 1 else currentIndex - 1
                                            playerTransitionPreviewIndex = next.takeIf { it in queueState.value.indices } ?: -1
                                            playerDragOffset = if (next in queueState.value.indices) totalMovement.x
                                                else (totalMovement.x * 0.16f).coerceIn(-size.width * 0.16f, size.width * 0.16f)
                                        }
                                        if (kotlin.math.abs(totalMovement.x) <= kotlin.math.abs(totalMovement.y)) {
                                            if (change.position.x < size.width / 2f && preferences.brightnessSwipe) {
                                                activity?.window?.let { window ->
                                                    val attributes = window.attributes
                                                    val brightness = if (attributes.screenBrightness < 0f) 0.5f else attributes.screenBrightness
                                                    attributes.screenBrightness = (brightness - delta.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    window.attributes = attributes
                                                }
                                            } else if (change.position.x >= size.width / 2f && preferences.volumeSwipe) {
                                                volumeRemainder -= delta.y
                                                if (kotlin.math.abs(volumeRemainder) >= 36f) {
                                                    val audio = context.getSystemService(AudioManager::class.java)
                                                    val step = if (volumeRemainder > 0) 1 else -1
                                                    val target = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + step)
                                                        .coerceIn(0, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                                    volumeRemainder = 0f
                                                }
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                        if (pressedCount == 0) break
                    }
                    val totalHorizontal = totalMovement.x
                    if (!hadMultiplePointers && dragStarted && !controlsLocked && videoZoom <= 1.001f &&
                        !transitioningVideo && preferences.horizontalSeek && kotlin.math.abs(totalHorizontal) > size.width * 0.14f) {
                        val target = if (totalHorizontal < 0f) currentIndex + 1 else currentIndex - 1
                        if (target in queueState.value.indices) animationScope.launch {
                            transitioningVideo = true
                            Animatable(playerDragOffset).animateTo(
                                if (totalHorizontal < 0f) -playerViewportWidth else playerViewportWidth,
                                tween(190)
                            ) { playerDragOffset = value }
                            pinnedPlayerPreview = true
                            loadVideo(target)
                            playerDragOffset = 0f
                            transitioningVideo = false
                        }
                    } else if (playerDragOffset != 0f) {
                        animationScope.launch {
                            Animatable(playerDragOffset).animateTo(0f, tween(210)) { playerDragOffset = value }
                            playerTransitionPreviewIndex = -1
                        }
                    }
                }
            }
            .pointerInput(currentIndex, preferences, controlsLocked, transitioningVideo) {
                detectTapGestures(onTap = {
                    if (!controlsLocked) controlsVisible = !controlsVisible
                }, onDoubleTap = { point ->
                    if (!controlsLocked && preferences.doubleTapSeek) {
                        val delta = if (point.x < size.width / 2f) -preferences.doubleTapSeconds * 1000L else preferences.doubleTapSeconds * 1000L
                        player.seekTo((player.currentPosition + delta).coerceIn(0L, max(player.duration, 0L)))
                        seekFeedbackForward = delta > 0
                        seekFeedback = "${if (delta > 0) "+" else "−"}${preferences.doubleTapSeconds}s"
                        animationScope.launch { delay(850); seekFeedback = "" }
                    }
                })
            }
            )
        if (seekFeedback.isNotEmpty()) {
            val feedbackAlpha by animateFloatAsState(1f, animationSpec = tween(120), label = "seekFeedback")
            Surface(Modifier.align(if (seekFeedbackForward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 34.dp).alpha(feedbackAlpha), shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.48f)) {
                Text("${if (seekFeedbackForward) "»" else "«"}  $seekFeedback", color = Color.White,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp))
            }
        }
        if (sessionTimerVisible && !controlsLocked) Surface(
            Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
            shape = RoundedCornerShape(18.dp), color = Color.Black.copy(alpha = 0.62f)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(formatSessionTime(sessionElapsedMs), color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        AnimatedVisibility(visible = controlsVisible, enter = fadeIn(tween(160)), exit = fadeOut(tween(120)),
            modifier = Modifier.fillMaxSize()) {
          Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.34f)).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Text("Video ${currentIndex + 1} of ${queueState.value.size}", color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { sessionTimerVisible = !sessionTimerVisible }) {
                    Icon(Icons.Default.Timer, contentDescription = if (sessionTimerVisible) "Hide session timer" else "Show session timer",
                        tint = if (sessionTimerVisible) MaterialTheme.colorScheme.primary else Color.White)
                }
                IconButton(onClick = {
                    onSavePlayerPreferences(preferences.copy(smartProtectionEnabled = !preferences.smartProtectionEnabled))
                }) { Icon(Icons.Default.Shield, contentDescription = if (preferences.smartProtectionEnabled) "Disable Smart Protection" else "Enable Smart Protection",
                    tint = if (preferences.smartProtectionEnabled) MaterialTheme.colorScheme.primary else Color.White) }
            }
            PlayerBottomPanel(
                modifier = Modifier.align(Alignment.BottomStart).onSizeChanged { bottomPanelPx = it.height },
                onPrevious = { if (currentIndex > 0) loadVideo(currentIndex - 1) },
                onNext = { if (currentIndex < queueState.value.lastIndex) loadVideo(currentIndex + 1) },
                onSeekBack = { player.seekTo((player.currentPosition - preferences.doubleTapSeconds * 1000L).coerceAtLeast(0L)) },
                onSeekForward = { player.seekTo((player.currentPosition + preferences.doubleTapSeconds * 1000L).coerceAtMost(max(player.duration, 0L))) },
                seekSeconds = preferences.doubleTapSeconds,
                info = {
                    val currentVideo = queueState.value.getOrNull(currentIndex)
                    if (preferences.showPlayerFileName) Text(currentVideo?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium, color = Color.White)
                    if (preferences.showPlayerSourceFolder) currentVideo?.let {
                        Text(it.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.74f))
                    }
                    if (preferences.showPlayerTags) currentVideo?.let { VideoTagLabels(it.copy(tagIds = playerTagIds), tags) }
                    if (preferences.showPlayerMetadata) {
                        Spacer(Modifier.height(7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            currentVideo?.let { video ->
                                if (video.width != null && video.height != null) PlayerInfoChip("${max(video.width, video.height)}p")
                                if (video.size > 0) PlayerInfoChip(formatBytes(video.size))
                                video.durationMs?.let { PlayerInfoChip(formatTime(it)) }
                                video.videoCodec?.let { PlayerInfoChip(it) }
                                video.frameRate?.let { PlayerInfoChip("%.0f fps".format(it)) }
                                video.bitrate?.let { PlayerInfoChip("${formatBytes(it.toLong())}/s") }
                                video.audioCodec?.let { PlayerInfoChip(it) }
                                video.audioBitrate?.let { PlayerInfoChip("${formatBytes(it.toLong())}/s audio") }
                                video.mimeType?.let { PlayerInfoChip(it.substringAfter('/').uppercase()) }
                            }
                        }
                    }
                },
                showProgress = preferences.showPlayerProgress,
                progress = seekValue, position = position, duration = duration, seeking = isSeeking,
                onSeekPreview = { seekValue = it; isSeeking = true },
                onSeekFinished = { if (duration > 0) player.seekTo((seekValue * duration).toLong()); isSeeking = false },
                isPlaying = isPlaying,
                onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
            )
            Column(
                Modifier.align(Alignment.CenterEnd)
                    .heightIn(max = (configuration.screenHeightDp.dp - bottomPanelDp - 24.dp).coerceAtLeast(120.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(start = 0.dp, top = 8.dp, end = 8.dp, bottom = bottomPanelDp + 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                PlayerRailAction("More", onClick = { showPlayerSettings = true }) { Icon(Icons.Default.MoreVert, null) }
                PlayerControlAction(PlayerCustomControl.QUEUE, "ALWAYS", preferences, "Queue", Icons.Default.QueueMusic) {
                    showPlaybackQueue = true
                }
                PlayerControlAction(PlayerCustomControl.REPEAT, "ALWAYS", preferences,
                    if (repeatCurrent) "Repeat" else "Play Next",
                    if (repeatCurrent) Icons.Default.Repeat else Icons.Default.SkipNext, selected = repeatCurrent) {
                    repeatCurrent = !repeatCurrent
                    player.repeatMode = if (repeatCurrent) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                }
                PlayerControlAction(PlayerCustomControl.ORIENTATION, "ALWAYS", preferences,
                    if (portraitOrientation) "Portrait" else "Landscape", Icons.Default.ScreenRotation) {
                    activity?.requestedOrientation = if (portraitOrientation)
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                PlayerControlAction(PlayerCustomControl.TAGS, "ALWAYS", preferences, "Tags", Icons.Default.Label) {
                    showPlayerTagPicker = true
                }
                PlayerRailAction(if (controlsExpanded) "Collapse" else "Expand", onClick = { controlsExpanded = !controlsExpanded }) {
                    Icon(if (controlsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }
                PlayerControlAction(PlayerCustomControl.PREVIOUS, "ALWAYS", preferences, "Previous", Icons.Default.SkipPrevious) {
                    if (currentIndex > 0) loadVideo(currentIndex - 1)
                }
                PlayerControlAction(PlayerCustomControl.NEXT, "ALWAYS", preferences, "Next", Icons.Default.SkipNext) {
                    if (currentIndex < queueState.value.lastIndex) loadVideo(currentIndex + 1)
                }
                PlayerControlAction(PlayerCustomControl.FIT, "ALWAYS", preferences,
                    if (fillMode) "Fill" else "Fit", Icons.Default.GridView) { fillMode = !fillMode }
                PlayerControlAction(PlayerCustomControl.LOCK, "ALWAYS", preferences, "Lock", Icons.Default.Lock) {
                    controlsLocked = true
                    controlsVisible = false
                }
                PlayerControlAction(PlayerCustomControl.SETTINGS, "ALWAYS", preferences, "Settings", Icons.Default.Settings) {
                    showPlayerSettings = true
                }
                Box {
                    PlayerControlAction(PlayerCustomControl.SPEED, "ALWAYS", preferences, "${"%.2f".format(playbackSpeed)}×", Icons.Default.Speed) {
                        showSpeedMenu = true
                    }
                    DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                            DropdownMenuItem(text = { Text("${speed}×") }, onClick = {
                                playbackSpeed = speed
                                player.setPlaybackSpeed(speed)
                                showSpeedMenu = false
                            })
                        }
                    }
                }
                AnimatedVisibility(visible = controlsExpanded, enter = fadeIn(tween(130)), exit = fadeOut(tween(100))) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PlayerControlAction(PlayerCustomControl.PREVIOUS, "EXPANDED", preferences, "Previous", Icons.Default.SkipPrevious) {
                            if (currentIndex > 0) loadVideo(currentIndex - 1)
                        }
                        PlayerControlAction(PlayerCustomControl.NEXT, "EXPANDED", preferences, "Next", Icons.Default.SkipNext) {
                            if (currentIndex < queueState.value.lastIndex) loadVideo(currentIndex + 1)
                        }
                        PlayerControlAction(PlayerCustomControl.QUEUE, "EXPANDED", preferences, "Queue", Icons.Default.QueueMusic) {
                            showPlaybackQueue = true
                        }
                        PlayerControlAction(PlayerCustomControl.FIT, "EXPANDED", preferences,
                            if (fillMode) "Fill" else "Fit", Icons.Default.GridView) { fillMode = !fillMode }
                        PlayerControlAction(PlayerCustomControl.LOCK, "EXPANDED", preferences, "Lock", Icons.Default.Lock) {
                            controlsLocked = true
                            controlsVisible = false
                        }
                        PlayerControlAction(PlayerCustomControl.SETTINGS, "EXPANDED", preferences, "Settings", Icons.Default.Settings) {
                            showPlayerSettings = true
                        }
                        Box {
                            PlayerControlAction(PlayerCustomControl.SPEED, "EXPANDED", preferences,
                                "${"%.2f".format(playbackSpeed)}×", Icons.Default.Speed) { showSpeedMenu = true }
                            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                    DropdownMenuItem(text = { Text("${speed}×") }, onClick = {
                                        playbackSpeed = speed
                                        player.setPlaybackSpeed(speed)
                                        showSpeedMenu = false
                                    })
                                }
                            }
                        }
                    }
                }
            }
          }
        }
        if (controlsLocked) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            PlayerRailAction("Unlock", onClick = { controlsLocked = false; controlsVisible = true }) {
                Icon(Icons.Default.Lock, contentDescription = "Unlock player")
            }
        }
        if (showPlaybackQueue) PlaybackQueueDialog(
            videos = if (customQueueState.value) queueState.value else manualQueue,
            allVideos = allVideos,
            currentIndex = if (customQueueState.value) currentIndex else -1,
            onChange = { changed ->
                if (customQueueState.value) {
                    queueState.value = changed
                    onQueueChange(changed, currentIndex)
                } else onSetManualQueue(changed)
            },
            onPlay = onPlayManualQueue,
            allowPlay = false,
            onDismiss = { showPlaybackQueue = false }
        )
        fun playSwitchSource(position: Int) {
            val source = switchSettings.sources.getOrNull(position) ?: return
            try {
                switchPosition = position
                playerFrameReady = false
                player.setMediaItem(MediaItem.fromUri(source.uri))
                player.prepare()
                player.play()
            } catch (error: Exception) {
                AppDiagnostics.recordError(context, "Video Player", "Loading switch video", "Switch video could not be opened", error)
                switchPosition = -1
                Toast.makeText(context, "This switch video could not be opened.", Toast.LENGTH_LONG).show()
            }
        }
        if (controlsVisible) SwitchSourceButton(
            switched = switchPosition >= 0,
            enabled = switchSettings.sources.isNotEmpty() || switchPosition >= 0,
            onTap = {
                val count = switchSettings.sources.size
                if (count == 0) Toast.makeText(context, "Add switch videos in the player settings.", Toast.LENGTH_SHORT).show()
                else playSwitchSource(switchSettings.nextIndex(switchPosition))
            },
            onLongPress = { if (switchPosition >= 0) loadVideo(currentIndex) },
            modifier = Modifier.align(switchSettings.buttonAlignment()).padding(12.dp),
        )
        if (showPlaybackEnded) AlertDialog(onDismissRequest = { showPlaybackEnded = false },
            title = { Text(if (customQueueState.value) "Queue ended" else "Playback ended") },
            text = { Text(if (customQueueState.value) "All queued videos have finished." else "There are no more videos in this playback sequence.") },
            confirmButton = { TextButton(onClick = { showPlaybackEnded = false; onClose() }) { Text("Done") } })
        playbackErrorMessage?.let { message -> AlertDialog(
            onDismissRequest = { playbackErrorMessage = null },
            title = { Text("Playback issue") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { playbackErrorMessage = null }) { Text("OK") } }
        ) }
        if (showPlayerSettings) AlertDialog(
            onDismissRequest = { showPlayerSettings = false },
            title = { Text("Player and Smart Protection") },
            text = {
                Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                    Text("Smart Protection", style = MaterialTheme.typography.titleSmall)
                    PreferenceSwitch("Protect video frames", preferences.smartProtectionEnabled) {
                        onSavePlayerPreferences(preferences.copy(smartProtectionEnabled = it))
                    }
                    Text("Exposed (naked)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    PuryFiCategories.EXPOSED.forEach { category ->
                        PreferenceSwitch(category.title, category.label in preferences.puryFiLabels()) { enabled ->
                            onSavePlayerPreferences(preferences.withPuryFiLabel(category.label, enabled))
                        }
                    }
                    Text("Covered", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    PuryFiCategories.COVERED.forEach { category ->
                        PreferenceSwitch(category.title, category.label in preferences.puryFiLabels()) { enabled ->
                            onSavePlayerPreferences(preferences.withPuryFiLabel(category.label, enabled))
                        }
                    }
                    PreferenceSwitch("Face", preferences.protectFace) {
                        onSavePlayerPreferences(preferences.copy(protectFace = it))
                    }
                    Text("Censor style", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SOLID" to "Solid", "BLUR" to "Blur", "PIXELATE" to "Pixelate", "CUSTOM_IMAGE" to "Image")
                            .forEach { (style, label) ->
                                FilterChip(selected = preferences.smartProtectionCensorStyle == style, onClick = {
                                    if (style == "CUSTOM_IMAGE" && preferences.smartProtectionCustomImagePath.isBlank() &&
                                        preferences.smartProtectionCustomImageFolderUri.isBlank())
                                        inPlayerCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                                    else onSavePlayerPreferences(preferences.copy(smartProtectionCensorStyle = style))
                                }, label = { Text(label) })
                            }
                    }
                    if (preferences.smartProtectionCensorStyle == "CUSTOM_IMAGE") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("SINGLE" to "Single", "FOLDER" to "Folder").forEach { (mode, label) ->
                                FilterChip(selected = preferences.smartProtectionCustomImageMode == mode,
                                    onClick = {
                                        if (mode == "FOLDER" && preferences.smartProtectionCustomImageFolderUri.isBlank()) onChooseProtectionFolder()
                                        else if (mode == "SINGLE" && preferences.smartProtectionCustomImagePath.isBlank())
                                            inPlayerCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                                        else onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageMode = mode))
                                    }, label = { Text(label) })
                            }
                        }
                        if (preferences.smartProtectionCustomImageMode == "FOLDER") {
                            val folderName = runCatching {
                                DocumentFile.fromTreeUri(context, Uri.parse(preferences.smartProtectionCustomImageFolderUri))?.name
                            }.getOrNull() ?: "No folder selected"
                            Text("$folderName · $inPlayerCensorFolderCount images", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = onChooseProtectionFolder) { Text(if (preferences.smartProtectionCustomImageFolderUri.isBlank()) "Choose folder" else "Change folder") }
                                TextButton(enabled = preferences.smartProtectionCustomImageFolderUri.isNotBlank(), onClick = {
                                    onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageFolderUri = "",
                                        smartProtectionCustomImageMode = "SINGLE",
                                        smartProtectionCensorStyle = if (preferences.smartProtectionCustomImagePath.isBlank()) "SOLID" else "CUSTOM_IMAGE"))
                                }) { Text("Remove") }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("EVERY_5_SECONDS" to "5s", "EVERY_10_SECONDS" to "10s", "EVERY_30_SECONDS" to "30s",
                                    "EVERY_MINUTE" to "1m", "EVERY_VIDEO" to "Video", "EVERY_SESSION" to "Session", "MANUAL" to "Manual",
                                    "CUSTOM_INTERVAL" to "Custom").forEach { (mode, label) ->
                                    FilterChip(selected = preferences.smartProtectionCustomImageRotation == mode,
                                        onClick = { onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageRotation = mode)) },
                                        label = { Text(label) })
                                }
                            }
                            if (preferences.smartProtectionCustomImageRotation == "CUSTOM_INTERVAL") {
                                Text("Custom interval · ${preferences.smartProtectionCustomImageIntervalSeconds}s", style = MaterialTheme.typography.bodySmall)
                                GallerySlider(value = preferences.smartProtectionCustomImageIntervalSeconds.toFloat(), onValueChange = {
                                    onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageIntervalSeconds = it.roundToInt().coerceIn(5, 3600)))
                                }, valueRange = 5f..3600f)
                            }
                            TextButton(onClick = { customImageRefreshToken++ }, enabled = inPlayerCensorFolderCount > 1) {
                                Text("Choose another image now")
                            }
                        }
                        Text(if (preferences.smartProtectionCustomImageMode == "FOLDER") "The image folder is read-only and stays on this device."
                            else if (preferences.smartProtectionCustomImagePath.isBlank()) "No custom image selected" else "Custom image is saved on this device.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { inPlayerCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp")) }) {
                                Text(if (preferences.smartProtectionCustomImagePath.isBlank()) "Choose image" else "Replace image")
                            }
                            TextButton(enabled = preferences.smartProtectionCustomImagePath.isNotBlank(), onClick = {
                                val previous = preferences.smartProtectionCustomImagePath
                                onSavePlayerPreferences(preferences.copy(smartProtectionCustomImagePath = "", smartProtectionCensorStyle = "SOLID"))
                                if (previous.isNotBlank()) animationScope.launch(Dispatchers.IO) { File(previous).delete() }
                            }) { Text("Reset") }
                        }
                        Text("Image scale · ${preferences.smartProtectionCustomImageScale}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = preferences.smartProtectionCustomImageScale.toFloat(), onValueChange = {
                            onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageScale = it.roundToInt().coerceIn(50, 200)))
                        }, valueRange = 50f..200f)
                        Text("Padding · ${preferences.smartProtectionCustomImagePadding}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = preferences.smartProtectionCustomImagePadding.toFloat(), onValueChange = {
                            onSavePlayerPreferences(preferences.copy(smartProtectionCustomImagePadding = it.roundToInt().coerceIn(0, 40)))
                        }, valueRange = 0f..40f)
                        Text("Image opacity · ${preferences.smartProtectionCustomImageOpacity}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = preferences.smartProtectionCustomImageOpacity.toFloat(), onValueChange = {
                            onSavePlayerPreferences(preferences.copy(smartProtectionCustomImageOpacity = it.roundToInt().coerceIn(0, 100)))
                        }, valueRange = 0f..100f)
                    }
                    Text("Censor strength · ${preferences.activeCensorIntensity()}%", style = MaterialTheme.typography.bodySmall)
                    GallerySlider(value = preferences.activeCensorIntensity().toFloat(), onValueChange = {
                        onSavePlayerPreferences(preferences.withActiveCensorIntensity(it.roundToInt()))
                    }, valueRange = 1f..200f)
                    PreferenceSwitch("Reverse censor mode", preferences.smartProtectionReverseMode) {
                        onSavePlayerPreferences(preferences.copy(smartProtectionReverseMode = it))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Info panel", style = MaterialTheme.typography.titleSmall)
                    PreferenceSwitch("File name", preferences.showPlayerFileName) {
                        onSavePlayerPreferences(preferences.copy(showPlayerFileName = it))
                    }
                    PreferenceSwitch("Source folder", preferences.showPlayerSourceFolder) {
                        onSavePlayerPreferences(preferences.copy(showPlayerSourceFolder = it))
                    }
                    PreferenceSwitch("Assigned tags", preferences.showPlayerTags) {
                        onSavePlayerPreferences(preferences.copy(showPlayerTags = it))
                    }
                    PreferenceSwitch("Video details · resolution, size, duration", preferences.showPlayerMetadata) {
                        onSavePlayerPreferences(preferences.copy(showPlayerMetadata = it))
                    }
                    PreferenceSwitch("Playback progress and timestamps", preferences.showPlayerProgress) {
                        onSavePlayerPreferences(preferences.copy(showPlayerProgress = it))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Gestures", style = MaterialTheme.typography.titleSmall)
                    PreferenceSwitch("Brightness swipe · left side", preferences.brightnessSwipe) {
                        onSavePlayerPreferences(preferences.copy(brightnessSwipe = it))
                    }
                    PreferenceSwitch("Volume swipe · right side", preferences.volumeSwipe) {
                        onSavePlayerPreferences(preferences.copy(volumeSwipe = it))
                    }
                    PreferenceSwitch("Swipe left/right changes videos", preferences.horizontalSeek) {
                        onSavePlayerPreferences(preferences.copy(horizontalSeek = it))
                    }
                    PreferenceSwitch("Enable double-tap seeking", preferences.doubleTapSeek) {
                        onSavePlayerPreferences(preferences.copy(doubleTapSeek = it))
                    }
                    Text("Seek ${preferences.doubleTapSeconds} seconds per double tap", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showPlayerSettings = false }) { Text("Done") } }
        )
        if (showPlayerTagPicker) AlertDialog(
            onDismissRequest = { showPlayerTagPicker = false },
            title = { Text("Video tags") },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    NewTagField(tags.map { it.name }, onCreateTag, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    if (tags.isEmpty()) Text("No tags yet. Create one above.")
                    else Column(Modifier.verticalScroll(rememberScrollState())) {
                    tags.forEach { tag ->
                        val checked = tag.id in playerTagIds
                        Row(Modifier.fillMaxWidth().clickable {
                            queueState.value.getOrNull(currentIndex)?.uri?.toString()?.let { uri ->
                                playerTagIds = if (checked) playerTagIds - tag.id else playerTagIds + tag.id
                                onEditTags(setOf(uri), setOf(tag.id), !checked)
                            }
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Text(tag.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Checkbox(checked = checked, onCheckedChange = { shouldAdd ->
                                queueState.value.getOrNull(currentIndex)?.uri?.toString()?.let { uri ->
                                    playerTagIds = if (shouldAdd) playerTagIds + tag.id else playerTagIds - tag.id
                                    onEditTags(setOf(uri), setOf(tag.id), shouldAdd)
                                }
                            })
                        }
                    }
                }
                }
            },
            confirmButton = { TextButton(onClick = { showPlayerTagPicker = false }) { Text("Done") } }
        )
        if (showVolumeWarning) AlertDialog(
            onDismissRequest = { showVolumeWarning = false },
            title = { Text("Media volume is high") },
            text = { Text("Your media volume is ${mediaVolumePercent(context)}%, at or above your ${volumeWarningThreshold}% warning level. Playback is paused until you choose to continue.") },
            confirmButton = { TextButton(onClick = { showVolumeWarning = false; player.play() }) { Text("Play anyway") } },
            dismissButton = { TextButton(onClick = { showVolumeWarning = false; controlsVisible = true }) { Text("Keep paused") } }
        )
    }
}

@Composable
private fun FastScrollRail(
    itemCount: Int,
    visibleItemCount: Int,
    maxFirstIndex: Int,
    progress: Float,
    hideDelayMs: Int,
    alwaysVisible: Boolean,
    isScrolling: Boolean,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var visible by remember(alwaysVisible) { mutableStateOf(alwaysVisible) }
    LaunchedEffect(isScrolling, dragging, alwaysVisible, hideDelayMs, itemCount) {
        if (alwaysVisible || isScrolling || dragging) visible = true
        else {
            delay(hideDelayMs.coerceAtLeast(0).toLong())
            if (!dragging && !isScrolling) visible = false
        }
    }
    val alpha by animateFloatAsState(if (visible || dragging || alwaysVisible) 1f else 0f, label = "fastScrollAlpha")
    val thumbFraction = if (itemCount <= 0) 1f else (visibleItemCount.toFloat() / itemCount).coerceIn(0.08f, 1f)
    val thumbHeightDp = (max(42f, 250f * thumbFraction)).dp
    BoxWithConstraints(modifier.fillMaxHeight().width(30.dp).pointerInput(itemCount, maxFirstIndex, thumbFraction) {
        val insetPx = 8.dp.toPx()
        val available = (size.height - insetPx * 2f).coerceAtLeast(1f)
        val thumbPx = thumbHeightDp.toPx().coerceAtMost(available)
        val travel = (available - thumbPx).coerceAtLeast(1f)
        fun seekAt(y: Float) {
            if (maxFirstIndex <= 0) return
            val fraction = ((y - insetPx - thumbPx / 2f) / travel).coerceIn(0f, 1f)
            onSeek((fraction * maxFirstIndex).roundToInt().coerceIn(0, maxFirstIndex))
        }
        detectDragGestures(onDragStart = { position -> dragging = true; visible = true; seekAt(position.y) },
            onDragEnd = { dragging = false }, onDragCancel = { dragging = false }, onDrag = { change, _ ->
                change.consume()
                seekAt(change.position.y)
            })
    }) {
        if (itemCount <= 0 || maxFirstIndex <= 0) return@BoxWithConstraints
        Box(Modifier.align(Alignment.Center).width(3.dp).fillMaxHeight(0.82f).alpha(alpha)
            .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
        val railThumbHeight = thumbHeightDp.coerceAtMost((maxHeight - 16.dp).coerceAtLeast(1.dp))
        val travelDp = (maxHeight - 16.dp - railThumbHeight).coerceAtLeast(0.dp)
        val thumbY = 8.dp + travelDp * progress.coerceIn(0f, 1f)
        Box(Modifier.align(Alignment.TopCenter).offset(y = thumbY).size(width = 5.dp, height = railThumbHeight)
            .alpha(alpha).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)))
    }
}

@Composable
private fun <T> QuickFilterRow(label: String, options: List<Pair<T, String>>, selected: T, onSelected: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, title) ->
                FilterChip(selected = selected == value, onClick = { onSelected(value) }, label = { Text(title) })
            }
        }
    }
}

@Composable
private fun <T> MultiFilterRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: Set<T>,
    onToggle: (T) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (selected.isEmpty()) "Any" else "${selected.size} selected",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (selected.isNotEmpty()) TextButton(onClick = { selected.forEach(onToggle) }) { Text("Clear") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, title) ->
                FilterChip(selected = value in selected, onClick = { onToggle(value) }, label = { Text(title) })
            }
        }
    }
}

@Composable
private fun PlaybackQueueDialog(
    videos: List<VideoEntry>,
    allVideos: List<VideoEntry>,
    currentIndex: Int,
    onChange: (List<VideoEntry>) -> Unit,
    onPlay: () -> Unit,
    allowPlay: Boolean = true,
    onDismiss: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback queue · ${formatVideoStats(videos)}") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                videos.forEachIndexed { index, video -> key(video.uri.toString()) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}.", Modifier.width(28.dp), style = MaterialTheme.typography.labelMedium)
                        VideoThumbnail(video, Modifier.size(width = 48.dp, height = 40.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (index == currentIndex) "Now playing · ${video.name}" else video.name,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            Text(video.sourceName, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { if (index > currentIndex + 1) {
                            val changed = videos.toMutableList(); val item = changed.removeAt(index); changed.add(index - 1, item); onChange(changed)
                        } }, enabled = index > currentIndex + 1) { Icon(Icons.Default.ArrowUpward, "Move up") }
                        IconButton(onClick = { if (index > currentIndex && index < videos.lastIndex) {
                            val changed = videos.toMutableList(); val item = changed.removeAt(index); changed.add(index + 1, item); onChange(changed)
                        } }, enabled = index > currentIndex && index < videos.lastIndex) { Icon(Icons.Default.ArrowDownward, "Move down") }
                        IconButton(onClick = { if (index != currentIndex) onChange(videos.filterIndexed { i, _ -> i != index }) }, enabled = index != currentIndex) {
                            Icon(Icons.Default.Close, "Remove")
                        }
                    }
                } }
                if (videos.isEmpty()) Text("The queue is empty.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showAdd) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Add videos", style = MaterialTheme.typography.titleSmall)
                    allVideos.forEach { video ->
                        val exists = videos.any { it.uri == video.uri }
                        TextButton(onClick = { if (!exists) onChange(videos + video) }, enabled = !exists,
                            modifier = Modifier.fillMaxWidth()) {
                            Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Icon(if (exists) Icons.Default.Check else Icons.Default.Add, null)
                        }
                    }
                }
            }
        },
        confirmButton = { if (allowPlay) TextButton(onClick = onPlay, enabled = videos.isNotEmpty() && currentIndex < 0) { Text("Play queue") } },
        dismissButton = {
            Row {
                TextButton(onClick = { showAdd = !showAdd }) { Text(if (showAdd) "Done adding" else "Add") }
                TextButton(onClick = {
                    onChange(if (currentIndex < 0) emptyList() else videos.take(currentIndex + 1))
                }, enabled = if (currentIndex < 0) videos.isNotEmpty() else videos.size > currentIndex + 1) {
                    Text(if (currentIndex < 0) "Clear" else "Clear upcoming")
                }
            }
        }
    )
}

@Composable
private fun SettingsPreviewPanel(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun LibrarySettingsPreview(videos: List<VideoEntry>, preferences: GalleryPreferencesEntity) {
    SettingsPreviewPanel("Live library preview", "Uses the same cached video thumbnails and your current layout settings.") {
        if (videos.isEmpty()) {
            Text("Add a video folder to preview your library.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
        } else if (preferences.defaultLayout == LibraryLayout.GRID.name) {
            Row(horizontalArrangement = Arrangement.spacedBy(preferences.gridSpacingDp.dp)) {
                videos.take(3).forEach { video ->
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(preferences.thumbnailRadiusDp.dp))) {
                            VideoThumbnail(video, Modifier.fillMaxSize())
                            if (preferences.showGridInformation && preferences.showGridDuration) video.durationMs?.let {
                                Surface(Modifier.align(Alignment.BottomEnd).padding(5.dp), color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(5.dp)) {
                                    Text(formatTime(it), Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            if (preferences.showPreviewResolutionBadge) videoResolutionLabel(video)?.let {
                                Surface(Modifier.align(Alignment.BottomStart).padding(5.dp), color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(5.dp)) {
                                    Text(it, Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                        if (preferences.showGridInformation && preferences.showGridFilename) Text(video.name,
                            Modifier.padding(top = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall)
                        if (preferences.showGridInformation && preferences.showGridResolution) Text(
                            video.width?.let { w -> video.height?.let { h -> "${w}×${h}" } }.orEmpty(),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                videos.take(3).forEach { video ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(88.dp, 58.dp).clip(RoundedCornerShape(preferences.thumbnailRadiusDp.dp))) {
                            VideoThumbnail(video, Modifier.fillMaxSize())
                            if (preferences.showPreviewResolutionBadge) videoResolutionLabel(video)?.let {
                                Surface(Modifier.align(Alignment.BottomStart).padding(3.dp), color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(4.dp)) {
                                    Text(it, Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                            if (preferences.showGridInformation && preferences.showGridFilename) Text(video.name,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                            Text(buildList {
                                if (preferences.showGridDuration) video.durationMs?.let { add(formatTime(it)) }
                                if (preferences.showGridResolution) video.width?.let { w -> video.height?.let { h -> add("${w}x${h}") } }
                                if (preferences.showGridSize) add(formatBytes(video.size))
                            }.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/**
 * Owns the settings preview player. Composition can leave and re-enter the preview, so the player lives here and is
 * released only after the preview has been gone for a few seconds, or when a different video is shown.
 */
@OptIn(UnstableApi::class)
private object SettingsPreviewPlayers {
    private const val RELEASE_DELAY_MS = 4000L
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var playerUri: String? = null
    val gpuState = SmartProtectionGpuState()
    private val releaseLater = Runnable { releaseNow() }

    fun playerFor(context: Context, uri: String): ExoPlayer {
        handler.removeCallbacks(releaseLater)
        val current = player
        if (current != null && playerUri == uri) return current
        releaseNow()
        val created = ExoPlayer.Builder(context.applicationContext).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setVideoEffects(listOf(SmartProtectionGpuEffect(gpuState)))
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
        player = created
        playerUri = uri
        AppDiagnostics.recordInformation(context, "Smart Protection", "Preview player created",
            "A preview player was created", "video=${uri.hashCode()}; player=${System.identityHashCode(created)}")
        return created
    }

    /** Called when the preview leaves composition. Ignored if this video is no longer the one being played. */
    fun scheduleRelease(uri: String) {
        if (playerUri != uri) return
        handler.removeCallbacks(releaseLater)
        handler.postDelayed(releaseLater, RELEASE_DELAY_MS)
    }

    private fun releaseNow() {
        handler.removeCallbacks(releaseLater)
        player?.release()
        player = null
        playerUri = null
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SettingsPlayerLivePreview(videos: List<VideoEntry>, preferences: PlayerPreferencesEntity, showCensorPreview: Boolean) {
    // Key on the URIs, not the list object: the parent passes a new list on each recomposition.
    val videoKeys = videos.map { it.uri.toString() }
    var selectedVideoKey by remember(videoKeys) { mutableStateOf(videos.firstOrNull()?.uri?.toString().orEmpty()) }
    val video = videos.firstOrNull { it.uri.toString() == selectedVideoKey }
    if (video == null) {
        SettingsPreviewPanel(if (showCensorPreview) "Live censor preview" else "Live player preview",
            "A local video is needed to show the real playback and censor pipeline.") {
            Text("Add a video folder to see this preview.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 14.dp))
        }
        return
    }
    val context = LocalContext.current
    val gpuState = SettingsPreviewPlayers.gpuState
    val exoPlayer = remember(video.uri) { SettingsPreviewPlayers.playerFor(context, video.uri.toString()) }
    var texture by remember(exoPlayer) { mutableStateOf<TextureView?>(null) }
    var playing by remember(exoPlayer) { mutableStateOf(true) }
    var previewPosition by remember(exoPlayer) { mutableLongStateOf(0L) }
    var previewDuration by remember(exoPlayer) { mutableLongStateOf(0L) }
    var isPreviewSeeking by remember(exoPlayer) { mutableStateOf(false) }
    LaunchedEffect(exoPlayer) {
        while (isActive) {
            previewDuration = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            if (!isPreviewSeeking) previewPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
            delay(180)
        }
    }
    DisposableEffect(video.uri) {
        AppDiagnostics.recordInformation(context, "Smart Protection", "Preview entered",
            "The censor preview entered composition", "video=${video.uri.hashCode()}; player=${System.identityHashCode(exoPlayer)}")
        onDispose {
            AppDiagnostics.recordInformation(context, "Smart Protection", "Preview left",
                "The censor preview left composition", "video=${video.uri.hashCode()}")
            SettingsPreviewPlayers.scheduleRelease(video.uri.toString())
        }
    }
    val enabledCategories = preferences.smartProtectionCategories()
    SettingsPreviewPanel(if (showCensorPreview) "Live censor preview" else "Live player preview",
        if (showCensorPreview) "Real local playback, on-device detection and the production censor renderer."
        else "A muted local video with the production player surface and live playback controls.") {
        if (videos.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            videos.take(8).forEach { candidate ->
                FilterChip(selected = candidate.uri.toString() == selectedVideoKey,
                    onClick = { selectedVideoKey = candidate.uri.toString() },
                    label = { Text(candidate.name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { viewContext ->
                (android.view.LayoutInflater.from(viewContext).inflate(R.layout.player_view_texture, null, false) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    player = exoPlayer
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    (videoSurfaceView as? TextureView)?.let { texture = it }
                }
            }, update = { view ->
                view.player = exoPlayer
                texture = view.videoSurfaceView as? TextureView
            })
            if (showCensorPreview) SmartProtectionOverlay(
                gpuState = gpuState, texture = texture, playbackPlayer = exoPlayer,
                samplingIntervalMs = preferences.smartProtectionSamplingIntervalMs,
                enabled = if (showCensorPreview) preferences.smartProtectionEnabled else false,
                confidence = preferences.applySmartProtectionTuning(),
                categoryThresholds = preferences.smartProtectionCategoryThresholds(),
                enabledCategories = enabledCategories,
                censorStyle = preferences.smartProtectionCensorStyle,
                areaMode = preferences.smartProtectionAreaMode,
                censorIntensity = preferences.activeCensorIntensity(),
                censorColor = preferences.smartProtectionCensorColor,
                reverseMode = preferences.smartProtectionReverseMode,
                borderEnabled = preferences.smartProtectionBorderEnabled,
                borderColor = preferences.smartProtectionBorderColor,
                borderWidth = preferences.smartProtectionBorderWidth,
                customImagePath = preferences.smartProtectionCustomImagePath,
                customImageScale = preferences.smartProtectionCustomImageScale,
                customImagePadding = preferences.smartProtectionCustomImagePadding,
                customImageOpacity = preferences.smartProtectionCustomImageOpacity,
                customImageMode = preferences.smartProtectionCustomImageMode,
                customImageFolderUri = preferences.smartProtectionCustomImageFolderUri,
                customImageRotation = preferences.smartProtectionCustomImageRotation,
                customImageIntervalSeconds = preferences.smartProtectionCustomImageIntervalSeconds,
                customImagePaths = preferences.smartProtectionCustomImagePaths,
                customImageFit = preferences.smartProtectionCustomImageFit,
                customImageAutoRotate = preferences.smartProtectionCustomImageAutoRotate,
                customImageRefreshToken = 0, videoKey = video.uri.toString(), showStatus = showCensorPreview
            )
            if (!showCensorPreview) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.60f)).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (exoPlayer.isPlaying) { exoPlayer.pause(); playing = false } else { exoPlayer.play(); playing = true }
                }, modifier = Modifier.size(36.dp)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pause preview" else "Play preview",
                        tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text(video.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall, color = Color.White)
                if (preferences.showPlayerMetadata) Text(videoResolutionLabel(video).orEmpty(),
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
            }
        }
        if (!showCensorPreview && preferences.showPlayerProgress && previewDuration > 0L) {
            Column {
                Slider(value = (previewPosition.toFloat() / previewDuration).coerceIn(0f, 1f),
                    onValueChange = { value -> isPreviewSeeking = true; previewPosition = (value * previewDuration).toLong() },
                    onValueChangeFinished = { exoPlayer.seekTo(previewPosition); isPreviewSeeking = false },
                    modifier = Modifier.fillMaxWidth().height(28.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(previewPosition), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatTime(previewDuration), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!showCensorPreview) Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (preferences.showPlayerFileName) Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (preferences.showPlayerSourceFolder) Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (preferences.showPlayerTags) Text("Tags", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun HeartLockIcon(locked: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.fillMaxSize(),
            tint = MaterialTheme.colorScheme.primary)
        Icon(if (locked) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null,
            modifier = Modifier.align(Alignment.Center).offset(y = 2.dp).size(12.dp),
            tint = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 6.dp))
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(vertical = 4.dp), content = content)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))
}

private fun settingsRowIcon(title: String, locked: Boolean): ImageVector = when (title) {
    "Library & folders" -> Icons.Default.Folder
    "Tags" -> Icons.Default.Label
    "Duplicates" -> Icons.Default.Search
    "Appearance" -> Icons.Default.Tune
    "Player" -> Icons.Default.PlayArrow
    "Smart Protection" -> Icons.Default.Shield
    "Protection Lock" -> if (locked) HeartLockLockedIcon else HeartLockOpenIcon
    "Shorts" -> Icons.Default.Refresh
    "Trigger training" -> Icons.Default.PlayArrow
    "Backup" -> Icons.Default.Download
    else -> Icons.Default.Settings
}

@Composable
private fun SettingsRow(title: String, subtitle: String, locked: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(settingsRowIcon(title, locked), contentDescription = null,
                tint = if (locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("\u203a", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSquareButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier.size(44.dp), shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CompactSliderRow(label: String, valueText: String, value: Float, valueRange: ClosedFloatingPointRange<Float>,
    fill: Color, onValueChange: (Float) -> Unit, onValueChangeFinished: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GallerySlider(value = value, onValueChange = onValueChange, valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished, fill = fill)
    }
}

/** One control style for every settings page: pill chips, pill buttons and text buttons (mockup). */
@Composable
private fun GalleryChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 36.dp), enabled = enabled, shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
            label()
        }
    }
}

@Composable
private fun GalleryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    primary: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 44.dp), enabled = enabled, shape = RoundedCornerShape(50),
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = if (primary) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun GalleryTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 44.dp), enabled = enabled, shape = RoundedCornerShape(50),
        color = Color.Transparent,
        contentColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun SettingsCategoryCard(title: String, description: String, icon: ImageVector,
    lockState: Boolean? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
        color = Color.Transparent) {
        Row(Modifier.heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lockState == null) Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            else HeartLockIcon(lockState, Modifier.size(26.dp))
            Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchCard(title: String, description: String, icon: ImageVector, checked: Boolean,
    enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp), shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.36f else 0.2f)) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String, description: String? = null) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 13.dp, bottom = if (description == null) 5.dp else 2.dp))
    if (description != null) Text(description, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun GallerySettingsDialog(
    onDismiss: () -> Unit,
    page: String?,
    onPageChange: (String?) -> Unit,
    sampleVideos: List<VideoEntry>,
    galleryPreferences: GalleryPreferencesEntity,
    onSaveGalleryPreferences: (GalleryPreferencesEntity) -> Unit,
    playerPreferences: PlayerPreferencesEntity,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    smartProtectionLock: SmartProtectionLockEntity?,
    smartProtectionLockMessage: String?,
    onStartProtectionLock: (Long, String, String, PlayerPreferencesEntity) -> Unit,
    onUnlockProtectionLock: (String, (Boolean) -> Unit) -> Unit,
    onChooseProtectionFolder: () -> Unit,
    shortsPreferences: ShortsPreferencesEntity,
    onSaveShortsPreferences: (ShortsPreferencesEntity) -> Unit,
    onFindDuplicates: () -> Unit,
    isFindingDuplicates: Boolean,
    onManageHiddenVideos: () -> Unit,
    hiddenVideoCount: Int,
    onExportTags: () -> Unit,
    onImportTags: () -> Unit,
    onOpenShorts: () -> Unit,
    onOpenTags: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val modelProgress by SmartProtectionModelManager.progress.collectAsState()
    var diagnosticEvents by remember { mutableStateOf<List<DiagnosticEvent>>(emptyList()) }
    var diagnosticSeverity by remember { mutableStateOf("ALL") }
    var diagnosticFeatureSearch by remember { mutableStateOf("") }
    var selectedDiagnostic by remember { mutableStateOf<DiagnosticEvent?>(null) }
    var confirmClearDiagnostics by remember { mutableStateOf(false) }
    var diagnosticLoggingEnabled by remember { mutableStateOf(AppDiagnostics.isEnabled(context)) }
    var settingsSearchQuery by remember { mutableStateOf("") }
    var showBodyPartsSheet by remember { mutableStateOf(false) }
    var settingsSearchOpen by remember { mutableStateOf(false) }
    var showAdvancedProtection by remember { mutableStateOf(false) }
    var showProtectionHelp by remember { mutableStateOf(false) }
    var lockDurationMs by remember { mutableLongStateOf(60 * 60 * 1000L) }
    var lockTimerMode by remember { mutableStateOf("IN_APP") }
    var lockPassword by remember { mutableStateOf("") }
    var lockPasswordConfirmation by remember { mutableStateOf("") }
    var protectionLockStarting by remember { mutableStateOf(false) }
    var showUnlockConfirmation by remember { mutableStateOf(false) }
    var unlockPassword by remember { mutableStateOf("") }
    var unlockInProgress by remember { mutableStateOf(false) }
    LaunchedEffect(smartProtectionLock?.active, smartProtectionLockMessage) {
        if (smartProtectionLock?.active == true) { lockPassword = ""; lockPasswordConfirmation = ""; protectionLockStarting = false }
        if (smartProtectionLockMessage != null) protectionLockStarting = false
    }
    var appearancePreviewTab by remember { mutableIntStateOf(0) }
    var previewPlayerPreferences by remember { mutableStateOf(playerPreferences) }
    LaunchedEffect(playerPreferences) {
        delay(220)
        previewPlayerPreferences = playerPreferences
    }
    LaunchedEffect(page) {
        if (page == "diagnostics") {
            diagnosticEvents = withContext(Dispatchers.IO) { AppDiagnostics.load(context) }
            diagnosticLoggingEnabled = AppDiagnostics.isEnabled(context)
        }
    }
    var customCensorPreview by remember { mutableStateOf<Bitmap?>(null) }
    var censorFolderImageCount by remember(playerPreferences.smartProtectionCustomImageFolderUri) { mutableIntStateOf(0) }
    LaunchedEffect(playerPreferences.smartProtectionCustomImageFolderUri) {
        censorFolderImageCount = withContext(Dispatchers.IO) {
            scanCustomCensorFolderImages(context, playerPreferences.smartProtectionCustomImageFolderUri).size
        }
    }
    LaunchedEffect(playerPreferences.smartProtectionCustomImagePath, playerPreferences.smartProtectionCustomImageMode,
        playerPreferences.smartProtectionCustomImageFolderUri) {
        customCensorPreview?.recycle()
        customCensorPreview = withContext(Dispatchers.IO) {
            if (playerPreferences.smartProtectionCustomImageMode == "FOLDER") {
                scanCustomCensorFolderImages(context, playerPreferences.smartProtectionCustomImageFolderUri)
                    .firstOrNull()?.let { decodeCustomCensorBitmap(context, it, 512) }
            } else playerPreferences.smartProtectionCustomImagePath.takeIf { it.isNotBlank() }
                ?.let { decodeCustomCensorBitmap(it, 512) }
        }.let { decoded ->
            if (isActive) decoded else { decoded?.recycle(); null }
        }
    }
    DisposableEffect(Unit) { onDispose { customCensorPreview?.recycle() } }
    var showCensorSourceChoice by remember { mutableStateOf(false) }
    val customImagesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) coroutineScope.launch {
            val saved = withContext(Dispatchers.IO) { uris.take(200).mapNotNull { persistCustomCensorImage(context, it) } }
            if (saved.isEmpty()) Toast.makeText(context, "Choose PNG, JPG, or WebP images smaller than 16 MB.", Toast.LENGTH_LONG).show()
            else {
                val previous = playerPreferences.customImagePathList()
                onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImagePaths = saved.joinToString("\n"),
                    smartProtectionCustomImageMode = "MULTIPLE", smartProtectionCensorStyle = "CUSTOM_IMAGE"))
                withContext(Dispatchers.IO) { previous.filterNot { it in saved }.forEach { File(it).delete() } }
            }
        }
    }
    if (showCensorSourceChoice) AlertDialog(
        onDismissRequest = { showCensorSourceChoice = false },
        title = { Text("Custom image source") },
        text = { Text("Select several images to rotate through, or choose a folder of images.") },
        confirmButton = { GalleryTextButton(onClick = { showCensorSourceChoice = false; onChooseProtectionFolder() }) { Text("Choose folder") } },
        dismissButton = { GalleryTextButton(onClick = {
            showCensorSourceChoice = false
            customImagesPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
        }) { Text("Select images") } }
    )
    val pageTitles = mapOf("library" to "Library & Folder Appearance", "appearance" to "Appearance", "player" to "Player", "trigger_training" to "Trigger training",
        "protection" to "Smart Protection", "protection_lock" to "Protection Lock",
        "shorts" to "Shorts", "tagsNested" to "Tags", "tags" to "Backup", "duplicates" to "Duplicates", "diagnostics" to "Diagnostics & Crash Reports")
    BackHandler(enabled = page != null) { onPageChange(null) }
    BackHandler(enabled = page == null) { onDismiss() }
    Surface(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = if (page == null) 92.dp else 0.dp),
        color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.fillMaxSize().background(if (page == "tagsNested") Color.Transparent else MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).height(52.dp)) {
                    Text(page?.let { pageTitles[it] } ?: "Settings", Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (page != null) SettingsSquareButton(Icons.Default.ArrowBack, "Back",
                        Modifier.align(Alignment.CenterStart)) { onPageChange(null) }
                    if (page == "protection") SettingsSquareButton(Icons.Default.Help, "Smart Protection help",
                        Modifier.align(Alignment.CenterEnd)) { showProtectionHelp = true }
                        if (showProtectionHelp) AlertDialog(
            onDismissRequest = { showProtectionHelp = false },
            title = { Text("On-device detector") },
            text = { Text("Video frames stay on this device. Detection runs while regular video playback or Shorts is active.") },
            confirmButton = { GalleryTextButton(onClick = { showProtectionHelp = false }) { Text("OK") } }
        )
                    if (page == null) SettingsSquareButton(Icons.Default.Search, "Search settings",
                        Modifier.align(Alignment.CenterEnd)) { settingsSearchOpen = !settingsSearchOpen }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.48f))
            val activeLock = smartProtectionLock?.takeIf { it.active && (page == "protection" || page == "protection_lock") }
            if (page == null) Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                if (settingsSearchOpen) OutlinedTextField(value = settingsSearchQuery, onValueChange = { settingsSearchQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), singleLine = true,
                    placeholder = { Text("Search settings") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = { if (settingsSearchQuery.isNotBlank()) IconButton(onClick = { settingsSearchQuery = "" }) {
                        Icon(Icons.Default.Close, "Clear search")
                    } }, shape = RoundedCornerShape(14.dp))
                val query = settingsSearchQuery.trim()
                fun shown(title: String, subtitle: String) = query.isBlank() || title.contains(query, true) || subtitle.contains(query, true)
                fun openRoute(title: String) {
                    if (title == "Tags") onOpenTags() else onPageChange(when (title) {
                        "Library & folders" -> "library"
                        "Appearance" -> "appearance"
                        "Player" -> "player"
                        "Smart Protection" -> "protection"
                        "Protection Lock" -> "protection_lock"
                        "Diagnostics & Crash Reports" -> "diagnostics"
                        "Shorts" -> "shorts"
                        "Trigger training" -> "trigger_training"
                        "Backup" -> "tags"
                        else -> "duplicates"
                    })
                }
                val organize = listOf(
                    "Library & folders" to "Grid, list, previews and fast scroll",
                    "Tags" to "Create, rename and assign manual tags",
                    "Duplicates" to "Review duplicate and hidden videos",
                ).filter { shown(it.first, it.second) }
                val protectionAndShorts = listOf(
                    "Smart Protection" to "Censor style, colors and intensity",
                    "Protection Lock" to (if (smartProtectionLock?.active == true) "Locked now" else "Lock protection settings with a timer and password"),
                    "Shorts" to "Duration, orientation and resolution",
                    "Trigger training" to "Switch button: videos, play order, position and protection",
                ).filter { shown(it.first, it.second) }
                val dataAndDiagnostics = listOf(
                    "Backup" to "Export and import settings and tags",
                    "Diagnostics & Crash Reports" to "Logs and crash reports",
                ).filter { shown(it.first, it.second) }
                val appearanceVisible = shown("Theme", "Dark or AMOLED") || shown("Palette", "Color palette theme") || shown("Appearance", "Density and interface") || shown("Player", "Playback controls, gestures and volume warning")

                if (organize.isNotEmpty()) {
                    SettingsSectionLabel("Organize")
                    SettingsGroupCard {
                        organize.forEachIndexed { index, (title, subtitle) ->
                            if (index > 0) SettingsDivider()
                            SettingsRow(title, subtitle) { openRoute(title) }
                        }
                    }
                }
                if (appearanceVisible) {
                    SettingsSectionLabel("Appearance")
                    SettingsGroupCard {
                        if (shown("Theme", "Dark or AMOLED")) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Theme", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                AnimatedSegmentedControl(
                                    options = listOf(false to "Dark", true to "AMOLED"),
                                    selected = galleryPreferences.amoledBlack,
                                    onSelect = { onSaveGalleryPreferences(galleryPreferences.copy(amoledBlack = it)) },
                                    modifier = Modifier.width(184.dp),
                                )
                            }
                            SettingsDivider()
                        }
                        if (shown("Palette", "Color palette theme")) {
                            SettingsSectionTitle("Color palette", "Each palette changes the whole app, including surfaces, text, buttons and navigation.")
                            PaletteSelector(selected = galleryPaletteFor(galleryPreferences.accentName).id,
                                amoledBlack = galleryPreferences.amoledBlack,
                                onSelect = { id -> onSaveGalleryPreferences(galleryPreferences.copy(accentName = id)) })
                            SettingsDivider()
                        }
                        if (shown("Appearance", "Density and interface")) {
                            SettingsRow("Appearance", "Density and interface") { openRoute("Appearance") }
                            SettingsDivider()
                        }
                        if (shown("Player", "Playback controls, gestures and volume warning")) {
                            SettingsRow("Player", "Playback controls, gestures and volume warning") { openRoute("Player") }
                        }
                    }
                }
                if (protectionAndShorts.isNotEmpty()) {
                    SettingsSectionLabel("Protection & Shorts")
                    SettingsGroupCard {
                        protectionAndShorts.forEachIndexed { index, (title, subtitle) ->
                            if (index > 0) SettingsDivider()
                            SettingsRow(title, subtitle, locked = title == "Protection Lock" && smartProtectionLock?.active == true) { openRoute(title) }
                        }
                    }
                }
                if (dataAndDiagnostics.isNotEmpty()) {
                    SettingsSectionLabel("Data & diagnostics")
                    SettingsGroupCard {
                        dataAndDiagnostics.forEachIndexed { index, (title, subtitle) ->
                            if (index > 0) SettingsDivider()
                            SettingsRow(title, subtitle) { openRoute(title) }
                        }
                    }
                }
                if (organize.isEmpty() && !appearanceVisible && protectionAndShorts.isEmpty() && dataAndDiagnostics.isEmpty()) {
                    Text("No settings match your search.", Modifier.padding(vertical = 22.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (activeLock != null) {
                ProtectionLockedScreen(activeLock, smartProtectionLockMessage,
                    onUnlock = { showUnlockConfirmation = true }, modifier = Modifier.fillMaxWidth().weight(1f))
            } else Column(Modifier.fillMaxWidth().weight(1f)) {
                if (page == "protection") SmartProtectionSamplePreview(previewPlayerPreferences)
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = if (page == "protection") Arrangement.spacedBy(12.dp) else Arrangement.Top) {
                when (page) {
                    "library" -> {
                        LibrarySettingsPreview(sampleVideos, galleryPreferences)
                        SettingsSectionTitle("Default layout")
                        AnimatedSegmentedControl(
                            options = listOf(LibraryLayout.GRID.name to "Grid", LibraryLayout.LIST.name to "List"),
                            selected = galleryPreferences.defaultLayout,
                            onSelect = { onSaveGalleryPreferences(galleryPreferences.copy(defaultLayout = it)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingsSectionTitle("Grid", "The preview size is shared with the folder quick control.")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(0 to "Adaptive", 2 to "2 columns", 3 to "3 columns", 4 to "4 columns").forEach { (value, label) ->
                                GalleryChip(selected = galleryPreferences.gridColumns == value,
                                    onClick = { onSaveGalleryPreferences(galleryPreferences.copy(gridColumns = value)) }, label = { Text(label) })
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(92 to "Compact", 108 to "Comfortable", 136 to "Large").forEach { (size, label) ->
                                GalleryChip(selected = galleryPreferences.thumbnailSizeDp == size || (label == "Comfortable" && galleryPreferences.thumbnailSizeDp !in setOf(92, 136)),
                                    onClick = { onSaveGalleryPreferences(galleryPreferences.copy(thumbnailSizeDp = size)) }, label = { Text(label) })
                            }
                        }
                        SettingsSectionTitle("Spacing and shape")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(2 to "Tight", 6 to "Normal", 10 to "Wide").forEach { (value, label) ->
                                GalleryChip(selected = galleryPreferences.gridSpacingDp == value,
                                    onClick = { onSaveGalleryPreferences(galleryPreferences.copy(gridSpacingDp = value)) }, label = { Text(label) })
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(6 to "Soft", 12 to "Rounded", 18 to "Round").forEach { (value, label) ->
                                GalleryChip(selected = galleryPreferences.thumbnailRadiusDp == value,
                                    onClick = { onSaveGalleryPreferences(galleryPreferences.copy(thumbnailRadiusDp = value)) }, label = { Text(label) })
                            }
                        }
                        SettingsSectionTitle("Preview information")
                        SettingsSwitchCard("Show preview information", "Show details and tags alongside previews.", Icons.Default.Tune,
                            galleryPreferences.showGridInformation) { onSaveGalleryPreferences(galleryPreferences.copy(showGridInformation = it)) }
                        SettingsSwitchCard("Show filenames", "Display video names under previews.", Icons.Default.Label,
                            galleryPreferences.showGridFilename) { onSaveGalleryPreferences(galleryPreferences.copy(showGridFilename = it)) }
                        SettingsSwitchCard("Duration badge", "Overlay video length on the thumbnail.", Icons.Default.PlayArrow,
                            galleryPreferences.showGridDuration) { onSaveGalleryPreferences(galleryPreferences.copy(showGridDuration = it)) }
                        SettingsSwitchCard("Resolution badge", "Overlay resolution on Grid and List thumbnails.", Icons.Default.GridView,
                            galleryPreferences.showPreviewResolutionBadge) { onSaveGalleryPreferences(galleryPreferences.copy(showPreviewResolutionBadge = it)) }
                        SettingsSwitchCard("Resolution details", "Show dimensions in the preview information.", Icons.Default.Tune,
                            galleryPreferences.showGridResolution) { onSaveGalleryPreferences(galleryPreferences.copy(showGridResolution = it)) }
                        SettingsSwitchCard("File size", "Show each video's file size.", Icons.Default.MoreVert,
                            galleryPreferences.showGridSize) { onSaveGalleryPreferences(galleryPreferences.copy(showGridSize = it)) }
                        SettingsSwitchCard("Modified date", "Show when a video was last changed.", Icons.Default.Refresh,
                            galleryPreferences.showGridModifiedDate) { onSaveGalleryPreferences(galleryPreferences.copy(showGridModifiedDate = it)) }
                        SettingsSectionTitle("Fast scroll", "The thumb follows the first visible item in Grid and List.")
                        SettingsSwitchCard("Keep scrollbar visible", "Disable the automatic hide timer.", Icons.Default.Tune,
                            galleryPreferences.fastScrollAlwaysVisible) {
                            onSaveGalleryPreferences(galleryPreferences.copy(fastScrollAlwaysVisible = it))
                        }
                        Text("Hide after ${(galleryPreferences.fastScrollHideDelayMs / 1000f).let { String.format(java.util.Locale.getDefault(), "%.1f", it) }} seconds",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        GallerySlider(value = galleryPreferences.fastScrollHideDelayMs.toFloat(), onValueChange = {
                            onSaveGalleryPreferences(galleryPreferences.copy(fastScrollHideDelayMs = it.roundToInt().coerceIn(500, 5000)))
                        }, valueRange = 500f..5000f, steps = 8, enabled = !galleryPreferences.fastScrollAlwaysVisible)
                    }
                    "appearance" -> {
                        SettingsPreviewPanel("Live appearance preview", "These are the app's actual surfaces and navigation components.") {
                            Surface(Modifier.fillMaxWidth().height(116.dp), shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface) {
                                Row(Modifier.fillMaxSize().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    sampleVideos.firstOrNull()?.let { VideoThumbnail(it, Modifier.size(112.dp, 78.dp)
                                        .clip(RoundedCornerShape(galleryPreferences.thumbnailRadiusDp.dp))) }
                                    Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Gallery", style = MaterialTheme.typography.titleSmall)
                                        Text("Your videos, organized", style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                                listOf("Home", "Browser", "Player", "Settings").forEachIndexed { index, label ->
                                    NavigationBarItem(selected = appearancePreviewTab == index,
                                        onClick = { appearancePreviewTab = index },
                                        icon = { Icon(when (index) { 0 -> Icons.Default.Folder; 1 -> Icons.Default.Public;
                                            2 -> Icons.Default.PlayArrow; else -> Icons.Default.Settings }, null) },
                                        label = { Text(label) })
                                }
                            }
                        }
                        SettingsSectionTitle("Interface density")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("COMPACT" to "Compact", "COMFORTABLE" to "Comfortable", "SPACIOUS" to "Spacious").forEach { (value, label) ->
                                GalleryChip(selected = galleryPreferences.density == value,
                                    onClick = { onSaveGalleryPreferences(galleryPreferences.copy(density = value)) }, label = { Text(label) })
                            }
                        }
                    }
                    "player" -> {
                        SettingsPlayerLivePreview(sampleVideos, previewPlayerPreferences, showCensorPreview = false)
                        PlaybackEndSetting()
                        SettingsSectionTitle("Player controls", "Choose where each button appears. Expand reveals the second row in the player.")
                        PlayerCustomControl.entries.forEach { control ->
                            Text(control.label, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(top = 5.dp, bottom = 2.dp))
                            val visibility = playerPreferences.controlVisibility(control)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("ALWAYS" to "Always Visible", "EXPANDED" to "After Expand", "HIDDEN" to "Hidden")
                                    .forEach { (value, label) ->
                                        GalleryChip(selected = visibility == value,
                                            onClick = { onSavePlayerPreferences(playerPreferences.withControlVisibility(control, value)) },
                                            label = { Text(label) })
                                    }
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        SettingsSectionTitle("Player info panel", "Choose which details appear over a video.")
                        SettingsSwitchCard("File name", "Show the current video name.", Icons.Default.Label, playerPreferences.showPlayerFileName) {
                            onSavePlayerPreferences(playerPreferences.copy(showPlayerFileName = it)) }
                        SettingsSwitchCard("Source folder", "Show where the video is stored.", Icons.Default.Folder, playerPreferences.showPlayerSourceFolder) {
                            onSavePlayerPreferences(playerPreferences.copy(showPlayerSourceFolder = it)) }
                        SettingsSwitchCard("Assigned tags", "Show tags and allow editing from the player.", Icons.Default.Label, playerPreferences.showPlayerTags) {
                            onSavePlayerPreferences(playerPreferences.copy(showPlayerTags = it)) }
                        SettingsSwitchCard("Video details", "Show resolution, size, and duration.", Icons.Default.Tune, playerPreferences.showPlayerMetadata) {
                            onSavePlayerPreferences(playerPreferences.copy(showPlayerMetadata = it)) }
                        SettingsSwitchCard("Playback progress", "Show the timeline and timestamps.", Icons.Default.PlayArrow, playerPreferences.showPlayerProgress) {
                            onSavePlayerPreferences(playerPreferences.copy(showPlayerProgress = it)) }
                        SettingsSectionTitle("Player gestures")
                        SettingsSwitchCard("Brightness swipe", "Adjust brightness on the left side.", Icons.Default.Tune, playerPreferences.brightnessSwipe) {
                            onSavePlayerPreferences(playerPreferences.copy(brightnessSwipe = it)) }
                        SettingsSwitchCard("Volume swipe", "Adjust volume on the right side.", Icons.Default.Tune, playerPreferences.volumeSwipe) {
                            onSavePlayerPreferences(playerPreferences.copy(volumeSwipe = it)) }
                        SettingsSwitchCard("Horizontal video swipe", "Switch to the previous or next video.", Icons.Default.PlayArrow, playerPreferences.horizontalSeek) {
                            onSavePlayerPreferences(playerPreferences.copy(horizontalSeek = it)) }
                        SettingsSwitchCard("Double-tap seeking", "Seek forward or backward by double-tapping.", Icons.Default.PlayArrow, playerPreferences.doubleTapSeek) {
                            onSavePlayerPreferences(playerPreferences.copy(doubleTapSeek = it)) }
                        Text("Seek interval", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(5, 10, 20).forEach { seconds ->
                                GalleryChip(selected = playerPreferences.doubleTapSeconds == seconds,
                                    onClick = { onSavePlayerPreferences(playerPreferences.copy(doubleTapSeconds = seconds)) }, label = { Text("${seconds}s") })
                            }
                        }
                        OutlinedTextField(value = playerPreferences.doubleTapSeconds.toString(), onValueChange = { value ->
                            value.toIntOrNull()?.coerceIn(1, 120)?.let { onSavePlayerPreferences(playerPreferences.copy(doubleTapSeconds = it)) }
                        }, label = { Text("Custom seconds") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        SettingsSectionTitle("Volume warning", "Applies to regular playback and Shorts. Muted audio is ignored.")
                        SettingsSwitchCard("Warn before playback", "Pause when audible media volume reaches the threshold.", Icons.Default.Speed,
                            playerPreferences.volumeWarning) { onSavePlayerPreferences(playerPreferences.copy(volumeWarning = it)) }
                        SettingsSwitchCard("Disable Warning When Using Headphones",
                            "Skip the volume warning while headphones or an external audio device is connected.",
                            Icons.Default.VolumeUp, playerPreferences.disableWarningWhenHeadphones) {
                            onSavePlayerPreferences(playerPreferences.copy(disableWarningWhenHeadphones = it))
                        }
                        Text("Threshold · ${playerPreferences.volumeWarningThreshold}%", style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 7.dp))
                        GallerySlider(value = playerPreferences.volumeWarningThreshold.toFloat(), onValueChange = {
                            onSavePlayerPreferences(playerPreferences.copy(volumeWarningThreshold = it.roundToInt().coerceIn(1, 99)))
                        }, valueRange = 1f..99f, steps = 97)
                    }
                    "protection" -> {
                        if (smartProtectionLock?.active == true) {
                            Text("Protection settings are frozen by the active lock. Manage or unlock it in Settings > Protection Lock.",
                                Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        SettingsSwitchCard("Reverse censor mode",
                            "Censor the full video frame, then reveal detected regions. Blur and pixelation use the current frame; solid uses the mask color.",
                            Icons.Default.Shield, playerPreferences.smartProtectionReverseMode) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionReverseMode = it))
                        }
                        SettingsSwitchCard("Enable censor", "Cover sensitive regions detected in the playing video.", Icons.Default.Shield,
                            playerPreferences.smartProtectionEnabled) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionEnabled = it))
                        }
                        SettingsSwitchCard("Censor border",
                            "Outline face regions, or the visible edge of a custom censor image.",
                            Icons.Default.Shield, playerPreferences.smartProtectionBorderEnabled) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionBorderEnabled = it))
                        }
                        if (playerPreferences.smartProtectionBorderEnabled) {
                        Text("Border thickness · ${playerPreferences.smartProtectionBorderWidth} px", style = MaterialTheme.typography.bodyMedium)
                        GallerySlider(value = playerPreferences.smartProtectionBorderWidth.toFloat(), onValueChange = { value ->
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionBorderWidth = value.roundToInt().coerceIn(1, 24)))
                        }, valueRange = 1f..24f)
                        Text("Border color", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF3B30.toInt(), 0xFFFFD60A.toInt(), 0xFF34C759.toInt(), 0xFF0A84FF.toInt()).forEach { colorValue ->
                                Surface(onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionBorderColor = colorValue)) },
                                    modifier = Modifier.size(32.dp), shape = RoundedCornerShape(50), color = Color(colorValue),
                                    border = androidx.compose.foundation.BorderStroke(
                                        if (playerPreferences.smartProtectionBorderColor == colorValue) 3.dp else 1.dp,
                                        if (colorValue == 0xFFFFFFFF.toInt()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))) {}
                            }
                        }
                        }
                        SettingsSectionTitle("Censor appearance", "Choose how detected regions are obscured in the regular player and Shorts.")
                        CensorStyleCarousel(
                            selected = playerPreferences.smartProtectionCensorStyle,
                            solidColor = playerPreferences.smartProtectionCensorColor,
                            onSelect = { style ->
                                if (style == "CUSTOM_IMAGE" && playerPreferences.smartProtectionCustomImagePath.isBlank() &&
                                    playerPreferences.smartProtectionCustomImagePaths.isBlank() &&
                                    playerPreferences.smartProtectionCustomImageFolderUri.isBlank())
                                    showCensorSourceChoice = true
                                else onSavePlayerPreferences(playerPreferences.copy(smartProtectionCensorStyle = style))
                            },
                        )
                        Text("Solid replaces each region with the selected color. Blur softens image detail; Pixelate breaks it into blocks. Custom image places your selected picture over each region.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 5.dp))
                        Text("Mask color", style = MaterialTheme.typography.labelLarge)
                        Text("Used by Solid and as the fallback while a custom image is unavailable.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0xFF000000.toInt(), 0xFF26334F.toInt(), 0xFF7A2048.toInt(), 0xFFFFFFFF.toInt()).forEach { colorValue ->
                                Surface(onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionCensorColor = colorValue)) },
                                    modifier = Modifier.size(32.dp), shape = RoundedCornerShape(50), color = Color(colorValue),
                                    border = androidx.compose.foundation.BorderStroke(
                                        if (playerPreferences.smartProtectionCensorColor == colorValue) 3.dp else 1.dp,
                                        if (colorValue == 0xFFFFFFFF.toInt()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))) {}
                            }
                        }
                        SettingsGroupCard {
                            // One slider drives both blur and pixelation strength; each keeps its own saved value.
                            val blurAndPixel = (playerPreferences.smartProtectionBlurIntensity + playerPreferences.smartProtectionPixelIntensity) / 2
                            CompactSliderRow(label = "Blur & pixelation", valueText = "$blurAndPixel",
                                value = blurAndPixel.toFloat(), valueRange = 1f..200f,
                                fill = MaterialTheme.colorScheme.primary,
                                onValueChange = { value ->
                                    val level = value.roundToInt().coerceIn(1, 200)
                                    onSavePlayerPreferences(playerPreferences.copy(
                                        smartProtectionBlurIntensity = level, smartProtectionPixelIntensity = level))
                                })
                        }
                        if (playerPreferences.smartProtectionCensorStyle == "CUSTOM_IMAGE") {
                        SettingsSectionTitle("Custom image censor", "Use a transparent sticker or image over each detected region. Images are copied into private app storage and remain on this device.")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("MULTIPLE" to "Multiple images", "FOLDER" to "Image folder").forEach { (mode, label) ->
                                GalleryChip(selected = playerPreferences.smartProtectionCustomImageMode == mode,
                                    onClick = {
                                        if (mode == "FOLDER" && playerPreferences.smartProtectionCustomImageFolderUri.isBlank()) onChooseProtectionFolder()
                                        else if (mode == "MULTIPLE" && playerPreferences.customImagePathList().isEmpty())
                                            customImagesPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                                        else onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageMode = mode,
                                            smartProtectionCensorStyle = "CUSTOM_IMAGE"))
                                    }, label = { Text(label) })
                            }
                        }
                        if (playerPreferences.smartProtectionCustomImageMode == "FOLDER") {
                            Text(if (playerPreferences.smartProtectionCustomImageFolderUri.isBlank()) "No folder selected"
                                else "${DocumentFile.fromTreeUri(context, Uri.parse(playerPreferences.smartProtectionCustomImageFolderUri))?.name ?: "Selected folder"} · $censorFolderImageCount images",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GalleryButton(onClick = onChooseProtectionFolder, modifier = Modifier.weight(1f)) {
                                    Text(if (playerPreferences.smartProtectionCustomImageFolderUri.isBlank()) "Choose folder" else "Change folder")
                                }
                                GalleryTextButton(onClick = { onSavePlayerPreferences(playerPreferences.copy(
                                    smartProtectionCustomImageFolderUri = "", smartProtectionCustomImageMode = "SINGLE",
                                    smartProtectionCensorStyle = if (playerPreferences.smartProtectionCustomImagePath.isBlank()) "SOLID" else "CUSTOM_IMAGE")) },
                                    enabled = playerPreferences.smartProtectionCustomImageFolderUri.isNotBlank()) { Text("Remove") }
                            }
                        }
                        if (playerPreferences.smartProtectionCustomImageMode == "FOLDER" ||
                            (playerPreferences.smartProtectionCustomImageMode == "MULTIPLE" && playerPreferences.customImagePathList().size > 1)) {
                            Text("Rotate image", style = MaterialTheme.typography.labelLarge)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("EVERY_5_SECONDS" to "5s", "EVERY_10_SECONDS" to "10s", "EVERY_30_SECONDS" to "30s",
                                    "EVERY_MINUTE" to "1m", "EVERY_VIDEO" to "Video", "EVERY_SESSION" to "Session", "MANUAL" to "Manual",
                                    "CUSTOM_INTERVAL" to "Custom").forEach { (mode, label) ->
                                    GalleryChip(selected = playerPreferences.smartProtectionCustomImageRotation == mode,
                                        onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageRotation = mode)) },
                                        label = { Text(label) })
                                }
                            }
                            if (playerPreferences.smartProtectionCustomImageRotation == "CUSTOM_INTERVAL") {
                                Text("Custom interval · ${playerPreferences.smartProtectionCustomImageIntervalSeconds}s",
                                    style = MaterialTheme.typography.bodySmall)
                                GallerySlider(value = playerPreferences.smartProtectionCustomImageIntervalSeconds.toFloat(),
                                    onValueChange = { onSavePlayerPreferences(playerPreferences.copy(
                                        smartProtectionCustomImageIntervalSeconds = it.roundToInt().coerceIn(5, 3600))) },
                                    valueRange = 5f..3600f)
                            }
                        }
                        Surface(Modifier.fillMaxWidth().height(112.dp), shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant) {
                            Box(contentAlignment = Alignment.Center) {
                                customCensorPreview?.let { Image(it.asImageBitmap(), "Custom censor preview",
                                    Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit) }
                                    ?: Text("No custom image selected", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GalleryButton(onClick = { customImagesPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp")) },
                                modifier = Modifier.weight(1f)) {
                            Text(if (playerPreferences.smartProtectionCustomImagePath.isBlank() && playerPreferences.smartProtectionCustomImagePaths.isBlank()) "Choose images" else "Replace images")
                            }
                            GalleryTextButton(onClick = {
                                onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImagePath = "",
                                    smartProtectionCustomImagePaths = "", smartProtectionCensorStyle = "SOLID"))
                            }, enabled = playerPreferences.smartProtectionCustomImagePath.isNotBlank() ||
                                playerPreferences.smartProtectionCustomImagePaths.isNotBlank()) { Text("Reset") }
                        }
                        Text("Fit", style = MaterialTheme.typography.labelLarge)
                        Text("Fit keeps the whole picture, Fill crops it to cover the box, and Stretch fills the box exactly.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("FIT" to "Fit", "FILL" to "Fill", "STRETCH" to "Stretch").forEach { (mode, label) ->
                                GalleryChip(selected = playerPreferences.smartProtectionCustomImageFit == mode,
                                    onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageFit = mode)) },
                                    label = { Text(label) })
                            }
                        }
                        SettingsSwitchCard("Rotate to match box",
                            "Turn the picture 90 degrees when that matches the box orientation better.",
                            Icons.Default.Refresh, playerPreferences.smartProtectionCustomImageAutoRotate) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageAutoRotate = it))
                        }
                        Text("Image scale · ${playerPreferences.smartProtectionCustomImageScale}%", style = MaterialTheme.typography.bodyMedium)
                        Text("Resize the picture relative to each detected box.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GallerySlider(value = playerPreferences.smartProtectionCustomImageScale.toFloat(), onValueChange = { value ->
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageScale = value.roundToInt().coerceIn(50, 200)))
                        }, valueRange = 50f..200f)
                        Text("Padding · ${playerPreferences.smartProtectionCustomImagePadding}%", style = MaterialTheme.typography.bodyMedium)
                        Text("Expand the image area around a detected box. Keep this low to avoid covering nearby content.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GallerySlider(value = playerPreferences.smartProtectionCustomImagePadding.toFloat(), onValueChange = { value ->
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImagePadding = value.roundToInt().coerceIn(0, 40)))
                        }, valueRange = 0f..40f)
                        Text("Image opacity · ${playerPreferences.smartProtectionCustomImageOpacity}%", style = MaterialTheme.typography.bodyMedium)
                        GallerySlider(value = playerPreferences.smartProtectionCustomImageOpacity.toFloat(), onValueChange = { value ->
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageOpacity = value.roundToInt().coerceIn(0, 100)))
                        }, valueRange = 0f..100f)
                        }
                        SettingsGroupCard {
                            SettingsRow("Body parts & faces",
                                "${playerPreferences.puryFiLabels().size} of ${PuryFiCategories.ALL.size} body parts censored \u00b7 ${if (playerPreferences.protectFace) "faces on" else "faces off"}") {
                                showBodyPartsSheet = true
                            }
                        }
                        if (showBodyPartsSheet) ModalBottomSheet(
                            onDismissRequest = { showBodyPartsSheet = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                        SettingsSectionTitle("Body parts", "Pick exactly which PuryFi body-part categories are detected and censored.")
                        Text("Exposed (naked)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                        PuryFiCategories.EXPOSED.forEach { category ->
                            val checked = category.label in playerPreferences.puryFiLabels()
                            SettingsSwitchCard(category.title, "${if (checked) "On · Censor" else "Off · Leave visible"} detections for this category.",
                                Icons.Default.Shield, checked) { enabled ->
                                onSavePlayerPreferences(playerPreferences.withPuryFiLabel(category.label, enabled))
                            }
                        }
                        Text("Covered", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                        PuryFiCategories.COVERED.forEach { category ->
                            val checked = category.label in playerPreferences.puryFiLabels()
                            SettingsSwitchCard(category.title, "${if (checked) "On · Censor" else "Off · Leave visible"} detections for this category.",
                                Icons.Default.Shield, checked) { enabled ->
                                onSavePlayerPreferences(playerPreferences.withPuryFiLabel(category.label, enabled))
                            }
                        }
                        SettingsSectionTitle("Face detector", "Body parts always use PuryFi. Choose which model finds faces.")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ML_KIT" to "ML Kit (contours)", "PURYFI" to "PuryFi (boxes)").forEach { (mode, title) ->
                                GalleryChip(selected = playerPreferences.smartProtectionFaceDetector == mode,
                                    onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionFaceDetector = mode)) },
                                    label = { Text(title) })
                            }
                        }
                        SettingsSwitchCard("Censor female faces",
                            "${if (playerPreferences.protectFace && playerPreferences.protectFemaleFace) "On · Censor" else "Off · Leave visible"} female faces from the face detector.",
                            Icons.Default.Shield, playerPreferences.protectFace && playerPreferences.protectFemaleFace) {
                            onSavePlayerPreferences(playerPreferences.copy(protectFemaleFace = it,
                                protectFace = it || (playerPreferences.protectFace && playerPreferences.protectMaleFace)))
                        }
                        SettingsSwitchCard("Censor male faces",
                            "${if (playerPreferences.protectFace && playerPreferences.protectMaleFace) "On · Censor" else "Off · Leave visible"} male faces from the face detector.",
                            Icons.Default.Shield, playerPreferences.protectFace && playerPreferences.protectMaleFace) {
                            onSavePlayerPreferences(playerPreferences.copy(protectMaleFace = it,
                                protectFace = it || (playerPreferences.protectFace && playerPreferences.protectFemaleFace)))
                        }
                            }
                        }
                        GalleryTextButton(onClick = { showAdvancedProtection = !showAdvancedProtection }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (showAdvancedProtection) "Hide advanced" else "Show advanced",
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                        if (showAdvancedProtection) {
                        SettingsSwitchCard("Performance overlay", "Show detection timing and region count in the bottom-right corner while watching.",
                            Icons.Default.Tune, playerPreferences.smartProtectionPerformanceOverlay) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionPerformanceOverlay = it))
                        }
                        SettingsSectionTitle("Detection sensitivity · ${"%.2f".format(playerPreferences.smartProtectionConfidence)}")
                        GallerySlider(value = playerPreferences.smartProtectionConfidence, onValueChange = { value ->
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionConfidence = ((value * 100).roundToInt() / 100f).coerceIn(0.4f, 0.99f)))
                        }, valueRange = 0.4f..0.99f)
                        Text("Minimum score for a detection to be censored. The default 0.60 is a test value, not a tuned result. "
                            + "PuryFi's own model drops anything below 0.40, so lower settings have no effect. Raise it if harmless areas get covered; lower it if real detections are missed.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SettingsSectionTitle("Face and body padding", "Expand the detected area around faces and bodies.")
                        Text("Face padding � ${playerPreferences.smartProtectionFacePadding}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = playerPreferences.smartProtectionFacePadding.toFloat(), onValueChange = {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionFacePadding = it.roundToInt().coerceIn(0, 50)))
                        }, valueRange = 0f..50f)
                        Text("Body padding � ${playerPreferences.smartProtectionBodyPadding}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = playerPreferences.smartProtectionBodyPadding.toFloat(), onValueChange = {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionBodyPadding = it.roundToInt().coerceIn(0, 50)))
                        }, valueRange = 0f..50f)
                        SettingsSectionTitle("Frame sampling", "How often frames are analysed. Slow inference skips stale frames instead of building a queue.")
                        val samplingOptions = listOf(
                            -1 to "Adaptive", 50 to "50 ms", 100 to "100 ms", 150 to "150 ms", 200 to "200 ms", 250 to "250 ms",
                            300 to "300 ms", 400 to "400 ms", 500 to "500 ms", 750 to "750 ms", 1000 to "1 s", 0 to "Every frame"
                        )
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            samplingOptions.forEach { (interval, label) ->
                                GalleryChip(selected = playerPreferences.smartProtectionSamplingIntervalMs == interval,
                                    onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionSamplingIntervalMs = interval)) },
                                    label = { Text(label) })
                            }
                        }
                        Text("Adaptive mode reduces capture resolution when inference is slow and adjusts the timeline interval to detector latency.",
                            Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    "protection_lock" -> {
                        run {
                            SettingsSectionTitle("Protection Lock", "Freeze the current Smart Protection configuration for a timed session.")
                            ProtectionLockSetup(
                                durationMs = lockDurationMs, onDurationChange = { lockDurationMs = it },
                                timerMode = lockTimerMode, onTimerModeChange = { lockTimerMode = it },
                                password = lockPassword, onPasswordChange = { lockPassword = it },
                                confirmation = lockPasswordConfirmation, onConfirmationChange = { lockPasswordConfirmation = it },
                                enabled = playerPreferences.smartProtectionCategories().isNotEmpty(),
                                starting = protectionLockStarting,
                                onStart = {
                                    if (!protectionLockStarting) {
                                        protectionLockStarting = true
                                        onStartProtectionLock(lockDurationMs, lockTimerMode, lockPassword, playerPreferences)
                                    }
                                }
                            )
                            smartProtectionLockMessage?.let { Text(it, color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
                        }
                    }
                    "trigger_training" -> TriggerTrainingSettings()
                    "shorts" -> {
                        SettingsSectionTitle("Feed")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(15000L to "15 sec", 30000L to "30 sec", 60000L to "1 min", Long.MAX_VALUE to "Any").forEach { (duration, title) ->
                                GalleryChip(selected = shortsPreferences.maxDurationMs == duration,
                                    onClick = { onSaveShortsPreferences(shortsPreferences.copy(maxDurationMs = duration)) }, label = { Text(title) })
                            }
                        }
                        SettingsSectionTitle("Orientation")
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("VERTICAL" to "Vertical", "HORIZONTAL" to "Horizontal", "BOTH" to "Both").forEach { (value, title) ->
                                GalleryChip(selected = shortsPreferences.orientation == value,
                                    onClick = { onSaveShortsPreferences(shortsPreferences.copy(orientation = value)) }, label = { Text(title) })
                            }
                        }
                        SettingsSectionTitle("Resolution", "Selecting multiple levels includes videos meeting any selected level.")
                        val active = resolutionFilterSet(shortsPreferences.resolutionFilters)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(ResolutionFilter.HD to "HD", ResolutionFilter.FULL_HD to "Full HD", ResolutionFilter.UHD to "UHD").forEach { (level, title) ->
                                GalleryChip(selected = level in active, onClick = {
                                    val next = if (level in active) active - level else active + level
                                    onSaveShortsPreferences(shortsPreferences.copy(resolutionFilters = next.joinToString("|") { it.name }))
                                }, label = { Text(title) })
                            }
                        }
                        if (active.isNotEmpty()) GalleryTextButton(onClick = { onSaveShortsPreferences(shortsPreferences.copy(resolutionFilters = "")) }) { Text("Clear resolution filters") }
                        SettingsSectionTitle("Playback")
                        SettingsSwitchCard("Exclude watched", "Hide watched videos in a new session.", Icons.Default.PlayArrow, shortsPreferences.excludeWatched) {
                            onSaveShortsPreferences(shortsPreferences.copy(excludeWatched = it)) }
                        SettingsSwitchCard("Shuffle", "Randomize the Shorts queue.", Icons.Default.Shuffle, shortsPreferences.shuffle) {
                            onSaveShortsPreferences(shortsPreferences.copy(shuffle = it)) }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("FIT" to "Fit", "STRETCH" to "Stretch").forEach { (value, title) ->
                                GalleryChip(selected = shortsPreferences.scaling == value,
                                    onClick = { onSaveShortsPreferences(shortsPreferences.copy(scaling = value)) }, label = { Text(title) })
                            }
                        }
                        GalleryButton(onClick = onOpenShorts, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Text("Open Shorts folder and tag filters")
                        }
                    }
                    "tags" -> {
                        SettingsSectionTitle("Backup and restore", "Back up and restore your tags and all customized app settings and preferences, including appearance, playback, library, filters and other configurations.")
                        Text("Video fingerprints help restored tag assignments follow files that have moved.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GalleryButton(onClick = onExportTags, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("Export tag backup") }
                        GalleryButton(onClick = onImportTags, modifier = Modifier.fillMaxWidth()) { Text("Restore tag backup") }
                        val autoBackups = remember(page) { AutoBackupStore.list() }
                        Text(
                            when {
                                !AutoBackupStore.canWrite() -> "Automatic backups need all-files access. Allow it in Android settings so backups survive uninstalling the app."
                                autoBackups.isEmpty() -> "Automatic backups are saved to ${AutoBackupStore.DISPLAY_PATH} after your tags or settings change."
                                else -> "${autoBackups.size} of ${AutoBackupStore.MAX_BACKUPS} automatic backups kept in ${AutoBackupStore.DISPLAY_PATH}."
                            },
                            Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    "duplicates" -> {
                        SettingsSectionTitle("Duplicate cleanup", "Find exact matches, then review before removing files.")
                        GalleryButton(onClick = onFindDuplicates, enabled = !isFindingDuplicates, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isFindingDuplicates) "Checking duplicates…" else "Review exact duplicates")
                        }
                        SettingsSectionTitle("Hidden videos")
                        GalleryButton(onClick = onManageHiddenVideos, modifier = Modifier.fillMaxWidth()) { Text("Manage hidden videos · $hiddenVideoCount") }
                    }
                    "diagnostics" -> {
                        SettingsSectionTitle("On-device reports", "Crash reports and diagnostic events are stored only in this app's private storage. Nothing is uploaded automatically.")
                        SettingsSwitchCard("Record recoverable diagnostics", "Disabling this keeps uncaught crash capture enabled but stops optional error, warning and information events.",
                            Icons.Default.Tune, diagnosticLoggingEnabled) {
                            diagnosticLoggingEnabled = it
                            AppDiagnostics.setEnabled(context, it)
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("ALL" to "All", "CRASH" to "Crashes", "ERROR" to "Errors", "WARNING" to "Warnings", "INFORMATION" to "Info")
                                .forEach { (value, label) -> GalleryChip(selected = diagnosticSeverity == value,
                                    onClick = { diagnosticSeverity = value }, label = { Text(label) }) }
                        }
                        OutlinedTextField(value = diagnosticFeatureSearch, onValueChange = { diagnosticFeatureSearch = it },
                            modifier = Modifier.fillMaxWidth().padding(top = 5.dp), singleLine = true,
                            label = { Text("Filter by feature") }, placeholder = { Text("Downloads, Browser, Player…") })
                        // Export and list share one filter so exported files match the selected categories.
                        val visibleDiagnostics = diagnosticEvents.filter { event ->
                            (diagnosticSeverity == "ALL" || event.severity == diagnosticSeverity) &&
                                (diagnosticFeatureSearch.isBlank() || event.feature.contains(diagnosticFeatureSearch.trim(), ignoreCase = true))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            GalleryTextButton(onClick = {
                                coroutineScope.launch { diagnosticEvents = withContext(Dispatchers.IO) { AppDiagnostics.load(context) } }
                            }) { Icon(Icons.Default.Refresh, null); Text("Refresh") }
                            GalleryTextButton(onClick = {
                                runCatching { context.startActivity(Intent.createChooser(AppDiagnostics.exportIntent(context, visibleDiagnostics), "Share diagnostic reports")) }
                                    .onFailure { Toast.makeText(context, "Could not open sharing options.", Toast.LENGTH_SHORT).show() }
                            }, enabled = visibleDiagnostics.isNotEmpty()) { Text("Export shown (${visibleDiagnostics.size})") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            GalleryTextButton(onClick = { confirmClearDiagnostics = true }, enabled = diagnosticEvents.isNotEmpty()) {
                                Icon(Icons.Default.DeleteOutline, null); Text("Clear all")
                            }
                        }
                        if (visibleDiagnostics.isEmpty()) Text("No reports match this filter.", Modifier.padding(vertical = 18.dp),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        visibleDiagnostics.take(100).forEach { event ->
                            val tint = when (event.severity) {
                                "CRASH", "ERROR" -> MaterialTheme.colorScheme.error
                                "WARNING" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(onClick = { selectedDiagnostic = event }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
                                Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(event.severity, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Text(" · ${event.feature}", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.weight(1f))
                                        Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                                            .format(java.util.Date(event.timestamp)), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(event.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (event.operation.isNotBlank()) Text(event.operation, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                }
            }
            }
    }
    selectedDiagnostic?.let { event ->
        AlertDialog(onDismissRequest = { selectedDiagnostic = null },
            title = { Text(event.summary, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text(AppDiagnostics.format(event), style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = {
                Row {
                    GalleryTextButton(onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Gallery diagnostic report", AppDiagnostics.format(event)))
                        Toast.makeText(context, "Report copied.", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                    GalleryTextButton(onClick = {
                        runCatching { context.startActivity(Intent.createChooser(AppDiagnostics.shareIntent(event), "Share diagnostic report")) }
                            .onFailure { Toast.makeText(context, "Could not open sharing options.", Toast.LENGTH_SHORT).show() }
                    }) { Text("Share") }
                    GalleryTextButton(onClick = { selectedDiagnostic = null }) { Text("Done") }
                }
            })
    }
    if (confirmClearDiagnostics) AlertDialog(onDismissRequest = { confirmClearDiagnostics = false },
        title = { Text("Clear diagnostic reports?") },
        text = { Text("This permanently deletes saved diagnostic events from this device.") },
        confirmButton = { GalleryTextButton(onClick = {
            confirmClearDiagnostics = false
            coroutineScope.launch(Dispatchers.IO) { AppDiagnostics.clear(context) }
            diagnosticEvents = emptyList()
        }) { Text("Clear") } },
        dismissButton = { GalleryTextButton(onClick = { confirmClearDiagnostics = false }) { Text("Cancel") } })
    if (showUnlockConfirmation) {
        AlertDialog(onDismissRequest = { if (!unlockInProgress) { showUnlockConfirmation = false; unlockPassword = "" } },
            title = { Text("Unlock Smart Protection?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Early unlock will end this protection lock immediately. Enter the password you set when activating it.")
                OutlinedTextField(value = unlockPassword, onValueChange = { unlockPassword = it },
                    label = { Text("Unlock password") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                smartProtectionLockMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { GalleryTextButton(enabled = unlockPassword.isNotEmpty() && !unlockInProgress, onClick = {
                unlockInProgress = true
                onUnlockProtectionLock(unlockPassword) { unlocked ->
                    unlockInProgress = false
                    if (unlocked) { showUnlockConfirmation = false; unlockPassword = "" }
                }
            }) { Text(if (unlockInProgress) "Checking..." else "Unlock") } },
            dismissButton = { GalleryTextButton(enabled = !unlockInProgress, onClick = { showUnlockConfirmation = false; unlockPassword = "" }) { Text("Keep locked") } })
    }

}


private val LockInputBackground: Color @Composable get() = LocalGalleryPalette.current.card
private val LockBorder: Color @Composable get() = LocalGalleryPalette.current.border

private fun lockedProtectionSummary(lock: SmartProtectionLockEntity): String {
    val configuration = runCatching { JSONObject(lock.configurationJson) }.getOrNull()
    val categories = listOf(
        "Anus" to "protectAnus", "Nude breasts" to "protectNudeBreasts", "Nipple" to "protectNipple",
        "Penis" to "protectPenis", "Vagina" to "protectVagina", "Face" to "protectFace"
    ).filter { (_, key) -> configuration?.optBoolean(key, false) == true }.joinToString(", ").ifBlank { "Safe fallback" }
    val puryFiLabels = runCatching {
        PuryFiCategories.parse(configuration?.optString("smartProtectionPuryFiCategories").orEmpty())
    }.getOrDefault(emptySet())
    val puryFiCategories = puryFiLabels.map { it.replace('_', ' ').replaceFirstChar(Char::uppercase) }
    val faceTypes = buildList {
        if (configuration?.optBoolean("protectFemaleFace", false) == true) add("Female face")
        if (configuration?.optBoolean("protectMaleFace", false) == true) add("Male face")
    }
    val allCategories = (categories.takeUnless { it == "Safe fallback" }?.split(", ").orEmpty() + puryFiCategories + faceTypes)
        .distinct().joinToString(", ").ifBlank { "Safe fallback" }
    val style = when (configuration?.optString("smartProtectionCensorStyle")) {
        "BLUR" -> "Blur"; "PIXELATE" -> "Pixelation"; "CUSTOM_IMAGE" -> "Custom image"; else -> "Solid"
    }
    return "$allCategories \u00b7 $style"
}

@Composable
private fun ProtectionLockSetup(
    durationMs: Long, onDurationChange: (Long) -> Unit,
    timerMode: String, onTimerModeChange: (String) -> Unit,
    password: String, onPasswordChange: (String) -> Unit,
    confirmation: String, onConfirmationChange: (String) -> Unit,
    enabled: Boolean, starting: Boolean, onStart: () -> Unit
) {
    val durations = listOf(15L to "15 min", 30L to "30 min", 60L to "1 hour", 120L to "2 hours", 240L to "4 hours", 480L to "8 hours", 1440L to "24 hours")
    val colors = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = LockInputBackground, unfocusedContainerColor = LockInputBackground,
        disabledContainerColor = LockInputBackground,
        focusedBorderColor = colors.primary, unfocusedBorderColor = LockBorder,
        focusedLabelColor = colors.primary, unfocusedLabelColor = colors.onSurfaceVariant,
        focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface,
        cursorColor = colors.primary, errorBorderColor = colors.error,
    )
    var customSelected by remember { mutableStateOf(durations.none { it.first * 60_000L == durationMs }) }
    var customText by remember { mutableStateOf(if (customSelected) (durationMs / 60_000L).toString() else "") }
    val customMinutes = customText.toLongOrNull()
    val customValid = customMinutes != null && customMinutes in 1L..1440L
    val canStart = enabled && password.isNotEmpty() && password == confirmation && (!customSelected || customValid)
    val disabledReason = when {
        !enabled -> "Enable at least one PuryFi or face category before starting a lock."
        customSelected && !customValid -> "Enter a custom duration between 1 and 1440 minutes."
        password.isEmpty() -> "Enter a password to unlock Smart Protection."
        password != confirmation -> "Confirm the same password to enable the lock."
        else -> null
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSectionLabel("Duration")
        val chips: List<Pair<Long?, String>> = durations.map { (minutes, label) -> minutes to label } + (null to "Custom")
        chips.chunked(4).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (minutes, label) ->
                    val isCustom = minutes == null
                    val selected = if (isCustom) customSelected else !customSelected && durationMs == minutes!! * 60_000L
                    GalleryChip(selected = selected,
                        onClick = {
                            if (isCustom) {
                                customSelected = true
                                customMinutes?.takeIf { customValid }?.let { onDurationChange(it * 60_000L) }
                            } else {
                                customSelected = false
                                onDurationChange(minutes!! * 60_000L)
                            }
                        },
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.weight(1f))
                }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (customSelected) {
            OutlinedTextField(value = customText,
                onValueChange = { text ->
                    val digits = text.filter { it.isDigit() }.take(4)
                    customText = digits
                    digits.toLongOrNull()?.takeIf { it in 1L..1440L }?.let { onDurationChange(it * 60_000L) }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Custom minutes") },
                supportingText = { Text("Between 1 and 1440 minutes (24 hours max).") },
                isError = customText.isNotEmpty() && !customValid,
                singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        }
        SettingsSectionLabel("Timer")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LockTimerModeCard("While app is open", "Counts only while Gallery is open.",
                selected = timerMode == "IN_APP", modifier = Modifier.weight(1f)) { onTimerModeChange("IN_APP") }
            LockTimerModeCard("Real time", "Keeps counting when the app is closed.",
                selected = timerMode == "GLOBAL", modifier = Modifier.weight(1f)) { onTimerModeChange("GLOBAL") }
        }
        SettingsSectionLabel("Password")
        OutlinedTextField(value = password, onValueChange = onPasswordChange, modifier = Modifier.fillMaxWidth(),
            label = { Text("Unlock password") },
            supportingText = { Text("Only a salted hash is saved. You need it to unlock early.") },
            singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        OutlinedTextField(value = confirmation, onValueChange = onConfirmationChange, modifier = Modifier.fillMaxWidth(),
            label = { Text("Confirm password") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = fieldColors,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            isError = confirmation.isNotEmpty() && confirmation != password)
        disabledReason?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        GalleryButton(onClick = onStart, primary = true, enabled = canStart && !starting,
            modifier = Modifier.fillMaxWidth().alpha(if (canStart && !starting) 1f else 0.45f).padding(top = 4.dp)) {
            Text(if (starting) "Saving lock..." else "Start lock", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LockTimerModeCard(title: String, subtitle: String, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primary.copy(alpha = 0.12f) else LockInputBackground,
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.5.dp else 1.dp,
            if (selected) colors.primary else LockBorder)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                color = if (selected) colors.primary else colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

/** Full-screen countdown shown instead of Smart Protection settings while a lock is active. */
@Composable
private fun ProtectionLockedScreen(lock: SmartProtectionLockEntity, message: String?, onUnlock: () -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val remaining = lock.remainingMs.coerceAtLeast(0L)
    val total = lock.durationMs.coerceAtLeast(1L)
    val progress = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val seconds = (remaining + 999L) / 1000L
    val timeText = "%02d:%02d:%02d".format(seconds / 3600L, (seconds / 60L) % 60L, seconds % 60L)
    val summary = remember(lock.configurationJson) { lockedProtectionSummary(lock) }
    val modeText = if (lock.timerMode == "GLOBAL") "Real-time timer" else "In-app timer"
    Column(modifier.verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.size(236.dp), contentAlignment = Alignment.Center) {
            val lockBorderColor = LockBorder
            Canvas(Modifier.fillMaxSize()) {
                val strokePx = 12.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                drawArc(color = lockBorderColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(width = strokePx, cap = StrokeCap.Round))
                drawArc(color = colors.primary, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(width = strokePx, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(HeartLockLockedIcon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
                Text(timeText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface)
                Text("remaining", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Locked", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Smart Protection settings are hidden until the timer ends or you unlock early.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.surfaceContainer,
            border = androidx.compose.foundation.BorderStroke(1.dp, LockBorder)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(modeText, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error, textAlign = TextAlign.Center) }
        GalleryButton(onClick = onUnlock, primary = true, modifier = Modifier.fillMaxWidth()) {
            Text("Unlock now", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PreferenceSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Bottom panel shared by the video player and the Shorts player: info above, a full-width progress bar with
 * the times, and a fixed Pause button. It is anchored to the bottom, so expanding the info never moves the bar.
 */
@Composable
private fun PlayerBottomPanel(
    modifier: Modifier = Modifier,
    info: @Composable ColumnScope.() -> Unit,
    showProgress: Boolean,
    progress: Float,
    position: Long,
    duration: Long,
    seeking: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onSeekBack: (() -> Unit)? = null,
    onSeekForward: (() -> Unit)? = null,
    seekSeconds: Int = 10,
) {
    Column(modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.72f)).navigationBarsPadding()
        .padding(top = 10.dp, bottom = 6.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), content = info)
        if (showProgress) {
            GallerySlider(value = progress.coerceIn(0f, 1f), onValueChange = onSeekPreview,
                onValueChangeFinished = onSeekFinished, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(if (seeking) (progress * duration).toLong() else position), color = Color.White,
                    style = MaterialTheme.typography.labelMedium)
                Text(formatTime(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            if (onPrevious != null) IconButton(onClick = onPrevious) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous video", tint = Color.White)
            }
            if (onSeekBack != null) IconButton(onClick = onSeekBack) {
                Icon(Icons.Default.Replay10, contentDescription = "Back $seekSeconds seconds", tint = Color.White)
            }
            Surface(onClick = onPlayPause, shape = CircleShape, color = LocalGalleryPalette.current.text, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play", tint = LocalGalleryPalette.current.background)
                }
            }
            if (onSeekForward != null) IconButton(onClick = onSeekForward) {
                Icon(Icons.Default.Forward10, contentDescription = "Forward $seekSeconds seconds", tint = Color.White)
            }
            if (onNext != null) IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next video", tint = Color.White)
            }
        }
    }
}

@Composable
private fun PlayerInfoChip(label: String) {
    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(7.dp)) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1,
            style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.92f))
    }
}

private fun librarySortShortLabel(sort: LibrarySort): String = when (sort) {
    LibrarySort.NAME_ASC -> "Name A-Z"
    LibrarySort.NAME_DESC -> "Name Z-A"
    LibrarySort.NEWEST -> "Newest"
    LibrarySort.OLDEST -> "Oldest"
    LibrarySort.LARGEST -> "Largest"
    LibrarySort.SMALLEST -> "Smallest"
    LibrarySort.DURATION -> "Longest"
    LibrarySort.RESOLUTION -> "Highest res"
}

/** Labelled pill used in the library top row; shows the current filter or sort state. */
@Composable
private fun LibraryPillButton(icon: ImageVector, label: String, count: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)) {
        Row(Modifier.height(36.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (count > 0) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Text("$count", Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun BrowserSuggestionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = Color.Transparent) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private class GalleryBrowserTab(val id: Int, url: String) {
    var url by mutableStateOf(url)
    var title by mutableStateOf("New tab")
    var webView: WebView? = null
    var preview by mutableStateOf<Bitmap?>(null)
}
private const val MAX_BROWSER_TABS = 12
private data class YtDlpTarget(
    val id: String, val url: String, val pageUrl: String, val title: String,
    val userAgent: String, val cookieFile: String?, val thumbnailUrl: String? = null
)
private data class BrowserDownload(
    val id: Long, val title: String, val source: String, val status: Int, val progress: Int,
    val bytes: Long, val total: Long, val speed: Long, val reason: Int, val uri: String?, val postUrl: String?,
    val thumbnailUrl: String? = null, val format: String = ""
)
private data class BrowserDownloadListEntry(
    val key: String, val title: String, val createdAt: Long, val size: Long,
    val direct: BrowserDownload? = null, val work: androidx.work.WorkInfo? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowserDownloadRow(
    title: String,
    source: String,
    state: String,
    details: String,
    progress: Int?,
    thumbnailUri: String?,
    format: String = "",
    eta: String? = null,
    failure: String? = null,
    active: Boolean,
    paused: Boolean = false,
    canPause: Boolean = false,
    canRetry: Boolean,
    canOpen: Boolean,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onSelect: () -> Unit = {},
    onStartSelect: () -> Unit = {},
    onStop: () -> Unit,
    onPauseResume: () -> Unit = {},
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    onThumbnailClick: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onOpenOriginal: (() -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    val stateColor = when {
        state == "Failed" -> MaterialTheme.colorScheme.error
        state == "Completed" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).combinedClickable(
            onClick = { if (selectionMode) onSelect() }, onLongClick = onStartSelect),
        shape = RoundedCornerShape(17.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                DownloadFileThumbnail(thumbnailUri,
                    Modifier.size(width = 108.dp, height = 88.dp).clip(RoundedCornerShape(12.dp)), onThumbnailClick)
                Column(Modifier.weight(1f).padding(start = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(title, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.MoreVert, "Download actions", modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (active && canPause) DropdownMenuItem(
                                    text = { Text(if (paused) "Resume" else "Pause") },
                                    leadingIcon = { Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause, null) },
                                    onClick = { menu = false; onPauseResume() })
                                if (active) DropdownMenuItem(text = { Text("Cancel download") },
                                    leadingIcon = { Icon(Icons.Default.Close, null) }, onClick = { menu = false; onStop() })
                                if (canRetry) DropdownMenuItem(text = { Text("Retry") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, null) }, onClick = { menu = false; onRetry() })
                                if (canOpen) DropdownMenuItem(text = { Text("Open file") },
                                    leadingIcon = { Icon(Icons.Default.PlayArrow, null) }, onClick = { menu = false; onOpen() })
                                if (onShare != null) DropdownMenuItem(text = { Text("Share file") },
                                    leadingIcon = { Icon(Icons.Default.Share, null) }, onClick = { menu = false; onShare() })
                                if (onOpenOriginal != null) DropdownMenuItem(text = { Text("Open source page") },
                                    leadingIcon = { Icon(Icons.Default.OpenInBrowser, null) }, onClick = { menu = false; onOpenOriginal() })
                                DropdownMenuItem(text = { Text("Remove from list") },
                                    leadingIcon = { Icon(Icons.Default.DeleteOutline, null) }, onClick = { menu = false; onRemove() })
                            }
                        }
                    }
                    Text(source, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = stateColor.copy(alpha = 0.14f)) {
                            Text(state, Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall, color = stateColor, maxLines = 1)
                        }
                        if (format.isNotBlank()) Text(format, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (active || progress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (progress == null && active) LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp), color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    else LinearProgressIndicator(
                        progress = { ((progress ?: 0) / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp), color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(details, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (active && progress != null) Text("${progress.coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (!eta.isNullOrBlank()) Text("About $eta remaining", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else Text(details, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!failure.isNullOrBlank()) Text(failure, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            if (selectionMode || active || canRetry || canOpen) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (selectionMode) Text(if (selected) "Selected" else "Tap to select", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (active && canPause) IconButton(onClick = onPauseResume, modifier = Modifier.size(40.dp)) {
                        Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            if (paused) "Resume download" else "Pause download")
                    }
                    if (active) IconButton(onClick = onStop, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Stop, "Cancel download", tint = MaterialTheme.colorScheme.error)
                    }
                    if (canRetry) TextButton(onClick = onRetry) { Text("Retry") }
                    if (canOpen) IconButton(onClick = onOpen, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.PlayArrow, "Preview video", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

private fun shareBrowserDownload(context: android.content.Context, uriString: String?) {
    val uri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return
    val share = Intent(Intent.ACTION_SEND).apply {
        type = context.contentResolver.getType(uri) ?: "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(share, "Share download")) }
        .onFailure { Toast.makeText(context, "Could not share this file.", Toast.LENGTH_SHORT).show() }
}

private object BrowserDownloadThumbnailCache {
    val bitmaps = object : android.util.LruCache<String, Bitmap>(4 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
}

@Composable
private fun DownloadFileThumbnail(uriString: String?, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uriString) {
        bitmap = withContext(Dispatchers.IO) {
            val key = uriString ?: return@withContext null
            BrowserDownloadThumbnailCache.bitmaps.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }
            val uri = runCatching { Uri.parse(key) }.getOrNull() ?: return@withContext null
            runCatching {
                if (uri.scheme == "https" || uri.scheme == "http") {
                    val connection = java.net.URL(uri.toString()).openConnection() as? java.net.HttpURLConnection
                        ?: return@runCatching null
                    try {
                        connection.connectTimeout = 3500
                        connection.readTimeout = 5000
                        connection.instanceFollowRedirects = true
                        connection.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*;q=0.5")
                        if (connection.responseCode !in 200..299 || !connection.contentType.orEmpty().startsWith("image/")) return@runCatching null
                        val output = java.io.ByteArrayOutputStream()
                        connection.inputStream.use { input ->
                            val buffer = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > 3 * 1024 * 1024) return@runCatching null
                                output.write(buffer, 0, read)
                            }
                        }
                        val bytes = output.toByteArray()
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                        var sample = 1
                        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 384) sample *= 2
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                            BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 })
                    } finally { connection.disconnect() }
                } else if (context.contentResolver.getType(uri)?.startsWith("image/") == true) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 256) sample *= 2
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
                        BitmapFactory.decodeStream(input, null, options)
                    }
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        if (android.os.Build.VERSION.SDK_INT >= 27) retriever.getScaledFrameAtTime(
                            0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 256, 256)
                        else retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally { retriever.release() }
                }
            }.getOrNull()?.also { BrowserDownloadThumbnailCache.bitmaps.put(key, it) }
        }
    }
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface) {
        Box(contentAlignment = Alignment.Center) {
            if (bitmap != null) Image(bitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PlayArrow, "Video thumbnail unavailable", tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun BrowserScreen(modifier: Modifier = Modifier, immersive: Boolean, onImmersiveChange: (Boolean) -> Unit, onClose: () -> Unit,
    openRequest: String? = null, onOpenRequestHandled: () -> Unit = {}) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val preferences = remember { context.getSharedPreferences("gallery_browser", android.content.Context.MODE_PRIVATE) }
    var address by remember { mutableStateOf(preferences.getString("last_url", "https://www.google.com") ?: "https://www.google.com") }
    var addressDraft by remember { mutableStateOf(address) }
    var addressFocused by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showBrowserSettings by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showFindInPage by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var desktopSite by remember { mutableStateOf(preferences.getBoolean("desktop_site", false)) }
    var javaScriptEnabled by remember { mutableStateOf(preferences.getBoolean("javascript", true)) }
    var autoDownloadLiked by remember { mutableStateOf(preferences.getBoolean("auto_like_download", false)) }
    var autoWifiOnly by remember { mutableStateOf(preferences.getBoolean("auto_wifi_only", true)) }
    var autoSkipDuplicates by remember { mutableStateOf(preferences.getBoolean("auto_skip_duplicates", true)) }
    var toolbarAtTop by remember { mutableStateOf(preferences.getBoolean("toolbar_at_top", false)) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var downloadButtonPosition by remember {
        mutableStateOf(Offset(preferences.getFloat("download_button_x", 0.90f), preferences.getFloat("download_button_y", 0.88f)))
    }
    var fullscreenVideoView by remember { mutableStateOf<View?>(null) }
    var fullscreenVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var fullscreenContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var detectedVideoCount by remember { mutableIntStateOf(0) }
    var detectedStreamCount by remember { mutableIntStateOf(0) }
    var detectedMediaUrl by remember { mutableStateOf("") }
    var detectedMediaTitle by remember { mutableStateOf("") }
    var detectedThumbnailUrl by remember { mutableStateOf("") }
    var downloadSort by remember { mutableStateOf("Newest") }
    var showDownloadSortMenu by remember { mutableStateOf(false) }
    var downloadSelectionMode by remember { mutableStateOf(false) }
    var selectedDownloadKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val mediaRequestDetected = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var downloads by remember { mutableStateOf<List<BrowserDownload>>(emptyList()) }
    var downloadTab by remember { mutableStateOf("All") }
    var downloadSearchExpanded by remember { mutableStateOf(false) }
    var downloadSearchQuery by remember { mutableStateOf("") }
    var pausedYtDlpIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val directDownloadSamples = remember { mutableStateMapOf<Long, Pair<Long, Long>>() }
    var ytDlpTarget by remember { mutableStateOf<YtDlpTarget?>(null) }
    var ytDlpExtraction by remember { mutableStateOf<YtDlpExtraction?>(null) }
    var ytDlpExtracting by remember { mutableStateOf(false) }
    var ytDlpError by remember { mutableStateOf<String?>(null) }
    var showAllYtDlpFormats by remember { mutableStateOf(false) }
    var ytDlpWorkInfos by remember { mutableStateOf<List<androidx.work.WorkInfo>>(emptyList()) }
    val tabs = remember { mutableStateListOf(GalleryBrowserTab(0, preferences.getString("last_url", "https://www.google.com") ?: "https://www.google.com")) }
    var activeTabId by remember { mutableIntStateOf(0) }
    var nextTabId by remember { mutableIntStateOf(1) }
    val activeTab = tabs.first { it.id == activeTabId }
    fun addBrowserTab() {
        if (tabs.size >= MAX_BROWSER_TABS) {
            Toast.makeText(context, "Close a tab before opening another. Limit: $MAX_BROWSER_TABS.", Toast.LENGTH_SHORT).show()
            return
        }
        val id = nextTabId++
        val tab = GalleryBrowserTab(id, "https://www.google.com")
        tabs.add(tab)
        activeTabId = id
        address = tab.url
        addressDraft = tab.url
        webView = null
        canGoBack = false
        canGoForward = false
    }
    fun closeAllBrowserTabs() {
        tabs.forEach { tab ->
            tab.webView?.let { view ->
                runCatching {
                    view.stopLoading()
                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                    view.destroy()
                }
            }
            tab.webView = null
            tab.preview?.recycle()
            tab.preview = null
        }
        tabs.clear()
        val id = nextTabId++
        tabs.add(GalleryBrowserTab(id, "https://www.google.com"))
        activeTabId = id
        address = "https://www.google.com"
        addressDraft = address
        webView = null
        canGoBack = false
        canGoForward = false
        showTabSwitcher = false
    }
    LaunchedEffect(openRequest) {
        val target = openRequest ?: return@LaunchedEffect
        if (tabs.size < MAX_BROWSER_TABS) addBrowserTab()
        tabs.first { it.id == activeTabId }.url = target
        address = target
        addressDraft = target
        webView?.loadUrl(target)
        onOpenRequestHandled()
    }
    val mobileUserAgent = remember(context) { android.webkit.WebSettings.getDefaultUserAgent(context) }
    val desktopUserAgent = remember(mobileUserAgent) {
        val chromeVersion = Regex("Chrome/[^ )]+").find(mobileUserAgent)?.value ?: "Chrome/131.0.0.0"
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $chromeVersion Safari/537.36"
    }
    fun applyBrowserMode(view: WebView, desktop: Boolean) {
        view.settings.apply {
            userAgentString = if (desktop) desktopUserAgent else mobileUserAgent
            useWideViewPort = desktop
            loadWithOverviewMode = !desktop
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            textZoom = 100
        }
    }
    fun navigate(value: String) {
        val target = value.trim().let { input ->
            if (input.startsWith("https://") || input.startsWith("http://")) input
            else if (input.contains('.') && !input.contains(' ')) "https://$input"
            else "https://www.google.com/search?q=${Uri.encode(input)}"
        }
        address = target
        addressDraft = target
        activeTab.url = target
        preferences.edit().putString("last_url", target).apply()
        webView?.loadUrl(target)
    }
    fun exportCookies(pageUrl: String): String? = runCatching {
        val host = Uri.parse(pageUrl).host?.lowercase()?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val secure = Uri.parse(pageUrl).scheme.equals("https", ignoreCase = true)
        val cookieLine = CookieManager.getInstance().getCookie(pageUrl)?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val directory = File(context.filesDir, "yt-dlp-cookies")
        if (!directory.exists() && !directory.mkdirs()) return@runCatching null
        val file = File(directory, "${java.util.UUID.randomUUID()}.txt")
        file.bufferedWriter().use { writer ->
            writer.appendLine("# Netscape HTTP Cookie File")
            cookieLine.split(';').forEach { pair ->
                val separator = pair.indexOf('=')
                if (separator <= 0) return@forEach
                val name = pair.substring(0, separator).trim()
                val value = pair.substring(separator + 1).trim()
                if (name.isNotBlank() && !name.contains('\t') && !value.contains('\t') &&
                    !value.contains('\n') && !value.contains('\r')) {
                    writer.appendLine("$host\tFALSE\t/\t${if (secure) "TRUE" else "FALSE"}\t0\t$name\t$value")
                }
            }
        }
        file.absolutePath
    }.getOrNull()
    fun dismissYtDlpDialog() {
        ytDlpTarget?.cookieFile?.let { File(it).delete() }
        ytDlpTarget = null
        ytDlpExtraction = null
        ytDlpError = null
        ytDlpExtracting = false
        showAllYtDlpFormats = false
    }
    fun inspectCurrentPageForDownload() {
        if (ytDlpTarget != null) return // dialog already open: ignore repeated presses
        val view = webView ?: return
        val pageUrl = view.url ?: address
        val page = runCatching { Uri.parse(pageUrl) }.getOrNull()
        if (page == null || page.scheme !in setOf("http", "https") || page.host.isNullOrBlank()) {
            Toast.makeText(context, "Open a web page with detected media first.", Toast.LENGTH_SHORT).show()
            return
        }
        val detected = runCatching { Uri.parse(detectedMediaUrl) }.getOrNull()
        val extractionUrl = detected?.takeIf {
            it.scheme == page.scheme && it.host?.equals(page.host, ignoreCase = true) == true
        }?.toString() ?: pageUrl
        ytDlpTarget = YtDlpTarget(java.util.UUID.randomUUID().toString(), extractionUrl, pageUrl,
            detectedMediaTitle.ifBlank { view.title?.take(160)?.ifBlank { "Video" } ?: "Video" },
            view.settings.userAgentString.orEmpty(), exportCookies(pageUrl), detectedThumbnailUrl.ifBlank { null })
    }
    fun enqueueYtDlpDownload(format: YtDlpFormat) {
        val target = ytDlpTarget ?: return
        val parsed = runCatching { Uri.parse(target.url) }.getOrNull()
        if (parsed == null || parsed.scheme !in setOf("http", "https") || parsed.host.isNullOrBlank() ||
            format.formatId.isBlank() || format.formatId.length > 256) {
            ytDlpError = "The selected video URL or format is invalid. Reopen the video and try again."
            Toast.makeText(context, ytDlpError, Toast.LENGTH_LONG).show()
            return
        }
        val extraction = ytDlpExtraction
        val input = try {
            androidx.work.Data.Builder()
                .putString(YtDlpDownloadWorker.KEY_URL, target.url)
                .putString(YtDlpDownloadWorker.KEY_FORMAT, format.formatId)
                .putString(YtDlpDownloadWorker.KEY_TITLE, extraction?.title?.take(160) ?: target.title.take(160))
                .putString(YtDlpDownloadWorker.KEY_USER_AGENT, target.userAgent.take(512))
                .putString(YtDlpDownloadWorker.KEY_REFERER, target.pageUrl.take(2048))
                .putString(YtDlpDownloadWorker.KEY_COOKIE_FILE, target.cookieFile)
                .putString(YtDlpDownloadWorker.KEY_KIND, format.kind)
                .putString(YtDlpDownloadWorker.KEY_THUMBNAIL, ytDlpExtraction?.thumbnailUrl ?: target.thumbnailUrl)
                .putString("format_label", "${format.quality} ${format.extension.uppercase()}")
                .build()
        } catch (error: IllegalArgumentException) {
            ytDlpError = error.message ?: "The download request is too large."
            Toast.makeText(context, "Could not prepare download: ${ytDlpError}", Toast.LENGTH_LONG).show()
            return
        }
        val request = try {
            androidx.work.OneTimeWorkRequestBuilder<YtDlpDownloadWorker>()
                .setInputData(input)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, java.util.concurrent.TimeUnit.SECONDS)
                .addTag(YtDlpDownloadWorker.TAG)
                .build()
        } catch (error: IllegalArgumentException) {
            ytDlpError = error.message ?: "The download request could not be created."
            Toast.makeText(context, "Could not prepare download: ${ytDlpError}", Toast.LENGTH_LONG).show()
            return
        }
        val workManager = try { androidx.work.WorkManager.getInstance(context.applicationContext) }
        catch (error: IllegalStateException) {
            ytDlpError = error.message ?: "The background download service is unavailable."
            Toast.makeText(context, "Could not start download: ${ytDlpError}", Toast.LENGTH_LONG).show()
            return
        }
        try { workManager.enqueue(request) }
        catch (error: RuntimeException) {
            AppDiagnostics.recordError(context, "Downloads", "Queueing yt-dlp transfer", "Android rejected the download request", error,
                contextDetails = "format=${format.formatId.take(80)}; kind=${format.kind}; page URL and cookies omitted.")
            ytDlpError = error.message ?: "Android refused to queue this download."
            Toast.makeText(context, "Could not start download: ${ytDlpError}", Toast.LENGTH_LONG).show()
            return
        }
        listOf(YtDlpDownloadWorker.KEY_URL, YtDlpDownloadWorker.KEY_FORMAT, YtDlpDownloadWorker.KEY_TITLE,
            YtDlpDownloadWorker.KEY_USER_AGENT, YtDlpDownloadWorker.KEY_REFERER, YtDlpDownloadWorker.KEY_COOKIE_FILE, YtDlpDownloadWorker.KEY_KIND,
            YtDlpDownloadWorker.KEY_THUMBNAIL, "format_label")
            .forEach { key -> input.getString(key)?.let { preferences.edit().putString("ytdlp_${request.id}_$key", it).apply() } }
        preferences.edit().putLong("ytdlp_${request.id}_created_at", System.currentTimeMillis()).apply()
        ytDlpTarget = null
        ytDlpExtraction = null
        ytDlpError = null
        ytDlpExtracting = false
        AppDiagnostics.recordInformation(context, "Downloads", "Queueing yt-dlp transfer", "Download added to the background queue",
            "format=${format.formatId.take(80)}; kind=${format.kind}; work_id=${request.id}")
        Toast.makeText(context, "yt-dlp download queued", Toast.LENGTH_SHORT).show()
    }
    fun enqueueBrowserMediaDownload(url: String, title: String, userAgent: String, referer: String,
        cookieFile: String?, thumbnailUrl: String? = null): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        if (parsed == null || parsed.scheme !in setOf("http", "https") || parsed.host.isNullOrBlank()) {
            cookieFile?.let { File(it).delete() }
            Toast.makeText(context, "The video link is invalid.", Toast.LENGTH_LONG).show()
            return false
        }
        val titleWithoutExtension = title.replace(Regex("\\.(mp4|m4v|mov|webm)$", RegexOption.IGNORE_CASE), "")
        val safeTitle = titleWithoutExtension.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120).ifBlank { "Video" }
        val input = try {
            androidx.work.Data.Builder()
                .putString(YtDlpDownloadWorker.KEY_URL, url)
                .putString(YtDlpDownloadWorker.KEY_FORMAT, "best")
                .putString(YtDlpDownloadWorker.KEY_TITLE, safeTitle)
                .putString(YtDlpDownloadWorker.KEY_USER_AGENT, userAgent.take(512))
                .putString(YtDlpDownloadWorker.KEY_REFERER, referer.take(2048))
                .putString(YtDlpDownloadWorker.KEY_COOKIE_FILE, cookieFile.orEmpty())
                .putString(YtDlpDownloadWorker.KEY_KIND, "Video + audio")
                .putString(YtDlpDownloadWorker.KEY_THUMBNAIL, thumbnailUrl)
                .putString("format_label", "Original quality")
                .build()
        } catch (error: IllegalArgumentException) {
            cookieFile?.let { File(it).delete() }
            Toast.makeText(context, "Could not prepare download: ${error.message}", Toast.LENGTH_LONG).show()
            return false
        }
        val workManager = runCatching { androidx.work.WorkManager.getInstance(context.applicationContext) }.getOrNull()
        if (workManager == null) {
            cookieFile?.let { File(it).delete() }
            Toast.makeText(context, "The background download service is unavailable.", Toast.LENGTH_LONG).show()
            return false
        }
        val duplicateWork = runCatching { workManager.getWorkInfosByTag(YtDlpDownloadWorker.TAG).get().any { work ->
            preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_URL}", null) == url && work.state in setOf(
                androidx.work.WorkInfo.State.ENQUEUED, androidx.work.WorkInfo.State.RUNNING,
                androidx.work.WorkInfo.State.BLOCKED, androidx.work.WorkInfo.State.SUCCEEDED)
        } }.getOrDefault(false)
        if (duplicateWork) {
            cookieFile?.let { File(it).delete() }
            Toast.makeText(context, "This video is already downloaded or queued.", Toast.LENGTH_SHORT).show()
            return true
        }
        val request = runCatching {
            androidx.work.OneTimeWorkRequestBuilder<YtDlpDownloadWorker>()
                .setInputData(input)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, java.util.concurrent.TimeUnit.SECONDS)
                .addTag(YtDlpDownloadWorker.TAG)
                .build()
        }.getOrElse { error ->
            cookieFile?.let { File(it).delete() }
            Toast.makeText(context, "Could not prepare download: ${error.message}", Toast.LENGTH_LONG).show()
            return false
        }
        return runCatching {
            workManager.enqueue(request)
            listOf(YtDlpDownloadWorker.KEY_URL, YtDlpDownloadWorker.KEY_FORMAT, YtDlpDownloadWorker.KEY_TITLE,
                YtDlpDownloadWorker.KEY_USER_AGENT, YtDlpDownloadWorker.KEY_REFERER, YtDlpDownloadWorker.KEY_COOKIE_FILE,
                YtDlpDownloadWorker.KEY_KIND, YtDlpDownloadWorker.KEY_THUMBNAIL, "format_label").forEach { key ->
                input.getString(key)?.let { preferences.edit().putString("ytdlp_${request.id}_$key", it).apply() }
            }
            preferences.edit().putLong("ytdlp_${request.id}_created_at", System.currentTimeMillis()).apply()
            AppDiagnostics.recordInformation(context, "Downloads", "Queueing browser video", "Video added to the background queue",
                "work_id=${request.id}; host=${parsed.host}; direct file transfer")
            Toast.makeText(context, "Video download queued: $safeTitle", Toast.LENGTH_SHORT).show()
            true
        }.getOrElse { error ->
            cookieFile?.let { File(it).delete() }
            AppDiagnostics.recordError(context, "Downloads", "Queueing browser video", "Android rejected the download request", error,
                contextDetails = "host=${parsed.host}; URL and cookies omitted.")
            Toast.makeText(context, "Could not start download: ${error.message}", Toast.LENGTH_LONG).show()
            false
        }
    }
    LaunchedEffect(ytDlpTarget?.id) {
        val target = ytDlpTarget ?: return@LaunchedEffect
        ytDlpExtraction = null
        ytDlpError = null
        ytDlpExtracting = true
        try {
            ytDlpExtraction = withContext(Dispatchers.IO) {
                YtDlpEngine.inspect(context.applicationContext, target.url, target.userAgent, target.cookieFile)
            }
        } catch (error: Throwable) {
            if (error !is CancellationException) ytDlpError = error.message ?: "Could not inspect this page with yt-dlp."
        } finally {
            ytDlpExtracting = false
        }
    }
    fun enqueueResolvedDownload(
        view: WebView, mediaText: String, postText: String, source: String,
        titleText: String, postId: String, mediaId: String, automatic: Boolean
    ): Boolean {
        val media = runCatching { Uri.parse(mediaText) }.getOrNull() ?: return false
        val post = runCatching { Uri.parse(postText) }.getOrNull() ?: return false
        val postHost = post.host?.lowercase().orEmpty()
        val mediaHost = media.host?.lowercase().orEmpty()
        val isX = source == "x" && postHost in setOf("x.com", "www.x.com", "twitter.com", "www.twitter.com")
        val isReddit = source == "reddit" && (postHost == "reddit.com" || postHost.endsWith(".reddit.com"))
        val mediaHostAllowed = when (source) {
            "x" -> mediaHost == "twimg.com" || mediaHost.endsWith(".twimg.com")
            "reddit" -> mediaHost == "reddit.com" || mediaHost.endsWith(".reddit.com") ||
                mediaHost == "redd.it" || mediaHost.endsWith(".redd.it") || mediaHost.endsWith(".redditmedia.com")
            else -> false
        }
        val extension = media.path?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (media.scheme != "https" || post.scheme != "https" || !mediaHostAllowed ||
            !(isX || isReddit) || extension !in setOf("mp4", "webm")) return false

        val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
        val ids = preferences.getString("download_ids", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        val duplicateKey = mediaId.ifBlank { "$postId|${media.path}" }
        val duplicate = ids.any { id ->
            val savedMediaId = preferences.getString("download_media_id_$id", "").orEmpty()
            val savedPost = preferences.getString("download_post_$id", "").orEmpty()
            val same = if (mediaId.isNotBlank()) savedMediaId == duplicateKey
                else savedPost == postText && preferences.getString("download_url_$id", null) == mediaText
            same && runCatching { manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                cursor.moveToFirst() && cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) in
                    setOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_SUCCESSFUL)
            } }.getOrDefault(false)
        }
        if (duplicate && (!automatic || preferences.getBoolean("auto_skip_duplicates", true))) {
            Toast.makeText(context, "This video is already downloaded or queued.", Toast.LENGTH_SHORT).show()
            return true
        }
        if (automatic && preferences.getBoolean("auto_wifi_only", true)) {
            val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
                Toast.makeText(context, "Auto-download skipped (Wi-Fi only).", Toast.LENGTH_SHORT).show()
                return true
            }
        }
        val safeTitle = titleText.ifBlank { media.lastPathSegment ?: "video.$extension" }
            .replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().take(72).ifBlank { "video" }
        val suffix = (postId.ifBlank { mediaId }).replace(Regex("[^A-Za-z0-9_-]"), "").takeLast(12)
        val filename = "$safeTitle${if (suffix.isBlank()) "" else "_$suffix"}"
        return enqueueBrowserMediaDownload(media.toString(), filename, view.settings.userAgentString,
            postText, exportCookies(postText), detectedThumbnailUrl)
    }
    fun leaveVideoFullscreen() {
        val view = fullscreenVideoView
        fullscreenVideoView = null
        fullscreenContainer?.removeAllViews()
        fullscreenVideoCallback?.onCustomViewHidden()
        fullscreenVideoCallback = null
        view?.visibility = View.GONE
    }
    BackHandler(enabled = fullscreenVideoView != null) { leaveVideoFullscreen() }
    BackHandler(enabled = fullscreenVideoView == null && canGoBack) { webView?.goBack() }
    val activity = context as? ComponentActivity
    SideEffect {
        activity?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            if (fullscreenVideoView != null) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else if (immersive) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.show(WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.show(WindowInsetsCompat.Type.statusBars())
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            leaveVideoFullscreen()
            tabs.forEach { tab ->
                tab.webView?.let { view ->
                    runCatching {
                        view.stopLoading()
                        (view.parent as? android.view.ViewGroup)?.removeView(view)
                        view.destroy()
                    }
                }
                tab.webView = null
                tab.preview?.recycle()
                tab.preview = null
            }
            activity?.window?.let { WindowCompat.setDecorFitsSystemWindows(it, true); WindowInsetsControllerCompat(it, it.decorView).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
        val browserToolbar: @Composable () -> Unit = {
        if (fullscreenVideoView == null) Row(Modifier.fillMaxWidth().then(if (toolbarAtTop) Modifier else Modifier.navigationBarsPadding()).padding(horizontal = 4.dp, vertical = 1.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            if (addressFocused) IconButton(onClick = { focusManager.clearFocus(); addressFocused = false; webView?.clearFocus() }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.ArrowBack, "Finish editing address")
            } else {
                IconButton(onClick = { webView?.stopLoading(); onClose() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Close, "Return to Gallery") }
                IconButton(onClick = { webView?.goBack() }, enabled = canGoBack, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.ChevronLeft, "Back") }
                IconButton(onClick = { webView?.goForward() }, enabled = canGoForward, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.ChevronRight, "Forward") }
            }
            OutlinedTextField(value = addressDraft, onValueChange = { addressDraft = it }, singleLine = true,
                modifier = Modifier.weight(1f).height(54.dp).animateContentSize().onFocusChanged { addressFocused = it.isFocused }, placeholder = { Text("Search or enter address", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(if (address.startsWith("https://")) Icons.Default.Lock else Icons.Default.Public,
                    if (address.startsWith("https://")) "Secure connection" else "Connection", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(19.dp)) },
                trailingIcon = { if (addressDraft.isNotEmpty()) IconButton(onClick = { addressDraft = "" }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Close, "Clear address", modifier = Modifier.size(18.dp)) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { navigate(addressDraft) }))
            IconButton(onClick = { if (webView?.url == null) navigate(addressDraft) else webView?.reload() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Refresh, "Reload") }
            Surface(onClick = {
                tabs.forEach { tab -> runCatching { tab.webView?.let { view ->
                    if (view.width <= 0 || view.height <= 0) return@let
                    val width = 320
                    val height = 180
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                    val canvas = android.graphics.Canvas(bmp)
                    canvas.scale(width.toFloat() / view.width, height.toFloat() / view.height)
                    view.draw(canvas)
                    tab.preview?.recycle()
                    tab.preview = bmp
                } } }
                showTabSwitcher = true
            }, modifier = Modifier.padding(horizontal = 2.dp).size(width = 34.dp, height = 28.dp),
                shape = RoundedCornerShape(7.dp), color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant)) {
                Box(contentAlignment = Alignment.Center) { Text(tabs.size.toString(), style = MaterialTheme.typography.labelMedium) }
            }
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.MoreVert, "Browser menu") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Home") }, onClick = { menu = false; navigate("https://www.google.com") })
                    DropdownMenuItem(text = { Text("New tab") }, onClick = {
                        menu = false
                        addBrowserTab()
                    })
                    DropdownMenuItem(text = { Text("Downloads") }, onClick = { menu = false; showDownloads = true })
                    DropdownMenuItem(text = { Text("Download videos from X Likes") }, onClick = {
                        menu = false
                        val view = webView ?: return@DropdownMenuItem
                        val currentHost = Uri.parse(view.url ?: address).host?.lowercase().orEmpty()
                        if (currentHost !in setOf("x.com", "www.x.com", "twitter.com", "www.twitter.com")) {
                            Toast.makeText(context, "Open X and sign in first.", Toast.LENGTH_SHORT).show()
                        } else view.evaluateJavascript(
                            "(function(){var a=document.querySelector('[data-testid=AppTabBar_Profile_Link]');return a&&a.getAttribute('href')||''})()"
                        ) { raw ->
                            val path = runCatching { org.json.JSONArray("[$raw]").optString(0) }.getOrNull().orEmpty()
                            val profileUri = runCatching { Uri.parse(if (path.startsWith("http")) path else "https://x.com/$path") }.getOrNull()
                            val username = profileUri?.pathSegments?.firstOrNull()?.takeIf { it.matches(Regex("[A-Za-z0-9_]{1,15}")) }
                            if (username == null) Toast.makeText(context, "Couldn't find your X profile. Open your profile, then retry.", Toast.LENGTH_LONG).show()
                            else view.evaluateJavascript("sessionStorage.setItem('galleryCollectXLikes','1');location.href='https://x.com/'+encodeURIComponent(${org.json.JSONObject.quote(username)})+'/likes';", null)
                        }
                    })
                    DropdownMenuItem(text = { Text(if (desktopSite) "Mobile site" else "Desktop site") }, onClick = {
                        menu = false
                        desktopSite = !desktopSite
                        preferences.edit().putBoolean("desktop_site", desktopSite).apply()
                        webView?.let { view ->
                            applyBrowserMode(view, desktopSite)
                            (view.url ?: address).takeIf { it.startsWith("http://") || it.startsWith("https://") }
                                ?.let(view::loadUrl)
                        }
                    })
                    DropdownMenuItem(text = { Text("Find in page") }, onClick = { menu = false; showFindInPage = true })
                    DropdownMenuItem(text = { Text("Browser settings") }, onClick = { menu = false; showBrowserSettings = true })
                    DropdownMenuItem(text = { Text("Enter immersive mode") }, onClick = { menu = false; onImmersiveChange(true) })
                    if (immersive) DropdownMenuItem(text = { Text("Exit immersive mode") }, onClick = { menu = false; onImmersiveChange(false) })
                }
            }
        }
        }
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        if (fullscreenVideoView == null && progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, Modifier.fillMaxWidth())
        if (fullscreenVideoView == null && detectedVideoCount + detectedStreamCount > 0) Text("$detectedVideoCount video element${if (detectedVideoCount == 1) "" else "s"} · $detectedStreamCount media request${if (detectedStreamCount == 1) "" else "s"} · streams are not verified yet",
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (toolbarAtTop) browserToolbar()
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val density = LocalDensity.current
        val downloadButtonSizePx = with(density) { 58.dp.roundToPx() }
        val maxDownloadButtonX = (constraints.maxWidth - downloadButtonSizePx).coerceAtLeast(0)
        val maxDownloadButtonY = (constraints.maxHeight - downloadButtonSizePx).coerceAtLeast(0)
        key(activeTab.id) { AndroidView(factory = { viewContext ->
            (activeTab.webView ?: WebView(viewContext).apply {
                settings.javaScriptEnabled = javaScriptEnabled
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                applyBrowserMode(this, desktopSite)
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                WebViewCompat.addWebMessageListener(this, "GalleryDownloadBridge",
                    setOf("https://x.com", "https://www.x.com", "https://twitter.com", "https://www.twitter.com",
                        "https://reddit.com", "https://www.reddit.com", "https://old.reddit.com", "https://new.reddit.com",
                        "https://m.reddit.com", "https://sh.reddit.com")) { view, message, sourceOrigin, isMainFrame, _ ->
                    val host = sourceOrigin.host?.lowercase().orEmpty()
                    if (!isMainFrame || host !in setOf("x.com", "www.x.com", "twitter.com", "www.twitter.com",
                            "reddit.com", "www.reddit.com", "old.reddit.com", "new.reddit.com", "m.reddit.com", "sh.reddit.com")) return@addWebMessageListener
                    val data = try { org.json.JSONObject(message.data ?: "") } catch (error: Exception) {
                        AppDiagnostics.recordWarning(context, "Browser", "Reading media download request", "Page sent an invalid download message",
                            error.message.orEmpty(), contextDetails = "host=$host; message body omitted.")
                        return@addWebMessageListener
                    }
                    val source = data.optString("source").ifBlank { if (host.contains("reddit")) "reddit" else "x" }
                    val automatic = data.optString("action") == "liked"
                    if (automatic && (!preferences.getBoolean("auto_like_download", false) || source != "x")) return@addWebMessageListener
                    val post = data.optString("post")
                    val media = data.optString("media")
                    if (post.isBlank() || media.isBlank()) return@addWebMessageListener
                    enqueueResolvedDownload(view, media, post, source, data.optString("title"),
                        data.optString("postId"), data.optString("mediaId"), automatic)
                }
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(view: WebView, request: android.webkit.WebResourceRequest,
                                                 failure: android.webkit.WebResourceError) {
                        if (request.isForMainFrame) AppDiagnostics.recordError(context, "Browser", "Loading webpage",
                            "WebView could not load the page", details = "error_code=${failure.errorCode}; description=${failure.description}; host=${request.url.host.orEmpty()}")
                    }
                    override fun onReceivedHttpError(view: WebView, request: android.webkit.WebResourceRequest,
                                                     response: android.webkit.WebResourceResponse) {
                        if (request.isForMainFrame && response.statusCode >= 400) AppDiagnostics.recordWarning(context, "Browser",
                            "Loading webpage", "The website returned an HTTP error", "status=${response.statusCode}; reason=${response.reasonPhrase.orEmpty()}; host=${request.url.host.orEmpty()}")
                    }
                    override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler,
                                                    failure: android.net.http.SslError) {
                        AppDiagnostics.recordError(context, "Browser", "Checking secure connection", "WebView rejected the page certificate",
                            details = "primary_error=${failure.primaryError}; host=${runCatching { Uri.parse(failure.url).host }.getOrNull().orEmpty()}")
                        handler.cancel()
                    }
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        AppDiagnostics.recordError(context, "Browser", "Rendering webpage", "WebView renderer process exited",
                            details = "did_crash=${detail.didCrash()}; priority_at_exit=${detail.rendererPriorityAtExit()}")
                        if (activeTab.webView === view) { activeTab.webView = null; webView = null }
                        view.destroy()
                        return true
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                        val action = request.url
                        if (action.scheme != "galleryapp") return false
                        if (!request.isForMainFrame || !request.hasGesture()) return true
                        if (action.host == "extract") {
                            if (ytDlpTarget != null) return true
                            val pageUrl = view.url ?: return true
                            val page = runCatching { Uri.parse(pageUrl) }.getOrNull() ?: return true
                            if (page.scheme !in setOf("http", "https") || page.host.isNullOrBlank()) return true
                            val detected = runCatching { Uri.parse(detectedMediaUrl) }.getOrNull()
                            val extractionUrl = detected?.takeIf {
                                it.scheme == page.scheme && it.host?.equals(page.host, ignoreCase = true) == true
                            }?.toString() ?: pageUrl
                            ytDlpTarget = YtDlpTarget(java.util.UUID.randomUUID().toString(), extractionUrl, pageUrl,
                                detectedMediaTitle.ifBlank { view.title?.take(160)?.ifBlank { "Video" } ?: "Video" },
                                view.settings.userAgentString.orEmpty(), exportCookies(pageUrl), detectedThumbnailUrl.ifBlank { null })
                            return true
                        }
                        if (action.host != "download") return true
                        val media = Uri.parse(action.getQueryParameter("url") ?: return true)
                        val postUrl = action.getQueryParameter("post")?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                        if (media.scheme !in setOf("http", "https") || media.path?.substringAfterLast('.')?.lowercase() !in setOf("mp4", "webm")) {
                            Toast.makeText(context, "Only direct MP4 and WebM files can be downloaded currently.", Toast.LENGTH_LONG).show()
                            return true
                        }
                        val filename = (media.lastPathSegment ?: "video.mp4").replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
                        val knownIds = preferences.getString("download_ids", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
                        val duplicate = knownIds.any { id ->
                            if (preferences.getString("download_url_$id", null) != media.toString()) false
                            else runCatching { downloadManager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                                cursor.moveToFirst() && cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) in
                                    setOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_SUCCESSFUL)
                            } }.getOrDefault(false)
                        }
                        if (duplicate) {
                            Toast.makeText(context, "This video is already downloaded or queued.", Toast.LENGTH_SHORT).show()
                            return true
                        }
                        val pageUrl = view.url ?: address

                        enqueueBrowserMediaDownload(media.toString(), filename, view.settings.userAgentString,
                            pageUrl, exportCookies(pageUrl), detectedThumbnailUrl)
                        return true
                    }
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        url?.let { activeTab.url = it; if (activeTabId == activeTab.id) {
                            address = it; addressDraft = it; detectedVideoCount = 0; detectedStreamCount = 0
                            detectedMediaUrl = ""; detectedMediaTitle = ""; detectedThumbnailUrl = ""
                            mediaRequestDetected.set(false)
                        } }
                        if (activeTabId == activeTab.id) { canGoBack = view.canGoBack(); canGoForward = view.canGoForward() }
                    }
                    override fun shouldInterceptRequest(view: WebView, request: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? {
                        val path = request.url.encodedPath.orEmpty().lowercase()
                        if (path.matches(Regex(".*\\.(mp4|webm|m3u8|mpd|m4a|mp3|aac|ogg|mov|mkv)$")) &&
                            mediaRequestDetected.compareAndSet(false, true)) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                if (activeTabId == activeTab.id) detectedStreamCount = maxOf(detectedStreamCount, 1)
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                    override fun onPageFinished(view: WebView, url: String?) {
                        url?.let { activeTab.url = it; activeTab.title = view.title ?: it; if (activeTabId == activeTab.id) { address = it; addressDraft = it }; preferences.edit().putString("last_url", it).apply() }
                        if (activeTabId == activeTab.id) { canGoBack = view.canGoBack(); canGoForward = view.canGoForward() }
                        view.evaluateJavascript(VIDEO_DETECTION_SCRIPT, null)
                    }
                }
                val browserWebView = this
                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                    val mediaUri = runCatching { Uri.parse(downloadUrl) }.getOrNull()
                    val pageUrl = url ?: activeTab.url
                    if (mediaUri == null || mediaUri.scheme !in setOf("http", "https") || mediaUri.host.isNullOrBlank()) {
                        Toast.makeText(context, "This page returned an invalid download address.", Toast.LENGTH_LONG).show()
                        return@setDownloadListener
                    }
                    val extension = mediaUri.path?.substringAfterLast('.', "")?.lowercase().orEmpty()
                    val contentType = mimeType.orEmpty().substringBefore(';').trim().lowercase()
                    val manifest = extension in setOf("m3u8", "mpd") ||
                        contentType in setOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "application/dash+xml")
                    if (manifest) {
                        ytDlpTarget = YtDlpTarget(java.util.UUID.randomUUID().toString(), downloadUrl, pageUrl,
                            browserWebView.title?.take(160)?.ifBlank { "Video" } ?: "Video",
                            userAgent.orEmpty().ifBlank { browserWebView.settings.userAgentString.orEmpty() },
                            exportCookies(pageUrl), detectedThumbnailUrl.ifBlank { null })
                        return@setDownloadListener
                    }
                    val guessedName = android.webkit.URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)
                    val guessedExtension = guessedName.substringAfterLast('.', "").lowercase()
                    val filename = guessedName.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120)
                        .ifBlank { "media.${extension.ifBlank { "mp4" }}" }
                    if (contentType.startsWith("video/") || extension in setOf("mp4", "m4v", "mov", "webm") ||
                        guessedExtension in setOf("mp4", "m4v", "mov", "webm")) {
                        enqueueBrowserMediaDownload(downloadUrl, filename,
                            userAgent.orEmpty().ifBlank { browserWebView.settings.userAgentString.orEmpty() },
                            pageUrl, exportCookies(pageUrl), detectedThumbnailUrl.ifBlank { null })
                        return@setDownloadListener
                    }
                    runCatching {
                        val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as? DownloadManager
                            ?: error("Android's download service is unavailable.")
                        val request = DownloadManager.Request(mediaUri).setTitle(filename)
                            .setDescription("From ${Uri.parse(pageUrl).host ?: "web"}")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "GalleryDownloads/$filename")
                        CookieManager.getInstance().getCookie(downloadUrl)?.let { request.addRequestHeader("Cookie", it) }
                        request.addRequestHeader("User-Agent", userAgent.orEmpty().ifBlank { browserWebView.settings.userAgentString.orEmpty() })
                        request.addRequestHeader("Referer", pageUrl)
                        manager.enqueue(request)
                    }.onSuccess { id ->
                        val ids = preferences.getString("download_ids", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toMutableSet()
                        ids.add(id)
                        preferences.edit().putString("download_ids", ids.joinToString(","))
                            .putString("download_url_$id", downloadUrl).putString("download_referrer_$id", pageUrl)
                            .putString("download_site_$id", Uri.parse(pageUrl).host.orEmpty()).putString("download_title_$id", filename)
                            .putString("download_thumbnail_$id", detectedThumbnailUrl)
                            .putString("download_format_$id", mimeType.orEmpty().substringAfter('/', "").uppercase())
                            .putLong("download_created_$id", System.currentTimeMillis())
                            .putLong("download_requested_at_$id", System.currentTimeMillis()).apply()
                        Toast.makeText(context, "Download started: $filename", Toast.LENGTH_SHORT).show()
                    }.onFailure { failure ->
                        AppDiagnostics.recordError(context, "Downloads", "Starting browser media download",
                            "Android could not queue the requested media", failure, contextDetails = "host=${mediaUri.host}; URL and cookies omitted.")
                        Toast.makeText(context, "Could not start download: ${failure.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) { if (activeTabId == activeTab.id) progress = newProgress }
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        if (fullscreenVideoView != null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        fullscreenVideoView = view
                        fullscreenVideoCallback = callback
                    }
                    override fun onHideCustomView() { leaveVideoFullscreen() }
                }
                loadUrl(activeTab.url)
            }).also { activeTab.webView = it; webView = it }
        }, modifier = Modifier.fillMaxSize(), update = { view ->
            webView = view; activeTab.webView = view
            applyBrowserMode(view, desktopSite)
            if (view.settings.javaScriptEnabled != javaScriptEnabled) view.settings.javaScriptEnabled = javaScriptEnabled
        }) }
        if (!addressFocused && detectedVideoCount + detectedStreamCount > 0) {
            FloatingActionButton(
                onClick = { inspectCurrentPageForDownload() },
                modifier = Modifier.offset {
                    IntOffset((downloadButtonPosition.x.coerceIn(0f, 1f) * maxDownloadButtonX).roundToInt(),
                        (downloadButtonPosition.y.coerceIn(0f, 1f) * maxDownloadButtonY).roundToInt())
                }.pointerInput(maxDownloadButtonX, maxDownloadButtonY) {
                    detectDragGestures(
                        onDragStart = { },
                        onDragEnd = {
                            preferences.edit().putFloat("download_button_x", downloadButtonPosition.x)
                                .putFloat("download_button_y", downloadButtonPosition.y).apply()
                        },
                        onDragCancel = {
                            preferences.edit().putFloat("download_button_x", downloadButtonPosition.x)
                                .putFloat("download_button_y", downloadButtonPosition.y).apply()
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            val x = (downloadButtonPosition.x * maxDownloadButtonX + amount.x).coerceIn(0f, maxDownloadButtonX.toFloat())
                            val y = (downloadButtonPosition.y * maxDownloadButtonY + amount.y).coerceIn(0f, maxDownloadButtonY.toFloat())
                            downloadButtonPosition = Offset(
                                if (maxDownloadButtonX > 0) x / maxDownloadButtonX else 0f,
                                if (maxDownloadButtonY > 0) y / maxDownloadButtonY else 0f)
                        }
                    )
                }.size(58.dp),
                shape = RoundedCornerShape(percent = 50),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Default.Download, contentDescription = "Download detected media", modifier = Modifier.size(26.dp)) }
        }
        if (fullscreenVideoView != null) AndroidView(
            factory = { viewContext -> FrameLayout(viewContext).also { fullscreenContainer = it } },
            modifier = Modifier.fillMaxSize(),
            update = { container ->
                fullscreenContainer = container
                val custom = fullscreenVideoView
                if (custom != null && custom.parent !== container) {
                    (custom.parent as? android.view.ViewGroup)?.removeView(custom)
                    container.removeAllViews()
                    container.addView(custom, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                    custom.visibility = View.VISIBLE
                } else if (custom == null) container.removeAllViews()
            }
        )
        }
        if (activeTab.url == "about:blank") Column(Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Gallery", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("Search or enter a website", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
            OutlinedTextField(value = addressDraft, onValueChange = { addressDraft = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search the web") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { navigate(addressDraft) }))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Google" to "https://www.google.com", "Reddit" to "https://www.reddit.com", "X" to "https://x.com").forEach { (name, url) ->
                    AssistChip(onClick = { navigate(url) }, label = { Text(name) })
                }
            }
        }
        LaunchedEffect(activeTab.id) {
            detectedVideoCount = 0
            detectedStreamCount = 0
            detectedMediaUrl = ""
            detectedMediaTitle = ""
            detectedThumbnailUrl = ""
            mediaRequestDetected.set(false)
        }
        LaunchedEffect(webView, address, javaScriptEnabled) {
            while (webView != null && javaScriptEnabled) {
                webView?.evaluateJavascript(VIDEO_DETECTION_SCRIPT) { result ->
                    runCatching { org.json.JSONObject(result ?: "{}") }.getOrNull()?.let { state ->
                        detectedVideoCount = state.optInt("videos")
                        detectedStreamCount = maxOf(detectedStreamCount, state.optInt("streams"))
                        detectedMediaUrl = state.optString("target").ifBlank { address }
                                detectedMediaTitle = state.optString("mediaTitle")
                        detectedThumbnailUrl = state.optString("thumbnail").takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
                    }
                }
                kotlinx.coroutines.delay(5000)
            }
        }

        if (addressFocused && fullscreenVideoView == null) {
            val query = addressDraft.trim()
            val matches = tabs.filter { it.url.isNotBlank() && it.url != "about:blank" &&
                (query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)) }.take(4)
            Surface(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    if (query.isNotBlank()) BrowserSuggestionRow(Icons.Default.Search, "Search for \"$query\"", "Google search") {
                        focusManager.clearFocus(); addressFocused = false; navigate(query)
                    }
                    matches.forEach { match ->
                        BrowserSuggestionRow(Icons.Default.Public, match.title.ifBlank { match.url }, match.url) {
                            focusManager.clearFocus(); addressFocused = false; navigate(match.url)
                        }
                    }
                    if (query.isBlank() && matches.isEmpty()) Text("Type an address or search. Open tabs appear here.",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!toolbarAtTop) browserToolbar()
    }
    if (showTabSwitcher) Dialog(onDismissRequest = { showTabSwitcher = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(top = 28.dp), color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tabs · ${tabs.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { addBrowserTab(); showTabSwitcher=false }) {
                        Icon(Icons.Default.Add, "New tab")
                    }
                    IconButton(onClick = { showTabSwitcher = false }) { Icon(Icons.Default.Close, "Close overview") }
                }
                SettingsSectionLabel("Toolbar position")
                AnimatedSegmentedControl(
                    options = listOf(false to "Bottom", true to "Top"),
                    selected = toolbarAtTop,
                    onSelect = {
                        toolbarAtTop = it
                        preferences.edit().putBoolean("toolbar_at_top", it).apply()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(tabs.toList(), key = { it.id }) { tab ->
                            Surface(onClick = {
                                activeTabId = tab.id; address = tab.url; addressDraft = if (tab.url == "about:blank") "" else tab.url
                                webView = tab.webView; canGoBack = tab.webView?.canGoBack() == true
                                canGoForward = tab.webView?.canGoForward() == true; progress = 0; showTabSwitcher = false
                            }, shape = RoundedCornerShape(16.dp),
                                border = if (tab.id == activeTabId) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                color = if (tab.id == activeTabId) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                Column {
                                    Box(Modifier.fillMaxWidth().height(170.dp).background(LocalGalleryPalette.current.card), contentAlignment = Alignment.Center) {
                                        tab.preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                            ?: Icon(Icons.Default.Public, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        IconButton(onClick = {
                                            tab.webView?.let { view ->
                                                runCatching {
                                                    view.stopLoading()
                                                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                                                    view.destroy()
                                                }
                                            }
                                            tab.webView = null
                                            tab.preview?.recycle()
                                            tab.preview = null
                                            tabs.remove(tab)
                                            if (tabs.isEmpty()) { val n=nextTabId++; tabs.add(GalleryBrowserTab(n,"https://www.google.com")) }
                                            if (activeTabId==tab.id) { activeTabId=tabs.first().id; address=tabs.first().url; addressDraft=tabs.first().url; webView=tabs.first().webView }
                                        }, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Close, "Close tab") }
                                    }
                                    Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                                        Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                        Text(Uri.parse(tab.url).host ?: "New tab", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                GalleryButton(onClick = { closeAllBrowserTabs() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("Close all tabs")
                }
            }
        }
    }
    if (showFindInPage) AlertDialog(onDismissRequest = { showFindInPage = false }, title = { Text("Find in page") },
        text = { OutlinedTextField(findText, { findText=it; webView?.findAllAsync(it) }, label={Text("Text")}, singleLine=true) },
        confirmButton = { TextButton(onClick={webView?.clearMatches();showFindInPage=false}) { Text("Done") } })
    if (showBrowserSettings) AlertDialog(onDismissRequest = { showBrowserSettings = false },
        title = { Text("Browser settings") },
        text = { PreferenceSwitch("JavaScript", javaScriptEnabled) {
            javaScriptEnabled = it
            preferences.edit().putBoolean("javascript", it).apply()
            webView?.settings?.javaScriptEnabled = it
        } ; Column { PreferenceSwitch("Automatically download videos when liking posts", autoDownloadLiked) {
            autoDownloadLiked = it; preferences.edit().putBoolean("auto_like_download", it).apply()
        }; PreferenceSwitch("Wi-Fi only", autoWifiOnly) { autoWifiOnly = it; preferences.edit().putBoolean("auto_wifi_only", it).apply() }
        PreferenceSwitch("Skip duplicate posts", autoSkipDuplicates) { autoSkipDuplicates = it; preferences.edit().putBoolean("auto_skip_duplicates", it).apply() } } },
        confirmButton = { TextButton(onClick = { showBrowserSettings = false }) { Text("Done") } })
    LaunchedEffect(showDownloads) {
        while (showDownloads) {
            val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
            val ids = preferences.getString("download_ids", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
            val now = System.currentTimeMillis()
            downloads = ids.mapNotNull { id -> runCatching {
                if (preferences.getBoolean("download_cancelled_$id", false)) {
                    return@runCatching BrowserDownload(id,
                        preferences.getString("download_title_$id", null) ?: "Download",
                        preferences.getString("download_site_$id", null) ?: "Browser", -1, 0, 0, 0, 0, 0,
                        null, preferences.getString("download_post_$id", null),
                        preferences.getString("download_thumbnail_$id", null),
                        preferences.getString("download_format_$id", null).orEmpty())
                }
                manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val previous = directDownloadSamples.put(id, now to soFar)
                    val speed = previous?.let { (at, bytes) ->
                        if (now > at && soFar >= bytes) ((soFar - bytes) * 1000L / (now - at)).coerceAtLeast(0L) else 0L
                    } ?: 0L
                    val reasonColumn = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                    BrowserDownload(id, preferences.getString("download_title_$id", null)
                        ?: cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),
                        preferences.getString("download_site_$id", null) ?: "Browser", status,
                        if (total > 0) (soFar * 100 / total).toInt() else 0,
                        soFar, total, speed, if (reasonColumn >= 0) cursor.getInt(reasonColumn) else 0,
                        runCatching { manager.getUriForDownloadedFile(id)?.toString() }.getOrNull(),
                        preferences.getString("download_post_$id", null),
                        preferences.getString("download_thumbnail_$id", null),
                        preferences.getString("download_format_$id", null).orEmpty())
                }
            }.getOrNull() }
            val hiddenWork = preferences.getString("hidden_ytdlp_work_ids", "").orEmpty().split(',').toSet()
            val observedWork = runCatching {
                withContext(Dispatchers.IO) {
                    androidx.work.WorkManager.getInstance(context)
                        .getWorkInfosByTag(YtDlpDownloadWorker.TAG).get().filterNot { it.id.toString() in hiddenWork }
                }
            }.getOrDefault(emptyList())
            ytDlpWorkInfos = observedWork
            val activeWorkIds = observedWork.filter { it.state == androidx.work.WorkInfo.State.RUNNING ||
                it.state == androidx.work.WorkInfo.State.ENQUEUED || it.state == androidx.work.WorkInfo.State.BLOCKED }
                .map { it.id.toString() }.toSet()
            pausedYtDlpIds = activeWorkIds.filter { id ->
                preferences.getBoolean("yt_paused_$id", false)
            }.toSet()
            kotlinx.coroutines.delay(1000)
        }
    }
    ytDlpTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { dismissYtDlpDialog() },
            title = { Text(ytDlpExtraction?.title ?: target.title.ifBlank { "Download video" }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Text(target.url, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    when {
                        ytDlpExtracting -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("  Checking formats with yt-dlp…", style = MaterialTheme.typography.bodyMedium)
                        }
                        ytDlpError != null -> Column {
                            Text(ytDlpError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            Text("This site may require a sign-in or a supported extractor.",
                                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                            TextButton(onClick = {
                                ytDlpTarget = target.copy(id = java.util.UUID.randomUUID().toString())
                            }) { Text("Try again") }
                        }
                        ytDlpExtraction?.formats.isNullOrEmpty() -> Text("No downloadable audio or video formats were returned.")
                        else -> {
                            Text("Choose a format", style = MaterialTheme.typography.titleSmall)
                            Text("Available MP4 video sizes are listed first. Tap a size to download that exact format. Other containers and audio formats are below.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                            val formats = ytDlpExtraction!!.formats
                            val mp4Formats = formats.filter { it.extension.equals("mp4", true) && it.kind != "Audio only" }
                            val mp4Options = mp4Formats.groupBy(::formatResolutionKey).values.map { sameSize ->
                                sameSize.firstOrNull { it.kind == "Video + audio" } ?: sameSize.first()
                            }.sortedWith(compareByDescending<YtDlpFormat> { formatResolutionHeight(it) ?: -1 }
                                .thenByDescending { formatResolutionDimensions(it)?.first ?: -1 })
                            val visibleMp4Ids = mp4Options.mapTo(mutableSetOf()) { it.formatId }
                            val otherFormats = formats.filterNot { it.formatId in visibleMp4Ids }
                            if (mp4Options.isEmpty()) Text("No MP4 video format is available for this video.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            mp4Options.forEach { format ->
                                val sizeLabel = format.fileSize?.let { " · ${formatBytes(it)}" }.orEmpty()
                                val qualityLabel = formatResolutionLabel(format)
                                Surface(
                                    onClick = { enqueueYtDlpDownload(format) },
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${qualityLabel} · MP4", style = MaterialTheme.typography.titleSmall)
                                            Text("${format.kind}$sizeLabel", style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Download ${qualityLabel} MP4",
                                            tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            if (otherFormats.isNotEmpty()) TextButton(onClick = { showAllYtDlpFormats = !showAllYtDlpFormats }) {
                                Text(if (showAllYtDlpFormats) "Hide other formats" else "Other formats (${otherFormats.size})")
                            }
                            if (showAllYtDlpFormats) otherFormats.forEach { format ->
                                val sizeLabel = format.fileSize?.let { " · ${formatBytes(it)}" }.orEmpty()
                                Surface(onClick = { enqueueYtDlpDownload(format) },
                                    color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${formatResolutionLabel(format)} · ${format.extension.uppercase()}", style = MaterialTheme.typography.titleSmall)
                                            Text("${format.kind}$sizeLabel", style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Download format",
                                            tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dismissYtDlpDialog() }) { Text("Close") } }
        )
    }
    if (showDownloads) {
        val query = downloadSearchQuery.trim()
        fun isDirectActive(item: BrowserDownload) = item.status in setOf(DownloadManager.STATUS_PENDING,
            DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED)
        fun isWorkActive(work: androidx.work.WorkInfo) = work.state in setOf(androidx.work.WorkInfo.State.RUNNING,
            androidx.work.WorkInfo.State.ENQUEUED, androidx.work.WorkInfo.State.BLOCKED)
        val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
        val workManager = androidx.work.WorkManager.getInstance(context)
        val visibleDownloads = downloads.filter { item ->
            (downloadTab != "Active" || isDirectActive(item)) &&
                (downloadTab != "Completed" || item.status == DownloadManager.STATUS_SUCCESSFUL) &&
                (query.isBlank() || item.title.contains(query, ignoreCase = true) || item.source.contains(query, ignoreCase = true) ||
                    item.postUrl.orEmpty().contains(query, ignoreCase = true) || item.format.contains(query, ignoreCase = true))
        }
        val visibleWorkInfos = ytDlpWorkInfos.filter { work ->
            val title = work.outputData.getString("output_title") ?: work.outputData.getString(YtDlpDownloadWorker.KEY_TITLE)
                ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_TITLE}", null).orEmpty()
            val host = Uri.parse(preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_URL}", null).orEmpty()).host.orEmpty()
            val format = preferences.getString("ytdlp_${work.id}_format_label", null).orEmpty()
            (downloadTab != "Active" || isWorkActive(work)) &&
                (downloadTab != "Completed" || work.state == androidx.work.WorkInfo.State.SUCCEEDED) &&
                (query.isBlank() || title.contains(query, ignoreCase = true) || host.contains(query, ignoreCase = true) ||
                    format.contains(query, ignoreCase = true) || preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_KIND}", null).orEmpty().contains(query, ignoreCase = true))
        }
        val sortedDownloadEntries = buildList {
            visibleDownloads.forEach { item ->
                add(BrowserDownloadListEntry("dm-${item.id}", item.title,
                    preferences.getLong("download_created_${item.id}", preferences.getLong("download_requested_at_${item.id}", item.id)),
                    item.total.takeIf { it > 0L } ?: item.bytes, direct = item))
            }
            visibleWorkInfos.forEach { work ->
                val title = work.outputData.getString("output_title") ?: work.outputData.getString(YtDlpDownloadWorker.KEY_TITLE)
                    ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_TITLE}", null).orEmpty().ifBlank { "Video" }
                val bytes = if (work.state == androidx.work.WorkInfo.State.SUCCEEDED) work.outputData.getLong("output_size", 0L)
                    else work.progress.getLong("total", 0L)
                add(BrowserDownloadListEntry("yt-${work.id}", title,
                    preferences.getLong("ytdlp_${work.id}_created_at", 0L), bytes, work = work))
            }
        }.let { entries -> when (downloadSort) {
            "Oldest" -> entries.sortedBy { it.createdAt }
            "Name" -> entries.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            "File size" -> entries.sortedByDescending { it.size }
            else -> entries.sortedByDescending { it.createdAt }
        } }
        fun removeDownloadEntry(entry: BrowserDownloadListEntry) {
            entry.direct?.let { item ->
                runCatching { downloadManager.remove(item.id) }
                val ids = preferences.getString("download_ids", "").orEmpty().split(',')
                    .filter { it.isNotBlank() && it.toLongOrNull() != item.id }
                preferences.edit().putString("download_ids", ids.joinToString(",")).apply()
                directDownloadSamples.remove(item.id)
                return
            }
            val work = entry.work ?: return
            if (isWorkActive(work)) workManager.cancelWorkById(work.id)
            else work.outputData.getString("output_uri")?.let { uri ->
                runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
            }
            val hidden = preferences.getString("hidden_ytdlp_work_ids", "").orEmpty().split(',')
                .filter { it.isNotBlank() }.toMutableSet()
            hidden.add(work.id.toString())
            preferences.edit().putString("hidden_ytdlp_work_ids", hidden.joinToString(","))
                .remove("yt_paused_${work.id}").apply()
            pausedYtDlpIds = pausedYtDlpIds - work.id.toString()
        }
        fun deleteSelectedDownloads() {
            sortedDownloadEntries.filter { it.key in selectedDownloadKeys }.forEach(::removeDownloadEntry)
            selectedDownloadKeys = emptySet()
            downloadSelectionMode = false
        }
        fun clearCompletedDownloads() {
            downloads.filter { it.status == DownloadManager.STATUS_SUCCESSFUL }.forEach { item ->
                removeDownloadEntry(BrowserDownloadListEntry("dm-${item.id}", item.title,
                    preferences.getLong("download_created_${item.id}", item.id), item.total, direct = item))
            }
            ytDlpWorkInfos.filter { it.state == androidx.work.WorkInfo.State.SUCCEEDED }.forEach { work ->
                val title = work.outputData.getString("output_title").orEmpty()
                removeDownloadEntry(BrowserDownloadListEntry("yt-${work.id}", title,
                    preferences.getLong("ytdlp_${work.id}_created_at", 0L), work.outputData.getLong("output_size", 0L), work = work))
            }
        }
        Dialog(onDismissRequest = { showDownloads = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 18.dp).widthIn(max = 560.dp).heightIn(max = 720.dp),
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Downloads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text("Manage your downloaded media", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            downloadSearchExpanded = !downloadSearchExpanded
                            if (!downloadSearchExpanded) downloadSearchQuery = ""
                        }) { Icon(Icons.Default.Search, if (downloadSearchExpanded) "Close download search" else "Search downloads") }
                        IconButton(onClick = { showBrowserSettings = true }) { Icon(Icons.Default.Tune, "Download settings") }
                        IconButton(onClick = { showDownloads = false }) { Icon(Icons.Default.Close, "Close downloads") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    if (downloadSearchExpanded) OutlinedTextField(
                        value = downloadSearchQuery, onValueChange = { downloadSearchQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), singleLine = true,
                        placeholder = { Text("Search downloads") },
                        trailingIcon = { if (downloadSearchQuery.isNotEmpty()) IconButton(onClick = { downloadSearchQuery = "" }) {
                            Icon(Icons.Default.Close, "Clear search")
                        } }, shape = RoundedCornerShape(14.dp)
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f))
                        .padding(4.dp)) {
                        listOf("All", "Active", "Completed").forEach { label ->
                            val selected = downloadTab == label
                            val tabColor by animateColorAsState(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f) else Color.Transparent)
                            Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                                .background(tabColor).clickable { downloadTab = label }, contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (downloadSelectionMode) {
                            Text("${selectedDownloadKeys.size} selected", Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = {
                                selectedDownloadKeys = if (selectedDownloadKeys.size == sortedDownloadEntries.size)
                                    emptySet() else sortedDownloadEntries.mapTo(mutableSetOf()) { it.key }
                            }) { Text(if (selectedDownloadKeys.size == sortedDownloadEntries.size) "Deselect all" else "Select all") }
                            TextButton(onClick = { deleteSelectedDownloads() }, enabled = selectedDownloadKeys.isNotEmpty()) {
                                Icon(Icons.Default.DeleteOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Delete")
                            }
                            TextButton(onClick = { downloadSelectionMode = false; selectedDownloadKeys = emptySet() }) { Text("Done") }
                        } else {
                            Text("Downloads", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Box {
                                TextButton(onClick = { showDownloadSortMenu = true }) {
                                    Text(downloadSort); Icon(Icons.Default.ExpandMore, "Sort downloads")
                                }
                                DropdownMenu(expanded = showDownloadSortMenu, onDismissRequest = { showDownloadSortMenu = false }) {
                                    listOf("Newest", "Oldest", "Name", "File size").forEach { option ->
                                        DropdownMenuItem(text = { Text(option) }, onClick = {
                                            downloadSort = option; showDownloadSortMenu = false
                                        })
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(text = { Text("Select downloads") }, leadingIcon = { Icon(Icons.Default.Checklist, null) },
                                        onClick = { showDownloadSortMenu = false; downloadSelectionMode = true })
                                    DropdownMenuItem(text = { Text("Clear completed") }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) },
                                        onClick = {
                                            showDownloadSortMenu = false
                                            clearCompletedDownloads()
                                        })
                                }
                            }
                        }
                    }
                    if (sortedDownloadEntries.isEmpty()) {
                        val emptyMessage = when {
                            query.isNotBlank() -> "No downloads match your search."
                            downloadTab == "Active" -> "No active downloads."
                            downloadTab == "Completed" -> "No completed downloads yet."
                            else -> "Your downloads will appear here."
                        }
                        Column(Modifier.fillMaxWidth().weight(1f).heightIn(min = 170.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Default.Download, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else LazyColumn(Modifier.weight(1f).heightIn(max = 610.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(sortedDownloadEntries, key = { it.key }) { entry ->
                          if (entry.direct != null) {
                            val item = entry.direct
                            val active = item.status == DownloadManager.STATUS_RUNNING || item.status == DownloadManager.STATUS_PENDING || item.status == DownloadManager.STATUS_PAUSED
                            val completed = item.status == DownloadManager.STATUS_SUCCESSFUL
                            val status = when (item.status) {
                                -1 -> "Cancelled"
                                DownloadManager.STATUS_PENDING -> "Waiting"
                                DownloadManager.STATUS_RUNNING -> "Downloading"
                                DownloadManager.STATUS_PAUSED -> "Paused"
                                DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                                DownloadManager.STATUS_FAILED -> "Failed"
                                else -> "Queued"
                            }
                            val speed = if (item.speed > 0) " · ${formatBytes(item.speed)}/s" else ""
                            val size = when {
                                item.total > 0L -> "${formatBytes(item.bytes)} / ${formatBytes(item.total)}$speed"
                                item.bytes > 0L -> formatBytes(item.bytes) + speed
                                completed -> "Saved to Movies/GalleryDownloads"
                                else -> "Waiting for data"
                            }
                            val failure = if (item.status == DownloadManager.STATUS_FAILED) when (item.reason) {
                                DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage space"
                                DownloadManager.ERROR_FILE_ERROR -> "Couldn't save this file"
                                DownloadManager.ERROR_HTTP_DATA_ERROR -> "The server returned a download error"
                                DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Unsupported server response"
                                DownloadManager.ERROR_CANNOT_RESUME -> "The download could not resume"
                                DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Storage is unavailable"
                                DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "A file with this name already exists"
                                else -> "Download failed (code ${item.reason})"
                            } else null
                            BrowserDownloadRow(
                                title = item.title, source = item.source, state = status, details = size,
                                progress = when { active && item.total > 0 -> item.progress; completed -> 100; else -> null },
                                thumbnailUri = item.thumbnailUrl ?: item.uri,
                                format = item.format.ifBlank { item.title.substringAfterLast('.', "").uppercase() },
                                eta = if (active && item.speed > 0L && item.total > item.bytes) {
                                    val seconds = ((item.total - item.bytes) / item.speed).coerceAtLeast(0L)
                                    "${seconds / 60}m ${seconds % 60}s"
                                } else null,
                                failure = failure, active = active,
                                selected = entry.key in selectedDownloadKeys, selectionMode = downloadSelectionMode,
                                onSelect = { selectedDownloadKeys = if (entry.key in selectedDownloadKeys) selectedDownloadKeys - entry.key else selectedDownloadKeys + entry.key },
                                onStartSelect = { downloadSelectionMode = true; selectedDownloadKeys = selectedDownloadKeys + entry.key },
                                canRetry = item.status == DownloadManager.STATUS_FAILED || item.status == -1,
                                canOpen = completed && item.uri != null,
                                onShare = item.uri?.takeIf { completed }?.let { uri -> ({ shareBrowserDownload(context, uri) }) },
                                onStop = {
                                    runCatching { downloadManager.remove(item.id) }
                                    preferences.edit().putBoolean("download_cancelled_${item.id}", true).apply()
                                    AppDiagnostics.recordInformation(context, "Downloads", "Direct browser transfer", "Transfer cancelled by user",
                                        "download_id=${item.id}")
                                },
                                onRetry = {
                                    val retryUri = preferences.getString("download_url_${item.id}", null)?.let(Uri::parse)
                                    if (retryUri == null) Toast.makeText(context, "The original media URL is no longer available.", Toast.LENGTH_SHORT).show()
                                    else {
                                        val retryName = (retryUri.lastPathSegment ?: item.title).replace(Regex("[^A-Za-z0-9._-]"), "_")
                                        val request = DownloadManager.Request(retryUri).setTitle(retryName)
                                            .setDescription("Gallery browser download retry")
                                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "GalleryDownloads/$retryName")
                                        CookieManager.getInstance().getCookie(retryUri.toString())?.let { request.addRequestHeader("Cookie", it) }
                                        webView?.settings?.userAgentString?.let { request.addRequestHeader("User-Agent", it) }
                                        preferences.getString("download_referrer_${item.id}", null)?.let { request.addRequestHeader("Referer", it) }
                                        runCatching { downloadManager.enqueue(request) }.onSuccess { newId ->
                                            val idSet = preferences.getString("download_ids", "").orEmpty().split(',').filter { it.isNotBlank() }.toMutableSet()
                                            idSet.add(newId.toString())
                                            val editor = preferences.edit().putString("download_ids", idSet.joinToString(","))
                                                .putString("download_url_$newId", retryUri.toString())
                                            listOf("title", "site", "post", "post_id", "media_id", "referrer", "thumbnail", "format").forEach { key ->
                                                preferences.getString("download_${key}_${item.id}", null)?.let { editor.putString("download_${key}_$newId", it) }
                                            }
                                            editor.putLong("download_created_$newId", System.currentTimeMillis())
                                                .putBoolean("download_cancelled_$newId", false).apply()
                                        }.onFailure { Toast.makeText(context, "Could not retry: ${it.message}", Toast.LENGTH_LONG).show() }
                                    }
                                },
                                onRemove = {
                                    if (active) runCatching { downloadManager.remove(item.id) }
                                    val ids = preferences.getString("download_ids", "").orEmpty().split(',').filter { it.isNotBlank() && it.toLongOrNull() != item.id }
                                    preferences.edit().putString("download_ids", ids.joinToString(","))
                                        .remove("download_cancelled_${item.id}").apply()
                                    directDownloadSamples.remove(item.id)
                                },
                                onOpen = {
                                    item.uri?.let { uri -> runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                    }.onFailure { Toast.makeText(context, "No app can open this file.", Toast.LENGTH_SHORT).show() } }
                                },
                                onOpenOriginal = item.postUrl?.let { sourceUrl -> ({
                                    webView?.loadUrl(sourceUrl); showDownloads = false
                                }) },
                                onThumbnailClick = { if (completed) item.uri?.let { uri ->
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                                } }
                            )
                          } else {
                            val work = entry.work ?: return@items
                            val state = work.state
                            val active = isWorkActive(work)
                            val paused = work.id.toString() in pausedYtDlpIds
                            val completed = state == androidx.work.WorkInfo.State.SUCCEEDED
                            val progress = work.progress.getInt("progress", 0)
                            val downloaded = work.progress.getLong("downloaded", 0L)
                            val total = work.progress.getLong("total", 0L)
                            val speed = work.progress.getDouble("speed", 0.0)
                            val speedText = when {
                                speed >= 1024.0 * 1024 -> " · %.1f MB/s".format(speed / (1024.0 * 1024))
                                speed >= 1024.0 -> " · %.0f KB/s".format(speed / 1024.0)
                                speed > 0 -> " · %.0f B/s".format(speed)
                                else -> ""
                            }
                            val waitingForNetwork = state == androidx.work.WorkInfo.State.ENQUEUED && runCatching {
                                val connectivity = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                                connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
                            }.getOrDefault(false)
                            val status = when (state) {
                                androidx.work.WorkInfo.State.ENQUEUED -> when {
                                    waitingForNetwork -> "Waiting for internet"
                                    work.runAttemptCount > 0 -> "Retrying · attempt ${work.runAttemptCount}"
                                    else -> work.progress.getString("status_text") ?: "Starting"
                                }
                                androidx.work.WorkInfo.State.BLOCKED -> "Queued"
                                androidx.work.WorkInfo.State.RUNNING -> if (paused) "Paused" else work.progress.getString("status_text") ?: "Downloading"
                                androidx.work.WorkInfo.State.SUCCEEDED -> "Completed"
                                androidx.work.WorkInfo.State.FAILED -> "Failed"
                                androidx.work.WorkInfo.State.CANCELLED -> "Cancelled"
                            }
                            val title = (if (completed) work.outputData.getString("output_title") else
                                work.outputData.getString(YtDlpDownloadWorker.KEY_TITLE) ?: work.progress.getString(YtDlpDownloadWorker.KEY_TITLE)
                                ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_TITLE}", null)).orEmpty().ifBlank { "Video" }
                            val details = if (completed) "${formatBytes(work.outputData.getLong("output_size", 0L))} · saved to Gallery"
                                else if (downloaded > 0L) "${formatBytes(downloaded)}${if (total > 0L) " / ${formatBytes(total)}" else ""}$speedText"
                                else when {
                                    waitingForNetwork -> "Connect to the internet. Gallery will retry this download automatically."
                                    state == androidx.work.WorkInfo.State.ENQUEUED && work.runAttemptCount > 0 -> "Retry scheduled after a network problem."
                                    state == androidx.work.WorkInfo.State.ENQUEUED -> "Waiting for Android to start the background transfer."
                                    state == androidx.work.WorkInfo.State.RUNNING -> work.progress.getString("status_text") ?: "Preparing download…"
                                    else -> work.progress.getString("status_text") ?: "Download is queued."
                                }
                            BrowserDownloadRow(
                                title = title, source = "yt-dlp · ${work.outputData.getString(YtDlpDownloadWorker.KEY_KIND) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_KIND}", null).orEmpty()}",
                                state = status, details = details,
                                progress = when {
                                    active && state == androidx.work.WorkInfo.State.RUNNING && total > 0L -> progress
                                    completed -> 100
                                    else -> null
                                },
                                thumbnailUri = work.outputData.getString("output_uri")
                                    ?: work.outputData.getString(YtDlpDownloadWorker.KEY_THUMBNAIL)
                                    ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_THUMBNAIL}", null),
                                format = preferences.getString("ytdlp_${work.id}_format_label", null).orEmpty(),
                                eta = if (active && speed > 0.0 && total > downloaded) {
                                    val seconds = ((total - downloaded) / speed).toLong().coerceAtLeast(0L)
                                    "${seconds / 60}m ${seconds % 60}s"
                                } else null,
                                selected = entry.key in selectedDownloadKeys, selectionMode = downloadSelectionMode,
                                onSelect = { selectedDownloadKeys = if (entry.key in selectedDownloadKeys) selectedDownloadKeys - entry.key else selectedDownloadKeys + entry.key },
                                onStartSelect = { downloadSelectionMode = true; selectedDownloadKeys = selectedDownloadKeys + entry.key },
                                onThumbnailClick = { if (completed) work.outputData.getString("output_uri")?.let { uri ->
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                                } },
                                failure = if (state == androidx.work.WorkInfo.State.FAILED) work.outputData.getString(YtDlpDownloadWorker.KEY_ERROR) ?: "Download failed." else null,
                                active = active, paused = paused, canPause = active,
                                canRetry = state == androidx.work.WorkInfo.State.FAILED || state == androidx.work.WorkInfo.State.CANCELLED,
                                canOpen = completed && !work.outputData.getString("output_uri").isNullOrBlank(),
                                onShare = work.outputData.getString("output_uri")?.takeIf { completed }
                                    ?.let { uri -> ({ shareBrowserDownload(context, uri) }) },
                                onStop = {
                                    preferences.edit().putBoolean("yt_paused_${work.id}", false).apply()
                                    pausedYtDlpIds = pausedYtDlpIds - work.id.toString()
                                    workManager.cancelWorkById(work.id)
                                },
                                onPauseResume = {
                                    val nextPaused = !paused
                                    preferences.edit().putBoolean("yt_paused_${work.id}", nextPaused).apply()
                                    pausedYtDlpIds = if (nextPaused) pausedYtDlpIds + work.id.toString()
                                        else pausedYtDlpIds - work.id.toString()
                                },
                                onRetry = {
                                    val retryInput = androidx.work.Data.Builder()
                                        .putString(YtDlpDownloadWorker.KEY_URL, work.outputData.getString(YtDlpDownloadWorker.KEY_URL) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_URL}", null))
                                        .putString(YtDlpDownloadWorker.KEY_FORMAT, work.outputData.getString(YtDlpDownloadWorker.KEY_FORMAT) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_FORMAT}", null))
                                        .putString(YtDlpDownloadWorker.KEY_TITLE, title)
                                        .putString(YtDlpDownloadWorker.KEY_USER_AGENT, work.outputData.getString(YtDlpDownloadWorker.KEY_USER_AGENT) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_USER_AGENT}", null))
                                        .putString(YtDlpDownloadWorker.KEY_REFERER, work.outputData.getString(YtDlpDownloadWorker.KEY_REFERER) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_REFERER}", null))
                                        .putString(YtDlpDownloadWorker.KEY_COOKIE_FILE, work.outputData.getString(YtDlpDownloadWorker.KEY_COOKIE_FILE) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_COOKIE_FILE}", null))
                                        .putString(YtDlpDownloadWorker.KEY_KIND, work.outputData.getString(YtDlpDownloadWorker.KEY_KIND) ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_KIND}", null))
                                        .putString(YtDlpDownloadWorker.KEY_THUMBNAIL, preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_THUMBNAIL}", null))
                                        .putString("format_label", preferences.getString("ytdlp_${work.id}_format_label", null))
                                        .build()
                                    val retry = androidx.work.OneTimeWorkRequestBuilder<YtDlpDownloadWorker>().setInputData(retryInput)
                                        .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, java.util.concurrent.TimeUnit.SECONDS)
                                        .addTag(YtDlpDownloadWorker.TAG).build()
                                    listOf(YtDlpDownloadWorker.KEY_URL, YtDlpDownloadWorker.KEY_FORMAT, YtDlpDownloadWorker.KEY_TITLE,
                                        YtDlpDownloadWorker.KEY_USER_AGENT, YtDlpDownloadWorker.KEY_REFERER, YtDlpDownloadWorker.KEY_COOKIE_FILE, YtDlpDownloadWorker.KEY_KIND,
                                        YtDlpDownloadWorker.KEY_THUMBNAIL, "format_label")
                                        .forEach { key -> retryInput.getString(key)?.let { preferences.edit().putString("ytdlp_${retry.id}_$key", it).apply() } }
                                    preferences.edit().putLong("ytdlp_${retry.id}_created_at", System.currentTimeMillis()).apply()
                                    runCatching { workManager.enqueue(retry) }.onFailure { error ->
                                        listOf(YtDlpDownloadWorker.KEY_URL, YtDlpDownloadWorker.KEY_FORMAT, YtDlpDownloadWorker.KEY_TITLE,
                                            YtDlpDownloadWorker.KEY_USER_AGENT, YtDlpDownloadWorker.KEY_REFERER, YtDlpDownloadWorker.KEY_COOKIE_FILE, YtDlpDownloadWorker.KEY_KIND,
                                            YtDlpDownloadWorker.KEY_THUMBNAIL, "format_label")
                                            .forEach { key -> preferences.edit().remove("ytdlp_${retry.id}_$key").apply() }
                                        preferences.edit().remove("ytdlp_${retry.id}_created_at").apply()
                                        Toast.makeText(context, "Could not retry download: ${error.message ?: "background service unavailable"}", Toast.LENGTH_LONG).show()
                                    }
                                },
                                onRemove = {
                                    preferences.edit().remove("yt_paused_${work.id}").apply()
                                    pausedYtDlpIds = pausedYtDlpIds - work.id.toString()
                                    if (active) workManager.cancelWorkById(work.id)
                                    (work.outputData.getString(YtDlpDownloadWorker.KEY_COOKIE_FILE)
                                        ?: preferences.getString("ytdlp_${work.id}_${YtDlpDownloadWorker.KEY_COOKIE_FILE}", null))
                                        ?.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                                    val hidden = preferences.getString("hidden_ytdlp_work_ids", "").orEmpty().split(',').filter { it.isNotBlank() }.toMutableSet()
                                    hidden.add(work.id.toString())
                                    preferences.edit().putString("hidden_ytdlp_work_ids", hidden.joinToString(",")).apply()
                                },
                                onOpen = {
                                    val uri = work.outputData.getString("output_uri")?.let(Uri::parse)
                                    if (uri != null) runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,
                                            work.outputData.getString("output_mime") ?: "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                    }.onFailure { Toast.makeText(context, "No app can open this file.", Toast.LENGTH_SHORT).show() }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
}

private val VIDEO_DETECTION_SCRIPT = """(function(){
  var xHosts=['x.com','www.x.com','twitter.com','www.twitter.com'];
  var redditHost=/^(?:[a-z0-9-]+\.)*reddit\.com$/i.test(location.hostname);
  var xHost=xHosts.indexOf(location.hostname)>=0;
  if(!window.__galleryCandidates)window.__galleryCandidates={};
  if(!window.__galleryPendingLikes)window.__galleryPendingLikes={};
  if(!window.__gallerySentLikes)window.__gallerySentLikes={};
  if(!window.__galleryLikeStatesByPost)window.__galleryLikeStatesByPost={};
  function idFromPost(post){var a=post&&post.querySelector('a[href*="/status/"],a[href*="/comments/"]');var m=a&&a.href.match(/(?:status|comments)\/(\d+)/);return m?m[1]:'';}
  function postLink(post){var a=post&&post.querySelector('a[href*="/status/"],a[href*="/comments/"]');return a?a.href.split('?')[0]:location.href;}
  function xMedia(payload,depth){
    if(!payload||depth>32)return;
    if(Array.isArray(payload)){payload.forEach(function(v){xMedia(v,depth+1);});return;}
    if(typeof payload!=='object')return;
    var legacy=payload.legacy||payload.tweet&&payload.tweet.legacy;
    var id=String(payload.rest_id||payload.tweet_id||legacy&&legacy.id_str||'');
    var media=legacy&&legacy.extended_entities&&legacy.extended_entities.media||legacy&&legacy.entities&&legacy.entities.media||[];
    if(id&&media.length){media.forEach(function(item,index){
      if(item.type!=='video'&&item.type!=='animated_gif')return;
      var variants=item.video_info&&item.video_info.variants||[];
      var best=variants.filter(function(v){return v.url&&(/video\/mp4/i.test(v.content_type||'')||/\.mp4(?:\?|$)/i.test(v.url));})
        .sort(function(a,b){return (b.bitrate||0)-(a.bitrate||0);})[0];
      if(best)window.__galleryCandidates[id]={media:best.url,postId:id,mediaId:String(item.id_str||id+'-'+index),title:(legacy.full_text||legacy.text||'').slice(0,100)};
    });}
    Object.keys(payload).forEach(function(k){var value=payload[k];if(value&&typeof value==='object')xMedia(value,depth+1);});
  }
  if(xHost&&!window.__galleryFetchWrapped&&window.fetch){
    window.__galleryFetchWrapped=true;var originalFetch=window.fetch;
    window.fetch=function(){var args=arguments;var requestUrl=typeof args[0]==='string'?args[0]:(args[0]&&args[0].url)||'';
      var promise=originalFetch.apply(this,args);if(!/graphql|timeline|tweet/i.test(requestUrl))return promise;promise.then(function(response){
      try{var type=response.headers.get('content-type')||'';if(/json/i.test(type))response.clone().json().then(function(data){xMedia(data,0);scan();}).catch(function(){});}catch(e){}
    }).catch(function(){});return promise;};
  }
  function xPostId(post){return idFromPost(post);}
  function resolveX(post){var id=xPostId(post),candidate=window.__galleryCandidates[id];if(candidate)return candidate;
    var v=post.querySelector('video');var src=v&&(v.currentSrc||v.src||(v.querySelector('source[src]')||{}).src)||'';
    return /\.mp4(?:\?|$)/i.test(src)?{media:src,postId:id,mediaId:id+'-video',title:(post.innerText||'').slice(0,100)}:null;}
  function emit(candidate,post,url,action,source){if(!candidate||!candidate.media||!window.GalleryDownloadBridge)return false;
    var key=(candidate.postId||idFromPost(post))+'|'+(candidate.mediaId||candidate.media);
    if(action==='liked'&&window.__gallerySentLikes[key])return true;
    if(action==='liked')window.__gallerySentLikes[key]=true;
    window.GalleryDownloadBridge.postMessage(JSON.stringify({action:action,source:source,post:url||postLink(post),
      media:candidate.media,postId:candidate.postId||idFromPost(post),mediaId:candidate.mediaId||'',title:candidate.title||''}));return true;}
  function redditJsonUrl(url){var u=new URL(url,location.href);u.search='';u.hash='';u.pathname=u.pathname.replace(/\/$/,'')+'.json';return u.href+'?raw_json=1';}
  function extractReddit(video,post,button){
    var link=post.querySelector('a[href*="/comments/"]');var postUrl=link?link.href.split('?')[0]:location.href;
    button.textContent='Extracting…';button.disabled=true;
    fetch(redditJsonUrl(postUrl),{credentials:'include',headers:{'Accept':'application/json'}}).then(function(r){if(!r.ok)throw Error('post unavailable');return r.json();}).then(function(json){
      var p=json&&json[0]&&json[0].data&&json[0].data.children&&json[0].data.children[0]&&json[0].data.children[0].data;
      var rv=p&&(p.secure_media&&p.secure_media.reddit_video||p.media&&p.media.reddit_video);
      var fallback=rv&&rv.fallback_url;var direct=video&& (video.currentSrc||video.src)||'';var media=fallback||(/\.mp4(?:\?|$)/i.test(direct)?direct:'');
      if(!media){button.textContent=rv&&rv.dash_url?'Reddit DASH merge not available yet':'No direct video stream';button.disabled=false;return;}
      emit({media:media,postId:String(p.id||post.getAttribute('id')||''),mediaId:String(p.id||'')+'-reddit-video',title:p.title||''},post,postUrl,'manual','reddit');
      button.textContent='Queued';button.disabled=false;
    }).catch(function(){button.textContent='Could not extract';button.disabled=false;});
  }
  function scan(){
    document.querySelectorAll('video').forEach(function(v){
      var post=xHost?v.closest('article'):v.closest('shreddit-post, .thing, article')||v.parentElement;
      var host=v.parentElement;if(!host)return;
      var root=v.__galleryDownloadControl;
      if(!root){var pos=getComputedStyle(host).position;if(pos==='static')host.style.position='relative';
        root=document.createElement('span');root.style.cssText='position:absolute;right:10px;bottom:10px;z-index:2147483647;';
        var shadow=root.attachShadow({mode:'closed'}),b=document.createElement('button');
        b.style.cssText='background:#c5caff;color:#171923;border:0;border-radius:22px;padding:9px 13px;font:600 14px sans-serif;box-shadow:0 2px 8px #0008;';
        b.onclick=function(e){e.preventDefault();e.stopPropagation();
          if(!xHost&&!redditHost){
            location.href='galleryapp://extract';
            b.textContent='Checking available formats…';b.disabled=true;setTimeout(function(){b.disabled=false;b.textContent='↓ Try format selection';},12000);return;}
          if(redditHost){extractReddit(v,post||host,b);return;}
          if(!xHost){var direct=v.currentSrc||v.src||(v.querySelector('source[src]')||{}).src||'';
            if(/\.mp4(?:\?|$)|\.webm(?:\?|$)/i.test(direct)){var genericPost=postLink(post||host);
              location.href='galleryapp://download?url='+encodeURIComponent(direct)+'&post='+encodeURIComponent(genericPost);b.textContent='Starting…';}
            else b.textContent='Unsupported stream';return;}
          var candidate=post&&resolveX(post);if(!candidate){b.textContent='Still extracting…';return;}
          emit(candidate,post,postLink(post),'manual','x');b.textContent='Queued';};
        shadow.appendChild(b);root.__galleryButton=b;host.appendChild(root);v.__galleryDownloadControl=root;
      }else if(root.parentElement!==host)host.appendChild(root);
      var button=root.__galleryButton,src=v.currentSrc||v.src||(v.querySelector('source[src]')||{}).src||'';
      if(button&&!button.disabled){button.textContent=!xHost&&!redditHost?'↓ Download with yt-dlp':(redditHost?'↓ Extract & download':(resolveX(post||host)?'↓ Download':'Extracting…'));}
      if(xHost&&post){var like=post.querySelector('[data-testid="like"],[data-testid="unlike"],[aria-label="Like"],[aria-label="Unlike"]');
        if(like){var id=xPostId(post);var liked=like.getAttribute('aria-label')==='Unlike'||like.getAttribute('data-testid')==='unlike'||like.getAttribute('aria-pressed')==='true';
          var previous=window.__galleryLikeStatesByPost[id];
          if(previous===false&&liked){var found=resolveX(post);if(found)emit(found,post,postLink(post),'liked','x');else window.__galleryPendingLikes[id]=true;}
          if(liked&&sessionStorage.getItem('galleryCollectXLikes')==='1'&&!post.__galleryCollected){var found=resolveX(post);if(found&&emit(found,post,postLink(post),'manual','x'))post.__galleryCollected=true;}
          if(id)window.__galleryLikeStatesByPost[id]=liked;
        }
      }
    });
    if(xHost)document.querySelectorAll('article').forEach(function(post){var id=xPostId(post);if(id&&window.__galleryPendingLikes[id]){var candidate=resolveX(post);if(candidate&&emit(candidate,post,postLink(post),'liked','x'))delete window.__galleryPendingLikes[id];}});
    if(xHost&&sessionStorage.getItem('galleryCollectXLikes')==='1'&&location.pathname.indexOf('/likes')<0)sessionStorage.removeItem('galleryCollectXLikes');
  }
  scan();if(!window.__galleryVideoObserver){var galleryScanTimer=0;window.__galleryVideoObserver=new MutationObserver(function(){clearTimeout(galleryScanTimer);galleryScanTimer=setTimeout(scan,300);});window.__galleryVideoObserver.observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['src','aria-label','aria-pressed','data-testid']});}
  var media=performance.getEntriesByType('resource').map(function(e){return e.name;}).filter(function(u){return /\.(mp4|webm|m3u8|mpd|m4a|mp3|aac|ogg|mov|mkv)(\?|$)/i.test(u);});
  var firstVideo=document.querySelector('video');var firstPost=firstVideo&&(xHost?firstVideo.closest('article'):firstVideo.closest('shreddit-post, .thing, article')||firstVideo.parentElement);
  var thumb=(firstVideo&&firstVideo.poster)||(document.querySelector('meta[property="og:image"]')||{}).content||(document.querySelector('meta[name="twitter:image"]')||{}).content||'';
  return {videos:document.querySelectorAll('video').length,streams:Array.from(new Set(media)).length,
    target:firstVideo?postLink(firstPost||firstVideo.parentElement):location.href,
    mediaTitle:firstPost?(firstPost.innerText||'').trim().slice(0,160):document.title,thumbnail:thumb};
})()"""

@Composable
private fun PlayerRailAction(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(onClick = onClick, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(50),
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.42f),
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White) {
            Box(contentAlignment = Alignment.Center) { icon() }
        }
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun PlayerControlAction(
    control: PlayerCustomControl,
    expectedVisibility: String,
    preferences: PlayerPreferencesEntity,
    label: String,
    icon: ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    if (preferences.controlVisibility(control) == expectedVisibility) {
        PlayerRailAction(label, selected = selected, onClick = onClick) {
            Icon(icon, contentDescription = null)
        }
    }
}

@Composable
private fun ShortsGlassLabel(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f),
        modifier = Modifier.size(46.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun ShortsGlassButton(icon: ImageVector, description: String, enabled: Boolean = true,
    tint: Color = Color.White, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f),
        modifier = Modifier.size(46.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (enabled) tint else tint.copy(alpha = 0.4f))
        }
    }
}

@Composable
@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
private fun ShortsFeed(
    sources: List<FolderSource>,
    videos: List<VideoEntry>,
    tags: List<TagEntity>,
    preferences: ShortsPreferencesEntity,
    playerPreferences: PlayerPreferencesEntity,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    onChooseProtectionFolder: () -> Unit,
    pendingQueue: List<VideoEntry>,
    onSetPendingQueue: (List<VideoEntry>) -> Unit,
    galleryPreferences: GalleryPreferencesEntity,
    onSaveGalleryPreferences: (GalleryPreferencesEntity) -> Unit,
    isActive: Boolean,
    filterRules: List<ShortsFilterRuleEntity>,
    watchedUris: Set<String>,
    playbackPositions: Map<String, Long>,
    onSavePosition: (String, Long) -> Unit,
    onMarkWatched: (VideoEntry) -> Unit,
    onResetWatched: (() -> Unit) -> Unit,
    onSavePreferences: (ShortsPreferencesEntity) -> Unit,
    onSaveRule: (ShortsFilterRuleEntity) -> Unit,
    onClearRule: (String, String) -> Unit,
    onClose: () -> Unit,
    player: ExoPlayer,
    smartProtectionGpuState: SmartProtectionGpuState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var shortsCensorFolderImageCount by remember(playerPreferences.smartProtectionCustomImageFolderUri) { mutableIntStateOf(0) }
    LaunchedEffect(playerPreferences.smartProtectionCustomImageFolderUri) {
        shortsCensorFolderImageCount = withContext(Dispatchers.IO) {
            scanCustomCensorFolderImages(context, playerPreferences.smartProtectionCustomImageFolderUri).size
        }
    }
    val shortsCensorImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val savedPath = persistCustomCensorImage(context, uri)
            if (savedPath == null) Toast.makeText(context, "Could not save this censor image.", Toast.LENGTH_LONG).show()
            else onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImagePath = savedPath,
                smartProtectionCustomImageMode = "SINGLE", smartProtectionCensorStyle = "CUSTOM_IMAGE"))
        }
    }
    val externalAudioConnected = rememberExternalAudioOutputConnected()
    LaunchedEffect(isActive) { if (!isActive) player.pause() }
    val animationScope = rememberCoroutineScope()
    var shortsDragOffset by remember { mutableFloatStateOf(0f) }
    var transitioningShort by remember { mutableStateOf(false) }
    var transitionPreviewIndex by remember { mutableIntStateOf(-1) }
    var pinnedTransitionPreview by remember { mutableStateOf(false) }
    var shortsReadyToken by remember { mutableStateOf<String?>(null) }
    var shortsViewportHeight by remember { mutableFloatStateOf(1f) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var shortsSwitchPosition by remember { mutableIntStateOf(-1) }
    val shortsSwitchSettings = remember { SwitchSourceStore.load(context) }
    val shortsSwitched = shortsSwitchPosition >= 0
    val shortsProtectionPreferences = if (shortsSwitched) playerPreferences.withSwitchProtection(shortsSwitchSettings) else playerPreferences
    LaunchedEffect(activeIndex) { shortsSwitchPosition = -1 }
    val shortsSessionStartedAt = remember { SystemClock.elapsedRealtime() }
    var shortsSessionElapsedMs by remember { mutableLongStateOf(0L) }
    var shortsSessionTimerVisible by remember { mutableStateOf(false) }
    LaunchedEffect(shortsSessionStartedAt) {
        while (isActive) {
            shortsSessionElapsedMs = (SystemClock.elapsedRealtime() - shortsSessionStartedAt).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    var shortsTextureView by remember { mutableStateOf<TextureView?>(null) }
    fun updateShortsVideoBounds(playerView: PlayerView) {
        val texture = playerView.videoSurfaceView as? TextureView
        shortsTextureView = texture
    }
    var shortsZoom by remember(activeIndex) { mutableFloatStateOf(1f) }
    var shortsPan by remember(activeIndex) { mutableStateOf(Offset.Zero) }
    var controlsVisible by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var shortsExpanded by remember { mutableStateOf(false) }
    var shortsPanelPx by remember { mutableIntStateOf(0) }
    val shortsPanelDp = with(LocalDensity.current) { shortsPanelPx.toDp() }
    var shortsRepeat by remember { mutableStateOf(false) }
    var shortsSpeedIndex by remember { mutableIntStateOf(0) }
    var shortsFill by remember { mutableStateOf(false) }
    var shortsLocked by remember { mutableStateOf(false) }
    var customImageRefreshToken by remember { mutableIntStateOf(0) }
    var showExhausted by remember { mutableStateOf(false) }
    var showVolumeWarning by remember { mutableStateOf(false) }
    var volumeWarningShown by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    KeepScreenAwakeDuringPlayback(isPlaying && isActive)
    var shortsPosition by remember { mutableLongStateOf(0L) }
    var shortsProgress by remember { mutableFloatStateOf(0f) }
    var isShortSeeking by remember { mutableStateOf(false) }
    var queueGeneration by remember { mutableIntStateOf(0) }
    var includeWatchedForSession by remember { mutableStateOf(false) }
    var sessionWatched by remember { mutableStateOf(watchedUris) }
    var settingsDraft by remember(preferences, showSettings, showQuickSettings) { mutableStateOf(preferences) }
    var ruleDraft by remember(filterRules, showSettings) { mutableStateOf(filterRules) }
    val eligibleVideos = remember(videos, tags, preferences, filterRules) {
        val folderRules = filterRules.filter { it.targetType == "FOLDER" }
        val tagRules = filterRules.filter { it.targetType == "TAG" }
        val includedFolders = folderRules.filter { it.included }.map { it.targetId }.toSet()
        val excludedFolders = folderRules.filterNot { it.included }.map { it.targetId }.toSet()
        val includedTags = tagRules.filter { it.included }.mapNotNull { it.targetId.toLongOrNull() }.toSet()
        val excludedTags = tagRules.filterNot { it.included }.mapNotNull { it.targetId.toLongOrNull() }.toSet()
        videos.asSequence()
            .filter { video -> includedFolders.isEmpty() || video.sourceUri.toString() in includedFolders }
            .filter { video -> !video.hidden }
            .filter { video -> video.sourceUri.toString() !in excludedFolders }
            .filter { video -> includedTags.isEmpty() || video.tagIds.any(includedTags::contains) }
            .filter { video -> video.tagIds.none(excludedTags::contains) }
            .filter { video ->
                val duration = video.durationMs
                if (preferences.maxDurationMs == Long.MAX_VALUE) duration == null || duration > 0
                else duration != null && duration > 0 && duration <= preferences.maxDurationMs
            }
            .filter { video -> when (preferences.orientation) {
                "HORIZONTAL" -> video.width != null && video.height != null && video.width >= video.height
                "BOTH" -> true
                else -> video.width != null && video.height != null && video.height > video.width
            } }
            .filter { video -> videoMatchesResolution(video, resolutionFilterSet(preferences.resolutionFilters)) }
            .toList()
    }
    val shortsQueue = remember(eligibleVideos, preferences.excludeWatched, preferences.shuffle, queueGeneration, includeWatchedForSession) {
        val unseen = eligibleVideos.filter { !preferences.excludeWatched || includeWatchedForSession || it.uri.toString() !in sessionWatched }
        if (preferences.shuffle) unseen.shuffled() else unseen
    }
    val activeShortUri = shortsQueue.getOrNull(activeIndex)?.uri?.toString()
    val activeShortToken = activeShortUri?.let { "$activeIndex|$it" }
    val shortsVideoReady = activeShortToken != null && shortsReadyToken == activeShortToken
    val latestQueue = rememberUpdatedState(shortsQueue)
    val latestIndex = rememberUpdatedState(activeIndex)

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            private var errorRecoveries = 0
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) latestQueue.value.getOrNull(latestIndex.value)?.let(onMarkWatched)
                else if (shortsSwitchPosition < 0) latestQueue.value.getOrNull(latestIndex.value)?.let { video ->
                    onSavePosition(video.uri.toString(), player.currentPosition.coerceAtLeast(0L))
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    when (PlaybackEndStore.load(context)) {
                        PlaybackEndAction.REPEAT -> { player.seekTo(0); player.play() }
                        PlaybackEndAction.NEXT -> if (activeIndex < latestQueue.value.lastIndex) activeIndex += 1 else {
                            player.pause()
                            controlsVisible = true
                        }
                        PlaybackEndAction.STOP -> {
                            player.pause()
                            controlsVisible = true
                        }
                    }
                }
            }
            override fun onRenderedFirstFrame() {
                val readyUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                val currentUri = latestQueue.value.getOrNull(latestIndex.value)?.uri?.toString()
                errorRecoveries = 0
                if (readyUri != null && readyUri == currentUri) {
                    shortsReadyToken = "${latestIndex.value}|$readyUri"
                    pinnedTransitionPreview = false
                    transitionPreviewIndex = -1
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                AppDiagnostics.recordError(context, "Video Player", "Playing Shorts video", "Shorts playback failed", error,
                    contextDetails = "error_code=${error.errorCodeName}; playback_state=${player.playbackState}; position_ms=${player.currentPosition.coerceAtLeast(0L)}")
                // A frame-processing failure is often a one-off surface hand-off. Re-prepare at the same position a
                // couple of times instead of leaving the Shorts player stopped on an error.
                if (error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED && errorRecoveries < 2) {
                    errorRecoveries++
                    val resume = player.currentPosition.coerceAtLeast(0L)
                    player.prepare()
                    player.seekTo(resume)
                    player.play()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            if (shortsSwitchPosition < 0) latestQueue.value.getOrNull(latestIndex.value)?.let { video ->
                onSavePosition(video.uri.toString(), player.currentPosition.coerceAtLeast(0L))
            }
            player.clearVideoSurface()
            player.removeListener(listener)
        }
    }
    LaunchedEffect(shortsQueue, activeIndex, shortsSwitchPosition) {
        if (shortsQueue.isNotEmpty()) {
            activeIndex = activeIndex.coerceIn(0, shortsQueue.lastIndex)
            val video = shortsQueue[activeIndex]
            shortsReadyToken = null
            try {
                val switchedUri = shortsSwitchSettings.sources.getOrNull(shortsSwitchPosition)?.uri
                player.setMediaItem(MediaItem.fromUri(if (shortsSwitched && switchedUri != null) switchedUri else video.uri.toString()))
                player.prepare()
            } catch (error: Exception) {
                AppDiagnostics.recordError(context, "Video Player", "Loading Shorts video", "Shorts playback initialization failed", error,
                    contextDetails = "playback_state=${player.playbackState}; position_ms=${player.currentPosition.coerceAtLeast(0L)}")
                controlsVisible = true
                isPlaying = false
                return@LaunchedEffect
            }
            player.seekTo(playbackPositions[video.uri.toString()] ?: 0L)
            val volume = mediaVolumePercent(context)
            val suppressForExternalAudio = playerPreferences.disableWarningWhenHeadphones && externalAudioConnected
            val warn = playerPreferences.volumeWarning && !suppressForExternalAudio && !volumeWarningShown && volume > 0 &&
                volume >= playerPreferences.volumeWarningThreshold
            if (warn) {
                volumeWarningShown = true
                showVolumeWarning = true
            }
            player.playWhenReady = !warn
            isPlaying = true
        }
    }
    LaunchedEffect(externalAudioConnected, activeIndex, playerPreferences.volumeWarning,
        playerPreferences.disableWarningWhenHeadphones, playerPreferences.volumeWarningThreshold) {
        val suppress = externalAudioConnected && playerPreferences.disableWarningWhenHeadphones
        if (suppress && showVolumeWarning) {
            showVolumeWarning = false
            player.play()
            isPlaying = true
        } else if (!suppress && playerPreferences.volumeWarning && !volumeWarningShown &&
            mediaVolumePercent(context) > 0 && mediaVolumePercent(context) >= playerPreferences.volumeWarningThreshold &&
            shortsQueue.getOrNull(activeIndex) != null) {
            volumeWarningShown = true
            showVolumeWarning = true
            player.pause()
            isPlaying = false
        }
    }
    LaunchedEffect(shortsQueue, eligibleVideos) {
        if (shortsQueue.isEmpty() && eligibleVideos.isNotEmpty() && preferences.excludeWatched) showExhausted = true
    }
    LaunchedEffect(player, activeIndex) {
        var lastSavedUri: String? = null
        var lastSavedPosition = 0L
        while (true) {
            shortsQueue.getOrNull(activeIndex)?.let { video ->
                val pos = player.currentPosition.coerceAtLeast(0L)
                shortsPosition = pos
                if (!isShortSeeking) {
                    val total = player.duration.takeIf { it > 0 } ?: video.durationMs ?: 0L
                    shortsProgress = if (total > 0) (pos.toFloat() / total).coerceIn(0f, 1f) else 0f
                }
                val uri = video.uri.toString()
                if (pos > 0 && shortsSwitchPosition < 0 && (uri != lastSavedUri || kotlin.math.abs(pos - lastSavedPosition) >= 5_000L)) {
                    onSavePosition(uri, pos)
                    lastSavedUri = uri
                    lastSavedPosition = pos
                }
            }
            delay(250)
        }
    }
    LaunchedEffect(controlsVisible, isPlaying, shortsExpanded) {
        if (controlsVisible && isPlaying && !shortsExpanded) {
            delay(3500)
            controlsVisible = false
        }
    }
    BackHandler { onClose() }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (shortsQueue.isNotEmpty()) {
        listOf(activeIndex - 1, activeIndex + 1).filter { it in shortsQueue.indices }.forEach { index ->
            VideoThumbnail(shortsQueue[index], Modifier.size(1.dp).alpha(0f), prefetchOnly = true)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = shortsZoom; scaleY = shortsZoom
                translationX = shortsPan.x
                translationY = shortsPan.y + shortsDragOffset
            },
                factory = { viewContext -> (android.view.LayoutInflater.from(viewContext)
                    .inflate(R.layout.player_view_texture, null, false) as PlayerView).apply {
                    useController = false
                    resizeMode = when {
                        preferences.scaling == "STRETCH" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        shortsFill -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    setPlayer(player)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    updateShortsVideoBounds(this)
                    addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateShortsVideoBounds(this) }
                    (videoSurfaceView as? TextureView)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateShortsVideoBounds(this) }
                } },
                update = {
                    it.player = player
                    it.resizeMode = when {
                        preferences.scaling == "STRETCH" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        shortsFill -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    updateShortsVideoBounds(it)
                },
                // Detach the player before the TextureView's surface is destroyed. Tearing the surface down first
                // leaves the censor GL effect with no valid EGL context (error 0x3006 in the diagnostics).
                onRelease = { view -> view.player = null }
            )
            SmartProtectionOverlay(
                gpuState = smartProtectionGpuState,
                texture = shortsTextureView,
                playbackPlayer = player,
                resizeMode = if (preferences.scaling == "STRETCH") AspectRatioFrameLayout.RESIZE_MODE_FILL else AspectRatioFrameLayout.RESIZE_MODE_FIT,
                samplingIntervalMs = shortsProtectionPreferences.smartProtectionSamplingIntervalMs,
                enabled = shortsProtectionPreferences.smartProtectionEnabled && isActive,
                confidence = shortsProtectionPreferences.applySmartProtectionTuning(),
                categoryThresholds = shortsProtectionPreferences.smartProtectionCategoryThresholds(),
                enabledCategories = shortsProtectionPreferences.smartProtectionCategories(),
                censorStyle = shortsProtectionPreferences.smartProtectionCensorStyle,
                areaMode = shortsProtectionPreferences.smartProtectionAreaMode,
                censorIntensity = shortsProtectionPreferences.activeCensorIntensity(),
                censorColor = shortsProtectionPreferences.smartProtectionCensorColor,
                reverseMode = shortsProtectionPreferences.smartProtectionReverseMode,
                borderEnabled = shortsProtectionPreferences.smartProtectionBorderEnabled,
                borderColor = shortsProtectionPreferences.smartProtectionBorderColor,
                borderWidth = shortsProtectionPreferences.smartProtectionBorderWidth,
                customImagePath = shortsProtectionPreferences.smartProtectionCustomImagePath,
                customImageScale = shortsProtectionPreferences.smartProtectionCustomImageScale,
                customImagePadding = shortsProtectionPreferences.smartProtectionCustomImagePadding,
                customImageOpacity = shortsProtectionPreferences.smartProtectionCustomImageOpacity,
                customImageMode = shortsProtectionPreferences.smartProtectionCustomImageMode,
                customImageFolderUri = shortsProtectionPreferences.smartProtectionCustomImageFolderUri,
                customImageRotation = shortsProtectionPreferences.smartProtectionCustomImageRotation,
                customImageIntervalSeconds = shortsProtectionPreferences.smartProtectionCustomImageIntervalSeconds,
                customImagePaths = shortsProtectionPreferences.smartProtectionCustomImagePaths,
                customImageFit = shortsProtectionPreferences.smartProtectionCustomImageFit,
                customImageAutoRotate = shortsProtectionPreferences.smartProtectionCustomImageAutoRotate,
                customImageRefreshToken = customImageRefreshToken,
                videoKey = shortsQueue.getOrNull(activeIndex)?.uri?.toString().orEmpty(),
                showStatus = shortsProtectionPreferences.smartProtectionPerformanceOverlay, performanceBottomPadding = shortsPanelDp + 8.dp
            )
            val dragPreviewIndex = when {
                pinnedTransitionPreview -> transitionPreviewIndex
                shortsDragOffset < 0f -> activeIndex + 1
                shortsDragOffset > 0f -> activeIndex - 1
                !shortsVideoReady -> activeIndex
                else -> -1
            }.takeIf { it in shortsQueue.indices } ?: -1
            if (dragPreviewIndex >= 0) {
                val previewTranslation = if (pinnedTransitionPreview || dragPreviewIndex == activeIndex) 0f
                    else if (shortsDragOffset < 0f) shortsViewportHeight + shortsDragOffset
                    else -shortsViewportHeight + shortsDragOffset
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = previewTranslation }
                    .background(Color.Black)) {
                    VideoThumbnail(shortsQueue[dragPreviewIndex], Modifier.fillMaxSize(),
                        if (preferences.scaling == "STRETCH") ContentScale.FillBounds else ContentScale.Fit)
                }
            }
            Box(Modifier.fillMaxSize()
                .pointerInput(shortsQueue, activeIndex) { detectTapGestures(onTap = { controlsVisible = !controlsVisible }) }
                .pointerInput(shortsQueue, activeIndex, transitioningShort, showVolumeWarning) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var hadMultiplePointers = false
                        var dragStarted = false
                        var totalMovement = Offset.Zero
                        var dragTotal = 0f
                        shortsViewportHeight = size.height.toFloat()
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount > 1) hadMultiplePointers = true
                            if (hadMultiplePointers && pressedCount > 0) {
                                val centroid = event.calculateCentroid()
                                val oldScale = shortsZoom
                                val newScale = (oldScale * event.calculateZoom()).coerceIn(1f, 5f)
                                val factor = newScale / oldScale
                                val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                                shortsPan = if (newScale <= 1.001f) Offset.Zero else constrainVideoPan(
                                    shortsPan + event.calculatePan() + (fromCenter - shortsPan) * (1f - factor),
                                    newScale, size.width.toFloat(), size.height.toFloat())
                                shortsZoom = newScale
                                event.changes.filter { it.pressed || it.previousPressed }.forEach { it.consume() }
                            } else {
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change != null) {
                                    val delta = change.position - change.previousPosition
                                    if (shortsZoom > 1.001f) {
                                        shortsPan = constrainVideoPan(shortsPan + delta, shortsZoom,
                                            size.width.toFloat(), size.height.toFloat())
                                        change.consume()
                                    } else {
                                        totalMovement += delta
                                        if (!dragStarted && totalMovement.getDistance() > viewConfiguration.touchSlop &&
                                            kotlin.math.abs(totalMovement.y) > kotlin.math.abs(totalMovement.x)) {
                                            dragStarted = true
                                            pinnedTransitionPreview = false
                                        }
                                        if (dragStarted && !transitioningShort && !showVolumeWarning && !hadMultiplePointers) {
                                            dragTotal = totalMovement.y
                                            val next = if (dragTotal < 0f) activeIndex + 1 else activeIndex - 1
                                            transitionPreviewIndex = next.takeIf { it in shortsQueue.indices } ?: -1
                                            val offset = if (next in shortsQueue.indices) dragTotal
                                                else (dragTotal * 0.16f).coerceIn(-size.height * 0.16f, size.height * 0.16f)
                                            shortsDragOffset = offset
                                            change.consume()
                                        }
                                    }
                                }
                            }
                            if (pressedCount == 0) break
                        }

                        val threshold = (shortsViewportHeight * 0.18f).coerceAtLeast(72f)
                        val next = if (dragTotal < 0f) activeIndex + 1 else activeIndex - 1
                        if (hadMultiplePointers || shortsZoom > 1.001f || showVolumeWarning || transitioningShort ||
                            !dragStarted || kotlin.math.abs(dragTotal) < threshold || next !in shortsQueue.indices) {
                            animationScope.launch {
                                Animatable(shortsDragOffset).animateTo(0f, tween(200)) { shortsDragOffset = value }
                                shortsDragOffset = 0f
                                if (!hadMultiplePointers && dragStarted && next !in shortsQueue.indices && dragTotal < -threshold) showExhausted = true
                                if (shortsVideoReady) {
                                    pinnedTransitionPreview = false
                                    transitionPreviewIndex = -1
                                } else {
                                    pinnedTransitionPreview = true
                                    transitionPreviewIndex = activeIndex
                                }
                            }
                        } else {
                            animationScope.launch {
                                transitioningShort = true
                                transitionPreviewIndex = next
                                pinnedTransitionPreview = false
                                val outgoingOffset = if (dragTotal < 0f) -shortsViewportHeight else shortsViewportHeight
                                Animatable(shortsDragOffset).animateTo(outgoingOffset, tween(210)) { shortsDragOffset = value }
                                activeIndex = next
                                pinnedTransitionPreview = true
                                shortsDragOffset = 0f
                                transitioningShort = false
                            }
                        }
                    }
                })
            if (shortsSessionTimerVisible) Surface(
                Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
                shape = RoundedCornerShape(18.dp), color = Color.Black.copy(alpha = 0.62f)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(formatSessionTime(shortsSessionElapsedMs), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (shortsLocked) {
                Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                    ShortsGlassButton(Icons.Default.LockOpen, "Unlock controls", onClick = { shortsLocked = false })
                }
            } else if (controlsVisible || shortsExpanded) {
                val current = shortsQueue.getOrNull(activeIndex) ?: shortsQueue.first()
                val currentTags = current.tagIds.mapNotNull { id -> tags.firstOrNull { it.id == id }?.name } +
                    automaticTagLabels(current, galleryPreferences).sorted()
                val videoWidth = current.width
                val videoHeight = current.height
                val orientationLabel = when {
                    videoWidth == null || videoHeight == null -> null
                    videoHeight > videoWidth -> "Vertical"
                    videoWidth > videoHeight -> "Horizontal"
                    else -> "Square"
                }
                val resolutionLabel = if (videoWidth != null && videoHeight != null) "${minOf(videoWidth, videoHeight)}p" else null
                val queued = pendingQueue.any { it.uri == current.uri }
                val speeds = listOf(1f, 1.25f, 1.5f, 2f)
                val speedLabel = speeds[shortsSpeedIndex.coerceIn(0, speeds.lastIndex)].toString().removeSuffix(".0") + "\u00d7"

                // Top: floating glass controls only (mockup: chip and round buttons, no bar)
                Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsGlassButton(Icons.Default.ArrowBack, "Back", onClick = onClose)
                    Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                        Text("Shorts  ${activeIndex + 1} of ${shortsQueue.size}", color = Color.White,
                            style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    ShortsGlassButton(Icons.Default.Settings, "Shorts settings", onClick = { showQuickSettings = true })
                }

                // Right column. Collapsed: play, queue, expand. Expanded (mockup: 250 dp above the bottom): repeat, speed,
                // Smart Protection, timer, queue, collapse.
                Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp, bottom = shortsPanelDp + 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (shortsExpanded) {
                        ShortsGlassButton(Icons.Default.GridView, if (shortsFill) "Fill screen" else "Fit to screen",
                            tint = if (shortsFill) MaterialTheme.colorScheme.primary else Color.White) { shortsFill = !shortsFill }
                        ShortsGlassButton(Icons.Default.Lock, "Lock controls") { shortsLocked = true; shortsExpanded = false }
                        ShortsGlassButton(Icons.Default.Repeat, if (shortsRepeat) "Repeat on" else "Repeat off",
                            tint = if (shortsRepeat) MaterialTheme.colorScheme.primary else Color.White) {
                            shortsRepeat = !shortsRepeat
                            player.repeatMode = if (shortsRepeat) 1 else 0
                        }
                        ShortsGlassLabel(speedLabel) {
                            shortsSpeedIndex = (shortsSpeedIndex + 1) % speeds.size
                            player.setPlaybackSpeed(speeds[shortsSpeedIndex])
                        }
                        ShortsGlassButton(Icons.Default.Shield,
                            if (playerPreferences.smartProtectionEnabled) "Disable Smart Protection" else "Enable Smart Protection",
                            tint = if (playerPreferences.smartProtectionEnabled) MaterialTheme.colorScheme.primary else Color.White) {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionEnabled = !playerPreferences.smartProtectionEnabled))
                        }
                        ShortsGlassButton(Icons.Default.Timer,
                            if (shortsSessionTimerVisible) "Hide session timer" else "Show session timer",
                            tint = if (shortsSessionTimerVisible) MaterialTheme.colorScheme.primary else Color.White) {
                            shortsSessionTimerVisible = !shortsSessionTimerVisible
                        }
                    }
                    ShortsGlassButton(if (queued) Icons.Default.Check else Icons.Default.Add,
                        if (queued) "Remove from queue" else "Add to queue",
                        tint = if (queued) MaterialTheme.colorScheme.primary else Color.White) {
                        onSetPendingQueue(if (queued) pendingQueue.filterNot { it.uri == current.uri }
                            else (pendingQueue + current).distinctBy { it.uri.toString() })
                    }
                    ShortsGlassButton(if (shortsExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        if (shortsExpanded) "Hide player controls" else "Show player controls") {
                        shortsExpanded = !shortsExpanded
                    }
                }

                PlayerBottomPanel(
                    modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { shortsPanelPx = it.height },
                    info = {
                        if (playerPreferences.showPlayerFileName) Text(current.name, color = Color.White,
                            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (playerPreferences.showPlayerMetadata) Text(
                            listOfNotNull(orientationLabel, resolutionLabel, formatBytes(current.size)).joinToString(" \u00b7 "),
                            color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.labelMedium)
                        if (playerPreferences.showPlayerTags && currentTags.isNotEmpty()) Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            currentTags.forEach { tag -> PlayerInfoChip("#$tag") }
                        }
                        if (shortsExpanded) Text(formatSessionTime(shortsSessionElapsedMs), color = Color.White.copy(alpha = 0.80f),
                            style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    },
                    showProgress = playerPreferences.showPlayerProgress,
                    progress = shortsProgress, position = shortsPosition, duration = current.durationMs ?: 0L,
                    seeking = isShortSeeking,
                    onSeekPreview = { shortsProgress = it; isShortSeeking = true },
                    onSeekFinished = {
                        val total = player.duration.takeIf { it > 0 } ?: current.durationMs ?: 0L
                        if (total > 0) player.seekTo((shortsProgress * total).toLong())
                        isShortSeeking = false
                    },
                    isPlaying = isPlaying,
                    onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
                    onPrevious = { activeIndex = (activeIndex - 1).coerceAtLeast(0) },
                    onNext = { activeIndex = (activeIndex + 1).coerceAtMost(shortsQueue.lastIndex) },
                    onSeekBack = { player.seekTo((player.currentPosition - playerPreferences.doubleTapSeconds * 1000L).coerceAtLeast(0L)) },
                    onSeekForward = { player.seekTo((player.currentPosition + playerPreferences.doubleTapSeconds * 1000L).coerceAtMost(max(player.duration, 0L))) },
                    seekSeconds = playerPreferences.doubleTapSeconds,
                )
            if (controlsVisible) SwitchSourceButton(
                switched = shortsSwitched,
                enabled = shortsSwitchSettings.sources.isNotEmpty() || shortsSwitched,
                onTap = {
                    val count = shortsSwitchSettings.sources.size
                    if (count == 0) Toast.makeText(context, "Add switch videos in the in-app player settings.", Toast.LENGTH_SHORT).show()
                    else shortsSwitchPosition = shortsSwitchSettings.nextIndex(shortsSwitchPosition)
                },
                onLongPress = { shortsSwitchPosition = -1 },
                modifier = Modifier.align(shortsSwitchSettings.buttonAlignment()).padding(12.dp),
            )
            }
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (eligibleVideos.isEmpty()) "No videos match the Shorts filters." else "No unseen Shorts remain.", color = Color.White)
                TextButton(onClick = { showSettings = true }) { Text("Adjust filters") }
                TextButton(onClick = onClose) { Text("Back to folders") }
            }
        }
    }

    // The quick sheet edits a draft and has no Save button, so commit each change as it is made.
    if (showQuickSettings) {
        LaunchedEffect(settingsDraft) {
            if (settingsDraft != preferences) onSavePreferences(settingsDraft)
        }
    }
    if (showQuickSettings) ModalBottomSheet(
        onDismissRequest = { showQuickSettings = false },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Quick settings", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = {
                    settingsDraft = settingsDraft.copy(maxDurationMs = 60000L, orientation = "VERTICAL",
                        excludeWatched = true, shuffle = false, resolutionFilters = "")
                }) { Text("Reset") }
            }
            Text("Duration", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedSegmentedControl(
                options = listOf(15000L to "15 sec", 30000L to "30 sec", 60000L to "1 min", Long.MAX_VALUE to "Any"),
                selected = settingsDraft.maxDurationMs,
                onSelect = { settingsDraft = settingsDraft.copy(maxDurationMs = it) },
            )
            Text("Orientation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedSegmentedControl(
                options = listOf("VERTICAL" to "Vertical", "HORIZONTAL" to "Horizontal", "BOTH" to "Both"),
                selected = settingsDraft.orientation,
                onSelect = { settingsDraft = settingsDraft.copy(orientation = it) },
            )
            Text("Resolution", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ResolutionFilter.HD to "720p+", ResolutionFilter.FULL_HD to "1080p+", ResolutionFilter.UHD to "2160p+").forEach { (filter, label) ->
                    val active = filter in resolutionFilterSet(settingsDraft.resolutionFilters)
                    FilterChip(selected = active, onClick = {
                        val next = resolutionFilterSet(settingsDraft.resolutionFilters).let { current ->
                            if (active) current - filter else current + filter
                        }
                        settingsDraft = settingsDraft.copy(resolutionFilters = next.joinToString("|") { it.name })
                    }, label = { Text(label) })
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Shuffle", style = MaterialTheme.typography.bodyLarge)
                            Text("Play the queue in random order", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settingsDraft.shuffle, onCheckedChange = { settingsDraft = settingsDraft.copy(shuffle = it) })
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Exclude watched", style = MaterialTheme.typography.bodyLarge)
                            Text("Hide videos you have already seen", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settingsDraft.excludeWatched, onCheckedChange = { settingsDraft = settingsDraft.copy(excludeWatched = it) })
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f))
                    Surface(onClick = { showQuickSettings = false; showSettings = true }, modifier = Modifier.fillMaxWidth(),
                        color = Color.Transparent) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Folders and tags", style = MaterialTheme.typography.bodyLarge)
                                Text("Advanced Shorts filters", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("Shorts settings") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                Text("Smart Protection", style = MaterialTheme.typography.titleSmall)
                PreferenceSwitch("Protect video frames", playerPreferences.smartProtectionEnabled) {
                    onSavePlayerPreferences(playerPreferences.copy(smartProtectionEnabled = it))
                }
                Text("Exposed (naked)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                PuryFiCategories.EXPOSED.forEach { category ->
                    PreferenceSwitch(category.title, category.label in playerPreferences.puryFiLabels()) { enabled ->
                        onSavePlayerPreferences(playerPreferences.withPuryFiLabel(category.label, enabled))
                    }
                }
                Text("Covered", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                PuryFiCategories.COVERED.forEach { category ->
                    PreferenceSwitch(category.title, category.label in playerPreferences.puryFiLabels()) { enabled ->
                        onSavePlayerPreferences(playerPreferences.withPuryFiLabel(category.label, enabled))
                    }
                }
                PreferenceSwitch("Face", playerPreferences.protectFace) {
                    onSavePlayerPreferences(playerPreferences.copy(protectFace = it))
                }
                Text("Censor style", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("SOLID" to "Solid", "BLUR" to "Blur", "PIXELATE" to "Pixelate", "CUSTOM_IMAGE" to "Image").forEach { (style, label) ->
                        FilterChip(selected = playerPreferences.smartProtectionCensorStyle == style, onClick = {
                            if (style == "CUSTOM_IMAGE" && playerPreferences.smartProtectionCustomImagePath.isBlank() &&
                                playerPreferences.smartProtectionCustomImageFolderUri.isBlank())
                                shortsCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                            else onSavePlayerPreferences(playerPreferences.copy(smartProtectionCensorStyle = style))
                        }, label = { Text(label) })
                    }
                }
                Text("Censor strength · ${playerPreferences.activeCensorIntensity()}%", style = MaterialTheme.typography.bodySmall)
                GallerySlider(value = playerPreferences.activeCensorIntensity().toFloat(), onValueChange = {
                    onSavePlayerPreferences(playerPreferences.withActiveCensorIntensity(it.roundToInt()))
                }, valueRange = 1f..200f)
                if (playerPreferences.smartProtectionCensorStyle == "CUSTOM_IMAGE") {
                    Text("Custom censor image", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SINGLE" to "Single image", "FOLDER" to "Image folder").forEach { (mode, label) ->
                            FilterChip(selected = playerPreferences.smartProtectionCustomImageMode == mode, onClick = {
                                if (mode == "FOLDER" && playerPreferences.smartProtectionCustomImageFolderUri.isBlank()) onChooseProtectionFolder()
                                else if (mode == "SINGLE" && playerPreferences.smartProtectionCustomImagePath.isBlank())
                                    shortsCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
                                else onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageMode = mode))
                            }, label = { Text(label) })
                        }
                    }
                    if (playerPreferences.smartProtectionCustomImageMode == "FOLDER") {
                        Text("${runCatching { DocumentFile.fromTreeUri(context, Uri.parse(playerPreferences.smartProtectionCustomImageFolderUri))?.name }.getOrNull() ?: "No folder selected"} · $shortsCensorFolderImageCount images",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = onChooseProtectionFolder) { Text("Choose / change folder") }
                            TextButton(onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageFolderUri = "",
                                smartProtectionCustomImageMode = "SINGLE", smartProtectionCensorStyle =
                                    if (playerPreferences.smartProtectionCustomImagePath.isBlank()) "SOLID" else "CUSTOM_IMAGE")) }) { Text("Remove") }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("EVERY_5_SECONDS" to "5s", "EVERY_10_SECONDS" to "10s", "EVERY_30_SECONDS" to "30s", "EVERY_MINUTE" to "1m",
                                "EVERY_VIDEO" to "Video", "EVERY_SESSION" to "Session", "MANUAL" to "Manual", "CUSTOM_INTERVAL" to "Custom").forEach { (mode, label) ->
                                FilterChip(selected = playerPreferences.smartProtectionCustomImageRotation == mode,
                                    onClick = { onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageRotation = mode)) },
                                    label = { Text(label) })
                            }
                        }
                        if (playerPreferences.smartProtectionCustomImageRotation == "CUSTOM_INTERVAL") {
                            Text("Custom interval · ${playerPreferences.smartProtectionCustomImageIntervalSeconds}s", style = MaterialTheme.typography.bodySmall)
                            GallerySlider(value = playerPreferences.smartProtectionCustomImageIntervalSeconds.toFloat(), onValueChange = {
                                onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageIntervalSeconds = it.roundToInt().coerceIn(5, 3600)))
                            }, valueRange = 5f..3600f)
                        }
                        Text("Image opacity · ${playerPreferences.smartProtectionCustomImageOpacity}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = playerPreferences.smartProtectionCustomImageOpacity.toFloat(), onValueChange = {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageOpacity = it.roundToInt().coerceIn(0, 100)))
                        }, valueRange = 0f..100f)
                        TextButton(onClick = { customImageRefreshToken++ }, enabled = shortsCensorFolderImageCount > 1) {
                            Text("Choose another image now")
                        }
                    } else {
                        TextButton(onClick = { shortsCensorImagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp")) }) {
                            Text(if (playerPreferences.smartProtectionCustomImagePath.isBlank()) "Choose image" else "Replace image")
                        }
                        Text("Image opacity · ${playerPreferences.smartProtectionCustomImageOpacity}%", style = MaterialTheme.typography.bodySmall)
                        GallerySlider(value = playerPreferences.smartProtectionCustomImageOpacity.toFloat(), onValueChange = {
                            onSavePlayerPreferences(playerPreferences.copy(smartProtectionCustomImageOpacity = it.roundToInt().coerceIn(0, 100)))
                        }, valueRange = 0f..100f)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Maximum duration", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(15000L to "15 sec", 30000L to "30 sec", 60000L to "1 min", Long.MAX_VALUE to "Any").forEach { (limit, label) ->
                        FilterChip(selected = settingsDraft.maxDurationMs == limit,
                            onClick = { settingsDraft = settingsDraft.copy(maxDurationMs = limit) }, label = { Text(label) })
                    }
                }
                Text("Orientation", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("VERTICAL" to "Vertical", "HORIZONTAL" to "Horizontal", "BOTH" to "Both").forEach { (value, label) ->
                        FilterChip(selected = settingsDraft.orientation == value,
                            onClick = { settingsDraft = settingsDraft.copy(orientation = value) }, label = { Text(label) })
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Resolution", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    val activeResolutionFilters = resolutionFilterSet(settingsDraft.resolutionFilters)
                    Text(if (activeResolutionFilters.isEmpty()) "Any" else "${activeResolutionFilters.size} selected",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    if (activeResolutionFilters.isNotEmpty()) TextButton(onClick = { settingsDraft = settingsDraft.copy(resolutionFilters = "") }) {
                        Text("Clear")
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ResolutionFilter.HD to "HD 720p+", ResolutionFilter.FULL_HD to "Full HD 1080p+",
                        ResolutionFilter.UHD to "UHD 2160p+").forEach { (filter, label) ->
                        val active = filter in resolutionFilterSet(settingsDraft.resolutionFilters)
                        FilterChip(selected = active, onClick = {
                            val next = resolutionFilterSet(settingsDraft.resolutionFilters).let { current ->
                                if (active) current - filter else current + filter
                            }
                            settingsDraft = settingsDraft.copy(resolutionFilters = next.joinToString("|") { it.name })
                        }, label = { Text(label) })
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Exclude watched on new sessions", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settingsDraft.excludeWatched,
                        onCheckedChange = { settingsDraft = settingsDraft.copy(excludeWatched = it) })
                }
                Text("Playback order", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Shuffle Shorts")
                        Text("Randomize the order for this session", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settingsDraft.shuffle, onCheckedChange = { settingsDraft = settingsDraft.copy(shuffle = it) })
                }
                Text("Video scaling", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = settingsDraft.scaling == "FIT", onClick = { settingsDraft = settingsDraft.copy(scaling = "FIT") },
                        label = { Text("Fit · no crop") })
                    FilterChip(selected = settingsDraft.scaling == "STRETCH", onClick = { settingsDraft = settingsDraft.copy(scaling = "STRETCH") },
                        label = { Text("Stretch") })
                }
                Text("Folder filters", style = MaterialTheme.typography.titleSmall)
                Text("Tap a state to cycle: All → Include → Exclude. Includes narrow results; excludes remove matches.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                sources.map { it.uri.toString() to it.name }.forEach { (id, name) ->
                    ShortsRuleToggle(name, "FOLDER", id, ruleDraft, onRuleDraftChange = { next ->
                        ruleDraft = replaceShortsRule(ruleDraft, next, "FOLDER", id)
                    })
                }
                Text("Tag filters", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                tags.forEach { tag ->
                    val id = tag.id.toString()
                    ShortsRuleToggle(tag.name, "TAG", id, ruleDraft, onRuleDraftChange = { next ->
                        ruleDraft = replaceShortsRule(ruleDraft, next, "TAG", id)
                    })
                }
                TextButton(onClick = {
                    onResetWatched {
                        sessionWatched = emptySet()
                        includeWatchedForSession = true
                        queueGeneration++
                        activeIndex = 0
                        showExhausted = false
                    }
                }) { Text("Reset watched videos to unseen") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSavePreferences(settingsDraft)
                ruleDraft.forEach(onSaveRule)
                filterRules.filter { old -> ruleDraft.none { it.targetType == old.targetType && it.targetId == old.targetId } }
                    .forEach { onClearRule(it.targetType, it.targetId) }
                showSettings = false
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } }
    )

    if (showVolumeWarning) AlertDialog(
        onDismissRequest = { showVolumeWarning = false },
        title = { Text("Media volume is high") },
        text = { Text("Your media volume is ${mediaVolumePercent(context)}%, at or above your ${playerPreferences.volumeWarningThreshold}% warning level. Playback is paused until you choose to continue.") },
        confirmButton = { TextButton(onClick = { showVolumeWarning = false; player.play() }) { Text("Play anyway") } },
        dismissButton = { TextButton(onClick = { showVolumeWarning = false }) { Text("Keep paused") } }
    )

    if (showExhausted) AlertDialog(
        onDismissRequest = { showExhausted = false },
        title = { Text("No unseen Shorts remain") },
        text = { Text("Reset watched videos to unseen and start again, or stop browsing Shorts.") },
        confirmButton = {
            TextButton(onClick = {
                onResetWatched {
                    sessionWatched = emptySet()
                    includeWatchedForSession = true
                    queueGeneration++
                    activeIndex = 0
                    showExhausted = false
                }
            }) { Text("Reset and continue") }
        },
        dismissButton = { TextButton(onClick = { showExhausted = false; onClose() }) { Text("Stop") } }
    )
}

@Composable
private fun ShortsRuleToggle(
    label: String,
    type: String,
    id: String,
    rules: List<ShortsFilterRuleEntity>,
    onRuleDraftChange: (ShortsFilterRuleEntity?) -> Unit
) {
    val rule = rules.firstOrNull { it.targetType == type && it.targetId == id }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val mode = when { rule == null -> "All"; rule.included -> "Include"; else -> "Exclude" }
        Surface(onClick = {
            val next = when {
                rule == null -> ShortsFilterRuleEntity(type, id, true)
                rule.included -> ShortsFilterRuleEntity(type, id, false)
                else -> null
            }
            onRuleDraftChange(next)
        }, shape = RoundedCornerShape(50), color = when (mode) {
            "Include" -> MaterialTheme.colorScheme.primaryContainer
            "Exclude" -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        }, contentColor = when (mode) {
            "Include" -> MaterialTheme.colorScheme.onPrimaryContainer
            "Exclude" -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }) {
            Text("$mode  ▾", Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun replaceShortsRule(
    rules: List<ShortsFilterRuleEntity>,
    next: ShortsFilterRuleEntity?,
    type: String,
    id: String
): List<ShortsFilterRuleEntity> = rules.filterNot { it.targetType == type && it.targetId == id } + listOfNotNull(next)

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

private fun formatCombinedDuration(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000L
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${remainder}s"
        else -> "${remainder}s"
    }
}

private fun formatSessionTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) "%02d:%02d:%02d".format(hours, minutes, remainder)
    else "%02d:%02d".format(minutes, remainder)
}

private fun formatVideoStats(videos: List<VideoEntry>, countLabel: String = "videos"): String {
    val duration = videos.sumOf { it.durationMs?.coerceAtLeast(0L) ?: 0L }
    val unknownCount = videos.count { it.durationMs == null }
    val unknownSuffix = if (unknownCount == 0) "" else " · $unknownCount duration${if (unknownCount == 1) "" else "s"} unavailable"
    return "${videos.size} $countLabel · ${formatCombinedDuration(duration)}$unknownSuffix"
}
