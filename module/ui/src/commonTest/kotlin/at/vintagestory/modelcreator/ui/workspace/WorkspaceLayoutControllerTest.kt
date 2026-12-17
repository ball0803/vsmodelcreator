package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the layout controller's area edits, workspace CRUD, rename flow, reset, and import paths. */
class WorkspaceLayoutControllerTest {
	/** Builds a controller over initial and collects every published layout. */
	private fun fixture(initial: InterfaceLayout = defaultLayout()): Pair<WorkspaceLayoutController, MutableList<InterfaceLayout>> {
		val published = mutableListOf<InterfaceLayout>()

		return WorkspaceLayoutController(initial) { layout -> published.add(layout) } to published
	}

	/** A single-viewport workspace fixture with the given id, name, and space. */
	private fun workspace(id: String, name: String? = null, space: SpaceKind = SpaceKind.Viewport): Workspace =
		Workspace(id = id, root = LeafArea("leaf-$id", space), name = name)

	/** The first leaf in tree order, reached down leading children. */
	private fun firstLeaf(node: AreaNode): LeafArea =
		when (node) {
			is LeafArea -> node
			is SplitNode -> firstLeaf(node.first)
		}

	/** Applies a structural command and publishes the new active root. */
	@Test
	fun applyAreaCommandSplitsActiveRootAndPublishes() {
		val initial = InterfaceLayout("only", listOf(Workspace("only", LeafArea("target", SpaceKind.Viewport))))
		val (controller, published) = fixture(initial)

		controller.applyAreaCommand(AreaCommand.SplitArea("target", SplitOrientation.Vertical, 0.4f))

		val newRoot = assertIs<SplitNode>(controller.layout.activeWorkspace()?.root)

		assertEquals("target", assertIs<LeafArea>(newRoot.first).id)
		assertEquals(0.4f, newRoot.ratio)
		assertEquals(1, published.size)
		assertEquals(controller.layout, published.single())
		assertEquals(1, controller.structuralEditCount)
	}

	/** Replacing the active root from a ratio drag does not bump the structural edit counter. */
	@Test
	fun updateActiveRootPublishesWithoutBumpingStructuralEditCount() {
		val (controller, published) = fixture()
		val replacement = LeafArea("fresh-area", SpaceKind.Textures)

		controller.updateActiveRoot(replacement)

		assertEquals(replacement, controller.layout.activeWorkspace()?.root)
		assertEquals(1, published.size)
		assertEquals(controller.layout, published.single())
		assertEquals(0, controller.structuralEditCount)
	}

	/** Selecting a tab and stepping by delta update the active workspace and structural counter. */
	@Test
	fun setActiveWorkspaceAndSwitchByMoveThroughTabs() {
		val (controller, published) = fixture()

		controller.setActiveWorkspace("texturing")
		assertEquals("texturing", controller.layout.activeWorkspaceId)
		assertEquals(0, controller.structuralEditCount)

		controller.switchBy(1)
		assertEquals("animation", controller.layout.activeWorkspaceId)
		assertEquals(1, controller.structuralEditCount)

		controller.switchBy(1)
		assertEquals("modelling", controller.layout.activeWorkspaceId)
		assertEquals(2, controller.structuralEditCount)
		assertEquals(3, published.size)
	}

	/** Creating a workspace appends a single-viewport workspace with a deduplicated name and activates it. */
	@Test
	fun createAppendsDedupedViewportWorkspaceAndActivates() {
		val initial = InterfaceLayout("user", listOf(workspace("user", name = "Workspace")))
		val (controller, published) = fixture(initial)

		controller.create("Workspace")

		val created = controller.layout.workspaces.last()

		assertEquals(2, controller.layout.workspaces.size)
		assertNotEquals("user", created.id)
		assertEquals("Workspace 2", created.name)
		assertEquals(SpaceKind.Viewport, assertIs<LeafArea>(created.root).space)
		assertEquals(created.id, controller.layout.activeWorkspaceId)
		assertEquals(1, published.size)
		assertEquals(1, controller.structuralEditCount)
	}

	/** Repeated creates with the same suggested name keep deduplicating. */
	@Test
	fun repeatedCreatesDeduplicateNames() {
		val initial = InterfaceLayout("only", listOf(workspace("only", name = "Custom")))
		val (controller, _) = fixture(initial)

		controller.create("Custom")
		controller.create("Custom")

		assertEquals(listOf("Custom", "Custom 2", "Custom 3"), controller.layout.workspaces.map { workspace -> workspace.name })
	}

