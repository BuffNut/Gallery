package com.videotagger.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Appearance palette picker: one card per complete palette, each with a live preview of its own
 * background, surfaces, text and accent. The preview follows the AMOLED setting, so it shows what
 * the user will actually get.
 */
@Composable
fun PaletteSelector(selected: String, amoledBlack: Boolean, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GalleryPalettes.forEach { base ->
            val palette = if (amoledBlack) base.amoled() else base
            val isSelected = base.id == selected
            Surface(
                onClick = { onSelect(base.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) palette.accent else palette.border),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(base.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                color = palette.text)
                            Text(base.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        if (isSelected) Box(Modifier.size(26.dp).background(palette.accent, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = palette.onAccent,
                                modifier = Modifier.size(16.dp))
                        }
                    }
                    PalettePreview(palette)
                }
            }
        }
    }
}

@Composable
private fun PalettePreview(p: GalleryPalette) {
    Surface(Modifier.fillMaxWidth().height(104.dp), shape = RoundedCornerShape(14.dp), color = p.background,
        border = BorderStroke(1.dp, p.border)) {
        Row(Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Card with a title line and a secondary line.
                Column(Modifier.fillMaxWidth().weight(1f).background(p.card, RoundedCornerShape(10.dp)).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.fillMaxWidth(0.7f).height(6.dp).background(p.text, CircleShape))
                    Box(Modifier.fillMaxWidth(0.45f).height(4.dp).background(p.textSecondary, CircleShape))
                }
                // Elevated surface with a muted line.
                Column(Modifier.fillMaxWidth().weight(1f).background(p.elevated, RoundedCornerShape(10.dp)).padding(8.dp),
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth(0.3f).height(4.dp).background(p.textMuted, CircleShape))
                }
            }
            Column(Modifier.width(78.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f).background(p.accent, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) {
                    Text("Aa", style = MaterialTheme.typography.labelLarge, color = p.onAccent)
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(p.accentContainer, RoundedCornerShape(10.dp)))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(p.success)
                    StatusDot(p.warning)
                    StatusDot(p.error)
                }
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(Modifier.size(8.dp).background(color, CircleShape))
}
