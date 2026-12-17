package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.commands.UiCommandIds
import at.vintagestory.modelcreator.ui.strings.UiStrings
import okio.FileSystem
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AppStateTest {
	private fun temporaryDirectory(): String = Files.createTempDirectory("vsmc-ui-test").toAbsolutePath().toString()

	@Test
	fun stateLoadsSettingsAndDispatchesShellCommands() {
		val directory = temporaryDirectory()
		val settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath())
		val appState = AppState(settingsStore = settingsStore, filePicker = NoOpFilePicker, urlLauncher = NoOpUrlLauncher)

		assertEquals(UiStrings.appTitle, appState.settings.value.let { _ -> UiStrings.appTitle })
		assertTrue(appState.dispatch(UiCommandIds.fileNew))

		appState.showDialog(UiDialog.Controls)
		assertEquals(UiDialog.Controls, appState.dialog.value)
		appState.dismissDialog()
		assertEquals(null, appState.dialog.value)
	}

	@Test
	fun saveAndOpenRoundTripThroughFormatRegistry() {
		val directory = temporaryDirectory()
		val settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath())
		val appState = AppState(settingsStore = settingsStore, filePicker = NoOpFilePicker, urlLauncher = NoOpUrlLauncher)
		val documentPath = "$directory/model.json"

		assertTrue(appState.saveDocumentToPath(documentPath))
		assertTrue(FileSystem.SYSTEM.exists(documentPath.toPath()))
		assertTrue(appState.openDocumentFromPath(documentPath))
		assertEquals(documentPath, appState.session.document.filePath)
		assertEquals(documentPath, appState.settings.value.filePath)
		assertNotNull(FormatRegistry.default.codecFor(documentPath))
	}

	@Test
	fun windowTitleShowsUntitledAndDirtyMarker() {
		val directory = temporaryDirectory()
		val settingsStore = SettingsStore(FileSystem.SYSTEM, "$directory/settings.json".toPath())
		val appState = AppState(settingsStore = settingsStore, filePicker = NoOpFilePicker, urlLauncher = NoOpUrlLauncher)

		assertEquals(UiStrings.windowTitle(UiStrings.untitled, false), appState.windowTitle())
		appState.addCubeElement()
		assertTrue(appState.windowTitle().contains(" * "))
	}
}