package at.vintagestory.modelcreator.ui.tree

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ElementTreeDropTest {
	/** Maps the top, middle, and bottom bands of a tree row to their drop modes. */
	@Test
	fun rowFractionSelectsTheDropMode() {
		assertEquals(TreeDropMode.BEFORE, treeDropModeForFraction(0.1f))
		assertEquals(TreeDropMode.ON, treeDropModeForFraction(0.25f))
		assertEquals(TreeDropMode.ON, treeDropModeForFraction(0.75f))
		assertEquals(TreeDropMode.AFTER, treeDropModeForFraction(0.9f))
	}

	/** Refuses the dragged element and every descendant as a drop target. */
	@Test
	fun descendantRowsRefuseTheDrop() {
		val parent = Element(name = ElementId("Parent"))
		val child = Element(name = ElementId("Child"))
		val sibling = Element(name = ElementId("Sibling"))
		val rows =
			listOf(
				TreeRow(parent, 0, "Root/Parent", null, 0),
				TreeRow(child, 1, "Root/Parent/Child", parent.name, 0, listOf(parent.name)),
				TreeRow(sibling, 0, "Root/Sibling", null, 1),
			)

		assertNull(
			resolveTreeDropTarget(
				rows = rows,
				sourceId = parent.name,
				sourceSubtreeIds = setOf(parent.name, child.name),
				targetRowKey = parent.name.value,
				fraction = 0.5f,
			),
		)
		assertNull(
			resolveTreeDropTarget(
				rows = rows,
				sourceId = parent.name,
				sourceSubtreeIds = setOf(parent.name, child.name),
				targetRowKey = child.name.value,
				fraction = 0.5f,
			),
		)
		assertEquals(
			TreeDropTarget(sibling.name, TreeDropMode.AFTER),
			resolveTreeDropTarget(
				rows = rows,
				sourceId = parent.name,
				sourceSubtreeIds = setOf(parent.name, child.name),
				targetRowKey = sibling.name.value,
				fraction = 0.9f,
			),
		)
	}
}