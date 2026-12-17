package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.AppStorage
import okio.Path

/**
 * The directories the desktop application owns under the platform config and data roots.
 *
 * [AppDirectories.fromStorage] derives settings from the storage config directory and logs and
 * screenshots from the storage data directory.  [AppDirectories.fromSettingsPath] keeps the older
 * single-root layout working for callers and tests that supply only a settings file path.
 *
 * @property Path settingsDirectory The directory holding the settings file.
 * @property Path settingsFile The JSON settings file.
 * @property Path logDirectory The directory holding session logs.
 * @property Path sessionLogFile The legacy single session log path kept for compatibility.
 * @property Path screenshotsDirectory The directory for saved screenshots.
 */
data class AppDirectories(
	val settingsDirectory: Path,
	val settingsFile: Path,
	val logDirectory: Path,
	val sessionLogFile: Path,
	val screenshotsDirectory: Path,
) {
	companion object {
		private const val SETTINGS_FILE_NAME = "settings.json"
		private const val LOG_DIRECTORY_NAME = "logs"
		private const val SESSION_LOG_FILE_NAME = "session.log"
		private const val SCREENSHOTS_DIRECTORY_NAME = "screenshots"

		/**
		 * Derives the application directories from the resolved settings file path, placing logs
		 * and screenshots beside the settings file under the same root.
		 *
		 * @param Path settingsPath The settings file path, typically `~/.vsmodelcreator/settings.json`.
		 * @return AppDirectories The directories rooted beside the settings file.
		 */
		fun fromSettingsPath(settingsPath: Path): AppDirectories {
			val settingsDirectory = (settingsPath.parent ?: settingsPath).normalized()

			return AppDirectories(
				settingsDirectory = settingsDirectory,
				settingsFile = settingsPath,
				logDirectory = settingsDirectory / LOG_DIRECTORY_NAME,
				sessionLogFile = settingsDirectory / LOG_DIRECTORY_NAME / SESSION_LOG_FILE_NAME,
				screenshotsDirectory = settingsDirectory / SCREENSHOTS_DIRECTORY_NAME,
			)
		}

		/**
		 * Derives the application directories from the shared platform storage: settings live in
		 * the config directory, while session logs and screenshots live in the data directory.
		 *
		 * @param AppStorage storage The platform storage with resolved config and data roots.
		 * @return AppDirectories The directories derived from storage.
		 */
		fun fromStorage(storage: AppStorage): AppDirectories {
			val settingsDirectory = storage.configDirectory.normalized()
			val dataDirectory = storage.dataDirectory.normalized()
			val logDirectory = dataDirectory / LOG_DIRECTORY_NAME

			return AppDirectories(
				settingsDirectory = settingsDirectory,
				settingsFile = settingsDirectory / SETTINGS_FILE_NAME,
				logDirectory = logDirectory,
				sessionLogFile = logDirectory / SESSION_LOG_FILE_NAME,
				screenshotsDirectory = dataDirectory / SCREENSHOTS_DIRECTORY_NAME,
			)
		}
	}
}