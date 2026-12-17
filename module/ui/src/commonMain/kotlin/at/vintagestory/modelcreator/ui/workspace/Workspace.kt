package at.vintagestory.modelcreator.ui.workspace

import kotlinx.serialization.Serializable

/**
 * One workspace: a named, top-level tab holding an independent area tree.  The [id] is a stable,
 * locale-free identity.  Built-in workspaces use known ids ("modelling", "texturing", "animation")
 * that the tab strip resolves to localized titles, so the persisted layout never bakes in a display
 * language.
 *
 * @property String id The stable workspace identity, also the title-resolution key for built-ins.
 * @property AreaNode root The root of this workspace's area tree.
 * @property String? name The user-supplied display name, or null for a built-in whose title is
 *   resolved from [id].  User-created and duplicated workspaces carry a literal name shown verbatim.
 */
@Serializable
data class Workspace(
	val id: String,
	val root: AreaNode,
	val name: String? = null,
)

/**
 * The whole persisted interface layout: which workspace is active and the ordered set of workspaces.
 * Serialized as one JSON string under the workspaceLayout settings key.  An empty [workspaces] list
 * is the "no layout yet, seed defaults" signal.
 *
 * @property String activeWorkspaceId The id of the workspace currently shown.
 * @property List<Workspace> workspaces The workspaces, in tab order.
 */
@Serializable
data class InterfaceLayout(
	val activeWorkspaceId: String,
	val workspaces: List<Workspace>,
) {
	/**
	 * The active workspace, or the first one if the active id no longer resolves, or null only when
	 * there are no workspaces at all.
	 *
	 * @return Workspace? The workspace to display.
	 */
	fun activeWorkspace(): Workspace? = workspaces.firstOrNull { workspace -> workspace.id == activeWorkspaceId } ?: workspaces.firstOrNull()

	/**
	 * Returns a copy with the active workspace's root replaced, the update path for tree edits such as
	 * ratio drags, splits and closes.
	 *
	 * @param AreaNode newRoot The replacement root for the active workspace.
	 * @return InterfaceLayout The updated layout, unchanged when there is no active workspace.
	 */
	fun withActiveRoot(newRoot: AreaNode): InterfaceLayout {
		val active = activeWorkspace() ?: return this

		return copy(workspaces = workspaces.map { workspace -> if (workspace.id == active.id) workspace.copy(root = newRoot) else workspace })
	}

	/**
	 * The index of the active workspace in tab order, or 0 when its id no longer resolves.
	 *
	 * @return Int The active workspace's index, 0 when empty or stale.
	 */
	fun activeIndex(): Int = workspaces.indexOfFirst { workspace -> workspace.id == activeWorkspaceId }.coerceAtLeast(0)

	/**
	 * Moves the active selection [delta] tabs along the strip, wrapping around either end.  A no-op
	 * when there are no workspaces.
	 *
	 * @param Int delta How many tabs to move; negative moves leftward.
	 * @return InterfaceLayout The layout with the active id shifted.
	 */
	fun withActiveShiftedBy(delta: Int): InterfaceLayout {
		if (workspaces.isEmpty()) {
			return this
		}

		val count = workspaces.size
		// Kotlin's % can yield a negative result for a leftward delta; the extra + count and second % fold it back.
		val shiftedIndex = ((activeIndex() + delta) % count + count) % count

		return copy(activeWorkspaceId = workspaces[shiftedIndex].id)
	}

	/**
	 * Inserts [workspace] at [atIndex], clamped into range, optionally making it the active tab.
	 *
	 * @param Workspace workspace The workspace to insert.
	 * @param Int atIndex The target index, clamped to 0 through size.
	 * @param Boolean activate Whether to switch the active tab to the inserted workspace.
	 * @return InterfaceLayout The layout with the workspace inserted.
	 */
	fun withWorkspaceInserted(workspace: Workspace, atIndex: Int, activate: Boolean): InterfaceLayout {
		val updated = workspaces.toMutableList()
		updated.add(atIndex.coerceIn(0, updated.size), workspace)

		return copy(
			workspaces = updated,
			activeWorkspaceId = if (activate) workspace.id else activeWorkspaceId,
		)
	}

	/**
	 * Removes the workspace with [id].  Refuses to remove the last workspace, since the strip never
	 * goes empty.  When the removed workspace was active, moves the active selection to the tab that
	 * slides into its slot or the new last tab.
	 *
	 * @param String id The workspace id to remove.
	 * @return InterfaceLayout The layout with the workspace removed, unchanged when last or absent.
	 */
	fun withWorkspaceRemoved(id: String): InterfaceLayout {
		if (workspaces.size <= 1) {
			return this
		}

		val removedIndex = workspaces.indexOfFirst { workspace -> workspace.id == id }

		if (removedIndex < 0) {
			return this
		}

		val remaining = workspaces.filterNot { workspace -> workspace.id == id }
		val nextActiveId =
			if (activeWorkspaceId == id) {
				remaining[removedIndex.coerceAtMost(remaining.size - 1)].id
			} else {
				activeWorkspaceId
			}

		return copy(workspaces = remaining, activeWorkspaceId = nextActiveId)
	}

	/**
	 * Moves the workspace at [fromIndex] so it ends up at [toIndex] in tab order, leaving the active
	 * selection unchanged.
	 *
	 * @param Int fromIndex The current index of the workspace to move.
	 * @param Int toIndex The destination index in the final ordering.
	 * @return InterfaceLayout The reordered layout, unchanged when fromIndex is out of range.
	 */
	fun withWorkspacesReordered(fromIndex: Int, toIndex: Int): InterfaceLayout {
		if (fromIndex !in workspaces.indices) {
			return this
		}

		val updated = workspaces.toMutableList()
		val moved = updated.removeAt(fromIndex)
		updated.add(toIndex.coerceIn(0, updated.size), moved)

		return copy(workspaces = updated)
	}

	/**
	 * Sets the display [name] of the workspace with [id], shown verbatim and overriding any built-in
	 * localized title.  A no-op when no workspace has that id.  The caller rejects blank names.
	 *
	 * @param String id The workspace id to rename.
	 * @param String name The new display name.
	 * @return InterfaceLayout The layout with the workspace renamed.
	 */
	fun withWorkspaceRenamed(id: String, name: String): InterfaceLayout =
		copy(workspaces = workspaces.map { workspace -> if (workspace.id == id) workspace.copy(name = name) else workspace })
}