	/** Duplicating inserts the copy after its source with fresh ids and activates it. */
	@Test
	fun duplicateInsertsCopyAfterSourceWithFreshIdsAndActivates() {
		val (controller, published) = fixture()
		val source = controller.layout.workspaces.first { workspace -> workspace.id == "modelling" }
		val sourceLeafIds = source.root.leafAreaIds()

		controller.duplicate("modelling", "Modelling Copy")

		val ids = controller.layout.workspaces.map { workspace -> workspace.id }
		val copy = controller.layout.workspaces[1]

		assertEquals("modelling", ids.first())
		assertEquals(listOf("modelling", copy.id, "texturing", "animation"), ids)
		assertEquals("Modelling Copy", copy.name)
		assertEquals(copy.id, controller.layout.activeWorkspaceId)
		assertTrue(copy.root.leafAreaIds().none { id -> id in sourceLeafIds }, "the copy must not reuse leaf ids")
		assertEquals(sourceLeafIds.size, copy.root.leafAreaIds().size)
		assertEquals(1, published.size)
		assertEquals(1, controller.structuralEditCount)
	}

	/** Duplicating an unknown source is a no-op. */
	@Test
	fun duplicateUnknownSourceIsNoOp() {
		val (controller, published) = fixture()
		val originalLayout = controller.layout

		controller.duplicate("zzz", "Copy")

		assertEquals(originalLayout, controller.layout)
		assertTrue(published.isEmpty())
		assertEquals(0, controller.structuralEditCount)
	}

	/** Deleting removes the workspace and ends a rename in progress on that same tab. */
	@Test
	fun deleteRemovesWorkspaceAndClearsItsRename() {
		val (controller, published) = fixture()

		controller.beginRename("texturing")
		controller.delete("texturing")

		assertEquals(listOf("modelling", "animation"), controller.layout.workspaces.map { workspace -> workspace.id })
		assertNull(controller.renamingWorkspaceId)
		assertEquals(1, published.size)
		assertEquals(1, controller.structuralEditCount)
	}

	/** Deleting another workspace leaves the rename in progress untouched. */
	@Test
	fun deleteKeepsAnotherWorkspacesRename() {
		val (controller, _) = fixture()

		controller.beginRename("modelling")
		controller.delete("animation")

		assertEquals("modelling", controller.renamingWorkspaceId)
	}

	/** Deleting the last workspace is refused and canDelete turns false. */
	@Test
	fun deleteLastWorkspaceIsRefused() {
		val initial = InterfaceLayout("only", listOf(workspace("only")))
		val (controller, _) = fixture(initial)

		assertFalse(controller.canDelete)
		assertFalse(controller.canDeleteWorkspace("only"))

		controller.delete("only")

		assertEquals(initial, controller.layout)
		assertFalse(controller.canDelete)
	}

	/** canDelete reflects both workspace count and whether a named workspace exists. */
	@Test
	fun canDeleteReflectsWorkspaceCountAndExistence() {
		val (controller, _) = fixture()

		assertTrue(controller.canDelete)
		assertTrue(controller.canDeleteWorkspace("modelling"))
		assertFalse(controller.canDeleteWorkspace("missing"))

		controller.delete("texturing")
		controller.delete("animation")

		assertFalse(controller.canDelete)
		assertFalse(controller.canDeleteWorkspace("modelling"))
	}

	/** Reordering moves tabs without bumping the structural edit counter or switching active. */
	@Test
	fun reorderMovesTabWithoutBumpingStructuralEditCount() {
		val (controller, published) = fixture()

		controller.reorder(0, 2)

		assertEquals(listOf("texturing", "animation", "modelling"), controller.layout.workspaces.map { workspace -> workspace.id })
		assertEquals("modelling", controller.layout.activeWorkspaceId)
		assertEquals(1, published.size)
		assertEquals(0, controller.structuralEditCount)
	}

	/** The rename flow ignores unknown targets, cancels without change, and commits through rename. */
	@Test
	fun renameFlowBeginsValidatesCancelsAndCommits() {
		val (controller, published) = fixture()

		controller.beginRename("missing")
		assertNull(controller.renamingWorkspaceId)

		controller.beginRename("texturing")
		assertEquals("texturing", controller.renamingWorkspaceId)

		controller.cancelRename()
		assertNull(controller.renamingWorkspaceId)
		assertTrue(published.isEmpty())

		controller.beginRename("texturing")
		controller.rename("texturing", "Texturing Pro")

		assertNull(controller.renamingWorkspaceId)
		assertEquals("Texturing Pro", controller.layout.workspaces.first { workspace -> workspace.id == "texturing" }.name)
		assertEquals(1, published.size)
		assertEquals(0, controller.structuralEditCount)
	}

