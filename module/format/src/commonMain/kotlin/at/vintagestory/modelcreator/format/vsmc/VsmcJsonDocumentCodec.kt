package at.vintagestory.modelcreator.format.vsmc

import at.vintagestory.modelcreator.format.DocumentCodec
import at.vintagestory.modelcreator.format.DocumentReadResult
import at.vintagestory.modelcreator.format.FileKind
import at.vintagestory.modelcreator.format.VsmcWriteOptions
import at.vintagestory.modelcreator.format.document.ActivityStoppedHandling
import at.vintagestory.modelcreator.format.document.AnimationEndHandling
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentAttachmentPoint
import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceDimension
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentGroup
import at.vintagestory.modelcreator.format.document.DocumentGroupChild
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentTextureSize
import at.vintagestory.modelcreator.format.document.DocumentUvPoint
import at.vintagestory.modelcreator.format.document.DocumentUvRect
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.floor

/**
 * The VSMC JSON document codec.
 *
 * It reproduces the Java Importer's lenient reading and the Java Exporter's conditional writing: an
 * unknown key is skipped and reported in the read result, defaults are omitted on save, and the
 * element, face, animation and attachment field names are the game's contract verbatim.
 */
@OptIn(ExperimentalSerializationApi::class)
class VsmcJsonDocumentCodec : DocumentCodec {
	override val kind: FileKind = FileKind.VsmcJson

	override val formatId: String = "vsmc-json"

	private val readerJson =
		Json {
			ignoreUnknownKeys = true
			isLenient = true
			allowComments = true
			allowTrailingComma = true
		}

	private val writerJson =
		Json {
			prettyPrint = true
			prettyPrintIndent = "\t"
		}

	override fun matchesContent(content: ByteArray): Boolean {
		val text = content.decodeToString().removePrefix("\uFEFF")
		val parsed =
			try {
				readerJson.parseToJsonElement(text)
			} catch (exception: Exception) {
				return false
			}

		val root = parsed as? JsonObject ?: return false
		val knownRootKeys = setOf("editor", "textureWidth", "textureHeight", "textureSizes", "textures", "elements", "animations", "ambientocclusion")

		return root.keys.any { key -> key in knownRootKeys }
	}

	override fun decode(content: ByteArray): DocumentReadResult {
		val text = content.decodeToString().removePrefix("\uFEFF")
		val diagnostics = ReadDiagnostics()

		return try {
			val parsed = readerJson.parseToJsonElement(text)
			val root = parsed as? JsonObject ?: return DocumentReadResult.Failed("The document root is not a JSON object")

			DocumentReadResult.Decoded(
				document = readRoot(root, diagnostics),
				warnings = diagnostics.warnings.toList(),
				ignoredKeys = diagnostics.ignoredKeys.toList(),
				unresolvedAnimationElements = diagnostics.unresolvedAnimationElements.toSet(),
			)
		} catch (exception: Exception) {
			DocumentReadResult.Failed(
				reason = exception.message ?: "The document could not be parsed",
				warnings = diagnostics.warnings.toList(),
				ignoredKeys = diagnostics.ignoredKeys.toList(),
				unresolvedAnimationElements = diagnostics.unresolvedAnimationElements.toSet(),
			)
		}
	}

	override fun encode(document: VsmcDocument, options: VsmcWriteOptions): ByteArray {
		val root = encodeRoot(document, options)

		return writerJson.encodeToString(JsonElement.serializer(), root).encodeToByteArray()
	}

	/**
	 * Reads the root object, applying the Java importer's defaults and key order.
	 *
	 * @param JsonObject root The parsed root JSON object.
	 * @param ReadDiagnostics diagnostics The diagnostics sink for warnings and ignored keys.
	 * @return VsmcDocument The parsed document.
	 */
	private fun readRoot(root: JsonObject, diagnostics: ReadDiagnostics): VsmcDocument {
		val knownKeys =
			setOf(
				"editor",
				"textureWidth",
				"textureHeight",
				"textureSizes",
				"textures",
				"elements",
				"animations",
				"ambientocclusion",
			)

		recordIgnoredKeys(root, knownKeys, "", diagnostics)

		val editor =
			(root["editor"] as? JsonObject)?.let { editorObject -> readEditor(editorObject, "editor", diagnostics) }
				?: DocumentEditor()

		// document: root field textureWidth
		val textureWidth = root["textureWidth"]?.intValue() ?: 16

		// document: root field textureHeight
		val textureHeight = root["textureHeight"]?.intValue() ?: 16

		// document: root field textureSizes
		val textureSizes =
			(root["textureSizes"] as? JsonObject)?.let { sizesObject -> readTextureSizes(sizesObject, "textureSizes", diagnostics) }
				?: emptyMap()

		// document: root field textures
		val textures =
			(root["textures"] as? JsonObject)?.let { texturesObject -> readTextures(texturesObject, diagnostics) }
				?: emptyMap()

		// document: root field elements
		val elements =
			(root["elements"] as? JsonArray)?.let { elementArray -> readElements(elementArray, "elements", diagnostics) }
				?: emptyList()

		val elementNames = LinkedHashSet<String>()

		collectElementNames(elements, elementNames)

		// document: root field ambientocclusion, read but never written
		var ambientOcclusion = true
		val ambientElement = root["ambientocclusion"]

		if (ambientElement != null) {
			val parsed = ambientElement.booleanValue()

			if (parsed != null) {
				ambientOcclusion = parsed
			}
		}

		var animations = emptyList<DocumentAnimation>()
		val animationElement = root["animations"]

		if (animationElement is JsonArray) {
			val parsedAnimations = ArrayList<DocumentAnimation>()

			for ((animationIndex, entry) in animationElement.withIndex()) {
				val animationObject = entry as? JsonObject ?: continue
				val animation = readAnimation(animationObject, "animations[$animationIndex]", elementNames, diagnostics) ?: continue

				parsedAnimations += animation
			}

			animations = parsedAnimations

			if (diagnostics.unresolvedAnimationElements.isNotEmpty()) {
				diagnostics.warnings +=
					"While loading the animations, the following elements were not found and thus their keyframe elements for not loaded:\n" +
					diagnostics.unresolvedAnimationElements.joinToString(separator = "") { name -> "-$name\n" }
			}
		}

		return VsmcDocument(
			editor = editor,
			textureWidth = textureWidth,
			textureHeight = textureHeight,
			textureSizes = textureSizes,
			textures = textures,
			elements = elements,
			animations = animations,
			ambientOcclusion = ambientOcclusion,
		)
	}

