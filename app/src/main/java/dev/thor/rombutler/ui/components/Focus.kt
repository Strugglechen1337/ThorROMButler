package dev.thor.rombutler.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Tints a clickable list row while a gamepad or keyboard has it focused. */
@Composable
fun Modifier.focusHighlight(): Modifier {
    var focused by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = if (focused) 0.25f else 0f)
    return onFocusChanged { focused = it.isFocused }.background(tint)
}

/**
 * Marks a scrolling list as the target of directional focus moves coming from
 * the app bars, and lets the focus return to the card it left.
 *
 * Lists fill the whole window behind both bars. Compose therefore does not see
 * them as lying between the bars and would jump from one bar to the other. The
 * bars point to [requester] explicitly via [listBelow] and [listAbove].
 */
fun Modifier.focusList(requester: FocusRequester): Modifier =
    focusRequester(requester).focusRestorer().focusGroup()

/** For the bar above a [focusList]; [requester] is null while it has no items. */
fun Modifier.listBelow(requester: FocusRequester?): Modifier =
    focusProperties { if (requester != null) down = requester }

/** For the bar below a [focusList]; [requester] is null while it has no items. */
fun Modifier.listAbove(requester: FocusRequester?): Modifier =
    focusProperties { if (requester != null) up = requester }

/**
 * Gamepad/D-pad support for cards: makes the element focusable so
 * hardware navigation can walk the lists (which auto-scroll to the
 * focused item) and highlights the focused card with a springy pop —
 * a slight scale-up plus a primary-colored frame that fades in instead
 * of snapping. Purely ADDITIVE — touch behavior is unchanged.
 */
@Composable
fun Modifier.thorFocusable(shape: Shape = MaterialTheme.shapes.medium): Modifier {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "focusScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        label = "focusBorder",
    )
    return this
        .onFocusChanged { focused = it.isFocused }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .border(width = 2.dp, color = borderColor, shape = shape)
        .focusable()
}
