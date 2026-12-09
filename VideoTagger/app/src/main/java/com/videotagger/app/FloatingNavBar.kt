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
/** Width of the active capsule, relative to one slot: keeps a gap to the neighbouring icons. */
private const val ACTIVE_SLOT_FACTOR = 1.6f

/**
 * Floating, horizontally centred capsule navigation bar.
 *
 * Inactive destinations show only their icon. The active one shows icon and label inside a smaller,
 * vertically centred capsule nested in the bar. Changing [selectedIndex] slides and resizes that
 * capsule with a spring. [selectedIndex] = -1 hides it, for a screen that is not one of the items.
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
                val slot: Dp = maxWidth / items.size
                val activeWidth: Dp = slot * ACTIVE_SLOT_FACTOR
                val shownIndex = selectedIndex.coerceIn(0, items.lastIndex)

                // The capsule is centred on the selected slot and kept inside the bar.
                val targetLeft: Dp = (slot * (shownIndex + 0.5f) - activeWidth / 2)
                    .coerceIn(0.dp, maxWidth - activeWidth)
                val motion = spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                val left by animateDpAsState(targetLeft, motion, label = "navCapsuleLeft")
                val capsuleWidth by animateDpAsState(activeWidth, motion, label = "navCapsuleWidth")
                val capsuleAlpha by animateFloatAsState(if (selectedIndex >= 0) 1f else 0f, label = "navCapsuleAlpha")

                // Slots: icons only. The selected slot's icon is hidden because the capsule shows it.
                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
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
                                modifier = Modifier.size(22.dp).alpha(if (isSelected) 0f else 1f),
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
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = items[index].label,
                                style = MaterialTheme.typography.labelLarge,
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
