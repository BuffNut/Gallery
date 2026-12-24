package com.videotagger.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A "New tag" box with an Add button. Duplicate names (ignoring case) are refused. */
@Composable
internal fun NewTagField(existingNames: List<String>, onCreate: (String) -> Unit, modifier: Modifier = Modifier) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = null },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("New tag") },
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                val normalized = name.trim()
                when {
                    normalized.isEmpty() -> error = "Enter a tag name."
                    existingNames.any { it.equals(normalized, ignoreCase = true) } -> error = "That tag already exists."
                    else -> { onCreate(normalized); name = ""; error = null }
                }
            }) { Text("Add") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
