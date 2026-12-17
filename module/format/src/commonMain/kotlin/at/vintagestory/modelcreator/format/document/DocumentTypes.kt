package at.vintagestory.modelcreator.format.document

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A point or vector stored as a three-element JSON array.
 *
 * @property Double x The horizontal coordinate along the X axis.
 * @property Double y The vertical coordinate along the Y axis.
 * @property Double z The depth coordinate along the Z axis.
 */
@Serializable(with = DocumentVector3Serializer::class)
data class DocumentVector3(
	val x: Double = 0.0,
	val y: Double = 0.0,
	val z: Double = 0.0,
) {
	companion object {
		/** The origin, which is also the default for every optional vector field. */
		val ZERO: DocumentVector3 = DocumentVector3()
	}
}

/**
 * A two-element texture coordinate array used by the element's entity-mode UV origin.
 *
 * @property Double u The horizontal texture coordinate.
 * @property Double v The vertical texture coordinate.
 */
@Serializable(with = DocumentUvPointSerializer::class)
data class DocumentUvPoint(
	val u: Double = 0.0,
	val v: Double = 0.0,
)

/**
 * A four-element face UV rectangle in texture units.
 *
 * @property Double startU The rectangle's starting U coordinate.
 * @property Double startV The rectangle's starting V coordinate.
 * @property Double endU The rectangle's ending U coordinate.
 * @property Double endV The rectangle's ending V coordinate.
 */
@Serializable(with = DocumentUvRectSerializer::class)
data class DocumentUvRect(
	val startU: Double = 0.0,
	val startV: Double = 0.0,
	val endU: Double = 16.0,
	val endV: Double = 16.0,
)

/**
 * A two-element texture size array from the document's texture size map.
 *
 * @property Int width The texture width in model units.
 * @property Int height The texture height in model units.
 */
@Serializable(with = DocumentTextureSizeSerializer::class)
data class DocumentTextureSize(
	val width: Int = 16,
	val height: Int = 16,
)

/**
 * The six sides of an element, in the order the exporter writes them.
 */
@Serializable
enum class DocumentFaceSide(val documentKey: String) {
	@SerialName("north")
	NORTH("north"),

	@SerialName("east")
	EAST("east"),

	@SerialName("south")
	SOUTH("south"),

	@SerialName("west")
	WEST("west"),

	@SerialName("up")
	UP("up"),

	@SerialName("down")
	DOWN("down"),
	;

	companion object {
		/**
		 * Finds the side whose JSON key matches the supplied name.
		 *
		 * @param String name The face key from the document.
		 * @return DocumentFaceSide? The matching side, or null for an unknown key.
		 */
		fun fromDocumentKey(name: String): DocumentFaceSide? = entries.firstOrNull { side -> side.documentKey == name }
	}
}

/**
 * What an entity does when its activity stops.
 *
 * The Java exporter writes the enum constant's name, not its index, so the names are the document
 * vocabulary.
 */
@Serializable
enum class ActivityStoppedHandling {
	@SerialName("PlayTillEnd")
	PlayTillEnd,

	@SerialName("Rewind")
	Rewind,

	@SerialName("Stop")
	Stop,

	@SerialName("EaseOut")
	EaseOut,
}

/**
 * What an animation does when it reaches its end.
 *
 * The Java exporter writes the enum constant's name, not its index, so the names are the document
 * vocabulary.
 */
@Serializable
enum class AnimationEndHandling {
	@SerialName("Repeat")
	Repeat,

	@SerialName("Hold")
	Hold,

	@SerialName("Stop")
	Stop,

	@SerialName("EaseOut")
	EaseOut,
}

/**
 * One child reference inside a document group layer.
 */
@Serializable
sealed interface DocumentGroupChild {
	/**
	 * A reference to an element by its document name.
	 *
	 * @property String elementName The referenced element name.
	 */
	@Serializable
	@SerialName("element")
	data class ElementRef(
		@SerialName("element") val elementName: String,
	) : DocumentGroupChild

	/**
	 * A reference to a nested group by its group id.
	 *
	 * @property String groupId The referenced group id.
	 */
	@Serializable
	@SerialName("group")
	data class GroupRef(
		@SerialName("group") val groupId: String,
	) : DocumentGroupChild
}

