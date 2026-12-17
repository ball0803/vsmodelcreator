package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.CloseButton
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * The common in-shell modal frame for dialogs: a full-window scrim with a centered card carrying a
 * title bar, close button, and the dialog body.
 *
 * @param String title The dialog title.
 * @param Function onDismiss Called when the dialog is dismissed from outside.
 * @param Modifier modifier The modifier applied to the dialog card.
 * @param Boolean scrollable Whether the dialog body scrolls vertically.
 * @param Function content The dialog body.
 */
@Composable
fun DialogSurface(
	title: String,
	onDismiss: () -> Unit,
	modifier: Modifier = Modifier,
	scrollable: Boolean = false,
	content: @Composable () -> Unit,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val shapes = LocalEditorShapes.current
	val scrollState = rememberScrollState()
	val bodyModifier = if (scrollable) Modifier.verticalScroll(scrollState) else Modifier

	Box(
		modifier =
			Modifier
				.fillMaxSize()
				.background(colors.overlayScrim)
				.pointerInput(Unit) { detectTapGestures { onDismiss() } },
		contentAlignment = Alignment.Center,
	) {
		Surface(
			modifier =
				modifier
					.fillMaxWidth(0.9f)
					.widthIn(min = 280.dp, max = 720.dp)
					.heightIn(max = 640.dp)
					.pointerInput(Unit) { detectTapGestures {} },
			color = colors.panelBackground,
			shape = shapes.medium,
			border = BorderStroke(1.dp, colors.panelBorder),
			shadowElevation = 8.dp,
		) {
			Column(modifier = Modifier.fillMaxWidth()) {
				Row(
					modifier =
						Modifier
							.fillMaxWidth()
							.background(colors.headerBackground)
							.padding(horizontal = 16.dp, vertical = 10.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					Text(
						text = title,
						style = typography.titleSmall,
						modifier = Modifier.weight(1f),
					)
					CloseButton(onClick = onDismiss, contentDescription = UiStrings.localized("dialog.close"))
				}
				Divider()
				Column(
					modifier =
						Modifier
							.fillMaxWidth()
							.weight(1f, fill = false)
							.then(bodyModifier)
							.padding(16.dp),
				) {
					content()
				}
			}
		}
	}
}

/**
 * Draws a right-aligned row of dialog action buttons.
 *
 * @param Modifier modifier The modifier applied to the row.
 * @param Function content The buttons to place in the row.
 */
@Composable
fun DialogButtonRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
	Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
		content()
	}
}