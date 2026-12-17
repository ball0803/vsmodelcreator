package at.vintagestory.modelcreator.cli

import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.interop.IngestOptions
import at.vintagestory.modelcreator.interop.IngestResult
import at.vintagestory.modelcreator.interop.RuntimeModel
import at.vintagestory.modelcreator.interop.TextureReconcile
import at.vintagestory.modelcreator.interop.TextureSize
import at.vintagestory.modelcreator.interop.ingest
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * The result of reading and ingesting one document for a diagnostic command.
 */
internal sealed interface CliDocumentOutcome {
	/**
	 * A document that decoded and converted successfully.
	 *
	 * @property String fileName The document path as supplied to the command.
	 * @property String formatId The codec registry id that decoded the document.
	 * @property RuntimeModel model The converted runtime model.
	 * @property List<String> warnings The warnings collected while reading and converting.
	 * @property List<String> ignoredKeys The unknown JSON keys skipped by the codec.
	 * @property Set<String> unresolvedAnimationElements The animated names absent from the tree.
	 */
	data class Success(
		val fileName: String,
		val formatId: String,
		val model: RuntimeModel,
		val warnings: List<String>,
		val ignoredKeys: List<String>,
		val unresolvedAnimationElements: Set<String>,
	) : CliDocumentOutcome

	/**
	 * A document that could not be read, decoded, or converted.
	 *
	 * @property String fileName The document path as supplied to the command.
	 * @property String formatId The matching codec id, or unknown when no codec was chosen.
	 * @property String reason Why the document could not be loaded.
	 * @property List<String> warnings The warnings collected before the failure.
	 * @property List<String> ignoredKeys The unknown JSON keys read before the failure.
	 * @property Set<String> unresolvedAnimationElements The unresolved names read before the failure.
	 */
	data class Failure(
		val fileName: String,
		val formatId: String,
		val reason: String,
		val warnings: List<String>,
		val ignoredKeys: List<String>,
		val unresolvedAnimationElements: Set<String>,
	) : CliDocumentOutcome
}

/**
 * One row of the texture table derived from a runtime model.
 *
 * @property String code The texture code without its leading hash.
 * @property String? path The resolved document sub-path, or null when unresolved and unknown.
 * @property String? filePath The resolved PNG file path, or null when no entry exists.
 * @property TextureSize size The model-unit size, either the code override or the document default.
 * @property Boolean hasSizeOverride True when the code carries its own texture-size entry.
 * @property Boolean missing True when the code has no resolved texture path.
 */
internal data class CliTextureRow(
	val code: String,
	val path: String?,
	val filePath: String?,
	val size: TextureSize,
	val hasSizeOverride: Boolean,
	val missing: Boolean,
)

/**
 * The pixel dimensions of a texture file.
 *
 * @property Int width The image width in pixels.
 * @property Int height The image height in pixels.
 */
internal data class CliPixelDimensions(
	val width: Int,
	val height: Int,
)

/**
 * The outcome of checking one texture entry's pixel dimensions against the load rule.
 */
internal sealed interface CliTextureCheck {
	/**
	 * A texture whose PNG header supplied pixel dimensions.
	 *
	 * @property Int width The image width in pixels.
	 * @property Int height The image height in pixels.
	 * @property String? refusal The validateTextureSize refusal message, or null when accepted.
	 */
	data class Checked(
		val width: Int,
		val height: Int,
		val refusal: String?,
	) : CliTextureCheck

	/**
	 * A texture whose dimensions could not be checked.
	 *
	 * @property String reason Why no pixel dimensions were available.
	 */
	data class Unavailable(
		val reason: String,
	) : CliTextureCheck
}

/**
 * Reads bytes and ingests one document through the shared codec registry and interop layer.
 *
 * @param String fileName The document path to read.
 * @param Function readFile Reads the file bytes, or returns null when the path is unavailable.
 * @param IngestOptions options The ingest options, including the texture base path.
 * @return CliDocumentOutcome The ingested model and diagnostics, or the failure reason.
 */
internal fun loadDocument(
	fileName: String,
	readFile: (String) -> ByteArray?,
	options: IngestOptions,
): CliDocumentOutcome {
	val content = readFile(fileName)

	if (content == null) {
		return CliDocumentOutcome.Failure(
			fileName = fileName,
			formatId = "unknown",
			reason = "The file could not be read: $fileName",
			warnings = emptyList(),
			ignoredKeys = emptyList(),
			unresolvedAnimationElements = emptySet(),
		)
	}

	val formatId = FormatRegistry.default.codecFor(fileName, content)?.formatId ?: "unknown"
	val ingestResult = ingest(fileName, content, FormatRegistry.default, options)

	return when (ingestResult) {
		is IngestResult.Ingested -> {
			CliDocumentOutcome.Success(
				fileName = fileName,
				formatId = formatId,
				model = ingestResult.model,
				warnings = ingestResult.warnings,
				ignoredKeys = ingestResult.ignoredKeys,
				unresolvedAnimationElements = ingestResult.unresolvedAnimationElements,
			)
		}

		is IngestResult.Failed -> {
			CliDocumentOutcome.Failure(
				fileName = fileName,
				formatId = formatId,
				reason = ingestResult.failureReason,
				warnings = ingestResult.warnings,
				ignoredKeys = ingestResult.ignoredKeys,
				unresolvedAnimationElements = ingestResult.unresolvedAnimationElements,
			)
		}
	}
}

