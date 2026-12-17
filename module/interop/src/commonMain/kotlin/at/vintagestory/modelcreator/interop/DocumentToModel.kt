package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.ActivityStoppedHandling
import at.vintagestory.modelcreator.format.document.AnimationEndHandling
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.runtime.model.Vector3

/**
 * The converted model together with any animation element names that had no target element.
 *
 * @property RuntimeModel model The converted runtime model.
 * @property Set<String> unresolvedAnimationElements The keyframe element names dropped because no element carries them.
 */
data class DocumentConversion(
	val model: RuntimeModel,
	val unresolvedAnimationElements: Set<String>,
)

/**
 * The result of resolving a document's texture map into loaded entries, resolved paths, and missing codes.
 *
 * @property Map<TextureCode, TextureEntry> entries The loaded texture entries.
 * @property Map<TextureCode, String> resolvedPaths The code to sub-path map with hash aliases resolved.
 * @property Map<TextureCode, String> missingTextures The codes whose files could not be located.
 */
private data class TextureResolution(
	val entries: Map<TextureCode, TextureEntry>,
	val resolvedPaths: Map<TextureCode, String>,
	val missingTextures: Map<TextureCode, String>,
)

/**
 * Converts a decoded VSMC document into the runtime model.
 *
 * The conversion mirrors the Java importer: every face starts disabled and only the faces listed in
 * the document are enabled, animation keyframe elements are resolved against element names, hash
 * texture values are copied from the code they alias, and every unresolved animation name is
 * reported for the post-load warning.
 */
object DocumentToModel {
	/**
	 * Converts a document into its runtime model.
	 *
	 * @param VsmcDocument document The decoded document.
	 * @param IngestOptions options The texture path resolution options.
	 * @return RuntimeModel The converted runtime model.
	 */
	fun convert(document: VsmcDocument, options: IngestOptions = IngestOptions()): RuntimeModel = convertReporting(document, options).model

	/**
	 * Converts a document into its runtime model and reports unresolved animation element names.
	 *
	 * @param VsmcDocument document The decoded document.
	 * @param IngestOptions options The texture path resolution options.
	 * @return DocumentConversion The converted model and unresolved animation element names.
	 */
	fun convertReporting(document: VsmcDocument, options: IngestOptions = IngestOptions()): DocumentConversion {
		val elementNames = LinkedHashSet<String>()

		collectDocumentElementNames(document.elements, elementNames)

		val elements = document.elements.map { element -> convertElement(element, options.projectType) }
		val unresolved = LinkedHashSet<String>()
		val animations = document.animations.map { animation -> convertAnimation(animation, elementNames, unresolved) }
		val textures = resolveTextures(document.textures, options)
		val textureSizes = LinkedHashMap<TextureCode, TextureSize>()

		for ((rawCode, size) in document.textureSizes) {
			textureSizes[TextureCode(rawCode.replace("#", ""))] = TextureSize(size.width, size.height)
		}

		val model =
			RuntimeModel(
				elements = elements,
				animations = animations,
				textures = textures.entries,
				texturePaths = textures.resolvedPaths,
				missingTextures = textures.missingTextures,
				textureSizes = textureSizes,
				textureWidth = document.textureWidth,
				textureHeight = document.textureHeight,
				editor = document.editor,
				ambientOcclusion = document.ambientOcclusion,
				textureBasePath = options.textureBasePath,
			)

		return DocumentConversion(model = model, unresolvedAnimationElements = unresolved)
	}

	/**
	 * Collects every element name in document order, including nested children.
	 *
	 * @param List<DocumentElement> elements The elements to walk.
	 * @param MutableSet<String> output The sink that receives each name.
	 */
	private fun collectDocumentElementNames(elements: List<DocumentElement>, output: MutableSet<String>) {
		for (element in elements) {
			output += element.name

			collectDocumentElementNames(element.children, output)
		}
	}

