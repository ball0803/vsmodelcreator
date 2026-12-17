package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.ui.graphics.Color
import at.vintagestory.modelcreator.render.RgbaColor
import at.vintagestory.modelcreator.ui.theme.editorDarkColors
import at.vintagestory.modelcreator.ui.theme.editorLightColors
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ViewportPaletteMappingTest {
	/**
	 * The renderer palette takes the canvas, grid, and drop tokens from the active editor theme.
	 */
	@Test
	fun paletteMappingUsesTheEditorThemeTokens() {
		val overlayColors = defaultViewportOverlayColors()
		val darkPalette = viewportPaletteFrom(editorDarkColors, overlayColors)
		val lightPalette = viewportPaletteFrom(editorLightColors, overlayColors)

		assertEquals(editorDarkColors.viewportGridBackground.toRgbaColor(), darkPalette.gridBackground)
		assertEquals(editorDarkColors.viewportGridLineMajor.toRgbaColor(), darkPalette.gridLineMajor)
		assertEquals(editorDarkColors.viewportGridLineMinor.toRgbaColor(), darkPalette.gridLineMinor)
		assertEquals(editorDarkColors.guideLine.toRgbaColor(), darkPalette.guideLine)
		assertEquals(editorDarkColors.dropZoneFill.toRgbaColor(), darkPalette.dropZoneFill)
		assertEquals(editorDarkColors.dropZoneEmphasis.toRgbaColor(), darkPalette.dropZoneEmphasis)
		assertEquals(editorDarkColors.viewportBadgeText.toRgbaColor(), darkPalette.dropZoneText)
		assertEquals(editorDarkColors.viewportMarquee.toRgbaColor(), darkPalette.selectionMarquee)
		assertEquals(editorDarkColors.viewportMarqueeContrast.toRgbaColor(), darkPalette.selectionContrast)
		assertEquals(editorLightColors.viewportGridBackground.toRgbaColor(), lightPalette.gridBackground)
		assertEquals(editorLightColors.viewportGridLineMajor.toRgbaColor(), lightPalette.gridLineMajor)
	}

	/**
	 * Selection and hover colors come from the overlay palette while the gizmo axes keep their channel dominance.
	 */
	@Test
	fun paletteMappingUsesTheOverlayPaletteForSelectionAndHover() {
		val overlayColors = defaultViewportOverlayColors()
		val palette = viewportPaletteFrom(editorDarkColors, overlayColors)

		assertEquals(overlayColors.selectionHighlight.toRgbaColor(), palette.selectionOutline)
		assertEquals(overlayColors.vertexSelected.toRgbaColor(), palette.hoveredElement)
		assertEquals(overlayColors.faceSelected.toRgbaColor(), palette.hoveredFace)
		assertEquals(overlayColors.vertexActive.toRgbaColor(), palette.hoveredVertex)
		assertTrue(palette.axisX.r > palette.axisX.g && palette.axisX.r > palette.axisX.b)
		assertTrue(palette.axisY.g > palette.axisY.r && palette.axisY.g > palette.axisY.b)
		assertTrue(palette.axisZ.b > palette.axisZ.r && palette.axisZ.b > palette.axisZ.g)
	}

	/**
	 * The mapped dark and light palettes derive distinct, visible grid tiers and switch with the theme.
	 */
	@Test
	fun paletteMappingDerivesVisibleDistinctGridTiersForBothThemes() {
		val overlayColors = defaultViewportOverlayColors()
		val darkPalette = viewportPaletteFrom(editorDarkColors, overlayColors)
		val lightPalette = viewportPaletteFrom(editorLightColors, overlayColors)

		for (palette in listOf(darkPalette, lightPalette)) {
			val tiers = listOf(palette.gridBlockLine, palette.gridCenterLine, palette.gridSubdivisionLine)

			assertEquals(3, tiers.toSet().size)
			assertTrue(contrastRatio(palette.gridBlockLine, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.gridCenterLine, palette.gridBackground) >= 2.5)
			assertTrue(contrastRatio(palette.gridSubdivisionLine, palette.gridBackground) >= 1.8)
			assertTrue(contrastRatio(palette.axisX, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.axisY, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.axisZ, palette.gridBackground) >= 3.0)
		}

		assertNotEquals(darkPalette.gridBlockLine, lightPalette.gridBlockLine)
		assertNotEquals(darkPalette.gridCenterLine, lightPalette.gridCenterLine)
		assertNotEquals(darkPalette.gridSubdivisionLine, lightPalette.gridSubdivisionLine)
		assertNotEquals(darkPalette.axisX, lightPalette.axisX)
		assertNotEquals(darkPalette.axisY, lightPalette.axisY)
		assertNotEquals(darkPalette.axisZ, lightPalette.axisZ)
	}

	/**
	 * Changes to the active theme grid tokens flow into the mapped renderer grid tiers.
	 */
	@Test
	fun paletteMappingTracksThemeTokenOverrides() {
		val overlayColors = defaultViewportOverlayColors()
		val basePalette = viewportPaletteFrom(editorDarkColors, overlayColors)
		val tunedPalette =
			viewportPaletteFrom(
				editorDarkColors.copy(
					viewportGridLineMajor = Color(0xFF808080),
					viewportGridLineMinor = Color(0xFF707070),
				),
				overlayColors,
			)

		assertNotEquals(basePalette.gridBlockLine, tunedPalette.gridBlockLine)
		assertNotEquals(basePalette.gridSubdivisionLine, tunedPalette.gridSubdivisionLine)
	}

	/**
	 * Computes the WCAG contrast ratio between two opaque colors.
	 *
	 * @param RgbaColor first The first color.
	 * @param RgbaColor second The second color.
	 * @return Double The contrast ratio from one upward.
	 */
	private fun contrastRatio(first: RgbaColor, second: RgbaColor): Double {
		val firstLuminance = relativeLuminance(first)
		val secondLuminance = relativeLuminance(second)
		val lighterLuminance = maxOf(firstLuminance, secondLuminance)
		val darkerLuminance = minOf(firstLuminance, secondLuminance)

		return (lighterLuminance + 0.05) / (darkerLuminance + 0.05)
	}

	/**
	 * Computes relative luminance using the sRGB channel transfer function.
	 *
	 * @param RgbaColor color The color to measure.
	 * @return Double The relative luminance from zero to one.
	 */
	private fun relativeLuminance(color: RgbaColor): Double =
		0.2126 * linearChannel(color.r.toDouble()) +
			0.7152 * linearChannel(color.g.toDouble()) +
			0.0722 * linearChannel(color.b.toDouble())

	/**
	 * Converts one encoded sRGB channel into linear light.
	 *
	 * @param Double channel The channel value from zero to one.
	 * @return Double The linear channel value.
	 */
	private fun linearChannel(channel: Double): Double = if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}