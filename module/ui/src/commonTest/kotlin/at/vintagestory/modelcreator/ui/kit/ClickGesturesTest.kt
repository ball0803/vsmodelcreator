package at.vintagestory.modelcreator.ui.kit

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClickGesturesTest {
	/** Pairs two unmodified presses inside the double-click window. */
	@Test
	fun twoUnmodifiedPressesInsideTheWindowFormADoubleClick() {
		val tracker = DoubleClickTracker(windowMillis = 300)

		assertFalse(tracker.registerPress(1000))
		assertTrue(tracker.registerPress(1300))
	}

	/** Treats a press outside the double-click window as a fresh single. */
	@Test
	fun aPressOutsideTheWindowStartsAFreshSingle() {
		val tracker = DoubleClickTracker(windowMillis = 300)

		assertFalse(tracker.registerPress(1000))
		assertFalse(tracker.registerPress(1301))
		assertTrue(tracker.registerPress(1400))
	}

	/** Clears the pending press after a completed double so a third press is a single. */
	@Test
	fun aCompletedDoubleClickClearsThePendingPress() {
		val tracker = DoubleClickTracker(windowMillis = 300)

		assertFalse(tracker.registerPress(1000))
		assertTrue(tracker.registerPress(1100))
		assertFalse(tracker.registerPress(1150))
	}

	/** Never completes or arms a double click from a modified press. */
	@Test
	fun aModifiedPressBreaksTheDoubleClickPairing() {
		val tracker = DoubleClickTracker(windowMillis = 300)

		assertFalse(tracker.registerPress(1000))
		assertFalse(tracker.registerPress(1100, modified = true))
		assertFalse(tracker.registerPress(1200))
	}

	/** Forgets a pending press when a drag takes over. */
	@Test
	fun resetForgetsThePendingPress() {
		val tracker = DoubleClickTracker(windowMillis = 300)

		assertFalse(tracker.registerPress(1000))
		tracker.reset()
		assertFalse(tracker.registerPress(1100))
		assertTrue(tracker.registerPress(1150))
	}
}