	/**
	 * Reads the editor settings block.
	 *
	 * @param JsonObject editorObject The editor JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentEditor The parsed settings.
	 */
	private fun readEditor(editorObject: JsonObject, pathPrefix: String, diagnostics: ReadDiagnostics): DocumentEditor {
		val knownKeys = setOf("backDropShape", "collapsedPaths", "allAngles", "entityTextureMode", "singleTexture", "mountBackDropShape", "groups")

		recordIgnoredKeys(editorObject, knownKeys, pathPrefix, diagnostics)

		// document: editor field singleTexture, deprecated alias read before entityTextureMode
		val singleTexture = editorObject["singleTexture"]?.booleanValue()

		// document: editor field entityTextureMode
		val entityTexture = editorObject["entityTextureMode"]?.booleanValue()

		// document: editor field backDropShape
		val backDropShape = editorObject["backDropShape"]?.stringValue()

		// document: editor field collapsedPaths
		val collapsedPaths = editorObject["collapsedPaths"]?.stringValue()

		// document: editor field mountBackDropShape, read but never written
		val mountBackDropShape = editorObject["mountBackDropShape"]?.stringValue()

		// document: editor field allAngles
		val allAngles = editorObject["allAngles"]?.booleanValue() ?: false

		// document: editor field groups
		val groups =
			(editorObject["groups"] as? JsonArray)
				?.let { groupArray -> readGroups(groupArray, childPath(pathPrefix, "groups"), diagnostics) }
				?: emptyList()

		return DocumentEditor(
			backDropShape = backDropShape,
			collapsedPaths = collapsedPaths,
			allAngles = allAngles,
			entityTextureMode = entityTexture ?: singleTexture ?: false,
			mountBackDropShape = mountBackDropShape,
			groups = groups,
		)
	}

	/**
	 * Reads the optional editor group layers, skipping entries without a usable id.
	 *
	 * @param JsonArray array The groups JSON array.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return List<DocumentGroup> The parsed groups in document order.
	 */
	private fun readGroups(array: JsonArray, pathPrefix: String, diagnostics: ReadDiagnostics): List<DocumentGroup> {
		val groups = ArrayList<DocumentGroup>()

		for ((groupIndex, entry) in array.withIndex()) {
			val groupObject = entry as? JsonObject ?: continue
			val group = readGroup(groupObject, "$pathPrefix[$groupIndex]", diagnostics) ?: continue

			groups.add(group)
		}

		return groups
	}

	/**
	 * Reads one group layer and its child references.
	 *
	 * @param JsonObject groupObject The group JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentGroup? The parsed group, or null when it has no usable id.
	 */
	private fun readGroup(groupObject: JsonObject, pathPrefix: String, diagnostics: ReadDiagnostics): DocumentGroup? {
		val knownKeys = setOf("id", "name", "visible", "collapsed", "children")

		recordIgnoredKeys(groupObject, knownKeys, pathPrefix, diagnostics)

		// document: editor group field id
		val id = groupObject["id"]?.stringValue()

		if (id == null || id.isEmpty()) {
			return null
		}

		// document: editor group field name
		val name = groupObject["name"]?.stringValue() ?: id

		// document: editor group field visible
		val visible = groupObject["visible"]?.booleanValue() ?: true

		// document: editor group field collapsed
		val collapsed = groupObject["collapsed"]?.booleanValue() ?: false

		// document: editor group field children
		val children =
			(groupObject["children"] as? JsonArray)
				?.let { childArray -> readGroupChildren(childArray, childPath(pathPrefix, "children"), diagnostics) }
				?: emptyList()

		return DocumentGroup(
			id = id,
			name = name,
			visible = visible,
			collapsed = collapsed,
			children = children,
		)
	}

	/**
	 * Reads group child references, skipping unknown child shapes gracefully.
	 *
	 * @param JsonArray array The group children JSON array.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return List<DocumentGroupChild> The parsed child references.
	 */
	private fun readGroupChildren(array: JsonArray, pathPrefix: String, diagnostics: ReadDiagnostics): List<DocumentGroupChild> {
		val children = ArrayList<DocumentGroupChild>()

		for ((childIndex, entry) in array.withIndex()) {
			val childObject = entry as? JsonObject ?: continue
			val childPath = "$pathPrefix[$childIndex]"

			recordIgnoredKeys(childObject, setOf("element", "group"), childPath, diagnostics)
			val elementName = childObject["element"]?.stringValue()
			val groupId = childObject["group"]?.stringValue()
			val child =
				when {
					elementName != null -> DocumentGroupChild.ElementRef(elementName)
					groupId != null -> DocumentGroupChild.GroupRef(groupId)
					else -> null
				}

			if (child != null) {
				children.add(child)
			}
		}

		return children
	}

	/**
	 * Reads the texture code to path map.
	 *
	 * @param JsonObject texturesObject The textures JSON object.
	 * @param ReadDiagnostics diagnostics The diagnostics sink for malformed values.
	 * @return Map<String, String> The texture map in document order.
	 */
	private fun readTextures(texturesObject: JsonObject, diagnostics: ReadDiagnostics): Map<String, String> {
		val textures = LinkedHashMap<String, String>()

		for ((code, value) in texturesObject) {
			// document: root field textures
			val text = value.stringValue()

			if (text != null) {
				textures[code] = text
			} else {
				diagnostics.warnings += "textures.$code is not a string and was skipped"
			}
		}

		return textures
	}

	/**
	 * Reads the per-texture size overrides, stripping a leading hash from each key like the Java importer.
	 *
	 * @param JsonObject sizesObject The textureSizes JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return Map<String, DocumentTextureSize> The size map in document order.
	 */
	private fun readTextureSizes(sizesObject: JsonObject, pathPrefix: String, diagnostics: ReadDiagnostics): Map<String, DocumentTextureSize> {
		val sizes = LinkedHashMap<String, DocumentTextureSize>()

		for ((code, value) in sizesObject) {
			// document: root field textureSizes
			val array = value as? JsonArray

			if (array == null || array.size < 2) {
				diagnostics.warnings += "$pathPrefix.$code is not a two-element size array and was skipped"

				continue
			}

			val width = array[0].intValue()
			val height = array[1].intValue()

			if (width == null || height == null) {
				diagnostics.warnings += "$pathPrefix.$code has a non-numeric size and was skipped"

				continue
			}

			sizes[code.replace("#", "")] = DocumentTextureSize(width, height)
		}

		return sizes
	}

	/**
	 * Reads an element array, skipping entries that lack usable bounds.
	 *
	 * @param JsonArray array The elements JSON array.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return List<DocumentElement> The parsed elements in document order.
	 */
	private fun readElements(array: JsonArray, pathPrefix: String, diagnostics: ReadDiagnostics): List<DocumentElement> {
		val elements = ArrayList<DocumentElement>()

		for ((elementIndex, entry) in array.withIndex()) {
			val elementObject = entry as? JsonObject ?: continue
			val element = readElement(elementObject, "$pathPrefix[$elementIndex]", diagnostics) ?: continue

			elements += element
		}

		return elements
	}

