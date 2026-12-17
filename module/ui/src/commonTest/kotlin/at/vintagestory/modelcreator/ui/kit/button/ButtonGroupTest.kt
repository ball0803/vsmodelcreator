package at.vintagestory.modelcreator.ui.kit.button

import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.ui.graphics.RectangleShape
import at.vintagestory.modelcreator.ui.kit.StackAxis
import at.vintagestory.modelcreator.ui.theme.editorShapes
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The corner-shaping decisions behind the segmented button group.
 */
class ButtonGroupTest {
	/** A sole segment keeps every outer corner rounded. */
	@Test
	fun aSingleSegmentKeepsEveryCornerRounded() {
		assertEquals(editorShapes.small, buttonGroupSegmentShape(editorShapes.small, 0, 1, StackAxis.Horizontal))
	}

	/** The first horizontal segment squares its trailing corners against its neighbor. */
	@Test
	fun theFirstHorizontalSegmentSquaresItsTrailingCorners() {
		val expected = editorShapes.small.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)

		assertEquals(expected, buttonGroupSegmentShape(editorShapes.small, 0, 3, StackAxis.Horizontal))
	}

	/** A middle segment is fully square because it neighbors another segment on both sides. */
	@Test
	fun aMiddleSegmentIsFullySquare() {
		assertEquals(RectangleShape, buttonGroupSegmentShape(editorShapes.small, 1, 3, StackAxis.Vertical))
	}

	/** The last horizontal segment squares its leading corners against its neighbor. */
	@Test
	fun theLastHorizontalSegmentSquaresItsLeadingCorners() {
		val expected = editorShapes.small.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)

		assertEquals(expected, buttonGroupSegmentShape(editorShapes.small, 2, 3, StackAxis.Horizontal))
	}

	/** The first vertical segment squares its bottom corners against the segment below it. */
	@Test
	fun theFirstVerticalSegmentSquaresItsBottomCorners() {
		val expected = editorShapes.small.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)

		assertEquals(expected, buttonGroupSegmentShape(editorShapes.small, 0, 3, StackAxis.Vertical))
	}

	/** The last vertical segment squares its top corners against the segment above it. */
	@Test
	fun theLastVerticalSegmentSquaresItsTopCorners() {
		val expected = editorShapes.small.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)

		assertEquals(expected, buttonGroupSegmentShape(editorShapes.small, 2, 3, StackAxis.Vertical))
	}
}