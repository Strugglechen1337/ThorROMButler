package dev.thor.rombutler.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.FilledTonalButton as MaterialFilledTonalButton
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton

/*
 * The app's buttons: Material 3 plus a clear frame while focused. Material
 * only tints a focused button, which is next to invisible when the app is
 * operated by gamepad. Touch never focuses a button, so nothing changes there.
 *
 * Always use these instead of the Material versions of the same name.
 */

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    MaterialButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        border = focusBorder(interactions),
        interactionSource = interactions,
        content = content,
    )
}

/** Secondary action: colored text and outline, so it does not look disabled. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val outline = if (enabled) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
    } else {
        ButtonDefaults.outlinedButtonBorder(enabled = false)
    }
    MaterialOutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        border = focusBorder(interactions) ?: outline,
        interactionSource = interactions,
        content = content,
    )
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    MaterialFilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        border = focusBorder(interactions),
        interactionSource = interactions,
        content = content,
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    MaterialTextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        border = focusBorder(interactions),
        interactionSource = interactions,
        content = content,
    )
}

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val frame by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent,
        label = "iconFocus",
    )
    MaterialIconButton(
        onClick = onClick,
        modifier = modifier.border(FOCUS_WIDTH, frame, CircleShape),
        enabled = enabled,
        interactionSource = interactions,
        content = content,
    )
}

/** Light frame that stands out on colored and on dark buttons, or null. */
@Composable
private fun focusBorder(interactions: MutableInteractionSource): BorderStroke? {
    val focused by interactions.collectIsFocusedAsState()
    return if (focused) BorderStroke(FOCUS_WIDTH, MaterialTheme.colorScheme.onSurface) else null
}

private val FOCUS_WIDTH = 3.dp
