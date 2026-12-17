package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Pins the linear snapshot stack, its amend and limit behavior, and its cursor jumps.
 */
class HistoryTest {
	/**
	 * Builds a snapshot whose document carries one nameable element.
	 *
	 * @param String name The element name identifying the step.
	 * @param EditorSelection selection The selection to store in the snapshot.
	 * @param EditorViewState view The view state to store in the snapshot.
	 * @return EditorSnapshot The built snapshot.
	 */
	private fun snapshot(
		name: String,
		selection: EditorSelection = EditorSelection(),
		view: EditorViewState = EditorViewState(),
	): EditorSnapshot =
		EditorSnapshot(
			document = EditorDocument(rootElements = listOf(Element(name = ElementId(name)))),
			selection = selection,
			view = view,
		)

	/**
	 * Names the live snapshot's element.
	 *
	 * @param History history The stack to read.
	 * @return String The live element name.
	 */
	private fun liveName(history: History): String =
		history.current.document.rootElements.first().name.value

	/**
	 * Returns a change suitable for a rename step.
	 *
	 * @param String name The new element name.
	 * @return ElementChange.Rename The change descriptor.
	 */
	private fun rename(name: String): ElementChange.Rename =
		ElementChange.Rename(ElementId("a"), ElementId(name))

	/**
	 * Verifies that amending replaces the live step without growing the stack or moving the cursor.
	 */
	@Test
	fun amendingReplacesTheLiveStepWithoutGrowingTheStack() {
		val history = History(snapshot("seed"))
		history.push(snapshot("first"), rename("first"))
		history.push(snapshot("second"), rename("second"))
		val adjusted = rename("second-adjusted")

		assertTrue(history.amendTop(snapshot("second-adjusted"), adjusted))
		assertEquals(3, history.steps.size)
		assertEquals(2, history.cursorIndex)
		assertEquals("second-adjusted", liveName(history))
		assertSame(adjusted, history.currentChange)
		assertEquals("first", history.undo()?.document?.rootElements?.first()?.name?.value)
		assertEquals("second-adjusted", history.redo()?.document?.rootElements?.first()?.name?.value)
	}

	/**
	 * Verifies that an amend refuses while a redo branch exists and leaves the stack untouched.
	 */
	@Test
	fun amendRefusesWhileARedoBranchExists() {
		val history = History(snapshot("seed"))
		history.push(snapshot("first"), rename("first"))
		history.push(snapshot("second"), rename("second"))
		history.undo()

		assertFalse(history.amendTop(snapshot("first-adjusted"), rename("first-adjusted")))
		assertEquals("first", liveName(history))
		history.redo()
		assertEquals("second", liveName(history))
	}

	/**
	 * Verifies that amending the only step works under a cap of one.
	 */
	@Test
	fun amendAtOldestEntryWorksUnderACapOfOne() {
		val history = History(snapshot("seed"), initialLimit = 1)
		history.push(snapshot("first"), rename("first"))

		assertEquals(1, history.steps.size)
		assertEquals(0, history.cursorIndex)
		assertTrue(history.amendTop(snapshot("first-adjusted"), rename("first-adjusted")))
		assertEquals("first-adjusted", liveName(history))
		assertEquals(1, history.steps.size)
		assertFalse(history.canUndo)
	}

	/**
	 * Verifies that pushing past the cap drops the oldest steps and keeps the cursor on the newest.
	 */
	@Test
	fun pushingPastTheCapDropsTheOldestSteps() {
		val history = History(snapshot("seed"), 5)

		for (stepNumber in 1..12) {
			history.push(snapshot("step$stepNumber"), rename("step$stepNumber"))
		}

		assertEquals(5, history.steps.size)
		assertEquals(4, history.cursorIndex)
		assertEquals("step12", liveName(history))
		assertEquals("step8", history.steps.first().snapshot.document.rootElements.first().name.value)
	}

	/**
	 * Verifies that a cap below one clamps to a single retained step.
	 */
	@Test
	fun capBelowOneClampsToASingleRetainedStep() {
		val history = History(snapshot("seed"), 0)

		assertEquals(1, history.limit)
		history.push(snapshot("step1"), rename("step1"))
		history.push(snapshot("step2"), rename("step2"))
		history.limit = -10

		assertEquals(1, history.limit)
		assertEquals(1, history.steps.size)
		assertEquals("step2", liveName(history))
		assertFalse(history.canUndo)
		assertFalse(history.canRedo)
	}

