package at.vintagestory.modelcreator.storage.screenshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PngEncoderTest {
	/** Pins the PNG signature, IHDR dimensions, and IEND trailer. */
	@Test
	fun aPngImageHasASignatureDimensionsAndEndChunk() {
		val frame =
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
		val bytes = PngEncoder.encode(frame)

		assertEquals(
			listOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
			bytes.copyOfRange(0, 8).map { byteValue -> byteValue.toInt() and 0xFF },
		)
		assertTrue(bytes.decodeToString().contains("IHDR"))
		assertTrue(bytes.decodeToString().contains("IDAT"))
		assertTrue(bytes.decodeToString().contains("IEND"))
		assertEquals(listOf(0, 0, 0, 13), bytes.copyOfRange(8, 12).map { byteValue -> byteValue.toInt() and 0xFF })
		assertEquals(listOf(0, 0, 0, 2), bytes.copyOfRange(16, 20).map { byteValue -> byteValue.toInt() and 0xFF })
		assertEquals(listOf(0, 0, 0, 2), bytes.copyOfRange(20, 24).map { byteValue -> byteValue.toInt() and 0xFF })
	}
}