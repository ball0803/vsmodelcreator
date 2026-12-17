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
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * Edits the element tree panel height and persists it in settings.
 *
 * @param AppState appState The shell state owning the settings and status line.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun ElementTreeHeightDialog(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	var heightText by remember { mutableStateOf(appState.settings.value.elementTreeHeight.toString()) }
	val colors = LocalEditorUiColors.current

	DialogSurface(title = UiStrings.dialogElementTreeHeightTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(
			text = UiStrings.dialogElementTreeHeightLabel,
			style = LocalEditorTypography.current.bodyMedium,
			color = colors.text,
		)
		TextField(
			value = heightText,
			onValueChange = { heightText = it },
			modifier = Modifier.fillMaxWidth(),
			placeholder = "240",
		)
		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogSave,
				onClick = {
					val parsed = heightText.trim().toIntOrNull()

					if (parsed != null) {
						appState.setElementTreeHeight(parsed)
						onDismiss()
					} else {
						appState.reportDialogError(UiStrings.dialogTextureSizeInvalidValues)
					}
				},
			)
		}
	}
}