package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ViewportPaletteTest {
	/**
	 * The bundled light and dark palettes keep the Java-parity backgrounds and grid factors.
	 */
	@Test
	fun defaultPalettesKeepJavaParityBackgroundsAndGridFactors() {
		val light = ViewportPalette.light
		val dark = ViewportPalette.dark

		assertEquals(0.92f, light.gridBackground.r, 1e-6f)
		assertEquals(0.92f, light.gridBackground.g, 1e-6f)
		assertEquals(0.93f, light.gridBackground.b, 1e-6f)
		assertEquals(0.44f, light.gridLineMajor.r, 1e-6f)
		assertEquals(0.33f, light.gridLineOutline.r, 1e-6f)
		assertEquals(0.6875f, light.guideLine.r, 1e-6f)
		assertEquals(RgbaColor(0.37f, 0.4f, 0.44f, 1f), light.gridBlockLine)
		assertEquals(RgbaColor(0.6f, 0.47f, 0.15f, 1f), light.gridCenterLine)
		assertEquals(RgbaColor(0.59f, 0.6f, 0.62f, 1f), light.gridSubdivisionLine)
		assertEquals(0.22f, dark.gridBackground.r, 1e-6f)
		assertEquals(0.66f, dark.gridLineMajor.r, 1e-6f)
		assertEquals(0.77f, dark.gridLineOutline.r, 1e-6f)
		assertEquals(0.458333f, dark.guideLine.r, 1e-5f)
		assertEquals(RgbaColor(0.66f, 0.69f, 0.74f, 1f), dark.gridBlockLine)
		assertEquals(RgbaColor(0.855f, 0.675f, 0.25f, 1f), dark.gridCenterLine)
		assertEquals(RgbaColor(0.425f, 0.435f, 0.455f, 1f), dark.gridSubdivisionLine)
		assertEquals(RgbaColor(0f, 0f, 0f, 0.5f), light.selectionOutline)
		assertEquals(RgbaColor(1f, 1f, 0.5f, 1f), dark.selectionOutline)
		assertEquals(RgbaColor(0.2f, 0.2f, 0.2f, 0.8f), light.selectionMarquee)
		assertEquals(RgbaColor(1f, 1f, 1f, 0.8f), light.selectionContrast)
		assertEquals(RgbaColor(1f, 1f, 1f, 0.8f), dark.selectionMarquee)
		assertEquals(RgbaColor(0f, 0f, 0f, 0.8f), dark.selectionContrast)
	}

	/**
	 * The default dark and light grid tiers are distinct and stay legible against their canvases.
	 */
	@Test
	fun defaultGridTiersAreDistinctAndContrastAgainstTheCanvasForBothPalettes() {
		for (palette in listOf(ViewportPalette.light, ViewportPalette.dark)) {
			val tiers = listOf(palette.gridBlockLine, palette.gridCenterLine, palette.gridSubdivisionLine)

			assertEquals(3, tiers.toSet().size)
			assertTrue(contrastRatio(palette.gridBlockLine, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.gridCenterLine, palette.gridBackground) >= 2.5)
			assertTrue(contrastRatio(palette.gridSubdivisionLine, palette.gridBackground) >= 1.8)
			assertTrue(contrastRatio(palette.axisX, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.axisY, palette.gridBackground) >= 3.0)
			assertTrue(contrastRatio(palette.axisZ, palette.gridBackground) >= 3.0)
		}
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

	/**
	 * Selection extras, gizmos, and hovered vertex markers take their colors from the mesh palette.
	 */
	@Test
	fun selectionExtrasUseTheMeshPaletteColors() {
		val palette =
			ViewportPalette.light.copy(
				selectionOutline = RgbaColor(0.11f, 0.12f, 0.13f, 1f),
				originMarker = RgbaColor(0.21f, 0.22f, 0.23f, 1f),
				axisX = RgbaColor(0.31f, 0f, 0f, 1f),
				axisY = RgbaColor(0f, 0.32f, 0f, 1f),
				axisZ = RgbaColor(0f, 0f, 0.33f, 1f),
				hoveredVertex = RgbaColor(0.41f, 0.42f, 0.43f, 1f),
			)
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))
		val mesh =
			ModelMeshBuilder.build(
				listOf(element),
				ModelMeshBuildOptions(
					selectedElementId = element.name,
					showSelectionExtras = true,
					hoveredVertex = HoveredVertexSelection(element.name, BlockFacing.NORTH, 0),
					rootTransform = Mat4.translation(-8.0, 0.0, -8.0),
					palette = palette,
				),
			)
		val colors = mesh.lines.map { line -> line.color }.toSet()

		assertTrue(palette.selectionOutline in colors)
		assertTrue(palette.originMarker in colors)
		assertTrue(palette.axisX in colors)
		assertTrue(palette.axisY in colors)
		assertTrue(palette.axisZ in colors)
		assertTrue(palette.hoveredVertex in colors)
		assertTrue(mesh.lines.count { line -> line.color == palette.axisX } >= 3)
		assertTrue(mesh.lines.none { line -> line.color == ViewportPalette.light.axisX })
	}
}