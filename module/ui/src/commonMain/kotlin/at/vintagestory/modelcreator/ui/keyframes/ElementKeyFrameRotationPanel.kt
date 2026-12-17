package at.vintagestory.modelcreator.ui.keyframes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.Checkbox
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * The per-frame rotation editor for the selected element.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state receiving backdrop key frame copies.
 */
@Composable
fun ElementKeyFrameRotationPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val state by session.state.collectAsState()
	val selection = state.selection
	val document = state.document
	val animationId = selection.selectedAnimationId
	val elementId = selection.selectedElementId
	val animation = animationId?.let { name -> document.findAnimation(name) }
	val frameNumber = selection.currentFrame
	val entry =
		if (animation != null && elementId != null) {
			animation.keyFrameElementAt(frameNumber, elementId)
		} else {
			null
		}
	val rotationEnabled = !selection.playAnimation && entry?.rotationSet == true
	val rotationX = entry?.rotationX ?: 0.0
	val rotationY = entry?.rotationY ?: 0.0
	val rotationZ = entry?.rotationZ ?: 0.0
	val colors = LocalEditorUiColors.current
	var rotationSectionExpanded by remember { mutableStateOf(true) }

	Column(
		modifier = modifier.fillMaxWidth().padding(4.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		SectionCard(
			title = UiStrings.keyframesXyzRotation,
			expanded = rotationSectionExpanded,
			onToggle = { rotationSectionExpanded = !rotationSectionExpanded },
		) {
			if (entry == null) {
				Text(
					text = UiStrings.keyframesNoKeyFrame,
					style = LocalEditorTypography.current.bodySmall,
					color = colors.textMuted,
				)
			}

			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisX,
				value = rotationX,
				enabled = rotationEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationX = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationX = current.rotationX + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisY,
				value = rotationY,
				enabled = rotationEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationY = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationY = current.rotationY + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisZ,
				value = rotationZ,
				enabled = rotationEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationZ = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotationZ = current.rotationZ + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)

			Checkbox(
				checked = entry?.rotShortestDistanceX == true,
				onCheckedChange = { checked ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotShortestDistanceX = checked)
						}
					}
				},
				label = UiStrings.keyframesShortestRotationX,
				enabled = rotationEnabled,
			)
			Checkbox(
				checked = entry?.rotShortestDistanceY == true,
				onCheckedChange = { checked ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotShortestDistanceY = checked)
						}
					}
				},
				label = UiStrings.keyframesShortestRotationY,
				enabled = rotationEnabled,
			)
			Checkbox(
				checked = entry?.rotShortestDistanceZ == true,
				onCheckedChange = { checked ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(rotShortestDistanceZ = checked)
						}
					}
				},
				label = UiStrings.keyframesShortestRotationZ,
				enabled = rotationEnabled,
			)
		}
	}
}