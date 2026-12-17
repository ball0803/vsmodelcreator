package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.id.AnimationId

/**
 * A named sequence of key frames with two end-handling policies.
 *
 * The immutable model keeps the authored key frames and policy fields.  Frame expansion,
 * interpolation, and the playhead are editing concerns outside this type.
 *
 * @property AnimationId name The animation name shown in the editor.
 * @property String? code The authored animation code, or null when the Java field was unset.
 * @property Int quantityFrames The animation length in frames.
 * @property List<AnimationFrame> keyframes The authored key frames.
 * @property Int version The animation version.
 * @property EntityActivityStoppedHandling onActivityStopped What happens when the entity stops.
 * @property EntityAnimationEndHandling onAnimationEnd What happens when the animation ends.
 */
data class Animation(
	val name: AnimationId = AnimationId(""),
	val code: String? = null,
	val quantityFrames: Int = 30,
	val keyframes: List<AnimationFrame> = emptyList(),
	val version: Int = 0,
	val onActivityStopped: EntityActivityStoppedHandling = EntityActivityStoppedHandling.Rewind,
	val onAnimationEnd: EntityAnimationEndHandling = EntityAnimationEndHandling.Repeat,
) {
	/**
	 * Returns the code the Java getCode returned: the authored code unless it was null or the literal string "null", in which case the lowercased name.
	 *
	 * The authored code keeps its casing and whitespace; only null and the literal string "null" mean unset.
	 *
	 * @return String The animation code used by the document.
	 */
	fun effectiveCode(): String = code?.takeUnless { authoredCode -> authoredCode == "null" } ?: name.value.lowercase()

	/**
	 * Finds the key frame with the supplied frame number.
	 *
	 * @param Int frameNumber The frame number to look up.
	 * @return AnimationFrame? The matching key frame, or null when absent.
	 */
	fun keyFrameAt(frameNumber: Int): AnimationFrame? =
		keyframes.firstOrNull { keyFrame -> keyFrame.frameNumber == frameNumber }
}