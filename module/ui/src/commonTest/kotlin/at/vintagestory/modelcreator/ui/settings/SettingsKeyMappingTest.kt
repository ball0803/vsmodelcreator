package at.vintagestory.modelcreator.ui.settings

import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.settings.SettingsStore
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsKeyMappingTest {
	@Test
	fun readersMapEveryFlatSettingsKeyToItsTypedField() {
		val settings =
			Settings(
				showGrid = false,
				darkMode = true,
				noTexScale = 4.5f,
				elementTreeHeight = 360,
				texturePath = "/textures",
				rightBarWidth = 320,
				imgurClientId = "client-id",
			)

		assertEquals(false, readBooleanSetting(settings, "showGrid"))
		assertEquals(true, readBooleanSetting(settings, "darkMode"))
		assertEquals(360, readIntSetting(settings, "elementTreeHeight"))
		assertEquals(320, readIntSetting(settings, "rightBarWidth"))
		assertEquals(4.5, readDoubleSetting(settings, "noTexScale"))
		assertEquals("/textures", readStringSetting(settings, "texturePath"))
		assertEquals("client-id", readStringSetting(settings, "imgurClientId"))
		assertNull(readStringSetting(settings, "unknownKey"))
		assertNull(readBooleanSetting(settings, "unknownKey"))
		assertNull(readIntSetting(settings, "unknownKey"))
		assertNull(readDoubleSetting(settings, "unknownKey"))
	}

	@Test
	fun writersPersistThroughTheTypedStore() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val settingsStore = SettingsStore(fileSystem, settingsPath)

		try {
			settingsStore.load()
			writeBooleanSetting(settingsStore, "showGrid", false)
			writeIntSetting(settingsStore, "elementTreeHeight", 512)
			writeDoubleSetting(settingsStore, "noTexScale", 3.0)
			writeStringSetting(settingsStore, "texturePath", "/models/textures")

			val reloaded = SettingsStore(fileSystem, settingsPath).load()

			assertFalse(reloaded.showGrid)
			assertEquals(512, reloaded.elementTreeHeight)
			assertEquals(3.0f, reloaded.noTexScale)
			assertEquals("/models/textures", reloaded.texturePath)
			assertTrue(fileSystem.exists(settingsPath))
		} finally {
			fileSystem.close()
		}
	}
}