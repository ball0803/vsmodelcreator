package at.vintagestory.modelcreator.runtime.animation

/**
 * What an entity does when its activity stops, in the Java declaration order.
 */
enum class EntityActivityStoppedHandling {
	PlayTillEnd,
	Rewind,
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