package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.settings.SettingsStore
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertTrue

class TextureWatcherLifecycleTest {
	/** Watches loaded texture files and stops or restarts with document and setting changes. */
	@Test
	fun textureWatcherFollowsDocumentsAndTheAutoreloadSetting() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base".toPath())
			fileSystem.write("/base/bark.png".toPath()) { writeUtf8("png") }
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())

			settingsStore.setTexturePath("/base")
			val document =
				EditorDocument(
					texturesByCode =
						mapOf(
							TextureCode("bark") to
								TextureEntry(
									code = TextureCode("bark"),
									filePath = "/base/bark.png",
									width = 8,
									height = 8,
								),
						),
					textureSizes = mapOf(TextureCode("bark") to Sized(4.0, 4.0)),
				)
			val watcher = FakeTextureFileWatcher()
			val appState =
				AppState(
					settingsStore = settingsStore,
					initialDocument = document,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					clipboardWriter = NoOpClipboardWriter,
					textureWatcher = watcher,
				)

			assertTrue("/base/bark.png" in watcher.activePaths)
			appState.setAutoreloadTexture(false)
			assertTrue(watcher.activePaths.isEmpty())
			appState.setAutoreloadTexture(true)
			assertTrue("/base/bark.png" in watcher.activePaths)
			appState.newDocument()
			assertTrue(watcher.activePaths.isEmpty())
		} finally {
			fileSystem.close()
		}
	}

	/**
	 * A fake texture watcher recording the active path set.
	 */
	private class FakeTextureFileWatcher : TextureFileWatcher {
		var activePaths: List<String> = emptyList()
			private set

		override fun start(filePaths: List<String>, onChanged: (String) -> Unit) {
			activePaths = filePaths
		}

		override fun stop() {
			activePaths = emptyList()
		}
	}
}