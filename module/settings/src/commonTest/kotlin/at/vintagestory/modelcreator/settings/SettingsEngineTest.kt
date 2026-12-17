package at.vintagestory.modelcreator.settings

import at.vintagestory.modelcreator.storage.OkioAppStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings load, merge, get, set, persist, and change-event coverage on an in-memory file system. */
class SettingsEngineTest {
	private val configDir: Path = "/config".toPath()

	private fun storageWith(userJson: String? = null): Pair<FakeFileSystem, OkioAppStorage> {
		val fileSystem = FakeFileSystem()
		fileSystem.createDirectories(configDir)

		if (userJson != null) {
			fileSystem.write(configDir / "settings.json") { writeUtf8(userJson) }
		}

		return fileSystem to OkioAppStorage(fileSystem, configDir, "/data".toPath())
	}

	@Test
	fun readsDefaultsWhenNoUserFile() {
		val (_, storage) = storageWith()
		val settings = Settings.load(storage, """{"interface":{"theme":"dark"},"localization":{"locale":"en"}}""")

		assertEquals("dark", settings.getString("interface.theme"))
		assertEquals("en", settings.getString("localization.locale"))
		assertNull(settings.getString("does.not.exist"))
	}

	@Test
	fun userOverridesDefaultsButKeepsUnsetSiblings() {
		val (_, storage) = storageWith(userJson = """{"interface":{"theme":"light"}}""")
		val settings = SettingsDocument.load(storage, """{"interface":{"theme":"dark","fontSize":12}}""")

		assertEquals("light", settings.getString("interface.theme"))
		assertEquals(12, settings.getInt("interface.fontSize"))
	}

	@Test
	fun typedGettersParsePrimitives() {
		val (_, storage) = storageWith()
		val settings = SettingsDocument.load(storage, """{"a":{"flag":true,"count":7,"ratio":0.5,"name":"x"}}""")

		assertEquals(true, settings.getBoolean("a.flag"))
		assertEquals(7, settings.getInt("a.count"))
		assertEquals(0.5, settings.getDouble("a.ratio"))
		assertEquals("x", settings.getString("a.name"))
		assertNull(settings.getInt("a.name"))
	}

	@Test
	fun setWritesUserLayerAndSurvivesReload() {
		val (fileSystem, storage) = storageWith()
		val settings = SettingsDocument.load(storage, """{"interface":{"theme":"dark","fontSize":12}}""")
		settings.setString("interface.theme", "light")
		settings.setInt("interface.fontSize", 16)

		val reloaded = SettingsDocument.load(OkioAppStorage(fileSystem, configDir, "/data".toPath()), """{"interface":{"theme":"dark","fontSize":12}}""")

		assertEquals("light", reloaded.getString("interface.theme"))
		assertEquals(16, reloaded.getInt("interface.fontSize"))
	}

	@Test
	fun corruptUserFileFallsBackToDefaults() {
		val (_, storage) = storageWith(userJson = "{ this is not json")
		val settings = SettingsDocument.load(storage, """{"interface":{"theme":"dark"}}""")

		assertEquals("dark", settings.getString("interface.theme"))
	}

	@Test
	fun foundUserFileIsFalseWithNoFile() {
		val (_, storage) = storageWith()

		assertFalse(SettingsDocument.load(storage, "{}").foundUserFile)
	}

	@Test
	fun foundUserFileIsTrueWithAValidFile() {
		val (_, storage) = storageWith(userJson = """{"interface":{"theme":"light"}}""")

		assertTrue(SettingsDocument.load(storage, "{}").foundUserFile)
	}

	@Test
	fun foundUserFileIsTrueWithACorruptFile() {
		val (_, storage) = storageWith(userJson = "{ this is not json")

		assertTrue(SettingsDocument.load(storage, "{}").foundUserFile)
	}

	@Test
	fun foundUserFileStaysFalseAfterTheFirstWrite() {
		val (fileSystem, storage) = storageWith()
		val settings = SettingsDocument.load(storage, """{"a":{"b":1}}""")
		settings.setInt("a.b", 2)

		assertTrue(fileSystem.exists(configDir / "settings.json"))
		assertFalse(settings.foundUserFile)
		assertTrue(SettingsDocument.load(OkioAppStorage(fileSystem, configDir, "/data".toPath()), "{}").foundUserFile)
	}

	@Test
	fun setEmitsChangedKey() =
		runTest {
			val (_, storage) = storageWith()
			val settings = SettingsDocument.load(storage, """{"a":{"b":1}}""")
			val received = mutableListOf<String>()
			val collector = launch { settings.changes.collect { key -> received.add(key) } }
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			settings.setInt("a.b", 2)
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			collector.cancel()

			assertEquals(listOf("a.b"), received)
			assertEquals(2, settings.getInt("a.b"))
		}

	@Test
	fun sequentialSetsEmitTheirKeysInOrder() =
		runTest {
			val (_, storage) = storageWith()
			val settings = SettingsDocument.load(storage, """{"a":{"b":1,"c":"x"},"d":{"e":true}}""")
			val received = mutableListOf<String>()
			val collector = launch { settings.changes.collect { key -> received.add(key) } }
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			settings.setInt("a.b", 2)
			settings.setString("a.c", "y")
			settings.setBoolean("d.e", false)
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			collector.cancel()

			assertEquals(listOf("a.b", "a.c", "d.e"), received)
		}

	@Test
	fun lateSubscriberReceivesOnlySubsequentEvents() =
		runTest {
			val (_, storage) = storageWith()
			val settings = SettingsDocument.load(storage, """{"a":{"b":1,"c":"x"}}""")
			val earlyEvents = mutableListOf<String>()
			val earlyCollector = launch { settings.changes.collect { key -> earlyEvents.add(key) } }
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			settings.setInt("a.b", 2)
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()

			val lateEvents = mutableListOf<String>()
			val lateCollector = launch { settings.changes.collect { key -> lateEvents.add(key) } }
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			settings.setString("a.c", "y")
			@OptIn(ExperimentalCoroutinesApi::class)
			runCurrent()
			earlyCollector.cancel()
			lateCollector.cancel()

			assertEquals(listOf("a.b", "a.c"), earlyEvents)
			assertEquals(listOf("a.c"), lateEvents)
		}
}