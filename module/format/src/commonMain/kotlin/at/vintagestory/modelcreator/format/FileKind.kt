package at.vintagestory.modelcreator.format

/**
 * What the editor does with a file, as the file's kind declares it.
 *
 * The distinction is not about which codec reads the bytes but about which way into the editor a
 * file takes.  A document replaces what is open; artwork is read as texture or image content; a
 * sidecar is found beside a file the editor opened and is never opened as a document on its own.
 */
enum class FileRole {
	/** Opens as the whole document: the native VSMC JSON model. */
	Document,

	/** Read as artwork or texture content rather than as a document: the PNG texture format. */
	Artwork,

	/** Read beside a document, never opened as one: the color configuration sidecar. */
	Sidecar,
}

/**
 * The file families the editor understands, with their capabilities and role.
 *
 * Modelled as a sealed interface so a `when` over kinds is exhaustive.  Each kind declares its
 * [extension], any [extensionAliases], and its capabilities ([readable], [writable], [role]), so a
 * format picker or filter reads one table instead of spelling extensions by hand.
 */
sealed interface FileKind {
	/** Conventional file extension without the dot, such as `"json"`. */
	val extension: String

	/**
	 * Other extensions the same format is written under, without the dot.
	 *
	 * Detection prefers content when bytes are available, so an alias matters where the file name is
	 * the only signal, such as [FormatRegistry.kindForFileName] and picker filters.
	 */
	val extensionAliases: List<String> get() = emptyList()

	/** Whether the editor can read a file of this kind. */
	val readable: Boolean

	/** Whether the editor can write a file of this kind. */
	val writable: Boolean

	/** Which way into the editor a file of this kind takes. */
	val role: FileRole

	/** The VSMC JSON document format, the editor's native model file. */
	data object VsmcJson : FileKind {
		override val extension: String = "json"
		override val readable: Boolean = true
		override val writable: Boolean = true
		override val role: FileRole = FileRole.Document
	}

	/** The PNG texture format read and written through the neutral image codec. */
	data object Png : FileKind {
		override val extension: String = "png"
		override val readable: Boolean = true
		override val writable: Boolean = true
		override val role: FileRole = FileRole.Artwork
	}

	/** The JSON-with-comments color configuration sidecar, read only. */
	data object ColorConfig : FileKind {
		override val extension: String = "jsonc"
		override val readable: Boolean = true
		override val writable: Boolean = false
		override val role: FileRole = FileRole.Sidecar
	}
}