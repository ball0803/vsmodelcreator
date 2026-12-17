package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.SelectableText
import at.vintagestory.modelcreator.ui.strings.UiStrings

/**
 * The Quick Controls reference dialog listing mouse and keyboard gestures.
 *
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun ControlsDialog(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	DialogSurface(
		title = UiStrings.dialogQuickControlsTitle,
		onDismiss = onDismiss,
		modifier = modifier,
		scrollable = true,
	) {
		SelectableText(
			text = UiStrings.dialogControlsBody,
			modifier = Modifier.fillMaxWidth(),
		)

		Spacer(Modifier.width(4.dp))

		DialogButtonRow {
			Button(label = UiStrings.dialogClose, onClick = onDismiss)
		}
	}
}