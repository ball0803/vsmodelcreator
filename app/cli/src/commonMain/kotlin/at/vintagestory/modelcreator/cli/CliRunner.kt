package at.vintagestory.modelcreator.cli

import at.vintagestory.modelcreator.interop.IngestOptions
import at.vintagestory.modelcreator.interop.ModelDiff
import at.vintagestory.modelcreator.interop.mesh.MeshBuilder
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * Runs the headless diagnostic CLI over the supplied in-memory IO callbacks.
 *
 * The callbacks keep the command logic free of a JVM filesystem so every command can be tested in
 * commonTest.  No command creates a GL context or loads the editor UI.
 *
 * @param List<String> args The raw command-line arguments.
 * @param Function readFile Reads a file's bytes, or returns null when it is missing or unreadable.
 * @param Function writeFile Writes a file's bytes, reserved for future commands; none writes today.
 * @param Function out Receives one output line at a time without a trailing newline.
 * @param Function err Receives one error line at a time without a trailing newline.
 * @return Int The process exit code: zero for success or warnings, one for a failed run, and two for a usage error.
 */
fun runCli(
	args: List<String>,
	readFile: (String) -> ByteArray?,
	writeFile: (String, ByteArray) -> Unit,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val parseResult = CliArgumentParser.parse(args)
	val parsed =
		when (parseResult) {
			is CliParseResult.Failed -> {
				err("error: ${parseResult.reason}")

				return CLI_EXIT_USAGE
			}

			is CliParseResult.Parsed -> {
				parseResult
			}
		}
	val explicitCommand = parsed.command
	val command =
		when {
			explicitCommand != null -> {
				explicitCommand
			}

			parsed.options.modelFile != null -> {
				CliCommand.Inspect
			}

			args.isEmpty() -> {
				emitUsage(out)

				return CLI_EXIT_SUCCESS
			}

			else -> {
				err("error: No recognized command.  Run 'help' for usage.")

				return CLI_EXIT_USAGE
			}
		}

	return when (command) {
		CliCommand.Help -> {
			emitUsage(out)

			CLI_EXIT_SUCCESS
		}

		CliCommand.Inspect -> {
			runInspect(parsed, readFile, out, err)
		}

		CliCommand.Validate -> {
			runValidate(parsed, readFile, out, err)
		}

		CliCommand.Mesh -> {
			runMesh(parsed, readFile, out, err)
		}

		CliCommand.Textures -> {
			runTextures(parsed, readFile, out, err)
		}

		CliCommand.Diff -> {
			runDiff(parsed, readFile, out, err)
		}
	}
}

/**
 * Resolves the document arguments for a command.
 *
 * Positional documents always win; the `-f` model file substitutes only when no positional document
 * is present, matching the Java flag's role as the default input.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @return List<String> The positional documents, or the `-f` file when no positional one exists.
 */
private fun resolveDocumentArguments(parsed: CliParseResult.Parsed): List<String> {
	val positional = parsed.documentArguments

	if (positional.isNotEmpty()) {
		return positional
	}

	val modelFile = parsed.options.modelFile

	if (modelFile != null) {
		return listOf(modelFile)
	}

	return emptyList()
}

/**
 * Resolves the single document argument a command requires, rejecting missing or extra arguments.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param CliCommand command The command being validated for error context.
 * @param Function err Receives one error line at a time.
 * @return String? The single document path, or null when the command should return a usage error.
 */
private fun resolveSingleDocument(
	parsed: CliParseResult.Parsed,
	command: CliCommand,
	err: (String) -> Unit,
): String? {
	val documents = resolveDocumentArguments(parsed)

	if (documents.isEmpty()) {
		err("error: Command ${command.token} requires a document path.")

		return null
	}

	if (documents.size > 1) {
		err("error: Command ${command.token} accepts one document path.")

		return null
	}

	return documents.first()
}

/**
 * Runs the inspect command and returns its exit code.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param Function readFile Reads file bytes.
 * @param Function out Receives output lines.
 * @param Function err Receives error lines.
 * @return Int Zero on success, one when the document is missing or cannot be decoded.
 */
