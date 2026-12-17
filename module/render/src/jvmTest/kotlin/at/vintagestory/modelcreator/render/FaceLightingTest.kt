package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals

class FaceLightingTest {
	/**
	 * Face brightness clamps the light dot product to the minimum normal shade and one.
	 */
	@Test
	fun faceBrightnessClampsTheLightDotProduct() {
		val identity = Mat4.identity()

		assertEquals(1f, FaceLighting.faceBrightness(identity, BlockFacing.UP), 1e-6f)
		assertEquals(0.55f, FaceLighting.faceBrightness(identity, BlockFacing.DOWN), 1e-6f)
		assertEquals(1f, FaceLighting.faceBrightness(identity, BlockFacing.EAST), 1e-6f)
		assertEquals(0.55f, FaceLighting.faceBrightness(identity, BlockFacing.NORTH), 1e-6f)
	}

	/**
	 * Brightness follows the element rotation and falls back to one when shading is off.
	 */
	@Test
	fun faceBrightnessFollowsRotationAndShadeFlags() {
		val rotated = Mat4.identity().rotateXDegrees(180.0)

		assertEquals(0.55f, FaceLighting.faceBrightness(rotated, BlockFacing.UP), 1e-6f)
		val unshaded = Element(shade = false)
		assertEquals(1f, FaceLighting.brightnessFor(unshaded, rotated, BlockFacing.UP, true), 1e-6f)
		val shaded = Element(shade = true)
		assertEquals(1f, FaceLighting.brightnessFor(shaded, rotated, BlockFacing.UP, false), 1e-6f)
	}

	/**
	 * The per-face editor colors match the Java Face.ColorsByFace table.
	 */
	@Test
	fun faceColorsMatchTheJavaTable() {
		val north = FaceLighting.faceColor(BlockFacing.NORTH)
		val east = FaceLighting.faceColor(BlockFacing.EAST)
		val up = FaceLighting.faceColor(BlockFacing.UP)

		assertEquals(179f / 255f, north.r, 1e-6f)
		assertEquals(193f / 255f, north.g, 1e-6f)
		assertEquals(255f / 255f, north.b, 1e-6f)
		assertEquals(255f / 255f, east.r, 1e-6f)
		assertEquals(179f / 255f, east.g, 1e-6f)
		assertEquals(187f / 255f, up.r, 1e-6f)
		assertEquals(255f / 255f, up.g, 1e-6f)
	}
}