package at.vintagestory.modelcreator.storage

import io.github.vinceglb.filekit.PlatformFile

/**
 * A native open, save, or directory dialog: a platform service rather than Compose UI, so it lives
 * in :storage with the other file concerns.  Backed by FileKit ([FileKitFilePicker]), which speaks
 * each platform's native dialog.
 *
 * Returns a FileKit [PlatformFile] rather than an okio `Path` because a platform may hand back a
 * virtual content handle that has no real filesystem path, and `PlatformFile` abstracts that while
 * exposing read and write directly.  Suspending so the native flow is awaited the same way on every
 * platform.
 */
interface FilePicker {
	/**
	 * Prompts the user to choose an existing file to open.
	 *
	 * @param List<String> extensions Allowed extensions without the dot (for example
	 *   `["json", "vsmc"]`); empty means any file.
	 * @return PlatformFile? The chosen file, or null if cancelled.
	 */
	suspend fun openFile(extensions: List<String>): PlatformFile?

	/**
	 * Prompts the user to choose a destination to save to.
	 *
	 * @param String suggestedName Pre-filled file name without extension (for example "MyModel").
	 * @param String extension Target extension without the dot (for example "json").
	 * @return PlatformFile? The chosen destination, or null if cancelled.
	 */
	suspend fun saveFile(suggestedName: String, extension: String): PlatformFile?

	/**
	 * Prompts the user to choose a directory.
	 *
	 * @return PlatformFile? The chosen directory, or null if cancelled.
	 */
	suspend fun openDirectory(): PlatformFile?
}