package at.vintagestory.modelcreator.cli

/**
 * The Java-compatible option values extracted from a command line.
 *
 * The diagnostic CLI has no settings dependency, so these values apply to one invocation and are
 * never persisted.  The `-s` shape path has no field in IngestOptions; commands that accept it
 * echo it in their report so it is not silently ignored.
 *
 * @property String? shapePath The shape base path from `-s`, accepted for Java compatibility.
 * @property String? texturePath The texture base path from `-t`, forwarded to IngestOptions.
 * @property String? modelFile The document input from `-f`, used when no positional document is given.
 */
data class CliOptions(
	val shapePath: String? = null,
	val texturePath: String? = null,
	val modelFile: String? = null,
)

/**
 * The outcome of parsing the raw command-line arguments.
 */
sealed interface CliParseResult {
	/**
	 * A successfully parsed command line.
	 *
	 * @property CliCommand? command The recognized command, or null when no command token was given.
	 * @property List<String> documentArguments The positional tokens after the command.
	 * @property CliOptions options The extracted Java-compatible option values.
	 * @property List<String> unknownTokens The unrecognized tokens that were skipped.
	 */
	data class Parsed(
		val command: CliCommand?,
		val documentArguments: List<String>,
		val options: CliOptions,
		val unknownTokens: List<String>,
	) : CliParseResult

	/**
	 * A command line that could not be parsed.
	 *
	 * @property String reason What made the arguments malformed.
	 */
	data class Failed(
		val reason: String,
	) : CliParseResult
}

/**
 * Parses the diagnostic CLI arguments with the Java ModelCreator's option rules.
 */
object CliArgumentParser {
	/**
	 * Parses raw arguments into a command, positional documents, and Java-compatible options.
	 *
	 * The `-s`, `-t`, and `-f` flags are token pairs consumed anywhere on the line, matching the
	 * Java ModelCreator loop.  Unknown option tokens are collected and skipped, and positional
	 * tokens before the command are treated as stale noise.  The first recognized command token
	 * wins, and every positional token after it becomes a document argument.
	 *
	 * @param List<String> arguments The raw command-line arguments.
	 * @return CliParseResult The parsed pieces or the reason the arguments are malformed.
	 */
	fun parse(arguments: List<String>): CliParseResult {
		var shapePath: String? = null
		var texturePath: String? = null
		var modelFile: String? = null
		var helpRequested = false
		val positionalTokens = ArrayList<String>()
		val unknownTokens = ArrayList<String>()
		var argumentIndex = 0

		while (argumentIndex < arguments.size) {
			val token = arguments[argumentIndex]

			when (token) {
				"-s" -> {
					val value = arguments.getOrNull(argumentIndex + 1)

					if (value == null) {
						return CliParseResult.Failed("Option -s requires a shape path value.")
					}

					shapePath = value
					argumentIndex += 2
				}

				"-t" -> {
					val value = arguments.getOrNull(argumentIndex + 1)

					if (value == null) {
						return CliParseResult.Failed("Option -t requires a texture path value.")
					}

					texturePath = value
					argumentIndex += 2
				}

				"-f" -> {
					val value = arguments.getOrNull(argumentIndex + 1)

					if (value == null) {
						return CliParseResult.Failed("Option -f requires a model file path value.")
					}

					modelFile = value
					argumentIndex += 2
				}

				"--help", "-h" -> {
					helpRequested = true
					argumentIndex++
				}

				else -> {
					if (token.startsWith("-") && token.length > 1) {
						unknownTokens += token
					} else {
						positionalTokens += token
					}

					argumentIndex++
				}
			}
		}

		val options = CliOptions(shapePath = shapePath, texturePath = texturePath, modelFile = modelFile)

		if (helpRequested) {
			return CliParseResult.Parsed(
				command = CliCommand.Help,
				documentArguments = emptyList(),
				options = options,
				unknownTokens = unknownTokens,
			)
		}

		var command: CliCommand? = null
		var commandIndex = -1

		for (position in positionalTokens.indices) {
			val matchedCommand = CliCommand.fromToken(positionalTokens[position])

			if (matchedCommand != null) {
				command = matchedCommand
				commandIndex = position

				break
			}
		}

		val resolvedCommand = command

		if (resolvedCommand == null) {
			unknownTokens += positionalTokens

			return CliParseResult.Parsed(
				command = null,
				documentArguments = emptyList(),
				options = options,
				unknownTokens = unknownTokens,
			)
		}

		unknownTokens += positionalTokens.take(commandIndex)

		return CliParseResult.Parsed(
			command = resolvedCommand,
			documentArguments = positionalTokens.drop(commandIndex + 1),
			options = options,
			unknownTokens = unknownTokens,
		)
	}
}