private fun runInspect(
	parsed: CliParseResult.Parsed,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val fileName = resolveSingleDocument(parsed, CliCommand.Inspect, err)

	if (fileName == null) {
		return CLI_EXIT_USAGE
	}

	val options = parsed.options
	val outcome = loadDocument(fileName, readFile, IngestOptions(textureBasePath = options.texturePath))

	return when (outcome) {
		is CliDocumentOutcome.Failure -> {
			emitFailure(outcome, err)

			CLI_EXIT_FAILURE
		}

		is CliDocumentOutcome.Success -> {
			val model = outcome.model
			val flattened = flattenElements(model.elements)
			val textureRows = buildTextureRows(model)
			val rootNames = model.elements.map { element -> element.name.value }
			val rootsText = if (rootNames.isEmpty()) "none" else rootNames.joinToString(", ")
			val faceCount = flattened.sumOf { element -> element.faces.values.count { face -> face.enabled } }
			val attachmentCount = flattened.sumOf { element -> element.attachmentPoints.size }
			out("document: ${outcome.fileName}")
			out("format: ${outcome.formatId}")
			emitOptionContext(options, out)
			out("elements: ${flattened.size}")
			out("roots: ${rootNames.size} ($rootsText)")
			out("faces: $faceCount")
			out("textures: ${textureRows.size}")
			out("animations: ${model.animations.size}")
			out("attachments: $attachmentCount")
			out("default texture size: ${model.textureWidth}x${model.textureHeight}")
			emitTextureTable(textureRows, out)
			emitMissingTextures(textureRows, out)
			emitDiagnostics(outcome.warnings, outcome.unresolvedAnimationElements, outcome.ignoredKeys, out)

			CLI_EXIT_SUCCESS
		}
	}
}

/**
 * Runs the validate command and returns its exit code.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param Function readFile Reads file bytes.
 * @param Function out Receives output lines.
 * @param Function err Receives error lines.
 * @return Int Zero when the document decodes, even with warnings, and one on decode failure.
 */
private fun runValidate(
	parsed: CliParseResult.Parsed,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val fileName = resolveSingleDocument(parsed, CliCommand.Validate, err)

	if (fileName == null) {
		return CLI_EXIT_USAGE
	}

	val options = parsed.options
	val outcome = loadDocument(fileName, readFile, IngestOptions(textureBasePath = options.texturePath))

	return when (outcome) {
		is CliDocumentOutcome.Failure -> {
			emitFailure(outcome, err)

			CLI_EXIT_FAILURE
		}

		is CliDocumentOutcome.Success -> {
			out("document: ${outcome.fileName}")
			out("format: ${outcome.formatId}")
			out("status: valid")
			emitOptionContext(options, out)
			emitDiagnostics(outcome.warnings, outcome.unresolvedAnimationElements, outcome.ignoredKeys, out)

			CLI_EXIT_SUCCESS
		}
	}
}

/**
 * Runs the mesh command and returns its exit code.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param Function readFile Reads file bytes.
 * @param Function out Receives output lines.
 * @param Function err Receives error lines.
 * @return Int Zero on success, one when the document is missing or cannot be decoded.
 */
private fun runMesh(
	parsed: CliParseResult.Parsed,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val fileName = resolveSingleDocument(parsed, CliCommand.Mesh, err)

	if (fileName == null) {
		return CLI_EXIT_USAGE
	}

	val options = parsed.options
	val outcome = loadDocument(fileName, readFile, IngestOptions(textureBasePath = options.texturePath))

	return when (outcome) {
		is CliDocumentOutcome.Failure -> {
			emitFailure(outcome, err)

			CLI_EXIT_FAILURE
		}

		is CliDocumentOutcome.Success -> {
			val mesh = MeshBuilder.build(outcome.model)
			out("document: ${outcome.fileName}")
			out("format: ${outcome.formatId}")
			emitOptionContext(options, out)
			out("vertices: ${mesh.vertices.size}")
			out("indices: ${mesh.indices.size}")
			out("faces: ${mesh.faces.size}")
			out("bounds: ${formatElementBounds(flattenElements(outcome.model.elements))}")
			emitDiagnostics(outcome.warnings, outcome.unresolvedAnimationElements, outcome.ignoredKeys, out)

			CLI_EXIT_SUCCESS
		}
	}
}

/**
 * Runs the textures command and returns its exit code.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param Function readFile Reads document and texture file bytes.
 * @param Function out Receives output lines.
 * @param Function err Receives error lines.
 * @return Int Zero on success, one when the document is missing or cannot be decoded.
 */
