package at.vintagestory.modelcreator.ui.tree

import at.vintagestory.modelcreator.edit.findElementInTree
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ElementTreeMoveTest {
	/** Compensates the child position when the reparent setting is enabled. */
	@Test
	fun aReparentedChildKeepsItsWorldPositionWhenEnabled() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(2.0, 3.0, 4.0),
				to = Vector3(10.0, 13.0, 14.0),
			)
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(5.0, 6.0, 7.0),
				to = Vector3(7.0, 8.0, 9.0),
			)
		val moved =
			moveElementInForest(
				rootElements = listOf(parent, child),
				sourceId = child.name,
				targetParentId = parent.name,
				targetIndex = 0,
				repositionWhenReparented = true,
			)
		val movedChild = assertNotNull(moved?.findElementInTree(child.name))

		assertEquals(3.0, movedChild.from.x, 0.0001)
		assertEquals(3.0, movedChild.from.y, 0.0001)
		assertEquals(3.0, movedChild.from.z, 0.0001)
	}

	/** Leaves the child coordinates untouched when the reparent setting is disabled. */
	@Test
	fun aReparentedChildKeepsItsLocalPositionWhenDisabled() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(2.0, 3.0, 4.0),
				to = Vector3(10.0, 13.0, 14.0),
			)
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(5.0, 6.0, 7.0),
				to = Vector3(7.0, 8.0, 9.0),
			)
		val moved =
			moveElementInForest(
				rootElements = listOf(parent, child),
				sourceId = child.name,
				targetParentId = parent.name,
				targetIndex = 0,
				repositionWhenReparented = false,
			)
		val movedChild = assertNotNull(moved?.findElementInTree(child.name))

		assertEquals(5.0, movedChild.from.x, 0.0001)
		assertEquals(6.0, movedChild.from.y, 0.0001)
		assertEquals(7.0, movedChild.from.z, 0.0001)
	}
}