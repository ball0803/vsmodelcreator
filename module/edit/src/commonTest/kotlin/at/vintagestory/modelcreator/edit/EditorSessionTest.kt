package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorSessionTest {
	/**
	 * Pins adding, finding, selecting, and removing elements by typed id.
	 */
	@Test
	fun sessionAddsFindsSelectsAndRemovesElementsById() {
		val session = EditorSession()
		val bodyId = session.addRootElement(Element(name = ElementId("Body1")))
		assertNotNull(bodyId)
		assertEquals(ElementId("Body2"), bodyId)
		assertNotNull(session.findElement(bodyId))
		val armId = session.addElement(Element(name = ElementId("Arm1")), parentId = bodyId)
		assertNotNull(armId)
		assertEquals(ElementId("Arm2"), armId)
		assertEquals(listOf(armId), session.findElement(bodyId)?.children?.map { child -> child.name })
		assertEquals(armId, session.selection.selectedElementId)
		assertTrue(session.selectElement(bodyId))
		assertEquals(bodyId, session.selection.selectedElementId)
		assertEquals(BlockFacing.NORTH, session.selection.selectedFace)
		assertTrue(session.selectFace(BlockFacing.EAST))
		assertEquals(BlockFacing.EAST, session.selection.selectedFace)
		assertTrue(session.selectElement(armId))
		assertTrue(session.removeSelectedElement())
		assertNull(session.findElement(armId))
		assertNull(session.selection.selectedElementId)
		assertEquals(emptyList(), session.findElement(bodyId)?.children)
		val legId = session.loadElement(Element(name = ElementId("Leg1")))
		assertNotNull(legId)
		assertNotNull(session.findElement(legId))
	}

	/**
	 * Pins undo and redo restoring the tree and discarding the redo branch on a new edit.
	 */
	@Test
	fun undoAndRedoRestoreTheElementTreeAndClearTheRedoBranch() {
		val session = EditorSession()
		val firstId = session.addRootElement(Element(name = ElementId("Cube1")))
		assertNotNull(firstId)
		assertTrue(session.canUndo())
		assertTrue(session.undo())
		assertTrue(session.document.rootElements.isEmpty())
		assertNull(session.selection.selectedElementId)
		assertTrue(session.canRedo())
		assertTrue(session.redo())
		assertNotNull(session.findElement(firstId))
		assertTrue(session.undo())
		val secondId = session.addRootElement(Element(name = ElementId("Cube1")))
		assertNotNull(secondId)
		assertFalse(session.canRedo())
		assertTrue(session.undo())
		assertTrue(session.document.rootElements.isEmpty())
	}

	/**
	 * Pins loading a document and clearing history to reset the undo stack.
	 */
	@Test
	fun loadingDocumentResetsHistoryAndSelection() {
		val session = EditorSession()
		session.addRootElement(Element(name = ElementId("Cube1")))
		assertTrue(session.canUndo())
		val loaded =
			EditorDocument(
				rootElements = listOf(Element(name = ElementId("Loaded"))),
			)
		session.loadDocument(loaded)
		assertFalse(session.canUndo())
		assertFalse(session.canRedo())
		assertNull(session.selection.selectedElementId)
		assertNotNull(session.findElement(ElementId("Loaded")))
		session.addRootElement(Element(name = ElementId("Other1")))
		session.clearHistory()
		assertFalse(session.canUndo())
		assertFalse(session.canRedo())
	}

	/**
	 * Pins a multi-change block to collapse several edits into one undo step.
	 */
	@Test
	fun multiChangeBlockRecordsOneSnapshot() {
		val session = EditorSession()
		session.beginMultichangeHistoryState()
		session.addRootElement(Element(name = ElementId("First1")))
		session.addRootElement(Element(name = ElementId("Second1")))
		session.endMultichangeHistoryState()
		assertTrue(session.canUndo())
		assertTrue(session.undo())
		assertTrue(session.document.rootElements.isEmpty())
		assertFalse(session.canUndo())
		assertTrue(session.canRedo())
	}

	/**
	 * Pins the command registry dispatching undo, redo, and cardinal move commands.
	 */
	@Test
	fun commandRegistryDispatchesUndoRedoAndMoveCommands() {
		val session = EditorSession()
		val registry = CommandRegistry.default()
		val elementId =
			session.addRootElement(
				Element(
					name = ElementId("Cube1"),
					from = Vector3(0.0, 0.0, 0.0),
					to = Vector3(2.0, 3.0, 4.0),
					originX = 0.5,
					originY = 0.5,
					originZ = 0.5,
				),
			)
		assertNotNull(elementId)
		val initialElement = assertNotNull(session.findElement(elementId))
		assertTrue(registry.dispatch(EditorCommandIds.moveUp, session))
		val movedElement = assertNotNull(session.findElement(elementId))

		assertEquals(0.0, movedElement.from.x)
		assertEquals(1.0, movedElement.from.y)
		assertEquals(0.0, movedElement.from.z)
		assertEquals(2.0, movedElement.to.x)
		assertEquals(4.0, movedElement.to.y)
		assertEquals(4.0, movedElement.to.z)
		assertEquals(1.5, movedElement.originY)
		assertEquals(initialElement.width, movedElement.width)
		assertTrue(registry.dispatch(EditorCommandIds.undo, session))
		assertEquals(initialElement, session.findElement(elementId))
		assertTrue(registry.dispatch(EditorCommandIds.redo, session))
		assertEquals(movedElement, session.findElement(elementId))
		assertTrue(
			registry.dispatch(
				EditorCommandIds.moveUp,
				session,
				CommandInvocation(cameraAngle = 0.0, slow = true),
			),
		)
		val slowMoved = assertNotNull(session.findElement(elementId))

		assertEquals(1.1, slowMoved.from.y, 1e-9)
		assertEquals(4.1, slowMoved.to.y, 1e-9)
		assertEquals(1.6, slowMoved.originY, 1e-9)
		assertFalse(registry.dispatch(CommandId("missing"), session))
	}

	/**
	 * Pins toggle-texture and save commands to act through the session and its hooks.
	 */
	@Test
	fun toggleTextureAndSaveCommandsActThroughTheSession() {
		var saveCount = 0
		val session = EditorSession(hooks = EditorSessionHooks(save = { saveCount++ }))
		val registry = CommandRegistry.default()
		assertTrue(session.view.textureRenderingEnabled)
		assertTrue(registry.dispatch(EditorCommandIds.toggleTexture, session))
		assertFalse(session.view.textureRenderingEnabled)
		assertTrue(session.addRootElement(Element(name = ElementId("Cube1"))) != null)
		assertTrue(session.document.needsSaving)
		assertTrue(registry.dispatch(EditorCommandIds.save, session))
		assertEquals(1, saveCount)
		assertTrue(session.markSaved("/tmp/model.json"))
		assertFalse(session.document.needsSaving)
		assertEquals("/tmp/model.json", session.document.filePath)
	}

	/**
	 * Pins local and external step-parent resolution, backdrop binding, detach, and removal cleanup.
	 */
	@Test
	fun stepParentResolutionFindsLocalAndBackdropParentsAndDetachesCleanly() {
		val session = EditorSession()
		val bodyId = assertNotNull(session.addRootElement(Element(name = ElementId("Body1"))))
		val armId = assertNotNull(session.addRootElement(Element(name = ElementId("Arm1"))))
		assertTrue(session.setStepParent(armId, bodyId))
		assertEquals(bodyId, session.findElement(armId)?.stepParentId)
		assertEquals(bodyId, session.resolveStepParent(armId)?.name)
		val externalId = ElementId("BackdropArm")
		val externalElement = Element(name = externalId)
		assertTrue(session.setStepParent(armId, externalId))
		assertEquals(externalId, session.findElement(armId)?.stepParentId)
		assertNull(session.resolveStepParent(armId))
		assertEquals(
			externalElement,
			session.resolveStepParent(armId) { id ->
				if (id == externalId) externalElement else null
			},
		)
		val backdrop = listOf(Element(name = externalId))
		val attachment = session.attachToBackdropProject(backdrop)

		assertEquals(1, attachment.stepParentBindings.size)
		assertEquals(armId, attachment.stepParentBindings.first().childId)
		assertEquals(externalId, attachment.stepParentBindings.first().stepParentId)
		assertEquals(externalId, attachment.stepParentBindings.first().parent.name)
		assertTrue(session.clearStepParent(armId))
		assertNull(session.findElement(armId)?.stepParentId)
		assertTrue(session.setStepParent(armId, bodyId))
		assertTrue(session.removeElement(bodyId))
		assertNull(session.findElement(armId)?.stepParentId)
	}

	/**
	 * Pins undo restoring document settings as well as the element tree.
	 */
	@Test
	fun undoRestoresDocumentSettingsAlongsideTheElementTree() {
		val session = EditorSession()
		assertTrue(session.setEntityTextureMode(true))
		assertTrue(session.setTextureDimensions(32, 64))
		val elementId = assertNotNull(session.addRootElement(Element(name = ElementId("Cube1"))))
		assertTrue(session.undo())
		assertNull(session.findElement(elementId))
		assertTrue(session.document.entityTextureMode)
		assertEquals(32, session.document.textureWidth)
		assertEquals(64, session.document.textureHeight)
		assertTrue(session.undo())
		assertTrue(session.document.entityTextureMode)
		assertEquals(16, session.document.textureWidth)
		assertEquals(16, session.document.textureHeight)
		assertTrue(session.undo())
		assertFalse(session.document.entityTextureMode)
		assertEquals(16, session.document.textureWidth)
		assertEquals(16, session.document.textureHeight)
	}
}