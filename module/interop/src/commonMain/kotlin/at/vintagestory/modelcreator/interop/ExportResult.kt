package at.vintagestory.modelcreator.interop

/**
 * The bytes written by an export together with every advisory notice collected while converting.
 *
 * @property ByteArray bytes The encoded document bytes.
 * @property List<ExportNotice> notices The findings collected during conversion, empty when none fired.
 */
data class ExportResult(
	val bytes: ByteArray,
	val notices: List<ExportNotice> = emptyList(),
) {
	/** True when the export produced no notices. */
	val isEmpty: Boolean
		get() = notices.isEmpty()
}