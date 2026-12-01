package com.videotagger.app

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.videotagger.app.data.FolderSourceEntity
import com.videotagger.app.data.GalleryDatabase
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
    val hasAudio: Boolean? = null
)

private data class VideoMetadata(val durationMs: Long?, val width: Int?, val height: Int?, val hasAudio: Boolean?)
private enum class OrientationFilter { ANY, PORTRAIT, LANDSCAPE, SQUARE }
private enum class AudioFilter { ANY, WITH_AUDIO, WITHOUT_AUDIO }
private enum class ResolutionFilter(val minHeight: Int) { ANY(0), HD(720), FULL_HD(1080), UHD(2160) }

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
    private var tags by mutableStateOf<List<TagEntity>>(emptyList())
    private var isScanning by mutableStateOf(false)
    private var scannedCount by mutableIntStateOf(0)
    private var scanError by mutableStateOf<String?>(null)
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
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9C7BFF), secondary = Color(0xFF64B5F6),
                background = Color(0xFF101014), surface = Color(0xFF1B1B22)
            )) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (playingIndex in playingQueue.indices) {
                        InAppVideoPlayer(
                            videos = playingQueue,
                            startIndex = playingIndex,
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
                            onAddFolder = { folderPicker.launch(null) },
                            onRemoveFolder = ::removeSource,
                            onRescan = ::scanVideos,
                            onCreateTag = ::createTag,
                            onRenameTag = ::renameTag,
                            onDeleteTag = ::deleteTag,
                            onEditTags = ::editTags,
                            onPlay = { queue, index -> playingQueue = queue; playingIndex = index }
                        )
                    }
                }
            }
        }
        observeDatabase()
        migrateLegacySourcesAndScan()
    }

    private fun sourceFor(uri: Uri): FolderSource = FolderSource(
        uri = uri,
        name = DocumentFile.fromTreeUri(this, uri)?.name?.takeIf { it.isNotBlank() } ?: "Selected folder"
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
                        row.modified, row.size, tagMap[row.uri].orEmpty(), row.durationMs, row.width, row.height, row.hasAudio)
                }
            }.collect { videoItems = it }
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
                val result = withContext(Dispatchers.IO) {
                    val found = LinkedHashMap<String, VideoEntry>()
                    scanSources.forEach { source ->
                        coroutineContext.ensureActive()
                        val root = DocumentFile.fromTreeUri(this@MainActivity, source.uri)
                        if (root != null && root.canRead()) {
                            suspend fun walk(folder: DocumentFile) {
                                coroutineContext.ensureActive()
                                folder.listFiles().forEach { file ->
                                    coroutineContext.ensureActive()
                                    if (file.isDirectory) {
                                        walk(file)
                                    } else if (isVideo(file)) {
                                        val documentId = runCatching { DocumentsContract.getDocumentId(file.uri) }
                                            .getOrNull()?.takeIf { it.isNotBlank() }
                                        val key = if (documentId != null) "${file.uri.authority}:$documentId"
                                            else file.uri.toString()
                                        val uriKey = file.uri.toString()
                                        val modified = file.lastModified()
                                        val size = file.length()
                                        val previous = oldVideos[uriKey]
                                        val metadata = if (previous != null && previous.modified == modified && previous.size == size) {
                                            VideoMetadata(previous.durationMs, previous.width, previous.height, previous.hasAudio)
                                        } else readVideoMetadata(this@MainActivity, file.uri)
                                        found.putIfAbsent(key, VideoEntry(
                                            name = file.name ?: "Unnamed video",
                                            uri = file.uri,
                                            sourceUri = source.uri,
                                            sourceName = source.name,
                                            modified = modified,
                                            size = size,
                                            durationMs = metadata.durationMs,
                                            width = metadata.width,
                                            height = metadata.height,
                                            hasAudio = metadata.hasAudio
                                        ))
                                        if (found.size % 25 == 0) {
                                            withContext(Dispatchers.Main) { scannedCount = found.size }
                                        }
                                    }
                                }
                            }
                            try {
                                walk(root)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: SecurityException) {
                                throw error
                            } catch (_: Exception) {
                                // Keep videos found in other folders if one provider directory is unreadable.
                            }
                        }
                    }
                    found.values.toList()
                }
                database.videoDao().reconcileScan(result.map { video -> VideoEntity(
                    uri = video.uri.toString(),
                    sourceUri = video.sourceUri.toString(),
                    sourceName = video.sourceName,
                    name = video.name,
                    modified = video.modified,
                    size = video.size,
                    durationMs = video.durationMs,
                    width = video.width,
                    height = video.height,
                    hasAudio = video.hasAudio
                ) })
                scannedCount = result.size
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                scanError = "Folder access was revoked. Remove and add the folder again."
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
        retriever.setDataSource(context, uri)
        fun intValue(key: Int) = retriever.extractMetadata(key)?.toIntOrNull()
        VideoMetadata(
            durationMs = intValue(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong(),
            width = intValue(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
            height = intValue(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)?.let { it.equals("yes", true) }
        )
    } catch (_: Exception) {
        VideoMetadata(null, null, null, null)
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
private fun LibraryScreen(
    sources: List<FolderSource>,
    videos: List<VideoEntry>,
    tags: List<TagEntity>,
    isScanning: Boolean,
    scannedCount: Int,
    scanError: String?,
    onAddFolder: () -> Unit,
    onRemoveFolder: (FolderSource) -> Unit,
    onRescan: () -> Unit,
    onCreateTag: (String) -> Unit,
    onRenameTag: (Long, String) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onEditTags: (Set<String>, Set<Long>, Boolean) -> Unit,
    onPlay: (List<VideoEntry>, Int) -> Unit
) {
    var selectedSource by remember { mutableStateOf<Uri?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(LibrarySort.NAME_ASC) }
    var layout by remember { mutableStateOf(LibraryLayout.GRID) }
    var showManageSources by remember { mutableStateOf(false) }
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
    var newTagName by remember { mutableStateOf("") }
    var tagError by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<TagEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TagEntity?>(null) }
    val activeTagFilter = selectedTagIds

    val displayedVideos = remember(videos, selectedSource, searchQuery, sort, activeTagFilter, requireAllTags,
        orientationFilter, audioFilter, resolutionFilter) {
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
            .filter { video -> video.height == null || max(video.width ?: 0, video.height) >= resolutionFilter.minHeight }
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

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Gallery", style = MaterialTheme.typography.headlineMedium)
                Text("Your local video library", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRescan, enabled = sources.isNotEmpty() && !isScanning) {
                Icon(Icons.Default.Refresh, contentDescription = "Rescan folders")
            }
            TextButton(onClick = { showManageSources = true }) { Text("Sources") }
            if (selectionMode) {
                TextButton(onClick = { showAssignTags = true }, enabled = selectedVideoUris.isNotEmpty()) {
                    Text("Tag (${selectedVideoUris.size})")
                }
                TextButton(onClick = { selectionMode = false; selectedVideoUris = emptySet() }) { Text("Done") }
            } else {
                TextButton(onClick = { showManageTags = true }) { Text("Tags") }
                TextButton(onClick = { selectionMode = true; selectedVideoUris = emptySet() }) { Text("Select") }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selectedSource == null, onClick = { selectedSource = null }, label = { Text("All folders") })
            sources.forEach { source ->
                FilterChip(
                    selected = selectedSource == source.uri,
                    onClick = { selectedSource = source.uri },
                    label = { Text(source.name, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { requireAllTags = !requireAllTags }) {
                    Text(if (requireAllTags) "ALL" else "ANY")
                }
                tags.forEach { tag ->
                    FilterChip(
                        selected = tag.id in activeTagFilter,
                        onClick = { selectedTagIds = if (tag.id in selectedTagIds) selectedTagIds - tag.id else selectedTagIds + tag.id },
                        label = { Text(tag.name, maxLines = 1) }
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Tune, contentDescription = "Video filters", tint = MaterialTheme.colorScheme.primary)
            listOf(OrientationFilter.ANY, OrientationFilter.PORTRAIT, OrientationFilter.LANDSCAPE, OrientationFilter.SQUARE).forEach { option ->
                FilterChip(selected = orientationFilter == option, onClick = { orientationFilter = option },
                    label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(AudioFilter.ANY, AudioFilter.WITH_AUDIO, AudioFilter.WITHOUT_AUDIO).forEach { option ->
                FilterChip(selected = audioFilter == option, onClick = { audioFilter = option }, label = {
                    Text(when (option) { AudioFilter.ANY -> "Any audio"; AudioFilter.WITH_AUDIO -> "With audio"; AudioFilter.WITHOUT_AUDIO -> "No audio" })
                })
            }
            listOf(ResolutionFilter.ANY, ResolutionFilter.HD, ResolutionFilter.FULL_HD, ResolutionFilter.UHD).forEach { option ->
                FilterChip(selected = resolutionFilter == option, onClick = { resolutionFilter = option }, label = {
                    Text(when(option) { ResolutionFilter.ANY -> "Any size"; ResolutionFilter.HD -> "720p+"; ResolutionFilter.FULL_HD -> "1080p+"; ResolutionFilter.UHD -> "4K+" })
                })
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Search filenames") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )
            Box {
                TextButton(onClick = { showSortMenu = true }) { Text("Sort") }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    LibrarySort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { sort = option; showSortMenu = false },
                            leadingIcon = if (sort == option) ({ Text("✓") }) else null
                        )
                    }
                }
            }
            IconButton(onClick = { layout = if (layout == LibraryLayout.GRID) LibraryLayout.LIST else LibraryLayout.GRID }) {
                Icon(
                    if (layout == LibraryLayout.GRID) Icons.Default.List else Icons.Default.GridView,
                    contentDescription = if (layout == LibraryLayout.GRID) "Switch to list view" else "Switch to grid view"
                )
            }
        }

        if (isScanning) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Scanning folders… $scannedCount videos found", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        scanError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${displayedVideos.size} videos", style = MaterialTheme.typography.labelLarge)
            Text(sort.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))

        if (displayedVideos.isEmpty()) {
            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(42.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(if (sources.isEmpty()) "Add a folder to start your library." else "No videos match this view.")
                if (sources.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onAddFolder) { Text("Add video folder") }
                }
            }
        } else if (layout == LibraryLayout.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(displayedVideos, key = { it.uri.toString() }) { video ->
                    Card(Modifier.fillMaxWidth().clickable {
                        if (selectionMode) selectedVideoUris = if (video.uri.toString() in selectedVideoUris)
                            selectedVideoUris - video.uri.toString() else selectedVideoUris + video.uri.toString()
                        else onPlay(displayedVideos, displayedVideos.indexOf(video))
                    }, colors = CardDefaults.cardColors(containerColor = if (video.uri.toString() in selectedVideoUris)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Column {
                            VideoThumbnail(video, Modifier.fillMaxWidth().height(104.dp))
                            Column(Modifier.padding(10.dp)) {
                                Text(video.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                VideoTagLabels(video, tags)
                                TextButton(onClick = { selectedVideoUris = setOf(video.uri.toString()); showAssignTags = true },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                    Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(if (video.tagIds.isEmpty()) "Add tags" else "Edit tags", style = MaterialTheme.typography.labelSmall)
                                }
                                VideoMetadataLabel(video)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 16.dp)) {
                items(displayedVideos, key = { it.uri.toString() }) { video ->
                    Card(Modifier.fillMaxWidth().clickable {
                        if (selectionMode) selectedVideoUris = if (video.uri.toString() in selectedVideoUris)
                            selectedVideoUris - video.uri.toString() else selectedVideoUris + video.uri.toString()
                        else onPlay(displayedVideos, displayedVideos.indexOf(video))
                    }, colors = CardDefaults.cardColors(containerColor = if (video.uri.toString() in selectedVideoUris)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            VideoThumbnail(video, Modifier.size(width = 96.dp, height = 64.dp))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(video.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(video.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                VideoTagLabels(video, tags)
                                TextButton(onClick = { selectedVideoUris = setOf(video.uri.toString()); showAssignTags = true },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                    Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text("Edit tags", style = MaterialTheme.typography.labelSmall)
                                }
                                VideoMetadataLabel(video)
                            }
                            Text(formatBytes(video.size), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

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
                                TextButton(onClick = { renameTarget = tag; renameDraft = tag.name }) { Text("Rename") }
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

    renameTarget?.let { tag ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename tag") },
            text = { OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val normalized = renameDraft.trim()
                    if (normalized.isNotEmpty() && tags.none { it.id != tag.id && it.name.equals(normalized, true) }) {
                        onRenameTag(tag.id, normalized)
                        renameTarget = null
                    } else tagError = "Enter a unique tag name."
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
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
private fun VideoMetadataLabel(video: VideoEntry) {
    val resolution = if (video.width != null && video.height != null) "${max(video.width, video.height)}p" else null
    val orientation = when {
        video.width == null || video.height == null -> null
        video.height > video.width -> "Portrait"
        video.width > video.height -> "Landscape"
        else -> "Square"
    }
    val duration = video.durationMs?.let { ms -> "%d:%02d".format(ms / 60000, (ms / 1000) % 60) }
    val labels = listOfNotNull(resolution, orientation, duration, video.hasAudio?.let { if (it) "Audio" else "Silent" })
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
                            retriever.setDataSource(context, video.uri)
                            retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        } finally { retriever.release() }
                    }.getOrNull())?.also { ThumbnailCache.put(key, it) }
                }
            }
        }
    }
    Box(modifier.background(Color(0xFF292932)), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFFB5A2E8),
                modifier = Modifier.size(32.dp))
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
    startIndex: Int,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }
    val savedPositions = remember { mutableStateMapOf<String, Long>() }

    val player = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = true } }

    fun loadVideo(index: Int) {
        if (index !in videos.indices) return
        if (player.currentMediaItem != null && currentIndex in videos.indices && player.playbackState != Player.STATE_ENDED) {
            savedPositions[videos[currentIndex].uri.toString()] = player.currentPosition.coerceAtLeast(0L)
        }
        currentIndex = index
        val video = videos[index]
        player.setMediaItem(MediaItem.fromUri(video.uri))
        player.prepare()
        player.seekTo(savedPositions[video.uri.toString()] ?: 0L)
        player.playWhenReady = true
        controlsVisible = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (currentIndex < videos.lastIndex) {
                        savedPositions[videos[currentIndex].uri.toString()] = 0L
                        loadVideo(currentIndex + 1)
                    } else controlsVisible = true
                }
            }
        }
        player.addListener(listener)
        loadVideo(startIndex)
        onDispose {
            if (currentIndex in videos.indices) savedPositions[videos[currentIndex].uri.toString()] = player.currentPosition
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) { delay(3500); controlsVisible = false }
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
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setPlayer(player)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            } },
            update = { it.player = player }
        )
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { controlsVisible = !controlsVisible }) })
        if (controlsVisible) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Text(videos.getOrNull(currentIndex)?.name.orEmpty(), color = Color.White, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
                Slider(value = seekValue.coerceIn(0f, 1f), onValueChange = { seekValue = it; isSeeking = true },
                    onValueChangeFinished = { if (duration > 0) player.seekTo((seekValue * duration).toLong()); isSeeking = false },
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(if (isSeeking) (seekValue * duration).toLong() else position), color = Color.White,
                        style = MaterialTheme.typography.labelMedium)
                    Text(formatTime(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}
