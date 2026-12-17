package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorSessionTransformGestureTest {
	/**
	 * Builds a session with one selected element in its initial document.
	 *
	 * @return Pair<EditorSession, Element> The session and the original element.
	 */
	private fun sessionWithSelectedElement(): Pair<EditorSession, Element> {
		val element =
			Element(
				name = ElementId("Cube"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(4.0, 4.0, 4.0),
				originX = 2.0,
				originY = 2.0,
				originZ = 2.0,
			)
		val session = EditorSession(EditorDocument(rootElements = listOf(element)))

		session.selectElement(ElementId("Cube"))

		return session to element
	}

	/**
	 * Confirming a gesture records one undo step for many live updates and marks the document dirty.
	 */
	@Test
	fun confirmingAGestureRecordsOneUndoStep() {
		val (session, original) = sessionWithSelectedElement()
		val stepsBefore = session.historyView.value.steps.size

		assertTrue(session.beginTransformGesture())
		assertTrue(session.translateTransformGesture(Vector3(1.0, 0.0, 0.0)))
		assertTrue(session.translateTransformGesture(Vector3(2.0, 0.0, 0.0)))
		assertTrue(session.scaleTransformGesture(2.0))
		session.endTransformGesture(commit = true)

		val transformed = session.findElement(ElementId("Cube"))
		val stepsAfter = session.historyView.value.steps.size

		assertEquals(stepsBefore + 1, stepsAfter)
		assertTrue(session.dirty.value)
		assertTrue(transformed != null && transformed.width == 8.0)
		assertTrue(session.undo())
		assertEquals(original, session.findElement(ElementId("Cube")))
		assertFalse(session.dirty.value)
	}

	/**
	 * Cancelling restores the exact starting document, adds no undo entry, and keeps the document clean.
	 */
	@Test
	fun cancellingAGestureRestoresTheExactOriginalDocumentWithNoHistoryEntry() {
		val (session, original) = sessionWithSelectedElement()
		val originalDocument = session.document
		val stepsBefore = session.historyView.value.steps.size

		assertTrue(session.beginTransformGesture())
		assertTrue(session.translateTransformGesture(Vector3(3.0, 2.0, 1.0)))
		assertTrue(session.rotateTransformGesture(listOf(AxisRotation(0.0, 1.0, 0.0, 45.0))))
		assertTrue(session.scaleTransformGesture(TransformAxis.Y, 2.5))
		assertTrue(session.dirty.value)
		session.endTransformGesture(commit = false)

		assertEquals(originalDocument, session.document)
		assertTrue(session.document === originalDocument)
		assertEquals(original, session.findElement(ElementId("Cube")))
		assertEquals(stepsBefore, session.historyView.value.steps.size)
		assertFalse(session.dirty.value)
		assertEquals(ElementId("Cube"), session.selection.selectedElementId)
	}

	/**
	 * A gesture confirmed without changing the element records no undo step and restores the original.
	 */
	@Test
	fun confirmingAnUnchangedGestureRecordsNoUndoStep() {
		val (session, original) = sessionWithSelectedElement()
		val originalDocument = session.document
		val stepsBefore = session.historyView.value.steps.size

		assertTrue(session.beginTransformGesture())
		assertTrue(session.translateTransformGesture(Vector3(2.0, 0.0, 0.0)))
		assertTrue(session.translateTransformGesture(Vector3(0.0, 0.0, 0.0)))
		session.endTransformGesture(commit = true)

		assertEquals(originalDocument, session.document)
		assertEquals(original, session.findElement(ElementId("Cube")))
		assertEquals(stepsBefore, session.historyView.value.steps.size)
		assertFalse(session.dirty.value)
	}

	/**
	 * Gesture methods no-op without a selection, and a second begin is refused while one is active.
	 */
	@Test
	fun gestureRequiresASelectionAndRefusesNestedBegins() {
		val emptySession = EditorSession()

		assertFalse(emptySession.beginTransformGesture())
		assertFalse(emptySession.translateTransformGesture(Vector3(1.0, 0.0, 0.0)))

		val (session, _) = sessionWithSelectedElement()

		assertTrue(session.beginTransformGesture())
		assertFalse(session.beginTransformGesture())
		session.endTransformGesture(commit = false)
		assertTrue(session.beginTransformGesture())
		session.endTransformGesture(commit = false)
	}
}