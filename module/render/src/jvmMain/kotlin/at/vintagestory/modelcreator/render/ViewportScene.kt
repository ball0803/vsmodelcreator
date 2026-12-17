package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * One texture ready for the viewport.
 *
 * @property RasterImage image The top-left-origin packed ARGB pixels.
 * @property Double voxelWidth The horizontal voxel grid width for UV normalization.
 * @property Double voxelHeight The vertical voxel grid height for UV normalization.
 */
data class SceneTexture(
	val image: RasterImage,
	val voxelWidth: Double = 16.0,
	val voxelHeight: Double = 16.0,
)

/**
 * The viewport furniture and background toggles consumed by the device.
 *
 * @property ViewportPalette palette The neutral viewport colors driving the background, grid, and furniture.
 * @property Boolean showGrid Whether the perspective grid, labels, and compass are shown.
 * @property Boolean showTreadmill Whether the scrolling treadmill grid is shown.
 * @property Double treadmillAccumulator The treadmill scroll accumulator in the zero-to-one range.
 * @property Boolean showCompass Whether the compass is shown when the grid is visible.
 * @property Boolean entityTextureMode Whether the entity front label is shown.
 * @property ScreenPoint? dropLocation The texture-drag location, or null when no drag is active.
 * @property Boolean textureTransparency Whether texture alpha is blended and kept instead of treated as opaque.
 * @property Boolean renderTextures Whether textured batches sample their texture; when false faces use their editor tint like the Java renderTexture toggle.
 */
data class ViewportDisplayOptions(
	val palette: ViewportPalette = ViewportPalette.light,
	val showGrid: Boolean = true,
	val showTreadmill: Boolean = false,
	val treadmillAccumulator: Double = 0.0,
	val showCompass: Boolean = true,
	val entityTextureMode: Boolean = false,
	val dropLocation: ScreenPoint? = null,
	val textureTransparency: Boolean = true,
	val renderTextures: Boolean = true,
)

/**
 * The pure scene a consumer hands to a [FrameProducer] each frame.
 *
 * @property ModelMesh mesh The mesh built from the runtime element tree.
 * @property Camera camera The viewport camera.
 * @property Map<TextureCode, SceneTexture> textures The textures the face codes reference.
 * @property ViewportDisplayOptions display The viewport furniture toggles.
 */
data class ViewportScene(
	val mesh: ModelMesh,
	val camera: Camera,
	val textures: Map<TextureCode, SceneTexture> = emptyMap(),
	val display: ViewportDisplayOptions = ViewportDisplayOptions(),
)