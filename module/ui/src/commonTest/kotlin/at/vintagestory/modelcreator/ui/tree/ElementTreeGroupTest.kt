package at.vintagestory.modelcreator.ui.tree

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.ElementGroup
import at.vintagestory.modelcreator.edit.GroupChild
import at.vintagestory.modelcreator.edit.GroupId
import at.vintagestory.modelcreator.edit.elementGroupId
import at.vintagestory.modelcreator.edit.groupParent
import at.vintagestory.modelcreator.edit.rootGroups
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElementTreeGroupTest {
	/** Projects root groups before ungrouped roots, nesting nested groups and their element children in order. */
	@Test
	fun groupsProjectNestedChildrenAndUngroupedRootsInOrder() {
		val document = groupedDocument()
		val rows = buildVisibleTreeRows(document, emptySet())

		assertEquals(
			listOf("group:group-1", "group:group-2", "element:Hat", "element:Body", "element:Feet"),
			rows.map { row -> row.key },
		)
		assertEquals(listOf(0, 1, 2, 1, 0), rows.map { row -> row.depth })
		assertEquals(GroupId("group-1"), rows[1].parentGroupId)
		assertEquals(listOf(GroupId("group-1"), GroupId("group-2")), rows[1].groupPath)
		assertEquals(GroupId("group-2"), rows[2].parentGroupId)
		assertEquals(listOf(GroupId("group-1"), GroupId("group-2")), rows[2].groupPath)
		assertFalse(rows[2].hidden)
		assertNull(rows[4].parentGroupId)
	}

	/** Collapsed groups hide their children while hidden groups dim every descendant row. */
	@Test
	fun collapsedAndHiddenGroupsAffectDescendantRows() {
		val collapsed =
			groupedDocument().copy(
				groups =
					listOf(
						ElementGroup(
							id = GroupId("group-1"),
							name = "Character",
							collapsed = true,
							children = listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("Body"))),
						),
						accessoriesGroup(),
					),
			)
		val collapsedRows = buildVisibleTreeRows(collapsed, emptySet())

		assertEquals(listOf("group:group-1", "element:Feet"), collapsedRows.map { row -> row.key })
		assertTrue(collapsedRows.first().collapsed)

		val hiddenDocument =
			groupedDocument().copy(
				groups =
					listOf(
						ElementGroup(
							id = GroupId("group-1"),
							name = "Character",
							visible = false,
							children = listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("Body"))),
						),
						accessoriesGroup(),
					),
			)
		val hiddenRows = buildVisibleTreeRows(hiddenDocument, emptySet())

		assertTrue(hiddenRows.first { row -> row.key == "group:group-1" }.hidden)
		assertTrue(hiddenRows.first { row -> row.key == "group:group-2" }.hidden)
		assertTrue(hiddenRows.first { row -> row.key == "element:Hat" }.hidden)
		assertTrue(hiddenRows.first { row -> row.key == "element:Body" }.hidden)
		assertFalse(hiddenRows.first { row -> row.key == "element:Feet" }.hidden)
	}

	/** A group name filter keeps matching descendants and their ancestors while forcing branches open. */
	@Test
	fun filterKeepsAncestorsAndExpandsCollapsedBranches() {
		val collapsed =
			groupedDocument().copy(
				groups =
					listOf(
						ElementGroup(
							id = GroupId("group-1"),
							name = "Character",
							collapsed = true,
							children = listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("Body"))),
						),
						accessoriesGroup().copy(collapsed = true),
					),
			)
		val rows = buildVisibleTreeRows(collapsed, emptySet(), filterQuery = "hat")

		assertEquals(listOf("group:group-1", "group:group-2", "element:Hat"), rows.map { row -> row.key })
		assertFalse(rows.first().collapsed)
		assertFalse(rows[1].collapsed)
	}

	/** Dragging a group into its own descendant is refused and groups over elements resolve before or after. */
	@Test
	fun groupDropResolutionRejectsCycles() {
		val document = groupedDocument()
		val rows = buildVisibleTreeRows(document, emptySet())

		assertNull(
			resolveTreeDragDropTarget(
				rows = rows,
				document = document,
				dragged = TreeDragPayload.GroupDragPayload(GroupId("group-1"), "Character"),
				targetRowKey = "group:group-2",
				fraction = 0.5f,
			),
		)

		val intoParent =
			resolveTreeDragDropTarget(
				rows = rows,
				document = document,
				dragged = TreeDragPayload.GroupDragPayload(GroupId("group-2"), "Accessories"),
				targetRowKey = "group:group-1",
				fraction = 0.5f,
			)

		assertEquals(TreeDragDropTarget("group:group-1", TreeDropMode.ON), intoParent)

		val overElement =
			resolveTreeDragDropTarget(
				rows = rows,
				document = document,
				dragged = TreeDragPayload.GroupDragPayload(GroupId("group-1"), "Character"),
				targetRowKey = "element:Feet",
				fraction = 0.8f,
			)

		assertEquals(TreeDragDropTarget("element:Feet", TreeDropMode.AFTER), overElement)
	}

	/** Dropping an element onto a group moves it into the group and a root drop ungroups it again. */
	@Test
	fun elementDropOntoGroupAndRootDropUpdateGroupMembership() {
		val document = groupedDocument()
		val session = EditorSession(document)
		val rows = buildVisibleTreeRows(session.document, emptySet())
		val dragged = TreeDragPayload.ElementDragPayload(ElementId("Body"))
		val intoGroup =
			resolveTreeDragDropTarget(
				rows = rows,
				document = session.document,
				dragged = dragged,
				targetRowKey = "group:group-2",
				fraction = 0.5f,
			)

		val moved =
			applyTreeDragDrop(
				session = session,
				dragged = dragged,
				target = intoGroup!!,
				rows = rows,
				repositionWhenReparented = false,
			)

		assertTrue(moved)
		assertEquals(GroupId("group-2"), session.document.elementGroupId(ElementId("Body")))
		assertEquals(setOf(ElementId("Body")), session.selection.effectiveElementIds())

		val rootTarget = TreeDragDropTarget(TREE_ROOT_DROP_KEY, TreeDropMode.ON)
		val ungrouped =
			applyTreeDragDrop(
				session = session,
				dragged = dragged,
				target = rootTarget,
				rows = buildVisibleTreeRows(session.document, emptySet()),
				repositionWhenReparented = false,
			)

		assertTrue(ungrouped)
		assertNull(session.document.elementGroupId(ElementId("Body")))
	}

	/** Dropping a group onto another nests it, and before/after reorders root groups. */
	@Test
	fun groupDropMovesNestedAndReordersRootGroups() {
		val document =
			EditorDocument(
				rootElements = listOf(Element(name = ElementId("Cube"))),
				groups =
					listOf(
						ElementGroup(id = GroupId("group-1"), name = "First"),
						ElementGroup(id = GroupId("group-2"), name = "Second"),
					),
			)
		val session = EditorSession(document)
		val rows = buildVisibleTreeRows(session.document, emptySet())
		val second = TreeDragPayload.GroupDragPayload(GroupId("group-2"), "Second")
		val intoFirst =
			resolveTreeDragDropTarget(
				rows = rows,
				document = session.document,
				dragged = second,
				targetRowKey = "group:group-1",
				fraction = 0.5f,
			)!!

		assertTrue(applyTreeDragDrop(session, second, intoFirst, rows, repositionWhenReparented = false))
		assertEquals(GroupId("group-1"), session.document.groupParent(GroupId("group-2")))

		val nestedRows = buildVisibleTreeRows(session.document, emptySet())
		val rootTarget = TreeDragDropTarget(TREE_ROOT_DROP_KEY, TreeDropMode.ON)

		assertTrue(applyTreeDragDrop(session, second, rootTarget, nestedRows, repositionWhenReparented = false))
		assertNull(session.document.groupParent(GroupId("group-2")))
		assertEquals(listOf(GroupId("group-1"), GroupId("group-2")), session.document.rootGroups().map { group -> group.id })

		val rootRows = buildVisibleTreeRows(session.document, emptySet())
		val beforeFirst =
			resolveTreeDragDropTarget(
				rows = rootRows,
				document = session.document,
				dragged = second,
				targetRowKey = "group:group-1",
				fraction = 0.1f,
			)!!

		assertTrue(applyTreeDragDrop(session, second, beforeFirst, rootRows, repositionWhenReparented = false))
		assertEquals(listOf(GroupId("group-2"), GroupId("group-1")), session.document.rootGroups().map { group -> group.id })
	}

	/**
	 * Builds a document with a nested group holding two elements and one ungrouped root.
	 *
	 * @return EditorDocument The grouped test document.
	 */
	private fun groupedDocument(): EditorDocument =
		EditorDocument(
			rootElements =
				listOf(
					Element(name = ElementId("Feet")),
					Element(name = ElementId("Body")),
					Element(name = ElementId("Hat")),
				),
			groups =
				listOf(
					ElementGroup(
						id = GroupId("group-1"),
						name = "Character",
						children = listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("Body"))),
					),
					accessoriesGroup(),
				),
		)

	/**
	 * Builds the nested accessories group holding the hat element.
	 *
	 * @return ElementGroup The nested accessories group.
	 */
	private fun accessoriesGroup(): ElementGroup =
		ElementGroup(
			id = GroupId("group-2"),
			name = "Accessories",
			children = listOf(GroupChild.ElementRef(ElementId("Hat"))),
		)
}