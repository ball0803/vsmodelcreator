package at.vintagestory.modelcreator.ui.texture

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.interop.DiscoveredTexture
import at.vintagestory.modelcreator.interop.RuntimeModel
import at.vintagestory.modelcreator.interop.TextureReconcile
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.ui.strings.UiStrings
import okio.FileSystem
import okio.Path.Companion.toPath
import at.vintagestory.modelcreator.interop.TextureSize as InteropTextureSize

/**
 * The pixel dimensions read from a PNG header.
 *
 * @property Int width The image width in pixels.
 * @property Int height The image height in pixels.
 */
internal data class TexturePixelDimensions(
	val width: Int,
	val height: Int,
)

/**
 * The document and final code produced by importing one texture file.
 *
 * @property EditorDocument document The document with the imported texture entry.
 * @property TextureCode code The code assigned to the imported texture.
 */
internal data class ImportedTextureUpdate(
	val document: EditorDocument,
	val code: TextureCode,
)

/**
 * The outcome of importing one texture file from a picked path.
 */
internal sealed interface TextureImportOutcome {
	/**
	 * A texture that was accepted into the document.
	 *
	 * @property TextureCode code The code assigned to the imported texture.
	 */
	data class Imported(val code: TextureCode) : TextureImportOutcome

	/**
	 * A texture import that was refused.
	 *
	 * @property String message The localized failure message.
	 */
	data class Failed(val message: String) : TextureImportOutcome
}

/**
 * The result of parsing and validating the texture size fields.
 */
internal sealed interface TextureSizeValidation {
	/**
	 * A valid pair of texture dimensions.
	 *
	 * @property Int width The parsed width in voxels.
	 * @property Int height The parsed height in voxels.
	 */
	data class Valid(val width: Int, val height: Int) : TextureSizeValidation

	/** The fields did not parse as integers. */
	data object InvalidValues : TextureSizeValidation

	/** The scaled dimensions are not multiples of eight. */
	data object InvalidMultipleOfEight : TextureSizeValidation
}

/**
 * Reads the width and height from a PNG file header without decoding the image pixels.
 *
 * @param ByteArray bytes The complete or leading PNG file bytes.
 * @return TexturePixelDimensions? The parsed dimensions, or null when the bytes are not a PNG header.
 */
internal fun readPngDimensions(bytes: ByteArray): TexturePixelDimensions? {
	if (bytes.size < 24) {
		return null
	}

	val signature = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

	for (index in signature.indices) {
		if ((bytes[index].toInt() and 0xFF) != signature[index]) {
			return null
		}
	}

	if (
		bytes[12] != 'I'.code.toByte() ||
		bytes[13] != 'H'.code.toByte() ||
		bytes[14] != 'D'.code.toByte() ||
		bytes[15] != 'R'.code.toByte()
	) {
		return null
	}

	val width = readBigEndianInt(bytes, 16)
	val height = readBigEndianInt(bytes, 20)

	if (width <= 0 || height <= 0) {
		return null
	}

	return TexturePixelDimensions(width = width, height = height)
}

/**
 * Reads a big-endian 32-bit integer from one byte offset.
 *
 * @param ByteArray bytes The byte array to read.
 * @param Int offset The offset of the first byte.
 * @return Int The decoded integer.
 */
private fun readBigEndianInt(bytes: ByteArray, offset: Int): Int =
	((bytes[offset].toInt() and 0xFF) shl 24) or
		((bytes[offset + 1].toInt() and 0xFF) shl 16) or
		((bytes[offset + 2].toInt() and 0xFF) shl 8) or
		(bytes[offset + 3].toInt() and 0xFF)

/**
 * Derives a texture code from a picked PNG path, matching the Java file-name rule.
 *
 * @param String filePath The picked texture path.
 * @return String The derived texture code.
 */
internal fun textureCodeFromFilePath(filePath: String): String {
	val normalized = filePath.replace('\\', '/')
	val fileName = normalized.substringAfterLast('/')
	val withoutExtension =
		if (fileName.endsWith(".png", ignoreCase = true)) {
			fileName.dropLast(4)
		} else {
			fileName
		}

	return withoutExtension.replace("#", "")
}

/**
 * Applies one imported texture to a document through TextureReconcile, reclaiming a missing code when possible.
 *
 * @param EditorDocument document The document receiving the texture.
 * @param String filePath The picked texture file path.
 * @param Int pixelWidth The image width in pixels.
 * @param Int pixelHeight The image height in pixels.
 * @param String? textureBasePath The texture base directory used to derive sub-paths.
 * @param Int noTextureScale The pixel-to-voxel divisor for the texture size entry.
 * @param String projectType The project kind recorded on the new texture entry.
 * @return ImportedTextureUpdate The updated document and assigned code.
 */