	/** Resetting a built-in restores its seeded shape with freshly minted area ids. */
	@Test
	fun resetActiveRestoresBuiltInShapeWithFreshIds() {
		val (controller, _) = fixture()
		val seededIds = controller.layout.activeWorkspace()?.root?.leafAreaIds().orEmpty()

		controller.updateActiveRoot(LeafArea("custom", SpaceKind.Keyframes))
		controller.resetActive()

		val resetRoot = controller.layout.activeWorkspace()?.root

		assertIs<SplitNode>(resetRoot)
		assertTrue(resetRoot.leafAreaIds().none { id -> id in seededIds }, "the reset root must mint fresh ids")
		assertEquals(5, resetRoot.leafAreaIds().size)
		assertEquals(1, controller.structuralEditCount)
	}

	/** Resetting a renamed built-in still keys on its stable id and restores the built-in shape. */
	@Test
	fun resetActiveOnRenamedBuiltInUsesItsBuiltInShape() {
		val (controller, _) = fixture()

		controller.rename("modelling", "My Modelling")
		controller.updateActiveRoot(LeafArea("custom", SpaceKind.Keyframes))
		controller.resetActive()

		assertIs<SplitNode>(controller.layout.activeWorkspace()?.root)
		assertEquals("My Modelling", controller.layout.activeWorkspace()?.name)
	}

	/** Resetting a user workspace collapses it to a single viewport while keeping its name. */
	@Test
	fun resetActiveOnUserWorkspaceCollapsesToSingleViewport() {
		val (controller, _) = fixture()

		controller.create("Custom")
		val createdId = controller.layout.activeWorkspaceId
		val createdLeafId = firstLeaf(controller.layout.activeWorkspace()?.root ?: error("Expected a workspace")).id

		controller.applyAreaCommand(AreaCommand.SplitArea(createdLeafId, SplitOrientation.Vertical))
		controller.resetActive()

		val root = assertIs<LeafArea>(controller.layout.activeWorkspace()?.root)

		assertEquals(createdId, controller.layout.activeWorkspaceId)
		assertEquals("Custom", controller.layout.activeWorkspace()?.name)
		assertEquals(SpaceKind.Viewport, root.space)
		assertNotEquals(createdLeafId, root.id)
	}

	/** Appending an imported workspace mints fresh ids, dedupes its name, appends it, and activates it. */
	@Test
	fun appendImportedMintsFreshIdsDedupesNameAndActivates() {
		val initial = InterfaceLayout("user", listOf(workspace("user", name = "Workspace")))
		val (controller, published) = fixture(initial)
		val imported =
			Workspace(
				id = "imported",
				root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("imported-a", SpaceKind.Viewport), LeafArea("imported-b", SpaceKind.Keyframes)),
				name = "Workspace",
			)

		controller.appendImported(imported, "Imported")

		val appended = controller.layout.workspaces.last()

		assertEquals(2, controller.layout.workspaces.size)
		assertNotEquals("imported", appended.id)
		assertEquals("Workspace 2", appended.name)
		assertEquals(appended.id, controller.layout.activeWorkspaceId)
		assertTrue(appended.root.leafAreaIds().none { id -> id in imported.root.leafAreaIds() })
		assertEquals(1, published.size)
		assertEquals(1, controller.structuralEditCount)
	}

	/** Appending an import with no stored name uses the fallback base name. */
	@Test
	fun appendImportedUsesFallbackNameWhenImportHasNone() {
		val (controller, _) = fixture()

		controller.appendImported(Workspace(id = "imported", root = LeafArea("leaf", SpaceKind.Viewport), name = null), "Imported")

		assertEquals("Imported", controller.layout.workspaces.last().name)
	}

	/** Applying an imported layout replaces the whole layout and clears any active rename. */
	@Test
	fun applyImportedReplacesWholeLayoutAndClearsRename() {
		val (controller, published) = fixture()
		val imported = InterfaceLayout("new", listOf(Workspace("new", LeafArea("fresh", SpaceKind.Keyframes), name = "Imported")))

		controller.beginRename("texturing")
		controller.applyImported(imported)

		assertEquals(imported, controller.layout)
		assertNull(controller.renamingWorkspaceId)
		assertEquals(1, published.size)
		assertEquals(imported, published.single())
		assertEquals(1, controller.structuralEditCount)
	}
}