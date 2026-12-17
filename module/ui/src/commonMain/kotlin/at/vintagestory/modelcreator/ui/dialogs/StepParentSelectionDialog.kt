package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * Chooses the step-parent element for one element from the document and the loaded backdrop.
 *
 * @param AppState appState The shell state holding the session and backdrop.
 * @param ElementId elementId The element whose step parent is being chosen.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun StepParentSelectionDialog(
	appState: AppState,
	elementId: ElementId,
	onDismiss: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val session = appState.session
	val candidates =
		remember(elementId, session.document, appState.backdrop.value) {
			val local = session.document.flattenElements()
			val external = appState.backdrop.value?.flattenElements().orEmpty()

			local + external
		}
	val element = session.document.findElement(elementId)
	var selectedId by remember { mutableStateOf(element?.stepParentId) }
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val listState = rememberLazyListState()

	DialogSurface(title = UiStrings.dialogStepParentTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(text = UiStrings.dialogStepParentLabel, style = typography.bodyMedium, color = colors.text)
		Text(text = UiStrings.dialogStepParentTooltip, style = typography.bodySmall, color = colors.textMuted)
		Spacer(Modifier.width(4.dp))

		Surface(
			modifier = Modifier.fillMaxWidth(),
			color = colors.panelBackground,
			shape = LocalEditorShapes.current.small,
			border = BorderStroke(1.dp, colors.panelBorder),
		) {
			Box(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
				LazyColumn(
					state = listState,
					modifier = Modifier.fillMaxWidth(),
				) {
					items(candidates, key = { candidate -> candidate.name.value + candidate.hashCode().toString() }) { candidate ->
						StepParentCandidateRow(
							label = candidate.name.value,
							selected = candidate.name == selectedId,
							onClick = { selectedId = candidate.name },
						)
					}
				}
				VerticalScrollbarOverlay(listState)
			}
		}

		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogRemoveStepParent,
				onClick = {
					session.clearStepParent(elementId)
					onDismiss()
				},
				primary = false,
			)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogApply,
				enabled = selectedId != null,
				onClick = {
					val target = selectedId

					if (target != null) {
						session.setStepParent(elementId, target)
					}

					onDismiss()
				},
			)
		}
	}
}

/**
 * Draws one selectable step-parent candidate row with selection and hover highlights.
 *
 * @param String label The candidate element name.
 * @param Boolean selected Whether the candidate is selected.
 * @param Function onClick Called when the row is clicked.
 */
@Composable
private fun StepParentCandidateRow(label: String, selected: Boolean, onClick: () -> Unit) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val background =
		when {
			selected -> {
				colors.selection
			}

			hovered -> {
				colors.rowHover
			}

			else -> {
				Color.Transparent
			}
		}

	Box(
		modifier =
			Modifier
				.fillMaxWidth()
				.background(background)
				.hoverable(interaction)
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, onClick = onClick)
				.padding(horizontal = 6.dp, vertical = 3.dp),
		contentAlignment = Alignment.CenterStart,
	) {
		Text(
			text = label,
			style = LocalEditorTypography.current.labelMedium,
			color = if (selected) colors.selectionText else colors.text,
		)
	}
}