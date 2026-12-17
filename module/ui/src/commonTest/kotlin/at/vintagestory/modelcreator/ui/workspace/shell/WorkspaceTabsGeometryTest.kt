package at.vintagestory.modelcreator.ui.workspace.shell

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Verifies the pure workspace-tab reorder math: destination index, slide offsets, and drag range. */
class WorkspaceTabsGeometryTest {
	/** The destination counts other tab centers left of the projected dragged center. */
	@Test
	fun reorderTargetIndexCountsCentersLeftOfProjectedCenter() {
		val centers = listOf<Float?>(50f, 150f, 250f)

		assertEquals(0, reorderTargetIndex(0, 0f, centers))
		assertEquals(0, reorderTargetIndex(0, 60f, centers))
		assertEquals(1, reorderTargetIndex(0, 110f, centers))
		assertEquals(2, reorderTargetIndex(0, 210f, centers))
		assertEquals(0, reorderTargetIndex(2, -210f, centers))
		assertEquals(1, reorderTargetIndex(2, -110f, centers))
		assertEquals(2, reorderTargetIndex(2, 0f, centers))
	}

	/** An unmeasured dragged tab stays at its current index. */
	@Test
	fun reorderTargetIndexWithoutMeasurementIsNoOp() {
		assertEquals(1, reorderTargetIndex(1, 100f, listOf(10f, null, 300f)))
	}

	/** Neighbors between the source and destination slide one dragged width toward the vacated slot. */
	@Test
	fun reorderSlideOffsetMovesPassedNeighbors() {
		assertEquals(-100f, reorderSlideOffset(1, fromIndex = 0, targetIndex = 2, draggedWidth = 100f))
		assertEquals(-100f, reorderSlideOffset(2, fromIndex = 0, targetIndex = 2, draggedWidth = 100f))
		assertEquals(0f, reorderSlideOffset(0, fromIndex = 0, targetIndex = 2, draggedWidth = 100f))
		assertEquals(0f, reorderSlideOffset(3, fromIndex = 0, targetIndex = 2, draggedWidth = 100f))
		assertEquals(100f, reorderSlideOffset(1, fromIndex = 2, targetIndex = 0, draggedWidth = 100f))
		assertEquals(100f, reorderSlideOffset(0, fromIndex = 2, targetIndex = 0, draggedWidth = 100f))
	}

	/** The drag range spans from the first slot's left edge to the last slot's right edge. */
	@Test
	fun reorderDragRangeSpansTheStrip() {
		val centers = listOf<Float?>(50f, 150f, 250f)
		val widths = listOf<Float?>(100f, 100f, 100f)
		val range = assertNotNull(reorderDragRange(1, centers, widths))

		assertEquals(-100f, range.start)
		assertEquals(100f, range.endInclusive)
		assertEquals(200f, reorderDragRange(0, centers, widths)?.endInclusive)
	}

	/** Missing measurements or crossed slots yield no drag range instead of an empty range. */
	@Test
	fun reorderDragRangeReturnsNullWhenUnmeasuredOrCrossed() {
		assertNull(reorderDragRange(0, listOf(null, 100f), listOf(50f, 50f)))
		assertNull(reorderDragRange(1, listOf(300f, 50f, 200f), listOf(40f, 40f, 40f)))
	}
}