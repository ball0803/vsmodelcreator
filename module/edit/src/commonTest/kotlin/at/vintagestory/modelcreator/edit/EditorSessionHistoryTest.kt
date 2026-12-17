package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pins the session adapter over snapshot history: limits, jumps, dirty tracking, restore state, and
 * guarded and multi-change commits.
 */
class EditorSessionHistoryTest {
	/**
	 * Verifies that the session keeps its existing default cap and trims the history view when lowered.
	 */
	@Test
	fun sessionHistoryLimitDefaultsToOneHundredAndTrimsImmediately() {
		val session = EditorSession()

		assertEquals(100, session.historyLimit)

		for (stepNumber in 1..8) {
			session.addRootElement(Element(name = ElementId("Step$stepNumber")))
		}

		assertEquals(9, session.historyView.value.steps.size)
		assertTrue(session.canUndo())
		session.historyLimit = 3

		val view = session.historyView.value

		assertEquals(3, view.steps.size)
		assertEquals(2, view.cursor)
		assertTrue(session.canUndo())
		assertNotNull(session.selection.selectedElementId)
		session.historyLimit = 1
		assertEquals(1, session.historyView.value.steps.size)
		assertEquals(0, session.historyView.value.cursor)
		assertFalse(session.canUndo())
	}

	/**
	 * Verifies that jumpTo moves across several history steps and refuses a no-op jump.
	 */
	@Test
	fun sessionJumpToMovesAcrossStepsAndRefusesNoOps() {
		val session = EditorSession()
		val addedId = assertNotNull(session.addRootElement(Element(name = ElementId("Cube"))))
		assertTrue(session.setEntityTextureMode(true))

		assertEquals(3, session.historyView.value.steps.size)
		assertTrue(session.jumpTo(0))
		assertNull(session.findElement(addedId))
		assertFalse(session.document.entityTextureMode)
		assertFalse(session.jumpTo(0))
		assertTrue(session.jumpTo(1))
		assertNotNull(session.findElement(addedId))
		assertFalse(session.document.entityTextureMode)
		assertTrue(session.jumpTo(99))
		assertNotNull(session.findElement(addedId))
		assertTrue(session.document.entityTextureMode)
		assertFalse(session.jumpTo(99))
		assertTrue(session.jumpTo(-4))
		assertNull(session.findElement(addedId))
	}

	/**
	 * Verifies that undo and redo restore both the selection and the view state stored with each step.
	 */
	@Test
	fun undoAndRedoRestoreSelectionAndViewState() {
		val initialDocument =
			EditorDocument(
				rootElements =
					listOf(
						Element(name = ElementId("Cube1")),
						Element(name = ElementId("Cube2")),
					),
			)
		val session = EditorSession(initialDocument)
		assertTrue(session.updateElement(ElementId("Cube1")) { element -> element.copy(rotationY = 15.0) })
		assertTrue(session.selectElement(ElementId("Cube1")))
		assertTrue(session.updateViewState { view -> view.copy(textureRenderingEnabled = false) })
		assertTrue(session.updateElement(ElementId("Cube1")) { element -> element.copy(rotationX = 30.0) })
		assertTrue(session.selectElement(ElementId("Cube2")))
		assertTrue(session.updateViewState { view -> view.copy(textureRenderingEnabled = true) })

		assertTrue(session.undo())
		assertEquals(ElementId("Cube1"), session.selection.selectedElementId)
		assertEquals(BlockFacing.NORTH, session.selection.selectedFace)
		assertFalse(session.view.textureRenderingEnabled)
		assertTrue(session.undo())
		assertEquals(0.0, session.findElement(ElementId("Cube1"))?.rotationY ?: -1.0)
		assertTrue(session.redo())
		assertEquals(ElementId("Cube1"), session.selection.selectedElementId)
		assertTrue(session.redo())
		assertEquals(ElementId("Cube2"), session.selection.selectedElementId)
		assertTrue(session.view.textureRenderingEnabled)
	}

