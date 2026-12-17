package at.vintagestory.modelcreator.ui.kit.button

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.theme.EditorUiColors
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * A small flat button: tight padding, small corners, hover-highlight and a darker fill while held (no
 * ripple).  [primary] fills with the accent; otherwise a neutral control fill.
 *
 * @param String label The button text.
 * @param Function onClick Click callback.
 * @param Modifier modifier Layout modifier.
 * @param Boolean primary Accent fill when true, neutral when false.
 * @param Boolean enabled When false the button rests on the neutral fill with a disabled label, shows no
 *   hover or press, and ignores clicks.
 * @param Function? onModifierClick Optional handler receiving the pointer's keyboard modifiers instead of
 *   [onClick]; a click with no reported pointer modifiers falls back to [onClick].
 */
@Composable
fun Button(
	label: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	primary: Boolean = true,
	enabled: Boolean = true,
	onModifierClick: ((PointerKeyboardModifiers) -> Unit)? = null,
) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val pressed by interaction.collectIsPressedAsState()
	val modifierState = remember { mutableStateOf<PointerKeyboardModifiers?>(null) }
	val fill = buttonFill(colors, primary, hovered, pressed, enabled)
	val labelColor = buttonLabelColor(colors, primary, enabled)

	Box(
		modifier =
			modifier
				.clip(shapes.small)
				.background(fill)
				// NOT focusable: a button can sit in chrome that leaves the composition after its click (a
				// Properties row when the selection moves on, a dialog closing), and a focused node leaving takes
				// focus with it, killing every shortcut until something focusable is clicked again.  The keyboard
				// belongs to the shell root.
				.focusProperties { canFocus = false }
				.then(if (onModifierClick != null) Modifier.trackPointerKeyboardModifiers(modifierState) else Modifier)
				.clickable(interactionSource = interaction, indication = null, enabled = enabled) {
					val modifierClick = onModifierClick
					val pointerModifiers = modifierState.value

					if (modifierClick != null && pointerModifiers != null) {
						modifierClick(pointerModifiers)
					} else {
						onClick()
					}
				}.padding(horizontal = 8.dp, vertical = 3.dp),
		contentAlignment = Alignment.Center,
	) {
		Text(
			text = label,
			style = LocalEditorTypography.current.labelMedium,
			color = labelColor,
		)
	}
}

/**
 * Resolves the flat button's fill from its variant and interaction state.  A disabled button ignores
 * hover and press; a press outranks a hover; a neutral button's hover stays the softer row wash.
 *
 * @param EditorUiColors colors The active color scheme.
 * @param Boolean primary Whether the button uses the accent variant.
 * @param Boolean hovered Whether the pointer is over the button.
 * @param Boolean pressed Whether the button is held down.
 * @param Boolean enabled Whether the button accepts input.
 * @return Color The resolved fill color.
 */
internal fun buttonFill(colors: EditorUiColors, primary: Boolean, hovered: Boolean, pressed: Boolean, enabled: Boolean): Color =
	when {
		!enabled -> {
			colors.controlBackground
		}

		primary && pressed -> {
			colors.accentPressed
		}

		primary && hovered -> {
			colors.accentHover
		}

		primary -> {
			colors.accent
		}

		pressed -> {
			colors.buttonPressed
		}

		hovered -> {
			colors.rowHover
		}

		else -> {
			colors.controlBackground
		}
	}

/**
 * Resolves the flat button's label color from its variant and enabled state.
 *
 * @param EditorUiColors colors The active color scheme.
 * @param Boolean primary Whether the button uses the accent variant.
 * @param Boolean enabled Whether the button accepts input.
 * @return Color The resolved label color.
 */
internal fun buttonLabelColor(colors: EditorUiColors, primary: Boolean, enabled: Boolean): Color =
	when {
		!enabled -> {
			colors.textDisabled
		}

		primary -> {
			colors.accentText
		}

		else -> {
			colors.text
		}
	}

/**
 * Records the keyboard modifiers carried by pointer events over a control without consuming them, so
 * the clickable beside it still receives its normal press and release.
 *
 * @param MutableState<PointerKeyboardModifiers?> modifiers The holder updated by pointer events.
 * @return Modifier The modifier with the pointer listener attached.
 */
private fun Modifier.trackPointerKeyboardModifiers(modifiers: MutableState<PointerKeyboardModifiers?>): Modifier =
	pointerInput(modifiers) {
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)
				modifiers.value = event.keyboardModifiers
			}
		}
	}