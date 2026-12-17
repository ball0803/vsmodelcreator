package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.FileKitFilePicker
import at.vintagestory.modelcreator.ui.shell.FilePicker
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.absolutePath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.awt.EventQueue
import at.vintagestory.modelcreator.storage.FilePicker as StorageFilePicker

/**
 * The desktop implementation of the shell file picker callback boundary, delegating the native
 * dialogs to the storage [StorageFilePicker] backed by FileKit.
 *
 * The storage picker suspends while a native dialog is open, so each callback request launches it
 * on an IO scope and reports the chosen path back on the AWT event queue, matching the previous
 * AWT dialog delivery.  `FileKit.init` must have run before a dialog is requested.
 */
class DesktopFilePicker(
	private val storagePicker: StorageFilePicker = FileKitFilePicker(),
	private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : FilePicker {
	override val isAvailable: Boolean = true

	override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		scope.launch {
			val chosenPath = runCatching { storagePicker.openFile(extensions)?.absolutePath() }.getOrNull()

			deliverPath(chosenPath, onPicked)
		}
	}

	override fun pickSaveFile(title: String, suggestedName: String, extensions: List<String>, onPicked: (String?) -> Unit) {
		scope.launch {
			val extension = extensions.firstOrNull().orEmpty()
			val chosenPath =
				runCatching {
					storagePicker.saveFile(suggestedNameWithoutExtension(suggestedName, extension), extension)?.absolutePath()
				}.getOrNull()

			deliverPath(chosenPath, onPicked)
		}
	}

	override fun pickPath(title: String, directories: Boolean, onPicked: (String?) -> Unit) {
		scope.launch {
			val chosenPath =
				runCatching {
					if (directories) {
						storagePicker.openDirectory()?.absolutePath()
					} else {
						storagePicker.openFile(emptyList())?.absolutePath()
					}
				}.getOrNull()

			deliverPath(chosenPath, onPicked)
		}
	}

	/**
	 * Reports the chosen path back on the AWT event queue.
	 *
	 * @param String? path The chosen path, or null when cancelled.
	 * @param Function onPicked The callback receiving the path.
	 */
	private fun deliverPath(path: String?, onPicked: (String?) -> Unit) {
		EventQueue.invokeLater { onPicked(path) }
	}

	/**
	 * Removes a trailing extension already present in [suggestedName], because FileKit expects the
	 * base name separately from the default extension.
	 *
	 * @param String suggestedName The suggested file name, possibly including the extension.
	 * @param String extension The extension without the dot.
	 * @return String The suggested name without the trailing extension.
	 */
	private fun suggestedNameWithoutExtension(suggestedName: String, extension: String): String =
		if (extension.isNotEmpty() && suggestedName.endsWith(".$extension", ignoreCase = true)) {
			suggestedName.dropLast(extension.length + 1)
		} else {
			suggestedName
		}
}