package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The session's view settings as observable flows, adapted from umamo's tool-settings collaborator.
 * Every change notifies the owner so the session's single [EditorState] flow stays synchronized.
 *
 * @param EditorViewState initialViewState The initial view settings.
 * @param Function onViewChange Called with the new view state after every change.
 */
class ToolSettings(
	initialViewState: EditorViewState = EditorViewState(),
	private val onViewChange: (EditorViewState) -> Unit = {},
) : SessionToolSettings {
	private val mutableTextureRenderingEnabled = MutableStateFlow(initialViewState.textureRenderingEnabled)

	/** Whether the renderer draws textures (see [SessionToolSettings.textureRenderingEnabled]). */
	override val textureRenderingEnabled: StateFlow<Boolean> = mutableTextureRenderingEnabled.asStateFlow()

	private val mutableRoundUvMode = MutableStateFlow(initialViewState.roundUvMode)

	/** Whether auto-UV rounds the face extent (see [SessionToolSettings.roundUvMode]). */
	override val roundUvMode: StateFlow<Boolean> = mutableRoundUvMode.asStateFlow()

	private val mutableNoTextureScale = MutableStateFlow(initialViewState.noTextureScale)

	/** The no-texture pixel scale (see [SessionToolSettings.noTextureScale]). */
	override val noTextureScale: StateFlow<Double> = mutableNoTextureScale.asStateFlow()

	private val mutableRotatedFacesByElement = MutableStateFlow(initialViewState.rotatedFacesByElement)

	/** The rotated face cache (see [SessionToolSettings.rotatedFacesByElement]). */
	override val rotatedFacesByElement: StateFlow<Map<ElementId, List<BlockFacing>>> =
		mutableRotatedFacesByElement.asStateFlow()

	/**
	 * Gathers the current settings as one immutable view state.
	 *
	 * @return EditorViewState The current view state.
	 */
	override fun viewState(): EditorViewState =
		EditorViewState(
			textureRenderingEnabled = mutableTextureRenderingEnabled.value,
			roundUvMode = mutableRoundUvMode.value,
			noTextureScale = mutableNoTextureScale.value,
			rotatedFacesByElement = mutableRotatedFacesByElement.value,
		)

	/**
	 * Replaces every setting with [viewState], notifying the owner unless suppressed.
	 *
	 * @param EditorViewState viewState The new view state.
	 * @param Boolean notify Whether to notify the owner after replacing the settings.
	 */
	internal fun replace(viewState: EditorViewState, notify: Boolean = true) {
		if (viewState() == viewState) {
			return
		}

		mutableTextureRenderingEnabled.value = viewState.textureRenderingEnabled
		mutableRoundUvMode.value = viewState.roundUvMode
		mutableNoTextureScale.value = viewState.noTextureScale
		mutableRotatedFacesByElement.value = viewState.rotatedFacesByElement

		if (notify) {
			onViewChange(viewState())
		}
	}

	/**
	 * Replaces every setting without notifying the owner, used when restoring a history snapshot.
	 *
	 * @param EditorViewState viewState The snapshot view state to restore.
	 */
	fun restoreSilently(viewState: EditorViewState) {
		replace(viewState, notify = false)
	}

	override fun setTextureRenderingEnabled(enabled: Boolean) {
		replace(viewState().copy(textureRenderingEnabled = enabled))
	}

	override fun setRoundUvMode(enabled: Boolean) {
		replace(viewState().copy(roundUvMode = enabled))
	}

	override fun setNoTextureScale(scale: Double) {
		replace(viewState().copy(noTextureScale = scale))
	}

	override fun updateRotatedFaces(elementId: ElementId, rotatedFaces: List<BlockFacing>) {
		replace(viewState().copy(rotatedFacesByElement = rotatedFacesByElement.value + (elementId to rotatedFaces)))
	}
}