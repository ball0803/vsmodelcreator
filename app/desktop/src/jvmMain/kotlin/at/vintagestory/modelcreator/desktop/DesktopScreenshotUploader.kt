package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.screenshot.Uploader
import at.vintagestory.modelcreator.ui.shell.ScreenshotUploader
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Uploads screenshots through the storage Imgur uploader when a client id is configured.
 *
 * The Java build hard-coded an Imgur client id in source.  The id is read through a provider on each
 * upload so a settings change made while the editor is running takes effect without a restart, and
 * a null or blank id keeps uploads disabled rather than ship a credential in source.
 */
class DesktopScreenshotUploader(
	private val clientIdProvider: () -> String?,
	private val fileSystem: FileSystem = FileSystem.SYSTEM,
) : ScreenshotUploader {
	/**
	 * Creates an uploader with a fixed client id.
	 *
	 * @param String? clientId The Imgur client id, or null to disable uploads.
	 * @param FileSystem fileSystem The file system holding the screenshot.
	 */
	constructor(clientId: String?, fileSystem: FileSystem = FileSystem.SYSTEM) : this({ clientId }, fileSystem)

	override fun upload(filePath: String): String? {
		val clientId = clientIdProvider()

		if (clientId.isNullOrBlank()) {
			return null
		}

		return Uploader(clientId, fileSystem).upload(filePath.toPath())
	}
}