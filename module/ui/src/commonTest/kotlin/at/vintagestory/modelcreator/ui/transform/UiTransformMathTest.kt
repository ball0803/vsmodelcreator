package at.vintagestory.modelcreator.ui.transform

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.face.deriveFaceWindData
import kotlin.test.Test
import kotlin.test.assertEquals

class UiTransformMathTest {
	/** Keeps a child's world position fixed when it is reparented under a translated parent. */
	@Test
	fun reparentingUnderATranslatedParentCompensatesTheChildPosition() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(2.0, 3.0, 4.0),
				to = Vector3(10.0, 13.0, 14.0),
			)
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(5.0, 6.0, 7.0),
				to = Vector3(7.0, 8.0, 9.0),
			)
		val moved = repositionElementAfterReparent(child, emptyList(), listOf(parent))

		assertEquals(3.0, moved.from.x, 0.0001)
		assertEquals(3.0, moved.from.y, 0.0001)
		assertEquals(3.0, moved.from.z, 0.0001)
		assertEquals(child.width, moved.width, 0.0001)
		assertEquals(child.height, moved.height, 0.0001)
		assertEquals(child.depth, moved.depth, 0.0001)
		assertEquals(-2.0, moved.originX, 0.0001)
	}

	/** Compensates the child rotation against a rotated parent. */
	@Test
	fun reparentingUnderARotatedParentCompensatesTheChildRotation() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(16.0, 16.0, 16.0),
				rotationY = 90.0,
			)
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(4.0, 4.0, 4.0),
			)
		val moved = repositionElementAfterReparent(child, emptyList(), listOf(parent))

		assertEquals(-90.0, moved.rotationY, 0.05)
		assertEquals(0.0, moved.rotationX, 0.001)
		assertEquals(0.0, moved.rotationZ, 0.001)
	}

	/** Computes the Java face lighting dot product and minimum normal shade. */
	@Test
	fun faceBrightnessMatchesTheDotProductAndMinimumShade() {
		assertEquals(1f, faceBrightnessForTransform(identityMatrix(), BlockFacing.EAST), 0.0001f)
		assertEquals(0.55f, faceBrightnessForTransform(identityMatrix(), BlockFacing.DOWN), 0.0001f)
	}

	/** Reports zero angles for an identity rotation matrix. */
	@Test
	fun identityMatrixConvertsToZeroEulerAngles() {
		val angles = matrixToEulerAngles(identityMatrix())

		assertEquals(0.0, angles.angleX, 0.0001)
		assertEquals(0.0, angles.angleY, 0.0001)
		assertEquals(0.0, angles.angleZ, 0.0001)
	}

	/** Rotates the face order by the element's own rotation. */
	@Test
	fun rotatedFaceOrderFollowsAQuarterTurnAroundTheYAxis() {
		val element =
			Element(
				name = ElementId("Cube"),
				rotationY = 90.0,
			)
		val rotated = rotatedFaceOrder(listOf(element), element.name)

		assertEquals(
			listOf(
				BlockFacing.WEST,
				BlockFacing.NORTH,
				BlockFacing.EAST,
				BlockFacing.SOUTH,
				BlockFacing.UP,
				BlockFacing.DOWN,
			),
			rotated,
		)
	}

	/** Derives the Java integer wind heights from the element's root transform chain. */
	@Test
	fun faceWindDataUsesVertexHeightsDividedBySixteen() {
		val element =
			Element(
				name = ElementId("Cube"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
			)

		assertEquals(listOf(1, 2, 2, 1), deriveFaceWindData(listOf(element), BlockFacing.NORTH))
	}

	/** Derives wind data through ancestor translations as well as the element transform. */
	@Test
	fun faceWindDataIncludesAncestorTransforms() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
			)
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
			)

		assertEquals(listOf(2, 3, 3, 2), deriveFaceWindData(listOf(parent, child), BlockFacing.NORTH))
	}
}