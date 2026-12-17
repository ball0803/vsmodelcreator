package at.vintagestory.modelcreator.format

import at.vintagestory.modelcreator.format.document.VsmcDocument

/**
 * Options that change how a document codec writes its bytes.
 *
 * @property Boolean saveDisabledFaces Whether disabled faces are written with enabled false.  The Java
 * preference defaults to true, so the default preserves disabled faces through a round trip.
 */
data class VsmcWriteOptions(
	val saveDisabledFaces: Boolean = true,
)

/**
 * One document format behind the format registry.
 *
 * A codec turns bytes into the format-neutral document representation and back.  Unknown keys and
 * unresolved references are reported in the read result rather than thrown.
 */
interface DocumentCodec {
	/** The file kind this codec reads and writes. */
	val kind: FileKind

	/** The registry id for this codec. */
	val formatId: String

	/** The file extensions this codec owns, without the leading dot. */
	val extensions: Set<String>
		get() = setOf(kind.extension) + kind.extensionAliases

	/** Whether this codec can read its kind. */
	val readable: Boolean
		get() = kind.readable

	/** Whether this codec can write its kind. */
	val writable: Boolean
		get() = kind.writable

	/** Which way into the editor a file of this codec's kind takes. */
	val role: FileRole
		get() = kind.role

	/**
	 * Reports whether this codec owns a file name's extension.
	 *
	 * @param String fileName The file name or path to test.
	 * @return Boolean True when the extension belongs to this codec.
	 */
	fun matchesFileName(fileName: String): Boolean {
		val extension = fileName.substringAfterLast('.', "")

		if (extension.isEmpty()) {
			return false
		}

		return extensions.any { candidate -> candidate.equals(extension, ignoreCase = true) }
	}

	/**
	 * Reports whether content looks like this codec's format.
	 *
	 * @param ByteArray content The bytes to inspect.
	 * @return Boolean True when the bytes carry this codec's format.
	 */
	fun matchesContent(content: ByteArray): Boolean

	/**
	 * Probes the format version carried by content without decoding the whole document.
	 *
	 * @param ByteArray content The encoded document bytes.
	 * @return FormatVersion? The probed version, or null when the codec exposes none or cannot tell.
	 */
	fun versionOf(content: ByteArray): FormatVersion? = null

	/**
	 * Decodes bytes into the document representation.
	 *
	 * @param ByteArray content The encoded document bytes.
	 * @return DocumentReadResult The decoded document and any diagnostics.
	 */
	fun decode(content: ByteArray): DocumentReadResult

	/**
	 * Encodes a document into bytes.
	 *
	 * @param VsmcDocument document The document to encode.
	 * @param VsmcWriteOptions options The write options.
	 * @return ByteArray The encoded document bytes.
	 */
	fun encode(document: VsmcDocument, options: VsmcWriteOptions = VsmcWriteOptions()): ByteArray

	/**
	 * Decodes UTF-8 text into the document representation.
	 *
	 * @param String text The encoded document text.
	 * @return DocumentReadResult The decoded document and any diagnostics.
	 */
	fun decodeText(text: String): DocumentReadResult = decode(text.encodeToByteArray())

	/**
	 * Encodes a document into UTF-8 text.
	 *
	 * @param VsmcDocument document The document to encode.
	 * @param VsmcWriteOptions options The write options.
	 * @return String The encoded document text.
	 */
	fun encodeText(document: VsmcDocument, options: VsmcWriteOptions = VsmcWriteOptions()): String = encode(document, options).decodeToString()
}