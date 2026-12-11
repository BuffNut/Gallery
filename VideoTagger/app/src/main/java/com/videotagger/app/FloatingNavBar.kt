package com.videotagger.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One destination of the floating bar. A disabled item is greyed out and ignores taps. */
data class FloatingNavItem(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
)

private val BarHeight = 68.dp
private val CapsuleHeight = 52.dp
private val BarPadding = 8.dp
private val CapsuleIconSize = 20.dp
private val CapsuleGap = 6.dp
private val CapsuleSidePadding = 14.dp
private val InactiveIconSize = 22.dp
/** Smallest room kept for each inactive item, so its icon is never covered by the capsule. */
private val MinInactiveSlot = 44.dp

/**
 * Floating, horizontally centred capsule navigation bar.
 *
 * Inactive destinations show only their icon. The active one shows icon and label inside a capsule
 * sized to that content. The active slot is exactly as wide as its capsule and the other slots share
 * the rest equally, so the capsule never covers a neighbouring icon. Changing [selectedIndex] slides
 * and resizes the capsule with a spring. [selectedIndex] = -1 hides it.
 * The bar sits above the system gesture area through [navigationBarsPadding].
 */
@Composable
fun FloatingNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().height(BarHeight),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = BarPadding)) {
                val count = items.size
                val density = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val labelStyle = MaterialTheme.typography.labelLarge
                val barWidth = maxWidth
                val shownIndex = selectedIndex.coerceIn(0, items.lastIndex)

                // Capsule width per item: icon + gap + label + side padding. Capped so every other item keeps its slot.
                val maxCapsule: Dp = (barWidth - MinInactiveSlot * (count - 1)).coerceAtLeast(CapsuleIconSize)
                val capsuleWidths: List<Dp> = items.map { item ->
                    val textWidth = with(density) { measurer.measure(item.label, labelStyle).size.width.toDp() }
                    (CapsuleIconSize + CapsuleGap + textWidth + CapsuleSidePadding * 2).coerceAtMost(maxCapsule)
                }

                // Measured slot widths (px) so the capsule can follow the selected slot.
                val slotW = remember(count) { List(count) { mutableFloatStateOf(0f) } }

                val motion = spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                val selectedCapsule = capsuleWidths[shownIndex]
                val selectedCapsulePx = with(density) { selectedCapsule.toPx() }
                // Slot edges are the sum of the measured widths before them, so no window-relative lookup is needed.
                val slotLeftPx = (0 until shownIndex).sumOf { slotW[it].floatValue.toDouble() }.toFloat()
                val targetLeftPx = slotLeftPx + (slotW[shownIndex].floatValue - selectedCapsulePx) / 2f
                val left by animateDpAsState(with(density) { targetLeftPx.toDp() }, motion, label = "navCapsuleLeft")
                val capsuleWidth by animateDpAsState(selectedCapsule, motion, label = "navCapsuleWidth")
                val capsuleAlpha by animateFloatAsState(if (selectedIndex >= 0) 1f else 0f, label = "navCapsuleAlpha")

                // Slots: icons only. The selected slot's icon is hidden because the capsule shows it.
                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        // Active slot gets the capsule's width; inactive slots split the remaining width equally.
                        val targetWeight = if (isSelected && barWidth > capsuleWidths[index]) {
                            (count - 1).toFloat() * (capsuleWidths[index] / (barWidth - capsuleWidths[index]))
                        } else 1f
                        val weight by animateFloatAsState(targetWeight, label = "navSlotWeight")
                        Box(
                            Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                                    slotW[index].floatValue = coords.size.width.toFloat()
                                }
                                .semantics {
                                    selected = isSelected
                                    contentDescription = item.label
                                }
                                .clickable(
                                    enabled = item.enabled,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                ) { onSelect(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.enabled) colors.onSurfaceVariant
                                else colors.onSurfaceVariant.copy(alpha = 0.38f),
                                modifier = Modifier.size(InactiveIconSize).alpha(if (isSelected) 0f else 1f),
                            )
                        }
                    }
                }

                // Active capsule, drawn over the slots. It has no pointer input, so taps reach the slot below.
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = left)
                        .width(capsuleWidth)
                        .height(CapsuleHeight)
                        .alpha(capsuleAlpha)
                        .background(colors.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = shownIndex,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "navCapsuleContent",
                    ) { index ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(
                                imageVector = items[index].icon,
                                contentDescription = null,
                                tint = colors.onPrimary,
                                modifier = Modifier.size(CapsuleIconSize),
                            )
                            Spacer(Modifier.width(CapsuleGap))
                            Text(
                                text = items[index].label,
                                style = labelStyle,
                                color = colors.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
