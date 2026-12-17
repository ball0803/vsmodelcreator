package at.vintagestory.modelcreator.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Covers the SettingsStore adapter facts over the merged-JSON engine. */
class SettingsStoreEngineTest {
	@Test
	fun foundUserFileReflectsTheLoadAndTheFirstWriteStillLeavesItFixed() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			store.load()
			assertFalse(store.foundUserFile)
			store.setShowGrid(false)
			assertFalse(store.foundUserFile)
			assertTrue(fileSystem.exists(settingsPath))
			val reloadedStore = SettingsStore(fileSystem, settingsPath)
			reloadedStore.load()
			assertTrue(reloadedStore.foundUserFile)
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun aLoadedUserFileSetsFoundUserFileOnTheStore() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			fileSystem.createDirectories(settingsPath.parent!!)
			fileSystem.write(settingsPath) { writeUtf8("""{"showGrid": false}""") }
			store.load()

			assertTrue(store.foundUserFile)
			assertEquals(false, store.settings.value.showGrid)
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun updatesEmitTheChangedKeysOnKeyChanges() =
		runTest {
			val fileSystem = FakeFileSystem()
			val settingsPath = "/config/settings.json".toPath()
			val store = SettingsStore(fileSystem, settingsPath)

			try {
				store.load()
				val received = mutableListOf<String>()
				val collector = launch { store.keyChanges.collect { key -> received.add(key) } }
				@OptIn(ExperimentalCoroutinesApi::class)
				runCurrent()
				store.setShowGrid(false)
				store.setDarkMode(true)
				@OptIn(ExperimentalCoroutinesApi::class)
				runCurrent()
				collector.cancel()

				assertEquals(listOf("showGrid", "darkMode"), received)
			} finally {
				fileSystem.close()
			}
		}

	@Test
	fun anEqualValueUpdateIsANoOpThatEmitsNoKeyChange() =
		runTest {
			val fileSystem = FakeFileSystem()
			val settingsPath = "/config/settings.json".toPath()
			val store = SettingsStore(fileSystem, settingsPath)

			try {
				store.load()
				val received = mutableListOf<String>()
				val collector = launch { store.keyChanges.collect { key -> received.add(key) } }
				@OptIn(ExperimentalCoroutinesApi::class)
				runCurrent()
				store.setShowGrid(true)
				@OptIn(ExperimentalCoroutinesApi::class)
				runCurrent()
				collector.cancel()

				assertTrue(received.isEmpty())
				assertFalse(fileSystem.exists(settingsPath))
			} finally {
				fileSystem.close()
			}
		}
}