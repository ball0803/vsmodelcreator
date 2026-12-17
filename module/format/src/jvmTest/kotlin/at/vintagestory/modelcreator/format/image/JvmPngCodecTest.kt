package at.vintagestory.modelcreator.format.image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JvmPngCodecTest {
	/**
	 * Round-trips a tiny packed ARGB image through the JVM PNG codec.
	 */
	@Test
	fun aTinyArgbImageRoundTripsThroughTheJvmPngCodec() {
		val codec = JvmPngCodec()
		val image =
			RasterImage(
				width = 2,
				height = 2,
				pixels =
					intArrayOf(
						0xFFFF0000.toInt(),
						0xFF00FF00.toInt(),
						0xFF0000FF.toInt(),
						0xFF123456.toInt(),
					),
			)
		val encoded = codec.encode(image)
		val decoded = codec.decode(encoded)

		assertTrue(encoded.size > 8)
		assertEquals(image, decoded)
		assertEquals(0xFF123456.toInt(), decoded.pixelAt(1, 1))
	}

	/**
	 * Round-trips the UV map exporter's PNG bytes through the JVM PNG codec.
	 */
	@Test
	fun aUvMapPngRoundTripsThroughTheJvmPngCodec() {
		val codec = JvmPngCodec()
		val exporter = UvMapExporter(codec)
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
									UvMapFace(side = UvMapSide.EAST, endU = 2.0, endV = 2.0),
								),
						),
					),
			)
		val encoded = exporter.encode(layout)
		val decoded = codec.decode(encoded)

		assertEquals(exporter.render(layout), decoded)
		assertEquals(((76 shl 24) or (255 shl 16) or (179 shl 8) or 179), decoded.pixelAt(0, 0))
	}
}