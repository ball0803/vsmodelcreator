package at.vintagestory.modelcreator.cli

/** Process exit code for a successful command or for help. */
internal const val CLI_EXIT_SUCCESS: Int = 0

/** Process exit code for a command or document failure. */
internal const val CLI_EXIT_FAILURE: Int = 1

/** Process exit code for a usage error: unknown command, malformed flag, or wrong arguments. */
internal const val CLI_EXIT_USAGE: Int = 2

/**
 * Builds the full usage text from the command table and option list.
 *
 * Keeping the command lines derived from [CliCommand] keeps the help text in step with the
 * dispatcher; the option block mirrors the Java flag pairs the parser accepts.
 *
 * @return String The complete usage text, one line per entry.
 */
internal fun cliUsageText(): String {
	val lines = ArrayList<String>()
	lines += "Usage: vsmc-cli <command> [options] [document...]"
	lines += ""
	lines += "Commands:"

	for (command in CliCommand.entries) {
		lines += "  ${command.synopsis.padEnd(32)}${command.summary}"
	}

	lines += ""
	lines += "Options:"
	lines += "  -f <modelFile>    Document input when no positional document is given; positional wins."
	lines += "  -t <texturePath>  Texture base directory forwarded to ingest."
	lines += "  -s <shapePath>    Shape base path accepted for Java flag compatibility."
	lines += ""
	lines += "Options apply to one invocation and are never persisted."
	lines += "Unknown flags and tokens before the command are skipped; extra document arguments are rejected."

	return lines.joinToString("\n")
}

/**
 * Prints the command usage and option help to the supplied line sink.
 *
 * @param Function out Receives one output line at a time.
 */
internal fun emitUsage(out: (String) -> Unit) {
	for (line in cliUsageText().split('\n')) {
		out(line)
	}
}