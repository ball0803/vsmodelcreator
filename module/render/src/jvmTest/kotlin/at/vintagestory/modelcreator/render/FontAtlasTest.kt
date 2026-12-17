package at.vintagestory.modelcreator.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FontAtlasTest {
	/**
	 * Pins the bundled Bebas Neue font on the render classpath and its four Java sizes with rasterized glyphs.
	 */
	@Test
	fun theBundledFontLoadsFromTheRenderClasspathForAllFourSizes() {
		assertTrue(FontAtlasLoader::class.java.getResource("/bebas_neue.otf") != null)
		assertEquals(listOf(12f, 20f, 50f, 75f), FontSize.entries.map { size -> size.pixelSize })

		for (size in FontSize.entries) {
			val atlas = FontAtlasLoader.load(size)
			assertEquals(size, atlas.size)
			assertTrue(atlas.texture.width > 0 && atlas.texture.height > 0)
			assertTrue(atlas.glyphs.values.any { glyph -> glyph.width > 0 && glyph.height > 0 })
		}
	}
}