	/**
	 * Verifies that lowering the cap trims the stack immediately without losing the live step.
	 */
	@Test
	fun loweringTheCapTrimsImmediately() {
		val history = History(snapshot("seed"), 100)

		for (stepNumber in 1..20) {
			history.push(snapshot("step$stepNumber"), rename("step$stepNumber"))
		}

		val liveSnapshot = history.current
		history.limit = 4

		assertEquals(4, history.steps.size)
		assertEquals(3, history.cursorIndex)
		assertSame(liveSnapshot, history.current)
		assertEquals("step17", history.steps.first().snapshot.document.rootElements.first().name.value)
	}

	/**
	 * Verifies that lowering the cap never trims past the live step or its redo branch.
	 */
	@Test
	fun loweringTheCapNeverTrimsPastTheLiveStep() {
		val history = History(snapshot("seed"), 100)

		for (stepNumber in 1..20) {
			history.push(snapshot("step$stepNumber"), rename("step$stepNumber"))
		}

		repeat(5) { history.undo() }
		val liveSnapshot = history.current
		history.limit = 2

		assertSame(liveSnapshot, history.current)
		assertEquals(0, history.cursorIndex)
		assertEquals(6, history.steps.size)
		assertTrue(history.canRedo)
		assertFalse(history.canUndo)
		history.push(snapshot("after"), rename("after"))
		assertEquals(2, history.steps.size)
		assertEquals("after", liveName(history))
	}

	/**
	 * Verifies that raising the cap keeps existing steps and allows further growth.
	 */
	@Test
	fun raisingTheCapKeepsExistingSteps() {
		val history = History(snapshot("seed"), 5)

		for (stepNumber in 1..5) {
			history.push(snapshot("step$stepNumber"), rename("step$stepNumber"))
		}

		history.limit = 10

		assertEquals(5, history.steps.size)
		assertEquals("step5", liveName(history))
		history.push(snapshot("step6"), rename("step6"))
		assertEquals(6, history.steps.size)
	}

	/**
	 * Verifies that jumpTo restores any clamped index and returns null for a no-op jump.
	 */
	@Test
	fun jumpToMovesTheCursorAndClampsOutOfRange() {
		val history = History(snapshot("seed"))
		history.push(snapshot("step1"), rename("step1"))
		history.push(snapshot("step2"), rename("step2"))
		history.push(snapshot("step3"), rename("step3"))

		assertEquals("seed", history.jumpTo(-4)?.document?.rootElements?.first()?.name?.value)
		assertEquals(0, history.cursorIndex)
		assertNull(history.jumpTo(0))
		assertEquals("step3", history.jumpTo(99)?.document?.rootElements?.first()?.name?.value)
		assertEquals(3, history.cursorIndex)
		assertEquals("step1", history.jumpTo(1)?.document?.rootElements?.first()?.name?.value)
	}

	/**
	 * Verifies that snapshots carry selection and view state through undo and redo.
	 */
	@Test
	fun snapshotsRestoreSelectionAndViewState() {
		val firstSelection =
			EditorSelection(
				selectedElementId = ElementId("first"),
				selectedFace = BlockFacing.EAST,
			)
		val secondSelection =
			EditorSelection(
				selectedElementId = ElementId("second"),
				selectedFace = BlockFacing.WEST,
			)
		val firstView = EditorViewState(textureRenderingEnabled = false)
		val secondView = EditorViewState(roundUvMode = false)
		val history = History(snapshot("seed"))
		history.push(snapshot("first", firstSelection, firstView), rename("first"))
		history.push(snapshot("second", secondSelection, secondView), rename("second"))

		val restoredFirst = history.undo()
		val restoredSecond = history.redo()

		assertEquals(firstSelection, restoredFirst?.selection)
		assertEquals(firstView, restoredFirst?.view)
		assertEquals(secondSelection, restoredSecond?.selection)
		assertEquals(secondView, restoredSecond?.view)
	}
}