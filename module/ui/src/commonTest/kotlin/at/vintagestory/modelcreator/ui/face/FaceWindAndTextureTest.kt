package at.vintagestory.modelcreator.ui.face

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.strings.UiStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FaceWindAndTextureTest {
	/** Sets the chosen vertex mode and derives wind data for a single face. */
	@Test
	fun choosingAWindModeDerivesTheSelectedFaceWindData() {
		val element =
			Element(
				name = ElementId("Cube"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
			)
		val updated =
			applyWindModeChange(
				rootElements = listOf(element),
				elementId = element.name,
				element = element,
				side = BlockFacing.NORTH,
				vertexIndex = 0,
				newMode = 4,
				allFaces = false,
			)
		val north = updated.face(BlockFacing.NORTH)

		assertEquals(4, north.windModes?.get(0))
		assertEquals(listOf(1, 2, 2, 1), north.windData)
		assertEquals(null, updated.face(BlockFacing.EAST).windModes)
	}

	/** Sets every vertex mode on every enabled face when Shift and Ctrl are both held. */
	@Test
	fun shiftAndCtrlApplyTheWindModeToAllEnabledFaces() {
		val element =
			Element(
				name = ElementId("Cube"),
				from = Vector3(0.0, 16.0, 0.0),
				to = Vector3(16.0, 32.0, 16.0),
			)
		val updated =
			applyWindModeChange(
				rootElements = listOf(element),
				elementId = element.name,
				element = element,
				side = BlockFacing.NORTH,
				vertexIndex = 1,
				newMode = 2,
				allFaces = true,
			)

		for (side in BlockFacing.entries) {
			val face = updated.face(side)

			assertEquals(listOf(2, 2, 2, 2), face.windModes)
			assertNotNull(face.windData)
		}
	}

	/** Assigns a texture code to all faces of the element and descendants only when recursive. */
	@Test
	fun textureCodeAssignmentRecursesOnlyWhenRequested() {
		val child = Element(name = ElementId("Child"))
		val root = Element(name = ElementId("Root"), children = listOf(child))
		val shallow = applyTextureCodeToElement(root, TextureCode("bark"), recursive = false)
		val deep = applyTextureCodeToElement(root, TextureCode("bark"), recursive = true)

		assertTrue(shallow.faces.values.all { face -> face.textureCode == TextureCode("bark") })
		assertTrue(shallow.children.single().faces.values.all { face -> face.textureCode == TextureCode("") })
		assertTrue(deep.children.single().faces.values.all { face -> face.textureCode == TextureCode("bark") })
	}

	/** Uses the fixed side labels when Saraty mode is disabled and rotated labels when enabled. */
	@Test
	fun unwrapLabelsFollowTheSaratyModeSetting() {
		val rotated =
			listOf(
				BlockFacing.WEST,
				BlockFacing.NORTH,
				BlockFacing.EAST,
				BlockFacing.SOUTH,
				BlockFacing.UP,
				BlockFacing.DOWN,
			)
		val standardLabels = unwrapOrderLabels(saratyMode = false, rotatedFaces = rotated)
		val saratyLabels = unwrapOrderLabels(saratyMode = true, rotatedFaces = rotated)

		assertEquals(7, standardLabels.size)
		assertEquals(UiStrings.faceUnwrapCompact, standardLabels.first())
		assertEquals(UiStrings.faceUnwrapNorthFront, standardLabels[1])
		assertEquals(8, saratyLabels.size)
		assertEquals("West is front", saratyLabels[1])
		assertEquals(UiStrings.faceUnwrapSideFrontSaraty("Up"), saratyLabels.last())
	}

	/** Maps degree choices to the stored quarter-turn index, clamped to the four supported rotations. */
	@Test
	fun faceRotationDegreesMapToTheClampedQuarterTurnIndex() {
		assertEquals(0, faceRotationIndexForDegrees(0f))
		assertEquals(1, faceRotationIndexForDegrees(90f))
		assertEquals(2, faceRotationIndexForDegrees(180f))
		assertEquals(3, faceRotationIndexForDegrees(270f))
		assertEquals(1, faceRotationIndexForDegrees(100f))
		assertEquals(3, faceRotationIndexForDegrees(360f))
		assertEquals(0, faceRotationIndexForDegrees(-90f))
	}
}