	/**
	 * Reads one element and its nested children, attachments and faces.
	 *
	 * @param JsonObject elementObject The element JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentElement? The parsed element, or null when its required bounds are missing.
	 */
	private fun readElement(elementObject: JsonObject, pathPrefix: String, diagnostics: ReadDiagnostics): DocumentElement? {
		val knownKeys =
			setOf(
				"name",
				"comment",
				"stepParentName",
				"from",
				"to",
				"rotationOrigin",
				"rotationX",
				"rotationY",
				"rotationZ",
				"shade",
				"gradientShade",
				"climateColorMap",
				"seasonColorMap",
				"zOffset",
				"renderPass",
				"disableRandomDrawOffset",
				"unwrapMode",
				"unwrapRotation",
				"autoUnwrap",
				"uv",
				"renderInEditor",
				"faces",
				"children",
				"attachmentpoints",
			)

		recordIgnoredKeys(elementObject, knownKeys, pathPrefix, diagnostics)

		// document: element field name
		var name = "Element"
		val nameElement = elementObject["name"]

		if (nameElement != null) {
			val parsed = nameElement.stringValue()

			if (parsed != null) {
				name = parsed
			}
		}

		// document: element field stepParentName, with legacy comment falling back to the name
		var stepParentName: String? = null
		val stepParentElement = elementObject["stepParentName"]
		val stepParentValue = stepParentElement?.stringValue()

		if (stepParentValue != null) {
			stepParentName = stepParentValue
		} else {
			val commentElement = elementObject["comment"]

			if (commentElement != null) {
				val parsedComment = commentElement.stringValue()

				if (parsedComment != null) {
					name = parsedComment
				}
			}
		}

		// document: element field from
		val from = readVector3(elementObject["from"] as? JsonArray)

		// document: element field to
		val to = readVector3(elementObject["to"] as? JsonArray)

		if (from == null || to == null) {
			diagnostics.warnings += "$pathPrefix has no usable from or to corner and was skipped"

			return null
		}

		// document: element field rotationOrigin
		val rotationOrigin =
			(elementObject["rotationOrigin"] as? JsonArray)?.let { originArray -> readVector3(originArray) }
				?: DocumentVector3.ZERO

		// document: element field rotationX
		val rotationX = elementObject["rotationX"]?.doubleValue() ?: 0.0

		// document: element field rotationY
		val rotationY = elementObject["rotationY"]?.doubleValue() ?: 0.0

		// document: element field rotationZ
		val rotationZ = elementObject["rotationZ"]?.doubleValue() ?: 0.0

		// document: element field shade, default true
		val shade = elementObject["shade"]?.booleanValue() ?: true

		// document: element field gradientShade
		val gradientShade = elementObject["gradientShade"]?.booleanValue() ?: false

		// document: element field climateColorMap
		val climateColorMap = elementObject["climateColorMap"]?.stringValue()

		// document: element field seasonColorMap
		val seasonColorMap = elementObject["seasonColorMap"]?.stringValue()

		// document: element field zOffset
		val zOffset = elementObject["zOffset"]?.intValue() ?: 0

		// document: element field renderPass
		val renderPass = elementObject["renderPass"]?.intValue() ?: -1

		// document: element field disableRandomDrawOffset
		val disableRandomDrawOffset = elementObject["disableRandomDrawOffset"]?.booleanValue() ?: false

		// document: element field unwrapMode
		val unwrapMode = elementObject["unwrapMode"]?.intValue() ?: 0

		// document: element field unwrapRotation
		val unwrapRotation = elementObject["unwrapRotation"]?.intValue() ?: 0

		// document: element field autoUnwrap, default true
		val autoUnwrap = elementObject["autoUnwrap"]?.booleanValue() ?: true

		// document: element field uv
		val uv =
			(elementObject["uv"] as? JsonArray)?.let { array ->
				if (array.size < 2) {
					diagnostics.warnings += "$pathPrefix.uv has fewer than two numbers and was skipped"

					null
				} else {
					val startU = array[0].doubleValue()
					val startV = array[1].doubleValue()

					if (startU == null || startV == null) {
						diagnostics.warnings += "$pathPrefix.uv has a non-numeric coordinate and was skipped"

						null
					} else {
						DocumentUvPoint(startU, startV)
					}
				}
			}

		// document: element field renderInEditor, default true
		val renderInEditor = elementObject["renderInEditor"]?.booleanValue() ?: true

		// document: element field faces
		val faces =
			(elementObject["faces"] as? JsonObject)?.let { facesObject ->
				readFaces(facesObject, from, to, "$pathPrefix.faces", diagnostics)
			} ?: emptyMap()

		// document: element field children
		val children =
			(elementObject["children"] as? JsonArray)?.let { childArray -> readElements(childArray, "$pathPrefix.children", diagnostics) }
				?: emptyList()

		// document: element field attachmentpoints
		val attachmentPoints =
			(elementObject["attachmentpoints"] as? JsonArray)?.let { attachmentArray ->
				readAttachmentPoints(attachmentArray, "$pathPrefix.attachmentpoints", diagnostics)
			} ?: emptyList()

		return DocumentElement(
			name = name,
			stepParentName = stepParentName,
			from = from,
			to = to,
			rotationOrigin = rotationOrigin,
			rotationX = rotationX,
			rotationY = rotationY,
			rotationZ = rotationZ,
			shade = shade,
			gradientShade = gradientShade,
			climateColorMap = climateColorMap,
			seasonColorMap = seasonColorMap,
			zOffset = zOffset,
			renderPass = renderPass,
			disableRandomDrawOffset = disableRandomDrawOffset,
			unwrapMode = unwrapMode,
			unwrapRotation = unwrapRotation,
			autoUnwrap = autoUnwrap,
			uv = uv,
			renderInEditor = renderInEditor,
			faces = faces,
			children = children,
			attachmentPoints = attachmentPoints,
		)
	}

	/**
	 * Reads the six face entries of an element in north, east, south, west, up, down order.
	 *
	 * @param JsonObject facesObject The faces JSON object.
	 * @param DocumentVector3 from The element's minimum corner.
	 * @param DocumentVector3 to The element's maximum corner.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return Map<DocumentFaceSide, DocumentFace> The faces present in the document.
	 */
	private fun readFaces(
		facesObject: JsonObject,
		from: DocumentVector3,
		to: DocumentVector3,
		pathPrefix: String,
		diagnostics: ReadDiagnostics,
	): Map<DocumentFaceSide, DocumentFace> {
		val faces = LinkedHashMap<DocumentFaceSide, DocumentFace>()
		val knownFaceKeys = DocumentFaceSide.entries.map { side -> side.documentKey }.toSet()

		for (key in facesObject.keys) {
			if (key !in knownFaceKeys) {
				diagnostics.ignoredKeys += childPath(pathPrefix, key)
			}
		}

		val width = to.x - from.x
		val height = to.y - from.y
		val depth = to.z - from.z

		for (side in DocumentFaceSide.entries) {
			val faceObject = facesObject[side.documentKey] as? JsonObject ?: continue
			val dimension = faceDimension(side, width, height, depth)

			faces[side] = readFace(faceObject, side, dimension, childPath(pathPrefix, side.documentKey), diagnostics)
		}

		return faces
	}