internal fun applyImportedTexture(
	document: EditorDocument,
	filePath: String,
	pixelWidth: Int,
	pixelHeight: Int,
	textureBasePath: String? = null,
	noTextureScale: Int = 2,
	projectType: String = "normal",
): ImportedTextureUpdate {
	val baseCode = textureCodeFromFilePath(filePath).ifEmpty { "texture" }
	val model =
		RuntimeModel(
			textures = document.texturesByCode,
			missingTextures = document.missingTexturesByCode,
			textureSizes =
				document.textureSizes.mapValues { entry ->
					InteropTextureSize(width = entry.value.width.toInt(), height = entry.value.height.toInt())
				},
			textureWidth = document.textureWidth,
			textureHeight = document.textureHeight,
			textureBasePath = textureBasePath,
		)
	val discovered =
		DiscoveredTexture(
			code = baseCode,
			filePath = filePath,
			pixelWidth = pixelWidth,
			pixelHeight = pixelHeight,
		)
	val result = TextureReconcile.reconcile(model, listOf(discovered), noTextureScale, textureBasePath)
	val accepted = result.accepted.firstOrNull() ?: return ImportedTextureUpdate(document = document, code = TextureCode(baseCode))
	val assignedCode = accepted.code
	val acceptedEntry = result.model.textures[assignedCode]
	val textures =
		if (acceptedEntry != null && acceptedEntry.projectType != projectType) {
			result.model.textures + (assignedCode to acceptedEntry.copy(projectType = projectType))
		} else {
			result.model.textures
		}

	// document: document fields texturesByCode, missingTexturesByCode, and textureSizes
	val updated =
		document.copy(
			texturesByCode = textures,
			missingTexturesByCode = result.model.missingTextures,
			textureSizes =
				result.model.textureSizes.mapValues { entry ->
					Sized(entry.value.width.toDouble(), entry.value.height.toDouble())
				},
		)

	return ImportedTextureUpdate(document = updated, code = assignedCode)
}

/**
 * Reads, validates, and imports one picked PNG texture into the editing session.
 *
 * @param EditorSession session The session whose document receives the texture.
 * @param FileSystem fileSystem The file system used to read the picked file.
 * @param String filePath The picked texture path.
 * @param String? textureBasePath The texture base directory used to derive sub-paths.
 * @param Int noTextureScale The pixel-to-voxel divisor for the texture size entry.
 * @param String projectType The project kind recorded on the new texture entry.
 * @return TextureImportOutcome The imported code or a localized failure message.
 */
internal fun importTextureFile(
	session: EditorSession,
	fileSystem: FileSystem,
	filePath: String,
	textureBasePath: String? = null,
	noTextureScale: Int = 2,
	projectType: String = "normal",
): TextureImportOutcome {
	val bytes =
		try {
			fileSystem.read(filePath.toPath()) { readByteArray() }
		} catch (exception: Exception) {
			return TextureImportOutcome.Failed(UiStrings.textureImportReadFailed)
		}
	val dimensions = readPngDimensions(bytes)

	if (dimensions == null) {
		return TextureImportOutcome.Failed(UiStrings.textureImportInvalidPng)
	}

	if (dimensions.width % 8 != 0 || dimensions.height % 8 != 0) {
		return TextureImportOutcome.Failed(UiStrings.textureImportInvalidSize(dimensions.width, dimensions.height))
	}

	var importedCode: TextureCode? = null

	session.updateDocument { current ->
		val update =
			applyImportedTexture(
				document = current,
				filePath = filePath,
				pixelWidth = dimensions.width,
				pixelHeight = dimensions.height,
				textureBasePath = textureBasePath,
				noTextureScale = noTextureScale,
				projectType = projectType,
			)
		importedCode = update.code

		update.document
	}

	val finalCode = importedCode

	if (finalCode == null) {
		return TextureImportOutcome.Failed(UiStrings.textureImportReadFailed)
	}

	return TextureImportOutcome.Imported(finalCode)
}

/**
 * Parses the width and height text fields and checks the multiple-of-eight rule against the scale.
 *
 * @param String widthText The edited width text.
 * @param String heightText The edited height text.
 * @param Double scale The pixels-per-voxel scale.
 * @return TextureSizeValidation The parsed dimensions or the validation failure.
 */
internal fun validateTextureSizeInput(widthText: String, heightText: String, scale: Double): TextureSizeValidation {
	val width = widthText.trim().toIntOrNull()
	val height = heightText.trim().toIntOrNull()

	if (width == null || height == null) {
		return TextureSizeValidation.InvalidValues
	}

	if (((scale * width) % 8.0) != 0.0 || ((scale * height) % 8.0) != 0.0) {
		return TextureSizeValidation.InvalidMultipleOfEight
	}

	return TextureSizeValidation.Valid(width = width, height = height)
}