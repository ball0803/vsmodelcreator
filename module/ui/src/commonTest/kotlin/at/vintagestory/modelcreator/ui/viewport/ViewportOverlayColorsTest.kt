package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ViewportOverlayColorsTest {
	/**
	 * The parser accepts six- and eight-digit hex colors with optional hash and surrounding whitespace.
	 */
	@Test
	fun parseHexColorAcceptsSixAndEightDigitHexColors() {
		val opaqueRed = assertNotNull(parseHexColor("FF0000"))
		val translucentGreen = assertNotNull(parseHexColor(" #8000FF00 "))

		assertEquals(1f, opaqueRed.red, 1e-5f)
		assertEquals(0f, opaqueRed.green, 1e-5f)
		assertEquals(0f, opaqueRed.blue, 1e-5f)
		assertEquals(1f, opaqueRed.alpha, 1e-5f)
		assertEquals(0x80 / 255f, translucentGreen.alpha, 1e-5f)
		assertEquals(0f, translucentGreen.red, 1e-5f)
		assertEquals(1f, translucentGreen.green, 1e-5f)
		assertEquals(0f, translucentGreen.blue, 1e-5f)
	}

	/**
	 * The parser rejects malformed colors instead of rendering garbage.
	 */
	@Test
	fun parseHexColorRejectsMalformedText() {
		assertNull(parseHexColor(""))
		assertNull(parseHexColor("#12345"))
		assertNull(parseHexColor("#GGGGGG"))
		assertNull(parseHexColor("not-a-color"))
	}

	/**
	 * The default overlay palette matches the umamo and Java bundled defaults.
	 */
	@Test
	fun defaultOverlayPaletteMatchesBundledDefaults() {
		val colors = defaultViewportOverlayColors()

		assertEquals(parseHexColor(ViewportColorSettings.VERTEX_IDLE_DEFAULT), colors.vertexIdle)
		assertEquals(parseHexColor(ViewportColorSettings.VERTEX_SELECTED_DEFAULT), colors.vertexSelected)
		assertEquals(parseHexColor(ViewportColorSettings.VERTEX_ACTIVE_DEFAULT), colors.vertexActive)
		assertEquals(parseHexColor(ViewportColorSettings.EDGE_IDLE_DEFAULT), colors.edgeIdle)
		assertEquals(parseHexColor(ViewportColorSettings.FACE_SELECTED_DEFAULT), colors.faceSelected)
		assertEquals(parseHexColor(ViewportColorSettings.WARNING_COLOR_DEFAULT), colors.warning)
		assertEquals(parseHexColor(ViewportColorSettings.PINNED_PLACEMENT_COLOR_DEFAULT), colors.pinnedPlacement)
		assertEquals(parseHexColor(ViewportColorSettings.SELECTION_HIGHLIGHT_DEFAULT), colors.selectionHighlight)
		assertEquals(parseHexColor(ViewportColorSettings.ACTIVE_SELECTION_HIGHLIGHT_DEFAULT), colors.activeSelectionHighlight)
	}

	/**
	 * Settings overrides replace matching keys and malformed values fall back to the bundled default.
	 */
	@Test
	fun overlayPaletteReadsSettingsAndFallsBackOnMalformedValues() {
		val overrides =
			mapOf(
				ViewportColorSettings.VERTEX_IDLE_KEY to "#FF112233",
				ViewportColorSettings.WARNING_COLOR_KEY to "broken",
			)
		val colors = viewportOverlayColorsFromSettings { key -> overrides[key] }

		assertEquals(parseHexColor("#FF112233"), colors.vertexIdle)
		assertEquals(parseHexColor(ViewportColorSettings.WARNING_COLOR_DEFAULT), colors.warning)
		assertEquals(parseHexColor(ViewportColorSettings.SELECTION_HIGHLIGHT_DEFAULT), colors.selectionHighlight)
	}

	/**
	 * The selection highlight parser reads both digit counts, ignores alpha, and falls back on bad input.
	 */
	@Test
	fun parseSelectionHighlightColorReadsRgbAndFallsBack() {
		val defaultRgb = parseSelectionHighlightColor(null)
		val shortRgb = parseSelectionHighlightColor("#00FF00")
		val alphaRgb = parseSelectionHighlightColor("#80123456")
		val fallbackRgb = parseSelectionHighlightColor("not-a-color")

		assertEquals(0x33 / 255f, defaultRgb.first, 1e-5f)
		assertEquals(0x8C / 255f, defaultRgb.second, 1e-5f)
		assertEquals(1f, defaultRgb.third, 1e-5f)
		assertEquals(0f, shortRgb.first, 1e-5f)
		assertEquals(1f, shortRgb.second, 1e-5f)
		assertEquals(0f, shortRgb.third, 1e-5f)
		assertEquals(0x12 / 255f, alphaRgb.first, 1e-5f)
		assertEquals(0x34 / 255f, alphaRgb.second, 1e-5f)
		assertEquals(0x56 / 255f, alphaRgb.third, 1e-5f)
		assertEquals(defaultRgb, fallbackRgb)
	}

	/**
	 * The color fallback helper returns the default whenever the configured text cannot parse.
	 */
	@Test
	fun parseHexColorOrDefaultFallsBackOnMalformedText() {
		assertEquals(parseHexColor("#FF338CFF"), parseHexColorOrDefault("#FF338CFF", "#FFFF0000"))
		assertEquals(parseHexColor("#FFFF0000"), parseHexColorOrDefault("broken", "#FFFF0000"))
		assertEquals(parseHexColor("#FFFF0000"), parseHexColorOrDefault(null, "#FFFF0000"))
		assertEquals(Color.Transparent, parseHexColorOrDefault(null, "broken"))
	}
}