	/**
	 * Reads one face, applying the Java importer's defaults for omitted fields.
	 *
	 * @param JsonObject faceObject The face JSON object.
	 * @param DocumentFaceSide side The side this face belongs to.
	 * @param DocumentFaceDimension defaultDimension The element-derived face size for a missing uv.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentFace The parsed face.
	 */
	private fun readFace(
		faceObject: JsonObject,
		side: DocumentFaceSide,
		defaultDimension: DocumentFaceDimension,
		pathPrefix: String,
		diagnostics: ReadDiagnostics,
	): DocumentFace {
		val knownKeys =
			setOf(
				"texture",
				"uv",
				"frostable",
				"rotation",
				"glow",
				"autoUv",
				"snapUv",
				"windMode",
				"windData",
				"reflectiveMode",
				"enabled",
			)

		recordIgnoredKeys(faceObject, knownKeys, pathPrefix, diagnostics)

		// document: face field texture, with its leading hash stripped
		val textureElement = faceObject["texture"]
		val textureCode = textureElement?.stringValue()?.replace("#", "")

		// document: face field uv
		val uv =
			(faceObject["uv"] as? JsonArray)?.let { array ->
				readUvRect(array, childPath(pathPrefix, "uv"), diagnostics)
			} ?: DocumentUvRect(0.0, 0.0, defaultDimension.width, defaultDimension.height)

		// document: face field frostable, default true
		val frostable =
			faceObject["frostable"]?.booleanValue()
				?: run {
					if (faceObject.containsKey("frostable")) {
						diagnostics.warnings += "$pathPrefix.frostable is not a boolean"

						true
					} else {
						true
					}
				}

		// document: face field rotation, converted from degrees to quarter turns
		val rotation =
			(faceObject["rotation"] as? JsonPrimitive)?.let { primitive ->
				if (primitive is JsonNull) {
					null
				} else {
					primitive.content.toDoubleOrNull()?.toInt()?.div(90)
				}
			} ?: 0

		// document: face field glow
		val glow = faceObject["glow"]?.intValue() ?: 0

		// document: face field autoUv, default true
		val autoUv = faceObject["autoUv"]?.booleanValue() ?: true

		// document: face field snapUv, default true
		val snapUv = faceObject["snapUv"]?.booleanValue() ?: true

		// document: face field windMode
		val windMode =
			(faceObject["windMode"] as? JsonArray)?.let { array -> readWindTable(array, childPath(pathPrefix, "windMode"), diagnostics) }

		// document: face field windData
		val windData =
			(faceObject["windData"] as? JsonArray)?.let { array -> readWindTable(array, childPath(pathPrefix, "windData"), diagnostics) }

		// document: face field reflectiveMode, default 0
		val reflectiveMode = faceObject["reflectiveMode"]?.intValue() ?: 0

		// document: face field enabled, default true when the face entry exists
		val enabled =
			faceObject["enabled"]?.booleanValue()
				?: run {
					if (faceObject.containsKey("enabled")) {
						diagnostics.warnings += "$pathPrefix.enabled is not a boolean"

						true
					} else {
						true
					}
				}

		return DocumentFace(
			textureCode = textureCode,
			uv = uv,
			frostable = frostable,
			rotation = rotation,
			glow = glow,
			autoUv = autoUv,
			snapUv = snapUv,
			windMode = windMode,
			windData = windData,
			reflectiveMode = reflectiveMode,
			enabled = enabled,
		)
	}

	/**
	 * Reads a four-number face wind table.
	 *
	 * @param JsonArray array The wind array.
	 * @param String path The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return List<Int>? The four numbers, or null when the array is malformed.
	 */
	private fun readWindTable(array: JsonArray, path: String, diagnostics: ReadDiagnostics): List<Int>? {
		if (array.size < 4) {
			diagnostics.warnings += "$path is not a four-number array and was skipped"

			return null
		}

		val values = ArrayList<Int>(4)

		for (valueIndex in 0 until 4) {
			val parsed = array[valueIndex].intValue()

			if (parsed == null) {
				diagnostics.warnings += "$path has a non-numeric entry and was skipped"

				return null
			}

			values += parsed
		}

		return values
	}

	/**
	 * Reads a face UV rectangle array.
	 *
	 * @param JsonArray array The four-number UV array.
	 * @param String path The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentUvRect? The parsed rectangle, or null when malformed.
	 */
	private fun readUvRect(array: JsonArray, path: String, diagnostics: ReadDiagnostics): DocumentUvRect? {
		if (array.size < 4) {
			diagnostics.warnings += "$path has fewer than four numbers and was skipped"

			return null
		}

		val startU = array[0].doubleValue()
		val startV = array[1].doubleValue()
		val endU = array[2].doubleValue()
		val endV = array[3].doubleValue()

		if (startU == null || startV == null || endU == null || endV == null) {
			diagnostics.warnings += "$path has a non-numeric entry and was skipped"

			return null
		}

		return DocumentUvRect(startU, startV, endU, endV)
	}

	/**
	 * Reads the attachment points of an element.
	 *
	 * @param JsonArray array The attachmentpoints JSON array.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return List<DocumentAttachmentPoint> The parsed attachment points.
	 */
	private fun readAttachmentPoints(array: JsonArray, pathPrefix: String, diagnostics: ReadDiagnostics): List<DocumentAttachmentPoint> {
		val points = ArrayList<DocumentAttachmentPoint>()

		for ((pointIndex, entry) in array.withIndex()) {
			val pointObject = entry as? JsonObject ?: continue
			val point = readAttachmentPoint(pointObject, "$pathPrefix[$pointIndex]", diagnostics) ?: continue

			points += point
		}

		return points
	}

	/**
	 * Reads one attachment point, accepting the quoted numbers the Java exporter writes.
	 *
	 * @param JsonObject pointObject The attachment point JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentAttachmentPoint? The parsed point, or null when required fields are missing.
	 */
	private fun readAttachmentPoint(pointObject: JsonObject, pathPrefix: String, diagnostics: ReadDiagnostics): DocumentAttachmentPoint? {
		val knownKeys = setOf("code", "posX", "posY", "posZ", "rotationX", "rotationY", "rotationZ")

		recordIgnoredKeys(pointObject, knownKeys, pathPrefix, diagnostics)

		// document: attachmentpoint field code
		val code = pointObject["code"]?.stringValue()

		// document: attachmentpoint fields posX, posY, posZ, rotationX, rotationY, rotationZ
		val posX = pointObject["posX"]?.doubleValue()
		val posY = pointObject["posY"]?.doubleValue()
		val posZ = pointObject["posZ"]?.doubleValue()
		val rotationX = pointObject["rotationX"]?.doubleValue()
		val rotationY = pointObject["rotationY"]?.doubleValue()
		val rotationZ = pointObject["rotationZ"]?.doubleValue()

		if (code == null || posX == null || posY == null || posZ == null || rotationX == null || rotationY == null || rotationZ == null) {
			diagnostics.warnings += "$pathPrefix is missing a required attachment point field and was skipped"

			return null
		}

		return DocumentAttachmentPoint(
			code = code,
			posX = posX,
			posY = posY,
			posZ = posZ,
			rotationX = rotationX,
			rotationY = rotationY,
			rotationZ = rotationZ,
		)
	}

