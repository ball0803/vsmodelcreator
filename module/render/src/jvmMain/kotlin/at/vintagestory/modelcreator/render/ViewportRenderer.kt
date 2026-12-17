package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * The Compose-facing frame producer.
 *
 * A consumer hands over the pure scene and a viewport size and receives a [RenderFrame] whose RGBA
 * bytes can be copied into a Compose bitmap.  The producer owns upload caching and the offscreen target.
 */
interface FrameProducer {
	/**
	 * Produces one frame for a scene and viewport size.
	 *
	 * @param ViewportScene scene The pure scene to draw.
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @return RenderFrame The read-back top-left-origin RGBA frame.
	 */
	fun render(scene: ViewportScene, width: Int, height: Int): RenderFrame

	/**
	 * Releases every GPU resource the producer owns.
	 */
	fun close()
}

/**
 * A frame producer that caches the uploaded mesh, textures, and target across frames.
 *
 * @property RenderDevice device The underlying render device.
 * @property Boolean closeDeviceOnClose Whether closing the producer also closes the device.
 */
class ViewportRenderer(
	private val device: RenderDevice,
	private val closeDeviceOnClose: Boolean = false,
) : FrameProducer {
	private var uploadedMeshSource: ModelMesh? = null
	private var uploadedMeshHandle: GpuMesh? = null
	private val uploadedTextureSources = mutableMapOf<TextureCode, SceneTexture>()
	private val uploadedTextureHandles = mutableMapOf<TextureCode, GpuTexture>()
	private var targetHandle: RenderTarget? = null
	private var targetWidth = 0
	private var targetHeight = 0
	private var closed = false

	/**
	 * Produces one frame, uploading only resources that changed since the last frame.
	 *
	 * @param ViewportScene scene The pure scene to draw.
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @return RenderFrame The read-back top-left-origin RGBA frame.
	 */
	override fun render(scene: ViewportScene, width: Int, height: Int): RenderFrame {
		check(!closed) { "ViewportRenderer is closed" }
		require(width > 0 && height > 0) { "Viewport dimensions must be positive" }
		synchronizeMesh(scene.mesh)
		synchronizeTextures(scene.textures)
		synchronizeTarget(width, height)
		val meshHandle = uploadedMeshHandle ?: error("Mesh upload failed")
		val target = targetHandle ?: error("Render target creation failed")
		val renderScene = RenderScene(scene.camera, meshHandle, uploadedTextureHandles.toMap(), scene.display)

		device.draw(target, renderScene)

		return device.readPixels(target)
	}

	/**
	 * Releases the mesh, textures, target, and optionally the device.
	 */
	override fun close() {
		if (closed) {
			return
		}

		closed = true
		uploadedMeshHandle?.let { handle ->
			device.destroyMesh(handle)
		}
		uploadedMeshHandle = null
		uploadedMeshSource = null

		for (handle in uploadedTextureHandles.values) {
			device.destroyTexture(handle)
		}

		uploadedTextureHandles.clear()
		uploadedTextureSources.clear()
		targetHandle?.let { target ->
			device.destroyRenderTarget(target)
		}
		targetHandle = null

		if (closeDeviceOnClose) {
			device.close()
		}
	}

	/**
	 * Replaces the uploaded mesh when the caller supplies a new mesh instance.
	 *
	 * @param ModelMesh mesh The current mesh.
	 */
	private fun synchronizeMesh(mesh: ModelMesh) {
		if (uploadedMeshSource === mesh && uploadedMeshHandle != null) {
			return
		}

		uploadedMeshHandle?.let { handle ->
			device.destroyMesh(handle)
		}
		uploadedMeshHandle = device.createMesh(mesh)
		uploadedMeshSource = mesh
	}

	/**
	 * Uploads new or changed textures and releases ones no longer present.
	 *
	 * @param Map<TextureCode, SceneTexture> textures The current texture map.
	 */
	private fun synchronizeTextures(textures: Map<TextureCode, SceneTexture>) {
		val removedCodes = uploadedTextureHandles.keys.filter { code -> !textures.containsKey(code) }

		for (code in removedCodes) {
			uploadedTextureHandles.remove(code)?.let { handle ->
				device.destroyTexture(handle)
			}
			uploadedTextureSources.remove(code)
		}

		for ((code, texture) in textures) {
			val previous = uploadedTextureSources[code]

			if (previous === texture && uploadedTextureHandles.containsKey(code)) {
				continue
			}

			uploadedTextureHandles.remove(code)?.let { handle ->
				device.destroyTexture(handle)
			}
			uploadedTextureHandles[code] = device.createTexture(texture.image)
			uploadedTextureSources[code] = texture
		}
	}

	/**
	 * Recreates the offscreen target when the viewport size changes.
	 *
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 */
	private fun synchronizeTarget(width: Int, height: Int) {
		if (targetHandle != null && targetWidth == width && targetHeight == height) {
			return
		}

		targetHandle?.let { target ->
			device.destroyRenderTarget(target)
		}
		targetHandle = device.createRenderTarget(width, height)
		targetWidth = width
		targetHeight = height
	}

	companion object {
		/**
		 * Opens the default LWJGL 3 device and wraps it in a frame producer.
		 *
		 * @return ViewportRenderer The producer, owning its device.
		 */
		fun createGl(): ViewportRenderer = ViewportRenderer(LwjglRenderDevice.create(), true)

		/**
		 * Opens the default device when a GL context is available.
		 *
		 * @return ViewportRenderer? The producer, or null when no GL context can be created.
		 */
		fun createGlOrNull(): ViewportRenderer? =
			try {
				createGl()
			} catch (_: Throwable) {
				null
			}
	}
}