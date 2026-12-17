package at.vintagestory.modelcreator.settings

import at.vintagestory.modelcreator.storage.desktopAppStorage
import at.vintagestory.modelcreator.storage.writeReplacing
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

/** The directory and app name used by the desktop storage layout. */
private const val APPLICATION_NAME = "vsmodelcreator"

/** The settings file name under the config directory. */
private const val SETTINGS_FILE_NAME = "settings.json"

/**
 * Resolves the desktop application's default settings file path on the JVM.
 *
 * The path follows the shared desktop storage layout: on Linux it lives under `XDG_CONFIG_HOME`
 * (falling back to `~/.config/vsmodelcreator/settings.json`), on macOS under
 * `~/Library/Application Support/vsmodelcreator/settings.json`, and on Windows under
 * `%APPDATA%\vsmodelcreator\settings.json`.
 *
 * @return Path The default settings file path.
 */
fun jvmDefaultSettingsPath(): Path = desktopAppStorage(APPLICATION_NAME).configDirectory / SETTINGS_FILE_NAME

/**
 * Resolves the old pre-storage-layout settings file path, `~/.vsmodelcreator/settings.json`.
 *
 * @return Path The legacy settings file path.
 */
fun jvmLegacySettingsPath(): Path {
	val userHome = System.getProperty("user.home") ?: error("The JVM did not report a user home directory.")

	return userHome.toPath() / ".vsmodelcreator" / SETTINGS_FILE_NAME
}

/**
 * Moves the old `~/.vsmodelcreator/settings.json` file to [targetPath] once when the new settings
 * file does not exist yet.  A copy through [writeReplacing] backs up an atomic move that fails, so
 * the legacy file is consumed exactly once and a migration error never stops startup.
 *
 * @param Path targetPath The new settings file path.
 * @param Path legacyPath The old settings file path.
 * @param FileSystem fileSystem The file system holding both paths.
 */
fun migrateLegacyJvmSettingsFile(
	targetPath: Path = jvmDefaultSettingsPath(),
	legacyPath: Path = jvmLegacySettingsPath(),
	fileSystem: FileSystem = FileSystem.SYSTEM,
) {
	val hasTarget = runCatching { fileSystem.exists(targetPath) }.getOrDefault(false)
	val hasLegacy = runCatching { fileSystem.exists(legacyPath) }.getOrDefault(false)

	if (hasTarget || !hasLegacy) {
		return
	}

	try {
		targetPath.parent?.let { parentDirectory -> fileSystem.createDirectories(parentDirectory) }
	} catch (_: IOException) {
		return
	}

	try {
		fileSystem.atomicMove(legacyPath, targetPath)

		return
	} catch (_: IOException) {
		// The directories may be on different volumes; fall back to an atomic copy and delete.
	}

	try {
		val content = fileSystem.read(legacyPath) { readByteArray() }
		writeReplacing(fileSystem, targetPath, content)
		fileSystem.delete(legacyPath, mustExist = false)
	} catch (_: IOException) {
		// Leave the legacy file in place for a later launch rather than failing startup.
	}
}