	/**
	 * Reads one animation, resolving its keyframe element names against the element tree.
	 *
	 * @param JsonObject animationObject The animation JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param Set<String> elementNames The names present in the parsed element tree.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentAnimation? The parsed animation, or null when required fields are missing.
	 */
	private fun readAnimation(
		animationObject: JsonObject,
		pathPrefix: String,
		elementNames: Set<String>,
		diagnostics: ReadDiagnostics,
	): DocumentAnimation? {
		val knownKeys = setOf("name", "version", "code", "quantityframes", "onActivityStopped", "onAnimationEnd", "keyframes")

		recordIgnoredKeys(animationObject, knownKeys, pathPrefix, diagnostics)

		// document: animation field name
		val name = animationObject["name"]?.stringValue()

		// document: animation field quantityframes
		val quantityFrames = animationObject["quantityframes"]?.intValue()

		if (name == null || quantityFrames == null) {
			diagnostics.warnings += "$pathPrefix is missing its name or quantityframes and was skipped"

			return null
		}

		// document: animation field code
		val code = animationObject["code"]?.stringValue()

		// document: animation field version, accepted as a number or a quoted string
		val version = animationObject["version"]?.intValue() ?: 0

		// document: animation field onActivityStopped, an enum constant name
		var onActivityStopped = ActivityStoppedHandling.Rewind
		val activityValue = animationObject["onActivityStopped"]?.stringValue()

		if (activityValue != null) {
			val parsed = ActivityStoppedHandling.entries.firstOrNull { entry -> entry.name == activityValue }

			if (parsed != null) {
				onActivityStopped = parsed
			} else {
				diagnostics.warnings += "$pathPrefix.onActivityStopped has unknown value $activityValue"
			}
		}

		// document: animation field onAnimationEnd, an enum constant name
		var onAnimationEnd = AnimationEndHandling.Repeat
		val endValue = animationObject["onAnimationEnd"]?.stringValue()

		if (endValue != null) {
			val parsed = AnimationEndHandling.entries.firstOrNull { entry -> entry.name == endValue }

			if (parsed != null) {
				onAnimationEnd = parsed
			} else {
				diagnostics.warnings += "$pathPrefix.onAnimationEnd has unknown value $endValue"
			}
		}

		// document: animation field keyframes
		val keyframes = ArrayList<DocumentKeyframe>()
		val keyframeArray = animationObject["keyframes"] as? JsonArray

		if (keyframeArray != null) {
			for ((keyframeIndex, entry) in keyframeArray.withIndex()) {
				val keyframeObject = entry as? JsonObject ?: continue
				val keyframe = readKeyframe(keyframeObject, "$pathPrefix.keyframes[$keyframeIndex]", elementNames, diagnostics) ?: continue

				keyframes += keyframe
			}
		}

		return DocumentAnimation(
			name = name,
			version = version,
			code = code,
			quantityFrames = quantityFrames,
			onActivityStopped = onActivityStopped,
			onAnimationEnd = onAnimationEnd,
			keyframes = keyframes,
		)
	}

	/**
	 * Reads one keyframe and drops entries whose element name is missing from the tree.
	 *
	 * @param JsonObject keyframeObject The keyframe JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param Set<String> elementNames The names present in the parsed element tree.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentKeyframe? The parsed keyframe, or null when its frame number is missing.
	 */
	private fun readKeyframe(
		keyframeObject: JsonObject,
		pathPrefix: String,
		elementNames: Set<String>,
		diagnostics: ReadDiagnostics,
	): DocumentKeyframe? {
		val knownKeys = setOf("frame", "elements")

		recordIgnoredKeys(keyframeObject, knownKeys, pathPrefix, diagnostics)

		// document: keyframe field frame
		val frame = keyframeObject["frame"]?.intValue()

		if (frame == null) {
			diagnostics.warnings += "$pathPrefix has no frame number and was skipped"

			return null
		}

		val elements = LinkedHashMap<String, DocumentKeyframeElement>()
		val elementsObject = keyframeObject["elements"] as? JsonObject

		if (elementsObject != null) {
			for ((elementName, value) in elementsObject) {
				val elementObject = value as? JsonObject

				if (elementObject == null) {
					diagnostics.warnings += "$pathPrefix.elements.$elementName is not an object and was skipped"

					continue
				}

				val keyframeElement = readKeyframeElement(elementObject, "$pathPrefix.elements[$elementName]", diagnostics)

				if (elementName in elementNames) {
					elements[elementName] = keyframeElement
				} else {
					diagnostics.unresolvedAnimationElements += elementName
				}
			}
		}

		return DocumentKeyframe(frame = frame, elements = elements)
	}

	/**
	 * Reads one keyframe element's deltas and shortest-distance flags.
	 *
	 * @param JsonObject elementObject The keyframe element JSON object.
	 * @param String pathPrefix The JSON path used in diagnostics.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 * @return DocumentKeyframeElement The parsed deltas.
	 */
	private fun readKeyframeElement(
		elementObject: JsonObject,
		pathPrefix: String,
		diagnostics: ReadDiagnostics,
	): DocumentKeyframeElement {
		val knownKeys =
			setOf(
				"offsetX",
				"offsetY",
				"offsetZ",
				"rotationX",
				"rotationY",
				"rotationZ",
				"stretchX",
				"stretchY",
				"stretchZ",
				"rotShortestDistanceX",
				"rotShortestDistanceY",
				"rotShortestDistanceZ",
			)

		recordIgnoredKeys(elementObject, knownKeys, pathPrefix, diagnostics)

		// document: keyframe element fields offsetX, offsetY, offsetZ
		val offsetX = elementObject["offsetX"]?.doubleValue()
		val offsetY = elementObject["offsetY"]?.doubleValue()
		val offsetZ = elementObject["offsetZ"]?.doubleValue()

		// document: keyframe element fields rotationX, rotationY, rotationZ
		val rotationX = elementObject["rotationX"]?.doubleValue()
		val rotationY = elementObject["rotationY"]?.doubleValue()
		val rotationZ = elementObject["rotationZ"]?.doubleValue()

		// document: keyframe element fields stretchX, stretchY, stretchZ
		val stretchX = elementObject["stretchX"]?.doubleValue()
		val stretchY = elementObject["stretchY"]?.doubleValue()
		val stretchZ = elementObject["stretchZ"]?.doubleValue()

		// document: keyframe element fields rotShortestDistanceX, Y, Z
		val rotShortestDistanceX = elementObject["rotShortestDistanceX"]?.booleanValue() ?: false
		val rotShortestDistanceY = elementObject["rotShortestDistanceY"]?.booleanValue() ?: false
		val rotShortestDistanceZ = elementObject["rotShortestDistanceZ"]?.booleanValue() ?: false

		return DocumentKeyframeElement(
			offsetX = offsetX,
			offsetY = offsetY,
			offsetZ = offsetZ,
			rotationX = rotationX,
			rotationY = rotationY,
			rotationZ = rotationZ,
			stretchX = stretchX,
			stretchY = stretchY,
			stretchZ = stretchZ,
			rotShortestDistanceX = rotShortestDistanceX,
			rotShortestDistanceY = rotShortestDistanceY,
			rotShortestDistanceZ = rotShortestDistanceZ,
		)
	}

	/**
	 * Collects every element name in the tree for keyframe resolution.
	 *
	 * @param List<DocumentElement> elements The elements to walk.
	 * @param MutableSet<String> output The set receiving every name.
	 */
	private fun collectElementNames(elements: List<DocumentElement>, output: MutableSet<String>) {
		for (element in elements) {
			output += element.name

			collectElementNames(element.children, output)
		}
	}

	/**
	 * Records every unknown key in an object with its JSON path.
	 *
	 * @param JsonObject objectValue The object to inspect.
	 * @param Set<String> knownKeys The keys this reader understands.
	 * @param String pathPrefix The object's JSON path.
	 * @param ReadDiagnostics diagnostics The diagnostics sink.
	 */
	private fun recordIgnoredKeys(objectValue: JsonObject, knownKeys: Set<String>, pathPrefix: String, diagnostics: ReadDiagnostics) {
		for (key in objectValue.keys) {
			if (key !in knownKeys) {
				diagnostics.ignoredKeys += childPath(pathPrefix, key)
			}
		}
	}

