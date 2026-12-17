package at.vintagestory.modelcreator.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ViewportFurnitureTest {
	/**
	 * The display options default to Java transparent rendering and no treadmill.
	 */
	@Test
	fun viewportDisplayOptionsDefaultToTransparencyOnAndTreadmillOff() {
		val options = ViewportDisplayOptions()

		assertTrue(options.textureTransparency)
		assertFalse(options.showTreadmill)
		assertEquals(0.0, options.treadmillAccumulator, 1e-12)
		assertFalse(options.copy(textureTransparency = false).textureTransparency)
	}

	/**
	 * One Java treadmill frame adds speed over sixty and wraps once above one.
	 */
	@Test
	fun treadmillFrameAdvanceAddsSpeedOverSixtyAndWrapsAtOne() {
		assertEquals(1.0 / 60.0, ViewportFurniture.advanceTreadmill(0.0, 1.0), 1e-12)
		assertEquals(0.99 + 1.0 / 60.0 - 1.0, ViewportFurniture.advanceTreadmill(0.99, 1.0), 1e-12)
	}

	/**
	 * Time-based treadmill advance uses elapsed seconds times speed and wraps modulo one.
	 */
	@Test
	fun treadmillTimeAdvanceUsesElapsedSecondsAndWrapsModuloOne() {
		assertEquals(0.25, ViewportFurniture.advanceTreadmillByTime(0.0, 2.0, 0.125), 1e-12)
		assertEquals(0.1, ViewportFurniture.advanceTreadmillByTime(0.9, 1.0, 0.2), 1e-12)
		assertEquals(0.75, ViewportFurniture.advanceTreadmillByTime(0.0, 0.5, 1.5), 1e-12)
	}

	/**
	 * The perspective grid delegates to the multi-tier grid builder with palette colors and world axes.
	 */
	@Test
	fun perspectiveGridUsesThePaletteColorsAndWorldAxisLines() {
		val palette =
			ViewportPalette.light.copy(
				gridBlockLine = RgbaColor(0f, 0f, 1f, 1f),
				gridCenterLine = RgbaColor(0.8f, 0.55f, 0.2f, 1f),
				gridSubdivisionLine = RgbaColor(1f, 0f, 0f, 1f),
				gridLineMinor = RgbaColor(1f, 0f, 0f, 1f),
				gridLineOutline = RgbaColor(0f, 1f, 0f, 1f),
				gridLineMajor = RgbaColor(0f, 0f, 1f, 1f),
				guideLine = RgbaColor(1f, 1f, 1f, 1f),
				axisX = RgbaColor(1f, 0.5f, 0f, 1f),
				axisY = RgbaColor(0.5f, 1f, 0f, 1f),
				axisZ = RgbaColor(0f, 0.5f, 1f, 1f),
			)
		val lines = ViewportFurniture.perspectiveGrid(palette)
		val centerColor = ViewportGrid.centerLineColor(palette)

		assertEquals(1029, lines.size)
		assertEquals(ViewportGrid.lines(palette), lines)
		assertEquals(palette.gridCenterLine, centerColor)
		assertEquals(
			ColoredLine(Vec3(-256.0, 0.0, -256.0), Vec3(-256.0, 0.0, 256.0), palette.gridBlockLine, 4f),
			lines.first(),
		)
		assertEquals(palette.gridBlockLine, lines[65].color)
		assertEquals(
			ColoredLine(Vec3(-248.0, 0.0, -256.0), Vec3(-248.0, 0.0, 256.0), centerColor, 3f),
			lines[66],
		)
		assertEquals(
			ColoredLine(Vec3(-255.0, 0.0, -256.0), Vec3(-255.0, 0.0, 256.0), palette.gridSubdivisionLine, 1f),
			lines[130],
		)
		assertEquals(
			ColoredLine(Vec3(-256.0, 0.0, 0.0), Vec3(256.0, 0.0, 0.0), palette.axisX, 4f),
			lines[1026],
		)
		assertEquals(
			ColoredLine(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 16.0, 0.0), palette.axisY, 4f),
			lines[1027],
		)
		assertEquals(
			ColoredLine(Vec3(0.0, 0.0, -256.0), Vec3(0.0, 0.0, 256.0), palette.axisZ, 4f),
			lines[1028],
		)

		val lightLines = ViewportFurniture.perspectiveGrid(ViewportPalette.light)
		val darkLines = ViewportFurniture.perspectiveGrid(ViewportPalette.dark)

		assertEquals(lightLines.size, darkLines.size)

		for (lineIndex in lightLines.indices) {
			assertEquals(lightLines[lineIndex].start, darkLines[lineIndex].start)
			assertEquals(lightLines[lineIndex].end, darkLines[lineIndex].end)
			assertEquals(lightLines[lineIndex].width, darkLines[lineIndex].width)
		}
	}

	/**
	 * The perspective grid overrides tune the extent and subdivisions while keeping the default call.
	 */
	@Test
	fun perspectiveGridAcceptsTunedExtentAndSubdivisions() {
		val palette = ViewportPalette.dark
		val lines = ViewportFurniture.perspectiveGrid(palette, extentBlocks = 1, subdivisionsPerBlock = 4)

		assertEquals(ViewportGrid.lines(palette, extentBlocks = 1, subdivisionsPerBlock = 4), lines)
		assertEquals(21, lines.size)
		assertEquals(
			ColoredLine(Vec3(-16.0, 0.0, -16.0), Vec3(-16.0, 0.0, 16.0), palette.gridBlockLine, 4f),
			lines.first(),
		)
	}

	/**
	 * The treadmill grid takes every line color from the palette while keeping the Java geometry.
	 */
	@Test
	fun treadmillGridUsesThePaletteColorsAndKeepsTheJavaGeometry() {
		val palette =
			ViewportPalette.dark.copy(
				gridLineMinor = RgbaColor(1f, 0f, 0f, 1f),
				gridLineOutline = RgbaColor(0f, 1f, 0f, 1f),
				gridLineMajor = RgbaColor(0f, 0f, 1f, 1f),
			)
		val lines = ViewportFurniture.treadmillGrid(0.25, palette)

		assertEquals(10982, lines.size)
		assertEquals(palette.gridLineMinor, lines[0].color)
		assertEquals(palette.gridLineOutline, lines[32].color)
		assertEquals(palette.gridLineMajor, lines[36].color)
		assertEquals(Vec3(-136.0 + 0.25 * 16.0 + 1.0, 0.0, -136.0), lines[0].start)
		assertEquals(Vec3(-136.0 + 0.25 * 16.0 + 1.0, 0.0, -120.0), lines[0].end)
	}

	/**
	 * The compass takes its line and arrow colors from the palette and keeps the Java geometry.
	 */
	@Test
	fun compassUsesThePaletteColorsAndKeepsTheJavaGeometry() {
		val palette =
			ViewportPalette.dark.copy(
				compassLine = RgbaColor(1f, 0f, 0f, 1f),
				compassArrow = RgbaColor(0f, 1f, 0f, 1f),
			)
		val lines = ViewportFurniture.compassLines(palette)
		val triangles = ViewportFurniture.compassTriangles(palette)

		assertEquals(2, lines.size)
		assertTrue(lines.all { line -> line.color == palette.compassLine })
		assertEquals(ColoredLine(Vec3(0.0, -50.0, 0.0), Vec3(0.0, 50.0, 0.0), palette.compassLine, 2f), lines.first())
		assertEquals(4, triangles.size)
		assertTrue(triangles.all { triangle -> triangle.color == palette.compassArrow })
		assertEquals(Vec3(-5.0, -40.0, 0.0), triangles.first().first)
		assertEquals(Vec3(0.0, -53.0, 0.0), triangles.first().second)
		assertEquals(Vec3(5.0, -40.0, 0.0), triangles.first().third)
		assertEquals(listOf("N", "S", "W", "E"), ViewportFurniture.compassLabels.map { label -> label.label })
	}

	/**
	 * The drop bands preserve the three-band geometry and emphasize the single hovered band in palette colors.
	 */
	@Test
	fun dropTargetBandsUsePaletteFillAndEmphasisAndKeepThreeBands() {
		val palette =
			ViewportPalette.dark.copy(
				dropZoneFill = RgbaColor(0.1f, 0.2f, 0.3f, 0.4f),
				dropZoneEmphasis = RgbaColor(0.5f, 0.6f, 0.7f, 0.8f),
			)

		assertTrue(ViewportFurniture.dropTargetBands(300, 300, null, palette).isEmpty())

		val bands = ViewportFurniture.dropTargetBands(300, 300, ScreenPoint(50, 200), palette)

		assertEquals(3, bands.size)

		for (bandIndex in 0 until 3) {
			assertEquals(bandIndex, bands[bandIndex].index)
			assertEquals((bandIndex * 100).toDouble(), bands[bandIndex].top)
			assertEquals(((bandIndex + 1) * 100).toDouble(), bands[bandIndex].bottom)
		}

		assertFalse(bands[0].emphasized)
		assertTrue(bands[1].emphasized)
		assertFalse(bands[2].emphasized)
		assertEquals(palette.dropZoneFill, bands[0].color)
		assertEquals(palette.dropZoneEmphasis, bands[1].color)
		assertEquals(palette.dropZoneFill, bands[2].color)

		val outside = ViewportFurniture.dropTargetBands(300, 300, ScreenPoint(400, 200), palette)

		assertTrue(outside.none { band -> band.emphasized })
	}
}