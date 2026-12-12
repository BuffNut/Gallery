package com.videotagger.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Appearance palette picker: a compact horizontal strip of small swatches with the palette name
 * underneath. About 3.5 tiles are visible at once so the strip reads as scrollable. The swatches
 * follow the AMOLED setting, so they show what the user will actually get.
 */
@Composable
fun PaletteSelector(selected: String, amoledBlack: Boolean, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = 10.dp
        // Show roughly three and a half tiles so the next one is clearly cut off and scrollable.
        val tileWidth = (maxWidth - gap * 3) / 3.5f
        LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
            items(GalleryPalettes, key = { it.id }) { base ->
                val palette = if (amoledBlack) base.amoled() else base
                val isSelected = base.id == selected
                Column(
                    Modifier.width(tileWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = { onSelect(base.id) },
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) palette.accent else palette.border),
                    ) {
                        PalettePreview(palette, isSelected)
                    }
                    Text(
                        base.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PalettePreview(p: GalleryPalette, isSelected: Boolean) {
    Box(Modifier.fillMaxSize().background(p.background).padding(7.dp)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Card with a title line and a secondary line.
                Column(Modifier.fillMaxWidth().weight(1f).background(p.card, RoundedCornerShape(6.dp)).padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.fillMaxWidth(0.7f).height(4.dp).background(p.text, CircleShape))
                    Box(Modifier.fillMaxWidth(0.45f).height(3.dp).background(p.textSecondary, CircleShape))
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(p.elevated, RoundedCornerShape(6.dp)))
            }
            Column(Modifier.width(24.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f).background(p.accent, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center) {
                    if (isSelected) Icon(Icons.Default.Check, contentDescription = "Selected", tint = p.onAccent,
                        modifier = Modifier.size(12.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(p.accentContainer, RoundedCornerShape(6.dp)))
            }
        }
    }
}