	/**
	 * Reads a three-element vector array.
	 *
	 * @param JsonArray? array The candidate array, or null when absent.
	 * @return DocumentVector3? The parsed vector, or null when absent or malformed.
	 */
	private fun readVector3(array: JsonArray?): DocumentVector3? {
		if (array == null || array.size < 3) {
			return null
		}

		val x = array[0].doubleValue()
		val y = array[1].doubleValue()
		val z = array[2].doubleValue()

		if (x == null || y == null || z == null) {
			return null
		}

		return DocumentVector3(x, y, z)
	}

	/**
	 * Computes the element-derived dimensions of one face side.
	 *
	 * @param DocumentFaceSide side The face side.
	 * @param Double width The element width.
	 * @param Double height The element height.
	 * @param Double depth The element depth.
	 * @return DocumentFaceDimension The face width and height.
	 */
	private fun faceDimension(side: DocumentFaceSide, width: Double, height: Double, depth: Double): DocumentFaceDimension =
		when (side) {
			DocumentFaceSide.NORTH, DocumentFaceSide.SOUTH -> DocumentFaceDimension(width, height)
			DocumentFaceSide.EAST, DocumentFaceSide.WEST -> DocumentFaceDimension(depth, height)
			DocumentFaceSide.UP, DocumentFaceSide.DOWN -> DocumentFaceDimension(width, depth)
		}

	/**
	 * Reads the document as a string value, accepting numbers and booleans like Gson's getAsString.
	 *
	 * @return String? The primitive's content, or null when absent or JSON null.
	 */
	private fun JsonElement?.stringValue(): String? {
		val primitive = this as? JsonPrimitive ?: return null

		if (primitive is JsonNull) {
			return null
		}

		return primitive.content
	}

	/**
	 * Reads a boolean primitive using Java's case-insensitive true check.
	 *
	 * @return Boolean? The parsed boolean, or null when absent or JSON null.
	 */
	private fun JsonElement?.booleanValue(): Boolean? {
		val primitive = this as? JsonPrimitive ?: return null

		if (primitive is JsonNull) {
			return null
		}

		return primitive.content.equals("true", ignoreCase = true)
	}

	/**
	 * Reads a numeric primitive, accepting a quoted numeric string like Gson's getAsDouble.
	 *
	 * @return Double? The parsed number, or null when absent or non-numeric.
	 */
	private fun JsonElement?.doubleValue(): Double? {
		val primitive = this as? JsonPrimitive ?: return null

		if (primitive is JsonNull) {
			return null
		}

		return primitive.content.toDoubleOrNull()
	}

	/**
	 * Reads an integer primitive, accepting a quoted or fractional numeric string like Gson's getAsInt.
	 *
	 * @return Int? The parsed integer, or null when absent or non-numeric.
	 */
	private fun JsonElement?.intValue(): Int? {
		val primitive = this as? JsonPrimitive ?: return null

		if (primitive is JsonNull) {
			return null
		}

		return primitive.content.toIntOrNull() ?: primitive.content.toDoubleOrNull()?.toInt()
	}

	/**
	 * Joins a path prefix and key with a dot when the prefix is non-empty.
	 *
	 * @param String prefix The parent JSON path.
	 * @param String key The child key.
	 * @return String The child's JSON path.
	 */
	private fun childPath(prefix: String, key: String): String = if (prefix.isEmpty()) key else "$prefix.$key"

	/**
	 * Encodes a root document in the Java exporter's key order and conditional shape.
	 *
	 * @param VsmcDocument document The document to encode.
	 * @param VsmcWriteOptions options The write options.
	 * @return JsonObject The encoded root object.
	 */
	private fun encodeRoot(document: VsmcDocument, options: VsmcWriteOptions): JsonObject =
		buildJsonObject {
			put("editor", encodeEditor(document.editor))

			// document: root field textureWidth
			put("textureWidth", JsonPrimitive(document.textureWidth))

			// document: root field textureHeight
			put("textureHeight", JsonPrimitive(document.textureHeight))

			// document: root field textureSizes
			put(
				"textureSizes",
				buildJsonObject {
					for ((code, size) in document.textureSizes) {
						put(code, sizeJson(size))
					}
				},
			)

			// document: root field textures, sorted by sub-path like the Java exporter
			put(
				"textures",
				buildJsonObject {
					val sortedEntries = document.textures.entries.sortedWith(compareBy({ entry -> entry.value }, { entry -> entry.key }))

					for (entry in sortedEntries) {
						put(entry.key, JsonPrimitive(entry.value))
					}
				},
			)

			// document: root field elements
			put(
				"elements",
				buildJsonArray {
					for (element in document.elements) {
						add(encodeElement(element, document.editor.entityTextureMode, options))
					}
				},
			)

			// document: root field animations, omitted when empty and skipping animations with no keyframes
			if (document.animations.isNotEmpty()) {
				put(
					"animations",
					buildJsonArray {
						for (animation in document.animations) {
							if (animation.keyframes.isEmpty()) {
								continue
							}

							add(encodeAnimation(animation))
						}
					},
				)
			}
		}

	/**
	 * Encodes the editor block, omitting the deprecated singleTexture key and mountBackDropShape.
	 *
	 * @param DocumentEditor editor The editor settings to encode.
	 * @return JsonObject The encoded editor block.
	 */
	private fun encodeEditor(editor: DocumentEditor): JsonObject =
		buildJsonObject {
			// document: editor field backDropShape
			if (editor.backDropShape != null) {
				put("backDropShape", JsonPrimitive(editor.backDropShape))
			}

			// document: editor field collapsedPaths, written only when non-empty
			if (editor.collapsedPaths != null && editor.collapsedPaths.isNotEmpty()) {
				put("collapsedPaths", JsonPrimitive(editor.collapsedPaths))
			}

			// document: editor field allAngles
			put("allAngles", JsonPrimitive(editor.allAngles))

			// document: editor field entityTextureMode
			put("entityTextureMode", JsonPrimitive(editor.entityTextureMode))

			// document: editor field groups, written only when non-empty
			if (editor.groups.isNotEmpty()) {
				put(
					"groups",
					buildJsonArray {
						for (group in editor.groups) {
							add(encodeGroup(group))
						}
					},
				)
			}
		}

	/**
	 * Encodes one group layer with all its reference fields.
	 *
	 * @param DocumentGroup group The group layer to encode.
	 * @return JsonObject The encoded group object.
	 */
	private fun encodeGroup(group: DocumentGroup): JsonObject =
		buildJsonObject {
			// document: editor group field id
			put("id", JsonPrimitive(group.id))

			// document: editor group field name
			put("name", JsonPrimitive(group.name))

			// document: editor group field visible
			put("visible", JsonPrimitive(group.visible))

			// document: editor group field collapsed
			put("collapsed", JsonPrimitive(group.collapsed))

			// document: editor group field children
			put(
				"children",
				buildJsonArray {
					for (child in group.children) {
						add(encodeGroupChild(child))
					}
				},
			)
		}

