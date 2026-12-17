package at.vintagestory.modelcreator.interop

/**
 * Why one [ExportNotice] fired: the closed vocabulary of things the VSMC export cannot carry into
 * the written document.
 *
 * Closed rather than free text so a caller can localize the prose or print the reason itself.
 * Every case is a data object or data class, never a bare object, so its default `toString()`
 * prints a stable case name and field names rather than an identity hash.
 */
sealed interface ExportNoticeReason {
	/** A texture entry has no file path to write into the document texture table. */
	data object TextureHasNoFilePath : ExportNoticeReason

	/** A texture written to the document has no model-unit size override. */
	data object MissingTextureSize : ExportNoticeReason

	/**
	 * An element names a step parent that is absent from the element tree.
	 *
	 * @property String stepParentName The missing step-parent element name.
	 */
	data class UnresolvedStepParent(val stepParentName: String) : ExportNoticeReason

	/**
	 * An animation keyframe targets an element name that is absent from the element tree.
	 *
	 * @property String elementName The missing target element name.
	 */
	data class UnresolvedAnimationElement(val elementName: String) : ExportNoticeReason

	/**
	 * A runtime value has no document field and is dropped on export.
	 *
	 * @property String fieldName The runtime field that the document cannot store.
	 */
	data class UnsupportedValue(val fieldName: String) : ExportNoticeReason
}