/**
 * One persistent outliner group layer stored under the editor block.
 *
 * Groups are stored flat; nesting is expressed by [DocumentGroupChild.GroupRef] children.
 *
 * @property String id The stable group identifier.
 * @property String name The user-visible group name.
 * @property Boolean visible Whether the group contents render in the editor.
 * @property Boolean collapsed Whether the group is collapsed in the outliner.
 * @property List<DocumentGroupChild> children The ordered element and nested-group references.
 */
@Serializable
data class DocumentGroup(
	@SerialName("id") val id: String = "",
	@SerialName("name") val name: String = "Group",
	@SerialName("visible") val visible: Boolean = true,
	@SerialName("collapsed") val collapsed: Boolean = false,
	@SerialName("children") val children: List<DocumentGroupChild> = emptyList(),
)

/**
 * The editor settings that travel with a model document.
 *
 * @property String? backDropShape The backdrop shape sub-path, or null when unset.
 * @property String? collapsedPaths The folded element-tree paths, or null when unset.
 * @property Boolean allAngles Whether single-degree angle stepping is unlocked.
 * @property Boolean entityTextureMode Whether single-texture entity unwrapping is on.
 * @property String? mountBackDropShape The mount backdrop sub-path, read but never written.
 * @property List<DocumentGroup> groups The optional persistent outliner group layers.
 */
@Serializable
data class DocumentEditor(
	@SerialName("backDropShape") val backDropShape: String? = null,
	@SerialName("collapsedPaths") val collapsedPaths: String? = null,
	@SerialName("allAngles") val allAngles: Boolean = false,
	@SerialName("entityTextureMode") val entityTextureMode: Boolean = false,
	@SerialName("mountBackDropShape") val mountBackDropShape: String? = null,
	@SerialName("groups") val groups: List<DocumentGroup> = emptyList(),
)

/**
 * One face of an element in the document representation.
 *
 * The texture code is stored without the leading hash, and the rotation is stored as a quarter-turn
 * index even though the file writes degrees.
 *
 * @property String? textureCode The texture code without its leading hash, or null when the key is absent.
 * @property DocumentUvRect uv The face UV rectangle.
 * @property Boolean frostable Whether the face takes a snow layer.
 * @property Int rotation The UV rotation as a quarter-turn index.
 * @property Int glow The emissive level.
 * @property Boolean autoUv Whether UV sizing is automatic.
 * @property Boolean snapUv Whether UV coordinates snap to the pixel grid.
 * @property List<Int>? windMode The four per-vertex wind modes, or null when unset.
 * @property List<Int>? windData The four per-vertex wind data values, or null when unset.
 * @property Int reflectiveMode The reflectivity level.
 * @property Boolean enabled Whether the face exists.
 */
@Serializable
data class DocumentFace(
	@SerialName("texture") val textureCode: String? = null,
	@SerialName("uv") val uv: DocumentUvRect = DocumentUvRect(),
	@SerialName("frostable") val frostable: Boolean = true,
	@SerialName("rotation") val rotation: Int = 0,
	@SerialName("glow") val glow: Int = 0,
	@SerialName("autoUv") val autoUv: Boolean = true,
	@SerialName("snapUv") val snapUv: Boolean = true,
	@SerialName("windMode") val windMode: List<Int>? = null,
	@SerialName("windData") val windData: List<Int>? = null,
	@SerialName("reflectiveMode") val reflectiveMode: Int = 0,
	@SerialName("enabled") val enabled: Boolean = true,
)

/**
 * A named attachment point on an element.
 *
 * The file writes the six numbers as quoted strings, but the document representation stores them as
 * numbers so the conversion layer does not parse strings.
 *
 * @property String code The attachment point code.
 * @property Double posX The pivot position on the X axis.
 * @property Double posY The pivot position on the Y axis.
 * @property Double posZ The pivot position on the Z axis.
 * @property Double rotationX The pivot rotation around the X axis in degrees.
 * @property Double rotationY The pivot rotation around the Y axis in degrees.
 * @property Double rotationZ The pivot rotation around the Z axis in degrees.
 */
