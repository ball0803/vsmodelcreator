package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IngestTest {
	/**
	 * Picks the codec from the json extension and converts the decoded document into a runtime model.
	 */
	@Test
	fun ingestPicksTheCodecByExtensionAndConvertsTheDocument() {
		val json =
			"""
			{
				"elements": [
					{
						"name": "Cube",
						"from": [0, 0, 0],
						"to": [4, 4, 4],
						"faces": {
							"north": { "texture": "#skin", "uv": [0, 0, 4, 4] }
						}
					}
				],
				"textures": { "skin": "entity/player/skin" }
			}
			""".trimIndent()
		val result = ingest("model.json", json.encodeToByteArray())
		val ingested = assertIs<IngestResult.Ingested>(result)
		val element = ingested.model.elements.single()

		assertEquals(ElementId("Cube"), element.name)
		assertTrue(element.faces.getValue(BlockFacing.NORTH).enabled)
		assertEquals(TextureCode("skin"), element.faces.getValue(BlockFacing.NORTH).textureCode)
		assertEquals("entity/player/skin.png", ingested.model.textures.getValue(TextureCode("skin")).filePath)
		assertTrue(ingested.warnings.isEmpty())
		assertTrue(ingested.ignoredKeys.isEmpty())
	}

	/**
	 * Fails gracefully on malformed bytes and on a file name no codec claims.
	 */
	@Test
	fun ingestFailsGracefullyOnMalformedBytesAndUnknownExtensions() {
		val failed = assertIs<IngestResult.Failed>(ingest("broken.json", "{ not json".encodeToByteArray()))

		assertNull(failed.model)
		assertTrue(failed.failureReason.isNotBlank())

		val unknown = assertIs<IngestResult.Failed>(ingest("model.unknown", "plain text".encodeToByteArray()))

		assertTrue(unknown.failureReason.contains("No codec"))
	}

	/**
	 * Propagates unresolved animation element names, warnings, and ignored keys onto the ingest result.
	 */
	@Test
	fun ingestPropagatesUnresolvedAnimationElementsWarningsAndIgnoredKeys() {
		val json =
			"""
			{
				"unknownRoot": 1,
				"elements": [
					{ "name": "Cube", "from": [0, 0, 0], "to": [1, 1, 1] }
				],
				"animations": [
					{
						"name": "Walk",
						"code": "walk",
						"quantityframes": 30,
						"onActivityStopped": "Rewind",
						"onAnimationEnd": "Repeat",
						"keyframes": [
							{ "frame": 2, "elements": { "Ghost": { "offsetX": 1.0 } } }
						]
					}
				]
			}
			""".trimIndent()
		val result = ingest("model.json", json.encodeToByteArray())
		val ingested = assertIs<IngestResult.Ingested>(result)

		assertEquals(setOf("Ghost"), ingested.unresolvedAnimationElements)
		assertTrue(ingested.warnings.any { warning -> warning.contains("Ghost") })
		assertTrue(ingested.ignoredKeys.any { key -> key.contains("unknownRoot") })
		assertTrue(ingested.model.animations.single().keyframes.single().elements.isEmpty())
	}

	/**
	 * Reports unresolved keyframe element names when ingesting a typed document directly.
	 */
	@Test
	fun ingestDocumentReportsUnresolvedKeyframeElementsDirectly() {
		val document =
			VsmcDocument(
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(1.0, 1.0, 1.0),
						),
					),
				animations =
					listOf(
						DocumentAnimation(
							name = "Walk",
							quantityFrames = 10,
							keyframes =
								listOf(
									DocumentKeyframe(
										frame = 0,
										elements = mapOf("Ghost" to DocumentKeyframeElement(offsetX = 1.0)),
									),
								),
						),
					),
			)
		val result = ingest(document)
		val ingested = assertIs<IngestResult.Ingested>(result)

		assertEquals(setOf("Ghost"), ingested.unresolvedAnimationElements)
		assertTrue(ingested.warnings.single().contains("Ghost"))
	}

	/**
	 * Marks textures missing when the file probe rejects them and records the project type and base path.
	 */
	@Test
	fun ingestUsesTheOptionalTextureFileProbeProjectTypeAndBasePath() {
		val document =
			VsmcDocument(
				textures = mapOf("present" to "entity/present", "missing" to "entity/missing"),
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(1.0, 1.0, 1.0),
							faces = mapOf(DocumentFaceSide.NORTH to DocumentFace(textureCode = "present")),
						),
					),
			)
		val options =
			IngestOptions(
				textureBasePath = "/textures",
				projectType = "backdrop",
				textureFileExists = { path -> path == "/textures/entity/present.png" },
			)
		val result = assertIs<IngestResult.Ingested>(ingest(document, options))

		assertEquals("/textures", result.model.textureBasePath)
		assertEquals("/textures/entity/present.png", result.model.textures.getValue(TextureCode("present")).filePath)
		assertEquals("backdrop", result.model.textures.getValue(TextureCode("present")).projectType)
		assertTrue(result.model.textures.containsKey(TextureCode("missing")).not())
		assertEquals("entity/missing", result.model.missingTextures.getValue(TextureCode("missing")))
		assertEquals("backdrop", result.model.elements.single().faces.getValue(BlockFacing.NORTH).projectType)
		assertEquals("backdrop", result.model.elements.single().faces.getValue(BlockFacing.SOUTH).projectType)
	}

	/**
	 * Preserves the authored animation code casing on the runtime model until export lowercases it.
	 */
	@Test
	fun ingestPreservesTheAuthoredAnimationCodeCasing() {
		val document = VsmcDocument(animations = listOf(DocumentAnimation(name = "Idle", code = "IdLe", quantityFrames = 5)))
		val model = DocumentToModel.convert(document)

		assertEquals("IdLe", model.animations.single().code)
	}
}