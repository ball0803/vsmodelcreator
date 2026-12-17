package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * One frame of an animation.
 *
 * A key frame holds a flat list of authored entries; a computed frame holds interpolated entries.
 *
 * @property Int frameNumber The frame number in the animation timeline.
 * @property List<AnimFrameElement> elements The frame entry list.
 * @property Boolean isKeyFrame Whether this frame is an authored key frame.
 */
data class AnimationFrame(
	val frameNumber: Int = 0,
	val elements: List<AnimFrameElement> = emptyList(),
	val isKeyFrame: Boolean = false,
) {
	/**
	 * Reports whether the frame holds at least one element entry.
	 *
	 * @return Boolean True when the element list is non-empty.
	 */
	fun hasElements(): Boolean = elements.isNotEmpty()

	/**
	 * Finds the flat entry for an animated element.
	 *
	 * @param ElementId animatedElementId The element whose entry is looked up.
	 * @return AnimFrameElement? The entry, or null when the element has none.
	 */
	fun keyFrameElementFor(animatedElementId: ElementId): AnimFrameElement? =
		elements.firstOrNull { element -> element.animatedElementId == animatedElementId }
}