package at.vintagestory.modelcreator.runtime

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.facing.BlockSide
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockFacingTest {
	/**
	 * Pins the six sides to the document order and the zero-based index in that order.
	 */
	@Test
	fun blockSidesKeepTheDocumentOrderAndIndex() {
		assertEquals(
			listOf(
				BlockFacing.NORTH,
				BlockFacing.EAST,
				BlockFacing.SOUTH,
				BlockFacing.WEST,
				BlockFacing.UP,
				BlockFacing.DOWN,
			),
			BlockFacing.entries,
		)
		assertEquals(listOf(0, 1, 2, 3, 4, 5), BlockFacing.entries.map { side -> side.index })
		assertEquals(
			listOf("north", "east", "south", "west", "up", "down"),
			BlockFacing.entries.map { side -> side.code },
		)
		assertEquals(BlockFacing.NORTH, BlockSide.NORTH)
	}

	/**
	 * Pins every side to its opposite across the cube.
	 */
	@Test
	fun oppositeSidesPairAcrossTheCube() {
		assertEquals(BlockFacing.SOUTH, BlockFacing.NORTH.opposite())
		assertEquals(BlockFacing.NORTH, BlockFacing.SOUTH.opposite())
		assertEquals(BlockFacing.WEST, BlockFacing.EAST.opposite())
		assertEquals(BlockFacing.EAST, BlockFacing.WEST.opposite())
		assertEquals(BlockFacing.DOWN, BlockFacing.UP.opposite())
		assertEquals(BlockFacing.UP, BlockFacing.DOWN.opposite())
	}

	/**
	 * Pins the one-bit flags as separate from the side indices.
	 */
	@Test
	fun sideFlagsStayDistinctFromIndices() {
		assertEquals(listOf(1, 2, 4, 8, 16, 32), BlockFacing.entries.map { side -> side.flag })
		assertTrue(BlockFacing.flagContains(1 or 4, BlockFacing.NORTH))
		assertTrue(BlockFacing.flagContains(1 or 4, BlockFacing.SOUTH))
		assertFalse(BlockFacing.flagContains(1 or 4, BlockFacing.EAST))
		assertTrue(BlockFacing.flagContains(BlockFacing.HORIZONTAL_FLAGS, BlockFacing.WEST))
		assertFalse(BlockFacing.flagContains(BlockFacing.HORIZONTAL_FLAGS, BlockFacing.UP))
		assertTrue(BlockFacing.flagContains(BlockFacing.VERTICAL_FLAGS, BlockFacing.UP))
		assertTrue(BlockFacing.flagContainsHorizontals(BlockFacing.NORTH.flag))
		assertFalse(BlockFacing.flagContainsHorizontals(BlockFacing.UP.flag))
		assertTrue(BlockFacing.NORTH.planeCenter == Vector3(0.5, 0.5, 0.0))
		assertEquals(PI / 2.0, BlockFacing.NORTH.angleP, 1e-6)
		assertEquals(-PI / 2.0, BlockFacing.NORTH.angleT, 1e-6)
	}

	/**
	 * Pins the code, vector, and angle helpers to the Java side choices.
	 */
	@Test
	fun blockSidesResolveFromCodeAndAngle() {
		assertEquals(BlockFacing.NORTH, BlockFacing.fromCode("North"))
		assertNull(BlockFacing.fromCode("sideways"))
		assertEquals(BlockFacing.EAST, BlockFacing.fromVector(Vector3(1.0, 0.0, 0.0)))
		assertEquals(BlockFacing.DOWN, BlockFacing.fromVector(Vector3(0.0, -1.0, 0.0)))
		assertEquals(BlockFacing.NORTH, BlockFacing.fromVector(Vector3(0.0, 0.0, 1.0)))
		assertEquals(BlockFacing.EAST, BlockFacing.horizontalFromAngle(0.0))
		assertEquals(BlockFacing.UP, BlockFacing.fromNormal(Vector3(0.0, 1.0, 0.0)))
	}
}