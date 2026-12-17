package at.vintagestory.modelcreator.ui.kit.field

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * A compact checkbox row: a small box (accent-filled with a checkmark when on, neutral when off) plus a
 * label, the whole row toggling [onCheckedChange].  A disabled row ignores clicks and dims - it still
 * shows its stored state, so a setting gated behind another one reads as "remembered but inert".
 *
 * @param Boolean checked Current state.
 * @param Function onCheckedChange Toggle callback.
 * @param String label The row label.
 * @param KeyedFieldState keyState The keyed state to tint the box's border with.
 * @param Boolean enabled Whether the row accepts clicks; false renders it dimmed.
 * @param Modifier modifier Layout modifier applied to the row.
 */
@Composable
fun Checkbox(
	checked: Boolean,
	onCheckedChange: (Boolean) -> Unit,
	label: String,
	keyState: KeyedFieldState = KeyedFieldState.None,
	enabled: Boolean = true,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val boxFill =
		when {
			checked && enabled -> {
				colors.accent
			}

			checked -> {
				colors.controlBorder
			}

			else -> {
				colors.controlBackground
			}
		}
	// The keyed tint replaces the box's ordinary border, the way HexColorField does it - a checkbox is
	// small enough that a second mark beside it would be the louder signal, not the quieter one.
	val boxBorder = keyState.tint(colors) ?: colors.controlBorder
	val checkColor = colors.accentText
	val labelColor = if (enabled) colors.text else colors.textDisabled
	Row(
		modifier =
			modifier
				.fillMaxWidth()
				.height(22.dp)
				// NOT focusable, like SectionHeader: a toggle in transient chrome (the operation settings
				// strip) would otherwise carry focus out of the composition with it and strand the keyboard.
				.focusProperties { canFocus = false }
				.clickable(
					interactionSource = interaction,
					indication = null,
					enabled = enabled,
					onClick = { onCheckedChange(!checked) },
				)
				.padding(horizontal = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Canvas(modifier = Modifier.size(13.dp)) {
			val radius = CornerRadius(2.dp.toPx())
			drawRoundRect(color = boxFill, cornerRadius = radius)
			drawRoundRect(color = boxBorder, cornerRadius = radius, style = Stroke(1.dp.toPx()))

			if (checked) {
				val tick = Path()
				tick.moveTo(size.width * 0.22f, size.height * 0.52f)
				tick.lineTo(size.width * 0.42f, size.height * 0.72f)
				tick.lineTo(size.width * 0.78f, size.height * 0.28f)
				drawPath(tick, color = checkColor, style = Stroke(1.6.dp.toPx()))
			}
		}
		Spacer(modifier = Modifier.width(6.dp))
		Text(text = label, style = LocalEditorTypography.current.labelMedium, color = labelColor)
	}
}

/**
 * A compact bordered single-line text field wrapping Foundation's [BasicTextField].  The field follows
 * its external value and re-pins the caret to the end when the caller replaces the text out from under
 * it (a cleared search box, a reset), and it advertises focus with the accent border.
 *
 * @param String value The current text.
 * @param Function onValueChange Edit callback.
 * @param Modifier modifier Layout modifier.
 * @param String? placeholder Optional dimmed hint shown while the field is empty.
 * @param Function? trailing Optional control pinned inside the field's trailing edge (a clear affordance,
 *   a unit label).  It takes its width out of the text's, so it never overlaps the value.
 * @param Boolean enabled Whether the field accepts edits.
 * @param KeyedFieldState keyState The keyed state to tint the field's background fill with.
 */
@Composable
fun TextField(
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	placeholder: String? = null,
	trailing: (@Composable () -> Unit)? = null,
	enabled: Boolean = true,
	keyState: KeyedFieldState = KeyedFieldState.None,
) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val focusManager = LocalFocusManager.current
	var focused by remember { mutableStateOf(false) }
	// Held as a TextFieldValue so the caret and selection survive edits; the public API stays String-shaped,
	// and the caret is re-pinned to the end whenever the caller replaces the text out from under the field.
	var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }

	if (fieldValue.text != value) {
		fieldValue = TextFieldValue(value, TextRange(value.length))
	}

	val applyEdit: (TextFieldValue) -> Unit = { edited ->
		fieldValue = edited

		if (edited.text != value) {
			onValueChange(edited.text)
		}
	}
	val textColor = if (enabled) colors.text else colors.textDisabled
	val borderColor = if (focused) colors.accent else colors.controlBorder
	BasicTextField(
		value = fieldValue,
		onValueChange = applyEdit,
		enabled = enabled,
		textStyle = LocalEditorTypography.current.bodySmall.copy(color = textColor),
		singleLine = true,
		cursorBrush = SolidColor(textColor),
		modifier =
			modifier
				.clip(shapes.small)
				.background(colors.controlBackground)
				.background(keyState.backgroundTint(colors) ?: Color.Transparent, shapes.small)
				.border(1.dp, borderColor, shapes.small)
				.padding(horizontal = 6.dp, vertical = 4.dp)
				.onFocusChanged { focusState ->
					// hasFocus (not isFocused): BasicTextField focuses an internal child, so this node only
					// ever sees its subtree's focus.
					focused = focusState.hasFocus
				}.onKeyEvent { event ->
					if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
						focusManager.clearFocus()
						true
					} else {
						false
					}
				},
		decorationBox = { innerTextField ->
			Row(verticalAlignment = Alignment.CenterVertically) {
				// The weighted box IS the text viewport - BasicTextField scrolls the caret into THIS box - so
				// a trailing control takes its width out of the text's rather than sitting on top of it.  An
				// overlaid control would hide the caret exactly when the value outgrows the field.
				Box(modifier = Modifier.weight(1f)) {
					// Overlay the placeholder behind the field's own text so it disappears as soon as the user types.
					if (placeholder != null && value.isEmpty()) {
						Text(text = placeholder, style = LocalEditorTypography.current.bodySmall, color = colors.textMuted)
					}

					innerTextField()
				}

				if (trailing != null) {
					Spacer(modifier = Modifier.width(4.dp))
					trailing()
				}
			}
		},
	)
}