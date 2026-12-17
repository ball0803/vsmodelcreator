package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.DocumentReadResult
import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.VsmcWriteOptions
import at.vintagestory.modelcreator.format.document.VsmcDocument

/**
 * Ingests a document from disk bytes into the runtime model.
 *
 * The codec is chosen by content first with the file extension as fallback through the format
 * registry, then the decoded document is converted and all diagnostics are carried on the result.
 *
 * @param String fileName The source file name used to pick a codec.
 * @param ByteArray content The document bytes.
 * @param FormatRegistry registry The codec registry.
 * @param IngestOptions options The texture path resolution options.
 * @return IngestResult The converted model and diagnostics, or the failure reason.
 */
fun ingest(
	fileName: String,
	content: ByteArray,
	registry: FormatRegistry = FormatRegistry.default,
	options: IngestOptions = IngestOptions(),
): IngestResult {
	val readResult = registry.decode(fileName, content)

	return when (readResult) {
		is DocumentReadResult.Failed -> {
			IngestResult.Failed(
				failureReason = readResult.reason,
				warnings = readResult.warnings,
				ignoredKeys = readResult.ignoredKeys,
				unresolvedAnimationElements = readResult.unresolvedAnimationElements,
			)
		}

		is DocumentReadResult.Decoded -> {
			ingestDecoded(readResult, options)
		}
	}
}

/**
 * Ingests an already decoded document into the runtime model.
 *
 * @param VsmcDocument document The decoded document.
 * @param IngestOptions options The texture path resolution options.
 * @return IngestResult The converted model and diagnostics.
 */
fun ingest(document: VsmcDocument, options: IngestOptions = IngestOptions()): IngestResult {
	val conversion = DocumentToModel.convertReporting(document, options)
	val warnings =
		if (conversion.unresolvedAnimationElements.isEmpty()) {
			emptyList()
		} else {
			listOf(animationUnresolvedWarning(conversion.unresolvedAnimationElements))
		}

	return IngestResult.Ingested(
		model = conversion.model,
		warnings = warnings,
		unresolvedAnimationElements = conversion.unresolvedAnimationElements,
	)
}

/**
 * Converts a runtime model into document bytes through the format registry.
 *
 * @param String fileName The destination file name used to pick a codec.
 * @param RuntimeModel model The runtime model to encode.
 * @param FormatRegistry registry The codec registry.
 * @param VsmcWriteOptions options The write options.
 * @return ByteArray The encoded document bytes.
 */
fun exportModel(
	fileName: String,
	model: RuntimeModel,
	registry: FormatRegistry = FormatRegistry.default,
	options: VsmcWriteOptions = VsmcWriteOptions(),
): ByteArray = exportModelWithNotices(fileName, model, registry, options).bytes

/**
 * Converts a runtime model into document bytes through the format registry and reports export notices.
 *
 * @param String fileName The destination file name used to pick a codec.
 * @param RuntimeModel model The runtime model to encode.
 * @param FormatRegistry registry The codec registry.
 * @param VsmcWriteOptions options The write options.
 * @return ExportResult The encoded document bytes and collected notices.
 */
fun exportModelWithNotices(
	fileName: String,
	model: RuntimeModel,
	registry: FormatRegistry = FormatRegistry.default,
	options: VsmcWriteOptions = VsmcWriteOptions(),
): ExportResult = ModelToDocument.encodeWithNotices(fileName, model, registry, options)

/**
 * Converts one decoded read result and merges its diagnostics with the conversion's unresolved names.
 *
 * @param DocumentReadResult.Decoded decoded The decoded document result.
 * @param IngestOptions options The texture path resolution options.
 * @return IngestResult.Ingested The complete ingest result.
 */
private fun ingestDecoded(decoded: DocumentReadResult.Decoded, options: IngestOptions): IngestResult.Ingested {
	val conversion = DocumentToModel.convertReporting(decoded.document, options)
	val unresolved = LinkedHashSet<String>()
	unresolved += decoded.unresolvedAnimationElements
	unresolved += conversion.unresolvedAnimationElements
	val warnings = ArrayList(decoded.warnings)
	val additionalUnresolved = conversion.unresolvedAnimationElements - decoded.unresolvedAnimationElements

	if (additionalUnresolved.isNotEmpty()) {
		warnings += animationUnresolvedWarning(additionalUnresolved)
	}

	return IngestResult.Ingested(
		model = conversion.model,
		warnings = warnings,
		ignoredKeys = decoded.ignoredKeys,
		unresolvedAnimationElements = unresolved,
	)
}

/**
 * Formats the Java importer's unresolved animation element warning.
 *
 * @param Set<String> names The unresolved animation element names.
 * @return String The warning text.
 */
private fun animationUnresolvedWarning(names: Set<String>): String =
	"While loading the animations, the following elements were not found and thus their keyframe elements for not loaded:\n" +
		names.joinToString(separator = "") { name -> "-$name\n" }