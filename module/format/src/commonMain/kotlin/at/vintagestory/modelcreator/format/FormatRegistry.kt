package at.vintagestory.modelcreator.format

import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.format.vsmc.VsmcJsonDocumentCodec

/**
 * The registry of document codecs and known file kinds, dispatching on content or a file's extension.
 *
 * The registry is the single place a document format is looked up and the single source of truth for
 * known file kinds, extensions, and picker filters.  Content detection is tried before the extension
 * fallback so a mislabeled document still routes to the codec that owns its bytes.
 *
 * @property List<DocumentCodec> codecs The registered document codecs, in priority order.
 * @property List<FileKind> kinds Every registered file kind, document and non-document alike.
 */
class FormatRegistry(
	documentCodecs: List<DocumentCodec> = listOf(VsmcJsonDocumentCodec()),
	extraKindInfos: List<FormatKindInfo> = defaultExtraKindInfos,
) {
	/** The registered document codecs, in priority order. */
	val codecs: List<DocumentCodec> = documentCodecs.toList()

	/** Every known file kind, in registration order: codec kinds first, then non-document kinds. */
	val kinds: List<FileKind> =
		(codecs.map { codec -> codec.kind } + extraKindInfos.map { info -> info.kind }).distinct()

	/**
	 * Picks the document codec for a file, preferring content when supplied and falling back to
	 * the file name's extension.
	 *
	 * Content comes first because it is content-truthful: a file whose extension disagrees with its
	 * bytes still routes to the codec that recognizes the bytes.  The extension fallback handles a
	 * save destination with no content and a malformed or unrecognized file whose extension still
	 * names the codec that should report the failure.  When content and extension both fail to match
	 * the result is null.
	 *
	 * @param String fileName The file name or path being opened or saved.
	 * @param ByteArray? content The file's bytes when available, or null for a save destination.
	 * @return DocumentCodec? The matching codec, or null when none handles the file.
	 */
	fun codecFor(fileName: String, content: ByteArray? = null): DocumentCodec? {
		if (content != null) {
			val byContent = codecs.firstOrNull { codec -> codec.matchesContent(content) }

			if (byContent != null) {
				return byContent
			}
		}

		return codecs.firstOrNull { codec -> codec.matchesFileName(fileName) }
	}

	/**
	 * Identifies a file kind from its name alone, matching the extension or an alias case-insensitively.
	 *
	 * @param String fileName The file name or path; only its extension is read.
	 * @return FileKind? The kind that claims that extension, or null when none does.
	 */
	fun kindForFileName(fileName: String): FileKind? {
		val extension = fileName.substringAfterLast('.', "")

		if (extension.isEmpty()) {
			return null
		}

		return kinds.firstOrNull { kind ->
			kind.extension.equals(extension, ignoreCase = true) ||
				kind.extensionAliases.any { alias -> alias.equals(extension, ignoreCase = true) }
		}
	}

	/**
	 * Returns the registered document codec for a file kind, or null when the kind has no document
	 * codec, such as artwork or a sidecar.
	 *
	 * @param FileKind kind The file kind to look up.
	 * @return DocumentCodec? The document codec for that kind, or null.
	 */
	fun forKind(kind: FileKind): DocumentCodec? = codecs.firstOrNull { codec -> codec.kind == kind }

	/**
	 * Returns the distinct readable extensions across every registered kind, including non-document
	 * kinds, for building a file picker's filter list.
	 *
	 * @return List<String> The readable extensions without the leading dot, in registration order.
	 */
	fun readableExtensions(): List<String> =
		kinds.filter { kind -> kind.readable }.map { kind -> kind.extension }.distinct()

	/**
	 * Returns the extensions of every registered kind that takes the supplied role, aliases included,
	 * for building a picker filter over one way into the editor.
	 *
	 * @param FileRole role The role to filter by.
	 * @return List<String> The distinct extensions without the leading dot, in registration order.
	 */
	fun extensionsFor(role: FileRole): List<String> =
		kinds.filter { kind -> kind.role == role }
			.flatMap { kind -> listOf(kind.extension) + kind.extensionAliases }
			.distinct()

	/**
	 * Decodes a file through the codec that owns it.
	 *
	 * @param String fileName The file name or path being read.
	 * @param ByteArray content The file's bytes.
	 * @return DocumentReadResult The decoded document or a failure when no codec matches.
	 */
	fun decode(fileName: String, content: ByteArray): DocumentReadResult {
		val codec = codecFor(fileName, content) ?: return DocumentReadResult.Failed("No codec handles $fileName")

		return codec.decode(content)
	}

	/**
	 * Encodes a document through the codec that owns the destination name.
	 *
	 * @param String fileName The destination file name or path.
	 * @param VsmcDocument document The document to encode.
	 * @param VsmcWriteOptions options The write options.
	 * @return ByteArray The encoded document bytes.
	 */
	fun encode(fileName: String, document: VsmcDocument, options: VsmcWriteOptions = VsmcWriteOptions()): ByteArray {
		val codec = codecFor(fileName) ?: throw IllegalArgumentException("No codec handles $fileName")

		return codec.encode(document, options)
	}

	companion object {
		/** Non-document kinds whose codecs live outside [DocumentCodec]. */
		private val defaultExtraKindInfos: List<FormatKindInfo> =
			listOf(
				FormatKindInfo(FileKind.Png),
				FormatKindInfo(FileKind.ColorConfig),
			)

		/** The registry with every built-in document codec and known file kind registered. */
		val default: FormatRegistry = FormatRegistry()
	}
}