private fun runTextures(
	parsed: CliParseResult.Parsed,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val fileName = resolveSingleDocument(parsed, CliCommand.Textures, err)

	if (fileName == null) {
		return CLI_EXIT_USAGE
	}

	val options = parsed.options
	val outcome = loadDocument(fileName, readFile, IngestOptions(textureBasePath = options.texturePath))

	return when (outcome) {
		is CliDocumentOutcome.Failure -> {
			emitFailure(outcome, err)

			CLI_EXIT_FAILURE
		}

		is CliDocumentOutcome.Success -> {
			val model = outcome.model
			val textureRows = buildTextureRows(model)
			out("document: ${outcome.fileName}")
			out("format: ${outcome.formatId}")
			emitOptionContext(options, out)
			out("default texture size: ${model.textureWidth}x${model.textureHeight}")
			emitTextureCheckTable(textureRows, readFile, out)
			emitMissingTextures(textureRows, out)
			emitDiagnostics(outcome.warnings, outcome.unresolvedAnimationElements, outcome.ignoredKeys, out)

			CLI_EXIT_SUCCESS
		}
	}
}

/**
 * Runs the diff command and returns its exit code.
 *
 * @param CliParseResult.Parsed parsed The parsed command line.
 * @param Function readFile Reads both document files.
 * @param Function out Receives output lines.
 * @param Function err Receives error lines.
 * @return Int Zero when both documents decode, one when either fails or fewer than two are given.
 */
private fun runDiff(
	parsed: CliParseResult.Parsed,
	readFile: (String) -> ByteArray?,
	out: (String) -> Unit,
	err: (String) -> Unit,
): Int {
	val documents = resolveDocumentArguments(parsed)

	if (documents.size < 2) {
		err("error: Command diff requires two document paths.")

		return CLI_EXIT_USAGE
	}

	if (documents.size > 2) {
		err("error: Command diff accepts two document paths.")

		return CLI_EXIT_USAGE
	}

	val options = parsed.options
	val ingestOptions = IngestOptions(textureBasePath = options.texturePath)
	val outcomeA = loadDocument(documents[0], readFile, ingestOptions)

	if (outcomeA is CliDocumentOutcome.Failure) {
		emitFailure(outcomeA, err)

		return CLI_EXIT_FAILURE
	}

	val outcomeB = loadDocument(documents[1], readFile, ingestOptions)

	if (outcomeB is CliDocumentOutcome.Failure) {
		emitFailure(outcomeB, err)

		return CLI_EXIT_FAILURE
	}

	val diff =
		ModelDiff.compare(
			(outcomeA as CliDocumentOutcome.Success).model,
			(outcomeB as CliDocumentOutcome.Success).model,
		)
	out("document A: ${outcomeA.fileName}")
	out("document B: ${outcomeB.fileName}")
	out("format A: ${outcomeA.formatId}")
	out("format B: ${outcomeB.formatId}")
	emitOptionContext(options, out)
	emitDiff(diff, out)

	return CLI_EXIT_SUCCESS
}

/**
 * Formats the bounding box of the flattened elements' corners, or none when there are no elements.
 *
 * The :cli module does not depend on :geometry, so it reads the runtime element corners directly
 * rather than reaching through a mesh vertex position whose type lives in :geometry.
 *
 * @param List<Element> elements The flattened elements whose document corners define the bounds.
 * @return String The formatted bounds line value.
 */
private fun formatElementBounds(elements: List<Element>): String {
	if (elements.isEmpty()) {
		return "none"
	}

	val firstFrom = elements.first().from
	val firstTo = elements.first().to
	var minX = minOf(firstFrom.x, firstTo.x)
	var minY = minOf(firstFrom.y, firstTo.y)
	var minZ = minOf(firstFrom.z, firstTo.z)
	var maxX = maxOf(firstFrom.x, firstTo.x)
	var maxY = maxOf(firstFrom.y, firstTo.y)
	var maxZ = maxOf(firstFrom.z, firstTo.z)

	for (element in elements) {
		minX = minOf(minX, element.from.x, element.to.x)
		minY = minOf(minY, element.from.y, element.to.y)
		minZ = minOf(minZ, element.from.z, element.to.z)
		maxX = maxOf(maxX, element.from.x, element.to.x)
		maxY = maxOf(maxY, element.from.y, element.to.y)
		maxZ = maxOf(maxZ, element.from.z, element.to.z)
	}

	return "min ($minX, $minY, $minZ) max ($maxX, $maxY, $maxZ)"
}