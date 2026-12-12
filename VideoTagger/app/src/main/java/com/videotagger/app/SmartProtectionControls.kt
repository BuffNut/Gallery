package com.videotagger.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip

/**
 * Horizontal, left-to-right list of censor styles. Each card shows a small static preview of the
 * style, and the selected card has an accent border. The solid preview uses the selected censor color.
 */
@Composable
fun CensorStyleCarousel(
    selected: String,
    solidColor: Int,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = listOf(
        "SOLID" to "Solid",
        "BLUR" to "Blur",
        "PIXELATE" to "Pixelate",
        "CUSTOM_IMAGE" to "Custom image",
    )
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        styles.forEach { (style, title) ->
            val isSelected = selected == style
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .width(118.dp)
                    .clip(shape)
                    .border(1.dp, if (isSelected) colors.primary else colors.outlineVariant, shape)
                    .background(colors.surfaceVariant.copy(alpha = 0.5f))
                    .clickable(role = Role.RadioButton) { onSelect(style) }
                    .padding(8.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(LocalGalleryPalette.current.card)
                ) {
                    when (style) {
                        "SOLID" -> Box(
                            Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 14.dp)
                                .background(Color(solidColor))
                        )
                        "BLUR" -> Box(
                            Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 14.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        "PIXELATE" -> Canvas(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 14.dp)) {
                            drawPixelBlocks()
                        }
                        else -> Box(
                            Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 14.dp)
                                .border(1.dp, LocalGalleryPalette.current.textSecondary),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, tint = LocalGalleryPalette.current.textSecondary)
                        }
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) colors.primary else colors.onSurface,
                    modifier = Modifier.padding(top = 8.dp, start = 2.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Draws a checkered grid of blocks to represent pixelation. */
internal fun DrawScope.drawPixelBlocks() {
    val cell = 9.dp.toPx()
    val dark = Color(0xFF3A4A43)
    val light = Color(0xFF6F8A7D)
    var row = 0
    var y = 0f
    while (y < size.height) {
        var col = 0
        var x = 0f
        while (x < size.width) {
            drawRect(
                color = if ((row + col) % 2 == 0) light else dark,
                topLeft = Offset(x, y),
                size = Size(cell, cell),
            )
            x += cell
            col++
        }
        y += cell
        row++
    }
}
