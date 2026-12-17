package at.vintagestory.modelcreator.storage.screenshot

/**
 * Raw RGBA pixels read back from the viewport framebuffer.
 *
 * Rows are stored bottom to top, matching an OpenGL read-back, so the frame can be handed over
 * without an intermediate copy.  The encoders flip the rows when writing an image.
 *
 * @property Int width The frame width in pixels.
 * @property Int height The frame height in pixels.
 * @property ByteArray rgba The RGBA bytes in row-major bottom-to-top order.
 */
class PixelFrame(
	val width: Int,
	val height: Int,
	val rgba: ByteArray,
) {
	init {
		require(width > 0) { "A pixel frame width must be positive, was $width." }
		require(height > 0) { "A pixel frame height must be positive, was $height." }
		require(rgba.size == width * height * 4) {
			"Pixel data has ${rgba.size} bytes; expected ${width * height * 4} for ${width}x$height RGBA."
		}
	}
}