@Serializable
data class DocumentAttachmentPoint(
	@SerialName("code") val code: String = "",
	@SerialName("posX") val posX: Double = 0.0,
	@SerialName("posY") val posY: Double = 0.0,
	@SerialName("posZ") val posZ: Double = 0.0,
	@SerialName("rotationX") val rotationX: Double = 0.0,
	@SerialName("rotationY") val rotationY: Double = 0.0,
	@SerialName("rotationZ") val rotationZ: Double = 0.0,
)

/**
 * One cuboid in the element tree.
 *
 * The bounds are the two document corners; width, height, and depth are derived from them.
 *
 * @property String name The element name.
 * @property String? stepParentName The element this one follows as a step-parent, when set.
 * @property DocumentVector3 from The minimum corner.
 * @property DocumentVector3 to The maximum corner.
 * @property DocumentVector3 rotationOrigin The pivot the element rotates around.
 * @property Double rotationX The element rotation around the X axis in degrees.
 * @property Double rotationY The element rotation around the Y axis in degrees.
 * @property Double rotationZ The element rotation around the Z axis in degrees.
 * @property Boolean shade Whether per-face shading is on.
 * @property Boolean gradientShade Whether gradient shading is on.
 * @property String? climateColorMap The climate color map name, or null when unset.
 * @property String? seasonColorMap The season color map name, or null when unset.
 * @property Int zOffset The render depth offset.
 * @property Int renderPass The render pass, or -1 when unset.
 * @property Boolean disableRandomDrawOffset Whether random draw jitter is suppressed.
 * @property Int unwrapMode The entity unwrap mode.
 * @property Int unwrapRotation The entity unwrap rotation.
 * @property Boolean autoUnwrap Whether entity-mode automatic unwrapping is on.
 * @property DocumentUvPoint? uv The element's own UV origin, or null when the document omits it.
 * @property Boolean renderInEditor Whether the element is drawn in the viewport.
 * @property Map<DocumentFaceSide, DocumentFace> faces The faces the document lists, keyed by side.
 * @property List<DocumentElement> children The child elements.
 * @property List<DocumentAttachmentPoint> attachmentPoints The attachment points on this element.
 */
@Serializable
data class DocumentElement(
	@SerialName("name") val name: String = "Element",
	@SerialName("stepParentName") val stepParentName: String? = null,
	@SerialName("from") val from: DocumentVector3 = DocumentVector3.ZERO,
	@SerialName("to") val to: DocumentVector3 = DocumentVector3.ZERO,
	@SerialName("rotationOrigin") val rotationOrigin: DocumentVector3 = DocumentVector3.ZERO,
	@SerialName("rotationX") val rotationX: Double = 0.0,
	@SerialName("rotationY") val rotationY: Double = 0.0,
	@SerialName("rotationZ") val rotationZ: Double = 0.0,
	@SerialName("shade") val shade: Boolean = true,
	@SerialName("gradientShade") val gradientShade: Boolean = false,
	@SerialName("climateColorMap") val climateColorMap: String? = null,
	@SerialName("seasonColorMap") val seasonColorMap: String? = null,
	@SerialName("zOffset") val zOffset: Int = 0,
	@SerialName("renderPass") val renderPass: Int = -1,
	@SerialName("disableRandomDrawOffset") val disableRandomDrawOffset: Boolean = false,
	@SerialName("unwrapMode") val unwrapMode: Int = 0,
	@SerialName("unwrapRotation") val unwrapRotation: Int = 0,
	@SerialName("autoUnwrap") val autoUnwrap: Boolean = true,
	@SerialName("uv") val uv: DocumentUvPoint? = null,
	@SerialName("renderInEditor") val renderInEditor: Boolean = true,
	@SerialName("faces") val faces: Map<DocumentFaceSide, DocumentFace> = emptyMap(),
	@SerialName("children") val children: List<DocumentElement> = emptyList(),
	@SerialName("attachmentpoints") val attachmentPoints: List<DocumentAttachmentPoint> = emptyList(),
) {
	/** The element width along the X axis, derived from its two corners. */
	val width: Double get() = to.x - from.x

	/** The element height along the Y axis, derived from its two corners. */
	val height: Double get() = to.y - from.y

	/** The element depth along the Z axis, derived from its two corners. */
	val depth: Double get() = to.z - from.z

	/**
	 * Returns the dimensions of one face from the element's size.
	 *
	 * @param DocumentFaceSide side The face side to measure.
	 * @return DocumentFaceDimension The face width and height.
	 */
	fun faceDimension(side: DocumentFaceSide): DocumentFaceDimension =
		when (side) {
			DocumentFaceSide.NORTH, DocumentFaceSide.SOUTH -> DocumentFaceDimension(width, height)
			DocumentFaceSide.EAST, DocumentFaceSide.WEST -> DocumentFaceDimension(depth, height)
			DocumentFaceSide.UP, DocumentFaceSide.DOWN -> DocumentFaceDimension(width, depth)
		}

	/**
	 * Returns the element's effective UV origin, deriving it from its enabled faces when omitted.
	 *
	 * This reproduces the Java importer's setTexFromFace fallback: the minimum start U and V over the
	 * enabled faces, or 999 when no face is enabled.
	 *
	 * @return DocumentUvPoint The explicit or derived UV origin.
	 */
	fun effectiveUv(): DocumentUvPoint {
		val explicit = uv

		if (explicit != null) {
			return explicit
		}

		var startU = 999.0
		var startV = 999.0

		for (face in faces.values) {
			if (!face.enabled) {
				continue
			}

			startU = minOf(startU, face.uv.startU)
			startV = minOf(startV, face.uv.startV)
		}

		return DocumentUvPoint(startU, startV)
	}
}

