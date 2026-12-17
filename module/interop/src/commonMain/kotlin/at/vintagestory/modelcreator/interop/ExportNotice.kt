package at.vintagestory.modelcreator.interop

/**
 * One advisory finding from an export.
 *
 * An export always writes bytes; notices only report what the written document does not carry or
 * what cannot resolve after it is read back.  Nothing is thrown away silently: an unsupported value
 * or unresolved reference surfaces as a notice instead of disappearing.
 */
sealed interface ExportNotice {
	/** The structured reason why this notice fired. */
	val reason: ExportNoticeReason

	/**
	 * A runtime value or reference the exported document cannot carry faithfully.
	 *
	 * @property ExportEntityCategory category The part of the model the finding is about.
	 * @property String? subject The affected entity name or code, or null for a document-level finding.
	 * @property ExportNoticeReason reason Why the value or reference was not carried.
	 */
	data class UnsupportedChange(
		val category: ExportEntityCategory,
		val subject: String?,
		override val reason: ExportNoticeReason,
	) : ExportNotice

	/**
	 * A texture entry that lacks the file path or model-unit size the document texture table needs.
	 *
	 * @property String textureCode The texture code the finding is about.
	 * @property ExportNoticeReason reason Why the texture entry is incomplete.
	 */
	data class IncompleteTexture(
		val textureCode: String,
		override val reason: ExportNoticeReason,
	) : ExportNotice
}

/**
 * The kind of thing an [ExportNotice] is about, naming where a user would look for it.
 */
enum class ExportEntityCategory {
	Document,
	Element,
	Animation,
	Texture,
}

/**
 * Describes one export notice as a stable diagnostic line for logs and command-line output.
 *
 * The line is deliberately English and structural so a bug report can grep straight back to a
 * reason case; localized UI prose lives elsewhere.
 *
 * @param ExportNotice notice The notice to describe.
 * @return String The log text.
 */
fun describeExportNotice(notice: ExportNotice): String =
	when (notice) {
		is ExportNotice.UnsupportedChange -> {
			if (notice.subject == null) {
				"[${notice.category}] ${notice.reason}"
			} else {
				"[${notice.category}] ${notice.subject}: ${notice.reason}"
			}
		}

		is ExportNotice.IncompleteTexture -> {
			"[Texture] ${notice.textureCode}: ${notice.reason}"
		}
	}