package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.Checkbox
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * The element tree resize dialog bound to the shell action boundary.
 *
 * @param AppState appState The shell state holding the session and status line.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun ResizeDialog(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	var scaleText by remember { mutableStateOf("1") }
	var scaleUv by remember { mutableStateOf(false) }
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	DialogSurface(title = UiStrings.dialogResizeTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(text = UiStrings.dialogResizeLabel, style = typography.bodyMedium, color = colors.text)
		Text(text = UiStrings.dialogResizeNote, style = typography.bodySmall, color = colors.textMuted)
		TextField(
			value = scaleText,
			onValueChange = { scaleText = it },
			modifier = Modifier.fillMaxWidth(),
		)
		Checkbox(
			checked = scaleUv,
			onCheckedChange = { scaleUv = it },
			label = UiStrings.dialogResizeScaleUv,
		)
		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogApply,
				onClick = {
					val multiplier = scaleText.trim().toFloatOrNull()

					if (multiplier != null && appState.resizeSelectedElement(multiplier, scaleUv)) {
						onDismiss()
					}
				},
			)
		}
	}
}