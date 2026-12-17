package at.vintagestory.modelcreator.ui.workspace.area

import at.vintagestory.modelcreator.ui.workspace.AreaNode
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.MIN_RATIO
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.SplitNode
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Verifies the pure splitter boundary-drag math, spine compensation, and clamping. */
class SplitterGeometryTest {
	private val tolerance = 1e-3f

	private fun leaf(id: String): LeafArea = LeafArea(id = id, space = SpaceKind.Viewport)

	private fun horizontalSplit(ratio: Float, first: AreaNode, second: AreaNode): SplitNode =
		SplitNode(SplitOrientation.Horizontal, ratio, first, second)

	private fun leafExtentPx(node: AreaNode, leafId: String, axisPx: Float, splitterPx: Float): Float? =
		when (node) {
			is LeafArea -> {
				if (node.id == leafId) axisPx else null
			}

			is SplitNode -> {
				val clampedRatio = node.ratio.coerceIn(MIN_RATIO, 1f - MIN_RATIO)
				val usablePx = axisPx - splitterPx
				leafExtentPx(node.first, leafId, clampedRatio * usablePx, splitterPx)
					?: leafExtentPx(node.second, leafId, (1f - clampedRatio) * usablePx, splitterPx)
			}
		}

	/** A drag on a lone split moves the ratio proportionally to the pixel drag. */
	@Test
	fun leafPairDragMovesRatioProportionally() {
		val node = horizontalSplit(0.5f, leaf("first"), leaf("second"))
		val dragged = dragSplitBoundary(node, dragPx = 100f, axisPx = 1000f, minPx = 50f, splitterPx = 0f)

		assertEquals(0.6f, dragged.ratio, tolerance)
	}

	/** Overshooting drags clamp the adjacent leaves to the minimum size on either side. */
	@Test
	fun leafPairClampsToMinOnBothSides() {
		val node = horizontalSplit(0.5f, leaf("first"), leaf("second"))

		assertEquals(0.1f, dragSplitBoundary(node, -1000f, 1000f, 100f, 0f).ratio, tolerance)
		assertEquals(0.9f, dragSplitBoundary(node, 1000f, 1000f, 100f, 0f).ratio, tolerance)
	}

	/** Unmeasured or degenerate geometry returns the same instance untouched. */
	@Test
	fun unmeasuredAndDegenerateGeometryAreNoOps() {
		val node = horizontalSplit(0.42f, leaf("first"), leaf("second"))

		assertSame(node, dragSplitBoundary(node, 50f, 0f, 10f, 0f))

		val narrow = horizontalSplit(0.3f, leaf("first"), leaf("second"))

		assertSame(narrow, dragSplitBoundary(narrow, -200f, 1000f, 800f, 0f))
	}

	/** Dragging an outer divider keeps the far panel's pixels fixed by counter-adjusting the spine. */
	@Test
	fun outerDragKeepsFarColumnFixed() {
		val node = horizontalSplit(0.5f, horizontalSplit(0.5f, leaf("left"), leaf("center")), leaf("right"))
		val dragged = dragSplitBoundary(node, dragPx = 100f, axisPx = 1000f, minPx = 48f, splitterPx = 0f)

		assertEquals(0.6f, dragged.ratio, tolerance)
		assertEquals(250f, leafExtentPx(dragged, "left", 1000f, 0f)!!, tolerance)
		assertEquals(350f, leafExtentPx(dragged, "center", 1000f, 0f)!!, tolerance)
		assertEquals(400f, leafExtentPx(dragged, "right", 1000f, 0f)!!, tolerance)
	}

	/** The mirrored nesting keeps the far right column fixed during an outer drag. */
	@Test
	fun outerDragKeepsFarRightColumnFixed() {
		val node = horizontalSplit(0.5f, leaf("left"), horizontalSplit(0.5f, leaf("center"), leaf("right")))
		val dragged = dragSplitBoundary(node, dragPx = 100f, axisPx = 1000f, minPx = 48f, splitterPx = 0f)

		assertEquals(0.6f, dragged.ratio, tolerance)
		assertEquals(600f, leafExtentPx(dragged, "left", 1000f, 0f)!!, tolerance)
		assertEquals(150f, leafExtentPx(dragged, "center", 1000f, 0f)!!, tolerance)
		assertEquals(250f, leafExtentPx(dragged, "right", 1000f, 0f)!!, tolerance)
	}

	/** A cross-orientation subtree scales as one unit and is returned unchanged as an instance. */
	@Test
	fun crossOrientationSubtreeScalesAsUnit() {
		val verticalStack = SplitNode(SplitOrientation.Vertical, 0.3f, leaf("top"), leaf("bottom"))
		val node = horizontalSplit(0.5f, verticalStack, leaf("right"))
		val dragged = dragSplitBoundary(node, dragPx = 100f, axisPx = 1000f, minPx = 48f, splitterPx = 0f)

		assertEquals(0.6f, dragged.ratio, tolerance)
		assertSame(verticalStack, dragged.first)
	}

	/** A wide-axis drag still honors the render clamp band on stored ratios. */
	@Test
	fun clampRespectsRenderMinRatio() {
		val node = horizontalSplit(0.5f, leaf("first"), leaf("second"))
		val dragged = dragSplitBoundary(node, dragPx = -6000f, axisPx = 10000f, minPx = 48f, splitterPx = 0f)

		assertEquals(MIN_RATIO, dragged.ratio, tolerance)
	}

	/** With the real divider thickness the distributed pixel extent is honored exactly. */
	@Test
	fun splitterThicknessIsExact() {
		val splitterPx = 4f
		val node = horizontalSplit(0.5f, horizontalSplit(0.5f, leaf("left"), leaf("center")), leaf("right"))
		val dragged = dragSplitBoundary(node, dragPx = 100f, axisPx = 1000f, minPx = 48f, splitterPx = splitterPx)

		assertEquals(247f, leafExtentPx(dragged, "left", 1000f, splitterPx)!!, 0.1f)
		assertEquals(347f, leafExtentPx(dragged, "center", 1000f, splitterPx)!!, 0.1f)
		assertEquals(398f, leafExtentPx(dragged, "right", 1000f, splitterPx)!!, 0.1f)
	}
}