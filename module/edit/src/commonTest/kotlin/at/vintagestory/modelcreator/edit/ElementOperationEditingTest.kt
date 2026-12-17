package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElementOperationEditingTest {
	/**
	 * Pins the session rotation to rotating the selected tree and key frame entries in one undo step.
	 */
	@Test
	fun rotateSelectedElement90RotatesTheTreeAndKeyFrameEntriesInOneUndoStep() {
		val cubeId = ElementId("Cube1")
		val childId = ElementId("Child1")
		val child = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0))
		val cube =
			Element(
				name = cubeId,
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
				children = listOf(child.copy(name = childId)),
			)
		val animation =
			Animation(
				name = AnimationId("Walk"),
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 0,
							isKeyFrame = true,
							elements =
								listOf(
									AnimFrameElement(
										animatedElementId = cubeId,
										positionSet = true,
										rotationSet = true,
										stretchSet = true,
										originX = 1.0,
										originY = 2.0,
										originZ = 3.0,
										offsetX = 4.0,
										offsetY = 5.0,
										offsetZ = 6.0,
										stretchX = 2.0,
										stretchY = 3.0,
										stretchZ = 4.0,
										rotationX = 90.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
									AnimFrameElement(
										animatedElementId = childId,
										positionSet = true,
										stretchSet = true,
										originX = 0.0,
										originY = 0.0,
										originZ = 0.0,
										offsetX = 0.0,
										offsetY = 0.0,
										offsetZ = 0.0,
										stretchX = 1.0,
										stretchY = 1.0,
										stretchZ = 1.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
								),
						),
					),
			)
		val initialDocument = EditorDocument(rootElements = listOf(cube), animations = listOf(animation))
		val session = EditorSession(initialDocument)
		assertTrue(session.selectElement(cubeId))
		assertTrue(session.rotateSelectedElement90(0, 1, 0))
		val rotatedCube = assertNotNull(session.findElement(cubeId))
		val rotatedChild = assertNotNull(rotatedCube.children.firstOrNull())
		val rotatedAnimation = assertNotNull(session.findAnimation(AnimationId("Walk")))
		val rotatedFrame = assertNotNull(rotatedAnimation.keyFrameAt(0))
		val rotatedCubeEntry = assertNotNull(rotatedFrame.keyFrameElementFor(cubeId))
		val rotatedChildEntry = assertNotNull(rotatedFrame.keyFrameElementFor(childId))

		assertEquals(3.0, rotatedCube.from.x, 1e-6)
		assertEquals(2.0, rotatedCube.from.y, 1e-6)
		assertEquals(11.0, rotatedCube.from.z, 1e-6)
		assertEquals(11.0, rotatedCube.to.x, 1e-6)
		assertEquals(7.0, rotatedCube.to.y, 1e-6)
		assertEquals(15.0, rotatedCube.to.z, 1e-6)
		assertEquals(6.0, rotatedCube.originX, 1e-6)
		assertEquals(4.0, rotatedCube.originY, 1e-6)
		assertEquals(14.0, rotatedCube.originZ, 1e-6)
		assertEquals(0.0, rotatedChild.from.x, 1e-6)
		assertEquals(0.0, rotatedChild.from.y, 1e-6)
		assertEquals(3.0, rotatedChild.from.z, 1e-6)
		assertEquals(1.0, rotatedChild.to.x, 1e-6)
		assertEquals(1.0, rotatedChild.to.y, 1e-6)
		assertEquals(4.0, rotatedChild.to.z, 1e-6)
		assertEquals(3.0, rotatedCubeEntry.originX, 1e-6)
		assertEquals(2.0, rotatedCubeEntry.originY, 1e-6)
		assertEquals(-1.0, rotatedCubeEntry.originZ, 1e-6)
		assertEquals(6.0, rotatedCubeEntry.offsetX, 1e-6)
		assertEquals(5.0, rotatedCubeEntry.offsetY, 1e-6)
		assertEquals(-4.0, rotatedCubeEntry.offsetZ, 1e-6)
		assertEquals(4.0, rotatedCubeEntry.stretchX, 1e-6)
		assertEquals(3.0, rotatedCubeEntry.stretchY, 1e-6)
		assertEquals(-2.0, rotatedCubeEntry.stretchZ, 1e-6)
		assertEquals(0.0, rotatedCubeEntry.rotationX, 1e-3)
		assertEquals(0.0, rotatedCubeEntry.rotationY, 1e-3)
		assertEquals(-90.0, rotatedCubeEntry.rotationZ, 1e-3)
		assertEquals(0.0, rotatedChildEntry.originX, 1e-6)
		assertEquals(0.0, rotatedChildEntry.originY, 1e-6)
		assertEquals(4.0, rotatedChildEntry.originZ, 1e-6)
		assertEquals(1.0, rotatedChildEntry.stretchX, 1e-6)
		assertEquals(1.0, rotatedChildEntry.stretchY, 1e-6)
		assertEquals(-1.0, rotatedChildEntry.stretchZ, 1e-6)
		assertTrue(session.undo())
		assertEquals(initialDocument, session.document)
		assertFalse(session.canUndo())
	}

	/**
	 * Pins rotation without a selection to returning false and leaving the document untouched.
	 */
	@Test
	fun rotateSelectedElement90ReturnsFalseWithoutASelection() {
		val initialDocument =
			EditorDocument(
				rootElements = listOf(Element(name = ElementId("Cube1"), to = Vector3(16.0, 16.0, 16.0))),
			)
		val session = EditorSession(initialDocument)

		assertFalse(session.rotateSelectedElement90(0, 1, 0))
		assertEquals(initialDocument, session.document)
		assertFalse(session.canUndo())
		assertFalse(EditorSession().rotateSelectedElement90(0, 1, 0))
	}

	/**
	 * Pins selected auto-guess wind modes to touching only the selected element tree.
	 */
	@Test
	fun autoGuessWindModesTargetsOnlyTheSelectedElementTreeWhenOneIsSelected() {
		val selectedId = ElementId("Selected1")
		val childId = ElementId("SelectedChild1")
		val otherId = ElementId("Other1")
		val selectedRoot =
			Element(
				name = selectedId,
				to = Vector3(16.0, 16.0, 16.0),
				children =
					listOf(
						Element(name = childId, to = Vector3(16.0, 16.0, 16.0)),
					),
			)
		val otherRoot = Element(name = otherId, to = Vector3(16.0, 16.0, 16.0))
		val initialDocument = EditorDocument(rootElements = listOf(selectedRoot, otherRoot))
		val session = EditorSession(initialDocument)
		assertTrue(session.selectElement(selectedId))
		assertTrue(session.autoGuessWindModes(2))
		val guessedSelected = assertNotNull(session.findElement(selectedId))
		val guessedChild = assertNotNull(session.findElement(childId))
		val guessedOther = assertNotNull(session.findElement(otherId))

		assertEquals(listOf(2, 2, 2, 2), guessedSelected.faces.getValue(BlockFacing.UP).windModes)
		assertEquals(listOf(2, 2, 2, 2), guessedChild.faces.getValue(BlockFacing.UP).windModes)
		assertNull(guessedOther.faces.getValue(BlockFacing.UP).windModes)
		assertTrue(session.undo())
		assertEquals(initialDocument, session.document)
	}

	/**
	 * Pins auto-guess wind modes without a selection to touching every root element.
	 */
	@Test
	fun autoGuessWindModesTargetsAllRootsWhenNothingIsSelected() {
		val firstId = ElementId("First1")
		val secondId = ElementId("Second1")
		val initialDocument =
			EditorDocument(
				rootElements =
					listOf(
						Element(name = firstId, to = Vector3(16.0, 16.0, 16.0)),
						Element(name = secondId, to = Vector3(16.0, 16.0, 16.0)),
					),
			)
		val session = EditorSession(initialDocument)
		assertTrue(session.autoGuessWindModes(2))
		val first = assertNotNull(session.findElement(firstId))
		val second = assertNotNull(session.findElement(secondId))

		assertEquals(listOf(2, 2, 2, 2), first.faces.getValue(BlockFacing.UP).windModes)
		assertEquals(listOf(2, 2, 2, 2), second.faces.getValue(BlockFacing.UP).windModes)
		assertFalse(session.autoGuessWindModes(2))
		assertTrue(session.undo())
		assertEquals(initialDocument, session.document)
		assertFalse(EditorSession().autoGuessWindModes(2))
	}

	/**
	 * Pins resize to scaling the selected tree, matching key frames, and one undo step.
	 */
	@Test
	fun resizeSelectedElementScalesTheTreeAndKeyFramesInOneUndoStep() {
		val cubeId = ElementId("Cube1")
		val childId = ElementId("Child1")
		val otherId = ElementId("Other1")
		val scaledFaces =
			BlockFacing.entries.associateWith { side ->
				Face(
					side = side,
					textureU = 1.0,
					textureV = 2.0,
					textureUEnd = 5.0,
					textureVEnd = 7.0,
					autoUV = true,
				)
			}
		val child =
			Element(
				name = childId,
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 3.0, 4.0),
				originX = 1.0,
				originY = 1.0,
				originZ = 1.0,
			)
		val cube =
			Element(
				name = cubeId,
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				originX = 2.0,
				originY = 4.0,
				originZ = 6.0,
				faces = scaledFaces,
				children = listOf(child),
			)
		val other = Element(name = otherId, from = Vector3(10.0, 10.0, 10.0), to = Vector3(12.0, 12.0, 12.0))
		val animation =
			Animation(
				name = AnimationId("Walk"),
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 0,
							isKeyFrame = true,
							elements =
								listOf(
									AnimFrameElement(
										animatedElementId = cubeId,
										offsetX = 1.0,
										offsetY = 2.0,
										offsetZ = 3.0,
										originX = 1.0,
										originY = 2.0,
										originZ = 3.0,
										stretchX = 1.0,
										stretchY = 1.0,
										stretchZ = 1.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
									AnimFrameElement(
										animatedElementId = childId,
										offsetX = 2.0,
										offsetY = 2.0,
										offsetZ = 2.0,
										originX = 2.0,
										originY = 2.0,
										originZ = 2.0,
										stretchX = 1.0,
										stretchY = 1.0,
										stretchZ = 1.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
									AnimFrameElement(
										animatedElementId = otherId,
										offsetX = 3.0,
										offsetY = 3.0,
										offsetZ = 3.0,
										originX = 3.0,
										originY = 3.0,
										originZ = 3.0,
										stretchX = 1.0,
										stretchY = 1.0,
										stretchZ = 1.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
								),
						),
					),
			)
		val initialDocument =
			EditorDocument(
				rootElements = listOf(cube, other),
				animations = listOf(animation),
			)
		val session = EditorSession(initialDocument)
		assertTrue(session.selectElement(cubeId))
		assertTrue(session.resizeSelectedElement(2f, scaleUv = false))
		val resizedCube = assertNotNull(session.findElement(cubeId))
		val resizedChild = assertNotNull(session.findElement(childId))
		val unchangedOther = assertNotNull(session.findElement(otherId))
		val resizedAnimation = assertNotNull(session.findAnimation(AnimationId("Walk")))
		val frame = assertNotNull(resizedAnimation.keyFrameAt(0))
		val cubeEntry = assertNotNull(frame.keyFrameElementFor(cubeId))
		val childEntry = assertNotNull(frame.keyFrameElementFor(childId))
		val otherEntry = assertNotNull(frame.keyFrameElementFor(otherId))
		val face = resizedCube.faces.getValue(BlockFacing.NORTH)

		assertEquals(2.0, resizedCube.from.x, 1e-9)
		assertEquals(10.0, resizedCube.to.x, 1e-9)
		assertEquals(8.0, resizedCube.width, 1e-9)
		assertEquals(10.0, resizedCube.height, 1e-9)
		assertEquals(16.0, resizedCube.depth, 1e-9)
		assertEquals(4.0, resizedCube.originX, 1e-9)
		assertEquals(8.0, resizedCube.originY, 1e-9)
		assertEquals(12.0, resizedCube.originZ, 1e-9)
		assertEquals(9.0, face.textureUEnd, 1e-9)
		assertEquals(12.0, face.textureVEnd, 1e-9)
		assertTrue(face.autoUV)
		assertEquals(0.0, resizedChild.from.x, 1e-9)
		assertEquals(4.0, resizedChild.to.x, 1e-9)
		assertEquals(6.0, resizedChild.to.y, 1e-9)
		assertEquals(8.0, resizedChild.to.z, 1e-9)
		assertEquals(2.0, resizedChild.originX, 1e-9)
		assertEquals(other, unchangedOther)
		assertEquals(2.0, cubeEntry.offsetX, 1e-9)
		assertEquals(4.0, cubeEntry.offsetY, 1e-9)
		assertEquals(6.0, cubeEntry.offsetZ, 1e-9)
		assertEquals(2.0, cubeEntry.originX, 1e-9)
		assertEquals(4.0, cubeEntry.originY, 1e-9)
		assertEquals(6.0, cubeEntry.originZ, 1e-9)
		assertEquals(2.0, cubeEntry.stretchX, 1e-9)
		assertEquals(4.0, childEntry.offsetX, 1e-9)
		assertEquals(4.0, childEntry.originX, 1e-9)
		assertEquals(3.0, otherEntry.offsetX, 1e-9)
		assertTrue(session.undo())
		assertEquals(initialDocument, session.document)
		assertFalse(session.canUndo())
	}

	/**
	 * Pins the resize checkbox flag to the Java dialog's inverted UV behaviour.
	 */
	@Test
	fun resizeSelectedElementFollowsTheJavaInvertedScaleUvFlag() {
		val cubeId = ElementId("Cube1")
		val cube =
			Element(
				name = cubeId,
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 7.0, 11.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 1.0,
							textureV = 2.0,
							textureUEnd = 5.0,
							textureVEnd = 7.0,
							autoUV = true,
						)
					},
			)
		val session = EditorSession(EditorDocument(rootElements = listOf(cube)))
		assertTrue(session.selectElement(cubeId))
		assertTrue(session.resizeSelectedElement(2f, scaleUv = true))
		val resized = assertNotNull(session.findElement(cubeId))
		val face = resized.faces.getValue(BlockFacing.NORTH)

		assertEquals(2.0, resized.from.x, 1e-9)
		assertEquals(10.0, resized.to.x, 1e-9)
		assertFalse(face.autoUV)
		assertEquals(1.0, face.textureU, 1e-9)
		assertEquals(2.0, face.textureV, 1e-9)
		assertEquals(5.0, face.textureUEnd, 1e-9)
		assertEquals(7.0, face.textureVEnd, 1e-9)
	}

	/**
	 * Pins resize without a selection to returning false and leaving the document untouched.
	 */
	@Test
	fun resizeSelectedElementReturnsFalseWithoutASelection() {
		val initialDocument =
			EditorDocument(
				rootElements = listOf(Element(name = ElementId("Cube1"), to = Vector3(16.0, 16.0, 16.0))),
			)
		val session = EditorSession(initialDocument)

		assertFalse(session.resizeSelectedElement(2f, scaleUv = false))
		assertEquals(initialDocument, session.document)
		assertFalse(session.canUndo())
		assertFalse(EditorSession().resizeSelectedElement(2f, scaleUv = true))
	}
}