package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MultiSelectionAndGroupsTest {
	private val bodyId = ElementId("Body")
	private val armId = ElementId("Arm")
	private val legId = ElementId("Leg")
	private val headId = ElementId("Head")

	/**
	 * Builds a four-root document with an attachment point and a nested child for group and selection tests.
	 *
	 * @return EditorDocument The test document.
	 */
	private fun document(): EditorDocument =
		EditorDocument(
			rootElements =
				listOf(
					Element(
						name = bodyId,
						attachmentPoints = listOf(AttachmentPoint(code = AttachmentPointId("Neck"))),
					),
					Element(name = armId),
					Element(name = legId, children = listOf(Element(name = headId))),
				),
		)

	/**
	 * Verifies that selectElement maintains the multi-selection set and legacy selections normalize.
	 */
	@Test
	fun selectElementPopulatesTheMultiSelectionSet() {
		val session = EditorSession(document())

		assertTrue(session.selectElement(bodyId))
		assertEquals(bodyId, session.selection.selectedElementId)
		assertEquals(setOf(bodyId), session.selection.selectedElementIds)
		assertEquals(setOf(bodyId), session.selection.effectiveElementIds())
		assertTrue(session.selectElement(armId))
		assertEquals(armId, session.selection.selectedElementId)
		assertEquals(setOf(armId), session.selection.selectedElementIds)
		assertFalse(session.selectElement(armId))
		val legacy = EditorSelection(selectedElementId = bodyId)

		assertEquals(setOf(bodyId), legacy.effectiveElementIds())
		assertEquals(setOf(armId), legacy.copy(selectedElementIds = emptySet()).copy(selectedElementId = armId).effectiveElementIds())
		val withoutArmId = legacy.copy(selectedElementIds = setOf(bodyId, armId), selectedElementId = armId).deselectElement(armId)

		assertEquals(setOf(bodyId), withoutArmId.selectedElementIds)
		assertEquals(bodyId, withoutArmId.selectedElementId)
		assertTrue(session.selectElement(null))
		assertNull(session.selection.selectedElementId)
		assertTrue(session.selection.selectedElementIds.isEmpty())
	}

	/**
	 * Verifies that selectElements validates ids and active membership and updates face and attachment selections.
	 */
	@Test
	fun selectElementsValidatesIdsAndActive() {
		val session = EditorSession(document())

		assertTrue(session.selectAttachmentPoint(AttachmentPointId("Neck")))
		assertTrue(session.selectElements(setOf(bodyId, armId), active = armId))
		assertEquals(setOf(bodyId, armId), session.selection.selectedElementIds)
		assertEquals(armId, session.selection.selectedElementId)
		assertEquals(BlockFacing.NORTH, session.selection.selectedFace)
		assertNull(session.selection.selectedAttachmentPointId)
		assertFalse(session.selectElements(setOf(bodyId, ElementId("Ghost")), active = bodyId))
		assertFalse(session.selectElements(setOf(bodyId), active = armId))
		assertEquals(setOf(bodyId, armId), session.selection.selectedElementIds)
		assertTrue(session.selectFace(BlockFacing.EAST))
		assertTrue(session.selectElements(setOf(bodyId, armId), active = null))
		assertNull(session.selection.selectedElementId)
		assertNull(session.selection.selectedFace)
		assertEquals(setOf(bodyId, armId), session.selection.effectiveElementIds())
		assertFalse(session.selectElements(setOf(bodyId, armId), active = null))
	}

	/**
	 * Verifies that toggle, range click, and deselect follow the outliner click semantics.
	 */
	@Test
	fun toggleShiftClickAndDeselectFollowOutlinerSemantics() {
		val visibleOrder = listOf(bodyId, armId, legId, headId)
		val firstClick = selectionAfterClick(EditorSelection(), armId, visibleOrder, SelectionClickModifier.Replace)

		assertEquals(setOf(armId), firstClick.selectedElementIds)
		assertEquals(armId, firstClick.selectedElementId)
		val toggled = selectionAfterClick(firstClick, legId, visibleOrder, SelectionClickModifier.Toggle)

		assertEquals(setOf(armId, legId), toggled.selectedElementIds)
		assertEquals(legId, toggled.selectedElementId)
		val ranged = selectionAfterClick(toggled, bodyId, visibleOrder, SelectionClickModifier.Range)

		assertEquals(setOf(bodyId, armId, legId), ranged.selectedElementIds)
		assertEquals(bodyId, ranged.selectedElementId)
		val toggledOff = selectionAfterClick(toggled, legId, visibleOrder, SelectionClickModifier.Toggle)

		assertEquals(setOf(armId), toggledOff.selectedElementIds)
		assertEquals(armId, toggledOff.selectedElementId)
		val session = EditorSession(document())

		assertTrue(session.toggleElementSelection(bodyId))
		assertTrue(session.toggleElementSelection(armId))
		assertEquals(setOf(bodyId, armId), session.selection.selectedElementIds)
		assertEquals(armId, session.selection.selectedElementId)
		assertTrue(session.toggleElementSelection(armId))
		assertEquals(setOf(bodyId), session.selection.selectedElementIds)
		assertEquals(bodyId, session.selection.selectedElementId)
		assertTrue(session.extendElementSelection(legId, visibleOrder))
		assertEquals(setOf(bodyId, armId, legId), session.selection.selectedElementIds)
		assertEquals(legId, session.selection.selectedElementId)
		assertTrue(session.deselectElement(armId))
		assertEquals(setOf(bodyId, legId), session.selection.selectedElementIds)
		assertEquals(legId, session.selection.selectedElementId)
		assertFalse(session.deselectElement(armId))
		assertTrue(session.toggleElementSelection(bodyId))
		assertTrue(session.toggleElementSelection(legId))
		assertNull(session.selection.selectedElementId)
		assertTrue(session.selection.selectedElementIds.isEmpty())
	}

	/**
	 * Verifies that multi-element edits each record exactly one undo step.
	 */
	@Test
	fun multiSelectionOperationsAreOneHistoryStepEach() {
		val session = EditorSession(document())

		assertTrue(session.selectElements(setOf(bodyId, armId, legId)))
		assertTrue(session.setSelectedElementsVisible(false))
		assertFalse(assertNotNull(session.findElement(bodyId)).renderInEditor)
		assertFalse(assertNotNull(session.findElement(armId)).renderInEditor)
		assertFalse(assertNotNull(session.findElement(legId)).renderInEditor)
		assertEquals(setOf(bodyId, armId, legId, headId), session.document.hiddenElementIds())
		assertTrue(session.undo())
		assertTrue(assertNotNull(session.findElement(bodyId)).renderInEditor)
		assertTrue(session.selectElements(setOf(bodyId, armId)))
		assertTrue(session.moveSelectedElementsBy(1.0, 2.0, 3.0))
		assertEquals(1.0, assertNotNull(session.findElement(bodyId)).from.x, 1e-9)
		assertEquals(2.0, assertNotNull(session.findElement(bodyId)).from.y, 1e-9)
		assertEquals(1.0, assertNotNull(session.findElement(armId)).from.x, 1e-9)
		assertTrue(session.undo())
		assertEquals(0.0, assertNotNull(session.findElement(bodyId)).from.x, 1e-9)
		val registry = CommandRegistry.default()

		assertTrue(session.selectElements(setOf(bodyId, armId)))
		assertTrue(registry.dispatch(EditorCommandIds.moveUp, session))
		assertEquals(1.0, assertNotNull(session.findElement(bodyId)).from.y, 1e-9)
		assertEquals(1.0, assertNotNull(session.findElement(armId)).from.y, 1e-9)
		assertTrue(session.undo())
		assertEquals(0.0, assertNotNull(session.findElement(bodyId)).from.y, 1e-9)
		assertTrue(session.selectElements(setOf(bodyId, armId)))
		val duplicates = session.duplicateSelectedElements()

		assertEquals(2, duplicates.size)
		assertEquals(duplicates.toSet(), session.selection.selectedElementIds)
		assertEquals(duplicates.last(), session.selection.selectedElementId)
		assertNotNull(session.findElement(duplicates.first()))
		assertTrue(session.undo())
		assertNull(session.findElement(duplicates.first()))
		assertTrue(session.selectElements(setOf(bodyId, armId)))
		assertTrue(session.removeSelectedElements())
		assertNull(session.findElement(bodyId))
		assertNull(session.findElement(armId))
		assertNotNull(session.findElement(legId))
		assertTrue(session.selection.selectedElementIds.isEmpty())
		assertTrue(session.undo())
		assertNotNull(session.findElement(bodyId))
		assertNotNull(session.findElement(armId))
	}

	/**
	 * Verifies that renaming and removing elements maintain the multi-selection and group references.
	 */
	@Test
	fun renameAndRemoveCleanUpMultiSelectionAndGroups() {
		val groupId = GroupId("group-1")
		val initialDocument =
			document().copy(
				groups =
					listOf(
						ElementGroup(
							id = groupId,
							name = "Limbs",
							children = listOf(GroupChild.ElementRef(bodyId), GroupChild.ElementRef(armId)),
						),
					),
			)
		val session = EditorSession(initialDocument)

		assertTrue(session.selectElements(setOf(bodyId, armId), active = armId))
		assertTrue(session.renameElement(bodyId, ElementId("Body2")))
		assertEquals(setOf(ElementId("Body2"), armId), session.selection.selectedElementIds)
		assertEquals(armId, session.selection.selectedElementId)
		assertEquals(
			listOf(GroupChild.ElementRef(ElementId("Body2")), GroupChild.ElementRef(armId)),
			assertNotNull(session.findGroup(groupId)).children,
		)
		val duplicateArmId = assertNotNull(session.duplicateElement(armId))

		assertEquals(
			listOf(
				GroupChild.ElementRef(ElementId("Body2")),
				GroupChild.ElementRef(armId),
				GroupChild.ElementRef(duplicateArmId),
			),
			assertNotNull(session.findGroup(groupId)).children,
		)
		assertTrue(session.selectElements(setOf(ElementId("Body2"), armId), active = ElementId("Body2")))
		assertTrue(session.renameElement(ElementId("Body2"), ElementId("Body3")))
		assertEquals(setOf(ElementId("Body3"), armId), session.selection.selectedElementIds)
		assertEquals(ElementId("Body3"), session.selection.selectedElementId)
		assertTrue(session.removeElement(ElementId("Body3")))
		assertEquals(setOf(armId), session.selection.selectedElementIds)
		assertEquals(armId, session.selection.selectedElementId)
		assertTrue(session.removeElement(armId))
		assertTrue(session.selection.selectedElementIds.isEmpty())
		assertNull(session.selection.selectedElementId)
		assertEquals(listOf(GroupChild.ElementRef(duplicateArmId)), assertNotNull(session.findGroup(groupId)).children)
	}

	/**
	 * Verifies group creation, unique naming, rename, visibility, collapse, and tree projection helpers.
	 */
	@Test
	fun groupCreationNamingVisibilityAndProjection() {
		val session = EditorSession(document())
		val firstGroupId = session.addGroup()
		val secondGroupId = session.addGroup()
		val nestedGroupId = session.addGroup("Nested", parentGroupId = firstGroupId)

		assertEquals("Group", assertNotNull(session.findGroup(firstGroupId)).name)
		assertEquals("Group 2", assertNotNull(session.findGroup(secondGroupId)).name)
		assertEquals("Nested", assertNotNull(session.findGroup(nestedGroupId)).name)
		assertFalse(session.renameGroup(secondGroupId, "Group"))
		assertEquals("Group 2", assertNotNull(session.findGroup(secondGroupId)).name)
		assertFalse(session.renameGroup(secondGroupId, "   "))
		assertTrue(session.renameGroup(secondGroupId, "Extras"))
		assertEquals("Extras", assertNotNull(session.findGroup(secondGroupId)).name)
		assertTrue(session.moveElementIntoGroup(bodyId, firstGroupId))
		assertTrue(session.moveElementIntoGroup(armId, nestedGroupId))
		assertTrue(session.setGroupVisible(firstGroupId, false))
		assertFalse(session.setGroupVisible(firstGroupId, false))
		assertTrue(session.setGroupVisible(firstGroupId, true))
		assertTrue(session.setGroupVisible(firstGroupId, false))
		assertTrue(session.setGroupCollapsed(firstGroupId, true))
		assertFalse(session.findGroup(firstGroupId)?.visible ?: true)
		assertTrue(session.findGroup(firstGroupId)?.collapsed ?: false)
		assertEquals(setOf(bodyId, armId), session.document.hiddenElementIds())
		assertTrue(session.document.renderableRootElements().any { element -> element.name == legId })
		assertTrue(session.document.renderableRootElements().none { element -> element.name == bodyId })
		assertTrue(session.document.isElementHiddenByGroup(bodyId))
		assertTrue(session.document.isElementHiddenByGroup(armId))
		val projection = session.document.treeProjection()
		val firstGroupItem = projection.filterIsInstance<ElementTreeItem.GroupItem>().first { item -> item.group.id == firstGroupId }

		assertEquals(listOf(firstGroupId, secondGroupId), projection.filterIsInstance<ElementTreeItem.GroupItem>().map { item -> item.group.id })
		assertTrue(firstGroupItem.children.any { item -> item is ElementTreeItem.ElementItem && item.element.name == bodyId })
		val nestedGroupItem = firstGroupItem.children.filterIsInstance<ElementTreeItem.GroupItem>().single()

		assertEquals(nestedGroupId, nestedGroupItem.group.id)
		assertTrue(nestedGroupItem.children.any { item -> item is ElementTreeItem.ElementItem && item.element.name == armId })
		assertTrue(projection.filterIsInstance<ElementTreeItem.ElementItem>().any { item -> item.element.name == legId })
		assertTrue(projection.filterIsInstance<ElementTreeItem.ElementItem>().none { item -> item.element.name == bodyId })
	}

	/**
	 * Verifies moving, reordering, cycle guarding, detaching nested elements, ungrouping, and deleting groups.
	 */
	@Test
	fun groupMoveReorderCycleGuardUngroupAndDelete() {
		val session = EditorSession(document())
		val outerId = session.addGroup("Outer")
		val innerId = session.addGroup("Inner", parentGroupId = outerId)

		assertTrue(session.moveElementIntoGroup(bodyId, innerId))
		assertEquals(innerId, session.document.elementGroupId(bodyId))
		assertTrue(session.document.rootElements.any { element -> element.name == bodyId })
		assertTrue(session.moveElementIntoGroup(headId, innerId))
		val detachedHead = assertNotNull(session.findElement(headId))

		assertEquals(detachedHead.from, Vector3(0.0, 0.0, 0.0))
		assertTrue(session.document.rootElements.any { element -> element.name == headId })
		assertTrue(session.findElement(legId)?.children?.isEmpty() ?: false)
		assertFalse(session.moveGroup(outerId, innerId))
		assertFalse(session.moveGroup(innerId, innerId))
		assertTrue(session.moveGroup(innerId, null, 0))
		assertNull(session.document.groupParent(innerId))
		assertTrue(session.moveGroup(innerId, outerId, 0))
		assertEquals(outerId, session.document.groupParent(innerId))
		assertTrue(session.moveElementIntoGroup(legId, null, 0))
		assertEquals(legId, session.document.rootElements.first().name)
		assertTrue(session.ungroupGroup(innerId))
		assertEquals(outerId, session.document.elementGroupId(bodyId))
		assertEquals(outerId, session.document.elementGroupId(headId))
		val deleteGroupId = session.addGroup("Doomed")

		assertTrue(session.moveElementIntoGroup(bodyId, deleteGroupId))
		assertTrue(session.deleteGroup(deleteGroupId))
		assertNull(session.findGroup(deleteGroupId))
		assertNull(session.findElement(bodyId))
		assertTrue(session.undo())
		assertNotNull(session.findElement(bodyId))
		assertNotNull(session.findGroup(deleteGroupId))
	}

	/**
	 * Verifies grouping the current selection and nested detaching in one undo step.
	 */
	@Test
	fun groupSelectedElementsGroupsDocumentOrderAndDetachesNestedChildren() {
		val session = EditorSession(document())

		assertTrue(session.selectElements(setOf(headId, bodyId)))
		val groupId = assertNotNull(session.groupSelectedElements("Selected"))

		assertEquals("Selected", assertNotNull(session.findGroup(groupId)).name)
		assertEquals(
			listOf(GroupChild.ElementRef(bodyId), GroupChild.ElementRef(headId)),
			assertNotNull(session.findGroup(groupId)).children,
		)
		assertTrue(session.document.rootElements.any { element -> element.name == headId })
		assertTrue(session.findElement(legId)?.children?.isEmpty() ?: false)
		assertEquals(setOf(bodyId, headId), session.selection.selectedElementIds)
		assertTrue(session.undo())
		assertNull(session.findGroup(groupId))
		assertFalse(session.findElement(legId)?.children?.isEmpty() ?: true)
	}

	/**
	 * Verifies clearing the document removes group layers too.
	 */
	@Test
	fun clearRemovesGroupsAndElementRefs() {
		val session =
			EditorSession(
				document().copy(
					groups =
						listOf(
							ElementGroup(
								id = GroupId("group-1"),
								name = "Body",
								children = listOf(GroupChild.ElementRef(bodyId)),
							),
						),
				),
			)

		assertTrue(session.clear())
		assertTrue(session.document.groups.isEmpty())
		assertTrue(session.document.rootElements.isEmpty())
	}
}