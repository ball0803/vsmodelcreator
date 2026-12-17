package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import kotlinx.coroutines.flow.StateFlow

/**
 * The view settings a session carries between gestures and a saved document carries between sessions.
 * [EditorSession] exposes this surface by delegation to its [ToolSettings] instance.
 */
interface SessionToolSettings {
	/** Whether the renderer draws textures. */
	val textureRenderingEnabled: StateFlow<Boolean>

	/** Whether auto-UV rounds the face extent instead of flooring it. */
	val roundUvMode: StateFlow<Boolean>

	/** The pixel scale used for a face with no loaded texture. */
	val noTextureScale: StateFlow<Double>

	/** The last rotated face order computed per element. */
	val rotatedFacesByElement: StateFlow<Map<ElementId, List<BlockFacing>>>

	/**
	 * Gathers the current settings as one immutable view state.
	 *
	 * @return EditorViewState The current view state.
	 */
	fun viewState(): EditorViewState

	/**
	 * Sets whether the renderer draws textures.
	 *
	 * @param Boolean enabled The new texture-rendering flag.
	 */
	fun setTextureRenderingEnabled(enabled: Boolean)

	/**
	 * Sets whether auto-UV rounds the face extent.
	 *
	 * @param Boolean enabled The new rounding flag.
	 */
	fun setRoundUvMode(enabled: Boolean)

	/**
	 * Sets the pixel scale used when a face names no loaded texture.
	 *
	 * @param Double scale The new scale.
	 */
	fun setNoTextureScale(scale: Double)

	/**
	 * Stores the rotated face order an element was last drawn with.
	 *
	 * @param ElementId elementId The element id.
	 * @param List<BlockFacing> rotatedFaces The rotated face order, in original side order.
	 */
	fun updateRotatedFaces(elementId: ElementId, rotatedFaces: List<BlockFacing>)
}