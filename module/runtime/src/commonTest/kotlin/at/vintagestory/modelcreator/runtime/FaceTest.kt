package at.vintagestory.modelcreator.runtime

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FaceTest {
	/**
	 * Pins the face defaults to an enabled, automatically unwrapped 16-unit rectangle.
	 */
	@Test
	fun aFaceStartsWithAnEnabledAutomaticUvRectangle() {
		val face = Face(side = BlockFacing.EAST)

		assertEquals(BlockFacing.EAST, face.side)
		assertEquals(TextureCode(""), face.textureCode)
		assertEquals(0.0, face.textureU)
		assertEquals(0.0, face.textureV)
		assertEquals(16.0, face.textureUEnd)
		assertEquals(16.0, face.textureVEnd)
		assertTrue(face.enabled)
		assertTrue(face.autoUV)
		assertTrue(face.snapUV)
		assertTrue(face.frostable)
		assertFalse(face.cullface)
		assertFalse(face.textureBound)
		assertEquals(-1, face.hoveredVertex)
		assertEquals("normal", face.projectType)
		assertNull(face.windModes)
		assertNull(face.windData)
	}

	/**
	 * Pins an element to having one default face per block side.
	 */
	@Test
	fun anElementStartsWithSixFacesKeyedBySide() {
		val element = Element()

		assertEquals(6, element.faces.size)
		assertEquals(BlockFacing.entries.toSet(), element.faces.keys)
		assertEquals(BlockFacing.NORTH, element.face(BlockFacing.NORTH).side)
		assertEquals(BlockFacing.DOWN, element.face(BlockFacing.DOWN).side)
	}

	/**
	 * Pins the vertex and UV geometry tables to their six-side sizes and contents.
	 */
	@Test
	fun cubeGeometryTablesKeepAllSixSides() {
		assertEquals(72, Face.cubeVertices.size)
		assertEquals(48, Face.cubeUVCoords.size)
		assertEquals(4, Face.uvRotations.size)
		assertEquals(listOf(0, 1, 2, 3), Face.uvRotations.first())
		assertEquals(listOf(3, 0, 1, 2), Face.uvRotations.last())
	}

	/**
	 * Pins a texture entry to its code, path, project kind, and pixel dimensions.
	 */
	@Test
	fun aTextureEntryKeepsItsCodePathAndDimensions() {
		val entry =
			TextureEntry(
				code = TextureCode("skin"),
				filePath = "entity/player/skin",
				projectType = "backdrop",
				width = 64,
				height = 32,
			)

		assertEquals(TextureCode("skin"), entry.code)
		assertEquals("entity/player/skin", entry.filePath)
		assertEquals("backdrop", entry.projectType)
		assertEquals(64, entry.width)
		assertEquals(32, entry.height)
	}
}