package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.dialogs.DialogHost
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.EditorTheme
import okio.FileSystem
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ShellOverlaySmokeTest {
	@Test
	fun statusBarComposesSelectionCountsAndFrame() {
		val directory = Files.createTempDirectory("vsmc-ui-status-test").toAbsolutePath().toString()
		val appState =
			AppState(
				settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath()),
				filePicker = NoOpFilePicker,
				urlLauncher = NoOpUrlLauncher,
				textureWatcher = NoOpTextureFileWatcher,
			)

		runComposeUiTest {
			setContent {
				EditorTheme(mode = "light") {
					Column {
						StatusBar(appState)
					}
				}
			}

			onNodeWithText(UiStrings.text("status.noSelection")).assertExists()
			onNodeWithText(UiStrings.text("status.elements").replace("{0}", "0")).assertExists()
			onNodeWithText(UiStrings.text("status.triangles").replace("{0}", "0")).assertExists()
			onNodeWithText(UiStrings.text("status.frame").replace("{0}", "0")).assertExists()
		}
	}

	@Test
	fun dialogHostRendersSettingsOverlayInShell() {
		val directory = Files.createTempDirectory("vsmc-ui-dialog-test").toAbsolutePath().toString()
		val appState =
			AppState(
				settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath()),
				filePicker = NoOpFilePicker,
				urlLauncher = NoOpUrlLauncher,
				textureWatcher = NoOpTextureFileWatcher,
			)
		appState.showDialog(UiDialog.Settings)

		runComposeUiTest {
			setContent {
				EditorTheme(mode = "light") {
					DialogHost(appState)
				}
			}

			onNodeWithText(UiStrings.text("settings.title")).assertExists()
			onNodeWithText(UiStrings.text("settings.category.interface")).assertExists()
			onNodeWithText(UiStrings.text("settings.category.imgur")).assertExists()
		}
	}
}