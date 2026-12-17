package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.settings.SettingsStore
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextureWatcherReloadTest {
	/** A modified watched texture triggers a debounced reload that increments the texture revision. */
	@Test
	fun aWatchModificationReloadsTheTextures() {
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
			val watcher = TriggerableTextureWatcher()
			val appState =
				AppState(
					settingsStore = settingsStore,
					initialDocument = document,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					clipboardWriter = NoOpClipboardWriter,
					textureWatcher = watcher,
					textureAutoReloadDelayMillis = 5L,
				)
			val initialRevision = appState.textureRevision.value

			watcher.trigger("/base/bark.png")
			var waitCount = 0

			while (appState.textureRevision.value == initialRevision && waitCount < 100) {
				Thread.sleep(10)
				waitCount++
			}

			assertEquals(initialRevision + 1, appState.textureRevision.value)
			assertTrue("/base/bark.png" in watcher.activePaths)
		} finally {
			fileSystem.close()
		}
	}

	/**
	 * A fake watcher whose modification callback can be triggered by the test.
	 */
	private class TriggerableTextureWatcher : TextureFileWatcher {
		var activePaths: List<String> = emptyList()
			private set

		private var onChange: ((String) -> Unit)? = null

		override fun start(filePaths: List<String>, onChanged: (String) -> Unit) {
			activePaths = filePaths
			onChange = onChanged
		}

		override fun stop() {
			activePaths = emptyList()
			onChange = null
		}

		fun trigger(path: String) {
			onChange?.invoke(path)
		}
	}
}