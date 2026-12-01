package com.videotagger.app

import android.content.Intent
import android.media.AudioManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Bundle
import android.provider.Settings
import android.provider.DocumentsContract
import android.util.LruCache
import java.security.MessageDigest
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.room.withTransaction
import com.videotagger.app.data.FolderSourceEntity
import com.videotagger.app.data.FolderPlaybackSettingsEntity
import com.videotagger.app.data.GalleryDatabase
import com.videotagger.app.data.PlaybackPositionEntity
import com.videotagger.app.data.PlayerPreferencesEntity
import com.videotagger.app.data.ShortsFilterRuleEntity
import com.videotagger.app.data.ShortsPreferencesEntity
import com.videotagger.app.data.ShortsWatchedEntity
import com.videotagger.app.data.TagEntity
import com.videotagger.app.data.VideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlin.coroutines.coroutineContext
import kotlin.math.max

private data class FolderSource(val uri: Uri, val name: String)
private data class SubfolderOption(val uri: Uri, val name: String, val depth: Int, val included: Boolean)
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
    val contentHash: String? = null
)

private data class VideoMetadata(
    val durationMs: Long?, val width: Int?, val height: Int?, val hasAudio: Boolean?,
    val aspectRatio: Float?, val automaticTags: Set<String>
)
private data class DuplicateGroup(val size: Long, val videos: List<VideoEntry>)
private enum class LibraryTab { FOLDERS, SHORTS, TAGS }
private enum class OrientationFilter { ANY, PORTRAIT, LANDSCAPE, SQUARE }
private enum class AudioFilter { ANY, WITH_AUDIO, WITHOUT_AUDIO }
private enum class ResolutionFilter(val minHeight: Int) { ANY(0), HD(720), FULL_HD(1080), UHD(2160) }
private enum class AspectFilter { ANY, WIDE, STANDARD, TALL }

private enum class LibrarySort(val label: String) {
    NAME_ASC("Name · A to Z"), NAME_DESC("Name · Z to A"),
    NEWEST("Date · Newest first"), OLDEST("Date · Oldest first"),
    LARGEST("Size · Largest first"), SMALLEST("Size · Smallest first"),
    DURATION("Duration · Longest first"), RESOLUTION("Resolution · Highest first")
}

private enum class LibraryLayout { LIST, GRID }

private object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
}