	/**
	 * Verifies that dirty is derived from document identity and markSaved creates the saved baseline.
	 */
	@Test
	fun dirtyTracksTheSavedDocumentIdentityThroughUndoAndRedo() {
		val session = EditorSession()

		assertFalse(session.dirty.value)
		val cubeId = assertNotNull(session.addRootElement(Element(name = ElementId("Cube"))))

		assertTrue(session.dirty.value)
		assertTrue(session.document.needsSaving)
		assertTrue(session.markSaved("/tmp/model.json"))
		assertFalse(session.dirty.value)
		assertFalse(session.document.needsSaving)
		assertEquals("/tmp/model.json", session.document.filePath)
		assertTrue(session.historyView.value.steps[session.historyView.value.cursor].saved)
		assertTrue(session.selectFace(BlockFacing.EAST))
		assertFalse(session.dirty.value)
		assertFalse(session.selectElement(cubeId))
		assertTrue(session.setEntityTextureMode(true))
		assertTrue(session.dirty.value)
		assertTrue(session.undo())
		assertFalse(session.dirty.value)
		assertFalse(session.document.needsSaving)
		assertEquals("/tmp/model.json", session.document.filePath)
		assertTrue(session.redo())
		assertTrue(session.dirty.value)
		assertTrue(session.document.needsSaving)
	}

	/**
	 * Verifies that a multi-change block records one history step carrying its last change.
	 */
	@Test
	fun multiChangeBlockRecordsOneHistoryStep() {
		val session = EditorSession()
		session.beginMultichangeHistoryState()
		session.addRootElement(Element(name = ElementId("First")))
		session.addRootElement(Element(name = ElementId("Second")))
		session.endMultichangeHistoryState()

		assertEquals(2, session.historyView.value.steps.size)
		assertEquals(1, session.historyView.value.cursor)
		assertEquals("change.element.add", session.historyView.value.steps.last().labelKey)
		assertTrue(session.undo())
		assertTrue(session.document.rootElements.isEmpty())
		assertFalse(session.canUndo())
	}

	/**
	 * Verifies that ignored modifications update the document without history or a dirty mark.
	 */
	@Test
	fun ignoredModificationsStayOutOfHistoryAndDoNotDirty() {
		val session = EditorSession()
		session.beginIgnoringModifications()
		assertTrue(session.updateDocument { document -> document.copy(collapsedPaths = "Cube1") })
		session.endIgnoringModifications()

		assertEquals("Cube1", session.document.collapsedPaths)
		assertFalse(session.canUndo())
		assertFalse(session.dirty.value)
		assertFalse(session.document.needsSaving)
		assertEquals(1, session.historyView.value.steps.size)
	}

	/**
	 * Verifies that loading with a saved view state seeds the history and drops references the document lacks.
	 */
	@Test
	fun loadDocumentWithSavedViewStateSeedsHistoryAndFitsStaleReferences() {
		val loadedDocument =
			EditorDocument(
				rootElements =
					listOf(
						Element(
							name = ElementId("Cube1"),
							attachmentPoints = listOf(AttachmentPoint(code = AttachmentPointId("Head"))),
						),
					),
				animations = listOf(Animation(name = AnimationId("Walk"))),
			)
		val saved =
			SessionViewState(
				selection =
					EditorSelection(
						selectedElementId = ElementId("Cube1"),
						selectedFace = BlockFacing.EAST,
						selectedAnimationId = AnimationId("Walk"),
						selectedAttachmentPointId = AttachmentPointId("Missing"),
					),
				view =
					EditorViewState(
						textureRenderingEnabled = false,
						rotatedFacesByElement =
							mapOf(
								ElementId("Cube1") to listOf(BlockFacing.NORTH),
								ElementId("Ghost") to listOf(BlockFacing.SOUTH),
							),
					),
			)
		val session = EditorSession()

		session.loadDocument(loadedDocument, saved)

		assertEquals(ElementId("Cube1"), session.selection.selectedElementId)
		assertEquals(BlockFacing.EAST, session.selection.selectedFace)
		assertEquals(AnimationId("Walk"), session.selection.selectedAnimationId)
		assertNull(session.selection.selectedAttachmentPointId)
		assertFalse(session.view.textureRenderingEnabled)
		assertEquals(setOf(ElementId("Cube1")), session.view.rotatedFacesByElement.keys)
		assertFalse(session.canUndo())
		assertFalse(session.dirty.value)
		assertEquals(session.viewState().fittedTo(loadedDocument), saved.fittedTo(loadedDocument))
	}

	/**
	 * Verifies that the session's viewState gather matches the live selection and view settings.
	 */
	@Test
	fun viewStateGathersTheLiveSelectionAndView() {
		val session = EditorSession()
		assertTrue(session.setRoundUvMode(false))
		assertTrue(session.setNoTextureScale(4.0))
		assertTrue(session.setTextureRenderingEnabled(false))

		val gathered = session.viewState()

		assertEquals(session.selection, gathered.selection)
		assertEquals(session.view, gathered.view)
		assertEquals(false, session.toolSettings.roundUvMode.value)
		assertEquals(4.0, session.toolSettings.noTextureScale.value)
	}
}