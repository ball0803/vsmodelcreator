package at.vintagestory.modelcreator.desktop

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import at.vintagestory.modelcreator.storage.VsmcLog
import at.vintagestory.modelcreator.storage.desktopAppStorage
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.ModelCreatorApp
import at.vintagestory.modelcreator.ui.shell.createDefaultSettingsStore
import at.vintagestory.modelcreator.ui.shell.createDefaultUrlLauncher
import at.vintagestory.modelcreator.ui.theme.editorWindowIcon
import io.github.vinceglb.filekit.FileKit
import okio.FileSystem
import kotlin.system.exitProcess

/**
 * Boots the desktop editor: attaches the session log, reads settings, installs the crash handler,
 * applies the command-line flags, opens the named document before composition, and mounts the
 * Compose window.
 *
 * @param Array<String> args The command-line arguments passed to the process.
 */
fun main(args: Array<String>) {
	val launchOptions = parseDesktopLaunchOptions(args.toList())
	val storage = desktopAppStorage("vsmodelcreator")
	val appDirectories = AppDirectories.fromStorage(storage)
	val sessionLog = attachSessionLog(storage)
	val crashHandler = DesktopCrashHandler(appDirectories, FileSystem.SYSTEM, sessionLog?.path ?: appDirectories.sessionLogFile)

	try {
		// FileKit's native dialogs need a one-time init; `appId` names the per-OS data and cache dirs.
		FileKit.init(appId = "vsmodelcreator")
		VsmcLog.info("VSModelCreator starting; config=${storage.configDirectory}, data=${storage.dataDirectory}")
		sessionLog?.let { openLog -> VsmcLog.info("session log: ${openLog.path}") }
		crashHandler.install()

		// The settings are read before the flags are applied, matching the Java constructor order.
		val settingsStore = createDefaultSettingsStore()
		settingsStore.load()

		// The path flags persist immediately through the write-through settings store.
		val shapePath = launchOptions.shapePath

		if (shapePath != null) {
			settingsStore.setShapePath(shapePath)
		}

		val texturePath = launchOptions.texturePath

		if (texturePath != null) {
			settingsStore.setTexturePath(texturePath)
		}

		val appState =
			AppState(
				settingsStore = settingsStore,
				filePicker = DesktopFilePicker(),
				urlLauncher = createDefaultUrlLauncher(),
				// Read the setting on every upload so a configured id enables uploads and an unset one
				// keeps them disabled without shipping the credential the Java build embedded in source.
				screenshotUploader = DesktopScreenshotUploader(clientIdProvider = { settingsStore.settings.value.imgurClientId }),
				screenshotsDirectory = appDirectories.screenshotsDirectory,
			)

		// The -f document must exist in the session before the first composition so the shell never
		// composes once over the previous empty document.
		val modelFile = launchOptions.modelFile

		if (modelFile != null) {
			appState.openDocumentFromPath(modelFile)
		}

		runDesktopApplication(appState)
	} catch (failure: Throwable) {
		crashHandler.report("Startup failure", failure)
		exitProcess(1)
	}
}

/**
 * Runs the Compose desktop application over the prepared state.
 *
 * The window title follows the session state so the dirty marker and document name update with every
 * edit, and the Exit menu item is wired to close the application.
 *
 * @param AppState appState The shell state already holding the loaded settings and document.
 */
private fun runDesktopApplication(appState: AppState) {
	application {
		val applicationScope = this
		val editorState by appState.session.state.collectAsState()
		val windowTitle = remember(editorState) { appState.windowTitle() }
		val windowState = rememberWindowState(size = DpSize(1200.dp, 780.dp))

		SideEffect {
			appState.exitHandler = { applicationScope.exitApplication() }
		}

		Window(
			onCloseRequest = { appState.requestClose { applicationScope.exitApplication() } },
			state = windowState,
			title = windowTitle,
			icon = editorWindowIcon(),
		) {
			ModelCreatorApp(appState)
		}
	}
}