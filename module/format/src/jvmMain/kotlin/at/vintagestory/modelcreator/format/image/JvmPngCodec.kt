package at.vintagestory.modelcreator.format.image

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.ImageIO

/**
 * The JVM PNG codec backed by javax.imageio.
 *
 * It reads and writes 32-bit ARGB rasters, converting between [RasterImage]'s packed integers and
 * BufferedImage's TYPE_INT_ARGB layout.
 */
class JvmPngCodec : PngCodec {
	override fun decode(bytes: ByteArray): RasterImage {
		val input = ByteArrayInputStream(bytes)
		val buffered =
			try {
				ImageIO.read(input)
			} catch (exception: IOException) {
				throw ImageCodecException("The PNG could not be read: ${exception.message}")
			} ?: throw ImageCodecException("The bytes are not a readable PNG image")

		val width = buffered.width
		val height = buffered.height
		val pixels = IntArray(width * height)

		buffered.getRGB(0, 0, width, height, pixels, 0, width)

		return RasterImage(width, height, pixels)
	}

	override fun encode(image: RasterImage): ByteArray {
		val buffered = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)

		buffered.setRGB(0, 0, image.width, image.height, image.pixels, 0, image.width)

		val output = ByteArrayOutputStream()
		val written =
			try {
				ImageIO.write(buffered, "png", output)
			} catch (exception: IOException) {
				throw ImageCodecException("The PNG could not be written: ${exception.message}")
			}

		if (!written) {
			throw ImageCodecException("No PNG writer is available")
		}

		return output.toByteArray()
	}
}