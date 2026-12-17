package at.vintagestory.modelcreator.ui.texture

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TextureImportTest {
	/** Reconciles an imported texture with its pixel dimensions, voxel size, and project type. */
	@Test
	fun importedTextureRecordsPixelDimensionsAndVoxelSize() {
		val document = EditorDocument(textureWidth = 16, textureHeight = 16)
		val update =
			applyImportedTexture(
				document = document,
				filePath = "/base/entity/tree.png",
				pixelWidth = 32,
				pixelHeight = 16,
				textureBasePath = "/base",
				noTextureScale = 2,
				projectType = "normal",
			)
		val entry = assertNotNull(update.document.texturesByCode[TextureCode("tree")])
		val size = assertNotNull(update.document.textureSizes[TextureCode("tree")])

		assertEquals(TextureCode("tree"), update.code)
		assertEquals(32, entry.width)
		assertEquals(16, entry.height)
		assertEquals("normal", entry.projectType)
		assertEquals(16.0, size.width, 0.0001)
		assertEquals(8.0, size.height, 0.0001)
	}

	/** Reclaims a missing texture code whose file name matches the imported file. */
	@Test
	fun importedTextureReclaimsAMatchingMissingCode() {
		val document =
			EditorDocument(
				missingTexturesByCode = mapOf(TextureCode("body") to "entity/player/tree"),
			)
		val update =
			applyImportedTexture(
				document = document,
				filePath = "/base/entity/player/tree.png",
				pixelWidth = 16,
				pixelHeight = 16,
				textureBasePath = "/base",
			)

		assertEquals(TextureCode("body"), update.code)
		assertEquals(TextureCode("body"), update.document.texturesByCode.keys.single())
		assertEquals(emptyMap(), update.document.missingTexturesByCode)
	}

	/** Adds a numbered suffix when a different file already owns the derived code. */
	@Test
	fun importedTextureGetsANumberedSuffixOnCollision() {
		val document =
			EditorDocument(
				texturesByCode =
					mapOf(
						TextureCode("bark") to
							TextureEntry(
								code = TextureCode("bark"),
								filePath = "/base/other/bark.png",
								width = 16,
								height = 16,
							),
					),
			)
		val update =
			applyImportedTexture(
				document = document,
				filePath = "/base/bark.png",
				pixelWidth = 16,
				pixelHeight = 16,
				textureBasePath = "/base",
			)

		assertEquals(TextureCode("bark2"), update.code)
		assertNotNull(update.document.texturesByCode[TextureCode("bark2")])
	}
}