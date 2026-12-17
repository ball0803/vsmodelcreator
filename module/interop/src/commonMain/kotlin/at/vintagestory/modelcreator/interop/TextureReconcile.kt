package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.TextureEntry

/**
 * One texture file discovered on disk or handed by the storage watcher.
 *
 * @property String? code The requested code, or null to derive it from the file name.
 * @property String filePath The file path of the PNG.
 * @property Int pixelWidth The image width in pixels.
 * @property Int pixelHeight The image height in pixels.
 */
data class DiscoveredTexture(
	val code: String? = null,
	val filePath: String,
	val pixelWidth: Int,
	val pixelHeight: Int,
)

/**
 * One texture that was refused because its dimensions are not a multiple of eight.
 *
 * @property String? code The requested code, or null when it was derived from the file name.
 * @property String filePath The refused file path.
 * @property String reason The message naming the offending dimensions.
 */
data class RejectedTexture(
	val code: String?,
	val filePath: String,
	val reason: String,
)

/**
 * One texture accepted by a reconcile pass.
 *
 * @property TextureCode code The final code assigned to the texture.
 * @property String? requestedCode The code requested before any collision suffix or missing-code reclaim.
 * @property String filePath The accepted file path.
 * @property Boolean isNew True when the texture created or reclaimed an entry.
 * @property Boolean reclaimedMissingCode True when a filename matched a missing-texture record.
 */
data class AcceptedTexture(
	val code: TextureCode,
	val requestedCode: String?,
	val filePath: String,
	val isNew: Boolean,
	val reclaimedMissingCode: Boolean,
)

/**
 * The outcome of reconciling a model's texture table against discovered files.
 *
 * @property RuntimeModel model The updated model with refreshed texture entries and sizes.
 * @property List<AcceptedTexture> accepted The textures that were loaded or refreshed.
 * @property List<RejectedTexture> rejected The textures refused for an invalid size.
 */
data class TextureReconcileResult(
	val model: RuntimeModel,
	val accepted: List<AcceptedTexture>,
	val rejected: List<RejectedTexture>,
)

/**
 * The outcome of re-importing one already-known texture after its file changed.
 *
 * @property Boolean accepted True when the refreshed image passed the size check.
 * @property RuntimeModel model The model, with only the refreshed texture entry changed on success.
 * @property RejectedTexture? rejected The refusal when the refreshed image was invalid, otherwise null.
 */
data class ReimportResult(
	val accepted: Boolean,
	val model: RuntimeModel,
	val rejected: RejectedTexture? = null,
)

/**
 * Reconciles a model's texture entries, resolved paths, missing codes, and size table.
 *
 * The rules follow the Java Project texture loader: a PNG whose width or height is not a multiple of
 * eight is refused with a message naming the size, a filename matching a missing texture's path
 * reclaims that missing code, a colliding code with a different path keeps the original entry and
 * assigns the newcomer a numbered suffix, and an accepted load records its model-unit size from the
 * pixel dimensions divided by the texture scale.
 */
object TextureReconcile {
	/**
	 * Returns the refusal message for an invalid texture size, or null when both sides are multiples of eight.
	 *
	 * The dimensions in the message keep the Java order of height then width.
	 *
	 * @param Int pixelWidth The image width in pixels.
	 * @param Int pixelHeight The image height in pixels.
	 * @return String? The refusal message, or null when the size is valid.
	 */
	fun validateTextureSize(pixelWidth: Int, pixelHeight: Int): String? {
		if (pixelWidth % 8 != 0 || pixelHeight % 8 != 0) {
			return "Cannot load this texture, the width or length is not a multiple of 8 (${pixelHeight}x$pixelWidth)"
		}

		return null
	}

	/**
	 * Reports whether both texture dimensions are multiples of eight.
	 *
	 * @param Int pixelWidth The image width in pixels.
	 * @param Int pixelHeight The image height in pixels.
	 * @return Boolean True when the texture size is accepted.
	 */
	fun isLoadableTextureSize(pixelWidth: Int, pixelHeight: Int): Boolean = validateTextureSize(pixelWidth, pixelHeight) == null

	/**
	 * Computes the model-unit texture size record from pixel dimensions and the no-texture scale.
	 *
	 * @param Int pixelWidth The image width in pixels.
	 * @param Int pixelHeight The image height in pixels.
	 * @param Int noTextureScale The divisor preference, defaulting to two.
	 * @return TextureSize The recorded model-unit size.
	 */
	fun textureSizeEntry(pixelWidth: Int, pixelHeight: Int, noTextureScale: Int = 2): TextureSize {
		val divisor =
			if (noTextureScale <= 0) {
				1
			} else {
				noTextureScale
			}

		return TextureSize(width = pixelWidth / divisor, height = pixelHeight / divisor)
	}

