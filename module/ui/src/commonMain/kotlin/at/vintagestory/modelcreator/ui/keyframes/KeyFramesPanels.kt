package at.vintagestory.modelcreator.ui.keyframes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.getOrCreateKeyFrameElement
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.FieldStepModifiers
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** The largest frame count the duration field accepts, matching the Java cap. */
internal const val MAX_ANIMATION_FRAMES: Int = 5000

/**
 * One editable channel of a key frame element.
 */
internal enum class KeyFrameChannel {
	/** The per-frame position offset channel. */
	Position,

	/** The per-frame rotation and shortest-distance channel. */
	Rotation,

	/** The per-frame stretch channel. */
	Stretch,
}

/**
 * The result of shifting the current key frame along the timeline.
 *
 * @property Animation animation The animation with the key frame moved.
 * @property Int currentFrame The new playhead frame holding the moved key frame.
 */
internal data class MovedKeyFrame(
	val animation: Animation,
	val currentFrame: Int,
)

/**
 * Formats a double the way the Java keyframe fields did with the #.## pattern.
 *
 * @param Double value The value to format.
 * @return String The formatted decimal text.
 */
internal fun formatKeyFrameValue(value: Double): String {
	val rounded = (value * 100.0).roundToLong() / 100.0

	if (abs(rounded) < 0.005) {
		return "0"
	}

	val text = rounded.toString()

	return if (text.endsWith(".0")) {
		text.dropLast(2)
	} else {
		text
	}
}

/**
 * Returns the modulo result in the zero-to-divisor range.
 *
 * @param Int value The value to wrap.
 * @param Int divisor The positive divisor.
 * @return Int The wrapped value.
 */
internal fun positiveModulo(value: Int, divisor: Int): Int = ((value % divisor) + divisor) % divisor

/**
 * Finds the authored entry for an element inside one key frame.
 *
 * @param Int frameNumber The key frame number to search.
 * @param ElementId elementId The animated element to search for.
 * @return AnimFrameElement? The authored entry, or null when absent.
 */
internal fun Animation.keyFrameElementAt(frameNumber: Int, elementId: ElementId): AnimFrameElement? =
	keyFrameAt(frameNumber)?.keyFrameElementFor(elementId)

/**
 * Computes the interpolated entry for an element at a frame without modifying the animation.
 *
 * @param EditorSession session The editing session holding the model and animation.
 * @param AnimationId animationId The animation to expand.
 * @param ElementId elementId The animated element to look up.
 * @param Int frameNumber The frame number to sample.
 * @return AnimFrameElement? The computed entry, or null when unavailable.
 */
internal fun computedFrameElement(
	session: EditorSession,
	animationId: AnimationId,
	elementId: ElementId,
	frameNumber: Int,
): AnimFrameElement? =
	session
		.computeAnimationFrames(animationId)
		?.allFrames
		?.getOrNull(frameNumber)
		?.keyFrameElementFor(elementId)

/**
 * Resizes an animation while dropping key frames beyond the new duration.
 *
 * @param Int quantityFrames The requested frame count.
 * @return Animation The animation with the duration applied.
 */
internal fun Animation.withQuantityFrames(quantityFrames: Int): Animation {
	val clamped = quantityFrames.coerceIn(1, MAX_ANIMATION_FRAMES)
	val keptFrames = keyframes.filter { keyFrame -> keyFrame.frameNumber <= clamped }

	if (clamped == this.quantityFrames && keptFrames == keyframes) {
		return this
	}

	return copy(quantityFrames = clamped, keyframes = keptFrames)
}

/**
 * Shifts the key frame at the playhead one frame left or right, keeping key frames sorted.
 *
 * @param Int currentFrame The key frame number to move.
 * @param Int direction The frame delta to apply.
 * @return MovedKeyFrame? The updated animation and playhead, or null when the frame cannot move.
 */
