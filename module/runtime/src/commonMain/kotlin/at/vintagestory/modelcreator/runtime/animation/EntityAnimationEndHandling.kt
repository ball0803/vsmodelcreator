package at.vintagestory.modelcreator.runtime.animation

/**
 * What an animation does when it reaches its end, in the Java declaration order.
 */
enum class EntityAnimationEndHandling {
	Repeat,
	Hold,
	Stop,
	EaseOut,
	;

	/**
	 * Returns the constant's position in the declaration, for positional callers.
	 *
	 * The document stores the constant name, not this index.
	 *
	 * @return Int The zero-based index of this handling.
	 */
	fun index(): Int = ordinal
}