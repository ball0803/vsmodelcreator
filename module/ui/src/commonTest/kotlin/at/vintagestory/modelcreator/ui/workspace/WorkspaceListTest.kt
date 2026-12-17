package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Verifies the pure workspace-list transforms behind create, delete, reorder, rename, and navigation. */
class WorkspaceListTest {
	/** A workspace with a single viewport leaf, for terse fixtures. */
	private fun workspace(id: String, name: String? = null): Workspace =
		Workspace(id = id, root = LeafArea("leaf-$id", SpaceKind.Viewport), name = name)

	/** A three-workspace layout with a, b, and c in order and activeId active. */
	private fun threeWorkspaces(activeId: String): InterfaceLayout =
		InterfaceLayout(
			activeWorkspaceId = activeId,
			workspaces = listOf(workspace("a"), workspace("b"), workspace("c")),
		)

	/** Shifting the active selection wraps in both directions. */
	@Test
	fun shiftActiveWrapsBothWays() {
		val layout = threeWorkspaces("a")

		assertEquals("b", layout.withActiveShiftedBy(1).activeWorkspaceId)
		assertEquals("c", layout.withActiveShiftedBy(-1).activeWorkspaceId)
		assertEquals("a", threeWorkspaces("c").withActiveShiftedBy(1).activeWorkspaceId)
	}

	/** Shifting an empty layout is a no-op. */
	@Test
	fun shiftActiveOnEmptyIsNoOp() {
		val empty = InterfaceLayout(activeWorkspaceId = "x", workspaces = emptyList())

		assertSame(empty, empty.withActiveShiftedBy(1))
	}

	/** Inserting with activate switches to the inserted workspace. */
	@Test
	fun insertPlacesAndActivates() {
		val layout = threeWorkspaces("a")
		val inserted = layout.withWorkspaceInserted(workspace("z"), atIndex = 1, activate = true)

		assertEquals(listOf("a", "z", "b", "c"), inserted.workspaces.map { workspace -> workspace.id })
		assertEquals("z", inserted.activeWorkspaceId)
	}

	/** Inserting without activate clamps the index to the end and keeps the active selection. */
	@Test
	fun insertWithoutActivateKeepsActive() {
		val layout = threeWorkspaces("a")
		val inserted = layout.withWorkspaceInserted(workspace("z"), atIndex = 99, activate = false)

		assertEquals(listOf("a", "b", "c", "z"), inserted.workspaces.map { workspace -> workspace.id })
		assertEquals("a", inserted.activeWorkspaceId)
	}

	/** Inserting at a negative index clamps to the front. */
	@Test
	fun insertAtNegativeIndexClampsToFront() {
		val inserted = threeWorkspaces("a").withWorkspaceInserted(workspace("z"), atIndex = -5, activate = false)

		assertEquals(listOf("z", "a", "b", "c"), inserted.workspaces.map { workspace -> workspace.id })
	}

	/** Removing the active middle tab moves active to the tab that slides into its slot. */
	@Test
	fun removeActiveReassignsToSlot() {
		val removed = threeWorkspaces("b").withWorkspaceRemoved("b")

		assertEquals(listOf("a", "c"), removed.workspaces.map { workspace -> workspace.id })
		assertEquals("c", removed.activeWorkspaceId)
	}

	/** Removing the active last tab moves active to the new last tab. */
	@Test
	fun removeActiveLastReassignsToNewLast() {
		val removed = threeWorkspaces("c").withWorkspaceRemoved("c")

		assertEquals("b", removed.activeWorkspaceId)
	}

	/** Removing a non-active tab keeps the active selection. */
	@Test
	fun removeNonActiveKeepsActive() {
		val removed = threeWorkspaces("a").withWorkspaceRemoved("c")

		assertEquals("a", removed.activeWorkspaceId)
		assertEquals(listOf("a", "b"), removed.workspaces.map { workspace -> workspace.id })
	}

	/** Removing the last workspace is refused. */
	@Test
	fun removeLastWorkspaceIsRefused() {
		val single = InterfaceLayout(activeWorkspaceId = "a", workspaces = listOf(workspace("a")))

		assertSame(single, single.withWorkspaceRemoved("a"))
	}

	/** Removing an unknown workspace is a no-op. */
	@Test
	fun removeUnknownWorkspaceIsNoOp() {
		val layout = threeWorkspaces("a")

		assertSame(layout, layout.withWorkspaceRemoved("zzz"))
	}

	/** Reordering moves the item to the destination while keeping the active selection. */
	@Test
	fun reorderMovesItemAndKeepsActive() {
		val layout = threeWorkspaces("a")

		assertEquals(listOf("b", "a", "c"), layout.withWorkspacesReordered(0, 1).workspaces.map { workspace -> workspace.id })
		assertEquals(listOf("b", "c", "a"), layout.withWorkspacesReordered(0, 2).workspaces.map { workspace -> workspace.id })
		assertEquals(listOf("c", "a", "b"), layout.withWorkspacesReordered(2, 0).workspaces.map { workspace -> workspace.id })
		assertEquals("a", layout.withWorkspacesReordered(0, 2).activeWorkspaceId)
	}

	/** Reordering with an out-of-range source index is a no-op. */
	@Test
	fun reorderOutOfRangeIsNoOp() {
		val layout = threeWorkspaces("a")

		assertSame(layout, layout.withWorkspacesReordered(5, 0))
	}

	/** Renaming sets only the target workspace's stored name. */
	@Test
	fun renameSetsOnlyTargetName() {
		val renamed = threeWorkspaces("a").withWorkspaceRenamed("b", "Faces")

		assertEquals("Faces", renamed.workspaces.first { workspace -> workspace.id == "b" }.name)
		assertNull(renamed.workspaces.first { workspace -> workspace.id == "a" }.name)
	}

	/** Renaming an unknown id is a no-op. */
	@Test
	fun renameUnknownIdIsNoOp() {
		val layout = threeWorkspaces("a")

		assertEquals(layout, layout.withWorkspaceRenamed("zzz", "Nope"))
	}

	/** activeWorkspace falls back to the first workspace when the active id is stale. */
	@Test
	fun activeWorkspaceFallsBackToFirstWhenIdIsStale() {
		val layout = threeWorkspaces("stale")

		assertEquals("a", layout.activeWorkspace()?.id)
		assertEquals(0, layout.activeIndex())
	}

	/** activeWorkspace is null only when there are no workspaces. */
	@Test
	fun activeWorkspaceIsNullWhenThereAreNoWorkspaces() {
		val empty = InterfaceLayout(activeWorkspaceId = "x", workspaces = emptyList())

		assertNull(empty.activeWorkspace())
	}
}