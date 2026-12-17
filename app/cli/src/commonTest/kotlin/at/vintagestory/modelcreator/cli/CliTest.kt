package at.vintagestory.modelcreator.cli

import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentAttachmentPoint
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentTextureSize
import at.vintagestory.modelcreator.format.document.DocumentUvRect
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CliTest {
	/**
	 * Extracts the Java flag token pairs and skips unknown tokens around the command.
	 */
	@Test
	fun parserExtractsJavaFlagPairsAndSkipsUnknownTokens() {
		val result =
			assertIs<CliParseResult.Parsed>(
				CliArgumentParser.parse(
					listOf(
						"-s",
						"shapes",
						"stale",
						"-t",
						"textures",
						"--verbose",
						"-f",
						"model.json",
						"inspect",
						"primary.json",
					),
				),
			)

		assertEquals(CliCommand.Inspect, result.command)
		assertEquals("shapes", result.options.shapePath)
		assertEquals("textures", result.options.texturePath)
		assertEquals("model.json", result.options.modelFile)
		assertEquals(listOf("primary.json"), result.documentArguments)
		assertTrue("stale" in result.unknownTokens)
		assertTrue("--verbose" in result.unknownTokens)
	}

	/**
	 * Rejects a trailing flag that has no value.
	 */
	@Test
	fun parserRejectsATrailingFlagWithoutAValue() {
		val result = assertIs<CliParseResult.Failed>(CliArgumentParser.parse(listOf("inspect", "-t")))

		assertTrue(result.reason.contains("-t"))
	}

	/**
	 * Prints the document summary counts and texture table for a valid synthetic document.
	 */
	@Test
	fun inspectPrintsCountsAndTextureTableForAValidDocument() {
		val run = runWithFiles(mapOf("model.json" to encodeDocument(cubeDocument())), listOf("inspect", "model.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("document: model.json"))
		assertTrue(output.contains("format: vsmc-json"))
		assertTrue(output.contains("elements: 1"))
		assertTrue(output.contains("roots: 1 (Cube)"))
		assertTrue(output.contains("faces: 6"))
		assertTrue(output.contains("textures: 1"))
		assertTrue(output.contains("animations: 1"))
		assertTrue(output.contains("attachments: 1"))
		assertTrue(output.contains("texture table:"))
		assertTrue(output.contains("  skin:"))
		assertTrue(output.contains("path: entity/player/skin"))
		assertTrue(output.contains("size: 32x16 (override)"))
		assertTrue(output.contains("missing textures: 0"))
	}

	/**
	 * Prints warnings, unresolved animation names, ignored keys, and missing textures.
	 */
	@Test
	fun inspectReportsDiagnosticsAndMissingTextures() {
		val document =
			cubeDocument(textures = mapOf("skin" to "entity/player/skin", "ghost" to "#absent")).copy(
				animations =
					listOf(
						DocumentAnimation(
							name = "Walk",
							quantityFrames = 10,
							keyframes =
								listOf(
									DocumentKeyframe(
										frame = 0,
										elements = mapOf("Missing" to DocumentKeyframeElement(offsetX = 1.0)),
									),
								),
						),
					),
			)
		val encoded =
			encodeDocument(document)
				.decodeToString()
				.replaceFirst("{", "{\n\t\"mysteryKey\": 1,")
				.encodeToByteArray()
		val run = runWithFiles(mapOf("model.json" to encoded), listOf("inspect", "model.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("missing textures: 1"))
		assertTrue(output.contains("ghost -> #absent"))
		assertTrue(output.contains("unresolved animation elements: 1"))
		assertTrue(output.contains("  Missing"))
		assertTrue(output.contains("ignored keys: 1"))
		assertTrue(output.contains("mysteryKey"))
		assertTrue(output.contains("warnings: 1"))
	}

	/**
	 * Exits zero on a decoded document with warnings and prints every warning.
	 */
	@Test
	fun validateAcceptsADocumentWithWarningsAndPrintsThem() {
		val document =
			cubeDocument().copy(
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
		val run = runWithFiles(mapOf("model.json" to encodeDocument(document)), listOf("validate", "model.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("status: valid"))
		assertTrue(output.contains("warnings: 1"))
		assertTrue(output.contains("unresolved animation elements: 1"))
		assertTrue(output.contains("Ghost"))
	}

	/**
	 * Exits non-zero and reports the failure on malformed document bytes.
	 */
	@Test
	fun validateRejectsMalformedBytesWithANonZeroExit() {
		val run =
			runWithFiles(
				mapOf("broken.json" to "{ not json".encodeToByteArray()),
				listOf("validate", "broken.json"),
			)
		val errors = run.errorLines.joinToString("\n")

		assertEquals(1, run.exitCode)
		assertTrue(errors.contains("status: failed"))
		assertTrue(errors.contains("error:"))
	}

	/**
	 * Prints twenty four vertices, thirty six indices, and six faces for one full cube.
	 */
	@Test
	fun meshPrintsTwentyFourVerticesForOneCube() {
		val run = runWithFiles(mapOf("model.json" to encodeDocument(cubeDocument())), listOf("mesh", "model.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("vertices: 24"))
		assertTrue(output.contains("indices: 36"))
		assertTrue(output.contains("faces: 6"))
		assertTrue(output.contains("bounds: min ("))
	}

	/**
	 * Lists the texture table with sizes and applies the texture path option.
	 */
	@Test
	fun texturesListsTheTextureTableAndHonoursThePathOptions() {
		val run =
			runWithFiles(
				mapOf("model.json" to encodeDocument(cubeDocument())),
				listOf("-t", "assets/textures", "-s", "assets/shapes", "textures", "model.json"),
			)
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("texture path: assets/textures"))
		assertTrue(output.contains("shape path: assets/shapes"))
		assertTrue(output.contains("  skin:"))
		assertTrue(output.contains("file: assets/textures/entity/player/skin.png"))
		assertTrue(output.contains("size: 32x16 (override)"))
		assertTrue(output.contains("pixels: unknown"))
	}

	/**
	 * Validates texture pixel dimensions through the PNG header and the interop rule.
	 */
	@Test
	fun texturesValidatesTextureDimensionsFromPngHeaders() {
		val document =
			cubeDocument(
				textures = mapOf("good" to "good", "bad" to "bad"),
				textureSizes = emptyMap(),
			)
		val files =
			mapOf(
				"model.json" to encodeDocument(document),
				"good.png" to pngHeader(16, 16),
				"bad.png" to pngHeader(10, 10),
			)
		val run = runWithFiles(files, listOf("textures", "model.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("pixels: 16x16"))
		assertTrue(output.contains("validation: valid (both dimensions are multiples of 8)"))
		assertTrue(output.contains("pixels: 10x10"))
		assertTrue(output.contains("validation: Cannot load this texture"))
		assertTrue(output.contains("(10x10)"))
	}

	/**
	 * Reports element changes between two different documents.
	 */
	@Test
	fun diffReportsChangesBetweenTwoDifferentDocuments() {
		val files =
			mapOf(
				"before.json" to encodeDocument(cubeDocument()),
				"after.json" to encodeDocument(cubeDocument(from = DocumentVector3(1.0, 0.0, 0.0))),
			)
		val run = runWithFiles(files, listOf("diff", "before.json", "after.json"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(0, run.exitCode)
		assertTrue(output.contains("changes: yes"))
		assertTrue(output.contains("elements:"))
		assertTrue(output.contains("changed Cube"))
		assertTrue(output.contains("from:"))
	}

	/**
	 * Resolves the model file option when no positional document is given and lets positional win.
	 */
	@Test
	fun modelFileOptionSubstitutesOnlyWhenNoPositionalDocumentIsGiven() {
		val encoded = encodeDocument(cubeDocument())
		val files = mapOf("primary.json" to encoded, "fallback.json" to encodeDocument(cubeDocument(name = "Fallback")))
		val flagged = runWithFiles(files, listOf("-f", "fallback.json", "inspect"))
		val trailing = runWithFiles(files, listOf("inspect", "-f", "fallback.json"))
		val defaulted = runWithFiles(files, listOf("-f", "fallback.json"))
		val both = runWithFiles(files, listOf("inspect", "primary.json", "-f", "fallback.json"))

		assertEquals(0, flagged.exitCode)
		assertTrue(flagged.outputLines.contains("document: fallback.json"))
		assertEquals(0, trailing.exitCode)
		assertTrue(trailing.outputLines.contains("document: fallback.json"))
		assertEquals(0, defaulted.exitCode)
		assertTrue(defaulted.outputLines.contains("document: fallback.json"))
		assertEquals(0, both.exitCode)
		assertTrue(both.outputLines.contains("document: primary.json"))
	}

	/**
	 * Prints usage for help and for no arguments with a zero exit code.
	 */
	@Test
	fun helpAndNoArgumentsPrintUsageAndExitZero() {
		val helpRun = runWithFiles(emptyMap(), listOf("help"))
		val noArgumentRun = runWithFiles(emptyMap(), emptyList())

		assertEquals(0, helpRun.exitCode)
		assertTrue(helpRun.outputLines.any { line -> line.contains("Usage: vsmc-cli") })
		assertTrue(helpRun.outputLines.any { line -> line.contains("inspect <document>") })
		assertEquals(0, noArgumentRun.exitCode)
		assertTrue(noArgumentRun.outputLines.any { line -> line.contains("Usage: vsmc-cli") })
		assertTrue(helpRun.writtenFiles.isEmpty())
	}

	/**
	 * Exits two on unknown commands and missing documents.
	 */
	@Test
	fun malformedInvocationsExitWithUsageStatus() {
		val unknownCommand = runWithFiles(emptyMap(), listOf("nonsense"))
		val missingDocument = runWithFiles(emptyMap(), listOf("inspect"))

		assertEquals(2, unknownCommand.exitCode)
		assertFalse(unknownCommand.errorLines.isEmpty())
		assertEquals(2, missingDocument.exitCode)
		assertTrue(missingDocument.errorLines.any { line -> line.contains("requires a document path") })
	}

	/**
	 * Exits two for malformed flags and wrong argument counts while document failures exit one.
	 */
	@Test
	fun usageErrorsExitTwoAndDocumentFailuresExitOne() {
		val encoded = encodeDocument(cubeDocument())
		val files = mapOf("a.json" to encoded, "b.json" to encoded)
		val trailingFlag = runWithFiles(emptyMap(), listOf("inspect", "-t"))
		val extraArgument = runWithFiles(files, listOf("inspect", "a.json", "b.json"))
		val tooFewForDiff = runWithFiles(files, listOf("diff", "a.json"))
		val tooManyForDiff = runWithFiles(files, listOf("diff", "a.json", "b.json", "extra.json"))
		val missingFile = runWithFiles(emptyMap(), listOf("inspect", "missing.json"))

		assertEquals(2, trailingFlag.exitCode)
		assertTrue(trailingFlag.errorLines.any { line -> line.contains("-t") })
		assertEquals(2, extraArgument.exitCode)
		assertTrue(extraArgument.errorLines.any { line -> line.contains("accepts one document path") })
		assertEquals(2, tooFewForDiff.exitCode)
		assertTrue(tooFewForDiff.errorLines.any { line -> line.contains("requires two document paths") })
		assertEquals(2, tooManyForDiff.exitCode)
		assertTrue(tooManyForDiff.errorLines.any { line -> line.contains("accepts two document paths") })
		assertEquals(1, missingFile.exitCode)
		assertTrue(missingFile.errorLines.any { line -> line.contains("status: failed") })
	}

	/**
	 * Prints the dedicated usage block listing every command and Java-compatible option.
	 */
	@Test
	fun usageTextListsEveryCommandAndOption() {
		val run = runWithFiles(emptyMap(), listOf("help"))
		val output = run.outputLines.joinToString("\n")

		assertEquals(cliUsageText().split('\n'), run.outputLines)
		assertTrue(output.contains("inspect <document>"))
		assertTrue(output.contains("validate <document>"))
		assertTrue(output.contains("mesh <document>"))
		assertTrue(output.contains("textures <document>"))
		assertTrue(output.contains("diff <documentA> <documentB>"))
		assertTrue(output.contains("-f <modelFile>"))
		assertTrue(output.contains("-t <texturePath>"))
		assertTrue(output.contains("-s <shapePath>"))
		assertTrue(output.contains("extra document arguments are rejected"))
	}

	/**
	 * Builds a cube document whose six faces are enabled and whose animation resolves.
	 */
	private fun cubeDocument(
		name: String = "Cube",
		from: DocumentVector3 = DocumentVector3(0.0, 0.0, 0.0),
		to: DocumentVector3 = DocumentVector3(16.0, 16.0, 16.0),
		textures: Map<String, String> = mapOf("skin" to "entity/player/skin"),
		textureSizes: Map<String, DocumentTextureSize> = mapOf("skin" to DocumentTextureSize(32, 16)),
	): VsmcDocument =
		VsmcDocument(
			textureWidth = 16,
			textureHeight = 16,
			textures = textures,
			textureSizes = textureSizes,
			elements =
				listOf(
					DocumentElement(
						name = name,
						from = from,
						to = to,
						faces =
							DocumentFaceSide.entries.associateWith { side ->
								DocumentFace(
									textureCode = "skin",
									uv = DocumentUvRect(0.0, 0.0, 16.0, 16.0),
								)
							},
						attachmentPoints = listOf(DocumentAttachmentPoint(code = "hand")),
					),
				),
			animations =
				listOf(
					DocumentAnimation(
						name = "Idle",
						quantityFrames = 10,
						keyframes =
							listOf(
								DocumentKeyframe(
									frame = 0,
									elements = mapOf(name to DocumentKeyframeElement(offsetX = 1.0)),
								),
							),
					),
				),
		)

	/**
	 * Encodes a typed document through the shared format registry.
	 */
	private fun encodeDocument(document: VsmcDocument, fileName: String = "model.json"): ByteArray =
		FormatRegistry.default.encode(fileName, document)

	/**
	 * Runs the CLI against an in-memory file map and collects its output lines.
	 */
	private fun runWithFiles(files: Map<String, ByteArray>, arguments: List<String>): CliRunResult {
		val writtenFiles = LinkedHashMap<String, ByteArray>()
		val outputLines = ArrayList<String>()
		val errorLines = ArrayList<String>()
		val exitCode =
			runCli(
				args = arguments,
				readFile = { fileName -> files[fileName] },
				writeFile = { fileName, content -> writtenFiles[fileName] = content },
				out = { line -> outputLines += line },
				err = { line -> errorLines += line },
			)

		return CliRunResult(
			exitCode = exitCode,
			outputLines = outputLines,
			errorLines = errorLines,
			writtenFiles = writtenFiles,
		)
	}

	/**
	 * Builds a minimal PNG header whose IHDR chunk carries the supplied dimensions.
	 */
	private fun pngHeader(width: Int, height: Int): ByteArray {
		val header = ByteArray(24)
		val signature = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

		for (index in signature.indices) {
			header[index] = signature[index].toByte()
		}

		val chunkType = "IHDR".encodeToByteArray()

		for (index in chunkType.indices) {
			header[12 + index] = chunkType[index]
		}

		writeBigEndianInt(header, 16, width)
		writeBigEndianInt(header, 20, height)

		return header
	}

	/**
	 * Writes a big-endian 32-bit integer into a test PNG header.
	 */
	private fun writeBigEndianInt(target: ByteArray, offset: Int, value: Int) {
		target[offset] = (value ushr 24).toByte()
		target[offset + 1] = (value ushr 16).toByte()
		target[offset + 2] = (value ushr 8).toByte()
		target[offset + 3] = value.toByte()
	}
}

/**
 * The collected result of one in-memory CLI run.
 *
 * @property Int exitCode The exit code returned by runCli.
 * @property List<String> outputLines The captured standard output lines.
 * @property List<String> errorLines The captured standard error lines.
 * @property Map<String, ByteArray> writtenFiles The files written through the callback.
 */
private data class CliRunResult(
	val exitCode: Int,
	val outputLines: List<String>,
	val errorLines: List<String>,
	val writtenFiles: Map<String, ByteArray>,
)