internal fun Animation.moveKeyFrame(currentFrame: Int, direction: Int): MovedKeyFrame? {
	if (keyframes.isEmpty() || quantityFrames <= 0) {
		return null
	}

	val currentIndex = keyframes.indexOfFirst { keyFrame -> keyFrame.frameNumber == currentFrame }

	if (currentIndex < 0) {
		return null
	}

	val current = keyframes[currentIndex]
	val previous = keyframes[positiveModulo(currentIndex - 1, keyframes.size)]
	val next = keyframes[positiveModulo(currentIndex + 1, keyframes.size)]
	var targetFrame = positiveModulo(current.frameNumber + direction, quantityFrames)

	if (direction > 0 && current.frameNumber < next.frameNumber) {
		targetFrame = min(current.frameNumber + direction, next.frameNumber - 1)
	}

	if (direction < 0 && previous.frameNumber < current.frameNumber) {
		targetFrame = max(current.frameNumber + direction, previous.frameNumber + 1)
	}

	val collides =
		targetFrame != current.frameNumber &&
			keyframes.any { keyFrame -> keyFrame.frameNumber == targetFrame }

	if (collides) {
		return null
	}

	val movedFrame = current.copy(frameNumber = targetFrame)
	val updatedFrames =
		keyframes
			.map { keyFrame ->
				if (keyFrame.frameNumber == current.frameNumber) {
					movedFrame
				} else {
					keyFrame
				}
			}
			.sortedBy { keyFrame -> keyFrame.frameNumber }

	return MovedKeyFrame(copy(keyframes = updatedFrames), targetFrame)
}

/**
 * Replaces one element entry inside an existing key frame with a pure transform.
 *
 * @param ElementId elementId The animated element to update.
 * @param Int frameNumber The key frame number holding the entry.
 * @param Function transform The pure entry transition.
 * @return Animation The animation with the entry updated, or this animation when absent.
 */
internal fun Animation.withUpdatedKeyFrameElement(
	elementId: ElementId,
	frameNumber: Int,
	transform: (AnimFrameElement) -> AnimFrameElement,
): Animation {
	val frameIndex = keyframes.indexOfFirst { keyFrame -> keyFrame.frameNumber == frameNumber }

	if (frameIndex < 0) {
		return this
	}

	val frame = keyframes[frameIndex]
	val entryIndex = frame.elements.indexOfFirst { entry -> entry.animatedElementId == elementId }

	if (entryIndex < 0) {
		return this
	}

	val existing = frame.elements[entryIndex]
	val updated = transform(existing)

	if (updated == existing) {
		return this
	}

	val updatedElements = frame.elements.toMutableList()
	updatedElements[entryIndex] = updated
	val updatedFrames = keyframes.toMutableList()
	updatedFrames[frameIndex] = frame.copy(elements = updatedElements)

	return copy(keyframes = updatedFrames)
}

/**
 * Removes one element entry and any key frame left empty by the removal.
 *
 * @param ElementId elementId The animated element to remove.
 * @param Int frameNumber The key frame number holding the entry.
 * @return Animation The animation without that entry.
 */
internal fun Animation.withoutKeyFrameElement(elementId: ElementId, frameNumber: Int): Animation {
	val updatedFrames =
		keyframes.mapNotNull { frame ->
			if (frame.frameNumber != frameNumber) {
				frame
			} else {
				val remaining = frame.elements.filterNot { entry -> entry.animatedElementId == elementId }

				if (remaining.isEmpty()) {
					null
				} else {
					frame.copy(elements = remaining)
				}
			}
		}

	if (updatedFrames == keyframes) {
		return this
	}

	return copy(keyframes = updatedFrames)
}

/**
 * Applies a pure transform to an existing key frame element inside the session animation.
 *
 * @param EditorSession session The editing session holding the animation.
 * @param AnimationId animationId The animation being edited.
 * @param ElementId elementId The animated element being edited.
 * @param Int frameNumber The key frame number holding the entry.
 * @param AppState? appState The shell state receiving the matching backdrop key frame copy.
 * @param Function transform The pure entry transition.
 */