	/**
	 * Converts one document element and its descendant tree.
	 *
	 * @param DocumentElement documentElement The element to convert.
	 * @param String projectType The project kind recorded on every face.
	 * @return Element The runtime element.
	 */
	private fun convertElement(documentElement: DocumentElement, projectType: String): Element {
		val uv = documentElement.effectiveUv()
		val faces =
			BlockFacing.entries.associateWith { facing ->
				convertFace(documentElement.faces[documentSide(facing)], facing, projectType)
			}

		return Element(
			name = ElementId(documentElement.name),
			stepParentId = documentElement.stepParentName?.let { stepParentName -> ElementId(stepParentName) },
			from = documentVectorToRuntime(documentElement.from),
			to = documentVectorToRuntime(documentElement.to),
			originX = documentElement.rotationOrigin.x,
			originY = documentElement.rotationOrigin.y,
			originZ = documentElement.rotationOrigin.z,
			rotationX = documentElement.rotationX,
			rotationY = documentElement.rotationY,
			rotationZ = documentElement.rotationZ,
			rescale = false,
			renderInEditor = documentElement.renderInEditor,
			faces = faces,
			texUStart = uv.u,
			texVStart = uv.v,
			autoUnwrap = documentElement.autoUnwrap,
			shade = documentElement.shade,
			gradientShade = documentElement.gradientShade,
			climateColorMap = documentElement.climateColorMap ?: "",
			seasonColorMap = documentElement.seasonColorMap ?: "",
			renderPass = documentElement.renderPass,
			unwrapMode = documentElement.unwrapMode,
			unwrapRotation = documentElement.unwrapRotation,
			zOffset = documentElement.zOffset,
			windMode = -1,
			windData = 0,
			disableRandomDrawOffset = documentElement.disableRandomDrawOffset,
			children = documentElement.children.map { child -> convertElement(child, projectType) },
			attachmentPoints =
				documentElement.attachmentPoints.map { point ->
					AttachmentPoint(
						code = AttachmentPointId(point.code),
						stepChildIds = emptyList(),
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
	 * Converts one document face, leaving an unlisted face disabled like the Java importer.
	 *
	 * @param DocumentFace? documentFace The face entry, or null when the document omitted it.
	 * @param BlockFacing facing The side this face belongs to.
	 * @param String projectType The project kind recorded on the face.
	 * @return Face The runtime face.
	 */
	private fun convertFace(documentFace: DocumentFace?, facing: BlockFacing, projectType: String): Face {
		if (documentFace == null) {
			return Face(side = facing, enabled = false, projectType = projectType)
		}

		return Face(
			side = facing,
			textureCode = runtimeTextureCode(documentFace.textureCode),
			textureU = documentFace.uv.startU,
			textureV = documentFace.uv.startV,
			textureUEnd = documentFace.uv.endU,
			textureVEnd = documentFace.uv.endV,
			textureBound = false,
			cullface = false,
			enabled = documentFace.enabled,
			autoUV = documentFace.autoUv,
			snapUV = documentFace.snapUv,
			rotation = documentFace.rotation,
			windModes = documentFace.windMode,
			windData = documentFace.windData,
			frostable = documentFace.frostable,
			glow = documentFace.glow,
			hoveredVertex = -1,
			reflectiveMode = documentFace.reflectiveMode,
			projectType = projectType,
		)
	}

	/**
	 * Maps a runtime facing to its document side key.
	 *
	 * @param BlockFacing facing The runtime facing.
	 * @return DocumentFaceSide The document side.
	 */
	private fun documentSide(facing: BlockFacing): DocumentFaceSide =
		when (facing) {
			BlockFacing.NORTH -> DocumentFaceSide.NORTH
			BlockFacing.EAST -> DocumentFaceSide.EAST
			BlockFacing.SOUTH -> DocumentFaceSide.SOUTH
			BlockFacing.WEST -> DocumentFaceSide.WEST
			BlockFacing.UP -> DocumentFaceSide.UP
			BlockFacing.DOWN -> DocumentFaceSide.DOWN
		}

	/**
	 * Converts a document vector into the runtime vector.
	 *
	 * @param DocumentVector3 vector The document vector.
	 * @return Vector3 The runtime vector.
	 */
	private fun documentVectorToRuntime(vector: DocumentVector3): Vector3 = Vector3(vector.x, vector.y, vector.z)

	/**
	 * Converts a document face texture code, treating null and the literal "null" as no texture.
	 *
	 * @param String? rawCode The document texture code, possibly hash-prefixed.
	 * @return TextureCode The runtime texture code, empty when there is no texture.
	 */
	private fun runtimeTextureCode(rawCode: String?): TextureCode {
		if (rawCode == null || rawCode == "null") {
			return TextureCode("")
		}

		return TextureCode(rawCode.replace("#", ""))
	}

	/**
	 * Resolves a document texture map with the Java importer's hash alias semantics.
	 *
	 * A value beginning with "#" copies the named code's already-seen path into the resolved map, while
	 * the loader still tries to open the raw "#name" sub-path, which leaves the alias in the missing list.
	 *
	 * @param Map<String, String> textures The raw document texture map.
	 * @param IngestOptions options The texture base path, project type, and optional file probe.
	 * @return TextureResolution The resolved entries, paths, and missing codes.
	 */
	private fun resolveTextures(textures: Map<String, String>, options: IngestOptions): TextureResolution {
		val entries = LinkedHashMap<TextureCode, TextureEntry>()
		val resolvedPaths = LinkedHashMap<TextureCode, String>()
		val missingTextures = LinkedHashMap<TextureCode, String>()

		for ((rawKey, rawSubPath) in textures) {
			val code = TextureCode(rawKey.replace("#", ""))

			if (rawSubPath.startsWith("#")) {
				val targetCode = TextureCode(rawSubPath.replace("#", ""))
				val resolvedTarget = resolvedPaths[targetCode]

				if (resolvedTarget != null) {
					resolvedPaths[code] = resolvedTarget
				}

				missingTextures[code] = rawSubPath

				continue
			}

			resolvedPaths[code] = rawSubPath
			val relativeFilePath = "$rawSubPath.png"
			val baseFilePath = resolveTextureFilePath(rawSubPath, options.textureBasePath)
			val probe = options.textureFileExists

			if (probe == null) {
				entries[code] =
					TextureEntry(
						code = code,
						filePath = baseFilePath,
						projectType = options.projectType,
					)
			} else {
				val relativeExists = probe(relativeFilePath)
				val baseExists = baseFilePath != relativeFilePath && probe(baseFilePath)

				if (relativeExists || baseExists) {
					entries[code] =
						TextureEntry(
							code = code,
							filePath = if (relativeExists) relativeFilePath else baseFilePath,
							projectType = options.projectType,
						)
				} else {
					missingTextures[code] = rawSubPath
				}
			}
		}

		return TextureResolution(
			entries = entries,
			resolvedPaths = resolvedPaths,
			missingTextures = missingTextures,
		)
	}

	/**
	 * Resolves one document texture sub-path into a file path with the PNG suffix.
	 *
	 * @param String subPath The document sub-path without the extension.
	 * @param String? textureBasePath The optional base directory.
	 * @return String The resolved file path.
	 */
	private fun resolveTextureFilePath(subPath: String, textureBasePath: String?): String {
		if (textureBasePath.isNullOrEmpty()) {
			return "$subPath.png"
		}

		return "${textureBasePath.trimEnd('/')}/$subPath.png"
	}

	/**
	 * Converts a document animation, dropping keyframe elements whose names have no target element.
	 *
	 * @param DocumentAnimation documentAnimation The animation to convert.
	 * @param Set<String> elementNames The element names present in the tree.
	 * @param MutableSet<String> unresolved The sink receiving dropped keyframe element names.
	 * @return Animation The runtime animation.
	 */
	private fun convertAnimation(
		documentAnimation: DocumentAnimation,
		elementNames: Set<String>,
		unresolved: MutableSet<String>,
	): Animation {
		val frames = documentAnimation.keyframes.map { keyframe -> convertKeyframe(keyframe, elementNames, unresolved) }

		return Animation(
			name = AnimationId(documentAnimation.name),
			// Java leaves an absent code null and stores an authored code with its original casing.
			code = documentAnimation.code,
			quantityFrames = documentAnimation.quantityFrames,
			keyframes = frames,
			version = documentAnimation.version,
			onActivityStopped = convertActivityHandling(documentAnimation.onActivityStopped),
			onAnimationEnd = convertAnimationEndHandling(documentAnimation.onAnimationEnd),
		)
	}

	/**
	 * Converts one document keyframe into a runtime animation frame.
	 *
	 * @param DocumentKeyframe keyframe The keyframe to convert.
	 * @param Set<String> elementNames The element names present in the tree.
	 * @param MutableSet<String> unresolved The sink receiving dropped keyframe element names.
	 * @return AnimationFrame The runtime keyframe.
	 */
	private fun convertKeyframe(
		keyframe: DocumentKeyframe,
		elementNames: Set<String>,
		unresolved: MutableSet<String>,
	): AnimationFrame {
		val frameElements = ArrayList<AnimFrameElement>()

		for ((elementName, keyframeElement) in keyframe.elements) {
			if (elementName !in elementNames) {
				unresolved += elementName

				continue
			}

			frameElements += convertKeyframeElement(elementName, keyframeElement, keyframe.frame)
		}

		return AnimationFrame(
			frameNumber = keyframe.frame,
			elements = frameElements,
			isKeyFrame = true,
		)
	}

	/**
	 * Converts one keyframe element's authored channels into the flat runtime entry.
	 *
	 * @param String elementName The animated element name.
	 * @param DocumentKeyframeElement keyframeElement The authored channel values.
	 * @param Int frameNumber The keyframe's frame number.
	 * @return AnimFrameElement The runtime frame element.
	 */
	private fun convertKeyframeElement(
		elementName: String,
		keyframeElement: DocumentKeyframeElement,
		frameNumber: Int,
	): AnimFrameElement {
		val position = keyframeElement.resolvedPosition()
		val rotation = keyframeElement.resolvedRotation()
		val stretch = keyframeElement.resolvedStretch()

		return AnimFrameElement(
			animatedElementId = ElementId(elementName),
			positionSet = keyframeElement.positionSet,
			rotationSet = keyframeElement.rotationSet,
			stretchSet = keyframeElement.stretchSet,
			rotShortestDistanceX = keyframeElement.rotShortestDistanceX,
			rotShortestDistanceY = keyframeElement.rotShortestDistanceY,
			rotShortestDistanceZ = keyframeElement.rotShortestDistanceZ,
			offsetX = position.x,
			offsetY = position.y,
			offsetZ = position.z,
			stretchX = stretch.x,
			stretchY = stretch.y,
			stretchZ = stretch.z,
			rotationX = rotation.x,
			rotationY = rotation.y,
			rotationZ = rotation.z,
			originX = 0.0,
			originY = 0.0,
			originZ = 0.0,
			childElementIds = emptyList(),
			stepChildElementIds = emptyList(),
			attachmentPointIds = emptyList(),
			frameNumber = frameNumber,
			isKeyFrame = true,
		)
	}

	/**
	 * Maps the document activity-stopped handling onto its runtime enum.
	 *
	 * @param ActivityStoppedHandling handling The document handling value.
	 * @return EntityActivityStoppedHandling The runtime handling value.
	 */
	private fun convertActivityHandling(handling: ActivityStoppedHandling): EntityActivityStoppedHandling =
		when (handling) {
			ActivityStoppedHandling.PlayTillEnd -> EntityActivityStoppedHandling.PlayTillEnd
			ActivityStoppedHandling.Rewind -> EntityActivityStoppedHandling.Rewind
			ActivityStoppedHandling.Stop -> EntityActivityStoppedHandling.Stop
			ActivityStoppedHandling.EaseOut -> EntityActivityStoppedHandling.EaseOut
		}

	/**
	 * Maps the document animation-end handling onto its runtime enum.
	 *
	 * @param AnimationEndHandling handling The document handling value.
	 * @return EntityAnimationEndHandling The runtime handling value.
	 */
	private fun convertAnimationEndHandling(handling: AnimationEndHandling): EntityAnimationEndHandling =
		when (handling) {
			AnimationEndHandling.Repeat -> EntityAnimationEndHandling.Repeat
			AnimationEndHandling.Hold -> EntityAnimationEndHandling.Hold
			AnimationEndHandling.Stop -> EntityAnimationEndHandling.Stop
			AnimationEndHandling.EaseOut -> EntityAnimationEndHandling.EaseOut
		}
}