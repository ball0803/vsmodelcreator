package at.vintagestory.modelcreator.format.image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UvMapExporterTest {
	/**
	 * Paints an enabled face rectangle in its side color with alpha 76.
	 */
	@Test
	fun aUvMapFacePaintsItsRectangleInTheSideColor() {
		val layout =
			UvMapLayout(
				textureWidth = 4,
				textureHeight = 4,
				textureScale = 1f,
				elements =
					listOf(
						UvMapElement(
							faces =
								listOf(
									UvMapFace(
										side = UvMapSide.NORTH,
										startU = 0.0,
										startV = 0.0,
										endU = 2.0,
										endV = 2.0,
									),
								),
						),
					),
			)
		val image = UvMapExporter(RecordingPngCodec()).render(layout)

		assertEquals(4, image.width)
		assertEquals(4, image.height)
		assertEquals(((76 shl 24) or (179 shl 16) or (193 shl 8) or 255), image.pixelAt(0, 0))
		assertEquals(((76 shl 24) or (179 shl 16) or (193 shl 8) or 255), image.pixelAt(1, 1))
		assertEquals(0, image.pixelAt(2, 2))
	}

	/**
	 * Clamps a face larger than the canvas to the canvas edges and multiplies brightness into the color.
	 */
	@Test
	fun anOversizedFaceClampsToTheCanvasAndAppliesBrightness() {
		val layout =
			UvMapLayout(
				textureWidth = 2,
				textureHeight = 2,
				textureScale = 1f,
				elements =
					listOf(
						UvMapElement(
							faces =
								listOf(
									UvMapFace(
										side = UvMapSide.UP,
										startU = -8.0,
										startV = -4.0,
										endU = 50.0,
										endV = 40.0,
										brightness = 0.5f,
									),
									UvMapFace(side = UvMapSide.DOWN, enabled = false),
								),
						),
					),
			)
		val image = UvMapExporter(RecordingPngCodec()).render(layout)
		val expected = ((76 shl 24) or (((187 / 2) shl 16)) or (((255 / 2) shl 8)) or (179 / 2))

		for (x in 0 until image.width) {
			for (y in 0 until image.height) {
				assertEquals(expected, image.pixelAt(x, y))
			}
		}
	}

	/**
	 * Encodes the rendered layout through the injected PNG codec.
	 */
	@Test
	fun aUvMapExportEncodesThroughTheInjectedPngCodec() {
		val codec = RecordingPngCodec()
		val exporter = UvMapExporter(codec)
		val layout =
			UvMapLayout(
				textureWidth = 2,
				textureHeight = 2,
				textureScale = 1f,
				elements =
					listOf(
						UvMapElement(
							faces =
								listOf(
									UvMapFace(side = UvMapSide.SOUTH, endU = 1.0, endV = 1.0),
								),
						),
					),
			)
		val bytes = exporter.encode(layout)

		assertTrue(bytes.contentEquals(byteArrayOf(1, 2, 3)))
		assertNotNull(codec.lastEncoded)
		assertEquals(2, codec.lastEncoded?.width)
		assertEquals(((76 shl 24) or (179 shl 16) or (193 shl 8) or 255), codec.lastEncoded?.pixelAt(0, 0))
	}

	private class RecordingPngCodec : PngCodec {
		var lastEncoded: RasterImage? = null

		override fun decode(bytes: ByteArray): RasterImage = RasterImage(1, 1, IntArray(1))

		override fun encode(image: RasterImage): ByteArray {
			lastEncoded = image

			return byteArrayOf(1, 2, 3)
		}
	}
}