internal fun updateKeyFrameElement(
	session: EditorSession,
	animationId: AnimationId,
	elementId: ElementId,
	frameNumber: Int,
	appState: AppState? = null,
	transform: (AnimFrameElement) -> AnimFrameElement,
) {
	session.updateAnimation(animationId) { animation ->
		animation.withUpdatedKeyFrameElement(elementId, frameNumber, transform)
	}
	appState?.syncKeyFrameElementToBackdrop(elementId, frameNumber)
}

/**
 * Toggles one keyframe channel flag, seeding an enabled channel from the interpolated frame.
 *
 * @param ElementId elementId The animated element to edit.
 * @param Int frameNumber The key frame number to edit.
 * @param KeyFrameChannel channel The channel whose flag changes.
 * @param Boolean enabled Whether the channel becomes authored.
 * @param AnimFrameElement? seed The computed frame entry supplying initial channel values.
 * @param List<ElementId> ancestorIds The parent element ids from direct parent to root.
 * @return Animation The animation with the channel flag applied.
 */
internal fun Animation.withChannelEnabled(
	elementId: ElementId,
	frameNumber: Int,
	channel: KeyFrameChannel,
	enabled: Boolean,
	seed: AnimFrameElement?,
	ancestorIds: List<ElementId> = emptyList(),
): Animation {
	val ensured = getOrCreateKeyFrameElement(elementId, frameNumber)
	var entry = ensured.element

	entry =
		when (channel) {
			KeyFrameChannel.Position -> {
				val seeded =
					if (enabled && seed != null) {
						entry.copy(offsetX = seed.offsetX, offsetY = seed.offsetY, offsetZ = seed.offsetZ)
					} else {
						entry
					}

				seeded.copy(positionSet = enabled)
			}

			KeyFrameChannel.Rotation -> {
				val seeded =
					if (enabled && seed != null) {
						entry.copy(rotationX = seed.rotationX, rotationY = seed.rotationY, rotationZ = seed.rotationZ)
					} else {
						entry
					}

				seeded.copy(rotationSet = enabled)
			}

			KeyFrameChannel.Stretch -> {
				val seeded =
					if (enabled && seed != null) {
						entry.copy(stretchX = seed.stretchX, stretchY = seed.stretchY, stretchZ = seed.stretchZ)
					} else {
						entry
					}

				seeded.copy(stretchSet = enabled)
			}
		}

	if (!entry.positionSet && !entry.rotationSet && !entry.stretchSet) {
		var updatedAnimation = ensured.animation.withoutKeyFrameElement(elementId, frameNumber)

		for (ancestorId in ancestorIds) {
			val frame = updatedAnimation.keyFrameAt(frameNumber) ?: break
			val ancestorEntry = frame.keyFrameElementFor(ancestorId) ?: break

			if (!ancestorEntry.isUselessInFrame(frame)) {
				break
			}

			updatedAnimation = updatedAnimation.withoutKeyFrameElement(ancestorId, frameNumber)
		}

		return updatedAnimation
	}

	return ensured.animation.withUpdatedKeyFrameElement(elementId, frameNumber) { entry }
}

/**
 * Reports whether one frame entry has no authored channel on itself or any nested child entry.
 *
 * @param AnimationFrame frame The key frame holding the entry tree.
 * @param MutableSet<ElementId> visited The entries already walked, preventing reference cycles.
 * @return Boolean True when the entry and its children are useless and can be removed.
 */
private fun AnimFrameElement.isUselessInFrame(
	frame: AnimationFrame,
	visited: MutableSet<ElementId> = mutableSetOf(),
): Boolean {
	if (!visited.add(animatedElementId)) {
		return true
	}

	if (positionSet || rotationSet || stretchSet) {
		return false
	}

	for (childId in childElementIds) {
		val childEntry = frame.keyFrameElementFor(childId)

		if (childEntry != null && !childEntry.isUselessInFrame(frame, visited)) {
			return false
		}
	}

	return true
}