class MainActivity : ComponentActivity() {
    private lateinit var database: GalleryDatabase
    private var sources by mutableStateOf<List<FolderSource>>(emptyList())
    private var videoItems by mutableStateOf<List<VideoEntry>>(emptyList())
    private var duplicateGroups by mutableStateOf<List<DuplicateGroup>>(emptyList())
    private var isFindingDuplicates by mutableStateOf(false)
    private var operationNotice by mutableStateOf<String?>(null)
    private var tags by mutableStateOf<List<TagEntity>>(emptyList())
    private var playbackPositions by mutableStateOf<Map<String, Long>>(emptyMap())
    private var shortsPreferences by mutableStateOf(ShortsPreferencesEntity())
    private var shortsFilterRules by mutableStateOf<List<ShortsFilterRuleEntity>>(emptyList())
    private var watchedShorts by mutableStateOf<Set<String>>(emptySet())
    private var playerPreferences by mutableStateOf(PlayerPreferencesEntity())
    private var folderPlaybackSettings by mutableStateOf<List<FolderPlaybackSettingsEntity>>(emptyList())
    private var isScanning by mutableStateOf(false)
    private var scannedCount by mutableIntStateOf(0)
    private var scanError by mutableStateOf<String?>(null)
    private var hasAllFilesAccess by mutableStateOf(false)
    private var playingQueue by mutableStateOf<List<VideoEntry>>(emptyList())
    private var playingIndex by mutableIntStateOf(-1)
    private var scanJob: Job? = null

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = GalleryDatabase.get(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFAAB7FF), onPrimary = Color(0xFF171A2B),
                    primaryContainer = Color(0xFF303957), onPrimaryContainer = Color(0xFFE2E7FF),
                    secondary = Color(0xFFD2D7EA), onSecondary = Color(0xFF252837),
                    secondaryContainer = Color(0xFF292D3B), onSecondaryContainer = Color(0xFFE1E4F1),
                    tertiary = Color(0xFFE8C86F), onTertiary = Color(0xFF30280F),
                    background = Color(0xFF101116), onBackground = Color(0xFFECEEF7),
                    surface = Color(0xFF17181E), onSurface = Color(0xFFECEEF7),
                    surfaceVariant = Color(0xFF23252E), onSurfaceVariant = Color(0xFFB7BBC8),
                    outline = Color(0xFF454957), error = Color(0xFFF2A5A9),
                    onError = Color(0xFF42191B), surfaceTint = Color(0xFFAAB7FF)
                ),
                shapes = MaterialTheme.shapes.copy(
                    small = RoundedCornerShape(10.dp),
                    medium = RoundedCornerShape(14.dp),
                    large = RoundedCornerShape(20.dp),
                    extraLarge = RoundedCornerShape(24.dp)
                ),
                typography = MaterialTheme.typography.copy(
                    headlineMedium = MaterialTheme.typography.headlineMedium.copy(fontSize = 25.sp, fontWeight = FontWeight.SemiBold),
                    titleLarge = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    titleMedium = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (playingIndex in playingQueue.indices) {
                        InAppVideoPlayer(
                            videos = playingQueue,
                            tags = tags,
                            startIndex = playingIndex,
                            playbackPositions = playbackPositions,
                            folderAutoplayModes = folderPlaybackSettings.associate { it.sourceUri to it.autoplayMode },
                            preferences = playerPreferences,
                            onSavePosition = ::savePlaybackPosition,
                            onSavePlayerPreferences = ::savePlayerPreferences,
                            onEditTags = ::editTags,
                            onClose = { playingIndex = -1; playingQueue = emptyList() }
                        )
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
                            onRemoveFolder = ::removeSource,
                            onLoadSubfolders = ::loadSubfolders,
                            onSetSubfolderIncluded = ::setSubfolderIncluded,
                            folderPlaybackSettings = folderPlaybackSettings.associate { it.sourceUri to it.autoplayMode },
                            onSetFolderAutoplay = ::setFolderAutoplay,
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
                            onFindDuplicates = ::findDuplicates,
                            playerPreferences = playerPreferences,
                            onSavePlayerPreferences = ::savePlayerPreferences,
                            onPlay = { queue, index -> playingQueue = queue; playingIndex = index }
                        )
                    }
                }
            }
        }
        observeDatabase()
        hasAllFilesAccess = allFilesAccessGranted()
        migrateLegacySourcesAndScan()
    }

    override fun onResume() {
        super.onResume()
        val granted = allFilesAccessGranted()
        if (hasAllFilesAccess != granted) {
            hasAllFilesAccess = granted
            if (granted && ::database.isInitialized) scanVideos()
        }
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
                        row.parentUri?.let(Uri::parse), row.contentHash)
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
            database.folderPlaybackSettingsDao().observeAll().collect { folderPlaybackSettings = it }
        }
    }

    private fun migrateLegacySourcesAndScan() {
        lifecycleScope.launch {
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
    }

    private fun createTag(name: String) {
        val normalized = name.trim()
        if (normalized.isNotEmpty()) lifecycleScope.launch {
            database.tagDao().insert(TagEntity(name = normalized))
        }
    }

    private fun renameTag(id: Long, name: String) {
        val normalized = name.trim()
        if (normalized.isNotEmpty()) lifecycleScope.launch {
            runCatching { database.tagDao().rename(id, normalized) }
        }
    }

    private fun deleteTag(id: Long) {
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

    private fun savePlayerPreferences(preferences: PlayerPreferencesEntity) {
        playerPreferences = preferences
        lifecycleScope.launch { database.playerPreferencesDao().save(preferences) }
    }

    private fun saveShortsPreferences(preferences: ShortsPreferencesEntity) {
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

    private fun setFolderAutoplay(source: FolderSource, mode: String) {
        lifecycleScope.launch {
            database.folderPlaybackSettingsDao().save(FolderPlaybackSettingsEntity(source.uri.toString(), mode))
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
                    val result = runCatching {
                        if (Build.VERSION.SDK_INT >= 37) {
                            val trashMethod = DocumentsContract::class.java.getMethod(
                                "trashDocument", android.content.ContentResolver::class.java, Uri::class.java
                            )
                            (trashMethod.invoke(null, contentResolver, uri) as? Uri) != null
                        } else false
                    }.getOrDefault(false)
                    val success = if (uri.scheme == "file") {
                        val file = File(uri.path ?: "")
                        // The library asks for confirmation before this operation; direct storage has no provider trash API.
                        file.delete()
                    } else result || runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }.getOrDefault(false)
                    if (success) deleted++ else failed++
                }
            }
            operationNotice = if (failed == 0) "Deleted $deleted video${if (deleted == 1) "" else "s"}."
                else "Deleted $deleted; $failed couldn't be deleted by the selected folder provider."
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
                val candidates = videoItems.groupBy { it.size }.values.filter { it.size > 1 }.flatten()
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
        if (videoUris.isNotEmpty() && tagIds.isNotEmpty()) lifecycleScope.launch {
            database.tagDao().editAssignments(videoUris.toList(), tagIds.toList(), add)
        }
    }

    private fun scanVideos() {
        scanJob?.cancel()
        scanJob = lifecycleScope.launch {
            isScanning = true
            scannedCount = 0
            scanError = null
            if (sources.isEmpty()) {
                database.videoDao().markAllUnavailable()
                isScanning = false
                return@launch
            }
            try {
                val scanSources = sources
                val oldVideos = database.videoDao().getAll().associateBy { it.uri }
                val folderRules = database.folderRuleDao().getAll().groupBy { it.sourceUri }
                    .mapValues { (_, rows) -> rows.associate { it.folderUri to it.included } }
                val result = withContext(Dispatchers.IO) {
                    val found = LinkedHashMap<String, VideoEntry>()
                    scanSources.forEach { source ->
                        coroutineContext.ensureActive()
                        val sourceRules = folderRules[source.uri.toString()].orEmpty()
                        if (source.uri.scheme == "file") {
                            if (!allFilesAccessGranted()) throw SecurityException("All files access was revoked")
                            val root = File(source.uri.path ?: error("Invalid storage path"))
                            if (!root.canRead()) throw SecurityException("Storage access is unavailable")
                            suspend fun walk(folder: File, inheritedIncluded: Boolean) {
                                coroutineContext.ensureActive()
                                val folderUri = Uri.fromFile(folder)
                                val included = if (folder.absolutePath == root.absolutePath) inheritedIncluded
                                    else sourceRules[folderUri.toString()] ?: inheritedIncluded
                                folder.listFiles()?.forEach { file ->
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
                                        val metadata = if (unchanged) {
                                            metadataFrom(previous)
                                        } else readVideoMetadata(this@MainActivity, uri)
                                        found.putIfAbsent(uriKey, VideoEntry(
                                            name = file.name ?: "Unnamed video",
                                            uri = uri,
                                            sourceUri = source.uri,
                                            sourceName = source.name,
                                            modified = modified,
                                            size = size,
                                            durationMs = metadata.durationMs,
                                            width = metadata.width,
                                            height = metadata.height,
                                            hasAudio = metadata.hasAudio,
                                            aspectRatio = metadata.aspectRatio,
                                            automaticTags = metadata.automaticTags,
                                            parentUri = folderUri,
                                            contentHash = if (unchanged) previous?.contentHash else null
                                        ))
                                        if (found.size % 25 == 0) {
                                            withContext(Dispatchers.Main) { scannedCount = found.size }
                                        }
                                    }
                                }
                            }
                            walk(root, true)
                        } else {
                            val root = DocumentFile.fromTreeUri(this@MainActivity, source.uri)
                            if (root != null && root.canRead()) {
                                suspend fun walk(folder: DocumentFile, inheritedIncluded: Boolean) {
                                    coroutineContext.ensureActive()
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
                                            val metadata = if (unchanged) metadataFrom(previous) else readVideoMetadata(this@MainActivity, file.uri)
                                            found.putIfAbsent(key, VideoEntry(
                                                name = file.name ?: "Unnamed video", uri = file.uri,
                                                sourceUri = source.uri, sourceName = source.name, modified = modified, size = size,
                                                durationMs = metadata.durationMs, width = metadata.width, height = metadata.height,
                                                hasAudio = metadata.hasAudio, aspectRatio = metadata.aspectRatio,
                                                automaticTags = metadata.automaticTags, parentUri = folder.uri,
                                                contentHash = if (unchanged) previous?.contentHash else null
                                            ))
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
                                } catch (_: Exception) {
                                    // Keep videos found in other folders if one provider directory is unreadable.
                                }
                            }
                        }
                    }
                    found.values.toList()
                }
                val scannedEntities = result.map { video -> VideoEntity(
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
                    contentHash = video.contentHash
                ) }
                val changedEntities = scannedEntities.filter { row ->
                    val previous = oldVideos[row.uri]
                    previous == null || row.copy(available = previous.available) != previous
                }
                database.videoDao().reconcileScan(changedEntities, scannedEntities.map { it.uri })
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
                isScanning = false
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
            automaticTags = automaticMetadataTags(width, height, audio)
        )
    } catch (_: Exception) {
        VideoMetadata(null, null, null, null, null, emptySet())
    } finally {
        runCatching { retriever.release() }
    }
}

private fun isVideoFile(file: File): Boolean = file.isFile && file.extension.lowercase() in
    setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "mpeg", "mpg")

