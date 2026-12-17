package at.vintagestory.modelcreator.storage.screenshot

import okio.Buffer
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DecodedImageTest {
	/** Pins that the GIF encoder output is readable and flips bottom-up rows. */
	@Test
	fun aGifFrameDecodesToTheFlippedTopDownPixels() {
		val frame = testFrame()
		val buffer = Buffer()
		val writer = GifSequenceWriter(buffer, timeBetweenFramesMillis = 33, loopContinuously = true)
		writer.writeFrame(frame)
		writer.close()
		val gifBytes = buffer.readByteArray()
		val image = ImageIO.read(ByteArrayInputStream(gifBytes))

		assertNotNull(image)
		assertEquals(2, image.width)
		assertEquals(2, image.height)
		assertEquals(0x0000FF, image.getRGB(0, 0) and 0xFFFFFF)
		assertEquals(0xFFFFFF, image.getRGB(1, 0) and 0xFFFFFF)
		assertEquals(0xFF0000, image.getRGB(0, 1) and 0xFFFFFF)
		assertEquals(0x00FF00, image.getRGB(1, 1) and 0xFFFFFF)
	}

	/** Pins that the PNG encoder output is readable and flips bottom-up rows. */
	@Test
	fun aPngFrameDecodesToTheFlippedTopDownPixels() {
		val frame = testFrame()
		val pngBytes = PngEncoder.encode(frame)
		val image = ImageIO.read(ByteArrayInputStream(pngBytes))

		assertNotNull(image)
		assertEquals(2, image.width)
		assertEquals(2, image.height)
		assertEquals(0x0000FF, image.getRGB(0, 0) and 0xFFFFFF)
		assertEquals(0xFFFFFF, image.getRGB(1, 0) and 0xFFFFFF)
		assertEquals(0xFF0000, image.getRGB(0, 1) and 0xFFFFFF)
		assertEquals(0x00FF00, image.getRGB(1, 1) and 0xFFFFFF)
	}

	/** Builds a two-by-two frame with distinguishable bottom and top rows. */
	private fun testFrame(): PixelFrame =
		PixelFrame(
			width = 2,
			height = 2,
			rgba =
				byteArrayOf(
					255.toByte(),
					0,
					0,
					255.toByte(),
					0,
					255.toByte(),
					0,
					255.toByte(),
					0,
					0,
					255.toByte(),
					255.toByte(),
					255.toByte(),
					255.toByte(),
					255.toByte(),
					255.toByte(),
				),
		)
}