/**
 * Flattens an element forest into document order with every descendant included.
 *
 * @param List<Element> elements The root elements to walk.
 * @return List<Element> Every element in pre-order.
 */
internal fun flattenElements(elements: List<Element>): List<Element> {
	val flattened = ArrayList<Element>()

	for (element in elements) {
		flattened += element
		flattened += flattenElements(element.children)
	}

	return flattened
}

/**
 * Builds the sorted texture table from a runtime model's paths, entries, and sizes.
 *
 * @param RuntimeModel model The model to inspect.
 * @return List<CliTextureRow> The texture rows ordered by code.
 */
internal fun buildTextureRows(model: RuntimeModel): List<CliTextureRow> {
	val codes = LinkedHashSet<TextureCode>()
	codes += model.texturePaths.keys
	codes += model.missingTextures.keys
	codes += model.textures.keys
	codes += model.textureSizes.keys
	val rows = ArrayList<CliTextureRow>()

	for (code in codes.sortedBy { textureCode -> textureCode.value }) {
		val resolvedPath = model.texturePaths[code]
		val rawMissingPath = model.missingTextures[code]
		val overrideSize = model.textureSizes[code]
		val entry = model.textures[code]
		rows +=
			CliTextureRow(
				code = code.value,
				path = resolvedPath ?: rawMissingPath,
				filePath = entry?.filePath,
				size = overrideSize ?: TextureSize(model.textureWidth, model.textureHeight),
				hasSizeOverride = overrideSize != null,
				missing = resolvedPath == null,
			)
	}

	return rows
}

/**
 * Checks one texture row's dimensions by reading its PNG header when a file path exists.
 *
 * @param CliTextureRow row The texture row to check.
 * @param Function readFile Reads the texture file bytes, or returns null when unavailable.
 * @return CliTextureCheck The pixel dimensions and validation result, or why it is unavailable.
 */
internal fun checkTextureDimensions(
	row: CliTextureRow,
	readFile: (String) -> ByteArray?,
): CliTextureCheck {
	val filePath = row.filePath

	if (filePath == null) {
		return CliTextureCheck.Unavailable("no texture file entry")
	}

	val content = readFile(filePath)

	if (content == null) {
		return CliTextureCheck.Unavailable("texture file could not be read: $filePath")
	}

	val dimensions = readPngDimensions(content)

	if (dimensions == null) {
		return CliTextureCheck.Unavailable("texture file is not a readable PNG header")
	}

	return CliTextureCheck.Checked(
		width = dimensions.width,
		height = dimensions.height,
		refusal = TextureReconcile.validateTextureSize(dimensions.width, dimensions.height),
	)
}

/**
 * Reads the width and height from a PNG signature and its leading IHDR chunk.
 *
 * The header-only parse keeps the check available in commonMain without a JPEG or image dependency.
 *
 * @param ByteArray content The file bytes to inspect.
 * @return CliPixelDimensions? The pixel dimensions, or null when the header is not a readable PNG.
 */
internal fun readPngDimensions(content: ByteArray): CliPixelDimensions? {
	if (content.size < PNG_MINIMUM_HEADER_SIZE) {
		return null
	}

	for (index in PNG_SIGNATURE.indices) {
		if ((content[index].toInt() and 0xFF) != PNG_SIGNATURE[index]) {
			return null
		}
	}

	for (index in PNG_CHUNK_TYPE.indices) {
		if ((content[PNG_CHUNK_OFFSET + index].toInt() and 0xFF) != PNG_CHUNK_TYPE[index]) {
			return null
		}
	}

	val width = readBigEndianInt(content, PNG_WIDTH_OFFSET)
	val height = readBigEndianInt(content, PNG_HEIGHT_OFFSET)

	if (width <= 0 || height <= 0) {
		return null
	}

	return CliPixelDimensions(width = width, height = height)
}

/**
 * Reads a big-endian 32-bit integer from a PNG chunk header.
 *
 * @param ByteArray content The bytes to read.
 * @param Int offset The index of the first big-endian byte.
 * @return Int The unsigned value as an integer.
 */
private fun readBigEndianInt(content: ByteArray, offset: Int): Int =
	((content[offset].toInt() and 0xFF) shl 24) or
		((content[offset + 1].toInt() and 0xFF) shl 16) or
		((content[offset + 2].toInt() and 0xFF) shl 8) or
		(content[offset + 3].toInt() and 0xFF)

/** The PNG signature bytes that open every readable file. */
private val PNG_SIGNATURE: IntArray = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/** The IHDR chunk type that carries the image dimensions. */
private val PNG_CHUNK_TYPE: IntArray = intArrayOf(0x49, 0x48, 0x44, 0x52)

/** The byte offset of the first IHDR chunk type character. */
private const val PNG_CHUNK_OFFSET: Int = 12

/** The byte offset of the big-endian width. */
private const val PNG_WIDTH_OFFSET: Int = 16

/** The byte offset of the big-endian height. */
private const val PNG_HEIGHT_OFFSET: Int = 20

/** The shortest byte array that can carry a PNG signature, IHDR type, width, and height. */
private const val PNG_MINIMUM_HEADER_SIZE: Int = 24