private fun metadataFrom(video: VideoEntity): VideoMetadata {
    val tags = automaticMetadataTags(video.width, video.height, video.hasAudio)
    return VideoMetadata(video.durationMs, video.width, video.height, video.hasAudio,
        video.aspectRatio ?: if (video.width != null && video.height != null && video.height != 0)
            video.width.toFloat() / video.height else null,
        tags)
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
@OptIn(ExperimentalFoundationApi::class)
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
    onRemoveFolder: (FolderSource) -> Unit,
    onLoadSubfolders: (FolderSource, (List<SubfolderOption>) -> Unit) -> Unit,
    onSetSubfolderIncluded: (FolderSource, Uri, Boolean, (List<SubfolderOption>) -> Unit) -> Unit,
    folderPlaybackSettings: Map<String, String>,
    onSetFolderAutoplay: (FolderSource, String) -> Unit,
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
    onFindDuplicates: () -> Unit,
    playerPreferences: PlayerPreferencesEntity,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    onPlay: (List<VideoEntry>, Int) -> Unit
) {
    var selectedSource by remember { mutableStateOf<Uri?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(LibrarySort.NAME_ASC) }
    var layout by remember { mutableStateOf(LibraryLayout.GRID) }
    var showManageSources by remember { mutableStateOf(false) }
    var showFileActions by remember { mutableStateOf(false) }
    var showRenameVideo by remember { mutableStateOf(false) }
    var showMoveVideos by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showDuplicateResults by remember { mutableStateOf(false) }
    var showAppSettings by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(LibraryTab.FOLDERS) }
    var folderContentsOpen by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var showTagFilter by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var autoplayMenuSource by remember { mutableStateOf<FolderSource?>(null) }
    var subfolderSource by remember { mutableStateOf<FolderSource?>(null) }
    var subfolderOptions by remember { mutableStateOf<List<SubfolderOption>>(emptyList()) }
    var subfoldersLoading by remember { mutableStateOf(false) }
    var tileSizeDp by remember { mutableIntStateOf(96) }
    var showTileMenu by remember { mutableStateOf(false) }
    var showManageTags by remember { mutableStateOf(false) }
    var showAssignTags by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTagIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var requireAllTags by remember { mutableStateOf(false) }
    var orientationFilter by remember { mutableStateOf(OrientationFilter.ANY) }
    var audioFilter by remember { mutableStateOf(AudioFilter.ANY) }
    var resolutionFilter by remember { mutableStateOf(ResolutionFilter.ANY) }
    var aspectFilter by remember { mutableStateOf(AspectFilter.ANY) }
    var newTagName by remember { mutableStateOf("") }
    var tagError by remember { mutableStateOf<String?>(null) }
    var renameTagTarget by remember { mutableStateOf<TagEntity?>(null) }
    var renameTagDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TagEntity?>(null) }
    val activeTagFilter = selectedTagIds
    val selectedVideos = videos.filter { it.uri.toString() in selectedVideoUris }
    val selectedScheme = selectedVideos.map { it.uri.scheme }.distinct().singleOrNull()
    val selectedAuthority = selectedVideos.map { it.uri.authority }.distinct().singleOrNull()
    val moveTargets = when (selectedScheme) {
        "file" -> sources.filter { it.uri.scheme == "file" }
        "content" -> if (selectedAuthority == null) emptyList() else sources.filter { it.uri.authority == selectedAuthority }
        else -> emptyList()
    }
    val selectedFilterCount = listOf(
        orientationFilter != OrientationFilter.ANY,
        aspectFilter != AspectFilter.ANY,
        audioFilter != AudioFilter.ANY,
        resolutionFilter != ResolutionFilter.ANY
    ).count { it }

    val displayedVideos = remember(videos, selectedSource, searchQuery, sort, activeTagFilter, requireAllTags,
        orientationFilter, audioFilter, resolutionFilter, aspectFilter) {
        val query = searchQuery.trim()
        videos.asSequence()
            .filter { selectedSource == null || it.sourceUri == selectedSource }
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
            .filter { activeTagFilter.isEmpty() || if (requireAllTags) it.tagIds.containsAll(activeTagFilter)
                else it.tagIds.any(activeTagFilter::contains) }
            .filter { video -> when (orientationFilter) {
                OrientationFilter.ANY -> true
                OrientationFilter.PORTRAIT -> video.height == null || video.height > (video.width ?: 0)
                OrientationFilter.LANDSCAPE -> video.width == null || video.width > (video.height ?: 0)
                OrientationFilter.SQUARE -> video.width == null || video.height == null || video.width == video.height
            } }
            .filter { video -> when (audioFilter) {
                AudioFilter.ANY -> true
                AudioFilter.WITH_AUDIO -> video.hasAudio != false
                AudioFilter.WITHOUT_AUDIO -> video.hasAudio != true
            } }
            .filter { video ->
                if (resolutionFilter == ResolutionFilter.ANY || video.width == null || video.height == null) true
                else if (resolutionFilter == ResolutionFilter.UHD) max(video.width, video.height) >= 3840 ||
                    minOf(video.width, video.height) >= resolutionFilter.minHeight
                else minOf(video.width, video.height) >= resolutionFilter.minHeight
            }
            .filter { video ->
                val ratio = video.aspectRatio
                ratio == null || when (aspectFilter) {
                    AspectFilter.ANY -> true
                    AspectFilter.WIDE -> ratio >= 1.8f
                    AspectFilter.STANDARD -> ratio in 1.2f..1.8f
                    AspectFilter.TALL -> ratio < 0.9f
                }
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

    BackHandler(enabled = currentTab == LibraryTab.FOLDERS && folderContentsOpen) {
        folderContentsOpen = false
        selectedSource = null
        selectionMode = false
        selectedVideoUris = emptySet()
    }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
      Column(Modifier.fillMaxSize()) {
        if (currentTab != LibraryTab.SHORTS) Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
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
                    },
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when (currentTab) {
                        LibraryTab.FOLDERS -> if (folderContentsOpen) "${displayedVideos.size} videos" else "${sources.size} folders · ${videos.size} videos"
                        LibraryTab.SHORTS -> "Swipe to browse"
                        LibraryTab.TAGS -> "Organize your videos"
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

        if (selectionMode) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${selectedVideoUris.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showAssignTags = true }, enabled = selectedVideoUris.isNotEmpty()) { Text("Tag") }
                TextButton(onClick = { showFileActions = true }, enabled = selectedVideoUris.isNotEmpty()) { Text("Files") }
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
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Folders", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showManageSources = true }) { Text("Manage") }
                TextButton(onClick = onAddFolder) { Text("+ Add") }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                (!hasAllFilesAccess || sources.none { it.uri.scheme == "file" })) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasAllFilesAccess) "Scan shared internal storage directly" else "For whole-device scanning, open Settings → Apps → Special app access → All files access → Gallery. Selected folders still work without it.",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onAddInternalStorage) {
                        Text(if (hasAllFilesAccess) "Add device" else "Grant")
                    }
                }
            }
            Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text("Duplicate cleanup", style = MaterialTheme.typography.titleSmall)
                        Text("Match size, then verify file contents. Nothing is deleted automatically.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = {
                        showDuplicateResults = true
                        onFindDuplicates()
                    }, enabled = !isFindingDuplicates && videos.size > 1) {
                        Text(if (isFindingDuplicates) "Scanning" else "Scan")
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    FolderBrowseRow(
                        name = "All videos", detail = "${videos.size} videos · All folders", thumbnail = videos.firstOrNull(),
                        onClick = { selectedSource = null; folderContentsOpen = true }
                    )
                }
                items(sources, key = { it.uri.toString() }) { source ->
                    val folderVideos = videos.filter { it.sourceUri == source.uri }
                    FolderBrowseRow(
                        name = source.name,
                        detail = "${folderVideos.size} ${if (folderVideos.size == 1) "video" else "videos"} · Local folder",
                        thumbnail = folderVideos.firstOrNull(),
                        onClick = { selectedSource = source.uri; folderContentsOpen = true }
                    )
                }
            }
        } else if (currentTab == LibraryTab.TAGS) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Top) {
                Text("Tags", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                if (tags.isEmpty()) Text("Create tags to organize your videos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                tags.forEach { tag ->
                    TextButton(onClick = {
                        selectedTagIds = selectedTagIds + tag.id
                        selectedSource = null
                        folderContentsOpen = true
                        currentTab = LibraryTab.FOLDERS
                    }) { Text(tag.name) }
                }
                OutlinedButton(onClick = { showManageTags = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Manage tags") }
            }
        } else if (currentTab == LibraryTab.SHORTS) {
            ShortsFeed(
                sources = sources, videos = videos, tags = tags,
                preferences = shortsPreferences, filterRules = shortsFilterRules,
                playerPreferences = playerPreferences,
                watchedUris = watchedShorts, playbackPositions = playbackPositions,
                onSavePosition = onSavePosition, onMarkWatched = onMarkShortWatched,
                onResetWatched = onResetShortsWatched,
                onSavePreferences = onSaveShortsPreferences, onSaveRule = onSaveShortsRule,
                onClearRule = onClearShortsRule,
                onClose = { currentTab = LibraryTab.FOLDERS },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            Column(Modifier.weight(1f).fillMaxWidth()) {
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

                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        FilterChip(selected = true, onClick = { showSortMenu = true },
                            label = { Text("↓ ${sort.label.substringBefore(" · ")}", maxLines = 1) })
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            LibrarySort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false })
                            }
                        }
                    }
                    FilterChip(selected = orientationFilter != OrientationFilter.ANY || audioFilter != AudioFilter.ANY ||
                        resolutionFilter != ResolutionFilter.ANY || aspectFilter != AspectFilter.ANY,
                        onClick = { showFilters = true }, label = { Text(if (selectedFilterCount == 0) "Filters" else "Filters · $selectedFilterCount") },
                        leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) })
                    Spacer(Modifier.weight(1f))
                    Text("${displayedVideos.size}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { layout = if (layout == LibraryLayout.GRID) LibraryLayout.LIST else LibraryLayout.GRID }) {
                        Icon(if (layout == LibraryLayout.GRID) Icons.Default.List else Icons.Default.GridView,
                            contentDescription = if (layout == LibraryLayout.GRID) "Switch to list view" else "Switch to grid view")
                    }
                    if (layout == LibraryLayout.GRID) Box {
                        IconButton(onClick = { showTileMenu = true }) { Icon(Icons.Default.Tune, contentDescription = "Grid size") }
                        DropdownMenu(expanded = showTileMenu, onDismissRequest = { showTileMenu = false }) {
                            listOf(92 to "Compact", 108 to "Comfortable", 136 to "Large").forEach { (size, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = { tileSizeDp = size; showTileMenu = false })
                            }
                        }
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
                    LazyVerticalGrid(columns = GridCells.Adaptive(minSize = tileSizeDp.dp),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)) {
                        items(displayedVideos, key = { it.uri.toString() }) { video ->
                            val selected = video.uri.toString() in selectedVideoUris
                            Card(Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    if (selectionMode) selectedVideoUris = if (selected) selectedVideoUris - video.uri.toString()
                                        else selectedVideoUris + video.uri.toString()
                                    else onPlay(displayedVideos, displayedVideos.indexOf(video))
                                },
                                onLongClick = { selectionMode = true; selectedVideoUris = selectedVideoUris + video.uri.toString() }
                            ), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                                Column {
                                    Box {
                                        VideoThumbnail(video, Modifier.fillMaxWidth().height((tileSizeDp * 1.34f).dp))
                                        video.durationMs?.let { duration ->
                                            Surface(Modifier.align(Alignment.BottomEnd).padding(6.dp), color = Color.Black.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(6.dp)) {
                                                Text(formatTime(duration), Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        val imageTag = tags.firstOrNull { it.id in video.tagIds }?.name
                                            ?: video.automaticTags.firstOrNull()
                                        imageTag?.let { tag -> Surface(Modifier.align(Alignment.TopStart).padding(6.dp),
                                            color = Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(6.dp)) {
                                            Text("#$tag", Modifier.padding(horizontal = 6.dp, vertical = 3.dp), maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        } }
                                        if (selected) Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(50)) { Text("✓", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = MaterialTheme.colorScheme.onPrimary) }
                                    }
                                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                                        VideoAutomaticTags(video)
                                        VideoMetadataLabel(video)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(displayedVideos, key = { it.uri.toString() }) { video ->
                            val selected = video.uri.toString() in selectedVideoUris
                            Card(Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    if (selectionMode) selectedVideoUris = if (selected) selectedVideoUris - video.uri.toString()
                                        else selectedVideoUris + video.uri.toString()
                                    else onPlay(displayedVideos, displayedVideos.indexOf(video))
                                },
                                onLongClick = { selectionMode = true; selectedVideoUris = selectedVideoUris + video.uri.toString() }
                            ), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VideoThumbnail(video, Modifier.size(width = 76.dp, height = 58.dp).clip(RoundedCornerShape(10.dp)))
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                        Text("${video.sourceName} · ${formatBytes(video.size)}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        VideoTagLabels(video, tags)
                                        VideoAutomaticTags(video)
                                        VideoMetadataLabel(video)
                                    }
                                    IconButton(onClick = { selectedVideoUris = setOf(video.uri.toString()); showAssignTags = true }) {
                                        Icon(Icons.Default.Label, contentDescription = "Edit tags", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (currentTab != LibraryTab.SHORTS) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            NavigationBarItem(selected = currentTab == LibraryTab.FOLDERS,
                onClick = { currentTab = LibraryTab.FOLDERS; folderContentsOpen = false; selectionMode = false; selectedVideoUris = emptySet() },
                icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                label = { Text("Folders") })
            NavigationBarItem(selected = currentTab == LibraryTab.SHORTS,
                onClick = { currentTab = LibraryTab.SHORTS; selectionMode = false },
                icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                label = { Text("Shorts") }, enabled = videos.isNotEmpty())
            NavigationBarItem(selected = currentTab == LibraryTab.TAGS,
                onClick = { currentTab = LibraryTab.TAGS; selectionMode = false }, icon = { Icon(Icons.Default.Label, contentDescription = null) },
                label = { Text("Tags") })
        }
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
    }

    if (showTagFilter) {
        var draftTagIds by remember(showTagFilter) { mutableStateOf(selectedTagIds) }
        var draftRequireAll by remember(showTagFilter) { mutableStateOf(requireAllTags) }
        AlertDialog(
            onDismissRequest = { showTagFilter = false },
            title = { Text("Filter by tags") },
            text = {
                Column(Modifier.heightIn(max = 480.dp)) {
                    Text("Show videos matching", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !draftRequireAll, onClick = { draftRequireAll = false },
                            label = { Text("Any selected") })
                        FilterChip(selected = draftRequireAll, onClick = { draftRequireAll = true },
                            label = { Text("All selected") })
                    }
                    Text(if (draftTagIds.isEmpty()) "No tags selected · all videos" else "${draftTagIds.size} selected",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        tags.forEach { tag ->
                            Row(Modifier.fillMaxWidth().clickable {
                                draftTagIds = if (tag.id in draftTagIds) draftTagIds - tag.id else draftTagIds + tag.id
                            }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = tag.id in draftTagIds, onCheckedChange = { checked ->
                                    draftTagIds = if (checked) draftTagIds + tag.id else draftTagIds - tag.id
                                })
                                Text(tag.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    TextButton(onClick = { draftTagIds = emptySet() }) { Text("Clear selection") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedTagIds = draftTagIds
                    requireAllTags = draftRequireAll
                    showTagFilter = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showTagFilter = false }) { Text("Cancel") } }
        )
    }

    if (showFilters) AlertDialog(
        onDismissRequest = { showFilters = false },
        title = { Text("Filter videos", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Orientation", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(OrientationFilter.ANY, OrientationFilter.PORTRAIT, OrientationFilter.LANDSCAPE, OrientationFilter.SQUARE).forEach { option ->
                        FilterChip(selected = orientationFilter == option, onClick = { orientationFilter = option },
                            label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Text("Aspect ratio", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectFilter.entries.forEach { option ->
                        FilterChip(selected = aspectFilter == option, onClick = { aspectFilter = option }, label = {
                            Text(when (option) {
                                AspectFilter.ANY -> "Any"
                                AspectFilter.WIDE -> "Wide"
                                AspectFilter.STANDARD -> "Standard"
                                AspectFilter.TALL -> "Tall"
                            })
                        })
                    }
                }
                Text("Audio", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AudioFilter.entries.forEach { option ->
                        FilterChip(selected = audioFilter == option, onClick = { audioFilter = option }, label = {
                            Text(when (option) {
                                AudioFilter.ANY -> "Any"
                                AudioFilter.WITH_AUDIO -> "With audio"
                                AudioFilter.WITHOUT_AUDIO -> "Silent"
                            })
                        })
                    }
                }
                Text("Resolution", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResolutionFilter.entries.forEach { option ->
                        FilterChip(selected = resolutionFilter == option, onClick = { resolutionFilter = option }, label = {
                            Text(when (option) {
                                ResolutionFilter.ANY -> "Any"
                                ResolutionFilter.HD -> "720p+"
                                ResolutionFilter.FULL_HD -> "1080p+"
                                ResolutionFilter.UHD -> "4K+"
                            })
                        })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showFilters = false }) { Text("Done") } },
        dismissButton = { TextButton(onClick = {
            orientationFilter = OrientationFilter.ANY
            aspectFilter = AspectFilter.ANY
            audioFilter = AudioFilter.ANY
            resolutionFilter = ResolutionFilter.ANY
            showFilters = false
        }) { Text("Clear") } }
    )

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
                OutlinedButton(onClick = {
                    showFileActions = false
                    showDuplicateResults = true
                    onFindDuplicates()
                }, enabled = !isFindingDuplicates, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isFindingDuplicates) "Checking for duplicates…" else "Find exact duplicates")
                }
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
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        VideoThumbnail(video, Modifier.size(width = 48.dp, height = 38.dp).clip(RoundedCornerShape(8.dp)))
                                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                                            Text(video.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelMedium)
                                            Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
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

    if (showAppSettings) AlertDialog(
            onDismissRequest = { showAppSettings = false },
        title = { Text("Settings") },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                Text("Gallery works locally with the folders you choose. Folder access can be managed at any time.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { showAppSettings = false; showManageSources = true },
                    modifier = Modifier.fillMaxWidth()) { Text("Manage folders and autoplay") }
                OutlinedButton(onClick = {
                    showAppSettings = false
                    showDuplicateResults = true
                    onFindDuplicates()
                }, enabled = !isFindingDuplicates, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isFindingDuplicates) "Checking duplicates…" else "Review exact duplicates")
                }
                Text("Player info panel", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                PreferenceSwitch("File name", playerPreferences.showPlayerFileName) {
                    onSavePlayerPreferences(playerPreferences.copy(showPlayerFileName = it))
                }
                PreferenceSwitch("Source folder", playerPreferences.showPlayerSourceFolder) {
                    onSavePlayerPreferences(playerPreferences.copy(showPlayerSourceFolder = it))
                }
                PreferenceSwitch("Assigned tags", playerPreferences.showPlayerTags) {
                    onSavePlayerPreferences(playerPreferences.copy(showPlayerTags = it))
                }
                PreferenceSwitch("Video details · resolution, size, duration", playerPreferences.showPlayerMetadata) {
                    onSavePlayerPreferences(playerPreferences.copy(showPlayerMetadata = it))
                }
                PreferenceSwitch("Playback progress and timestamps", playerPreferences.showPlayerProgress) {
                    onSavePlayerPreferences(playerPreferences.copy(showPlayerProgress = it))
                }
                Text("Player gestures", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                PreferenceSwitch("Brightness swipe · left side", playerPreferences.brightnessSwipe) {
                    onSavePlayerPreferences(playerPreferences.copy(brightnessSwipe = it))
                }
                PreferenceSwitch("Volume swipe · right side", playerPreferences.volumeSwipe) {
                    onSavePlayerPreferences(playerPreferences.copy(volumeSwipe = it))
                }
                PreferenceSwitch("Swipe left/right changes videos", playerPreferences.horizontalSeek) {
                    onSavePlayerPreferences(playerPreferences.copy(horizontalSeek = it))
                }
                PreferenceSwitch("Double tap seeks 10 seconds", playerPreferences.doubleTapSeek) {
                    onSavePlayerPreferences(playerPreferences.copy(doubleTapSeek = it))
                }
            }
        },
        confirmButton = { TextButton(onClick = { showAppSettings = false }) { Text("Done") } }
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
                            Box {
                                TextButton(onClick = { autoplayMenuSource = source }) {
                                    Text(when (folderPlaybackSettings[source.uri.toString()] ?: "NEXT") {
                                        "REPEAT" -> "Repeat"; "STOP" -> "Stop"; else -> "Next"
                                    })
                                }
                                DropdownMenu(expanded = autoplayMenuSource == source,
                                    onDismissRequest = { autoplayMenuSource = null }) {
                                    listOf("NEXT" to "Play next", "REPEAT" to "Repeat current", "STOP" to "Stop at end").forEach { (mode, label) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            onSetFolderAutoplay(source, mode)
                                            autoplayMenuSource = null
                                        })
                                    }
                                }
                            }
                            IconButton(onClick = { onRemoveFolder(source); if (selectedSource == source.uri) selectedSource = null }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${source.name}")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onAddFolder, modifier = Modifier.fillMaxWidth()) { Text("Add folder") }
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
        var assignmentTagIds by remember(showAssignTags, selectedVideoUris) {
            mutableStateOf(if (oneVideo) existingTagIds else emptySet())
        }
        var addMode by remember(showAssignTags) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAssignTags = false },
            title = { Text(if (oneVideo) "Edit video tags" else "Tags for ${selectedVideoUris.size} videos") },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    if (!oneVideo) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = addMode, onClick = { addMode = true }, label = { Text("Add") })
                            FilterChip(selected = !addMode, onClick = { addMode = false }, label = { Text("Remove") })
                        }
                        Text(if (addMode) "Add checked tags to every selected video." else "Remove checked tags from every selected video.",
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
                                Text(tag.name)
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
                    } else onEditTags(selectedVideoUris, assignmentTagIds, addMode)
                    showAssignTags = false
                }) { Text(if (oneVideo) "Save tags" else if (addMode) "Add tags" else "Remove tags") }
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

