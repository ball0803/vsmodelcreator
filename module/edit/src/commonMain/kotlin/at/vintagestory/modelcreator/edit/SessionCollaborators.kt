package at.vintagestory.modelcreator.edit

/**
 * The collaborators an [EditorSession] delegates its notices, request buses, and view tool settings to.
 *
 * @param EditorViewState initialView The initial view settings.
 * @param Function onViewChange Called when [settings] changes a view setting.
 */
internal class SessionCollaborators(
	initialView: EditorViewState,
	onViewChange: (EditorViewState) -> Unit,
) {
	/** The notice channel. */
	val notices = SessionNotices()

	/** The external-effect request buses. */
	val requestBus = SessionRequestBus()

	/** The view tool settings. */
	val settings = ToolSettings(initialView, onViewChange)
}