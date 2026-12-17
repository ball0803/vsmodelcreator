package at.vintagestory.modelcreator.storage.screenshot

import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GifSequenceWriterTest {
	/** Pins the GIF header, dimensions, loop extension, delay, and trailer for one frame. */
	@Test
	fun aOneFrameGifHasAHeaderLoopExtensionAndTrailer() {
		val frame = PixelFrame(2, 1, byteArrayOf(255.toByte(), 0, 0, 255.toByte(), 0, 0, 255.toByte(), 255.toByte()))
		val buffer = Buffer()
		val writer = GifSequenceWriter(buffer, timeBetweenFramesMillis = 33, loopContinuously = true)
		writer.writeFrame(frame)
		writer.close()
		val bytes = buffer.readByteArray()

		assertEquals("GIF89a", bytes.copyOfRange(0, 6).decodeToString())
		assertEquals(2, bytes[6].toInt() and 0xFF)
		assertEquals(0, bytes[7].toInt() and 0xFF)
		assertEquals(1, bytes[8].toInt() and 0xFF)
		assertEquals(0, bytes[9].toInt() and 0xFF)
		assertTrue(bytes.decodeToString().contains("NETSCAPE2.0"))
		assertEquals(0x3B, bytes.last().toInt() and 0xFF)
		assertEquals(0x21, bytes[800].toInt() and 0xFF)
		assertEquals(0xF9, bytes[801].toInt() and 0xFF)
		assertEquals(3, bytes[804].toInt() and 0xFF)
		assertEquals(0, bytes[805].toInt() and 0xFF)
	}

	/** Pins that a two-frame GIF appends a second image and still ends with the trailer. */
	@Test
	fun aTwoFrameGifWritesBothFramesAndEndsWithTheTrailer() {
		val firstFrame = PixelFrame(1, 1, byteArrayOf(255.toByte(), 0, 0, 255.toByte()))
		val secondFrame = PixelFrame(1, 1, byteArrayOf(0, 0, 255.toByte(), 255.toByte()))
		val singleFrameBuffer = Buffer()
		val singleFrameWriter = GifSequenceWriter(singleFrameBuffer, loopContinuously = false)
		singleFrameWriter.writeFrame(firstFrame)
		singleFrameWriter.close()
		val singleFrameBytes = singleFrameBuffer.readByteArray()
		val twoFrameBuffer = Buffer()
		val twoFrameWriter = GifSequenceWriter(twoFrameBuffer, loopContinuously = false)
		twoFrameWriter.writeFrame(firstFrame)
		twoFrameWriter.writeFrame(secondFrame)
		twoFrameWriter.close()
		val twoFrameBytes = twoFrameBuffer.readByteArray()

		assertTrue(twoFrameBytes.size > singleFrameBytes.size)
		assertEquals(0x3B, twoFrameBytes.last().toInt() and 0xFF)
	}
}