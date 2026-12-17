package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.AppStorage
import okio.Path
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals

class AppDirectoriesTest {
	/** Derives every directory beside the settings file under the same root. */
	@Test
	fun theDirectoriesAreRootedBesideTheSettingsFile() {
		val settingsPath = "/home/user/.vsmodelcreator/settings.json".toPath()
		val directories = AppDirectories.fromSettingsPath(settingsPath)

		assertEquals("/home/user/.vsmodelcreator".toPath(), directories.settingsDirectory)
		assertEquals(settingsPath, directories.settingsFile)
		assertEquals("/home/user/.vsmodelcreator/logs".toPath(), directories.logDirectory)
		assertEquals("/home/user/.vsmodelcreator/logs/session.log".toPath(), directories.sessionLogFile)
		assertEquals("/home/user/.vsmodelcreator/screenshots".toPath(), directories.screenshotsDirectory)
	}

	/** Normalizes a settings path that contains a parent traversal. */
	@Test
	fun theDerivedDirectoriesUseTheNormalizedSettingsDirectory() {
		val settingsPath = "/home/user/other/../.vsmodelcreator/settings.json".toPath()
		val directories = AppDirectories.fromSettingsPath(settingsPath)

		assertEquals("/home/user/.vsmodelcreator".toPath(), directories.settingsDirectory)
		assertEquals("/home/user/.vsmodelcreator/logs".toPath(), directories.logDirectory)
		assertEquals("/home/user/.vsmodelcreator/screenshots".toPath(), directories.screenshotsDirectory)
	}

	/** Derives settings from the config root and logs and screenshots from the data root. */
	@Test
	fun fromStorageSeparatesConfigAndDataRoots() {
		val storage =
			object : AppStorage {
				override val configDirectory: Path = "/home/user/.config/vsmodelcreator".toPath()
				override val dataDirectory: Path = "/home/user/.local/share/vsmodelcreator".toPath()

				override fun readText(path: Path): String? = null

				override fun writeText(path: Path, text: String) {}

				override fun exists(path: Path): Boolean = false
			}
		val directories = AppDirectories.fromStorage(storage)

		assertEquals("/home/user/.config/vsmodelcreator".toPath(), directories.settingsDirectory)
		assertEquals("/home/user/.config/vsmodelcreator/settings.json".toPath(), directories.settingsFile)
		assertEquals("/home/user/.local/share/vsmodelcreator/logs".toPath(), directories.logDirectory)
		assertEquals("/home/user/.local/share/vsmodelcreator/logs/session.log".toPath(), directories.sessionLogFile)
		assertEquals("/home/user/.local/share/vsmodelcreator/screenshots".toPath(), directories.screenshotsDirectory)
	}
}