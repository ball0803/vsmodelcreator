package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ElementRotationEditingTest {
	/**
	 * Pins a positive quarter turn about Y to the Java rotation matrix and sign fixing.
	 */
	@Test
	fun rotate90DegSendsAnAsymmetricBoxThroughTheJavaRotationMatrix() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
			)
		val rotated = element.rotate90Deg(0, 1, 0)

		assertEquals(3.0, rotated.from.x, 1e-6)
		assertEquals(2.0, rotated.from.y, 1e-6)
		assertEquals(-5.0, rotated.from.z, 1e-6)
		assertEquals(11.0, rotated.to.x, 1e-6)
		assertEquals(7.0, rotated.to.y, 1e-6)
		assertEquals(-1.0, rotated.to.z, 1e-6)
		assertEquals(8.0, rotated.width, 1e-6)
		assertEquals(5.0, rotated.height, 1e-6)
		assertEquals(4.0, rotated.depth, 1e-6)
		assertEquals(6.0, rotated.originX, 1e-6)
		assertEquals(4.0, rotated.originY, 1e-6)
		assertEquals(-2.0, rotated.originZ, 1e-6)
		assertEquals(0.0, rotated.rotationX, 1e-6)
		assertEquals(0.0, rotated.rotationY, 1e-6)
		assertEquals(0.0, rotated.rotationZ, 1e-6)
	}

	/**
	 * Pins a negative quarter turn about Y to the opposite Java rotation matrix.
	 */
	@Test
	fun rotate90DegNegativeYStepsTurnTheBoxClockwise() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
			)
		val rotated = element.rotate90Deg(0, -1, 0)

		assertEquals(-11.0, rotated.from.x, 1e-6)
		assertEquals(2.0, rotated.from.y, 1e-6)
		assertEquals(1.0, rotated.from.z, 1e-6)
		assertEquals(-3.0, rotated.to.x, 1e-6)
		assertEquals(7.0, rotated.to.y, 1e-6)
		assertEquals(5.0, rotated.to.z, 1e-6)
		assertEquals(8.0, rotated.width, 1e-6)
		assertEquals(5.0, rotated.height, 1e-6)
		assertEquals(4.0, rotated.depth, 1e-6)
		assertEquals(-6.0, rotated.originX, 1e-6)
		assertEquals(4.0, rotated.originY, 1e-6)
		assertEquals(2.0, rotated.originZ, 1e-6)
	}

	/**
	 * Pins the centre rotation to offset corners and origin by the eight, eight, eight pivot.
	 */
	@Test
	fun rotate90DegAroundCenterMovesCornersAndOriginAroundTheModelCentre() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
			)
		val rotated = element.rotate90DegAroundCenter(0, 1, 0)

		assertEquals(3.0, rotated.from.x, 1e-6)
		assertEquals(2.0, rotated.from.y, 1e-6)
		assertEquals(11.0, rotated.from.z, 1e-6)
		assertEquals(11.0, rotated.to.x, 1e-6)
		assertEquals(7.0, rotated.to.y, 1e-6)
		assertEquals(15.0, rotated.to.z, 1e-6)
		assertEquals(8.0, rotated.width, 1e-6)
		assertEquals(5.0, rotated.height, 1e-6)
		assertEquals(4.0, rotated.depth, 1e-6)
		assertEquals(6.0, rotated.originX, 1e-6)
		assertEquals(4.0, rotated.originY, 1e-6)
		assertEquals(14.0, rotated.originZ, 1e-6)
	}

	/**
	 * Pins face rotation to moving each face to the side its rotated normal points toward.
	 */
	@Test
	fun rotate90DegMovesFacesToTheirRotatedSides() {
		val element =
			Element(
				name = ElementId("Cube1"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(16.0, 16.0, 16.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(side = side, textureCode = TextureCode(side.code))
					},
			)
		val rotated = element.rotate90Deg(0, 1, 0)
		val directions =
			mapOf(
				BlockFacing.NORTH to BlockFacing.WEST,
				BlockFacing.EAST to BlockFacing.NORTH,
				BlockFacing.SOUTH to BlockFacing.EAST,
				BlockFacing.WEST to BlockFacing.SOUTH,
				BlockFacing.UP to BlockFacing.UP,
				BlockFacing.DOWN to BlockFacing.DOWN,
			)

		for ((oldSide, newSide) in directions) {
			val movedFace = assertNotNull(rotated.faces[newSide])

			assertEquals(newSide, movedFace.side)
			assertEquals(TextureCode(oldSide.code), movedFace.textureCode)
		}
	}

	/**
	 * Pins children to receiving the parent's sign-fixing translation in their rotation matrix.
	 */
	@Test
	fun rotate90DegAppliesTheParentSignFixTranslationToNestedChildren() {
		val child =
			Element(
				name = ElementId("Child1"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
			)
		val parent =
			Element(
				name = ElementId("Parent1"),
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				children = listOf(child),
			)
		val rotated = parent.rotate90Deg(0, 1, 0)
		val rotatedChild = assertNotNull(rotated.children.firstOrNull())

		assertEquals(0.0, rotatedChild.from.x, 1e-6)
		assertEquals(0.0, rotatedChild.from.y, 1e-6)
		assertEquals(3.0, rotatedChild.from.z, 1e-6)
		assertEquals(1.0, rotatedChild.to.x, 1e-6)
		assertEquals(1.0, rotatedChild.to.y, 1e-6)
		assertEquals(4.0, rotatedChild.to.z, 1e-6)
		assertEquals(0.0, rotatedChild.originX, 1e-6)
		assertEquals(0.0, rotatedChild.originY, 1e-6)
		assertEquals(4.0, rotatedChild.originZ, 1e-6)
	}

	/**
	 * Pins every single-axis and combined quarter turn to a complete permutation of the six faces.
	 */
	@Test
	fun rotate90DegKeepsSixDistinctFaceSidesForEveryAxisCombination() {
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(side = side, textureCode = TextureCode(side.code))
					},
			)
		val combinations =
			listOf(
				Triple(1, 0, 0),
				Triple(0, 1, 0),
				Triple(0, 0, 1),
				Triple(1, 1, 1),
				Triple(-1, 1, 0),
			)

		for ((xSteps, ySteps, zSteps) in combinations) {
			val rotated = element.rotate90Deg(xSteps, ySteps, zSteps)

			assertEquals(6, rotated.faces.size)

			for (side in BlockFacing.entries) {
				assertEquals(side, rotated.faces.getValue(side).side)
			}

			assertEquals(6, rotated.faces.values.map { face -> face.textureCode }.toSet().size)
		}
	}

	/**
	 * Pins a rotated element's own rotation to composing with the global quarter turn.
	 */
	@Test
	fun rotate90DegComposesTheElementRotationWithTheGlobalTurn() {
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				rotationX = 90.0,
			)
		val rotated = element.rotate90Deg(0, 1, 0)

		assertEquals(0.0, rotated.rotationX, 1e-3)
		assertEquals(0.0, rotated.rotationY, 1e-3)
		assertEquals(-90.0, rotated.rotationZ, 1e-3)
	}
}