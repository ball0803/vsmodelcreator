package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry

/**
 * The immutable project document: the model tree, animations, textures, and project settings.
 *
 * @property List<Element> rootElements The root elements of the element forest.
 * @property List<Animation> animations The document animations.
 * @property Map<TextureCode, TextureEntry> texturesByCode The texture entries by code, in document order.
 * @property Map<TextureCode, Sized> textureSizes Per-code texture sizes in voxels.
 * @property Map<TextureCode, String> missingTexturesByCode Missing texture sub-paths by code.
 * @property Int textureWidth The default texture width in voxels.
 * @property Int textureHeight The default texture height in voxels.
 * @property Boolean entityTextureMode Whether entity-mode auto-unwrapping is active.
 * @property Boolean ambientOcclusion Whether ambient occlusion is enabled.
 * @property Boolean allAngles Whether rotation unlocks all angles.
 * @property String? backDropShape The main backdrop shape name, or null when unset.
 * @property String? mountBackDropShape The mount backdrop shape name, or null when unset.
 * @property String? filePath The saved document path, or null when never saved.
 * @property String? collapsedPaths The serialized tree fold state, or null when unset.
 * @property Boolean needsSaving Whether the document has unsaved edits.
 * @property List<ElementGroup> groups The persistent outliner group layers, stored flat with nesting by reference.
 */
data class EditorDocument(
	val rootElements: List<Element> = emptyList(),
	val animations: List<Animation> = emptyList(),
	val texturesByCode: Map<TextureCode, TextureEntry> = emptyMap(),
	val textureSizes: Map<TextureCode, Sized> = emptyMap(),
	val missingTexturesByCode: Map<TextureCode, String> = emptyMap(),
	val textureWidth: Int = 16,
	val textureHeight: Int = 16,
	val entityTextureMode: Boolean = false,
	val ambientOcclusion: Boolean = false,
	val allAngles: Boolean = false,
	val backDropShape: String? = null,
	val mountBackDropShape: String? = null,
	val filePath: String? = null,
	val collapsedPaths: String? = null,
	val needsSaving: Boolean = false,
	val groups: List<ElementGroup> = emptyList(),
) {
	/**
	 * Reports whether display state should be persisted for this document.
	 *
	 * @return Boolean True when the document carries at least one group layer.
	 */
	fun hasGroups(): Boolean = groups.isNotEmpty()

	/**
	 * Finds an element by its document name.
	 *
	 * @param ElementId elementId The element id to find.
	 * @return Element? The element, or null when no element carries that id.
	 */
	fun findElement(elementId: ElementId): Element? = rootElements.findElementInTree(elementId)

	/**
	 * Finds an attachment point by its code anywhere in the forest.
	 *
	 * @param AttachmentPointId code The attachment point code to find.
	 * @return AttachmentPoint? The attachment point, or null when absent.
	 */
	fun findAttachmentPoint(code: AttachmentPointId): AttachmentPoint? = rootElements.findAttachmentPointInTree(code)

	/**
	 * Finds an animation by its document name.
	 *
	 * @param AnimationId name The animation name to find.
	 * @return Animation? The animation, or null when absent.
	 */
	fun findAnimation(name: AnimationId): Animation? = animations.firstOrNull { animation -> animation.name == name }

	/**
	 * Flattens the element forest in pre-order.
	 *
	 * @return List<Element> Every element in the forest.
	 */
	fun flattenElements(): List<Element> = rootElements.flattenElements()

	/**
	 * Reports whether an element name is already used outside the excluded element's subtree.
	 *
	 * @param ElementId name The name to check.
	 * @param ElementId? exceptElementId The element whose subtree is ignored, or null for none.
	 * @return Boolean True when another element carries the name.
	 */
	fun isElementNameUsed(name: ElementId, exceptElementId: ElementId? = null): Boolean {
		val excludedIds = exceptElementId?.let { elementId -> findElement(elementId)?.subtreeIds() }.orEmpty()

		return flattenElements().any { element -> element.name == name && element.name !in excludedIds }
	}

	/**
	 * Counts every element in the forest, children included.
	 *
	 * @return Int The total number of elements.
	 */
	fun totalQuantityElements(): Int = flattenElements().size

	/**
	 * Counts the triangles the whole forest contributes, two per enabled face.
	 *
	 * @return Int The total triangle count.
	 */
	fun countTriangles(): Int = rootElements.sumOf { element -> element.countTriangles() }

	/**
	 * Collects every texture code used by any face in the forest.
	 *
	 * @return Set<TextureCode> The texture codes in use.
	 */
	fun collectTextureCodes(): Set<TextureCode> {
		val codes = LinkedHashSet<TextureCode>()

		for (rootElement in rootElements) {
			codes.addAll(rootElement.collectTextureCodes())
		}

		return codes
	}

	/**
	 * Indexes step children by the id of the parent they name.
	 *
	 * @return Map<ElementId, List<Element>> The step children per parent id.
	 */
	fun stepChildrenByParent(): Map<ElementId, List<Element>> = rootElements.stepChildrenByParent()

	/**
	 * Builds the UV context this document describes.
	 *
	 * @param Boolean roundUvMode Whether auto-UV rounds the face extent.
	 * @param Double noTextureScale The scale used when a face names no loaded texture.
	 * @return UvContext The UV context for this document.
	 */
	fun uvContext(roundUvMode: Boolean = true, noTextureScale: Double = 2.0): UvContext =
		UvContext(
			textureWidth = textureWidth,
			textureHeight = textureHeight,
			textureSizes = textureSizes,
			texturesByCode = texturesByCode,
			noTextureScale = noTextureScale,
			roundUvMode = roundUvMode,
			entityTextureMode = entityTextureMode,
		)
}