package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.VsmcWriteOptions
import at.vintagestory.modelcreator.format.document.ActivityStoppedHandling
import at.vintagestory.modelcreator.format.document.AnimationEndHandling
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentAttachmentPoint
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentTextureSize
import at.vintagestory.modelcreator.format.document.DocumentUvPoint
import at.vintagestory.modelcreator.format.document.DocumentUvRect
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3

/**
 * A converted document together with the advisory notices collected while converting.
 *
 * @property VsmcDocument document The converted document.
 * @property List<ExportNotice> notices The findings collected during conversion, empty when none fired.
 */
data class ModelToDocumentResult(
	val document: VsmcDocument,
	val notices: List<ExportNotice> = emptyList(),
)

/**
 * Converts the runtime model back into a writable VSMC document.
 *
 * The codec owns entity-mode gating and default omission, so this converter always populates the
 * element unwrap fields and the face table faithfully, and the codec decides which keys reach disk.
 */
object ModelToDocument {
	/**
	 * Converts a runtime model into a VSMC document.
	 *
	 * @param RuntimeModel model The runtime model to convert.
	 * @param VsmcWriteOptions options The write options controlling disabled faces.
	 * @return VsmcDocument The document ready for a codec to encode.
	 */
	fun convert(model: RuntimeModel, options: VsmcWriteOptions = VsmcWriteOptions()): VsmcDocument {
		val textures = compileTextures(model)
		val textureSizes = LinkedHashMap<String, DocumentTextureSize>()

		for ((code, size) in model.textureSizes) {
			textureSizes[code.value] = DocumentTextureSize(width = size.width, height = size.height)
		}

		return VsmcDocument(
			editor = model.editor,
			textureWidth = model.textureWidth,
			textureHeight = model.textureHeight,
			textureSizes = textureSizes,
			textures = textures,
			elements = model.elements.map { element -> convertElement(element, options) },
			animations = model.animations.map { animation -> convertAnimation(animation) },
			ambientOcclusion = model.ambientOcclusion,
		)
	}

	/**
	 * Converts a runtime model into a document and collects every export notice it triggers.
	 *
	 * @param RuntimeModel model The runtime model to convert.
	 * @param VsmcWriteOptions options The write options controlling disabled faces.
	 * @return ModelToDocumentResult The converted document and its notices.
	 */
	fun convertWithNotices(model: RuntimeModel, options: VsmcWriteOptions = VsmcWriteOptions()): ModelToDocumentResult =
		ModelToDocumentResult(document = convert(model, options), notices = collectExportNotices(model))

	/**
	 * Converts a runtime model and encodes it through the format registry.
	 *
	 * @param String fileName The destination file name used to select a codec.
	 * @param RuntimeModel model The runtime model to encode.
	 * @param FormatRegistry registry The codec registry.
	 * @param VsmcWriteOptions options The write options.
	 * @return ByteArray The encoded document bytes.
	 */
	fun encode(
		fileName: String,
		model: RuntimeModel,
		registry: FormatRegistry = FormatRegistry.default,
		options: VsmcWriteOptions = VsmcWriteOptions(),
	): ByteArray {
		val document = convert(model, options)

		return registry.encode(fileName, document, options)
	}

	/**
	 * Converts a runtime model, encodes it through the format registry, and reports every notice.
	 *
	 * @param String fileName The destination file name used to select a codec.
	 * @param RuntimeModel model The runtime model to encode.
	 * @param FormatRegistry registry The codec registry.
	 * @param VsmcWriteOptions options The write options.
	 * @return ExportResult The encoded document bytes and collected notices.
	 */
	fun encodeWithNotices(
		fileName: String,
		model: RuntimeModel,
		registry: FormatRegistry = FormatRegistry.default,
		options: VsmcWriteOptions = VsmcWriteOptions(),
	): ExportResult {
		val document = convert(model, options)

		return ExportResult(bytes = registry.encode(fileName, document, options), notices = collectExportNotices(model))
	}

