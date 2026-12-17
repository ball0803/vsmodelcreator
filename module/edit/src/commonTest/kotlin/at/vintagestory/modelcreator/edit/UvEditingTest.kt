package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals

class UvEditingTest {
	/**
	 * Pins the snapping rule to rounding the origin and extending by the face size.
	 */
	@Test
	fun faceSnappingRoundsTheUvOriginAndExtendsByTheFaceSize() {
		val textureCode = TextureCode("all")
		val context =
			UvContext(
				textureWidth = 16,
				textureHeight = 16,
				textureSizes = mapOf(textureCode to Sized(16.0, 16.0)),
				texturesByCode = mapOf(textureCode to TextureEntry(code = textureCode, width = 16, height = 16)),
			)
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(16.0, 16.0, 16.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureCode = textureCode,
							textureU = 3.2,
							textureV = 1.6,
							autoUV = true,
							snapUV = true,
						)
					},
			)
		val face = element.faces.getValue(BlockFacing.NORTH).updateUV(element, context)

		assertEquals(3.0, face.textureU)
		assertEquals(2.0, face.textureV)
		assertEquals(19.0, face.textureUEnd)
		assertEquals(18.0, face.textureVEnd)
	}

	/**
	 * Pins the default entity unwrap to the expected cross for a sixteen-pixel cube.
	 */
	@Test
	fun defaultUnwrapLaysOutASixteenPixelCubeAsACross() {
		val textureCode = TextureCode("all")
		val context =
			UvContext(
				textureWidth = 16,
				textureHeight = 16,
				textureSizes = mapOf(textureCode to Sized(16.0, 16.0)),
				texturesByCode = mapOf(textureCode to TextureEntry(code = textureCode, width = 16, height = 16)),
				entityTextureMode = true,
			)
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(16.0, 16.0, 16.0),
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(side = side, textureCode = textureCode)
					},
			).updateUV(context)

		assertFaceRectangle(element.faces.getValue(BlockFacing.UP), 0.0, 0.0, 16.0, 16.0)
		assertFaceRectangle(element.faces.getValue(BlockFacing.DOWN), 16.0, 0.0, 32.0, 16.0)
		assertFaceRectangle(element.faces.getValue(BlockFacing.NORTH), 0.0, 16.0, 16.0, 32.0)
		assertFaceRectangle(element.faces.getValue(BlockFacing.EAST), 16.0, 16.0, 32.0, 32.0)
		assertFaceRectangle(element.faces.getValue(BlockFacing.SOUTH), 32.0, 16.0, 48.0, 32.0)
		assertFaceRectangle(element.faces.getValue(BlockFacing.WEST), 48.0, 16.0, 64.0, 32.0)
	}

	/**
	 * Pins moving and deriving the element UV origin to enabled faces only.
	 */
	@Test
	fun movingUvShiftsOnlyEnabledFacesAndSetTexFromFaceUsesTheirMinimum() {
		val disabledFace =
			Face(side = BlockFacing.EAST, enabled = false, textureU = 99.0, textureV = 99.0, textureUEnd = 100.0, textureVEnd = 100.0)
		val element =
			Element(
				texUStart = 4.0,
				texVStart = 5.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						if (side == BlockFacing.EAST) {
							disabledFace
						} else {
							Face(side = side, textureU = 2.0, textureV = 3.0, textureUEnd = 6.0, textureVEnd = 7.0)
						}
					},
			)
		val moved = element.moveTexUV(1.5, -0.5)
		val north = moved.faces.getValue(BlockFacing.NORTH)
		val east = moved.faces.getValue(BlockFacing.EAST)

		assertEquals(3.5, north.textureU)
		assertEquals(2.5, north.textureV)
		assertEquals(7.5, north.textureUEnd)
		assertEquals(6.5, north.textureVEnd)
		assertEquals(disabledFace, east)

		val movedWithHigherWest =
			moved.copy(
				faces =
					moved.faces +
						(BlockFacing.WEST to moved.faces.getValue(BlockFacing.WEST).copy(textureU = 1.0, textureV = 0.5)),
			)
		val derived = movedWithHigherWest.setTexFromFace()

		assertEquals(1.0, derived.texUStart)
		assertEquals(0.5, derived.texVStart)
	}

	/**
	 * Pins the seven unwrap rows and the alternate table to the Java layouts.
	 */
	@Test
	fun unwrapTablesKeepTheSevenJavaLayouts() {
		assertEquals(7, ElementUvTables.allUvPositions.size)
		assertEquals(7, ElementUvTables.allUvPositionsAlternate.size)
		assertEquals(listOf(0, 1, 3, 4, 5, 2), ElementUvTables.allUvPositions.first())
		assertEquals(listOf(4, 2, 0, 3, 1, 5), ElementUvTables.allUvPositions.last())
		assertEquals(listOf(0, 4, 5, 3, 1, 2), ElementUvTables.allUvPositionsAlternate.first())
		assertEquals(listOf(4, 2, 0, 3, 1, 5), ElementUvTables.allUvPositionsAlternate.last())
	}

	/**
	 * Pins the snapped face rectangle to the rotated axis order when a face is turned a quarter turn.
	 */
	@Test
	fun rotatedSnappedFaceSwapsItsExtentAxes() {
		val textureCode = TextureCode("all")
		val context =
			UvContext(
				textureWidth = 16,
				textureHeight = 16,
				textureSizes = mapOf(textureCode to Sized(16.0, 16.0)),
				texturesByCode = mapOf(textureCode to TextureEntry(code = textureCode, width = 16, height = 16)),
			)
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(8.0, 4.0, 2.0),
			)
		val face =
			Face(side = BlockFacing.NORTH, textureCode = textureCode, rotation = 1, autoUV = true, snapUV = true)
		val updated = face.updateUV(element, context)

		assertEquals(0.0, updated.textureU)
		assertEquals(0.0, updated.textureV)
		assertEquals(4.0, updated.textureUEnd)
		assertEquals(8.0, updated.textureVEnd)
	}

	/**
	 * Asserts all four UV edges of a face.
	 */
	private fun assertFaceRectangle(face: Face, startU: Double, startV: Double, endU: Double, endV: Double) {
		assertEquals(startU, face.textureU, 1e-9)
		assertEquals(startV, face.textureV, 1e-9)
		assertEquals(endU, face.textureUEnd, 1e-9)
		assertEquals(endV, face.textureVEnd, 1e-9)
	}
}