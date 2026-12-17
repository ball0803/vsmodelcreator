package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ElementScalingEditingTest {
	/**
	 * Pins scaleAll to scaling bounds, origin, and face rectangles when UV is not skipped.
	 */
	@Test
	fun scaleAllScalesBoundsOriginAndFaceRectanglesWhenUvIsNotSkipped() {
		val child = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0))
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 1.0,
							textureV = 2.0,
							textureUEnd = 5.0,
							textureVEnd = 7.0,
							autoUV = true,
						)
					},
				children = listOf(child),
			)
		val scaled = element.scaleAll(2f, skipUv = false)
		val face = scaled.faces.getValue(BlockFacing.NORTH)

		assertEquals(2.0, scaled.from.x, 1e-9)
		assertEquals(4.0, scaled.from.y, 1e-9)
		assertEquals(6.0, scaled.from.z, 1e-9)
		assertEquals(10.0, scaled.to.x, 1e-9)
		assertEquals(14.0, scaled.to.y, 1e-9)
		assertEquals(22.0, scaled.to.z, 1e-9)
		assertEquals(8.0, scaled.width, 1e-9)
		assertEquals(10.0, scaled.height, 1e-9)
		assertEquals(16.0, scaled.depth, 1e-9)
		assertEquals(4.0, scaled.originX, 1e-9)
		assertEquals(8.0, scaled.originY, 1e-9)
		assertEquals(12.0, scaled.originZ, 1e-9)
		assertEquals(1.0, face.textureU, 1e-9)
		assertEquals(2.0, face.textureV, 1e-9)
		assertEquals(9.0, face.textureUEnd, 1e-9)
		assertEquals(12.0, face.textureVEnd, 1e-9)
		assertTrue(face.autoUV)
		assertEquals(child, scaled.children.first())
	}

	/**
	 * Pins scaleAll to disabling auto-UV and leaving rectangles untouched when UV is skipped.
	 */
	@Test
	fun scaleAllDisablesAutoUvWithoutChangingRectanglesWhenUvIsSkipped() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 1.0,
							textureV = 2.0,
							textureUEnd = 5.0,
							textureVEnd = 7.0,
							autoUV = true,
						)
					},
			)
		val scaled = element.scaleAll(2f, skipUv = true)
		val face = scaled.faces.getValue(BlockFacing.NORTH)

		assertEquals(2.0, scaled.from.x, 1e-9)
		assertEquals(10.0, scaled.to.x, 1e-9)
		assertEquals(8.0, scaled.width, 1e-9)
		assertEquals(1.0, face.textureU, 1e-9)
		assertEquals(2.0, face.textureV, 1e-9)
		assertEquals(5.0, face.textureUEnd, 1e-9)
		assertEquals(7.0, face.textureVEnd, 1e-9)
		assertFalse(face.autoUV)
	}

	/**
	 * Pins key frame element scaling to doubling offset, stretch, and origin by the multiplier.
	 */
	@Test
	fun animFrameElementScaleAllScalesOffsetStretchAndOrigin() {
		val entry =
			AnimFrameElement(
				offsetX = 1.0,
				offsetY = 2.0,
				offsetZ = 3.0,
				stretchX = 2.0,
				stretchY = 3.0,
				stretchZ = 4.0,
				originX = 5.0,
				originY = 6.0,
				originZ = 7.0,
				rotationX = 10.0,
				rotationY = 20.0,
				rotationZ = 30.0,
			)
		val scaled = entry.scaleAll(2f)

		assertEquals(2.0, scaled.offsetX, 1e-9)
		assertEquals(4.0, scaled.offsetY, 1e-9)
		assertEquals(6.0, scaled.offsetZ, 1e-9)
		assertEquals(4.0, scaled.stretchX, 1e-9)
		assertEquals(6.0, scaled.stretchY, 1e-9)
		assertEquals(8.0, scaled.stretchZ, 1e-9)
		assertEquals(10.0, scaled.originX, 1e-9)
		assertEquals(12.0, scaled.originY, 1e-9)
		assertEquals(14.0, scaled.originZ, 1e-9)
		assertEquals(10.0, scaled.rotationX, 1e-9)
		assertEquals(20.0, scaled.rotationY, 1e-9)
		assertEquals(30.0, scaled.rotationZ, 1e-9)
	}
}