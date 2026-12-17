package at.vintagestory.modelcreator.storage

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver

/**
 * The [FilePicker] over FileKit's native dialogs.  FileKit already abstracts each platform's picker,
 * so this single common implementation serves every target once the host calls `FileKit.init`.
 *
 * `FileKit.init` must run once at startup before any call here.
 */
class FileKitFilePicker : FilePicker {
	override suspend fun openFile(extensions: List<String>): PlatformFile? =
		FileKit.openFilePicker(type = fileKitType(extensions))

	override suspend fun saveFile(suggestedName: String, extension: String): PlatformFile? =
		// `defaultExtension` is the hint FileKit appends to the saved name.
		FileKit.openFileSaver(suggestedName = suggestedName, defaultExtension = extension)

	override suspend fun openDirectory(): PlatformFile? = fileKitOpenDirectoryPicker()

	/**
	 * Maps the extension allow-list to a FileKit type filter: a specific [FileKitType.File] when
	 * extensions are given, or the unfiltered any-file type when the list is empty.
	 *
	 * @param List<String> extensions Allowed extensions without the dot; empty means any file.
	 * @return FileKitType The matching FileKit type filter.
	 */
	private fun fileKitType(extensions: List<String>): FileKitType =
		if (extensions.isEmpty()) {
			FileKitType.File()
		} else {
			FileKitType.File(extensions)
		}
}

/**
 * Opens the platform's native directory picker.  Kept as a platform seam because the directory picker
 * is declared per target rather than in FileKit's common source set.
 *
 * @return PlatformFile? The chosen directory, or null if cancelled.
 */
internal expect suspend fun fileKitOpenDirectoryPicker(): PlatformFile?