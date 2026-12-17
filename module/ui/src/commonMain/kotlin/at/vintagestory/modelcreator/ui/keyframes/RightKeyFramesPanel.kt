package at.vintagestory.modelcreator.ui.keyframes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.transform.findElementPath

/**
 * Toggles one authored channel flag on the selected element's current key frame.
 *
 * @param EditorSession session The editing session holding the animation.
 * @param AnimationId animationId The animation being edited.
 * @param ElementId elementId The animated element being edited.
 * @param Int frameNumber The current key frame number.
 * @param KeyFrameChannel channel The channel whose flag changes.
 * @param Boolean enabled Whether the channel becomes authored.
 * @param Boolean seedFromComputed Whether the enabled channel copies the computed frame values.
 * @param AppState? appState The shell state receiving the backdrop key frame copy.
 */
private fun toggleKeyFrameChannel(
	session: EditorSession,
	animationId: AnimationId,
	elementId: ElementId,
	frameNumber: Int,
	channel: KeyFrameChannel,
	enabled: Boolean,
	seedFromComputed: Boolean,
	appState: AppState?,
) {
	val seed = if (seedFromComputed) computedFrameElement(session, animationId, elementId, frameNumber) else null
	val ancestorIds =
		findElementPath(session.document.rootElements, elementId)
			?.dropLast(1)
			?.reversed()
			?.map { element -> element.name }
			.orEmpty()

	session.updateAnimation(animationId) { animation ->
		animation.withChannelEnabled(elementId, frameNumber, channel, enabled, seed, ancestorIds)
	}
	appState?.syncKeyFrameElementToBackdrop(elementId, frameNumber)
}

/**
 * The Keyframe tab holding the position, rotation, and stretch channels.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state receiving backdrop key frame copies.
 */
@Composable
fun RightKeyFramesPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val state by session.state.collectAsState()
	val selection = state.selection
	val document = state.document
	val animationId = selection.selectedAnimationId
	val animation = animationId?.let { name -> document.findAnimation(name) }
	val elementId = selection.selectedElementId
	val hasElement = elementId != null && document.findElement(elementId) != null
	val frameNumber = selection.currentFrame
	val keyFrameElement = if (animation != null && elementId != null) animation.keyFrameElementAt(frameNumber, elementId) else null
	val channelsEnabled = animation != null && hasElement && !selection.playAnimation
	val rotationSelected = keyFrameElement?.rotationSet == true
	val positionSelected = keyFrameElement?.positionSet == true
	val stretchSelected = keyFrameElement?.stretchSet == true
	val colors = LocalEditorUiColors.current

	Column(
		modifier = modifier.fillMaxWidth().padding(4.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(4.dp),
		) {
			Button(
				label = UiStrings.keyframesRotation,
				onClick = {
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Rotation,
							enabled = !rotationSelected,
							seedFromComputed = true,
							appState = appState,
						)
					}
				},
				onModifierClick = { modifiers ->
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Rotation,
							enabled = !rotationSelected,
							seedFromComputed = !modifiers.isShiftPressed,
							appState = appState,
						)
					}
				},
				enabled = channelsEnabled,
				primary = rotationSelected,
				modifier = Modifier.weight(1f),
			)
			Button(
				label = UiStrings.keyframesPosition,
				onClick = {
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Position,
							enabled = !positionSelected,
							seedFromComputed = true,
							appState = appState,
						)
					}
				},
				onModifierClick = { modifiers ->
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Position,
							enabled = !positionSelected,
							seedFromComputed = !modifiers.isShiftPressed,
							appState = appState,
						)
					}
				},
				enabled = channelsEnabled,
				primary = positionSelected,
				modifier = Modifier.weight(1f),
			)
			Button(
				label = UiStrings.keyframesStretch,
				onClick = {
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Stretch,
							enabled = !stretchSelected,
							seedFromComputed = true,
							appState = appState,
						)
					}
				},
				onModifierClick = { modifiers ->
					if (animationId != null && elementId != null) {
						toggleKeyFrameChannel(
							session = session,
							animationId = animationId,
							elementId = elementId,
							frameNumber = frameNumber,
							channel = KeyFrameChannel.Stretch,
							enabled = !stretchSelected,
							seedFromComputed = !modifiers.isShiftPressed,
							appState = appState,
						)
					}
				},
				enabled = channelsEnabled,
				primary = stretchSelected,
				modifier = Modifier.weight(1f),
			)
		}

		if (animation == null || !hasElement) {
			Text(
				text = UiStrings.keyframesNoSelection,
				style = LocalEditorTypography.current.bodySmall,
				color = colors.textMuted,
			)
		} else {
			ElementKeyFrameRotationPanel(session = session, appState = appState)
			ElementKeyFrameOffsetPanel(session = session, appState = appState)
		}
	}
}