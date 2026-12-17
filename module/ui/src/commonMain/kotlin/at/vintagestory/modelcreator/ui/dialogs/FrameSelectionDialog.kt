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
import at.vintagestory.modelcreator.edit.insertKeyFrame
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * Duplicates the current animation frame to a chosen target frame number.
 *
 * @param AppState appState The shell state holding the session and status line.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun FrameSelectionDialog(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	val session = appState.session
	val initialFrame = session.selection.currentFrame
	val selectedAnimation = session.selection.selectedAnimationId?.let { animationId -> session.document.findAnimation(animationId) }
	val defaultTarget =
		if (selectedAnimation?.keyFrameAt(initialFrame) != null) {
			initialFrame + 1
		} else {
			initialFrame
		}
	var frameText by remember { mutableStateOf(defaultTarget.toString()) }
	val colors = LocalEditorUiColors.current

	DialogSurface(title = UiStrings.dialogFrameSelectionTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(
			text = UiStrings.dialogFrameSelectionLabel,
			style = LocalEditorTypography.current.bodyMedium,
			color = colors.text,
		)
		TextField(
			value = frameText,
			onValueChange = { frameText = it },
			modifier = Modifier.fillMaxWidth(),
		)
		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogDuplicate,
				onClick = {
					val targetFrame = frameText.trim().toIntOrNull()

					if (targetFrame == null || targetFrame < 0) {
						appState.reportDialogError(UiStrings.dialogFrameSelectionNegative)

						return@Button
					}

					val animationId = session.selection.selectedAnimationId

					if (animationId == null) {
						appState.reportDialogError(UiStrings.statusOperationNotAvailable)

						return@Button
					}

					val animation = session.document.findAnimation(animationId)

					if (animation == null || animation.keyFrameAt(targetFrame) != null) {
						appState.reportDialogError(UiStrings.dialogFrameSelectionExists)

						return@Button
					}

					val sourceFrame = session.computeAnimationFrames(animationId)?.allFrames?.getOrNull(initialFrame)

					if (sourceFrame == null) {
						appState.reportDialogError(UiStrings.statusOperationNotAvailable)

						return@Button
					}

					session.updateAnimation(animationId) { current ->
						current.insertKeyFrame(sourceFrame.copy(frameNumber = targetFrame, isKeyFrame = true))
					}
					onDismiss()
				},
			)
		}
	}
}