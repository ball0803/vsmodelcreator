package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ElementWindModeEditingTest {
	/**
	 * Pins mode two to the Java per-vertex mode and height table of a sixteen-unit cube.
	 */
	@Test
	fun autoGuessWindModeTwoAssignsTheJavaVertexPatternForASixteenUnitCube() {
		val cube = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))
		val guessed = cube.autoGuessWindMode(2)
		val north = guessed.faces.getValue(BlockFacing.NORTH)
		val east = guessed.faces.getValue(BlockFacing.EAST)
		val south = guessed.faces.getValue(BlockFacing.SOUTH)
		val west = guessed.faces.getValue(BlockFacing.WEST)
		val up = guessed.faces.getValue(BlockFacing.UP)
		val down = guessed.faces.getValue(BlockFacing.DOWN)

		assertEquals(listOf(0, 2, 2, 0), north.windModes)
		assertEquals(listOf(0, 1, 1, 0), north.windData)
		assertEquals(listOf(0, 2, 2, 0), east.windModes)
		assertEquals(listOf(0, 1, 1, 0), east.windData)
		assertEquals(listOf(0, 0, 2, 2), south.windModes)
		assertEquals(listOf(0, 0, 1, 1), south.windData)
		assertEquals(listOf(0, 0, 2, 2), west.windModes)
		assertEquals(listOf(0, 0, 1, 1), west.windData)
		assertEquals(listOf(2, 2, 2, 2), up.windModes)
		assertEquals(listOf(1, 1, 1, 1), up.windData)
		assertEquals(listOf(0, 0, 0, 0), down.windModes)
		assertNull(down.windData)
	}

	/**
	 * Pins the negative wind mode to choosing weak for leaves or one face and bend otherwise.
	 */
	@Test
	fun autoGuessWindModeMinusOneChoosesHereModeFromLeavesAndEnabledFaceCount() {
		val leaves = Element(name = ElementId("leavesCluster"), to = Vector3(16.0, 16.0, 16.0))
		val guessedLeaves = leaves.autoGuessWindMode(-1)

		assertEquals(listOf(1, 1, 1, 1), guessedLeaves.faces.getValue(BlockFacing.UP).windModes)

		val oneFaceCube =
			Element(
				name = ElementId("OneFace"),
				to = Vector3(16.0, 16.0, 16.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(side = side, enabled = side == BlockFacing.UP)
					},
			)
		val guessedOneFace = oneFaceCube.autoGuessWindMode(-1)

		assertEquals(listOf(1, 1, 1, 1), guessedOneFace.faces.getValue(BlockFacing.UP).windModes)
		assertNull(guessedOneFace.faces.getValue(BlockFacing.NORTH).windModes)

		val fullCube = Element(name = ElementId("FullCube"), to = Vector3(16.0, 16.0, 16.0))
		val guessedFull = fullCube.autoGuessWindMode(-1)

		assertEquals(listOf(4, 4, 4, 4), guessedFull.faces.getValue(BlockFacing.UP).windModes)
	}

	/**
	 * Pins mode one on lowercase trunk and stem names to bend while other names keep their mode.
	 */
	@Test
	fun autoGuessWindModeOneTurnsTrunkAndStemIntoBend() {
		val trunk = Element(name = ElementId("trunk1"), to = Vector3(16.0, 16.0, 16.0))
		val stem = Element(name = ElementId("stem1"), to = Vector3(16.0, 16.0, 16.0))
		val capitalTrunk = Element(name = ElementId("Trunk1"), to = Vector3(16.0, 16.0, 16.0))
		val leaf = Element(name = ElementId("Leaf1"), to = Vector3(16.0, 16.0, 16.0))

		assertEquals(listOf(4, 4, 4, 4), trunk.autoGuessWindMode(1).faces.getValue(BlockFacing.UP).windModes)
		assertEquals(listOf(4, 4, 4, 4), stem.autoGuessWindMode(1).faces.getValue(BlockFacing.UP).windModes)
		assertEquals(listOf(1, 1, 1, 1), capitalTrunk.autoGuessWindMode(1).faces.getValue(BlockFacing.UP).windModes)
		assertEquals(listOf(1, 1, 1, 1), leaf.autoGuessWindMode(1).faces.getValue(BlockFacing.UP).windModes)
	}

	/**
	 * Pins mode zero to clearing wind modes while keeping the existing Java wind data.
	 */
	@Test
	fun autoGuessWindModeZeroClearsWindModesAndKeepsExistingWindData() {
		val element =
			Element(
				to = Vector3(16.0, 16.0, 16.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							windModes = listOf(1, 1, 1, 1),
							windData = listOf(2, 2, 2, 2),
						)
					},
			)
		val guessed = element.autoGuessWindMode(0)
		val up = guessed.faces.getValue(BlockFacing.UP)

		assertNull(up.windModes)
		assertEquals(listOf(2, 2, 2, 2), up.windData)
	}

	/**
	 * Pins nested elements to using the parent model matrix and leaving disabled faces alone.
	 */
	@Test
	fun autoGuessWindModeTransformsChildVerticesThroughTheParentModelMatrix() {
		val childFaces =
			BlockFacing.entries.associateWith { side ->
				Face(
					side = side,
					enabled = side != BlockFacing.DOWN,
					windModes = if (side == BlockFacing.DOWN) listOf(9, 9, 9, 9) else null,
					windData = if (side == BlockFacing.DOWN) listOf(9, 9, 9, 9) else null,
				)
			}
		val child =
			Element(
				name = ElementId("Child1"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(16.0, 1.0, 16.0),
				faces = childFaces,
			)
		val parent =
			Element(
				name = ElementId("Parent1"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
				children = listOf(child),
			)
		val guessed = parent.autoGuessWindMode(2)
		val guessedChild = assertNotNull(guessed.children.firstOrNull())
		val up = guessedChild.faces.getValue(BlockFacing.UP)
		val disabledDown = guessedChild.faces.getValue(BlockFacing.DOWN)

		assertEquals(listOf(2, 2, 2, 2), up.windModes)
		assertEquals(listOf(1, 1, 1, 1), up.windData)
		assertEquals(listOf(9, 9, 9, 9), disabledDown.windModes)
		assertEquals(listOf(9, 9, 9, 9), disabledDown.windData)
	}
}