package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportBoxSelectionTest {
	private fun camera(): Camera =
		Camera(fov = 90.0, aspect = 1.0, near = 0.3, far = 1000.0).apply {
			rx = 0.0
			z = -20.0
		}

	private fun cube(id: String, fromX: Double, fromY: Double, fromZ: Double): Element =
		Element(
			name = ElementId(id),
			from = Vector3(fromX, fromY, fromZ),
			to = Vector3(fromX + 2.0, fromY + 2.0, fromZ + 2.0),
		)

	/**
	 * Box rectangles normalize drag direction and test containment and intersection inclusively.
	 */
	@Test
	fun boxRectNormalizesDragDirectionAndTestsOverlap() {
		val rect = boxSelectionRect(ScreenPosition(80.0, 70.0), ScreenPosition(20.0, 10.0))

		assertEquals(20.0, rect.minimumX, 1e-9)
		assertEquals(10.0, rect.minimumY, 1e-9)
		assertEquals(80.0, rect.maximumX, 1e-9)
		assertEquals(70.0, rect.maximumY, 1e-9)
		assertTrue(rect.contains(20.0, 10.0))
		assertTrue(rect.contains(50.0, 40.0))
		assertTrue(!rect.contains(90.0, 40.0))
		assertTrue(rect.intersects(BoxSelectionRect(70.0, 60.0, 100.0, 100.0)))
		assertTrue(!rect.intersects(BoxSelectionRect(90.0, 90.0, 100.0, 100.0)))
	}

	/**
	 * Projected bounds intersect a box and select the element, while an outside box excludes it.
	 */
	@Test
	fun elementsInBoxSelectsIntersectingBoundsAndExcludesOutsideElements() {
		val camera = camera()
		val left = cube("Left", -1.0, -1.0, 0.0)
		val right = cube("Right", 16.0, -1.0, 0.0)
		val roots = listOf(left, right)
		val leftBounds = assertNotNull(projectElementBounds(camera, 100, 100, roots, left))
		val rightBounds = assertNotNull(projectElementBounds(camera, 100, 100, roots, right))
		val leftCenter = ScreenPosition(leftBounds.centerX, leftBounds.centerY)
		val centerBox = boxSelectionRect(ScreenPosition(leftCenter.x - 1.0, leftCenter.y - 1.0), ScreenPosition(leftCenter.x + 1.0, leftCenter.y + 1.0))
		val hits = elementsInBoxSelection(camera, 100, 100, roots, centerBox)

		assertEquals(listOf(ElementId("Left")), hits)
		val edgeBox =
			BoxSelectionRect(
				leftBounds.minimumX - 2.0,
				leftBounds.minimumY - 2.0,
				leftBounds.minimumX + 1.0,
				leftBounds.minimumY + 1.0,
			)

		assertTrue(ElementId("Left") in elementsInBoxSelection(camera, 100, 100, roots, edgeBox))
		val outsideBox =
			BoxSelectionRect(
				rightBounds.maximumX + 20.0,
				rightBounds.maximumY + 20.0,
				rightBounds.maximumX + 40.0,
				rightBounds.maximumY + 40.0,
			)

		assertTrue(elementsInBoxSelection(camera, 100, 100, roots, outsideBox).isEmpty())
	}

	/**
	 * Box selection skips hidden elements, behind-camera elements, and zero-area rectangles.
	 */
	@Test
	fun boxSelectionSkipsHiddenBehindCameraAndZeroAreaBoxes() {
		val camera = camera()
		camera.z = 0.0
		val behind = cube("Behind", -1.0, -1.0, 4.0)
		val hidden = cube("Hidden", -1.0, -1.0, -5.0).copy(renderInEditor = false)
		val visible = cube("Visible", -1.0, -1.0, -5.0)

		assertNull(projectElementBounds(camera, 100, 100, listOf(behind), behind))
		assertTrue(elementsInBoxSelection(camera, 100, 100, listOf(behind), BoxSelectionRect(0.0, 0.0, 100.0, 100.0)).isEmpty())
		assertTrue(elementsInBoxSelection(camera, 100, 100, listOf(hidden, visible), BoxSelectionRect(0.0, 0.0, 100.0, 100.0)).none { id -> id == ElementId("Hidden") })
		assertTrue(elementsInBoxSelection(camera, 100, 100, listOf(visible), BoxSelectionRect(50.0, 50.0, 50.0, 50.0)).isEmpty())
	}

	/**
	 * Overlapping elements are ordered nearest/topmost first.
	 */
	@Test
	fun boxSelectionOrdersOverlappingElementsByNearestDepth() {
		val camera = camera()
		val farther = cube("Farther", -1.0, -1.0, 0.0)
		val nearer = cube("Nearer", -1.0, -1.0, 4.0)
		val hits = elementsInBoxSelection(camera, 100, 100, listOf(farther, nearer), BoxSelectionRect(0.0, 0.0, 100.0, 100.0))

		assertEquals(listOf(ElementId("Nearer"), ElementId("Farther")), hits)
	}

	/**
	 * Box selection combination modes replace, add, and remove while choosing a sensible active element.
	 */
	@Test
	fun applyBoxSelectionCombinesModesAndChoosesActive() {
		val first = ElementId("First")
		val second = ElementId("Second")
		val third = ElementId("Third")
		val replaced = applyBoxSelection(setOf(first), first, listOf(second, third), BoxSelectionMode.Replace)

		assertEquals(setOf(second, third), replaced.selectedIds)
		assertEquals(second, replaced.activeId)
		val added = applyBoxSelection(setOf(first), first, listOf(second), BoxSelectionMode.Add)

		assertEquals(setOf(first, second), added.selectedIds)
		assertEquals(second, added.activeId)
		val addEmpty = applyBoxSelection(setOf(first), first, emptyList(), BoxSelectionMode.Add)

		assertEquals(setOf(first), addEmpty.selectedIds)
		assertEquals(first, addEmpty.activeId)
		val removed = applyBoxSelection(setOf(first, second), second, listOf(second), BoxSelectionMode.Remove)

		assertEquals(setOf(first), removed.selectedIds)
		assertEquals(first, removed.activeId)
		val removedAll = applyBoxSelection(setOf(first), first, listOf(first), BoxSelectionMode.Remove)

		assertTrue(removedAll.selectedIds.isEmpty())
		assertEquals(null, removedAll.activeId)
		val replaceEmpty = applyBoxSelection(setOf(first), first, emptyList(), BoxSelectionMode.Replace)

		assertTrue(replaceEmpty.selectedIds.isEmpty())
		assertEquals(null, replaceEmpty.activeId)
	}
}