@Composable
private fun VideoTagLabels(video: VideoEntry, tags: List<TagEntity>) {
    val names = tags.filter { it.id in video.tagIds }.map { it.name }
    if (names.isNotEmpty()) {
        Text(names.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun VideoAutomaticTags(video: VideoEntry) {
    if (video.automaticTags.isNotEmpty()) {
        Text("Auto · ${video.automaticTags.sorted().joinToString(" · ")}", maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun VideoMetadataLabel(video: VideoEntry) {
    val resolution = if (video.width != null && video.height != null) "${max(video.width, video.height)}p" else null
    val orientation = when {
        video.width == null || video.height == null -> null
        video.height > video.width -> "Portrait"
        video.width > video.height -> "Landscape"
        else -> "Square"
    }
    val duration = video.durationMs?.let { ms -> "%d:%02d".format(ms / 60000, (ms / 1000) % 60) }
    val ratio = video.aspectRatio?.let { "${formatAspectRatio(it)} ratio" }
    val labels = listOfNotNull(resolution, orientation, ratio, duration, video.hasAudio?.let { if (it) "Audio" else "Silent" })
    if (labels.isNotEmpty()) Text(labels.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun VideoThumbnail(video: VideoEntry, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val key = "${video.uri}:${video.modified}:${video.size}"
    val bitmap by produceState<Bitmap?>(initialValue = ThumbnailCache.get(key), key1 = key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                ThumbnailCache.get(key) ?: run {
                    val providerThumbnail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        runCatching { context.contentResolver.loadThumbnail(video.uri, android.util.Size(480, 270), null) }.getOrNull()
                    } else null
                    (providerThumbnail ?: runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            if (video.uri.scheme == "file") retriever.setDataSource(video.uri.path!!)
                            else retriever.setDataSource(context, video.uri)
                            retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        } finally { retriever.release() }
                    }.getOrNull())?.also { ThumbnailCache.put(key, it) }
                }
            }
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp))
        }
    }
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

@Composable
private fun InAppVideoPlayer(
    videos: List<VideoEntry>,
    tags: List<TagEntity>,
    startIndex: Int,
    playbackPositions: Map<String, Long>,
    folderAutoplayModes: Map<String, String>,
    preferences: PlayerPreferencesEntity,
    onSavePosition: (String, Long) -> Unit,
    onSavePlayerPreferences: (PlayerPreferencesEntity) -> Unit,
    onEditTags: (Set<String>, Set<Long>, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val animationScope = rememberCoroutineScope()
    val videoFade = remember { Animatable(1f) }
    var transitioningVideo by remember { mutableStateOf(false) }
    val originalScreenBrightness = remember { activity?.window?.attributes?.screenBrightness ?: -1f }
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    var fillMode by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var repeatCurrent by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showPlayerSettings by remember { mutableStateOf(false) }
    var showPlayerTagPicker by remember { mutableStateOf(false) }
    var playerTagIds by remember(currentIndex) { mutableStateOf(videos.getOrNull(currentIndex)?.tagIds.orEmpty()) }
    val savedPositions = remember { mutableStateMapOf<String, Long>().apply { putAll(playbackPositions) } }
    LaunchedEffect(playbackPositions) { playbackPositions.forEach { (uri, pos) -> savedPositions[uri] = pos } }

    val player = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = true } }

    fun loadVideo(index: Int) {
        if (index !in videos.indices) return
        if (player.currentMediaItem != null && currentIndex in videos.indices && player.playbackState != Player.STATE_ENDED) {
            val currentUri = videos[currentIndex].uri.toString()
            val currentPosition = player.currentPosition.coerceAtLeast(0L)
            savedPositions[currentUri] = currentPosition
            onSavePosition(currentUri, currentPosition)
        }
        currentIndex = index
        val video = videos[index]
        player.setMediaItem(MediaItem.fromUri(video.uri))
        player.prepare()
        player.repeatMode = if (repeatCurrent || folderAutoplayModes[video.sourceUri.toString()] == "REPEAT")
            Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(playbackSpeed)
        player.seekTo(savedPositions[video.uri.toString()] ?: 0L)
        player.playWhenReady = true
        controlsVisible = false
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val video = videos.getOrNull(currentIndex) ?: return
                    val mode = if (repeatCurrent) "REPEAT" else folderAutoplayModes[video.sourceUri.toString()] ?: "NEXT"
                    when (mode) {
                        "REPEAT" -> player.seekTo(0)
                        "STOP" -> { player.pause(); controlsVisible = true }
                        else -> if (currentIndex < videos.lastIndex) {
                            savedPositions[video.uri.toString()] = 0L
                            onSavePosition(video.uri.toString(), 0L)
                            loadVideo(currentIndex + 1)
                        } else controlsVisible = true
                    }
                }
            }
        }
        player.addListener(listener)
        loadVideo(startIndex)
        onDispose {
            if (currentIndex in videos.indices) {
                val uri = videos[currentIndex].uri.toString()
                val pos = player.currentPosition.coerceAtLeast(0L)
                savedPositions[uri] = pos
                onSavePosition(uri, pos)
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, controlsLocked) {
        if (controlsVisible && isPlaying && !controlsLocked) { delay(3500); controlsVisible = false }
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
            if (isPlaying && currentIndex in videos.indices && player.currentPosition > 0) {
                val uri = videos[currentIndex].uri.toString()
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
        }
    }

                Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext -> PlayerView(viewContext).apply {
                useController = false
                resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                setPlayer(player)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            } },
                update = {
                it.player = player
                it.resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        )
        if (videoFade.value < 0.999f) Box(Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = (1f - videoFade.value).coerceIn(0f, 0.9f))))
        Box(Modifier.fillMaxSize()
            .pointerInput(currentIndex, preferences, controlsLocked, transitioningVideo) {
                detectTapGestures(onTap = {
                    if (controlsLocked) { controlsLocked = false; controlsVisible = true }
                    else controlsVisible = !controlsVisible
                }, onDoubleTap = { point ->
                    if (!controlsLocked && preferences.doubleTapSeek) {
                        val delta = if (point.x < size.width / 2f) -10_000L else 10_000L
                        player.seekTo((player.currentPosition + delta).coerceIn(0L, max(player.duration, 0L)))
                        controlsVisible = true
                    }
                })
            }
            .pointerInput(currentIndex, preferences, controlsLocked, transitioningVideo) {
                var totalHorizontal = 0f
                var volumeRemainder = 0f
                detectDragGestures(
                    onDragStart = { totalHorizontal = 0f; volumeRemainder = 0f },
                    onDragEnd = {
                        if (!controlsLocked && !transitioningVideo && preferences.horizontalSeek && kotlin.math.abs(totalHorizontal) > size.width * 0.14f) {
                            val target = if (totalHorizontal < 0f) currentIndex + 1 else currentIndex - 1
                            if (target in videos.indices) {
                                animationScope.launch {
                                    transitioningVideo = true
                                    videoFade.animateTo(0.12f, tween(150))
                                    loadVideo(target)
                                    delay(55)
                                    videoFade.animateTo(1f, tween(300))
                                    transitioningVideo = false
                                }
                            }
                        }
                    }
                ) { change, amount ->
                    if (!controlsLocked) {
                        if (kotlin.math.abs(amount.x) > kotlin.math.abs(amount.y)) {
                            totalHorizontal += amount.x
                        } else if (kotlin.math.abs(amount.y) > kotlin.math.abs(amount.x)) {
                            if (change.position.x < size.width / 2f && preferences.brightnessSwipe) {
                                activity?.window?.let { window ->
                                    val attributes = window.attributes
                                    val brightness = if (attributes.screenBrightness < 0f) 0.5f else attributes.screenBrightness
                                    attributes.screenBrightness = (brightness - amount.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    window.attributes = attributes
                                }
                            } else if (change.position.x >= size.width / 2f && preferences.volumeSwipe) {
                                volumeRemainder -= amount.y
                                if (kotlin.math.abs(volumeRemainder) >= 36f) {
                                    val audio = context.getSystemService(AudioManager::class.java)
                                    val delta = if (volumeRemainder > 0) 1 else -1
                                    val target = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + delta)
                                        .coerceIn(0, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    volumeRemainder = 0f
                                }
                            }
                        }
                    }
                    change.consume()
                }
            })
        if (controlsLocked) {
            FilledTonalButton(onClick = { controlsLocked = false; controlsVisible = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                Icon(Icons.Default.LockOpen, contentDescription = null)
                Text("Unlock controls", Modifier.padding(start = 6.dp))
            }
        }
        if (controlsVisible) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.34f)).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Text("Video ${currentIndex + 1} of ${videos.size}", color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            }
            Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (currentIndex > 0) loadVideo(currentIndex - 1) }, enabled = currentIndex > 0) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(42.dp))
                }
                Spacer(Modifier.width(28.dp))
                FilledIconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, modifier = Modifier.size(68.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White)) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play", tint = Color.Black, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.width(28.dp))
                IconButton(onClick = { if (currentIndex < videos.lastIndex) loadVideo(currentIndex + 1) },
                    enabled = currentIndex < videos.lastIndex) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(42.dp))
                }
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().navigationBarsPadding()
                .background(Color.Black.copy(alpha = 0.72f)).padding(start = 16.dp, end = 88.dp, top = 14.dp, bottom = 10.dp)) {
                val currentVideo = videos.getOrNull(currentIndex)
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
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End) {
                    Box {
                        TextButton(onClick = { showSpeedMenu = true }) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = Color.White)
                            Text("${"%.2f".format(playbackSpeed)}×", color = Color.White, modifier = Modifier.padding(start = 4.dp))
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
                }
                if (preferences.showPlayerProgress) {
                    Slider(value = seekValue.coerceIn(0f, 1f), onValueChange = { seekValue = it; isSeeking = true },
                        onValueChangeFinished = { if (duration > 0) player.seekTo((seekValue * duration).toLong()); isSeeking = false },
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary, inactiveTrackColor = Color.White.copy(alpha = 0.32f)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(if (isSeeking) (seekValue * duration).toLong() else position), color = Color.White,
                            style = MaterialTheme.typography.labelMedium)
                        Text(formatTime(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Column(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PlayerRailAction("Tags", onClick = { showPlayerTagPicker = true }) {
                    Icon(Icons.Default.Label, contentDescription = null)
                }
                PlayerRailAction("Repeat", selected = repeatCurrent, onClick = {
                    repeatCurrent = !repeatCurrent
                    player.repeatMode = if (repeatCurrent || videos.getOrNull(currentIndex)?.let {
                        folderAutoplayModes[it.sourceUri.toString()] == "REPEAT"
                    } == true) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                }) { Icon(Icons.Default.Repeat, contentDescription = null) }
                PlayerRailAction(if (fillMode) "Fill" else "Fit", onClick = { fillMode = !fillMode }) {
                    Text(if (fillMode) "◩" else "□", style = MaterialTheme.typography.titleMedium)
                }
                PlayerRailAction("Lock", onClick = { controlsLocked = true; controlsVisible = false }) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                }
                PlayerRailAction("More", onClick = { showPlayerSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                }
            }
        }
        if (showPlayerSettings) AlertDialog(
            onDismissRequest = { showPlayerSettings = false },
            title = { Text("Player gestures") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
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
                    PreferenceSwitch("Double tap seeks 10 seconds", preferences.doubleTapSeek) {
                        onSavePlayerPreferences(preferences.copy(doubleTapSeek = it))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlayerSettings = false }) { Text("Done") } }
        )
        if (showPlayerTagPicker) AlertDialog(
            onDismissRequest = { showPlayerTagPicker = false },
            title = { Text("Video tags") },
            text = {
                if (tags.isEmpty()) Text("Create a tag from the Tags tab before assigning it here.")
                else Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    tags.forEach { tag ->
                        val checked = tag.id in playerTagIds
                        Row(Modifier.fillMaxWidth().clickable {
                            videos.getOrNull(currentIndex)?.uri?.toString()?.let { uri ->
                                playerTagIds = if (checked) playerTagIds - tag.id else playerTagIds + tag.id
                                onEditTags(setOf(uri), setOf(tag.id), !checked)
                            }
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Text(tag.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Checkbox(checked = checked, onCheckedChange = { shouldAdd ->
                                videos.getOrNull(currentIndex)?.uri?.toString()?.let { uri ->
                                    playerTagIds = if (shouldAdd) playerTagIds + tag.id else playerTagIds - tag.id
                                    onEditTags(setOf(uri), setOf(tag.id), shouldAdd)
                                }
                            })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlayerTagPicker = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun PreferenceSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PlayerInfoChip(label: String) {
    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(7.dp)) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1,
            style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.92f))
    }
}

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
private fun ShortsFeed(
    sources: List<FolderSource>,
    videos: List<VideoEntry>,
    tags: List<TagEntity>,
    preferences: ShortsPreferencesEntity,
    playerPreferences: PlayerPreferencesEntity,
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val animationScope = rememberCoroutineScope()
    val shortsVideoFade = remember { Animatable(1f) }
    var transitioningShort by remember { mutableStateOf(false) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExhausted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var shortsPosition by remember { mutableLongStateOf(0L) }
    var shortsProgress by remember { mutableFloatStateOf(0f) }
    var isShortSeeking by remember { mutableStateOf(false) }
    var queueGeneration by remember { mutableIntStateOf(0) }
    var includeWatchedForSession by remember { mutableStateOf(false) }
    var sessionWatched by remember { mutableStateOf(watchedUris) }
    var settingsDraft by remember(preferences, showSettings) { mutableStateOf(preferences) }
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
            .toList()
    }
    val shortsQueue = remember(eligibleVideos, preferences.excludeWatched, queueGeneration, includeWatchedForSession) {
        eligibleVideos.filter { !preferences.excludeWatched || includeWatchedForSession || it.uri.toString() !in sessionWatched }
    }
    val latestQueue = rememberUpdatedState(shortsQueue)
    val latestIndex = rememberUpdatedState(activeIndex)

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) latestQueue.value.getOrNull(latestIndex.value)?.let(onMarkWatched)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (latestIndex.value < latestQueue.value.lastIndex) activeIndex = latestIndex.value + 1
                    else showExhausted = true
                }
            }
        }
        player.addListener(listener)
        onDispose {
            latestQueue.value.getOrNull(latestIndex.value)?.let { video ->
                onSavePosition(video.uri.toString(), player.currentPosition.coerceAtLeast(0L))
            }
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(shortsQueue, activeIndex) {
        if (shortsQueue.isNotEmpty()) {
            activeIndex = activeIndex.coerceIn(0, shortsQueue.lastIndex)
            val video = shortsQueue[activeIndex]
            player.setMediaItem(MediaItem.fromUri(video.uri))
            player.prepare()
            player.seekTo(playbackPositions[video.uri.toString()] ?: 0L)
            player.playWhenReady = true
            isPlaying = true
        }
    }
    LaunchedEffect(shortsQueue, eligibleVideos) {
        if (shortsQueue.isEmpty() && eligibleVideos.isNotEmpty() && preferences.excludeWatched) showExhausted = true
    }
    LaunchedEffect(player, activeIndex) {
        while (true) {
            shortsQueue.getOrNull(activeIndex)?.let { video ->
                val pos = player.currentPosition.coerceAtLeast(0L)
                shortsPosition = pos
                if (!isShortSeeking) {
                    val total = player.duration.takeIf { it > 0 } ?: video.durationMs ?: 0L
                    shortsProgress = if (total > 0) (pos.toFloat() / total).coerceIn(0f, 1f) else 0f
                }
                if (pos > 0) onSavePosition(video.uri.toString(), pos)
            }
            delay(250)
        }
    }
    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(3500)
            controlsVisible = false
        }
    }
    BackHandler { onClose() }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (shortsQueue.isNotEmpty()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
                factory = { viewContext -> PlayerView(viewContext).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setPlayer(player)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                } },
                update = { it.player = player }
            )
            if (shortsVideoFade.value < 0.999f) Box(Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = (1f - shortsVideoFade.value).coerceIn(0f, 0.9f))))
            Box(Modifier.fillMaxSize()
                .pointerInput(shortsQueue, activeIndex) { detectTapGestures(onTap = { controlsVisible = !controlsVisible }) }
                .pointerInput(shortsQueue, activeIndex, transitioningShort) {
                    var dragTotal = 0f
                    detectVerticalDragGestures(onDragStart = { dragTotal = 0f }, onDragEnd = {
                        if (!transitioningShort && kotlin.math.abs(dragTotal) > 64f) {
                            val next = if (dragTotal < 0) activeIndex + 1 else activeIndex - 1
                            if (next in shortsQueue.indices) {
                                animationScope.launch {
                                    transitioningShort = true
                                    shortsVideoFade.animateTo(0.12f, tween(150))
                                    activeIndex = next
                                    delay(55)
                                    shortsVideoFade.animateTo(1f, tween(300))
                                    transitioningShort = false
                                }
                            } else if (next >= shortsQueue.size) showExhausted = true
                        }
                    }) { change, dragAmount ->
                        dragTotal += dragAmount
                        change.consume()
                    }
                })
            if (controlsVisible) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
                Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.30f)).padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Text("Shorts", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("${activeIndex + 1} of ${shortsQueue.size}", color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, contentDescription = "Shorts settings", tint = Color.White) }
                }
                val current = shortsQueue.getOrNull(activeIndex) ?: shortsQueue.first()
                Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                    shape = RoundedCornerShape(18.dp), color = Color.Black.copy(alpha = 0.48f)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        val currentTags = current.tagIds.mapNotNull { id -> tags.firstOrNull { it.id == id }?.name } + current.automaticTags.sorted()
                        if (playerPreferences.showPlayerFileName) Text(current.name, color = Color.White,
                            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (playerPreferences.showPlayerSourceFolder) Text(current.sourceName,
                            color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (playerPreferences.showPlayerMetadata) Row(
                            Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (current.width != null && current.height != null) PlayerInfoChip("${max(current.width, current.height)}p")
                            if (current.size > 0) PlayerInfoChip(formatBytes(current.size))
                            current.durationMs?.let { PlayerInfoChip(formatTime(it)) }
                        }
                        if (playerPreferences.showPlayerTags && currentTags.isNotEmpty()) Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            currentTags.forEach { tag -> PlayerInfoChip("#$tag") }
                        }
                        if (playerPreferences.showPlayerProgress) {
                            Slider(value = shortsProgress, onValueChange = { shortsProgress = it; isShortSeeking = true },
                                onValueChangeFinished = {
                                    val total = player.duration.takeIf { it > 0 } ?: current.durationMs ?: 0L
                                    if (total > 0) player.seekTo((shortsProgress * total).toLong())
                                    isShortSeeking = false
                                },
                                colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary, inactiveTrackColor = Color.White.copy(alpha = 0.34f)))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatTime(shortsPosition), color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.labelSmall)
                                Text(formatTime(current.durationMs ?: 0L), color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (activeIndex > 0) activeIndex-- }, enabled = activeIndex > 0) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous short", tint = Color.White)
                            }
                            FilledIconButton(onClick = { if (player.isPlaying) player.pause() else player.play() },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary)) {
                                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play")
                            }
                            IconButton(onClick = { if (activeIndex < shortsQueue.lastIndex) activeIndex++ else showExhausted = true }) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next short", tint = Color.White)
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (eligibleVideos.isEmpty()) "No videos match the Shorts filters." else "No unseen Shorts remain.", color = Color.White)
                TextButton(onClick = { showSettings = true }) { Text("Adjust filters") }
                TextButton(onClick = onClose) { Text("Back to folders") }
            }
        }
    }

    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("Shorts settings") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Exclude watched on new sessions", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settingsDraft.excludeWatched,
                        onCheckedChange = { settingsDraft = settingsDraft.copy(excludeWatched = it) })
                }
                Text("Folder filters", style = MaterialTheme.typography.titleSmall)
                Text("Include narrows results; exclude removes matching videos.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                sources.map { it.uri.toString() to it.name }.forEach { (id, name) ->
                    ShortsRuleToggle(name, "FOLDER", id, ruleDraft, onRuleDraftChange = { next ->
                        ruleDraft = replaceShortsRule(ruleDraft, next, "FOLDER", id)
                        if (next == null) onClearRule("FOLDER", id) else onSaveRule(next)
                    })
                }
                Text("Tag filters", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                tags.forEach { tag ->
                    val id = tag.id.toString()
                    ShortsRuleToggle(tag.name, "TAG", id, ruleDraft, onRuleDraftChange = { next ->
                        ruleDraft = replaceShortsRule(ruleDraft, next, "TAG", id)
                        if (next == null) onClearRule("TAG", id) else onSaveRule(next)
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
            TextButton(onClick = { onSavePreferences(settingsDraft); showSettings = false }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } }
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
    val labelMode = when { rule == null -> "All"; rule.included -> "Include"; else -> "Exclude" }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = {
            val next = when {
                rule == null -> ShortsFilterRuleEntity(type, id, true)
                rule.included -> ShortsFilterRuleEntity(type, id, false)
                else -> null
            }
            onRuleDraftChange(next)
        }) { Text(labelMode) }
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
