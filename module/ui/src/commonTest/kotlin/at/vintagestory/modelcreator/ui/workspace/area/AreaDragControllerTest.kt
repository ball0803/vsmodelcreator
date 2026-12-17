package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.DockEdge
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.SplitNode
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the pure corner-drag geometry helpers and the controller's join, dock, split, and cancel outcomes. */
class AreaDragControllerTest {
	private fun leaf(id: String): LeafArea = LeafArea(id = id, space = SpaceKind.Viewport)

	/** Dock edges are chosen by the pointer's triangular zone inside the target rect. */
	@Test
	fun dockEdgeAtPicksTheNearestTriangleEdge() {
		val rect = Rect(0f, 0f, 100f, 100f)

		assertEquals(DockEdge.Left, dockEdgeAt(rect, Offset(10f, 50f)))
		assertEquals(DockEdge.Right, dockEdgeAt(rect, Offset(90f, 50f)))
		assertEquals(DockEdge.Top, dockEdgeAt(rect, Offset(50f, 10f)))
		assertEquals(DockEdge.Bottom, dockEdgeAt(rect, Offset(50f, 90f)))
	}

	/** Split ratios follow the pointer along the split axis and clamp to the render band. */
	@Test
	fun splitRatioWithinFollowsPointerAndClamps() {
		val rect = Rect(0f, 0f, 200f, 100f)

		assertEquals(0.25f, splitRatioWithin(rect, Offset(50f, 20f), SplitOrientation.Horizontal), 1e-4f)
		assertEquals(0.6f, splitRatioWithin(rect, Offset(30f, 60f), SplitOrientation.Vertical), 1e-4f)
		assertEquals(0.05f, splitRatioWithin(rect, Offset(0f, 0f), SplitOrientation.Horizontal), 1e-4f)
		assertEquals(0.95f, splitRatioWithin(rect, Offset(200f, 100f), SplitOrientation.Horizontal), 1e-4f)
	}

	/** A split arms only past the threshold and locks the dominant drag axis. */
	@Test
	fun lockedSplitAxisRequiresTravelAndPicksDominantAxis() {
		val start = Offset(50f, 50f)

		assertNull(lockedSplitAxis(start, Offset(55f, 55f), thresholdPx = 24f))
		assertEquals(SplitOrientation.Horizontal, lockedSplitAxis(start, Offset(90f, 60f), thresholdPx = 24f))
		assertEquals(SplitOrientation.Vertical, lockedSplitAxis(start, Offset(55f, 90f), thresholdPx = 24f))
	}

	/** The dock strip fraction keeps the source's own dimension when measurable and clamps it. */
	@Test
	fun dockStripFractionKeepsSourceDimensionAndClamps() {
		val source = Rect(0f, 0f, 250f, 100f)
		val content = IntSize(1000, 500)

		assertEquals(0.25f, dockStripFraction(source, content, DockEdge.Left), 1e-4f)
		assertEquals(0.2f, dockStripFraction(source, content, DockEdge.Top), 1e-4f)
		assertEquals(DEFAULT_DOCK_FRACTION, dockStripFraction(null, content, DockEdge.Left), 1e-4f)
		assertEquals(0.95f, dockStripFraction(Rect(0f, 0f, 1000f, 10f), content, DockEdge.Left), 1e-4f)
	}

	/** Dragging back inside the source past the arm distance resolves to a split with the locked axis. */
	@Test
	fun draggingInsideSourceSplitsAndLocksAxis() {
		val controller = AreaDragController()
		controller.splitThresholdPx = 24f
		controller.currentRoot = leaf("only")
		controller.putBounds("only", Rect(0f, 0f, 200f, 100f))

		controller.beginDrag("only", AreaCorner.TopLeft, Offset(100f, 50f))
		controller.updateDrag(Offset(190f, 55f))

		val command = assertIs<AreaCommand.SplitArea>(controller.endDrag())

		assertEquals("only", command.areaId)
		assertEquals(SplitOrientation.Horizontal, command.orientation)
		assertEquals(0.95f, command.ratio, 1e-4f)
	}

	/** Dropping on a direct sibling of the same split joins the two, keeping the source alive. */
	@Test
	fun draggingOntoAlignedSiblingJoins() {
		val controller = AreaDragController()
		controller.splitThresholdPx = 24f
		controller.currentRoot = SplitNode(SplitOrientation.Horizontal, 0.5f, leaf("left"), leaf("right"))
		controller.putBounds("left", Rect(0f, 0f, 100f, 100f))
		controller.putBounds("right", Rect(100f, 0f, 200f, 100f))

		controller.beginDrag("left", AreaCorner.TopRight, Offset(100f, 0f))
		controller.updateDrag(Offset(150f, 50f))

		assertTrue(controller.dragState?.validJoin == true)
		assertFalse(controller.dragState?.validDock == true)

		val command = assertIs<AreaCommand.JoinAreas>(controller.endDrag())

		assertEquals("left", command.survivorId)
		assertEquals("right", command.consumedId)
	}

	/** Dropping on a non-aligned leaf docks the source at the pointer's edge zone. */
	@Test
	fun draggingOntoNonAlignedLeafDocks() {
		val controller = AreaDragController()
		controller.splitThresholdPx = 24f
		controller.currentRoot =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				leaf("source"),
				SplitNode(SplitOrientation.Vertical, 0.5f, leaf("top"), leaf("bottom")),
			)
		controller.putBounds("source", Rect(0f, 0f, 100f, 100f))
		controller.putBounds("top", Rect(100f, 0f, 200f, 50f))
		controller.putBounds("bottom", Rect(100f, 50f, 200f, 100f))

		controller.beginDrag("source", AreaCorner.TopRight, Offset(100f, 0f))
		controller.updateDrag(Offset(105f, 25f))

		val command = assertIs<AreaCommand.DockArea>(controller.endDrag())

		assertEquals("source", command.sourceId)
		assertEquals(DockEdge.Left, command.edge)
		assertEquals(DEFAULT_DOCK_FRACTION, command.ratio, 1e-4f)
	}

	/** Escape cancels an in-flight drag without producing a command. */
	@Test
	fun cancelDragDropsTheInFlightState() {
		val controller = AreaDragController()
		controller.splitThresholdPx = 24f
		controller.currentRoot = leaf("only")
		controller.putBounds("only", Rect(0f, 0f, 100f, 100f))

		controller.beginDrag("only", AreaCorner.TopLeft, Offset(0f, 0f))
		controller.updateDrag(Offset(80f, 10f))
		assertTrue(controller.isDragging)

		controller.cancelDrag()

		assertFalse(controller.isDragging)
		assertNull(controller.endDrag())
	}
}