	/**
	 * Collects every notice the document export can detect from the runtime model.
	 *
	 * Only findings with a concrete observable effect are reported: a value or reference the
	 * document cannot store, a texture with no writable file path, or a texture written without a
	 * model-unit size override.
	 *
	 * @param RuntimeModel model The runtime model about to be converted.
	 * @return List<ExportNotice> The notices in deterministic model order.
	 */
	private fun collectExportNotices(model: RuntimeModel): List<ExportNotice> {
		val notices = LinkedHashSet<ExportNotice>()
		val mountBackDropShape = model.editor.mountBackDropShape

		if (mountBackDropShape != null) {
			notices +=
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Document,
					null,
					ExportNoticeReason.UnsupportedValue("mountBackDropShape"),
				)
		}

		if (!model.ambientOcclusion) {
			notices +=
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Document,
					null,
					ExportNoticeReason.UnsupportedValue("ambientocclusion"),
				)
		}

		collectTextureNotices(model, notices)

		val elements = collectRuntimeElements(model.elements)
		val elementNames = LinkedHashSet<String>()

		for (element in elements) {
			val elementName = element.name.value
			elementNames += elementName

			if (element.rescale) {
				notices +=
					ExportNotice.UnsupportedChange(
						ExportEntityCategory.Element,
						elementName,
						ExportNoticeReason.UnsupportedValue("rescale"),
					)
			}

			if (element.windMode != -1) {
				notices +=
					ExportNotice.UnsupportedChange(
						ExportEntityCategory.Element,
						elementName,
						ExportNoticeReason.UnsupportedValue("windMode"),
					)
			}

			if (element.windData != 0) {
				notices +=
					ExportNotice.UnsupportedChange(
						ExportEntityCategory.Element,
						elementName,
						ExportNoticeReason.UnsupportedValue("windData"),
					)
			}
		}

		val unresolvedStepParents = StepParentResolver.resolve(model.elements).unresolved

		for ((childId, parentId) in unresolvedStepParents) {
			notices +=
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Element,
					childId.value,
					ExportNoticeReason.UnresolvedStepParent(parentId.value),
				)
		}

		collectAnimationNotices(model, elementNames, notices)

		return notices.toList()
	}

	/**
	 * Collects texture-path and texture-size notices from the runtime texture tables.
	 *
	 * @param RuntimeModel model The runtime model to inspect.
	 * @param MutableSet<ExportNotice> notices The sink receiving every notice.
	 */
	private fun collectTextureNotices(model: RuntimeModel, notices: MutableSet<ExportNotice>) {
		val compiledTextures = compileTextures(model)

		for ((code, subPath) in model.texturePaths) {
			if (code.value.isEmpty() || code.value == "null") {
				continue
			}

			if (subPath.isBlank()) {
				notices += ExportNotice.IncompleteTexture(code.value, ExportNoticeReason.TextureHasNoFilePath)
			}
		}

		for ((code, entry) in model.textures) {
			if (code.value.isEmpty() || code.value == "null") {
				continue
			}

			if (!model.texturePaths.containsKey(code)) {
				val derivedSubPath = deriveTextureSubPath(entry.filePath, model.textureBasePath)

				if (entry.filePath.isBlank() || derivedSubPath.isBlank()) {
					notices += ExportNotice.IncompleteTexture(code.value, ExportNoticeReason.TextureHasNoFilePath)
				}
			}
		}

		for (code in model.missingTextures.keys) {
			if (code.value.isEmpty() || code.value == "null") {
				continue
			}

			if (!compiledTextures.containsKey(code.value)) {
				notices += ExportNotice.IncompleteTexture(code.value, ExportNoticeReason.TextureHasNoFilePath)
			}
		}

		for (textureCode in compiledTextures.keys) {
			if (!model.textureSizes.containsKey(TextureCode(textureCode))) {
				notices += ExportNotice.IncompleteTexture(textureCode, ExportNoticeReason.MissingTextureSize)
			}
		}
	}

	/**
	 * Collects unresolved animation element notices while deduplicating repeated targets per animation.
	 *
	 * @param RuntimeModel model The runtime model to inspect.
	 * @param Set<String> elementNames The names present in the element tree.
	 * @param MutableSet<ExportNotice> notices The sink receiving every notice.
	 */
	private fun collectAnimationNotices(
		model: RuntimeModel,
		elementNames: Set<String>,
		notices: MutableSet<ExportNotice>,
	) {
		for (animation in model.animations) {
			val unresolvedNames = LinkedHashSet<String>()

			for (frame in animation.keyframes) {
				for (frameElement in frame.elements) {
					val animatedName = frameElement.animatedElementId.value

					if (animatedName !in elementNames) {
						unresolvedNames += animatedName
					}
				}
			}

			for (unresolvedName in unresolvedNames) {
				notices +=
					ExportNotice.UnsupportedChange(
						ExportEntityCategory.Animation,
						animation.name.value,
						ExportNoticeReason.UnresolvedAnimationElement(unresolvedName),
					)
			}
		}
	}

	/**
	 * Flattens an element forest in pre-order for deterministic notice collection.
	 *
	 * @param List<Element> roots The root elements to walk.
	 * @return List<Element> Every element in pre-order.
	 */
	private fun collectRuntimeElements(roots: List<Element>): List<Element> {
		val elements = ArrayList<Element>()

		for (root in roots) {
			elements += root
			elements += collectRuntimeElements(root.children)
		}

		return elements
	}

	/**
	 * Compiles the document texture table from the resolved paths and loaded texture entries.
	 *
	 * @param RuntimeModel model The model whose texture table is compiled.
	 * @return Map<String, String> The texture code to sub-path map.
	 */
	private fun compileTextures(model: RuntimeModel): Map<String, String> {
		val textures = LinkedHashMap<String, String>()

		for ((code, subPath) in model.texturePaths) {
			if (code.value.isEmpty() || code.value == "null") {
				continue
			}

			textures[code.value] = subPath
		}

		for ((code, entry) in model.textures) {
			if (code.value.isEmpty() || code.value == "null") {
				continue
			}

			if (!textures.containsKey(code.value)) {
				textures[code.value] = deriveTextureSubPath(entry.filePath, model.textureBasePath)
			}
		}

		return textures
	}

	/**
	 * Derives a document sub-path from a texture file path by normalizing separators and stripping the suffix.
	 *
	 * @param String filePath The texture entry's file path.
	 * @param String? textureBasePath The texture base directory to strip when the path lies inside it.
	 * @return String The document sub-path without the PNG suffix.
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

	/**
	 * Converts one runtime element and its descendant tree.
	 *
	 * @param Element element The runtime element to convert.
	 * @param VsmcWriteOptions options The write options controlling disabled faces.
	 * @return DocumentElement The converted document element.
	 */
	private fun convertElement(element: Element, options: VsmcWriteOptions): DocumentElement {
		val faces = LinkedHashMap<DocumentFaceSide, DocumentFace>()

		for (side in DocumentFaceSide.entries) {
			val facing = blockFacingFor(side)
			val face = element.faces[facing] ?: continue

			if (!face.enabled && !options.saveDisabledFaces) {
				continue
			}

			faces[side] = convertFace(face)
		}

		val derivedUv = derivedFaceUv(faces.values)
		val uv =
			if (element.texUStart == derivedUv.u && element.texVStart == derivedUv.v) {
				null
			} else {
				DocumentUvPoint(element.texUStart, element.texVStart)
			}

		return DocumentElement(
			name = element.name.value,
			stepParentName = element.stepParentId?.value,
			from = runtimeVectorToDocument(element.from),
			to = runtimeVectorToDocument(element.to),
			rotationOrigin = DocumentVector3(element.originX, element.originY, element.originZ),
			rotationX = element.rotationX,
			rotationY = element.rotationY,
			rotationZ = element.rotationZ,
			shade = element.shade,
			gradientShade = element.gradientShade,
			climateColorMap = element.climateColorMap.takeUnless { value -> value.isEmpty() },
			seasonColorMap = element.seasonColorMap.takeUnless { value -> value.isEmpty() },
			zOffset = element.zOffset,
			renderPass = element.renderPass,
			disableRandomDrawOffset = element.disableRandomDrawOffset,
			unwrapMode = element.unwrapMode,
			unwrapRotation = element.unwrapRotation,
			autoUnwrap = element.autoUnwrap,
			uv = uv,
			renderInEditor = element.renderInEditor,
			faces = faces,
			children = element.children.map { child -> convertElement(child, options) },
			attachmentPoints =
				element.attachmentPoints.map { point ->
					DocumentAttachmentPoint(
						code = point.code.value,
						posX = point.posX,
						posY = point.posY,
						posZ = point.posZ,
						rotationX = point.rotationX,
						rotationY = point.rotationY,
						rotationZ = point.rotationZ,
					)
				},
		)
	}

	/**
	 * Maps a document side key to the runtime facing.
	 *
	 * @param DocumentFaceSide side The document face side.
	 * @return BlockFacing The runtime facing.
	 */
	private fun blockFacingFor(side: DocumentFaceSide): BlockFacing =
		when (side) {
			DocumentFaceSide.NORTH -> BlockFacing.NORTH
			DocumentFaceSide.EAST -> BlockFacing.EAST
			DocumentFaceSide.SOUTH -> BlockFacing.SOUTH
			DocumentFaceSide.WEST -> BlockFacing.WEST
			DocumentFaceSide.UP -> BlockFacing.UP
			DocumentFaceSide.DOWN -> BlockFacing.DOWN
		}

	/**
	 * Converts one runtime face into its document representation.
	 *
	 * @param Face face The runtime face.
	 * @return DocumentFace The document face.
	 */
	private fun convertFace(face: Face): DocumentFace =
		DocumentFace(
			textureCode = face.textureCode.value.takeUnless { value -> value.isEmpty() || value == "null" },
			uv = DocumentUvRect(face.textureU, face.textureV, face.textureUEnd, face.textureVEnd),
			frostable = face.frostable,
			rotation = face.rotation,
			glow = face.glow,
			autoUv = face.autoUV,
			snapUv = face.snapUV,
			windMode = face.windModes,
			windData = face.windData,
			reflectiveMode = face.reflectiveMode,
			enabled = face.enabled,
		)

	/**
	 * Computes the derived element UV origin from the minimum enabled face start, matching Java's fallback.
	 *
	 * @param Collection<DocumentFace> faces The converted faces.
	 * @return DocumentUvPoint The minimum enabled face start, or 999 on both axes with no enabled face.
	 */
	private fun derivedFaceUv(faces: Collection<DocumentFace>): DocumentUvPoint {
		var startU = 999.0
		var startV = 999.0

		for (face in faces) {
			if (!face.enabled) {
				continue
			}

			startU = minOf(startU, face.uv.startU)
			startV = minOf(startV, face.uv.startV)
		}

		return DocumentUvPoint(startU, startV)
	}

	/**
	 * Converts a runtime vector into the document vector.
	 *
	 * @param Vector3 vector The runtime vector.
	 * @return DocumentVector3 The document vector.
	 */
	private fun runtimeVectorToDocument(vector: Vector3): DocumentVector3 = DocumentVector3(vector.x, vector.y, vector.z)

	/**
	 * Converts one runtime animation into its document representation.
	 *
	 * @param Animation animation The runtime animation.
	 * @return DocumentAnimation The document animation.
	 */
	private fun convertAnimation(animation: Animation): DocumentAnimation =
		DocumentAnimation(
			name = animation.name.value,
			version = animation.version,
			// Preserve an absent or literal null code; the codec applies Java getCode and exporter fallback on write.
			code = animation.code,
			quantityFrames = animation.quantityFrames,
			onActivityStopped = documentActivityHandling(animation.onActivityStopped),
			onAnimationEnd = documentAnimationEndHandling(animation.onAnimationEnd),
			keyframes = animation.keyframes.map { frame -> convertAnimationFrame(frame) },
		)

	/**
	 * Converts one runtime animation frame into a document keyframe.
	 *
	 * @param AnimationFrame frame The runtime frame.
	 * @return DocumentKeyframe The document keyframe.
	 */
	private fun convertAnimationFrame(frame: AnimationFrame): DocumentKeyframe {
		val elements = LinkedHashMap<String, DocumentKeyframeElement>()

		for (frameElement in frame.elements) {
			elements[frameElement.animatedElementId.value] = convertAnimationFrameElement(frameElement)
		}

		return DocumentKeyframe(
			frame = frame.frameNumber,
			elements = elements,
		)
	}

	/**
	 * Converts one flat runtime keyframe element back into its authored nullable channels.
	 *
	 * @param AnimFrameElement frameElement The runtime frame element.
	 * @return DocumentKeyframeElement The document keyframe element.
	 */
	private fun convertAnimationFrameElement(frameElement: AnimFrameElement): DocumentKeyframeElement =
		DocumentKeyframeElement(
			offsetX = if (frameElement.positionSet) frameElement.offsetX else null,
			offsetY = if (frameElement.positionSet) frameElement.offsetY else null,
			offsetZ = if (frameElement.positionSet) frameElement.offsetZ else null,
			rotationX = if (frameElement.rotationSet) frameElement.rotationX else null,
			rotationY = if (frameElement.rotationSet) frameElement.rotationY else null,
			rotationZ = if (frameElement.rotationSet) frameElement.rotationZ else null,
			stretchX = if (frameElement.stretchSet) frameElement.stretchX else null,
			stretchY = if (frameElement.stretchSet) frameElement.stretchY else null,
			stretchZ = if (frameElement.stretchSet) frameElement.stretchZ else null,
			rotShortestDistanceX = frameElement.rotShortestDistanceX,
			rotShortestDistanceY = frameElement.rotShortestDistanceY,
			rotShortestDistanceZ = frameElement.rotShortestDistanceZ,
		)

	/**
	 * Maps a runtime activity-stopped handling onto its document enum.
	 *
	 * @param EntityActivityStoppedHandling handling The runtime handling value.
	 * @return ActivityStoppedHandling The document handling value.
	 */
	private fun documentActivityHandling(handling: EntityActivityStoppedHandling): ActivityStoppedHandling =
		when (handling) {
			EntityActivityStoppedHandling.PlayTillEnd -> ActivityStoppedHandling.PlayTillEnd
			EntityActivityStoppedHandling.Rewind -> ActivityStoppedHandling.Rewind
			EntityActivityStoppedHandling.Stop -> ActivityStoppedHandling.Stop
			EntityActivityStoppedHandling.EaseOut -> ActivityStoppedHandling.EaseOut
		}

	/**
	 * Maps a runtime animation-end handling onto its document enum.
	 *
	 * @param EntityAnimationEndHandling handling The runtime handling value.
	 * @return AnimationEndHandling The document handling value.
	 */
	private fun documentAnimationEndHandling(handling: EntityAnimationEndHandling): AnimationEndHandling =
		when (handling) {
			EntityAnimationEndHandling.Repeat -> AnimationEndHandling.Repeat
			EntityAnimationEndHandling.Hold -> AnimationEndHandling.Hold
			EntityAnimationEndHandling.Stop -> AnimationEndHandling.Stop
			EntityAnimationEndHandling.EaseOut -> AnimationEndHandling.EaseOut
		}
}