	/**
	 * Encodes one group child reference as an element or group key.
	 *
	 * @param DocumentGroupChild child The child reference to encode.
	 * @return JsonObject The encoded child object.
	 */
	private fun encodeGroupChild(child: DocumentGroupChild): JsonObject =
		buildJsonObject {
			when (child) {
				is DocumentGroupChild.ElementRef -> {
					// document: editor group child field element
					put("element", JsonPrimitive(child.elementName))
				}

				is DocumentGroupChild.GroupRef -> {
					// document: editor group child field group
					put("group", JsonPrimitive(child.groupId))
				}
			}
		}

	/**
	 * Encodes one element with the Java exporter's conditional fields and key order.
	 *
	 * @param DocumentElement element The element to encode.
	 * @param Boolean entityTextureMode Whether the document is in single-texture entity mode.
	 * @param VsmcWriteOptions options The write options.
	 * @return JsonObject The encoded element.
	 */
	private fun encodeElement(element: DocumentElement, entityTextureMode: Boolean, options: VsmcWriteOptions): JsonObject =
		buildJsonObject {
			// document: element field name
			put("name", JsonPrimitive(element.name))

			// document: element field stepParentName
			if (element.stepParentName != null) {
				put("stepParentName", JsonPrimitive(element.stepParentName))
			}

			// document: element field from
			put("from", vector3Json(element.from))

			// document: element field to
			put("to", vector3Json(element.to))

			// document: element field shade, written only when false
			if (!element.shade) {
				put("shade", JsonPrimitive(false))
			}

			// document: element field gradientShade, written only when true
			if (element.gradientShade) {
				put("gradientShade", JsonPrimitive(true))
			}

			// document: element field climateColorMap
			if (element.climateColorMap != null) {
				put("climateColorMap", JsonPrimitive(element.climateColorMap))
			}

			// document: element field seasonColorMap
			if (element.seasonColorMap != null) {
				put("seasonColorMap", JsonPrimitive(element.seasonColorMap))
			}

			// document: element field zOffset, written only when non-zero
			if (element.zOffset != 0) {
				put("zOffset", JsonPrimitive(element.zOffset))
			}

			// document: element field renderPass, written only when above -1
			if (element.renderPass > -1) {
				put("renderPass", JsonPrimitive(element.renderPass))
			}

			// document: element field disableRandomDrawOffset, written only when true
			if (element.disableRandomDrawOffset) {
				put("disableRandomDrawOffset", JsonPrimitive(true))
			}

			if (entityTextureMode) {
				// document: element field unwrapMode, written only when above 0 in entity mode
				if (element.unwrapMode > 0) {
					put("unwrapMode", JsonPrimitive(element.unwrapMode))
				}

				// document: element field unwrapRotation, written only when above 0 in entity mode
				if (element.unwrapRotation > 0) {
					put("unwrapRotation", JsonPrimitive(element.unwrapRotation))
				}

				// document: element field autoUnwrap, written only when false in entity mode
				if (!element.autoUnwrap) {
					put("autoUnwrap", JsonPrimitive(false))
				}

				// document: element field uv, written only in entity mode using the importer's derived fallback
				put("uv", uvPointJson(element.effectiveUv()))
			}

			// document: element field renderInEditor, written only when false
			if (!element.renderInEditor) {
				put("renderInEditor", JsonPrimitive(false))
			}

			val hasRotationBlock =
				element.rotationX != 0.0 ||
					element.rotationY != 0.0 ||
					element.rotationZ != 0.0 ||
					element.rotationOrigin.x != 0.0 ||
					element.rotationOrigin.y != 0.0 ||
					element.rotationOrigin.z != 0.0

			if (hasRotationBlock) {
				// document: element field rotationOrigin
				put("rotationOrigin", vector3Json(element.rotationOrigin))

				// document: element field rotationX
				if (element.rotationX != 0.0) {
					put("rotationX", numberJson(element.rotationX))
				}

				// document: element field rotationY
				if (element.rotationY != 0.0) {
					put("rotationY", numberJson(element.rotationY))
				}

				// document: element field rotationZ
				if (element.rotationZ != 0.0) {
					put("rotationZ", numberJson(element.rotationZ))
				}
			}

			// document: element field faces, written in north, east, south, west, up, down order
			put(
				"faces",
				buildJsonObject {
					for (side in DocumentFaceSide.entries) {
						val face = element.faces[side] ?: continue

						if (!face.enabled && !options.saveDisabledFaces) {
							continue
						}

						put(side.documentKey, encodeFace(face))
					}
				},
			)

			// document: element field children
			if (element.children.isNotEmpty()) {
				put(
					"children",
					buildJsonArray {
						for (child in element.children) {
							add(encodeElement(child, entityTextureMode, options))
						}
					},
				)
			}

			// document: element field attachmentpoints
			if (element.attachmentPoints.isNotEmpty()) {
				put(
					"attachmentpoints",
					buildJsonArray {
						for (point in element.attachmentPoints) {
							add(encodeAttachmentPoint(point))
						}
					},
				)
			}
		}

	/**
	 * Encodes one face with degrees for rotation and a hash-prefixed texture code.
	 *
	 * @param DocumentFace face The face to encode.
	 * @return JsonObject The encoded face.
	 */
	private fun encodeFace(face: DocumentFace): JsonObject =
		buildJsonObject {
			// document: face field texture
			put("texture", JsonPrimitive("#" + (face.textureCode ?: "null")))

			// document: face field uv
			put("uv", uvRectJson(face.uv))

			// document: face field frostable, written only when false
			if (!face.frostable) {
				put("frostable", JsonPrimitive(false))
			}

			// document: face field rotation, written in degrees only when above 0
			if (face.rotation > 0) {
				put("rotation", JsonPrimitive(face.rotation * 90))
			}

			// document: face field glow, written only when above 0
			if (face.glow > 0) {
				put("glow", JsonPrimitive(face.glow))
			}

			// document: face field autoUv, written only when false
			if (!face.autoUv) {
				put("autoUv", JsonPrimitive(false))
			}

			// document: face field snapUv, written only when false
			if (!face.snapUv) {
				put("snapUv", JsonPrimitive(false))
			}

			// document: face field windMode, written only when present
			if (face.windMode != null) {
				put("windMode", windTableJson(face.windMode))
			}

			// document: face field windData, written only when present
			if (face.windData != null) {
				put("windData", windTableJson(face.windData))
			}

			// document: face field reflectiveMode, written only when above 0
			if (face.reflectiveMode > 0) {
				put("reflectiveMode", JsonPrimitive(face.reflectiveMode))
			}

			// document: face field enabled, written only when false
			if (!face.enabled) {
				put("enabled", JsonPrimitive(false))
			}
		}

