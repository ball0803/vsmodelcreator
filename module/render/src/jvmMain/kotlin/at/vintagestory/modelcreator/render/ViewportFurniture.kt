package at.vintagestory.modelcreator.render

import kotlin.math.floor

/**
 * A colored line in viewport geometry.
 *
 * @property Vec3 start The line start.
 * @property Vec3 end The line end.
 * @property RgbaColor color The line color.
 * @property Float width The requested line width.
 */
data class ColoredLine(val start: Vec3, val end: Vec3, val color: RgbaColor, val width: Float = 1f)

/**
 * A colored triangle in viewport geometry.
 *
 * @property Vec3 first The first corner.
 * @property Vec3 second The second corner.
 * @property Vec3 third The third corner.
 * @property RgbaColor color The triangle color.
 */
data class ColoredTriangle(val first: Vec3, val second: Vec3, val third: Vec3, val color: RgbaColor)

/**
 * A pixel coordinate with the origin at the top-left corner.
 *
 * @property Int x The horizontal pixel coordinate.
 * @property Int y The vertical pixel coordinate.
 */
data class ScreenPoint(val x: Int, val y: Int)

/**
 * One of the three drag-and-drop texture bands across the viewport.
 *
 * Labels are rendered by the Compose overlay so the render layer stays free of localized text.
 *
 * @property Int index The band index from zero to two.
 * @property Double top The band top coordinate.
 * @property Double bottom The band bottom coordinate.
 * @property Boolean emphasized Whether the pointer rests on this band.
 * @property RgbaColor color The band fill color including alpha.
 */
data class DropTargetBand(val index: Int, val top: Double, val bottom: Double, val emphasized: Boolean, val color: RgbaColor)

/**
 * A compass direction letter and its local screen offset.
 *
 * @property String label The letter.
 * @property Double x The local X coordinate.
 * @property Double y The local Y coordinate.
 */
data class CompassLabel(val label: String, val x: Double, val y: Double)

/**
 * The pure viewport furniture geometry the Java ModelRenderer drew around the model.
 */
object ViewportFurniture {
	/** The number of model units in one block. */
	const val MODEL_UNITS_PER_BLOCK: Int = ViewportGrid.MODEL_UNITS_PER_BLOCK

	/** The number of blocks the perspective grid extends from the origin on each side. */
	const val GRID_EXTENT_BLOCKS: Int = ViewportGrid.GRID_EXTENT_BLOCKS

	/** The default number of subdivision intervals inside one perspective grid block. */
	const val DEFAULT_SUBDIVISIONS_PER_BLOCK: Int = ViewportGrid.DEFAULT_SUBDIVISIONS_PER_BLOCK

	/** The compass direction letters and their Java local offsets. */
	val compassLabels: List<CompassLabel> =
		listOf(
			CompassLabel("N", -5.0, -75.0),
			CompassLabel("S", -5.0, 55.0),
			CompassLabel("W", -70.0, -10.0),
			CompassLabel("E", 55.0, -10.0),
		)

	/**
	 * Builds the center cross and arrow axes of the compass in local coordinates.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @return List<ColoredLine> The compass lines.
	 */
	fun compassLines(palette: ViewportPalette): List<ColoredLine> =
		listOf(
			ColoredLine(Vec3(0.0, -50.0, 0.0), Vec3(0.0, 50.0, 0.0), palette.compassLine, 2f),
			ColoredLine(Vec3(-50.0, 0.0, 0.0), Vec3(50.0, 0.0, 0.0), palette.compassLine, 2f),
		)

	/**
	 * Builds the four arrowheads of the compass in local coordinates.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @return List<ColoredTriangle> The compass arrowheads.
	 */
	fun compassTriangles(palette: ViewportPalette): List<ColoredTriangle> =
		listOf(
			ColoredTriangle(Vec3(-5.0, -40.0, 0.0), Vec3(0.0, -53.0, 0.0), Vec3(5.0, -40.0, 0.0), palette.compassArrow),
			ColoredTriangle(Vec3(-5.0, 40.0, 0.0), Vec3(0.0, 53.0, 0.0), Vec3(5.0, 40.0, 0.0), palette.compassArrow),
			ColoredTriangle(Vec3(-40.0, -5.0, 0.0), Vec3(-53.0, 0.0, 0.0), Vec3(-40.0, 5.0, 0.0), palette.compassArrow),
			ColoredTriangle(Vec3(40.0, -5.0, 0.0), Vec3(53.0, 0.0, 0.0), Vec3(40.0, 5.0, 0.0), palette.compassArrow),
		)

	/**
	 * Advances the treadmill accumulator by one Java render-loop frame.
	 *
	 * @param Double accumulator The accumulator in the zero-to-one range.
	 * @param Double speed The treadmill speed setting.
	 * @return Double The next accumulator.
	 */
	fun advanceTreadmill(accumulator: Double, speed: Double): Double {
		val next = accumulator + 1.0 / 60.0 * speed

		return if (next > 1.0) next - 1.0 else next
	}

