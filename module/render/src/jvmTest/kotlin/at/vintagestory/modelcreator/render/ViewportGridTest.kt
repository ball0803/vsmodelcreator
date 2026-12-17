package at.vintagestory.modelcreator.render

import kotlin.math.abs
import kotlin.math.round
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ViewportGridTest {
	/**
	 * The default grid covers sixteen blocks in every direction with block boundaries every sixteen units.
	 */
	@Test
	fun blockBoundaryLinesSitAtBlockMultiplesAcrossTheFullExtent() {
		val palette = testPalette()
		val lines = ViewportGrid.blockBoundaryLines(palette)
		val positions = groundPositionsOf(lines)

		assertEquals(66, lines.size)
		assertEquals(33, positions.size)
		assertEquals((-16..16).map { blockIndex -> (blockIndex * 16).toDouble() }.toSet(), positions)
		assertTrue(lines.all { line -> line.color == palette.gridBlockLine && line.width == 4f })
		assertTrue(lines.all { line -> line.start.y == 0.0 && line.end.y == 0.0 })
		assertEquals(
			ColoredLine(Vec3(-256.0, 0.0, -256.0), Vec3(-256.0, 0.0, 256.0), palette.gridBlockLine, 4f),
			lines.first(),
		)
		assertEquals(
			ColoredLine(Vec3(-256.0, 0.0, 256.0), Vec3(256.0, 0.0, 256.0), palette.gridBlockLine, 4f),
			lines.last(),
		)
	}

	/**
	 * The center lines sit halfway between block boundaries and use the dedicated accent color.
	 */
	@Test
	fun blockCenterLinesSitHalfwayBetweenBoundariesWithTheAccentColor() {
		val palette = testPalette()
		val centerColor = ViewportGrid.centerLineColor(palette)
		val lines = ViewportGrid.blockCenterLines(palette)
		val positions = groundPositionsOf(lines)

		assertEquals(RgbaColor(0.8f, 0.55f, 0.2f, 1f), centerColor)
		assertEquals(palette.gridCenterLine, centerColor)
		assertEquals(64, lines.size)
		assertEquals(32, positions.size)
		assertEquals((-16 until 16).map { blockIndex -> blockIndex * 16.0 + 8.0 }.toSet(), positions)
		assertTrue(lines.all { line -> line.color == centerColor && line.width == 3f })
		assertTrue(positions.none { position -> position % 16.0 == 0.0 })
	}

	/**
	 * The default subdivision tier draws every unit line except block boundaries and block center lines.
	 */
	@Test
	fun defaultSubdivisionLinesSitAtEveryUnitExceptHigherTiers() {
		val palette = testPalette()
		val lines = ViewportGrid.subdivisionLines(palette)
		val positions = groundPositionsOf(lines)

		assertEquals(896, lines.size)
		assertEquals(448, positions.size)
		assertEquals(lines.size, lines.distinct().size)
		assertEquals(
			(-255..255).map { value -> value.toDouble() }.filter { value -> value % 8.0 != 0.0 }.toSet(),
			positions,
		)
		assertTrue(lines.all { line -> line.color == palette.gridSubdivisionLine && line.width == 1f })
		assertTrue(positions.none { position -> isCoincidentWithMultipleOfEight(position) })
	}

	/**
	 * Subdivision overrides work for every positive interval count and never duplicate a center line.
	 */
	@Test
	fun subdivisionLinesSupportParameterizedIntervalCounts() {
		val palette = testPalette()

		assertTrue(ViewportGrid.subdivisionLines(palette, extentBlocks = 1, subdivisionsPerBlock = 1).isEmpty())
		assertTrue(ViewportGrid.subdivisionLines(palette, extentBlocks = 1, subdivisionsPerBlock = 2).isEmpty())

		val quarterBlockLines = ViewportGrid.subdivisionLines(palette, extentBlocks = 1, subdivisionsPerBlock = 4)

		assertEquals(8, quarterBlockLines.size)
		assertEquals(setOf(-12.0, -4.0, 4.0, 12.0), groundPositionsOf(quarterBlockLines))

		val thirdBlockLines = ViewportGrid.subdivisionLines(palette, extentBlocks = 1, subdivisionsPerBlock = 3)

		assertEquals(8, thirdBlockLines.size)
		assertTrue(groundPositionsOf(thirdBlockLines).none { position -> isCoincidentWithMultipleOfEight(position) })

		val eighthBlockLines = ViewportGrid.subdivisionLines(palette, subdivisionsPerBlock = 8)

		assertEquals(384, eighthBlockLines.size)
		assertTrue(groundPositionsOf(eighthBlockLines).none { position -> isCoincidentWithMultipleOfEight(position) })
	}

	/**
	 * The combined grid includes all three tiers in order from strongest to weakest plus the world axes.
	 */
	@Test
	fun gridLinesCombineAllThreeTiersAndAxisLines() {
		val palette = testPalette()
		val gridLines = ViewportGrid.gridLines(palette)
		val axisLines = ViewportGrid.axisLines(palette)
		val combined = ViewportGrid.lines(palette)

		assertEquals(1026, gridLines.size)
		assertEquals(66, ViewportGrid.blockBoundaryLines(palette).size)
		assertEquals(64, ViewportGrid.blockCenterLines(palette).size)
		assertEquals(896, ViewportGrid.subdivisionLines(palette).size)
		assertEquals(3, axisLines.size)
		assertEquals(1029, combined.size)
		assertEquals(gridLines + axisLines, combined)
		assertTrue(combined.all { line -> (line.start.y == 0.0 && line.end.y == 0.0) || line.color == palette.axisY })
	}

	/**
	 * The world axis lines use the palette axis colors and the vertical Y axis defaults to one block.
	 */
	@Test
	fun axisLinesUseAxisColorsAndExtendThroughTheOrigin() {
		val palette = testPalette()
		val axisLines = ViewportGrid.axisLines(palette)

		assertEquals(3, axisLines.size)
		assertEquals(
			ColoredLine(Vec3(-256.0, 0.0, 0.0), Vec3(256.0, 0.0, 0.0), palette.axisX, 4f),
			axisLines[0],
		)
		assertEquals(
			ColoredLine(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 16.0, 0.0), palette.axisY, 4f),
			axisLines[1],
		)
		assertEquals(
			ColoredLine(Vec3(0.0, 0.0, -256.0), Vec3(0.0, 0.0, 256.0), palette.axisZ, 4f),
			axisLines[2],
		)

		val tallerAxisLines = ViewportGrid.axisLines(palette, extentBlocks = 1, verticalLength = 32.0)

		assertEquals(
			ColoredLine(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 32.0, 0.0), palette.axisY, 4f),
			tallerAxisLines[1],
		)
		assertEquals(
			ColoredLine(Vec3(-16.0, 0.0, 0.0), Vec3(16.0, 0.0, 0.0), palette.axisX, 4f),
			tallerAxisLines[0],
		)
		assertFalse(axisLines.isEmpty())
	}

	/**
	 * Builds a palette with exact binary colors for grid tier and axis assertions.
	 *
	 * @return ViewportPalette The test palette.
	 */
	private fun testPalette(): ViewportPalette =
		ViewportPalette.light.copy(
			gridBlockLine = RgbaColor(0.25f, 0.5f, 0.75f, 1f),
			gridCenterLine = RgbaColor(0.8f, 0.55f, 0.2f, 1f),
			gridSubdivisionLine = RgbaColor(0.5f, 0.5f, 0.5f, 1f),
			gridLineMajor = RgbaColor(0.25f, 0.5f, 0.75f, 1f),
			gridLineMinor = RgbaColor(0.5f, 0.5f, 0.5f, 1f),
			axisX = RgbaColor(1f, 0f, 0f, 1f),
			axisY = RgbaColor(0f, 1f, 0f, 1f),
			axisZ = RgbaColor(0f, 0f, 1f, 1f),
		)

	/**
	 * Extracts the fixed coordinate of each ground line, whichever axis it runs along.
	 *
	 * @param List<ColoredLine> lines The grid lines to inspect.
	 * @return Set<Double> The unique fixed X or Z coordinates.
	 */
	private fun groundPositionsOf(lines: List<ColoredLine>): Set<Double> =
		lines
			.map { line -> if (line.start.z == line.end.z) line.start.z else line.start.x }
			.toSet()

	/**
	 * Tells whether a coordinate lies on a block boundary or block center line for the default block size.
	 *
	 * @param Double position The coordinate to test.
	 * @return Boolean True when the coordinate is within tolerance of a multiple of eight.
	 */
	private fun isCoincidentWithMultipleOfEight(position: Double): Boolean =
		abs(position - round(position / 8.0) * 8.0) < 1e-9
}