	/**
	 * Encodes one attachment point with its six numbers as quoted strings.
	 *
	 * @param DocumentAttachmentPoint point The attachment point to encode.
	 * @return JsonObject The encoded attachment point.
	 */
	private fun encodeAttachmentPoint(point: DocumentAttachmentPoint): JsonObject =
		buildJsonObject {
			// document: attachmentpoint field code
			put("code", JsonPrimitive(point.code))

			// document: attachmentpoint fields posX, posY, posZ, quoted at full precision
			put("posX", JsonPrimitive(point.posX.toString()))
			put("posY", JsonPrimitive(point.posY.toString()))
			put("posZ", JsonPrimitive(point.posZ.toString()))

			// document: attachmentpoint fields rotationX, rotationY, rotationZ, quoted and rounded
			put("rotationX", JsonPrimitive(rounded4(point.rotationX).toString()))
			put("rotationY", JsonPrimitive(rounded4(point.rotationY).toString()))
			put("rotationZ", JsonPrimitive(rounded4(point.rotationZ).toString()))
		}

	/**
	 * Encodes one animation.
	 *
	 * @param DocumentAnimation animation The animation to encode.
	 * @return JsonObject The encoded animation.
	 */
	private fun encodeAnimation(animation: DocumentAnimation): JsonObject =
		buildJsonObject {
			// document: animation field name
			put("name", JsonPrimitive(animation.name))

			// document: animation field version, written as a quoted string only when above 0
			if (animation.version > 0) {
				put("version", JsonPrimitive(animation.version.toString()))
			}

			// document: animation field code, lowercased with the name fallback
			put("code", JsonPrimitive(animation.effectiveCode()))

			// document: animation field quantityframes
			put("quantityframes", JsonPrimitive(animation.quantityFrames))

			// document: animation field onActivityStopped, written as the enum constant name
			put("onActivityStopped", JsonPrimitive(animation.onActivityStopped.name))

			// document: animation field onAnimationEnd, written as the enum constant name
			put("onAnimationEnd", JsonPrimitive(animation.onAnimationEnd.name))

			// document: animation field keyframes, skipping keyframes with no elements
			put(
				"keyframes",
				buildJsonArray {
					for (keyframe in animation.keyframes) {
						if (keyframe.elements.isEmpty()) {
							continue
						}

						add(encodeKeyframe(keyframe))
					}
				},
			)
		}

	/**
	 * Encodes one keyframe, skipping element entries with no channel group set.
	 *
	 * @param DocumentKeyframe keyframe The keyframe to encode.
	 * @return JsonObject The encoded keyframe.
	 */
	private fun encodeKeyframe(keyframe: DocumentKeyframe): JsonObject =
		buildJsonObject {
			// document: keyframe field frame
			put("frame", JsonPrimitive(keyframe.frame))

			// document: keyframe field elements
			put(
				"elements",
				buildJsonObject {
					for ((elementName, element) in keyframe.elements) {
						if (!element.positionSet && !element.rotationSet && !element.stretchSet) {
							continue
						}

						put(elementName, encodeKeyframeElement(element))
					}
				},
			)
		}

	/**
	 * Encodes one keyframe element's channel groups and shortest-distance flags.
	 *
	 * @param DocumentKeyframeElement element The keyframe element to encode.
	 * @return JsonObject The encoded keyframe element.
	 */
	private fun encodeKeyframeElement(element: DocumentKeyframeElement): JsonObject =
		buildJsonObject {
			if (element.positionSet) {
				val resolved = element.resolvedPosition()

				// document: keyframe element fields offsetX, offsetY, offsetZ
				put("offsetX", numberJson(resolved.x))
				put("offsetY", numberJson(resolved.y))
				put("offsetZ", numberJson(resolved.z))
			}

			if (element.rotationSet) {
				val resolved = element.resolvedRotation()

				// document: keyframe element fields rotationX, rotationY, rotationZ
				put("rotationX", numberJson(resolved.x))
				put("rotationY", numberJson(resolved.y))
				put("rotationZ", numberJson(resolved.z))
			}

			if (element.stretchSet) {
				val resolved = element.resolvedStretch()

				// document: keyframe element fields stretchX, stretchY, stretchZ, written unrounded
				put("stretchX", JsonPrimitive(resolved.x))
				put("stretchY", JsonPrimitive(resolved.y))
				put("stretchZ", JsonPrimitive(resolved.z))
			}

			// document: keyframe element field rotShortestDistanceX
			if (element.rotShortestDistanceX) {
				put("rotShortestDistanceX", JsonPrimitive(true))
			}

			// document: keyframe element field rotShortestDistanceY
			if (element.rotShortestDistanceY) {
				put("rotShortestDistanceY", JsonPrimitive(true))
			}

			// document: keyframe element field rotShortestDistanceZ
			if (element.rotShortestDistanceZ) {
				put("rotShortestDistanceZ", JsonPrimitive(true))
			}
		}

	/**
	 * Rounds a number to four decimal places with Java's Math.round convention.
	 *
	 * @param Double value The number to round.
	 * @return Double The rounded number.
	 */
	private fun rounded4(value: Double): Double = floor(value * 10000.0 + 0.5) / 10000.0

	/**
	 * Builds a rounded JSON number primitive.
	 *
	 * @param Double value The number to encode.
	 * @return JsonPrimitive The rounded number primitive.
	 */
	private fun numberJson(value: Double): JsonPrimitive = JsonPrimitive(rounded4(value))

	/**
	 * Encodes a vector as a three-number array.
	 *
	 * @param DocumentVector3 value The vector to encode.
	 * @return JsonArray The encoded array.
	 */
	private fun vector3Json(value: DocumentVector3): JsonArray =
		buildJsonArray {
			add(numberJson(value.x))
			add(numberJson(value.y))
			add(numberJson(value.z))
		}

	/**
	 * Encodes a UV point as a two-number array.
	 *
	 * @param DocumentUvPoint value The UV point to encode.
	 * @return JsonArray The encoded array.
	 */
	private fun uvPointJson(value: DocumentUvPoint): JsonArray =
		buildJsonArray {
			add(numberJson(value.u))
			add(numberJson(value.v))
		}

	/**
	 * Encodes a UV rectangle as a four-number array.
	 *
	 * @param DocumentUvRect value The rectangle to encode.
	 * @return JsonArray The encoded array.
	 */
	private fun uvRectJson(value: DocumentUvRect): JsonArray =
		buildJsonArray {
			add(numberJson(value.startU))
			add(numberJson(value.startV))
			add(numberJson(value.endU))
			add(numberJson(value.endV))
		}

	/**
	 * Encodes a texture size as a two-number array.
	 *
	 * @param DocumentTextureSize value The size to encode.
	 * @return JsonArray The encoded array.
	 */
	private fun sizeJson(value: DocumentTextureSize): JsonArray =
		buildJsonArray {
			add(JsonPrimitive(value.width))
			add(JsonPrimitive(value.height))
		}

	/**
	 * Encodes a four-entry wind table as an integer array.
	 *
	 * @param List<Int> table The wind values.
	 * @return JsonArray The encoded array, padded to four entries when short.
	 */
	private fun windTableJson(table: List<Int>): JsonArray =
		buildJsonArray {
			for (valueIndex in 0 until 4) {
				add(JsonPrimitive(table.getOrElse(valueIndex) { 0 }))
			}
		}

	/**
	 * Mutable diagnostics collected while reading one document.
	 */
	private class ReadDiagnostics {
		val warnings: MutableList<String> = ArrayList()
		val ignoredKeys: MutableList<String> = ArrayList()
		val unresolvedAnimationElements: MutableSet<String> = LinkedHashSet()
	}
}