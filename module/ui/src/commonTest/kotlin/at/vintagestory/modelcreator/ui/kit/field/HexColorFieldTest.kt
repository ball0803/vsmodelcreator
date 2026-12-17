package at.vintagestory.modelcreator.ui.kit.field

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HexColorFieldTest {
	/** Parses six- and eight-digit hex colors and formats them back in canonical AARRGGBB form. */
	@Test
	fun parseAndFormatHexColorRoundTripsCanonicalValues() {
		assertEquals("#FF2962FF", formatHexColor(parseHexColor("2962FF")!!))
		assertEquals("#80FF0000", formatHexColor(parseHexColor(" #80ff0000 ")!!))
	}

	/** Rejects malformed hex text instead of rendering a fallback color. */
	@Test
	fun parseHexColorRejectsMalformedText() {
		assertNull(parseHexColor(""))
		assertNull(parseHexColor("#12"))
		assertNull(parseHexColor("GGGGGG"))
		assertNull(parseHexColor("#-123456"))
	}
}