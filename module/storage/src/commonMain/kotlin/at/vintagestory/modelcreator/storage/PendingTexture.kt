package at.vintagestory.modelcreator.storage

import okio.Path

/**
 * The default number of frames a queued texture waits before it is loaded.
 *
 * The Java implementation delayed every queued texture by three frames because GIMP's overwrite
 * feature briefly left a texture file unreadable.
 */
const val DEFAULT_PENDING_TEXTURE_LOAD_DELAY_FRAMES: Int = 3

/**
 * A neutral reference to a stored texture entry, mirroring the runtime model's texture fields.
 *
 * The storage module has no project dependencies, so the queue carries the fields the loader needs
 * rather than the runtime's own entry type.
 *
 * @property String code The texture code faces refer to.
 * @property String filePath The texture file path.
 * @property String projectType The project kind the texture belongs to.
 * @property Int width The texture image width in pixels.
 * @property Int height The texture image height in pixels.
 */
data class PendingTextureEntry(
	val code: String,
	val filePath: String = "",
	val projectType: String = "normal",
	val width: Int = 0,
	val height: Int = 0,
)

/**
 * Receives the result of loading a queued texture.
 */
fun interface TextureLoadCallback {
	/**
	 * Reports whether the texture was newly created and any load error.
	 *
	 * @param Boolean isNew Whether the texture created a new entry.
	 * @param String? errorMessage The load error, or null when loading succeeded.
	 * @param String texture The texture's display name.
	 */
	fun onTextureLoaded(isNew: Boolean, errorMessage: String?, texture: String)
}

/**
 * One texture change waiting to be loaded.
 *
 * The item keeps the Java loader queue's defaults and mode flags: a new texture waits three frames
 * before loading, while an entry refresh is indicated by a non-null [entry].
 *
 * @property String? textureName The display name of a new texture.
 * @property Path? textureFile The texture image file.
 * @property TextureLoadCallback? callback The callback invoked after the load attempt.
 * @property String projectType The project kind the texture belongs to.
 * @property PendingTextureEntry? entry The existing entry to reload, when this is a refresh.
 * @property Int loadDelay Frames left before the item is ready to load.
 * @property Boolean doReplaceAll Whether the texture replaces all texture codes.
 * @property Boolean doReplacedForSelectedElement Whether the texture replaces the selected element's codes.
 * @property Boolean insertTextureSizeEntry Whether the loader inserts a texture size entry.
 */
data class PendingTexture(
	val textureName: String? = null,
	val textureFile: Path? = null,
	val callback: TextureLoadCallback? = null,
	val projectType: String = "normal",
	val entry: PendingTextureEntry? = null,
	val loadDelay: Int = DEFAULT_PENDING_TEXTURE_LOAD_DELAY_FRAMES,
	val doReplaceAll: Boolean = false,
	val doReplacedForSelectedElement: Boolean = false,
	val insertTextureSizeEntry: Boolean = false,
)

/**
 * The ordered queue of pending texture loads.
 *
 * Each frame decrements the queued items' delay; items whose delay is already zero are returned in
 * enqueue order, matching the Java render loop's pending texture pass.
 */
class PendingTextureQueue {
	private val items = mutableListOf<PendingTexture>()

	/**
	 * Appends one texture change to the end of the queue.
	 *
	 * @param PendingTexture texture The item to enqueue.
	 */
	fun enqueue(texture: PendingTexture) {
		items.add(texture)
	}

	/**
	 * Appends several texture changes in iteration order.
	 *
	 * @param Iterable<PendingTexture> textures The items to enqueue.
	 */
	fun enqueueAll(textures: Iterable<PendingTexture>) {
		for (texture in textures) {
			items.add(texture)
		}
	}

	/**
	 * Advances the queue by one frame.
	 *
	 * Items with a positive delay are copied with the delay decremented and stay queued; items whose
	 * delay is already zero are removed and returned in queue order.
	 *
	 * @return List<PendingTexture> The textures ready to load, in queue order.
	 */
	fun advanceFrame(): List<PendingTexture> {
		val remaining = mutableListOf<PendingTexture>()
		val ready = mutableListOf<PendingTexture>()

		for (texture in items) {
			if (texture.loadDelay > 0) {
				remaining.add(texture.copy(loadDelay = texture.loadDelay - 1))
			} else {
				ready.add(texture)
			}
		}

		items.clear()
		items.addAll(remaining)

		return ready
	}

	/**
	 * Returns how many items are still queued.
	 *
	 * @return Int The number of queued items.
	 */
	fun pendingCount(): Int = items.size
}