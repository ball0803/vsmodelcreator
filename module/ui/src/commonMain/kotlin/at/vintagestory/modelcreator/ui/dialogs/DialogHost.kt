package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.animations.AnimationSelector
import at.vintagestory.modelcreator.ui.settings.SettingsWindow
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.UiDialog
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.texture.TextureDialog
import at.vintagestory.modelcreator.ui.widgets.EditorButton
import at.vintagestory.modelcreator.ui.widgets.EditorText

/**
 * Renders whichever dialog the shell state currently has open.
 *
 * @param AppState appState The shell state holding the dialog stack.
 * @param Modifier modifier The modifier applied to the dialog host.
 */
@Composable
fun DialogHost(appState: AppState, modifier: Modifier = Modifier) {
	val currentDialog by appState.dialog.collectAsState()
	val activeDialog = currentDialog ?: return
	val onDismiss: () -> Unit = { appState.dismissDialog() }

	when (val target = activeDialog) {
		UiDialog.Controls -> {
			ControlsDialog(onDismiss = onDismiss, modifier = modifier)
		}

		is UiDialog.ConfirmExit -> {
			DialogSurface(title = UiStrings.dialogConfirmExitTitle, onDismiss = onDismiss, modifier = modifier) {
				EditorText(text = UiStrings.dialogConfirmExitMessage)
				DialogButtonRow {
					EditorButton(label = UiStrings.dialogCancel, onClick = onDismiss)
					Spacer(Modifier.width(4.dp))
					EditorButton(
						label = UiStrings.dialogConfirmExitDiscard,
						onClick = {
							onDismiss()
							target.pendingExit()
						},
					)
				}
			}
		}

		UiDialog.Credits -> {
			CreditsDialog(
				onDismiss = onDismiss,
				onOpenUrl = { url -> appState.urlLauncher.openUrl(url) },
				modifier = modifier,
			)
		}

		UiDialog.ElementTreeHeight -> {
			ElementTreeHeightDialog(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		UiDialog.FrameSelection -> {
			FrameSelectionDialog(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		UiDialog.ImgurClientId -> {
			ImgurClientIdDialog(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		UiDialog.Resize -> {
			ResizeDialog(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		UiDialog.Settings -> {
			SettingsWindow(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		is UiDialog.StepParent -> {
			StepParentSelectionDialog(
				appState = appState,
				elementId = target.elementId,
				onDismiss = onDismiss,
				modifier = modifier,
			)
		}

		UiDialog.TextureSize -> {
			TextureSizeDialog(appState = appState, onDismiss = onDismiss, modifier = modifier)
		}

		UiDialog.TextureChooser -> {
			DialogSurface(title = UiStrings.dialogTextureChooserTitle, onDismiss = onDismiss, modifier = modifier) {
				TextureDialog(session = appState.session, appState = appState)

				DialogButtonRow {
					EditorButton(label = UiStrings.dialogClose, onClick = onDismiss)
				}
			}
		}

		UiDialog.AnimationSelector -> {
			DialogSurface(title = UiStrings.dialogAnimationSelectorTitle, onDismiss = onDismiss, modifier = modifier) {
				AnimationSelector(session = appState.session, appState = appState)

				DialogButtonRow {
					EditorButton(label = UiStrings.dialogClose, onClick = onDismiss)
				}
			}
		}
	}
}