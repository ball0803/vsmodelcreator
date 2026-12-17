package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextureReconcileTest {
	/**
	 * Resolves a hash texture alias into its target path while keeping the alias on the missing list.
	 */
	@Test
	fun aHashTextureAliasCopiesTheTargetPathAndStaysInTheMissingList() {
		val document =
			VsmcDocument(
				textures =
					mapOf(
						"skin" to "entity/player/skin",
						"copy" to "#skin",
					),
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(1.0, 1.0, 1.0),
							faces = mapOf(DocumentFaceSide.NORTH to DocumentFace(textureCode = "skin")),
						),
					),
			)
		val model = DocumentToModel.convert(document)

		assertEquals("entity/player/skin.png", model.textures.getValue(TextureCode("skin")).filePath)
		assertEquals("entity/player/skin", model.texturePaths.getValue(TextureCode("copy")))
		assertEquals("#skin", model.missingTextures.getValue(TextureCode("copy")))
		assertFalse(model.textures.containsKey(TextureCode("copy")))

		val forwardAliasDocument =
			VsmcDocument(
				textures =
					mapOf(
						"early" to "#late",
						"late" to "late/path",
					),
			)
		val forwardAliasModel = DocumentToModel.convert(forwardAliasDocument)

		assertEquals("#late", forwardAliasModel.missingTextures.getValue(TextureCode("early")))
		assertFalse(forwardAliasModel.texturePaths.containsKey(TextureCode("early")))
	}

	/**
	 * Refuses a discovered texture whose width or height is not a multiple of eight.
	 */
	@Test
	fun reconcileRefusesATextureWhoseDimensionsAreNotMultiplesOfEight() {
		val result =
			TextureReconcile.reconcile(
				RuntimeModel(),
				listOf(DiscoveredTexture(code = "bad", filePath = "bad.png", pixelWidth = 10, pixelHeight = 12)),
			)

		assertTrue(result.accepted.isEmpty())
		assertEquals(1, result.rejected.size)
		assertEquals(
			"Cannot load this texture, the width or length is not a multiple of 8 (12x10)",
			result.rejected.single().reason,
		)
		assertTrue(result.model.textures.isEmpty())
	}

	/**
	 * Assigns the next numbered code on a path collision and keys the recorded size by the assigned code.
	 */
	@Test
	fun reconcileAssignsANumberedCodeWhenACodeCollidesWithADifferentPath() {
		val model =
			RuntimeModel(
				textures = mapOf(TextureCode("skin") to TextureEntry(code = TextureCode("skin"), filePath = "old.png")),
				texturePaths = mapOf(TextureCode("skin") to "old"),
			)
		val result =
			TextureReconcile.reconcile(
				model,
				listOf(DiscoveredTexture(code = "skin", filePath = "new.png", pixelWidth = 16, pixelHeight = 16)),
			)
		val accepted = result.accepted.single()

		assertEquals(TextureCode("skin2"), accepted.code)
		assertFalse(accepted.isNew)
		assertEquals("old.png", result.model.textures.getValue(TextureCode("skin")).filePath)
		assertEquals("new.png", result.model.textures.getValue(TextureCode("skin2")).filePath)
		assertEquals(TextureSize(8, 8), result.model.textureSizes.getValue(TextureCode("skin2")))
	}

	/**
	 * Reclaims a missing texture code when a discovered file name matches the missing sub-path's file name.
	 */
	@Test
	fun reconcileReclaimsAMissingCodeWhoseFileNameMatchesTheDiscoveredTexture() {
		val model =
			RuntimeModel(
				missingTextures = mapOf(TextureCode("body") to "entity/player/skin"),
			)
		val result =
			TextureReconcile.reconcile(
				model,
				listOf(DiscoveredTexture(filePath = "assets/textures/entity/player/skin.png", pixelWidth = 16, pixelHeight = 16)),
			)
		val accepted = result.accepted.single()

		assertEquals(TextureCode("body"), accepted.code)
		assertTrue(accepted.reclaimedMissingCode)
		assertTrue(accepted.isNew)
		assertEquals("assets/textures/entity/player/skin.png", result.model.textures.getValue(TextureCode("body")).filePath)
		assertEquals("entity/player/skin", result.model.texturePaths.getValue(TextureCode("body")))
		assertTrue(result.model.missingTextures.isEmpty())
	}

	/**
	 * Removes texture entries and size records no face in the tree refers to.
	 */
	@Test
	fun clearUnusedTexturesDropsCodesNoFaceUses() {
		val model =
			RuntimeModel(
				elements =
					listOf(
						Element(
							faces =
								mapOf(
									BlockFacing.NORTH to Face(side = BlockFacing.NORTH, textureCode = TextureCode("skin")),
								),
						),
					),
				textures =
					mapOf(
						TextureCode("skin") to TextureEntry(code = TextureCode("skin"), filePath = "skin.png"),
						TextureCode("unused") to TextureEntry(code = TextureCode("unused"), filePath = "unused.png"),
					),
				texturePaths =
					mapOf(
						TextureCode("skin") to "skin",
						TextureCode("unused") to "unused",
					),
				textureSizes =
					mapOf(
						TextureCode("skin") to TextureSize(16, 16),
						TextureCode("unused") to TextureSize(8, 8),
					),
			)
		val cleared = TextureReconcile.clearUnusedTextures(model)

		assertEquals(setOf(TextureCode("skin")), cleared.textures.keys)
		assertEquals(setOf(TextureCode("skin")), cleared.texturePaths.keys)
		assertEquals(setOf(TextureCode("skin")), cleared.textureSizes.keys)
	}

	/**
	 * Refreshes one existing texture entry on re-import and refuses an invalid replacement without touching the model.
	 */
	@Test
	fun reimportRefreshesTheEntryAndRefusesAnInvalidReplacement() {
		val element = Element(name = ElementId("Body"))
		val model =
			RuntimeModel(
				elements = listOf(element),
				textures =
					mapOf(
						TextureCode("skin") to
							TextureEntry(
								code = TextureCode("skin"),
								filePath = "skin.png",
								width = 16,
								height = 16,
							),
					),
				textureSizes = mapOf(TextureCode("skin") to TextureSize(8, 8)),
			)
		val refreshed =
			TextureReconcile.reimportTexture(
				model,
				TextureCode("skin"),
				DiscoveredTexture(code = "skin", filePath = "skin.png", pixelWidth = 32, pixelHeight = 24),
			)

		assertTrue(refreshed.accepted)
		assertEquals(32, refreshed.model.textures.getValue(TextureCode("skin")).width)
		assertEquals(24, refreshed.model.textures.getValue(TextureCode("skin")).height)
		assertEquals(model.elements, refreshed.model.elements)
		assertEquals(TextureSize(8, 8), refreshed.model.textureSizes.getValue(TextureCode("skin")))
		assertNull(refreshed.rejected)

		val refused =
			TextureReconcile.reimportTexture(
				refreshed.model,
				TextureCode("skin"),
				DiscoveredTexture(code = "skin", filePath = "skin.png", pixelWidth = 10, pixelHeight = 16),
			)

		assertFalse(refused.accepted)
		assertEquals(refreshed.model, refused.model)
		assertTrue(refused.rejected?.reason?.contains("multiple of 8") == true)
	}

	/**
	 * Strips the configured texture base directory from a newly reconciled sub-path like the Java exporter.
	 */
	@Test
	fun reconcileStripsTheTextureBasePathFromTheDerivedSubPath() {
		val model = RuntimeModel(textureBasePath = "/home/artist/textures")
		val result =
			TextureReconcile.reconcile(
				model,
				listOf(
					DiscoveredTexture(
						code = "skin",
						filePath = "/home/artist/textures/entity/player/skin.png",
						pixelWidth = 16,
						pixelHeight = 16,
					),
				),
			)
		assertEquals("entity/player/skin", result.model.texturePaths.getValue(TextureCode("skin")))
	}
}