/**
 * Formats a frame count or frame number for the keyframe panel.
 *
 * @param Int frameNumber The frame number to display.
 * @param Int quantityFrames The animation length.
 * @return String The formatted frame indicator.
 */
internal fun formatFrameIndicator(frameNumber: Int, quantityFrames: Int): String =
	UiStrings.keyframesFrameIndicator(frameNumber, quantityFrames)

/**
 * Rounds a numeric keyframe field value to the two decimal places the document stores.
 *
 * @param Float value The parsed field value.
 * @return Double The clean two-decimal value.
 */
private fun keyFrameFieldValue(value: Float): Double = (value.toDouble() * 100.0).roundToLong() / 100.0

/**
 * Draws a numeric keyframe field that commits each valid edit without losing intermediate typing.
 *
 * @param Double value The current document value.
 * @param Boolean enabled Whether the field accepts edits.
 * @param Function onValueChange Called with each parsed value.
 * @param Modifier modifier The modifier applied to the field.
 * @param Function? onStep Optional override for chevron, wheel, and scrub stepping.
 */
@Composable
internal fun KeyFrameNumberField(
	value: Double,
	enabled: Boolean,
	onValueChange: (Double) -> Unit,
	modifier: Modifier = Modifier,
	onStep: ((Int, FieldStepModifiers) -> Unit)? = null,
) {
	NumberField(
		value = value.toFloat(),
		onValueChange = { updated -> onValueChange(keyFrameFieldValue(updated)) },
		range = -Float.MAX_VALUE..Float.MAX_VALUE,
		modifier = modifier,
		decimals = 2,
		step = 1f,
		fineStep = 0.1f,
		showFill = false,
		enabled = enabled,
		onStep = onStep,
	)
}

/**
 * Draws one axis row with a decrease button, a numeric field, and an increase button.
 *
 * @param String axisLabel The axis caption.
 * @param Double value The current channel value.
 * @param Boolean enabled Whether the row accepts edits.
 * @param Function onValueChange Called when the field parses a new value.
 * @param Function onStep Called with the integer direction and keyboard modifiers from the step buttons or wheel.
 * @param Modifier modifier The modifier applied to the row.
 */
@Composable
internal fun KeyFrameAxisEditor(
	axisLabel: String,
	value: Double,
	enabled: Boolean,
	onValueChange: (Double) -> Unit,
	onStep: (Int, FieldStepModifiers) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current

	Row(
		modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
		horizontalArrangement = Arrangement.spacedBy(4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(
			text = axisLabel,
			style = LocalEditorTypography.current.bodySmall,
			color = colors.textMuted,
			modifier = Modifier.width(16.dp),
		)
		Button(
			label = UiStrings.keyframesDecrease,
			onClick = { onStep(-1, FieldStepModifiers.None) },
			onModifierClick = { pointerModifiers ->
				onStep(
					-1,
					FieldStepModifiers(
						shiftPressed = pointerModifiers.isShiftPressed,
						ctrlPressed = pointerModifiers.isCtrlPressed,
						altPressed = pointerModifiers.isAltPressed,
					),
				)
			},
			enabled = enabled,
		)
		KeyFrameNumberField(
			value = value,
			enabled = enabled,
			onValueChange = onValueChange,
			modifier = Modifier.weight(1f),
			onStep = onStep,
		)
		Button(
			label = UiStrings.keyframesIncrease,
			onClick = { onStep(1, FieldStepModifiers.None) },
			onModifierClick = { pointerModifiers ->
				onStep(
					1,
					FieldStepModifiers(
						shiftPressed = pointerModifiers.isShiftPressed,
						ctrlPressed = pointerModifiers.isCtrlPressed,
						altPressed = pointerModifiers.isAltPressed,
					),
				)
			},
			enabled = enabled,
		)
	}
}