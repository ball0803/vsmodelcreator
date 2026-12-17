package at.vintagestory.modelcreator.format

import at.vintagestory.modelcreator.format.document.VsmcDocument

/**
 * The outcome of reading a document through a codec.
 *
 * A reader reports keys it ignored and animation element names it could not resolve here instead of
 * throwing, so a caller can warn the user and continue with the parsed model.
 */
sealed interface DocumentReadResult {
	/** Warnings collected while reading. */
	val warnings: List<String>

	/** Unknown keys that were skipped, keyed by their JSON path. */
	val ignoredKeys: List<String>

	/** Animated element names absent from the element tree. */
	val unresolvedAnimationElements: Set<String>

	/**
	 * A decoded document together with its diagnostics.
	 *
	 * @property VsmcDocument document The parsed document.
	 * @property List<String> warnings Warnings collected while reading.
	 * @property List<String> ignoredKeys Unknown keys skipped at their JSON paths.
	 * @property Set<String> unresolvedAnimationElements Animated element names absent from the tree.
	 */
	data class Decoded(
		val document: VsmcDocument,
		override val warnings: List<String> = emptyList(),
		override val ignoredKeys: List<String> = emptyList(),
		override val unresolvedAnimationElements: Set<String> = emptySet(),
	) : DocumentReadResult

	/**
	 * A document that could not be decoded at all.
	 *
	 * @property String reason What prevented decoding.
	 * @property List<String> warnings Warnings collected before the failure.
	 * @property List<String> ignoredKeys Unknown keys skipped before the failure.
	 * @property Set<String> unresolvedAnimationElements Animated names collected before the failure.
	 */
	data class Failed(
		val reason: String,
		override val warnings: List<String> = emptyList(),
		override val ignoredKeys: List<String> = emptyList(),
		override val unresolvedAnimationElements: Set<String> = emptySet(),
	) : DocumentReadResult
}