package com.videotagger.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile

private data class VideoEntry(val name: String, val uri: Uri)

class MainActivity : ComponentActivity() {
    private var selectedTree by mutableStateOf<Uri?>(null)
    private var videoItems by mutableStateOf<List<VideoEntry>>(emptyList())
    private var sourceName by mutableStateOf("No folder selected")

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
                                Text("${videoItems.size} videos found", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { scanVideos() }, enabled = selectedTree != null) {
                                Icon(Icons.Default.Refresh, contentDescription = "Rescan")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Add video folder")
                        }
                        Spacer(Modifier.height(18.dp))
                        if (videoItems.isEmpty()) {
                            Text("Choose a folder containing videos to start.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(videoItems) { video ->
                                    Card(Modifier.fillMaxWidth().clickable { openVideo(video.uri) }) {
                                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("▶", color = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(12.dp))
                                            Text(video.name, maxLines = 2)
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
                    file.name?.substringAfterLast('.', "")?.lowercase()?.let { it in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp") } == true)) {
                    found += VideoEntry(file.name ?: "Unnamed video", file.uri)
                }
            }
        }
        walk(root)
        videoItems = found.sortedBy { it.name.lowercase() }
    }

    private fun openVideo(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Play video"))
    }
}