	/**
	 * Advances the treadmill accumulator by elapsed seconds at the configured speed.
	 *
	 * The Java loop assumed one fixed sixtieth-second step per rendered frame; the Compose surface
	 * advances by the frame clock delta so a slower frame does not slow the treadmill down.
	 *
	 * @param Double accumulator The accumulator in the zero-to-one range.
	 * @param Double speed The treadmill speed setting.
	 * @param Double elapsedSeconds The elapsed frame time in seconds.
	 * @return Double The next accumulator in the zero-to-one range.
	 */
	fun advanceTreadmillByTime(accumulator: Double, speed: Double, elapsedSeconds: Double): Double {
		val next = accumulator + elapsedSeconds * speed
		val wrapped = next - floor(next)

		return if (wrapped < 0.0) wrapped + 1.0 else wrapped
	}

	/**
	 * Builds the multi-block perspective grid and world axis lines in world space using the supplied palette.
	 *
	 * @param ViewportPalette palette The viewport color palette.
	 * @param Int extentBlocks The number of blocks on each side of the origin.
	 * @param Int subdivisionsPerBlock The number of subdivision intervals inside one block.
	 * @param Int unitsPerBlock The number of model units in one block.
	 * @return List<ColoredLine> The grid and world axis lines.
	 */
	fun perspectiveGrid(
		palette: ViewportPalette,
		extentBlocks: Int = ViewportGrid.GRID_EXTENT_BLOCKS,
		subdivisionsPerBlock: Int = ViewportGrid.DEFAULT_SUBDIVISIONS_PER_BLOCK,
		unitsPerBlock: Int = ViewportGrid.MODEL_UNITS_PER_BLOCK,
	): List<ColoredLine> = ViewportGrid.lines(palette, extentBlocks, subdivisionsPerBlock, unitsPerBlock)

	/**
	 * Builds the scrolling treadmill field of grids using the supplied palette.
	 *
	 * @param Double accumulator The horizontal accumulator in the zero-to-one range.
	 * @param ViewportPalette palette The viewport color palette.
	 * @return List<ColoredLine> The treadmill lines.
	 */
	fun treadmillGrid(accumulator: Double, palette: ViewportPalette): List<ColoredLine> {
		val lines = mutableListOf<ColoredLine>()
		val thinColor = palette.gridLineMinor
		val outsideColor = palette.gridLineOutline
		val centerColor = palette.gridLineMajor

		for (gridX in -8..8) {
			for (gridZ in -8..8) {
				val offsetX = gridX * 16.0 + accumulator * 16.0 - 8.0
				val offsetZ = gridZ * 16.0 - 8.0

				for (gridIndex in 1..16) {
					lines.add(
						ColoredLine(
							Vec3(offsetX + gridIndex, 0.0, offsetZ),
							Vec3(offsetX + gridIndex, 0.0, offsetZ + 16.0),
							thinColor,
						),
					)
					lines.add(
						ColoredLine(
							Vec3(offsetX, 0.0, offsetZ + gridIndex),
							Vec3(offsetX + 16.0, 0.0, offsetZ + gridIndex),
							thinColor,
						),
					)
				}

				lines.add(ColoredLine(Vec3(offsetX, 0.0, offsetZ), Vec3(offsetX, 0.0, offsetZ + 16.0), outsideColor, 2f))
				lines.add(ColoredLine(Vec3(offsetX + 16.0, 0.0, offsetZ), Vec3(offsetX + 16.0, 0.0, offsetZ + 16.0), outsideColor, 2f))
				lines.add(ColoredLine(Vec3(offsetX, 0.0, offsetZ + 16.0), Vec3(offsetX + 16.0, 0.0, offsetZ + 16.0), outsideColor, 2f))
				lines.add(ColoredLine(Vec3(offsetX, 0.0, offsetZ), Vec3(offsetX + 16.0, 0.0, offsetZ), outsideColor, 2f))
				lines.add(ColoredLine(Vec3(offsetX + 8.0, 0.0, offsetZ), Vec3(offsetX + 8.0, 0.0, offsetZ + 16.0), centerColor, 2f))
				lines.add(ColoredLine(Vec3(offsetX, 0.0, offsetZ + 8.0), Vec3(offsetX + 16.0, 0.0, offsetZ + 8.0), centerColor, 2f))
			}
		}

		return lines
	}

	/**
	 * Builds the three drop target bands for a viewport size using the supplied palette.
	 *
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @param ScreenPoint? dropLocation The drag location, or null when no drag is active.
	 * @param ViewportPalette palette The viewport color palette.
	 * @return List<DropTargetBand> The three bands, or an empty list when no drag is active.
	 */
	fun dropTargetBands(width: Int, height: Int, dropLocation: ScreenPoint?, palette: ViewportPalette): List<DropTargetBand> {
		if (dropLocation == null) {
			return emptyList()
		}

		var mouseX = dropLocation.x
		var mouseY = dropLocation.y - 40
		val bandHeight = height / 3
		val bands = mutableListOf<DropTargetBand>()

		for (bandIndex in 0 until 3) {
			val emphasized = mouseX < width && mouseY > 0 && mouseY >= 0 && mouseY < bandHeight
			val color = if (emphasized) palette.dropZoneEmphasis else palette.dropZoneFill
			bands.add(
				DropTargetBand(
					index = bandIndex,
					top = (bandIndex * bandHeight).toDouble(),
					bottom = ((bandIndex + 1) * bandHeight).toDouble(),
					emphasized = emphasized,
					color = color,
				),
			)
			mouseY -= bandHeight
		}

		return bands
	}
}