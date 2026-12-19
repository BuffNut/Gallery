package com.videotagger.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.videotagger.app.data.PlayerPreferencesEntity
import org.json.JSONArray
import org.json.JSONObject

/** One video the switch button can change the player to. */
internal data class SwitchSource(val uri: String)

/**
 * The switch button's own list and protection settings. They are kept apart from the main Smart Protection settings,
 * so a switched video can be protected differently (or not at all).
 */
internal data class SwitchSettings(
    val sources: List<SwitchSource> = emptyList(),
    val protectionEnabled: Boolean = false,
    val censorStyle: String = "SOLID",
    /** LEFT_MIDDLE or LEFT_HIGH: both on the left edge, where no player button sits. */
    val position: String = "LEFT_MIDDLE",
    /** How long the button stays on screen after a tap. */
    val visibleSeconds: Int = 3,
    /** LINEAR (list order), RANDOM, or SINGLE (always the first item). */
    val order: String = "LINEAR",
) {
    /** The index a tap moves to. [current] is -1 when the original video is playing. */
    fun nextIndex(current: Int): Int {
        val count = sources.size
        if (count == 0) return -1
        return when (order) {
            "SINGLE" -> 0
            "RANDOM" -> if (count == 1) 0 else (0 until count).filter { it != current }.random()
            else -> if (current < 0) 0 else (current + 1) % count
        }
    }
}

private val SWITCH_ORDERS = listOf("LINEAR" to "In order", "RANDOM" to "Random", "SINGLE" to "Single")

private val SWITCH_VISIBLE_SECONDS = listOf(2, 3, 5, 10)
private val SWITCH_POSITIONS = listOf("LEFT_MIDDLE" to "Left, middle", "LEFT_HIGH" to "Left, higher")

/** Positions on the left edge. The right edge holds the control rail and the top and bottom rows hold other buttons. */
internal fun SwitchSettings.buttonAlignment(): Alignment = when (position) {
    "LEFT_HIGH" -> BiasAlignment(-1f, -0.4f)
    else -> BiasAlignment(-1f, 0f)
}

private val SWITCH_CENSOR_STYLES = listOf("SOLID" to "Solid", "BLUR" to "Blur", "PIXELATE" to "Pixelate")

/** Stores the switch settings as JSON in its own preferences file. Every access is guarded: a failure means defaults. */
internal object SwitchSourceStore {
    private const val PREFS = "switch_sources"
    private const val KEY = "settings"

    fun load(context: Context): SwitchSettings = try {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw == null) SwitchSettings() else {
            val json = JSONObject(raw)
            val array = json.optJSONArray("sources") ?: JSONArray()
            SwitchSettings(
                sources = (0 until array.length()).mapNotNull { index ->
                    array.optString(index).takeIf { it.isNotBlank() }?.let { SwitchSource(it) }
                },
                protectionEnabled = json.optBoolean("protectionEnabled", false),
                censorStyle = json.optString("censorStyle", "SOLID").takeIf { style -> SWITCH_CENSOR_STYLES.any { it.first == style } } ?: "SOLID",
                position = json.optString("position", "LEFT_MIDDLE").takeIf { p -> SWITCH_POSITIONS.any { it.first == p } } ?: "LEFT_MIDDLE",
                visibleSeconds = json.optInt("visibleSeconds", 3).takeIf { it in SWITCH_VISIBLE_SECONDS } ?: 3,
                order = json.optString("order", "LINEAR").takeIf { o -> SWITCH_ORDERS.any { it.first == o } } ?: "LINEAR",
            )
        }
    } catch (_: Exception) {
        SwitchSettings()
    }

    fun save(context: Context, settings: SwitchSettings) {
        runCatching {
            val array = JSONArray()
            settings.sources.forEach { array.put(it.uri) }
            val json = JSONObject()
                .put("sources", array)
                .put("protectionEnabled", settings.protectionEnabled)
                .put("censorStyle", settings.censorStyle)
                .put("position", settings.position)
                .put("visibleSeconds", settings.visibleSeconds)
                .put("order", settings.order)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.toString()).apply()
        }
    }
}

/**
 * The player's Smart Protection settings with the switch's own protection applied. Used only while a switched video
 * is playing; the main settings are never changed.
 */
internal fun PlayerPreferencesEntity.withSwitchProtection(settings: SwitchSettings): PlayerPreferencesEntity =
    copy(smartProtectionEnabled = settings.protectionEnabled, smartProtectionCensorStyle = settings.censorStyle)

/** The semi-transparent button in the top-left corner of a player. A tap moves to the next switch video; a long press returns to the original. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwitchSourceButton(
    switched: Boolean,
    enabled: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .combinedClickable(enabled = enabled, onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (switched) "Switch ▸" else "Switch",
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private fun switchDisplayName(uri: String): String = Uri.parse(uri).lastPathSegment?.substringAfterLast('/') ?: uri

/** Dialog to choose the switch videos, their order, and the switch's own protection. */
@Composable
internal fun SwitchSourceEditor(
    initial: SwitchSettings,
    onSave: (SwitchSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var sources by remember { mutableStateOf(initial.sources) }
    var protectionEnabled by remember { mutableStateOf(initial.protectionEnabled) }
    var censorStyle by remember { mutableStateOf(initial.censorStyle) }
    var position by remember { mutableStateOf(initial.position) }
    var visibleSeconds by remember { mutableIntStateOf(initial.visibleSeconds) }
    var order by remember { mutableStateOf(initial.order) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            val added = uris.map { it.toString() }.filter { uri -> sources.none { it.uri == uri } }.map { SwitchSource(it) }
            sources = sources + added
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch videos") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                if (sources.isEmpty()) Text("No switch videos yet. Add some below.")
                sources.forEachIndexed { index, source ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${index + 1}. ${switchDisplayName(source.uri)}",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = {
                            if (index > 0) sources = sources.toMutableList().apply { add(index - 1, removeAt(index)) }
                        }) { Text("Up") }
                        TextButton(onClick = { sources = sources.filterIndexed { i, _ -> i != index } }) { Text("Remove") }
                    }
                }
                TextButton(onClick = { picker.launch(arrayOf("video/*")) }) { Text("Add videos") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Protect switched video", modifier = Modifier.weight(1f))
                    Switch(checked = protectionEnabled, onCheckedChange = { protectionEnabled = it })
                }
                Text("Play order", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SWITCH_ORDERS.forEach { (value, label) ->
                            TextButton(onClick = { order = value }) { Text(if (value == order) "$label ✓" else label) }
                        }
                    }
                Text("Button position", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SWITCH_POSITIONS.forEach { (value, label) ->
                            TextButton(onClick = { position = value }) { Text(if (value == position) "$label ✓" else label) }
                        }
                    }
                Text("Button stays visible after a tap", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SWITCH_VISIBLE_SECONDS.forEach { seconds ->
                            TextButton(onClick = { visibleSeconds = seconds }) { Text(if (seconds == visibleSeconds) "${seconds}s ✓" else "${seconds}s") }
                        }
                    }
                if (protectionEnabled) {
                    Text("Censor style", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SWITCH_CENSOR_STYLES.forEach { (style, label) ->
                            TextButton(onClick = { censorStyle = style }) {
                                Text(if (style == censorStyle) "$label ✓" else label)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(initial.copy(sources = sources, protectionEnabled = protectionEnabled, censorStyle = censorStyle,
                    position = position, visibleSeconds = visibleSeconds, order = order))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
