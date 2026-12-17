package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.ModelCreatorTheme
import at.vintagestory.modelcreator.ui.tree.ElementTreePanel
import okio.FileSystem
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ContentSmokeTest {
	@Test
	fun menuBarAndTreePanelCompose() {
		val directory = Files.createTempDirectory("vsmc-ui-compose-test").toAbsolutePath().toString()
		val settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath())
		val appState = AppState(settingsStore = settingsStore, filePicker = NoOpFilePicker, urlLauncher = NoOpUrlLauncher)

		runComposeUiTest {
			setContent {
				ModelCreatorTheme(darkMode = false) {
					Column {
						EditorMenuBar(appState)
						ElementTreePanel(session = appState.session, appState = appState)
					}
				}
			}

			onNodeWithText(UiStrings.menuFile).assertExists()
			onNodeWithText(UiStrings.menuEdit).assertExists()
			onNodeWithText(UiStrings.menuHelp).assertExists()
			onNodeWithText(UiStrings.treeAdd).assertExists()
		}
	}
}