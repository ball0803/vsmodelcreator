package at.vintagestory.modelcreator.format

import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormatRegistryTest {
	/**
	 * Selects the VSMC JSON codec from a JSON file extension ignoring case.
	 */
	@Test
	fun theFormatRegistryFindsTheVsmcCodecByJsonExtension() {
		val codec = FormatRegistry.default.codecFor("models/quadruped.json")

		assertNotNull(codec)
		assertEquals("vsmc-json", codec.formatId)
		assertEquals("vsmc-json", FormatRegistry.default.codecFor("MODEL.JSON")?.formatId)
		assertTrue(codec.extensions.contains("json"))
	}

	/**
	 * Selects the VSMC JSON codec from JSON object content when the extension is unknown.
	 */
	@Test
	fun theFormatRegistryFindsTheVsmcCodecByJsonContent() {
		val content = """{ "elements": [] }""".encodeToByteArray()

		assertEquals("vsmc-json", FormatRegistry.default.codecFor("model.unknown", content)?.formatId)
	}

	/**
	 * Answers null when neither the extension nor the content belongs to a registered codec.
	 */
	@Test
	fun theFormatRegistryRejectsUnknownExtensionAndContent() {
		assertNull(FormatRegistry.default.codecFor("model.unknown", "plain text".encodeToByteArray()))
		assertNull(FormatRegistry.default.codecFor("model.unknown"))
	}

	/**
	 * Dispatches a document read and write through the registry by file name.
	 */
	@Test
	fun theFormatRegistryDispatchesDocumentBytesThroughTheVsmcCodec() {
		val document =
			VsmcDocument(
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(4.0, 4.0, 4.0),
						),
					),
			)
		val bytes = FormatRegistry.default.encode("cube.json", document)
		val result = FormatRegistry.default.decode("cube.json", bytes) as DocumentReadResult.Decoded

		assertEquals(document, result.document)
	}

	/**
	 * Prefers a matching codec's content over the extension named by the file.
	 */
	@Test
	fun theFormatRegistryPrefersContentOverTheFileExtension() {
		val alpha = FakeDocumentCodec(formatId = "alpha", claimedExtension = "alpha", magic = "ALPHA".encodeToByteArray())
		val beta = FakeDocumentCodec(formatId = "beta", claimedExtension = "beta", magic = "BETA".encodeToByteArray())
		val registry = FormatRegistry(listOf(alpha, beta))

		val selected = registry.codecFor("model.alpha", "BETA payload".encodeToByteArray())

		assertEquals("beta", selected?.formatId)
	}

	/**
	 * Falls back to the file extension when no codec recognizes the content.
	 */
	@Test
	fun theFormatRegistryFallsBackToTheFileExtensionForUnrecognizedContent() {
		val alpha = FakeDocumentCodec(formatId = "alpha", claimedExtension = "alpha", magic = "ALPHA".encodeToByteArray())
		val beta = FakeDocumentCodec(formatId = "beta", claimedExtension = "beta", magic = "BETA".encodeToByteArray())
		val registry = FormatRegistry(listOf(alpha, beta))

		val selected = registry.codecFor("model.alpha", "plain text".encodeToByteArray())

		assertEquals("alpha", selected?.formatId)
	}

	/**
	 * Exposes every registered file kind, its extensions, and its role through the registry.
	 */
	@Test
	fun theFormatRegistryExposesFileKindsExtensionsAndRoles() {
		assertEquals(
			listOf(FileKind.VsmcJson, FileKind.Png, FileKind.ColorConfig),
			FormatRegistry.default.kinds,
		)
		assertEquals(FileKind.VsmcJson, FormatRegistry.default.kindForFileName("MODEL.JSON"))
		assertEquals(FileKind.Png, FormatRegistry.default.kindForFileName("textures/skin.png"))
		assertEquals(FileKind.ColorConfig, FormatRegistry.default.kindForFileName("colors.jsonc"))
		assertNull(FormatRegistry.default.kindForFileName("model.txt"))
		assertEquals(listOf("json", "png", "jsonc"), FormatRegistry.default.readableExtensions())
		assertEquals(listOf("json"), FormatRegistry.default.extensionsFor(FileRole.Document))
		assertEquals(listOf("png"), FormatRegistry.default.extensionsFor(FileRole.Artwork))
		assertEquals(listOf("jsonc"), FormatRegistry.default.extensionsFor(FileRole.Sidecar))
		assertEquals("vsmc-json", FormatRegistry.default.forKind(FileKind.VsmcJson)?.formatId)
		assertNull(FormatRegistry.default.forKind(FileKind.Png))
		assertEquals(FileKind.VsmcJson, FormatRegistry.default.forKind(FileKind.VsmcJson)?.kind)
		assertTrue(FormatRegistry.default.codecs.single().role == FileRole.Document)
	}
}

/**
 * A minimal document codec for registry detection tests.
 *
 * @property String formatId The codec id returned by detection.
 * @property String claimedExtension The single extension this codec claims.
 * @property ByteArray magic The leading bytes this codec recognizes as content.
 */
private class FakeDocumentCodec(
	override val formatId: String,
	claimedExtension: String,
	private val magic: ByteArray,
) : DocumentCodec {
	override val kind: FileKind = FileKind.VsmcJson

	override val extensions: Set<String> = setOf(claimedExtension)

	override fun matchesContent(content: ByteArray): Boolean =
		content.size >= magic.size && magic.indices.all { index -> content[index] == magic[index] }

	override fun decode(content: ByteArray): DocumentReadResult = DocumentReadResult.Decoded(VsmcDocument())

	override fun encode(document: VsmcDocument, options: VsmcWriteOptions): ByteArray = ByteArray(0)
}