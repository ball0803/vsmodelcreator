package at.vintagestory.modelcreator.render

import kotlin.math.abs

/**
 * Builds the multi-block ground grid and world axis lines for the viewport.
 *
 * The grid uses the model unit convention where one block spans sixteen model units.  It has three
 * color-accented tiers on the XZ plane at y zero: bright block boundaries at multiples of sixteen,
 * warm accent block centers at eight plus multiples of sixteen, and visible subdivision lines inside
 * each block.  The world axis lines replace the central block boundary lines in the palette axis
 * colors and remain the widest, strongest lines.
 */
object ViewportGrid {
	/** The number of model units in one block. */
	const val MODEL_UNITS_PER_BLOCK: Int = 16

	/** The number of blocks the grid extends from the origin on each side of each horizontal axis. */
	const val GRID_EXTENT_BLOCKS: Int = 16

	/** The default number of subdivision intervals inside one block. */
	const val DEFAULT_SUBDIVISIONS_PER_BLOCK: Int = 16

	/** The line width of the block boundary grid lines. */
	const val BLOCK_BOUNDARY_LINE_WIDTH: Float = 4f

	/** The line width of the block center grid lines. */
	const val BLOCK_CENTER_LINE_WIDTH: Float = 3f

	/** The line width of the subdivision grid lines. */
	const val SUBDIVISION_LINE_WIDTH: Float = 1f

	/** The line width of the world axis indicator lines. */
	const val WORLD_AXIS_LINE_WIDTH: Float = 4f

	/** The tolerance used to detect a subdivision line that coincides with a block center line. */
	private const val COINCIDENCE_EPSILON: Double = 1e-9

	/**
	 * Returns the dedicated accent color for the block center grid tier.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @return RgbaColor The center line accent color.
	 */
	fun centerLineColor(palette: ViewportPalette): RgbaColor = palette.gridCenterLine

	/**
	 * Builds the block boundary lines at integer block multiples across the ground plane.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The block boundary lines.
	 */
	fun blockBoundaryLines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> {
		require(extentBlocks >= 1) { "The grid extent must cover at least one block per side" }
		require(unitsPerBlock >= 1) { "A block must span at least one model unit" }

		val lines = mutableListOf<ColoredLine>()
		val extentUnits = (extentBlocks * unitsPerBlock).toDouble()

		for (boundaryIndex in -extentBlocks..extentBlocks) {
			val position = (boundaryIndex * unitsPerBlock).toDouble()
			appendAxisAlignedLines(
				lines = lines,
				position = position,
				extentUnits = extentUnits,
				color = palette.gridBlockLine,
				width = BLOCK_BOUNDARY_LINE_WIDTH,
			)
		}

		return lines
	}

	/**
	 * Builds the block center lines that run through the middle of every block.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The block center lines.
	 */
	fun blockCenterLines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> {
		require(extentBlocks >= 1) { "The grid extent must cover at least one block per side" }
		require(unitsPerBlock >= 1) { "A block must span at least one model unit" }

		val lines = mutableListOf<ColoredLine>()
		val extentUnits = (extentBlocks * unitsPerBlock).toDouble()
		val centerColor = centerLineColor(palette)
		val blockHalf = unitsPerBlock / 2.0

		for (blockIndex in -extentBlocks until extentBlocks) {
			val blockStart = (blockIndex * unitsPerBlock).toDouble()
			val centerPosition = blockStart + blockHalf
			appendAxisAlignedLines(
				lines = lines,
				position = centerPosition,
				extentUnits = extentUnits,
				color = centerColor,
				width = BLOCK_CENTER_LINE_WIDTH,
			)
		}

		return lines
	}

