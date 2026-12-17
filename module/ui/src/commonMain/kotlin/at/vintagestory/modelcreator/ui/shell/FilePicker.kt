package at.vintagestory.modelcreator.ui.shell

/**
 * The picker boundary between the shell and a native file dialog.
 *
 * :storage wraps FileKit's dialogs internally but does not expose a picker function yet, so the shell
 * depends on this small callback interface.  The desktop target can implement it with FileKit, and the
 * default [NoOpFilePicker] reports that no picker is attached rather than blocking.
 */
interface FilePicker {
	/** Whether a real picker is attached to answer requests. */
	val isAvailable: Boolean

	/**
	 * Opens a file picker and reports the chosen path, or null when cancelled.
	 *
	 * @param String title The dialog title.
	 * @param List<String> extensions The accepted extensions without dots, or empty for any file.
	 * @param Function onPicked Called with the chosen path or null.
	 */
	fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit)

	/**
	 * Opens a save picker and reports the chosen path, or null when cancelled.
	 *
	 * @param String title The dialog title.
	 * @param String suggestedName The default file name.
	 * @param List<String> extensions The accepted extensions without dots.
	 * @param Function onPicked Called with the chosen path or null.
	 */
	fun pickSaveFile(title: String, suggestedName: String, extensions: List<String>, onPicked: (String?) -> Unit)

	/**
	 * Opens a directory or file chooser and reports the chosen path, or null when cancelled.
	 *
	 * @param String title The dialog title.
	 * @param Boolean directories Whether directories are chosen instead of files.
	 * @param Function onPicked Called with the chosen path or null.
	 */
	fun pickPath(title: String, directories: Boolean, onPicked: (String?) -> Unit)
}

/**
 * The default picker used when the host has not connected a native dialog implementation.
 */
object NoOpFilePicker : FilePicker {
	override val isAvailable: Boolean = false

	override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		onPicked(null)
	}

	override fun pickSaveFile(title: String, suggestedName: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		onPicked(null)
	}

	override fun pickPath(title: String, directories: Boolean, onPicked: (String?) -> Unit) {
		onPicked(null)
	}
}

/**
 * A picker backed by plain callbacks, useful for tests and for the desktop target wiring FileKit.
 *
 * @property Function onOpenFile Handles an open-file request.
 * @property Function onSaveFile Handles a save-file request.
 * @property Function onPickPath Handles a path chooser request.
 */
class CallbackFilePicker(
	private val onOpenFile: (String, List<String>, (String?) -> Unit) -> Unit = { _, _, callback ->
		callback(null)
	},
	private val onSaveFile: (String, String, List<String>, (String?) -> Unit) -> Unit = { _, _, _, callback ->
		callback(null)
	},
	private val onPickPath: (String, Boolean, (String?) -> Unit) -> Unit = { _, _, callback ->
		callback(null)
	},
) : FilePicker {
	override val isAvailable: Boolean = true

	override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		onOpenFile(title, extensions, onPicked)
	}

	override fun pickSaveFile(title: String, suggestedName: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		onSaveFile(title, suggestedName, extensions, onPicked)
	}

	override fun pickPath(title: String, directories: Boolean, onPicked: (String?) -> Unit) {
		onPickPath(title, directories, onPicked)
	}
}