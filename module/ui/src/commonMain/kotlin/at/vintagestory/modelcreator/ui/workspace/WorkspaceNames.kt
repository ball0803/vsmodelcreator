package at.vintagestory.modelcreator.ui.workspace

/**
 * The resolved workspace naming strings and built-in titles shared outside a composition, where
 * resource lookup is unavailable.  The shell refreshes these after every language switch and the
 * workspace commands read them when they run.
 *
 * @property String newBaseName The base name a new or imported workspace is named from.
 * @property String copySuffix What follows a workspace's title in the name of its copy.
 * @property Map<String, String> builtinTitles The built-in workspace titles by id.  A built-in has no
 *   stored name until renamed and shows its resolved title in the meantime.
 */
class WorkspaceNames(
	val newBaseName: String,
	val copySuffix: String,
	val builtinTitles: Map<String, String>,
) {
	/**
	 * The title [workspace] goes by on its tab: its own name, else its built-in title, else its id.
	 *
	 * @param Workspace workspace The workspace.
	 * @return String The title.
	 */
	fun titleOf(workspace: Workspace): String = workspace.name ?: builtinTitles[workspace.id] ?: workspace.id

	/**
	 * The name a copy of [workspace] is given before it is deduplicated.
	 *
	 * @param Workspace workspace The workspace being copied.
	 * @return String The copy's suggested name.
	 */
	fun copyNameOf(workspace: Workspace): String = "${titleOf(workspace)} $copySuffix"

	companion object {
		/** What stands in until the shell's first composition resolves the localized strings. */
		val Unresolved: WorkspaceNames = WorkspaceNames(newBaseName = "", copySuffix = "", builtinTitles = emptyMap())
	}
}