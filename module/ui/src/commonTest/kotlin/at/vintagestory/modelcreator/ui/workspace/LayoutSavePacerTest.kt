package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Verifies layout save pacing: deduplication by instance, drag gating, and release commits. */
class LayoutSavePacerTest {
	/** A minimal single-workspace layout whose copies model successive published edits. */
	private fun layout(): InterfaceLayout =
		InterfaceLayout(
			activeWorkspaceId = "workspace",
			workspaces = listOf(Workspace(id = "workspace", root = LeafArea("area", SpaceKind.Viewport))),
		)

	/** A debounced save persists once and suppresses the duplicate of the same instance. */
	@Test
	fun debouncedSavePersistsOnceAndDeduplicates() {
		val saved = ArrayList<InterfaceLayout>()
		val initial = layout()
		val pacer = LayoutSavePacer(initial) { persisted -> saved.add(persisted) }
		val edited = initial.copy()

		pacer.saveDebounced(edited)
		pacer.saveDebounced(edited)

		assertEquals(1, saved.size)
		assertSame(edited, saved.single())
	}

	/** A held drag blocks debounced writes, and the release commits the latest layout once. */
	@Test
	fun heldDragBlocksDebouncedWritesAndCommitsOnRelease() {
		val saved = ArrayList<InterfaceLayout>()
		val initial = layout()
		val pacer = LayoutSavePacer(initial) { persisted -> saved.add(persisted) }

		pacer.setDragActive(true, initial)
		val midDrag = initial.copy()

		pacer.saveDebounced(midDrag)
		assertEquals(0, saved.size)

		val released = midDrag.copy()

		pacer.setDragActive(false, released)
		assertEquals(1, saved.size)
		assertSame(released, saved.single())

		pacer.saveDebounced(released)
		assertEquals(1, saved.size)
	}

	/** A drag that never changed the layout writes nothing on release. */
	@Test
	fun zeroMovementDragWritesNothing() {
		val saved = ArrayList<InterfaceLayout>()
		val initial = layout()
		val pacer = LayoutSavePacer(initial) { persisted -> saved.add(persisted) }

		pacer.setDragActive(true, initial)
		pacer.setDragActive(false, initial)

		assertEquals(0, saved.size)
	}

	/** Overlapping drags commit only when the last one releases. */
	@Test
	fun overlappingDragsCommitOnlyWhenTheLastReleases() {
		val saved = ArrayList<InterfaceLayout>()
		val initial = layout()
		val pacer = LayoutSavePacer(initial) { persisted -> saved.add(persisted) }

		pacer.setDragActive(true, initial)
		pacer.setDragActive(true, initial)
		val firstReleased = initial.copy()

		pacer.setDragActive(false, firstReleased)
		assertEquals(0, saved.size)

		pacer.saveDebounced(firstReleased)
		assertEquals(0, saved.size)

		val secondReleased = firstReleased.copy()

		pacer.setDragActive(false, secondReleased)
		assertEquals(1, saved.size)
		assertSame(secondReleased, saved.single())
	}

	/** Debounced saves resume after a drag commit. */
	@Test
	fun savesResumeAfterCommit() {
		val saved = ArrayList<InterfaceLayout>()
		val initial = layout()
		val pacer = LayoutSavePacer(initial) { persisted -> saved.add(persisted) }

		val committed = initial.copy()

		pacer.setDragActive(true, initial)
		pacer.setDragActive(false, committed)
		val laterEdit = committed.copy()

		pacer.saveDebounced(laterEdit)
		assertEquals(2, saved.size)
		assertSame(laterEdit, saved.last())
	}
}