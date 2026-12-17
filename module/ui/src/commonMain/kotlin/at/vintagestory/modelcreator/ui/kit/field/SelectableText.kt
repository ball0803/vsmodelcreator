package at.vintagestory.modelcreator.ui.kit.field

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * Text a user can select and copy, drawn like the kit's text: an alert's message, where a command to
 * paste into a terminal or an error to paste into a bug report is exactly what someone wants out of it.
 *
 * A read-only text field rather than Compose's SelectionContainer, so the selection is state this
 * composable holds.  The platform copy chord is the field's own; a caller inside the shell's modal key
 * ladder has to let that chord through.
 *
 * @param String text The text to show.
 * @param Modifier modifier Layout modifier.
 * @param TextStyle style The text style; its color defaults to the theme's text color, as the kit's Text does.
 */
@Composable
fun SelectableText(
	text: String,
	modifier: Modifier = Modifier,
	style: TextStyle = LocalEditorTypography.current.bodyMedium,
) {
	var value by remember(text) { mutableStateOf(TextFieldValue(text)) }
	val resolvedStyle = style.copy(color = style.color.takeOrElse { LocalEditorUiColors.current.text })
	// The text never changes here; only the selection does, from a drag, a double-click, or Select All.
	val keepSelection: (TextFieldValue) -> Unit = { edited -> value = value.copy(selection = edited.selection) }
	BasicTextField(
		value = value,
		onValueChange = keepSelection,
		readOnly = true,
		textStyle = resolvedStyle,
		cursorBrush = SolidColor(Color.Transparent),
		modifier = modifier,
	)
}