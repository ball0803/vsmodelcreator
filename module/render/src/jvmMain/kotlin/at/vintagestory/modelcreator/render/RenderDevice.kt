package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * An opaque uploaded mesh handle.
 */
interface GpuMesh

/**
 * An opaque uploaded texture handle.
 */
interface GpuTexture

/**
 * An opaque offscreen render target handle.
 */
interface RenderTarget

/**
 * The GPU abstraction the viewport renders through.
 *
 * No LWJGL type appears here.  Resource creation and destruction, drawing, and pixel read-back all pass
 * through this interface, so the scene description and the Compose-facing frame producer never know
 * which graphics API is underneath.
 */
interface RenderDevice {
	/**
	 * Uploads a model mesh to the GPU.
	 *
	 * @param ModelMesh mesh The mesh to upload.
	 * @return GpuMesh The opaque uploaded mesh.
	 */
	fun createMesh(mesh: ModelMesh): GpuMesh

	/**
	 * Releases an uploaded mesh.
	 *
	 * @param GpuMesh mesh The mesh to release.
	 */
	fun destroyMesh(mesh: GpuMesh)

	/**
	 * Uploads an RGBA texture image to the GPU.
	 *
	 * @param RasterImage image The texture pixels.
	 * @return GpuTexture The opaque uploaded texture.
	 */
	fun createTexture(image: RasterImage): GpuTexture

	/**
	 * Releases an uploaded texture.
	 *
	 * @param GpuTexture texture The texture to release.
	 */
	fun destroyTexture(texture: GpuTexture)

	/**
	 * Creates an offscreen color and depth render target.
	 *
	 * @param Int width The target width in pixels.
	 * @param Int height The target height in pixels.
	 * @return RenderTarget The opaque render target.
	 */
	fun createRenderTarget(width: Int, height: Int): RenderTarget

	/**
	 * Releases an offscreen render target.
	 *
	 * @param RenderTarget target The target to release.
	 */
	fun destroyRenderTarget(target: RenderTarget)

	/**
	 * Draws one complete viewport scene into a render target.
	 *
	 * @param RenderTarget target The offscreen target to draw into.
	 * @param RenderScene scene The camera, mesh, textures, and display options.
	 */
	fun draw(target: RenderTarget, scene: RenderScene)

	/**
	 * Reads the target's color attachment back as a top-left-origin RGBA frame.
	 *
	 * @param RenderTarget target The target to read.
	 * @return RenderFrame The read-back frame.
	 */
	fun readPixels(target: RenderTarget): RenderFrame

	/**
	 * Releases every resource the device owns, including any hidden context.
	 */
	fun close()
}

/**
 * The device-ready scene consumed by [RenderDevice.draw].
 *
 * @property Camera camera The camera supplying view and projection matrices.
 * @property GpuMesh mesh The uploaded model and overlay mesh.
 * @property Map<TextureCode, GpuTexture> textures The uploaded textures keyed by texture code.
 * @property ViewportDisplayOptions display The viewport furniture and background toggles.
 */
data class RenderScene(
	val camera: Camera,
	val mesh: GpuMesh,
	val textures: Map<TextureCode, GpuTexture> = emptyMap(),
	val display: ViewportDisplayOptions = ViewportDisplayOptions(),
)

/**
 * Renders a scene to a temporary target and reads it back in one call.
 *
 * @param RenderScene scene The scene to draw.
 * @param Int width The frame width in pixels.
 * @param Int height The frame height in pixels.
 * @return RenderFrame The read-back frame.
 */
fun RenderDevice.renderFrame(scene: RenderScene, width: Int, height: Int): RenderFrame {
	val target = createRenderTarget(width, height)

	try {
		draw(target, scene)

		return readPixels(target)
	} finally {
		destroyRenderTarget(target)
	}
}