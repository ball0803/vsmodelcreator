package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.TextureEntry

/**
 * A texture's size in model units, overriding the document-wide default for one texture code.
 *
 * @property Int width The horizontal size in model units.
 * @property Int height The vertical size in model units.
 */
data class TextureSize(
	val width: Int,
	val height: Int,
)

/**
 * The runtime aggregate of the element tree, animations, textures, and document-level settings.
 *
 * The runtime module has no project aggregate, so the conversion layer supplies this container for
 * ingest, export, texture reconcile, mesh building, and diffing.
 *
 * @property List<Element> elements The root elements in document order.
 * @property List<Animation> animations The authored animations in document order.
 * @property Map<TextureCode, TextureEntry> textures The loaded texture entries keyed by code.
 * @property Map<TextureCode, String> texturePaths The resolved code to sub-path map, without the PNG suffix.
 * @property Map<TextureCode, String> missingTextures Codes that did not resolve, keyed to their raw sub-path.
 * @property Map<TextureCode, TextureSize> textureSizes The per-code model-unit sizes.
 * @property Int textureWidth The default texture width in model units.
 * @property Int textureHeight The default texture height in model units.
 * @property DocumentEditor editor The editor-scoped document settings, including optional group layers.
 * @property Boolean ambientOcclusion The legacy ambient occlusion flag, read but never written.
 * @property String? textureBasePath The texture base directory this model was loaded against, used to strip the prefix when deriving a saved sub-path.
 */
data class RuntimeModel(
	val elements: List<Element> = emptyList(),
	val animations: List<Animation> = emptyList(),
	val textures: Map<TextureCode, TextureEntry> = emptyMap(),
	val texturePaths: Map<TextureCode, String> = emptyMap(),
	val missingTextures: Map<TextureCode, String> = emptyMap(),
	val textureSizes: Map<TextureCode, TextureSize> = emptyMap(),
	val textureWidth: Int = 16,
	val textureHeight: Int = 16,
	val editor: DocumentEditor = DocumentEditor(),
	val ambientOcclusion: Boolean = true,
	val textureBasePath: String? = null,
)