package at.vintagestory.modelcreator.desktop

/**
 * The Java-compatible launch options extracted from the desktop command line.
 *
 * The `-s` and `-t` values are persisted into the settings so they stay the texture and shape base
 * directories for future sessions, while `-f` opens one document for this session only and is not
 * written to the settings.
 *
 * @property String? shapePath The shape base directory from `-s`, or null when absent.
 * @property String? texturePath The texture base directory from `-t`, or null when absent.
 * @property String? modelFile The document path from `-f`, or null when absent.
 * @property List<String> unknownTokens The tokens the Java parser skipped because no flag consumed them.
 */
data class DesktopLaunchOptions(
	val shapePath: String? = null,
	val texturePath: String? = null,
	val modelFile: String? = null,
	val unknownTokens: List<String> = emptyList(),
)

/**
 * Parses desktop arguments with the Java ModelCreator token-pair rules.
 *
 * Each recognized flag consumes the next argument as its value, even when that value begins with a
 * dash.  A trailing flag with no argument has no value and is skipped, and every token not consumed
 * by a recognized pair is preserved in [DesktopLaunchOptions.unknownTokens].
 *
 * @param List<String> arguments The raw command-line arguments.
 * @return DesktopLaunchOptions The extracted flag values and skipped tokens.
 */
fun parseDesktopLaunchOptions(arguments: List<String>): DesktopLaunchOptions {
	var shapePath: String? = null
	var texturePath: String? = null
	var modelFile: String? = null
	val unknownTokens = ArrayList<String>()
	var argumentIndex = 0

	while (argumentIndex < arguments.size) {
		val token = arguments[argumentIndex]
		val value = arguments.getOrNull(argumentIndex + 1)

		when {
			token == "-s" && value != null -> {
				shapePath = value
				argumentIndex += 2
			}

			token == "-t" && value != null -> {
				texturePath = value
				argumentIndex += 2
			}

			token == "-f" && value != null -> {
				modelFile = value
				argumentIndex += 2
			}

			else -> {
				unknownTokens += token
				argumentIndex++
			}
		}
	}

	return DesktopLaunchOptions(
		shapePath = shapePath,
		texturePath = texturePath,
		modelFile = modelFile,
		unknownTokens = unknownTokens,
	)
}