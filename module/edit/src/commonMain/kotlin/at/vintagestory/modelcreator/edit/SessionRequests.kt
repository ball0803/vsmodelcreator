package at.vintagestory.modelcreator.edit

import kotlinx.coroutines.flow.SharedFlow

/**
 * The session's request buses: fire-and-forget signals from command handlers to the external effects
 * that execute them.  [EditorSession] exposes this surface by delegation to its request bus.
 */
interface SessionRequests {
	/** Fires when the shell should save the current document. */
	val saveRequests: SharedFlow<Unit>

	/** Requests that the shell save the current document. */
	fun requestSave()

	/** Fires when the shell should reload the document's textures. */
	val reloadTextureRequests: SharedFlow<Unit>

	/** Requests that the shell reload the document's textures. */
	fun requestReloadTextures()

	/** Fires when the shell should load the snow layer texture. */
	val snowTextureRequests: SharedFlow<Unit>

	/** Requests that the shell load the snow layer texture. */
	fun requestSnowTexture()
}