	/**
	 * Builds the subdivision lines inside every block and skips those that coincide with center lines.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int subdivisionsPerBlock The number of subdivision intervals inside one block.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The subdivision lines.
	 */
	fun subdivisionLines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		subdivisionsPerBlock: Int = DEFAULT_SUBDIVISIONS_PER_BLOCK,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> {
		require(extentBlocks >= 1) { "The grid extent must cover at least one block per side" }
		require(subdivisionsPerBlock >= 1) { "A block needs at least one subdivision" }
		require(unitsPerBlock >= 1) { "A block must span at least one model unit" }

		val lines = mutableListOf<ColoredLine>()
		val extentUnits = (extentBlocks * unitsPerBlock).toDouble()
		val spacing = unitsPerBlock.toDouble() / subdivisionsPerBlock
		val blockHalf = unitsPerBlock / 2.0

		for (blockIndex in -extentBlocks until extentBlocks) {
			val blockStart = (blockIndex * unitsPerBlock).toDouble()

			for (subdivisionIndex in 1 until subdivisionsPerBlock) {
				val offset = subdivisionIndex * spacing

				if (abs(offset - blockHalf) <= COINCIDENCE_EPSILON) {
					continue
				}

				appendAxisAlignedLines(
					lines = lines,
					position = blockStart + offset,
					extentUnits = extentUnits,
					color = palette.gridSubdivisionLine,
					width = SUBDIVISION_LINE_WIDTH,
				)
			}
		}

		return lines
	}

	/**
	 * Builds all three color-accented grid tiers in order from strongest to weakest.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int subdivisionsPerBlock The number of subdivision intervals inside one block.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The combined block boundary, center, and subdivision lines.
	 */
	fun gridLines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		subdivisionsPerBlock: Int = DEFAULT_SUBDIVISIONS_PER_BLOCK,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> =
		blockBoundaryLines(palette, extentBlocks, unitsPerBlock) +
			blockCenterLines(palette, extentBlocks, unitsPerBlock) +
			subdivisionLines(palette, extentBlocks, subdivisionsPerBlock, unitsPerBlock)

	/**
	 * Builds the colored world axis lines through the origin.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @param Double verticalLength The upward Y axis length in model units.
	 * @return List<ColoredLine> The X, Y, and Z axis lines.
	 */
	fun axisLines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
		verticalLength: Double = unitsPerBlock.toDouble(),
	): List<ColoredLine> {
		require(extentBlocks >= 1) { "The grid extent must cover at least one block per side" }
		require(unitsPerBlock >= 1) { "A block must span at least one model unit" }
		require(verticalLength > 0.0) { "The vertical axis must have a positive length" }

		val extentUnits = (extentBlocks * unitsPerBlock).toDouble()

		return listOf(
			ColoredLine(
				Vec3(-extentUnits, 0.0, 0.0),
				Vec3(extentUnits, 0.0, 0.0),
				palette.axisX,
				WORLD_AXIS_LINE_WIDTH,
			),
			ColoredLine(
				Vec3(0.0, 0.0, 0.0),
				Vec3(0.0, verticalLength, 0.0),
				palette.axisY,
				WORLD_AXIS_LINE_WIDTH,
			),
			ColoredLine(
				Vec3(0.0, 0.0, -extentUnits),
				Vec3(0.0, 0.0, extentUnits),
				palette.axisZ,
				WORLD_AXIS_LINE_WIDTH,
			),
		)
	}

	/**
	 * Builds the full ground grid and world axis geometry for the viewport.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int subdivisionsPerBlock The number of subdivision intervals inside one block.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The combined grid and axis lines.
	 */
	fun lines(
		palette: ViewportPalette,
		extentBlocks: Int = GRID_EXTENT_BLOCKS,
		subdivisionsPerBlock: Int = DEFAULT_SUBDIVISIONS_PER_BLOCK,
		unitsPerBlock: Int = MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> =
		gridLines(palette, extentBlocks, subdivisionsPerBlock, unitsPerBlock) +
			axisLines(palette, extentBlocks, unitsPerBlock)

	/**
	 * Appends a pair of full-span lines at one coordinate on the ground plane.
	 *
	 * One line runs along Z at the given X coordinate, and the other runs along X at the given Z
	 * coordinate.
	 *
	 * @param MutableList<ColoredLine> lines The destination list.
	 * @param Double position The fixed X and Z coordinate.
	 * @param Double extentUnits The half extent of the grid in model units.
	 * @param RgbaColor color The line color.
	 * @param Float width The line width.
	 */
	private fun appendAxisAlignedLines(
		lines: MutableList<ColoredLine>,
		position: Double,
		extentUnits: Double,
		color: RgbaColor,
		width: Float,
	) {
		lines.add(
			ColoredLine(
				Vec3(position, 0.0, -extentUnits),
				Vec3(position, 0.0, extentUnits),
				color,
				width,
			),
		)
		lines.add(
			ColoredLine(
				Vec3(-extentUnits, 0.0, position),
				Vec3(extentUnits, 0.0, position),
				color,
				width,
			),
		)
	}
}