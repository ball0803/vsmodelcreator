package at.vintagestory.modelcreator.edit

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The session's request buses: pure plumbing with no other session state involved.
 */
class SessionRequestBus : SessionRequests {
	private val mutableSaveRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

	/** The save requests (see [SessionRequests.saveRequests]). */
	override val saveRequests: SharedFlow<Unit> = mutableSaveRequests.asSharedFlow()

	private val mutableReloadTextureRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

	/** The texture-reload requests (see [SessionRequests.reloadTextureRequests]). */
	override val reloadTextureRequests: SharedFlow<Unit> = mutableReloadTextureRequests.asSharedFlow()

	private val mutableSnowTextureRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

	/** The snow-texture requests (see [SessionRequests.snowTextureRequests]). */
	override val snowTextureRequests: SharedFlow<Unit> = mutableSnowTextureRequests.asSharedFlow()

	override fun requestSave() {
		mutableSaveRequests.tryEmit(Unit)
	}

	override fun requestReloadTextures() {
		mutableReloadTextureRequests.tryEmit(Unit)
	}

	override fun requestSnowTexture() {
		mutableSnowTextureRequests.tryEmit(Unit)
	}
}