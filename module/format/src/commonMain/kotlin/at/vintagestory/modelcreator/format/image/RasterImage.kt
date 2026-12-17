package at.vintagestory.modelcreator.format.image

/**
 * A width by height raster image stored as packed ARGB pixels.
 *
 * The pixels are row-major from the top-left corner.  Each pixel is a 32-bit integer with alpha in
 * the most significant byte, then red, green, and blue, matching Java's TYPE_INT_ARGB layout and the
 * UV map exporter's bit packing.  The type is plain common data so :render can depend on :format
 * without seeing any platform image class.
 *
 * @property Int width The image width in pixels.
 * @property Int height The image height in pixels.
 * @property IntArray pixels The packed ARGB pixels in row-major order.
 */
class RasterImage(
	val width: Int,
	val height: Int,
	val pixels: IntArray,
) {
	init {
		require(width >= 0) { "Raster image width must be non-negative" }
		require(height >= 0) { "Raster image height must be non-negative" }
		require(pixels.size == width * height) { "Raster image pixel count must equal width * height" }
	}

	/**
	 * Returns the packed ARGB pixel at one position.
	 *
	 * @param Int x The column index.
	 * @param Int y The row index.
	 * @return Int The packed ARGB pixel.
	 */
	fun pixelAt(x: Int, y: Int): Int {
		require(x in 0 until width) { "Raster image x coordinate is out of bounds" }
		require(y in 0 until height) { "Raster image y coordinate is out of bounds" }

		return pixels[y * width + x]
	}

	/**
	 * Replaces the packed ARGB pixel at one position.
	 *
	 * @param Int x The column index.
	 * @param Int y The row index.
	 * @param Int argb The packed ARGB pixel to store.
	 */
	fun setPixel(x: Int, y: Int, argb: Int) {
		require(x in 0 until width) { "Raster image x coordinate is out of bounds" }
		require(y in 0 until height) { "Raster image y coordinate is out of bounds" }

		pixels[y * width + x] = argb
	}

	override fun equals(other: Any?): Boolean {
		if (this === other) {
			return true
		}

		if (other !is RasterImage) {
			return false
		}

		return width == other.width && height == other.height && pixels.contentEquals(other.pixels)
	}

	override fun hashCode(): Int {
		var result = width

		result = 31 * result + height
		result = 31 * result + pixels.contentHashCode()

		return result
	}

	companion object {
		/**
		 * Creates an image whose every pixel has the same packed ARGB value.
		 *
		 * @param Int width The image width in pixels.
		 * @param Int height The image height in pixels.
		 * @param Int argb The packed ARGB pixel value.
		 * @return RasterImage The filled image.
		 */
		fun filled(width: Int, height: Int, argb: Int): RasterImage {
			val pixels = IntArray(width * height)

			pixels.fill(argb)

			return RasterImage(width, height, pixels)
		}
	}
}