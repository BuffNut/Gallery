package com.videotagger.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** What happens when a video ends: play the next one, repeat it, or stop. */
internal enum class PlaybackEndAction { NEXT, REPEAT, STOP }

/** Stores the end-of-video action in its own preferences file. A failure means the default, play next. */
internal object PlaybackEndStore {
    private const val PREFS = "playback_end"
    private const val KEY = "action"

    fun load(context: Context): PlaybackEndAction = try {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        PlaybackEndAction.entries.firstOrNull { it.name == raw } ?: PlaybackEndAction.NEXT
    } catch (_: Exception) {
        PlaybackEndAction.NEXT
    }

    fun save(context: Context, action: PlaybackEndAction) {
        runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, action.name).apply() }
    }
}

/** The "When a video ends" choice on the Player settings page. */
@Composable
internal fun PlaybackEndSetting() {
    val context = LocalContext.current
    var action by remember { mutableStateOf(PlaybackEndStore.load(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("When a video ends", style = MaterialTheme.typography.titleSmall)
        Text("The repeat button in the player still repeats the current video when it is on.",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                PlaybackEndAction.NEXT to "Play next",
                PlaybackEndAction.REPEAT to "Repeat",
                PlaybackEndAction.STOP to "Stop",
            ).forEach { (value, label) ->
                TextButton(onClick = { action = value; PlaybackEndStore.save(context, value) }) {
                    Text(if (value == action) "$label ✓" else label)
                }
            }
        }
    }
}