	/**
	 * Reconciles a model with a batch of discovered texture files in order.
	 *
	 * @param RuntimeModel model The model to reconcile.
	 * @param List<DiscoveredTexture> discovered The discovered textures in load order.
	 * @param Int noTextureScale The pixel-to-model-unit divisor, defaulting to two.
	 * @param String? textureBasePath The texture base directory to strip from derived sub-paths.
	 * @return TextureReconcileResult The updated model and accepted or rejected outcomes.
	 */
	fun reconcile(
		model: RuntimeModel,
		discovered: List<DiscoveredTexture>,
		noTextureScale: Int = 2,
		textureBasePath: String? = model.textureBasePath,
	): TextureReconcileResult {
		val textures = LinkedHashMap(model.textures)
		val texturePaths = LinkedHashMap(model.texturePaths)
		val missingTextures = LinkedHashMap(model.missingTextures)
		val textureSizes = LinkedHashMap(model.textureSizes)
		val accepted = ArrayList<AcceptedTexture>()
		val rejected = ArrayList<RejectedTexture>()

		for (source in discovered) {
			val refusal = validateTextureSize(source.pixelWidth, source.pixelHeight)

			if (refusal != null) {
				rejected += RejectedTexture(source.code, source.filePath, refusal)

				continue
			}

			val requestedCode = resolveRequestedCode(source)
			val requestedTextureCode = TextureCode(requestedCode)
			val missingMatches =
				if (textures.containsKey(requestedTextureCode)) {
					emptyList()
				} else {
					missingTextures.entries
						.filter { entry -> missingFilename(entry.value).equals(requestedCode, ignoreCase = true) }
						.map { entry -> entry.key to entry.value }
				}

			if (missingMatches.isNotEmpty()) {
				val entry =
					TextureEntry(
						code = requestedTextureCode,
						filePath = source.filePath,
						projectType = "normal",
						width = source.pixelWidth,
						height = source.pixelHeight,
					)

				for (missingMatch in missingMatches) {
					val missingCode = missingMatch.first

					textures[missingCode] =
						entry.copy(
							code = missingCode,
							filePath = source.filePath,
							width = source.pixelWidth,
							height = source.pixelHeight,
						)
					texturePaths[missingCode] = deriveTextureSubPath(source.filePath, textureBasePath)
					missingTextures.remove(missingCode)
				}

				val firstReclaimedCode = missingMatches.first().first
				textureSizes[TextureCode(requestedCode)] = textureSizeEntry(source.pixelWidth, source.pixelHeight, noTextureScale)
				accepted += AcceptedTexture(firstReclaimedCode, source.code, source.filePath, true, true)

				continue
			}

			val existing = textures[requestedTextureCode]

			if (existing != null) {
				if (existing.filePath.equals(source.filePath, ignoreCase = true)) {
					textures[requestedTextureCode] =
						TextureEntry(
							code = requestedTextureCode,
							filePath = source.filePath,
							projectType = existing.projectType,
							width = source.pixelWidth,
							height = source.pixelHeight,
						)
					texturePaths[requestedTextureCode] = deriveTextureSubPath(source.filePath, textureBasePath)
					textureSizes[TextureCode(requestedCode)] = textureSizeEntry(source.pixelWidth, source.pixelHeight, noTextureScale)
					accepted += AcceptedTexture(requestedTextureCode, source.code, source.filePath, false, false)
				} else {
					val assignedCode = nextAvailableCode(requestedCode, textures)
					textures[assignedCode] =
						TextureEntry(
							code = assignedCode,
							filePath = source.filePath,
							projectType = "normal",
							width = source.pixelWidth,
							height = source.pixelHeight,
						)
					texturePaths[assignedCode] = deriveTextureSubPath(source.filePath, textureBasePath)
					textureSizes[assignedCode] = textureSizeEntry(source.pixelWidth, source.pixelHeight, noTextureScale)
					accepted += AcceptedTexture(assignedCode, source.code, source.filePath, false, false)
				}

				continue
			}

			textures[requestedTextureCode] =
				TextureEntry(
					code = requestedTextureCode,
					filePath = source.filePath,
					projectType = "normal",
					width = source.pixelWidth,
					height = source.pixelHeight,
				)
			texturePaths[requestedTextureCode] = deriveTextureSubPath(source.filePath, textureBasePath)
			textureSizes[requestedTextureCode] = textureSizeEntry(source.pixelWidth, source.pixelHeight, noTextureScale)
			accepted += AcceptedTexture(requestedTextureCode, source.code, source.filePath, true, false)
		}

		val updated =
			model.copy(
				textures = textures,
				texturePaths = texturePaths,
				missingTextures = missingTextures,
				textureSizes = textureSizes,
			)

		return TextureReconcileResult(model = updated, accepted = accepted, rejected = rejected)
	}

