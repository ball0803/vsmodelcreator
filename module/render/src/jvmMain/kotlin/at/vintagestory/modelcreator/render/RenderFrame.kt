package at.vintagestory.modelcreator.render

/**
 * One completed viewport frame as tightly packed top-left-origin RGBA bytes.
 *
 * The device flips OpenGL's bottom-left read-back so row zero is the top row, ready for a consumer to
 * copy straight into a Compose image bitmap without an extra flip.
 *
 * @property Int width The frame width in pixels.
 * @property Int height The frame height in pixels.
 * @property ByteArray rgba The tightly packed RGBA pixels, four bytes per pixel.
 */
class RenderFrame(val width: Int, val height: Int, val rgba: ByteArray) {
	init {
		require(width > 0) { "Frame width must be positive" }
		require(height > 0) { "Frame height must be positive" }
		require(rgba.size == width * height * 4) { "RGBA byte count does not match frame dimensions" }
	}

	/**
	 * Reads one pixel as a color.
	 *
	 * @param Int x The pixel X coordinate from the left.
	 * @param Int y The pixel Y coordinate from the top.
	 * @return RgbaColor The pixel color.
	 */
	fun pixelAt(x: Int, y: Int): RgbaColor {
		val offset = (y * width + x) * 4
		val red = rgba[offset].toInt() and 0xFF
		val green = rgba[offset + 1].toInt() and 0xFF
		val blue = rgba[offset + 2].toInt() and 0xFF
		val alpha = rgba[offset + 3].toInt() and 0xFF

		return RgbaColor(red / 255f, green / 255f, blue / 255f, alpha / 255f)
	}
}