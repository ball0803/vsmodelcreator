package at.vintagestory.modelcreator.format

import at.vintagestory.modelcreator.testkit.requireSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Drives the JSON document codec over the gitignored corpus samples that are present on disk.
 */
class VsmcJsonDocumentCorpusTest {
	/**
	 * Decodes model.sample, re-encodes it, and asserts every field survives the second read.
	 */
	@Test
	fun theModelSampleDocumentSurvivesADecodeEncodeDecodeRoundTrip() {
		val sampleFile = requireSample("model.sample")
		val registry = FormatRegistry.default
		val firstResult = registry.decode(sampleFile.name, sampleFile.readBytes())
		val firstDecoded =
			firstResult as? DocumentReadResult.Decoded
				?: fail("model.sample did not decode: ${sampleFile.path} -> $firstResult")
		val encoded = registry.encode(sampleFile.name, firstDecoded.document)
		val secondResult = registry.decode(sampleFile.name, encoded)
		val secondDecoded =
			secondResult as? DocumentReadResult.Decoded
				?: fail("the re-encoded model.sample did not decode: ${sampleFile.path} -> $secondResult")

		assertEquals(firstDecoded.document, secondDecoded.document)
		assertEquals(encoded.decodeToString(), registry.encode(sampleFile.name, secondDecoded.document).decodeToString())
	}
}