/**
 * The derived width and height of one face.
 *
 * @property Double width The face width along its horizontal axis.
 * @property Double height The face height along its vertical axis.
 */
data class DocumentFaceDimension(
	val width: Double,
	val height: Double,
)

/**
 * One element's deltas in a keyframe.
 *
 * A null component means the key is absent from the document; the Java importer treats a group as set
 * when any of its three keys is present, with the missing components retaining the defaults 0, 0, 0
 * for position and rotation and 1, 1, 1 for stretch.
 *
 * @property Double? offsetX The X position delta, or null when its key is absent.
 * @property Double? offsetY The Y position delta, or null when its key is absent.
 * @property Double? offsetZ The Z position delta, or null when its key is absent.
 * @property Double? rotationX The X rotation delta, or null when its key is absent.
 * @property Double? rotationY The Y rotation delta, or null when its key is absent.
 * @property Double? rotationZ The Z rotation delta, or null when its key is absent.
 * @property Double? stretchX The X stretch factor, or null when its key is absent.
 * @property Double? stretchY The Y stretch factor, or null when its key is absent.
 * @property Double? stretchZ The Z stretch factor, or null when its key is absent.
 * @property Boolean rotShortestDistanceX Whether X rotation takes the shortest way round.
 * @property Boolean rotShortestDistanceY Whether Y rotation takes the shortest way round.
 * @property Boolean rotShortestDistanceZ Whether Z rotation takes the shortest way round.
 */
@Serializable
data class DocumentKeyframeElement(
	@SerialName("offsetX") val offsetX: Double? = null,
	@SerialName("offsetY") val offsetY: Double? = null,
	@SerialName("offsetZ") val offsetZ: Double? = null,
	@SerialName("rotationX") val rotationX: Double? = null,
	@SerialName("rotationY") val rotationY: Double? = null,
	@SerialName("rotationZ") val rotationZ: Double? = null,
	@SerialName("stretchX") val stretchX: Double? = null,
	@SerialName("stretchY") val stretchY: Double? = null,
	@SerialName("stretchZ") val stretchZ: Double? = null,
	@SerialName("rotShortestDistanceX") val rotShortestDistanceX: Boolean = false,
	@SerialName("rotShortestDistanceY") val rotShortestDistanceY: Boolean = false,
	@SerialName("rotShortestDistanceZ") val rotShortestDistanceZ: Boolean = false,
) {
	/** Whether any of the three position keys is present. */
	val positionSet: Boolean get() = offsetX != null || offsetY != null || offsetZ != null

	/** Whether any of the three rotation keys is present. */
	val rotationSet: Boolean get() = rotationX != null || rotationY != null || rotationZ != null

	/** Whether any of the three stretch keys is present. */
	val stretchSet: Boolean get() = stretchX != null || stretchY != null || stretchZ != null

	/**
	 * Returns the position delta with Java's default for any absent component.
	 *
	 * @return DocumentVector3 The resolved position delta.
	 */
	fun resolvedPosition(): DocumentVector3 = DocumentVector3(offsetX ?: 0.0, offsetY ?: 0.0, offsetZ ?: 0.0)

	/**
	 * Returns the rotation delta with Java's default for any absent component.
	 *
	 * @return DocumentVector3 The resolved rotation delta.
	 */
	fun resolvedRotation(): DocumentVector3 = DocumentVector3(rotationX ?: 0.0, rotationY ?: 0.0, rotationZ ?: 0.0)

	/**
	 * Returns the stretch factor with Java's default for any absent component.
	 *
	 * @return DocumentVector3 The resolved stretch factor.
	 */
	fun resolvedStretch(): DocumentVector3 = DocumentVector3(stretchX ?: 1.0, stretchY ?: 1.0, stretchZ ?: 1.0)
}

