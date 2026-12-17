package at.vintagestory.modelcreator.ui.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Owns the shell's workspace layout state and every operation that rewrites it: the area-tree
 * structural edits, the workspace CRUD behind the workspace commands and tab strip, and the import
 * paths.  Each write publishes the new layout through [onLayoutChange], the persistence hook, and a
 * write that disposes or re-homes the focused area subtree also bumps [structuralEditCount], which a
 * focus-reclaim effect watches.  Reorder and rename are exempt because a reorder is a pointer drag
 * that never holds focus and a rename ends in the inline editor's own close-time reclaim.
 *
 * @param InterfaceLayout initialLayout The layout the controller starts from.
 * @param Function onLayoutChange Called with every new layout the controller publishes.
 */
class WorkspaceLayoutController(
	initialLayout: InterfaceLayout,
	private val onLayoutChange: (InterfaceLayout) -> Unit = {},
) {
	/** The live layout every shell chrome piece renders from. */
	var layout: InterfaceLayout by mutableStateOf(initialLayout)
		private set

	/** Bumped on every focus-hazardous edit; the shell's refocus effect keys on it. */
	var structuralEditCount: Int by mutableStateOf(0)
		private set

	/**
	 * The workspace whose tab is being renamed in place, or null while none is.  Held beside the
	 * layout so the rename command can open the editor from a key press or menu as well as the tab
	 * strip can from a double-click.
	 */
	var renamingWorkspaceId: String? by mutableStateOf(null)
		private set

	/** Whether the active layout has more than one workspace and so allows a delete. */
	val canDelete: Boolean
		get() = layout.workspaces.size > 1

	/**
	 * Reports whether the workspace [workspaceId] exists and may be deleted.
	 *
	 * @param String workspaceId The workspace id to test.
	 * @return Boolean True when the workspace exists and more than one workspace remains.
	 */
	fun canDeleteWorkspace(workspaceId: String): Boolean =
		canDelete && layout.workspaces.any { workspace -> workspace.id == workspaceId }

	/**
	 * Publishes [newLayout]: swaps the live state, notifies the persistence hook, and bumps the
	 * structural counter when the edit can strand focus.
	 *
	 * @param InterfaceLayout newLayout The layout to publish.
	 * @param Boolean structural Whether the edit may have disposed the focused subtree.
	 */
	private fun publish(newLayout: InterfaceLayout, structural: Boolean) {
		layout = newLayout
		onLayoutChange(newLayout)

		if (structural) {
			structuralEditCount++
		}
	}

	/**
	 * Applies a structural edit to the active workspace's area tree and republishes the layout.
	 *
	 * @param AreaCommand command The structural edit.
	 */
	fun applyAreaCommand(command: AreaCommand) {
		val root = layout.activeWorkspace()?.root ?: return
		publish(layout.withActiveRoot(reduce(root, command)), structural = true)
	}

	/**
	 * Replaces the active workspace's root from a ratio drag or other tree update.
	 *
	 * @param AreaNode newRoot The updated tree.
	 */
	fun updateActiveRoot(newRoot: AreaNode) {
		publish(layout.withActiveRoot(newRoot), structural = false)
	}

	/**
	 * Activates the workspace [workspaceId], as a tab click does.
	 *
	 * @param String workspaceId The workspace to activate.
	 */
	fun setActiveWorkspace(workspaceId: String) {
		publish(layout.copy(activeWorkspaceId = workspaceId), structural = false)
	}

	/**
	 * Moves the active selection [delta] tabs along the strip, wrapping around either end.
	 *
	 * @param Int delta Tabs to move by; negative moves left.
	 */
	fun switchBy(delta: Int) {
		publish(layout.withActiveShiftedBy(delta), structural = true)
	}

	/**
	 * Appends a new single-viewport workspace named from [suggestedName], deduplicated, and
	 * activates it.
	 *
	 * @param String suggestedName The base name to deduplicate from.
	 */
	fun create(suggestedName: String) {
		val workspace =
			Workspace(
				id = newWorkspaceId(),
				root = LeafArea(newAreaId(), SpaceKind.Viewport),
				name = uniqueWorkspaceName(suggestedName, layout.workspaces),
			)
		publish(layout.withWorkspaceInserted(workspace, layout.workspaces.size, activate = true), structural = true)
	}

	/**
	 * Inserts a copy of [sourceId] after it, with fresh ids via [cloneAreaTree] and the deduplicated
	 * suggested name.
	 *
	 * @param String sourceId The workspace to copy.
	 * @param String suggestedName The name to deduplicate from.
	 */
	fun duplicate(sourceId: String, suggestedName: String) {
		val sourceIndex = layout.workspaces.indexOfFirst { workspace -> workspace.id == sourceId }

		if (sourceIndex < 0) {
			return
		}

		val source = layout.workspaces[sourceIndex]
		val copy =
			Workspace(
				id = newWorkspaceId(),
				root = cloneAreaTree(source.root),
				name = uniqueWorkspaceName(suggestedName, layout.workspaces),
			)
		publish(layout.withWorkspaceInserted(copy, sourceIndex + 1, activate = true), structural = true)
	}

	/**
	 * Removes [targetId], refused when it is the last workspace, and republishes the layout.  A
	 * rename in progress on that tab ends with it.
	 *
	 * @param String targetId The workspace to remove.
	 */
	fun delete(targetId: String) {
		if (renamingWorkspaceId == targetId) {
			renamingWorkspaceId = null
		}

		publish(layout.withWorkspaceRemoved(targetId), structural = true)
	}

	/**
	 * Moves the workspace at [fromIndex] to [toIndex] in tab order and republishes the layout.
	 *
	 * @param Int fromIndex The dragged tab's index.
	 * @param Int toIndex The destination index.
	 */
	fun reorder(fromIndex: Int, toIndex: Int) {
		publish(layout.withWorkspacesReordered(fromIndex, toIndex), structural = false)
	}

	/**
	 * Opens the in-place rename editor on [workspaceId]'s tab.  Nothing is renamed until the editor
	 * commits, and an id the layout does not hold is ignored.
	 *
	 * @param String workspaceId The workspace to rename.
	 */
	fun beginRename(workspaceId: String) {
		if (layout.workspaces.any { workspace -> workspace.id == workspaceId }) {
			renamingWorkspaceId = workspaceId
		}
	}

	/** Closes the in-place rename editor without renaming, as Escape or a blank name does. */
	fun cancelRename() {
		renamingWorkspaceId = null
	}

	/**
	 * Sets the display name of [workspaceId] from an inline rename, closes the editor, and republishes
	 * the layout.
	 *
	 * @param String workspaceId The workspace to rename.
	 * @param String newName The new display name.
	 */
	fun rename(workspaceId: String, newName: String) {
		renamingWorkspaceId = null
		publish(layout.withWorkspaceRenamed(workspaceId, newName), structural = false)
	}

	/**
	 * Resets the active workspace's area tree to its default: a built-in id ("modelling",
	 * "texturing", "animation") returns to its seeded tree, while a user-created workspace collapses
	 * to a single 3D viewport.  Only the active workspace is touched.
	 */
	fun resetActive() {
		val active = layout.activeWorkspace() ?: return
		// defaultLayout() mints fresh area ids on every call, so the built-in root is already collision-free.
		val builtinRoot = defaultLayout().workspaces.firstOrNull { workspace -> workspace.id == active.id }?.root
		val resetRoot = builtinRoot ?: LeafArea(newAreaId(), SpaceKind.Viewport)
		publish(layout.withActiveRoot(resetRoot), structural = true)
	}

	/**
	 * Appends [imported] as a fresh tab with fresh ids and a deduplicated name, and activates it.
	 *
	 * @param Workspace imported The parsed workspace to append.
	 * @param String fallbackName The base name used when the import carries none.
	 */
	fun appendImported(imported: Workspace, fallbackName: String) {
		val copy =
			Workspace(
				id = newWorkspaceId(),
				root = cloneAreaTree(imported.root),
				name = uniqueWorkspaceName(imported.name ?: fallbackName, layout.workspaces),
			)
		publish(layout.withWorkspaceInserted(copy, layout.workspaces.size, activate = true), structural = true)
	}

	/**
	 * Replaces the whole layout with [imported] in an import-overwrite.
	 *
	 * @param InterfaceLayout imported The parsed layout to apply.
	 */
	fun applyImported(imported: InterfaceLayout) {
		renamingWorkspaceId = null
		publish(imported, structural = true)
	}
}