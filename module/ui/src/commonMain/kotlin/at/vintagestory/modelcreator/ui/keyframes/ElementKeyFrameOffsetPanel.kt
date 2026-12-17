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
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * The per-frame offset and stretch editor for the selected element.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state receiving backdrop key frame copies.
 */
@Composable
fun ElementKeyFrameOffsetPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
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
	val positionEnabled = !selection.playAnimation && entry?.positionSet == true
	val stretchEnabled = !selection.playAnimation && entry?.stretchSet == true
	val colors = LocalEditorUiColors.current
	var positionExpanded by remember { mutableStateOf(true) }
	var stretchExpanded by remember { mutableStateOf(true) }

	Column(
		modifier = modifier.fillMaxWidth().padding(4.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		SectionCard(
			title = UiStrings.keyframesPosition,
			expanded = positionExpanded,
			onToggle = { positionExpanded = !positionExpanded },
		) {
			if (entry == null) {
				Text(
					text = UiStrings.keyframesNoKeyFrame,
					style = LocalEditorTypography.current.bodySmall,
					color = colors.textMuted,
				)
			}

			val offsetX = entry?.offsetX ?: 0.0
			val offsetY = entry?.offsetY ?: 0.0
			val offsetZ = entry?.offsetZ ?: 0.0

			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisX,
				value = offsetX,
				enabled = positionEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetX = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetX = current.offsetX + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisY,
				value = offsetY,
				enabled = positionEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetY = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetY = current.offsetY + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisZ,
				value = offsetZ,
				enabled = positionEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetZ = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(offsetZ = current.offsetZ + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
		}

		SectionCard(
			title = UiStrings.keyframesStretch,
			expanded = stretchExpanded,
			onToggle = { stretchExpanded = !stretchExpanded },
		) {
			val stretchX = entry?.stretchX ?: 1.0
			val stretchY = entry?.stretchY ?: 1.0
			val stretchZ = entry?.stretchZ ?: 1.0

			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisX,
				value = stretchX,
				enabled = stretchEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchX = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchX = current.stretchX + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisY,
				value = stretchY,
				enabled = stretchEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchY = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchY = current.stretchY + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
			KeyFrameAxisEditor(
				axisLabel = UiStrings.keyframesAxisZ,
				value = stretchZ,
				enabled = stretchEnabled,
				onValueChange = { newValue ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchZ = newValue)
						}
					}
				},
				onStep = { direction, modifiers ->
					if (animationId != null && elementId != null) {
						updateKeyFrameElement(session, animationId, elementId, frameNumber, appState = appState) { current ->
							current.copy(stretchZ = current.stretchZ + direction * (if (modifiers.shiftPressed) 0.1 else 1.0))
						}
					}
				},
			)
		}
	}
}