/**
 * One keyframe of an animation.
 *
 * @property Int frame The frame number.
 * @property Map<String, DocumentKeyframeElement> elements The animated elements, keyed by element name.
 */
@Serializable
data class DocumentKeyframe(
	@SerialName("frame") val frame: Int = 0,
	@SerialName("elements") val elements: Map<String, DocumentKeyframeElement> = emptyMap(),
)

/**
 * One animation in the document.
 *
 * @property String name The animation name shown in the editor.
 * @property Int version The animation version, written as a quoted string when above 0.
 * @property String? code The authored animation code, or null when its key is absent.
 * @property Int quantityFrames The animation length in frames.
 * @property ActivityStoppedHandling onActivityStopped What happens when the entity stops.
 * @property AnimationEndHandling onAnimationEnd What happens when the animation ends.
 * @property List<DocumentKeyframe> keyframes The authored keyframes.
 */
@Serializable
data class DocumentAnimation(
	@SerialName("name") val name: String = "",
	@SerialName("version") val version: Int = 0,
	@SerialName("code") val code: String? = null,
	@SerialName("quantityframes") val quantityFrames: Int = 30,
	@SerialName("onActivityStopped") val onActivityStopped: ActivityStoppedHandling = ActivityStoppedHandling.Rewind,
	@SerialName("onAnimationEnd") val onAnimationEnd: AnimationEndHandling = AnimationEndHandling.Repeat,
	@SerialName("keyframes") val keyframes: List<DocumentKeyframe> = emptyList(),
) {
	/**
	 * Returns the code the exporter writes, lowercased with the Java name fallback.
	 *
	 * The Java getter returns the lowercased animation name when the code is null or the literal
	 * string "null"; the exporter lowercases whatever the getter returns.
	 *
	 * @return String The lowercased animation code written to the document.
	 */
	fun effectiveCode(): String {
		val authored = code?.takeUnless { value -> value == "null" } ?: name

		return authored.lowercase()
	}
}

/**
 * The root of a VSMC model document.
 *
 * The ambient occlusion flag and mount backdrop shape are read from old documents but never written,
 * matching the Java exporter.
 *
 * @property DocumentEditor editor The editor-scoped settings.
 * @property Int textureWidth The default texture width in model units.
 * @property Int textureHeight The default texture height in model units.
 * @property Map<String, DocumentTextureSize> textureSizes Per-texture size overrides, keyed by code.
 * @property Map<String, String> textures The texture code to sub-path map.
 * @property List<DocumentElement> elements The root elements of the model.
 * @property List<DocumentAnimation> animations The animations, written only when non-empty.
 * @property Boolean ambientOcclusion The legacy ambient occlusion flag, read but never written.
 */
@Serializable
data class VsmcDocument(
	@SerialName("editor") val editor: DocumentEditor = DocumentEditor(),
	@SerialName("textureWidth") val textureWidth: Int = 16,
	@SerialName("textureHeight") val textureHeight: Int = 16,
	@SerialName("textureSizes") val textureSizes: Map<String, DocumentTextureSize> = emptyMap(),
	@SerialName("textures") val textures: Map<String, String> = emptyMap(),
	@SerialName("elements") val elements: List<DocumentElement> = emptyList(),
	@SerialName("animations") val animations: List<DocumentAnimation> = emptyList(),
	@SerialName("ambientocclusion") val ambientOcclusion: Boolean = true,
)