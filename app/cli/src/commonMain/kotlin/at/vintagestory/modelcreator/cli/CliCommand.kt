package at.vintagestory.modelcreator.cli

/**
 * One command the headless diagnostic CLI accepts.
 *
 * @property String token The lowercase command word on the command line.
 * @property String synopsis The usage line shown in help.
 * @property String summary The one-line help summary for the command.
 */
enum class CliCommand(
	val token: String,
	val synopsis: String,
	val summary: String,
) {
	Inspect("inspect", "inspect <document>", "Decode and ingest a document and print its summary."),
	Validate("validate", "validate <document>", "Decode a document and report every warning or failure."),
	Mesh("mesh", "mesh <document>", "Build the neutral mesh and print its counts and bounds."),
	Textures("textures", "textures <document>", "Print the texture table and validate texture dimensions."),
	Diff("diff", "diff <documentA> <documentB>", "Compare two documents and print their differences."),
	Help("help", "help", "Show this help."),
	;

	companion object {
		/**
		 * Finds the command whose command word matches the supplied token.
		 *
		 * @param String token The command-line token to match.
		 * @return CliCommand? The matching command, or null for an unknown token.
		 */
		fun fromToken(token: String): CliCommand? = entries.firstOrNull { command -> command.token == token }
	}
}