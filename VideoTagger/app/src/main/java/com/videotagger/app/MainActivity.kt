package com.videotagger.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.delay
import kotlin.math.max

private data class VideoEntry(val name: String, val uri: Uri)

class MainActivity : ComponentActivity() {
    private var selectedTree by mutableStateOf<Uri?>(null)
    private var videoItems by mutableStateOf<List<VideoEntry>>(emptyList())
    private var sourceName by mutableStateOf("No folder selected")
    private var playingIndex by mutableIntStateOf(-1)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            selectedTree = uri
            sourceName = DocumentFile.fromTreeUri(this, uri)?.name ?: "Selected folder"
            scanVideos()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFB39DDB), background = Color(0xFF101014), surface = Color(0xFF1B1B22)
            )) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (playingIndex in videoItems.indices) {
                        InAppVideoPlayer(
                            videos = videoItems,
                            startIndex = playingIndex,
                            onClose = { playingIndex = -1 }
                        )
                    } else {
                        LibraryScreen(
                            sourceName = sourceName,
                            videos = videoItems,
                            canRescan = selectedTree != null,
                            onAddFolder = { folderPicker.launch(null) },
                            onRescan = { scanVideos() },
                            onPlay = { index -> playingIndex = index }
                        )
                    }
                }
            }
        }
    }

    private fun scanVideos() {
        val tree = selectedTree ?: return
        val root = DocumentFile.fromTreeUri(this, tree) ?: return
        val found = mutableListOf<VideoEntry>()
        fun walk(folder: DocumentFile) {
            folder.listFiles().forEach { file ->
                if (file.isDirectory) walk(file)
                else if (file.isFile && (file.type?.startsWith("video/") == true ||
                    file.name?.substringAfterLast('.', "")?.lowercase()?.let {
                        it in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts")
                    } == true)) {
                    found += VideoEntry(file.name ?: "Unnamed video", file.uri)
                }
            }
        }
        walk(root)
        videoItems = found.sortedBy { it.name.lowercase() }
    }
}

@Composable
private fun LibraryScreen(
    sourceName: String,
    videos: List<VideoEntry>,
    canRescan: Boolean,
    onAddFolder: () -> Unit,
    onRescan: () -> Unit,
    onPlay: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("VideoTagger", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text("Your local video library", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Folder, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(sourceName, style = MaterialTheme.typography.titleMedium)
                Text("${videos.size} videos found", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onRescan, enabled = canRescan) {
                Icon(Icons.Default.Refresh, contentDescription = "Rescan")
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onAddFolder, modifier = Modifier.fillMaxWidth()) { Text("Add video folder") }
        Spacer(Modifier.height(18.dp))
        if (videos.isEmpty()) {
            Text("Choose a folder containing videos to start.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(videos) { video ->
                    val index = videos.indexOf(video)
                    Card(Modifier.fillMaxWidth().clickable { onPlay(index) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("▶", color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(video.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Prototype build · Local folder access", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    fun loadVideo(index: Int) {
        if (index !in videos.indices) return
        if (player.currentMediaItem != null && currentIndex in videos.indices &&
            player.playbackState != Player.STATE_ENDED) {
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
                    } else {
                        controlsVisible = true
                    }
                }
            }
        }
        player.addListener(listener)
        loadVideo(startIndex)
        onDispose {
            if (currentIndex in videos.indices) {
                savedPositions[videos[currentIndex].uri.toString()] = player.currentPosition
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(3500)
            controlsVisible = false
        }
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
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setPlayer(player)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { it.player = player }
        )
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures(onTap = { controlsVisible = !controlsVisible })
            }
        )
        if (controlsVisible) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    videos.getOrNull(currentIndex)?.name.orEmpty(),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (currentIndex > 0) loadVideo(currentIndex - 1) }, enabled = currentIndex > 0) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous video", tint = Color.White,
                        modifier = Modifier.size(42.dp))
                }
                Spacer(Modifier.width(28.dp))
                FilledIconButton(
                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                    modifier = Modifier.size(68.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White)
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(Modifier.width(28.dp))
                IconButton(onClick = { if (currentIndex < videos.lastIndex) loadVideo(currentIndex + 1) },
                    enabled = currentIndex < videos.lastIndex) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next video", tint = Color.White,
                        modifier = Modifier.size(42.dp))
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Slider(
                    value = seekValue.coerceIn(0f, 1f),
                    onValueChange = { seekValue = it; isSeeking = true },
                    onValueChangeFinished = {
                        if (duration > 0) player.seekTo((seekValue * duration).toLong())
                        isSeeking = false
                    },
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f))
                )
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
