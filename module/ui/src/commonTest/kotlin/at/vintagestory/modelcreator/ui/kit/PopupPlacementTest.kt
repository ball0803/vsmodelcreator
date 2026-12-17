package at.vintagestory.modelcreator.ui.kit

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals

class PopupPlacementTest {
	/** Clamps a popup start inside the window margin. */
	@Test
	fun clampedStartPullsAnOverflowingPopupInsideTheWindow() {
		assertEquals(700, clampedStart(850, extent = 100, windowExtent = 800, margin = 0))
		assertEquals(0, clampedStart(-20, extent = 100, windowExtent = 800, margin = 0))
	}

	/** Pins a popup wider than the window to the margin instead of a negative start. */
	@Test
	fun clampedStartPinsAnOversizedPopupToTheMargin() {
		assertEquals(8, clampedStart(50, extent = 900, windowExtent = 800, margin = 8))
	}

	/** Places the popup after its anchor when it fits there. */
	@Test
	fun flippedStartPrefersAfterWhenThePopupFits() {
		assertEquals(120, flippedStart(after = 120, before = 20, extent = 100, windowExtent = 800))
	}

	/** Flips the popup before its anchor when the after side overflows the window. */
	@Test
	fun flippedStartFlipsBeforeWhenAfterOverflows() {
		assertEquals(620, flippedStart(after = 720, before = 620, extent = 100, windowExtent = 800))
	}

	/** Respects a prefers-before layout even when both sides fit. */
	@Test
	fun flippedStartPrefersBeforeWhenAsked() {
		assertEquals(20, flippedStart(after = 120, before = 20, extent = 100, windowExtent = 800, prefersAfter = false))
	}

	/** Places a below-anchor popup under the anchor when there is room. */
	@Test
	fun belowAnchorPlacesThePopupUnderTheAnchorWhenItFits() {
		val position =
			BelowAnchorPositionProvider.calculatePosition(
				anchorBounds = IntRect(100, 80, 200, 100),
				windowSize = IntSize(800, 600),
				layoutDirection = LayoutDirection.Ltr,
				popupContentSize = IntSize(120, 100),
			)

		assertEquals(IntOffset(100, 100), position)
	}

	/** Flips a below-anchor popup above its anchor when the bottom would overflow. */
	@Test
	fun belowAnchorFlipsAboveTheAnchorNearTheBottomEdge() {
		val position =
			BelowAnchorPositionProvider.calculatePosition(
				anchorBounds = IntRect(100, 500, 200, 520),
				windowSize = IntSize(800, 600),
				layoutDirection = LayoutDirection.Ltr,
				popupContentSize = IntSize(120, 150),
			)

		assertEquals(IntOffset(100, 350), position)
	}

	/** Moves a cursor tooltip to the other side of the pointer near the right edge. */
	@Test
	fun cursorClearPlacementFlipsLeftNearTheRightEdge() {
		val provider = CursorClearPositionProvider(cursorOffset = IntOffset(10, 10), gapAfter = 16, gapBefore = 4, windowMargin = 4)
		val position =
			provider.calculatePosition(
				anchorBounds = IntRect(700, 100, 800, 120),
				windowSize = IntSize(800, 600),
				layoutDirection = LayoutDirection.Ltr,
				popupContentSize = IntSize(100, 40),
			)

		assertEquals(IntOffset(606, 126), position)
	}

	/** Keeps a cursor tooltip after and below the pointer when there is room. */
	@Test
	fun cursorClearPlacementStaysAfterAndBelowWhenThereIsRoom() {
		val provider = CursorClearPositionProvider(cursorOffset = IntOffset(10, 10), gapAfter = 16, gapBefore = 4, windowMargin = 4)
		val position =
			provider.calculatePosition(
				anchorBounds = IntRect(100, 100, 200, 120),
				windowSize = IntSize(800, 600),
				layoutDirection = LayoutDirection.Ltr,
				popupContentSize = IntSize(100, 40),
			)

		assertEquals(IntOffset(126, 126), position)
	}
}