	/**
	 * Refreshes one existing texture entry in place after its file changed on disk.
	 *
	 * The code, every element, animation, UV, and texture-size entry stay untouched; an image whose
	 * dimensions are no longer multiples of eight is refused so a bad save cannot blank a face.
	 *
	 * @param RuntimeModel model The model holding the texture.
	 * @param TextureCode code The code of the texture to refresh.
	 * @param DiscoveredTexture refreshed The refreshed image metadata.
	 * @return ReimportResult The accepted or refused outcome with the resulting model.
	 */
	fun reimportTexture(model: RuntimeModel, code: TextureCode, refreshed: DiscoveredTexture): ReimportResult {
		val refusal = validateTextureSize(refreshed.pixelWidth, refreshed.pixelHeight)

		if (refusal != null) {
			return ReimportResult(
				accepted = false,
				model = model,
				rejected = RejectedTexture(code.value, refreshed.filePath, refusal),
			)
		}

		val existing = model.textures[code]
		val filePath = refreshed.filePath.ifEmpty { existing?.filePath ?: "" }
		val textures = LinkedHashMap(model.textures)
		textures[code] =
			TextureEntry(
				code = code,
				filePath = filePath,
				projectType = existing?.projectType ?: "normal",
				width = refreshed.pixelWidth,
				height = refreshed.pixelHeight,
			)

		return ReimportResult(accepted = true, model = model.copy(textures = textures))
	}

	/**
	 * Drops texture entries, paths, and sizes no face refers to, matching Project.clearUnusedTextures.
	 *
	 * @param RuntimeModel model The model to prune.
	 * @return RuntimeModel The model with unused texture records removed.
	 */
	fun clearUnusedTextures(model: RuntimeModel): RuntimeModel {
		val usedCodes = LinkedHashSet<TextureCode>()

		collectUsedTextureCodes(model.elements, usedCodes)

		val filteredTextures = model.textures.filterKeys { code -> code in usedCodes }
		val filteredPaths = model.texturePaths.filterKeys { code -> code in usedCodes }
		val filteredSizes = model.textureSizes.filterKeys { code -> code in usedCodes }

		return model.copy(
			textures = filteredTextures,
			texturePaths = filteredPaths,
			textureSizes = filteredSizes,
		)
	}

	/**
	 * Collects every non-empty texture code referenced by any face in the element tree.
	 *
	 * @param List<Element> elements The elements to walk.
	 * @param MutableSet<TextureCode> output The sink receiving used texture codes.
	 */
	private fun collectUsedTextureCodes(elements: List<Element>, output: MutableSet<TextureCode>) {
		for (element in elements) {
			for (face in element.faces.values) {
				val code = face.textureCode

				if (code.value.isNotEmpty() && code.value != "null") {
					output += code
				}
			}

			collectUsedTextureCodes(element.children, output)
		}
	}

	/**
	 * Resolves the requested texture code from the source code or the file name.
	 *
	 * @param DiscoveredTexture source The discovered texture.
	 * @return String The requested code with any hash prefix removed.
	 */
	private fun resolveRequestedCode(source: DiscoveredTexture): String {
		val rawCode = source.code ?: source.filePath.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".png")

		return rawCode.replace("#", "")
	}

	/**
	 * Returns the file name portion of a missing texture's sub-path.
	 *
	 * @param String subPath The missing texture sub-path.
	 * @return String The sub-path's final file name.
	 */
	private fun missingFilename(subPath: String): String = subPath.replace('\\', '/').substringAfterLast('/')

	/**
	 * Finds the first numbered suffix after the requested code that is not already taken.
	 *
	 * @param String requestedCode The colliding requested code.
	 * @param Map<TextureCode, TextureEntry> textures The current texture table.
	 * @return TextureCode The available code with a numeric suffix.
	 */
	private fun nextAvailableCode(requestedCode: String, textures: Map<TextureCode, TextureEntry>): TextureCode {
		var suffix = 2

		while (true) {
			val candidate = TextureCode("$requestedCode$suffix")

			if (!textures.containsKey(candidate)) {
				return candidate
			}

			suffix++
		}
	}

	/**
	 * Derives a document sub-path from a texture file path by normalizing separators and stripping the suffix.
	 *
	 * @param String filePath The texture file path.
	 * @param String? textureBasePath The texture base directory to strip when the path lies inside it.
	 * @return String The derived document sub-path.
	 */
	private fun deriveTextureSubPath(filePath: String, textureBasePath: String? = null): String {
		val normalized = filePath.replace('\\', '/')
		val normalizedBase = textureBasePath?.replace('\\', '/')?.trimEnd('/')
		val withoutBase =
			if (!normalizedBase.isNullOrEmpty() && normalizedBase != "." && normalized.startsWith("$normalizedBase/")) {
				normalized.removePrefix("$normalizedBase/")
			} else {
				normalized
			}
		val withoutPrefix = withoutBase.removePrefix("./")
		val withoutSuffix = withoutPrefix.removeSuffix(".png")
		val assetMarker = "assets/textures/"

		if (withoutSuffix.contains(assetMarker)) {
			return withoutSuffix.substringAfter(assetMarker)
		}

		return withoutSuffix
	}
}