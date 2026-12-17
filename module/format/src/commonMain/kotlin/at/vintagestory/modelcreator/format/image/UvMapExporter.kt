package at.vintagestory.modelcreator.format.image

import kotlin.math.ceil
import kotlin.math.floor

/**
 * The six faces of an element, with the color the UV map assigns to each.
 *
 * The RGB values are the Java Face.ColorsByFace constants.
 *
 * @property Int sideIndex The Java face index, north through down.
 * @property Int red The red channel in the 0 to 255 range.
 * @property Int green The green channel in the 0 to 255 range.
 * @property Int blue The blue channel in the 0 to 255 range.
 */
enum class UvMapSide(
	val sideIndex: Int,
	val red: Int,
	val green: Int,
	val blue: Int,
) {
	NORTH(0, 179, 193, 255),
	EAST(1, 255, 179, 179),
	SOUTH(2, 179, 193, 255),
	WEST(3, 255, 179, 179),
	UP(4, 187, 255, 179),
	DOWN(5, 187, 255, 179),
}

/**
 * One face as the UV map exporter needs it.
 *
 * @property UvMapSide side The face side, which picks the fill color.
 * @property Boolean enabled Whether the face is drawn.
 * @property Double startU The UV rectangle start on the U axis.
 * @property Double startV The UV rectangle start on the V axis.
 * @property Double endU The UV rectangle end on the U axis.
 * @property Double endV The UV rectangle end on the V axis.
 * @property Float brightness The face brightness multiplier from the owning element.
 */
data class UvMapFace(
	val side: UvMapSide,
	val enabled: Boolean = true,
	val startU: Double = 0.0,
	val startV: Double = 0.0,
	val endU: Double = 16.0,
	val endV: Double = 16.0,
	val brightness: Float = 1f,
)

/**
 * One element node in the UV map layout tree.
 *
 * @property List<UvMapFace> faces The element's faces.
 * @property List<UvMapElement> children The child elements drawn after the element's own faces.
 */
data class UvMapElement(
	val faces: List<UvMapFace> = emptyList(),
	val children: List<UvMapElement> = emptyList(),
)

/**
 * The neutral input to the UV map exporter.
 *
 * @property Int textureWidth The project texture width in model units.
 * @property Int textureHeight The project texture height in model units.
 * @property Float textureScale The noTexScale preference, usually 2.
 * @property List<UvMapElement> elements The root elements to draw.
 */
data class UvMapLayout(
	val textureWidth: Int = 16,
	val textureHeight: Int = 16,
	val textureScale: Float = 2f,
	val elements: List<UvMapElement> = emptyList(),
)

/**
 * Draws the UV layout into a raster image and encodes it as PNG through a [PngCodec].
 *
 * The layout algorithm is the Java UVMapExporter's: the canvas is the texture size multiplied by the
 * texture scale, every enabled face of every element and its descendants paints its clamped UV
 * rectangle in the side color darkened by the face brightness, and the alpha channel is 76.
 *
 * @property PngCodec pngCodec The codec used to encode the rendered raster as PNG bytes.
 */
class UvMapExporter(
	private val pngCodec: PngCodec,
) {
	/**
	 * Renders the UV layout into a raster image.
	 *
	 * @param UvMapLayout layout The geometry and texture dimensions to draw.
	 * @return RasterImage The rendered UV map image.
	 */
	fun render(layout: UvMapLayout): RasterImage {
		val width = (layout.textureWidth * layout.textureScale).toInt()
		val height = (layout.textureHeight * layout.textureScale).toInt()
		val image = RasterImage(width, height, IntArray(width * height))

		drawElementList(image, layout.elements, layout.textureScale.toDouble(), width, height)

		return image
	}

	/**
	 * Renders the UV layout and encodes it as PNG bytes.
	 *
	 * @param UvMapLayout layout The geometry and texture dimensions to draw.
	 * @return ByteArray The encoded PNG bytes.
	 */
	fun encode(layout: UvMapLayout): ByteArray = pngCodec.encode(render(layout))

	/**
	 * Draws every enabled face of an element and then its children.
	 *
	 * @param RasterImage image The target image.
	 * @param List<UvMapElement> elements The elements to walk.
	 * @param Double scale The texture scale as a double for coordinate math.
	 * @param Int imageWidth The canvas width in pixels.
	 * @param Int imageHeight The canvas height in pixels.
	 */
	private fun drawElementList(image: RasterImage, elements: List<UvMapElement>, scale: Double, imageWidth: Int, imageHeight: Int) {
		for (element in elements) {
			for (face in element.faces) {
				if (!face.enabled) {
					continue
				}

				drawFace(image, face, scale, imageWidth, imageHeight)
			}

			drawElementList(image, element.children, scale, imageWidth, imageHeight)
		}
	}

	/**
	 * Paints one face's clamped UV rectangle.
	 *
	 * @param RasterImage image The target image.
	 * @param UvMapFace face The face to draw.
	 * @param Double scale The texture scale as a double for coordinate math.
	 * @param Int imageWidth The canvas width in pixels.
	 * @param Int imageHeight The canvas height in pixels.
	 */
	private fun drawFace(image: RasterImage, face: UvMapFace, scale: Double, imageWidth: Int, imageHeight: Int) {
		val startX = clamped(face.startU * scale, 0.0, imageWidth.toDouble())
		val startY = clamped(face.startV * scale, 0.0, imageHeight.toDouble())
		val endX = clamped(face.endU * scale, 0.0, imageWidth.toDouble())
		val endY = clamped(face.endV * scale, 0.0, imageHeight.toDouble())

		val redChannel = (255 * (face.side.red / 255f) * face.brightness).toInt()
		val greenChannel = (255 * (face.side.green / 255f) * face.brightness).toInt()
		val blueChannel = (255 * (face.side.blue / 255f) * face.brightness).toInt()
		val argb = (76 shl 24) or (redChannel shl 16) or (greenChannel shl 8) or blueChannel

		val minX = minOf(startX, endX).toInt()
		val minY = minOf(startY, endY).toInt()

		// Match the Java exporter's three-decimal rounding before ceiling the exclusive bound.
		val roundedMaxX = floor(maxOf(startX, endX) * 1000.0 + 0.5) / 1000.0
		val roundedMaxY = floor(maxOf(startY, endY) * 1000.0 + 0.5) / 1000.0
		val maxX = ceil(roundedMaxX).toInt()
		val maxY = ceil(roundedMaxY).toInt()

		for (x in minX until maxX) {
			for (y in minY until maxY) {
				image.setPixel(x, y, argb)
			}
		}
	}

	/**
	 * Clamps a value between a minimum and a maximum.
	 *
	 * @param Double value The value to clamp.
	 * @param Double minimum The lower bound.
	 * @param Double maximum The upper bound.
	 * @return Double The clamped value.
	 */
	private fun clamped(value: Double, minimum: Double, maximum: Double): Double = maxOf(minimum, minOf(value, maximum))
}