package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.layout.Spacer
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
 * Edits and stores the Imgur client id used for screenshot uploads.
 *
 * @param AppState appState The shell state holding the settings store and pending upload action.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun ImgurClientIdDialog(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	var clientIdText by remember { mutableStateOf(appState.settings.value.imgurClientId.orEmpty()) }
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	DialogSurface(title = UiStrings.dialogImgurClientIdTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(
			text = UiStrings.dialogImgurClientIdNote,
			style = typography.bodySmall,
			color = colors.textMuted,
		)
		Spacer(Modifier.width(4.dp))
		Text(
			text = UiStrings.dialogImgurClientIdLabel,
			style = typography.bodyMedium,
			color = colors.text,
		)
		TextField(
			value = clientIdText,
			onValueChange = { value -> clientIdText = value },
			modifier = Modifier.width(420.dp),
		)
		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogImgurClientIdSave,
				onClick = {
					appState.applyImgurClientId(clientIdText)
					onDismiss()
				},
			)
		}
	}
}