package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ViewportTransformEditingTest {
	/**
	 * Translating moves both corners and the rotation origin while keeping faces and children.
	 */
	@Test
	fun translatingMovesCornersAndOriginAndKeepsChildren() {
		val child = Element(from = Vector3(1.0, 1.0, 1.0), to = Vector3(2.0, 2.0, 2.0))
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 6.0, 7.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
				children = listOf(child),
			)
		val translated = element.translatedBy(Vector3(2.0, -1.0, 0.5))

		assertEquals(3.0, translated.from.x, 1e-9)
		assertEquals(1.0, translated.from.y, 1e-9)
		assertEquals(3.5, translated.from.z, 1e-9)
		assertEquals(7.0, translated.to.x, 1e-9)
		assertEquals(5.0, translated.to.y, 1e-9)
		assertEquals(7.5, translated.to.z, 1e-9)
		assertEquals(4.0, translated.originX, 1e-9)
		assertEquals(3.0, translated.originY, 1e-9)
		assertEquals(6.5, translated.originZ, 1e-9)
		assertEquals(listOf(child), translated.children)
	}

	/**
	 * A single parent-axis rotation changes only that Euler field for an unrotated element.
	 */
	@Test
	fun aSingleAxisRotationAddsToTheMatchingEulerField() {
		val element = Element()

		assertEquals(30.0, element.rotatedAroundOrigin(TransformAxis.X, 30.0).rotationX, 1e-4)
		assertEquals(45.0, element.rotatedAroundOrigin(TransformAxis.Y, 45.0).rotationY, 1e-4)
		assertEquals(-20.0, element.rotatedAroundOrigin(TransformAxis.Z, -20.0).rotationZ, 1e-4)
	}

	/**
	 * Composing a fixed parent-axis rotation left-multiplies the existing orientation in the renderer's
	 * Rx * Ry * Rz Euler order.
	 */
	@Test
	fun rotatedByAxesComposesLeftOfTheExistingEulerRotation() {
		val element = Element(rotationX = 30.0, rotationY = 0.0, rotationZ = 0.0)
		val rotated = element.rotatedByAxes(listOf(AxisRotation(0.0, 1.0, 0.0, 40.0)))

		assertEquals(37.0045, rotated.rotationX, 1e-3)
		assertEquals(33.8258, rotated.rotationY, 1e-3)
		assertEquals(-22.7605, rotated.rotationZ, 1e-3)
		assertEquals(30.0, element.rotationX, 1e-9)
	}

	/**
	 * A fixed Y rotation on an already X-rotated element rewrites the equivalent renderer Euler triple.
	 */
	@Test
	fun rotatedByAxesHandlesAnExistingNinetyDegreeOrientation() {
		val element = Element(rotationX = 90.0, rotationY = 0.0, rotationZ = 0.0)
		val rotated = element.rotatedByAxes(listOf(AxisRotation(0.0, 1.0, 0.0, 90.0)))

		assertEquals(90.0, rotated.rotationX, 1e-3)
		assertEquals(0.0, rotated.rotationY, 1e-3)
		assertEquals(-90.0, rotated.rotationZ, 1e-3)
	}

	/**
	 * Uniform scaling keeps the rotation origin fixed and scales bounds and face UV rectangles.
	 */
	@Test
	fun uniformScalingAboutTheRotationOriginScalesBoundsAndFaces() {
		val element =
			Element(
				from = Vector3(2.0, 4.0, 6.0),
				to = Vector3(6.0, 8.0, 10.0),
				originX = 4.0,
				originY = 6.0,
				originZ = 8.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 1.0,
							textureV = 2.0,
							textureUEnd = 5.0,
							textureVEnd = 6.0,
							autoUV = false,
						)
					},
			)
		val scaled = element.scaledAroundRotationOrigin(2.0)
		val north = scaled.faces.getValue(BlockFacing.NORTH)
		val east = scaled.faces.getValue(BlockFacing.EAST)

		assertEquals(0.0, scaled.from.x, 1e-9)
		assertEquals(2.0, scaled.from.y, 1e-9)
		assertEquals(4.0, scaled.from.z, 1e-9)
		assertEquals(8.0, scaled.width, 1e-9)
		assertEquals(8.0, scaled.height, 1e-9)
		assertEquals(8.0, scaled.depth, 1e-9)
		assertEquals(4.0, scaled.originX, 1e-9)
		assertEquals(6.0, scaled.originY, 1e-9)
		assertEquals(8.0, scaled.originZ, 1e-9)
		assertEquals(1.0, north.textureU, 1e-9)
		assertEquals(9.0, north.textureUEnd, 1e-9)
		assertEquals(2.0, north.textureV, 1e-9)
		assertEquals(10.0, north.textureVEnd, 1e-9)
		assertEquals(1.0, east.textureU, 1e-9)
		assertEquals(9.0, east.textureUEnd, 1e-9)
	}

	/**
	 * Per-axis scaling changes only that axis and its matching face UV axis.
	 */
	@Test
	fun perAxisScalingOnlyChangesTheRequestedExtentAndMatchingFaceUvAxis() {
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(4.0, 4.0, 4.0),
				originX = 2.0,
				originY = 2.0,
				originZ = 2.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 0.0,
							textureV = 0.0,
							textureUEnd = 4.0,
							textureVEnd = 4.0,
							autoUV = false,
						)
					},
			)
		val scaled = element.scaledAroundRotationOrigin(TransformAxis.X, 3.0)
		val north = scaled.faces.getValue(BlockFacing.NORTH)
		val up = scaled.faces.getValue(BlockFacing.UP)
		val east = scaled.faces.getValue(BlockFacing.EAST)

		assertEquals(12.0, scaled.width, 1e-9)
		assertEquals(4.0, scaled.height, 1e-9)
		assertEquals(4.0, scaled.depth, 1e-9)
		assertEquals(2.0, scaled.originX, 1e-9)
		assertEquals(12.0, north.textureUEnd, 1e-9)
		assertEquals(4.0, north.textureVEnd, 1e-9)
		assertEquals(12.0, up.textureUEnd, 1e-9)
		assertEquals(4.0, up.textureVEnd, 1e-9)
		assertEquals(4.0, east.textureUEnd, 1e-9)
		assertEquals(4.0, east.textureVEnd, 1e-9)
	}

	/**
	 * Tiny and negative scale drag factors clamp to a positive minimum size.
	 */
	@Test
	fun scaleFactorsClampExtentsToThePositiveMinimumSize() {
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(4.0, 4.0, 4.0),
				originX = 2.0,
				originY = 2.0,
				originZ = 2.0,
			)
		val tiny = element.scaledAroundRotationOrigin(0.0001)
		val negative = element.scaledAroundRotationOrigin(-3.0)
		val axisNegative = element.scaledAroundRotationOrigin(TransformAxis.Y, -1.0)

		assertEquals(MINIMUM_ELEMENT_SIZE, tiny.width, 1e-9)
		assertEquals(MINIMUM_ELEMENT_SIZE, tiny.height, 1e-9)
		assertEquals(MINIMUM_ELEMENT_SIZE, tiny.depth, 1e-9)
		assertTrue(tiny.from.x < tiny.to.x)
		assertEquals(MINIMUM_ELEMENT_SIZE, negative.width, 1e-9)
		assertEquals(MINIMUM_ELEMENT_SIZE, axisNegative.height, 1e-9)
		assertEquals(4.0, axisNegative.width, 1e-9)
	}
}