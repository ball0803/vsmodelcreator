package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.l10n.FALLBACK_LOCALE_TAG
import at.vintagestory.modelcreator.ui.l10n.ProvideAppLocale
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.EditorTheme
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.area.AreaTree
import at.vintagestory.modelcreator.ui.workspace.shell.WorkspaceTabs
import okio.FileSystem
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class WorkspaceAreaSmokeTest {
	@Test
	fun workspaceTabsAndAreaLeafCompose() {
		val directory = Files.createTempDirectory("vsmc-ui-workspace-test").toAbsolutePath().toString()
		val settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath())
		val appState =
			AppState(
				settingsStore = settingsStore,
				filePicker = NoOpFilePicker,
				urlLauncher = NoOpUrlLauncher,
				textureWatcher = NoOpTextureFileWatcher,
			)
		val area = LeafArea(id = "smoke-tree", space = SpaceKind.ElementTree)

		runComposeUiTest {
			setContent {
				ProvideAppLocale(FALLBACK_LOCALE_TAG) {
					EditorTheme(mode = "light") {
						Column(modifier = Modifier.fillMaxSize()) {
							WorkspaceTabs(appState.workspaceLayoutController)
							AreaTree(
								node = area,
								appState = appState,
								onNodeChange = {},
								onCommand = {},
								modifier = Modifier.fillMaxSize(),
							)
						}
					}
				}
			}

			onNodeWithText(UiStrings.text("workspace.modelling")).assertExists()
			onNodeWithText(UiStrings.text("workspace.texturing")).assertExists()
			onNodeWithText(UiStrings.text("workspace.animation")).assertExists()
			onNodeWithText(UiStrings.text("workspace.space.elementTree")).assertExists()
			onNodeWithText(UiStrings.treeAdd).assertExists()
		}
	}
}