package at.vintagestory.modelcreator.ui.shell

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import at.vintagestory.modelcreator.edit.CommandId
import at.vintagestory.modelcreator.edit.CommandInvocation
import at.vintagestory.modelcreator.edit.CommandRegistry
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.EditorSessionHooks
import at.vintagestory.modelcreator.edit.EditorState
import at.vintagestory.modelcreator.edit.copyKeyFrameElementsToBackdrop
import at.vintagestory.modelcreator.edit.copyValuesFrom
import at.vintagestory.modelcreator.edit.getOrCreateKeyFrameElement
import at.vintagestory.modelcreator.edit.randomizeTexture
import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.colorconfig.ColorConfigCodec
import at.vintagestory.modelcreator.format.image.UvMapElement
import at.vintagestory.modelcreator.format.image.UvMapExporter
import at.vintagestory.modelcreator.format.image.UvMapFace
import at.vintagestory.modelcreator.format.image.UvMapLayout
import at.vintagestory.modelcreator.format.image.UvMapSide
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.storage.screenshot.AnimatedGifCapture
import at.vintagestory.modelcreator.storage.screenshot.AnimationCapture
import at.vintagestory.modelcreator.storage.screenshot.AnimationPngCapture
import at.vintagestory.modelcreator.storage.screenshot.FrameSource
import at.vintagestory.modelcreator.storage.screenshot.ScreenshotCapture
import at.vintagestory.modelcreator.storage.screenshot.ShareLinks
import at.vintagestory.modelcreator.ui.commands.InputKeyEvent
import at.vintagestory.modelcreator.ui.commands.Keymap
import at.vintagestory.modelcreator.ui.commands.UiCommandIds
import at.vintagestory.modelcreator.ui.commands.defaultKeymap
import at.vintagestory.modelcreator.ui.commands.inputKeyEventFrom
import at.vintagestory.modelcreator.ui.commands.registerCommands
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.texture.loadTexturePreviewBitmap
import at.vintagestory.modelcreator.ui.texture.readPngDimensions
import at.vintagestory.modelcreator.ui.texture.resolveTextureImagePath
import at.vintagestory.modelcreator.ui.transform.applyElementTransform
import at.vintagestory.modelcreator.ui.transform.faceBrightnessForTransform
import at.vintagestory.modelcreator.ui.transform.identityMatrix
import at.vintagestory.modelcreator.ui.workspace.WorkspaceLayoutController
import at.vintagestory.modelcreator.ui.workspace.loadLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.time.TimeSource

/**
 * The selected mount backdrop animation and its synchronized playhead frame.
 *
 * @property AnimationId? animationId The mount backdrop animation being played, or null when none is selected.
 * @property Int currentFrame The mount animation frame synchronized with the main timeline.
 */
data class MountBackdropPlayback(
	val animationId: AnimationId? = null,
	val currentFrame: Int = 0,
)

/**
 * The face vertex currently hovered by a wind-mode picker row.
 *
 * @property ElementId elementId The element owning the face.
 * @property BlockFacing side The face side.
 * @property Int vertexIndex The corner index from zero to three.
 */
data class HoveredFaceVertex(
	val elementId: ElementId,
	val side: BlockFacing,
	val vertexIndex: Int,
)

/**
 * The application state and shell actions behind the Compose window.
 *
 * Holds the editing session, the loaded settings store, the command registry and keymap, the active
 * dialog and status line, and the platform boundaries for file pickers, viewport frames, and URL
 * opening.  Panels read the session and call these helpers for UI-triggered operations rather than
 * touching file IO or platform services directly.
 *
 * @property SettingsStore settingsStore The persisted settings store; [SettingsStore.load] is called at construction.
 * @property EditorDocument initialDocument The document the session starts with.
 * @property FileSystem fileSystem The file system used by document, screenshot, and settings IO.
 * @property FormatRegistry formatRegistry The document codec registry.
 * @property DocumentInteropAdapter interopAdapter The adapter between the format document and the runtime model.
 * @property FilePicker filePicker The native file picker boundary.
 * @property UrlLauncher urlLauncher The browser URL launcher.
 * @property ScreenshotUploader screenshotUploader The Imgur upload boundary.
 * @property CommandRegistry commands The command registry shared by menus and shortcuts.
 * @property Path screenshotsDirectory The directory that stages captured screenshots for upload.
 * @property ClipboardWriter clipboardWriter The system clipboard boundary used after uploads.
 * @property TextureFileWatcher textureWatcher The watcher used for autoreloading changed texture files.
 * @property Long textureAutoReloadDelayMillis The debounce delay before a watched texture reloads.
 */
class AppState(
	val settingsStore: SettingsStore = createDefaultSettingsStore(),
	initialDocument: EditorDocument = EditorDocument(),
	val fileSystem: FileSystem = FileSystem.SYSTEM,
	val formatRegistry: FormatRegistry = FormatRegistry.default,
	val interopAdapter: DocumentInteropAdapter = DocumentInteropAdapter(formatRegistry, fileSystem),
	val filePicker: FilePicker = NoOpFilePicker,
	val urlLauncher: UrlLauncher = createDefaultUrlLauncher(),
	val screenshotUploader: ScreenshotUploader = NoOpScreenshotUploader,
	val commands: CommandRegistry = registerCommands(),
	val screenshotsDirectory: Path = defaultScreenshotsDirectoryPath(),
	val clipboardWriter: ClipboardWriter = createDefaultClipboardWriter(),
	val textureWatcher: TextureFileWatcher = createDefaultTextureFileWatcher(),
	val textureAutoReloadDelayMillis: Long = 100L,
) {
	init {
		settingsStore.load()
	}

	/** The editing session over the current document. */
	val session: EditorSession =
		EditorSession(
			initialDocument = initialDocument,
			hooks =
				EditorSessionHooks(
					save = { saveDocument() },
					reloadTextures = { reloadTextures() },
					requestSnowTexture = { requestSnowTexture() },
				),
		)

	/** The keymap shared by key dispatch and menu chord labels. */
	val keymap: Keymap =
		defaultKeymap { commandId, event ->
			dispatchFromKey(commandId, event)
		}

	/** The current settings snapshot. */
	val settings: StateFlow<Settings> = settingsStore.settings

	/**
	 * The workspace layout controller owning the active workspace and every area tree.  Constructed
	 * once from the persisted layout, seeding the default layout when the stored value is absent or
	 * corrupt; the shell composes the tabs and area tree from it and persists its changes back to
	 * [settingsStore].
	 */
	val workspaceLayoutController: WorkspaceLayoutController = WorkspaceLayoutController(loadLayout(settingsStore))

	/** The current editing state snapshot. */
	val editorState: StateFlow<EditorState> = session.state

	private val mutableDialog = MutableStateFlow<UiDialog?>(null)

	/** The dialog currently open, or null when none is shown. */
	val dialog: StateFlow<UiDialog?> = mutableDialog.asStateFlow()

	private val mutablePaletteOpen = MutableStateFlow(false)

	/** Whether the command palette overlay is open. */
	val paletteOpen: StateFlow<Boolean> = mutablePaletteOpen.asStateFlow()

	private val mutableStatus = MutableStateFlow<UiStatus?>(null)

	/** The latest status line, or null when none is shown. */
	val status: StateFlow<UiStatus?> = mutableStatus.asStateFlow()

	private val mutableTransparent = MutableStateFlow(true)

	/** Whether texture transparency rendering is enabled. */
	val transparent: StateFlow<Boolean> = mutableTransparent.asStateFlow()

	private val mutableTreadmillEnabled = MutableStateFlow(false)

	/** Whether the viewport treadmill animation playback is enabled. */
	val treadmillEnabled: StateFlow<Boolean> = mutableTreadmillEnabled.asStateFlow()

	private val mutableTreadmillSpeed = MutableStateFlow(1f)

	/** The treadmill animation playback speed multiplier. */
	val treadmillSpeed: StateFlow<Float> = mutableTreadmillSpeed.asStateFlow()

	private val mutableWindPreviewMode = MutableStateFlow(0)

	/** The wind preview mode: 0 off, 1 selected element, 2 all elements. */
	val windPreviewMode: StateFlow<Int> = mutableWindPreviewMode.asStateFlow()

	private val mutableTextureRevision = MutableStateFlow(0)

	/** Increments whenever the viewport should reload its texture pages from disk. */
	val textureRevision: StateFlow<Int> = mutableTextureRevision.asStateFlow()

	private val textureBitmapCache = LinkedHashMap<String, ImageBitmap?>()

	private val mutableTextureClipboard = MutableStateFlow<TextureCode?>(null)

	/** The texture code copied from a face for pasting onto faces or whole elements. */
	val textureClipboard: StateFlow<TextureCode?> = mutableTextureClipboard.asStateFlow()

	private val mutableBackdrop = MutableStateFlow<EditorDocument?>(null)

	/** The loaded backdrop document, or null when none is set. */
	val backdrop: StateFlow<EditorDocument?> = mutableBackdrop.asStateFlow()

	private val mutableMountBackdrop = MutableStateFlow<EditorDocument?>(null)

	/** The loaded mount backdrop document, or null when none is set. */
	val mountBackdrop: StateFlow<EditorDocument?> = mutableMountBackdrop.asStateFlow()

	private val mutableMountBackdropPlayback = MutableStateFlow(MountBackdropPlayback())

	/** The selected mount backdrop animation and its synchronized frame. */
	val mountBackdropPlayback: StateFlow<MountBackdropPlayback> = mutableMountBackdropPlayback.asStateFlow()

	private val mountAnimationFrames = LinkedHashMap<AnimationId, Int>()

	private val mutableColorConfig = MutableStateFlow<Map<String, Int>>(emptyMap())

	/** The element name to opaque ARGB color map loaded from the color config file, keyed by lowercase name. */
	val colorConfig: StateFlow<Map<String, Int>> = mutableColorConfig.asStateFlow()

	private val mutableRightTab = MutableStateFlow(0)

	/** The selected right sidebar tab index: zero Cube, one Face, two Keyframe, three Attachment Points. */
	val rightTab: StateFlow<Int> = mutableRightTab.asStateFlow()

	private val mutableHoveredFaceVertex = MutableStateFlow<HoveredFaceVertex?>(null)

	/** The face vertex highlighted by a wind-mode picker hover, or null when none is hovered. */
	val hoveredFaceVertex: StateFlow<HoveredFaceVertex?> = mutableHoveredFaceVertex.asStateFlow()

	private val watcherScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
	private var activeTextureWatchSignature: String = ""
	private var pendingAutoReloadJob: Job? = null
	private var pendingScreenshotUpload = false

	/** The viewport controller registered by the jvmMain viewport surface. */
	var viewportController: ViewportController? = null

	/** Callback invoked by the Exit menu item; the desktop entry point sets it to close its window. */
	var exitHandler: (() -> Unit)? = null

	private val pressedKeys = HashSet<Key>()
	private val monotonicStart: TimeSource.Monotonic.ValueTimeMark = TimeSource.Monotonic.markNow()

	init {
		val loadedSettings = settingsStore.settings.value
		session.setRoundUvMode(loadedSettings.roundUVMode)
		session.setNoTextureScale(loadedSettings.noTexScale.toDouble())
		val startupColorPath = loadedSettings.colorPath

		if (startupColorPath != null) {
			loadColorConfigFromPath(startupColorPath, reportStatus = false)
		}

		refreshTextureWatcher()
	}

	/**
	 * Builds the current window title from the document path and dirty flag.
	 *
	 * @return String The title text.
	 */
	fun windowTitle(): String {
		val document = session.document
		val path = document.filePath
		val documentName =
			if (path == null) {
				UiStrings.untitled
			} else {
				path.replace('\\', '/').substringAfterLast('/')
			}

		return UiStrings.windowTitle(documentName, document.needsSaving)
	}

	/**
	 * Dispatches one command identifier through the editing registry, or through the shell action table.
	 *
	 * @param CommandId commandId The command identifier to dispatch.
	 * @param CommandInvocation? invocation The run-time inputs, or null to build the default invocation.
	 * @return Boolean True when a command or shell action handled the identifier.
	 */
	fun dispatch(commandId: CommandId, invocation: CommandInvocation? = null): Boolean {
		val effectiveInvocation = invocation ?: CommandInvocation(cameraAngle = cameraAngle())

		if (commands.dispatch(commandId, session, effectiveInvocation)) {
			return true
		}

		when (commandId) {
			UiCommandIds.fileNew -> {
				newDocument()
			}

			UiCommandIds.fileOpen -> {
				openDocument()
			}

			UiCommandIds.fileImport -> {
				importDocument()
			}

			UiCommandIds.fileSaveAs -> {
				saveDocumentAs()
			}

			UiCommandIds.paletteOpen -> {
				openPalette()
			}

			else -> {
				return false
			}
		}

		return true
	}

	/**
	 * Dispatches a command reached from the keymap, carrying the control modifier for slow movement.
	 *
	 * @param CommandId commandId The command identifier.
	 * @param InputKeyEvent event The triggering key event.
	 */
	private fun dispatchFromKey(commandId: CommandId, event: InputKeyEvent) {
		dispatch(
			commandId,
			CommandInvocation(
				cameraAngle = cameraAngle(),
				slow = event.controlPressed,
			),
		)
	}

	/**
	 * Feeds one Compose key event to the keymap.
	 *
	 * @param KeyEvent event The Compose key event.
	 * @return Boolean True when an event consumed a bound shortcut.
	 */
	fun handleKeyEvent(event: KeyEvent): Boolean {
		if (mutablePaletteOpen.value) {
			if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
				closePalette()

				return true
			}

			return false
		}

		val isKeyDown = event.type == KeyEventType.KeyDown
		val alreadyDown = event.key in pressedKeys
		val repeated = isKeyDown && alreadyDown

		if (isKeyDown) {
			pressedKeys += event.key
		} else {
			pressedKeys -= event.key
		}

		val timestampNanos = monotonicStart.elapsedNow().inWholeNanoseconds
		val inputEvent = inputKeyEventFrom(event, repeated && isKeyDown, timestampNanos)
		keymap.manager.notifyListeners(inputEvent)

		return keymap.entries.any { entry -> entry.chord.matches(inputEvent) && inputEvent.pressed }
	}

	/**
	 * Returns the viewport camera yaw for cardinal movement, or zero when no viewport is attached.
	 *
	 * @return Double The camera yaw in degrees.
	 */
	fun cameraAngle(): Double = viewportController?.cameraAngle() ?: 0.0

	/**
	 * Shows one dialog, replacing any dialog already open.
	 *
	 * @param UiDialog target The dialog to show.
	 */
	fun showDialog(target: UiDialog) {
		mutableDialog.value = target
	}

	/**
	 * Hides the currently open dialog.
	 */
	fun dismissDialog() {
		mutableDialog.value = null
	}

	/**
	 * Opens the command palette overlay.
	 */
	fun openPalette() {
		mutablePaletteOpen.value = true
	}

	/**
	 * Closes the command palette overlay.
	 */
	fun closePalette() {
		mutablePaletteOpen.value = false
	}

	/**
	 * Publishes a transient status message.
	 *
	 * @param String text The resolved message text.
	 * @param Boolean isError Whether the message reports a failure.
	 */
	fun setStatus(text: String, isError: Boolean = false) {
		mutableStatus.value = UiStatus(text, isError)
	}

	/**
	 * Clears the status line.
	 */
	fun clearStatus() {
		mutableStatus.value = null
	}

	/**
	 * Selects one right sidebar tab index.
	 *
	 * @param Int index The tab index from zero to three.
	 */
	fun setRightTab(index: Int) {
		mutableRightTab.value = index.coerceIn(0, 3)
	}

	/**
	 * Highlights one face vertex in the viewport, or clears the highlight with null.
	 *
	 * @param HoveredFaceVertex? vertex The hovered vertex selection, or null to clear it.
	 */
	fun setHoveredFaceVertex(vertex: HoveredFaceVertex?) {
		mutableHoveredFaceVertex.value = vertex
	}

	/**
	 * Replaces the current document with an empty one and resets the history.
	 */
	fun newDocument() {
		textureBitmapCache.clear()
		mutableBackdrop.value = null
		mutableMountBackdrop.value = null
		mountAnimationFrames.clear()
		mutableMountBackdropPlayback.value = MountBackdropPlayback()
		session.loadDocument(EditorDocument())
		refreshTextureWatcher()
	}

	/**
	 * Opens a document through the file picker boundary.
	 */
	fun openDocument() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickOpenFile(UiStrings.filePickerOpenJson, listOf("json")) { path ->
			if (path != null) {
				openDocumentFromPath(path)
			}
		}
	}

	/**
	 * Reads, decodes, and loads one document file into the session.
	 *
	 * @param String path The document path.
	 * @return Boolean True when the document loaded.
	 */
	fun openDocumentFromPath(path: String): Boolean {
		val content =
			try {
				fileSystem.read(path.toPath()) { readByteArray() }
			} catch (exception: Exception) {
				setStatus(UiStrings.statusOpenFailed + " " + (exception.message ?: ""), true)

				return false
			}

		return when (
			val result =
				interopAdapter.ingest(
					fileName = path,
					content = content,
					textureBasePath = settings.value.texturePath,
					projectType = "normal",
					noTextureScale = textureScaleDivisor(),
					textureFileExists = ::textureFileExists,
				)
		) {
			is DocumentLoadResult.Loaded -> {
				textureBitmapCache.clear()
				session.loadDocument(result.document.copy(filePath = path))
				settingsStore.setFilePath(path)
				refreshTextureWatcher()
				setStatus(UiStrings.statusOpened(path))

				true
			}

			is DocumentLoadResult.Failed -> {
				setStatus(UiStrings.statusOpenFailed + " " + result.reason, true)

				false
			}
		}
	}

	/**
	 * Opens an import picker and merges the chosen document into the current one.
	 */
	fun importDocument() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickOpenFile(UiStrings.filePickerImportJson, listOf("json")) { path ->
			if (path != null) {
				importDocumentFromPath(path)
			}
		}
	}

	/**
	 * Imports one document file by appending its elements, animations, and textures to the current document.
	 *
	 * @param String path The document path to import.
	 * @return Boolean True when the import succeeded.
	 */
	fun importDocumentFromPath(path: String): Boolean {
		val content =
			try {
				fileSystem.read(path.toPath()) { readByteArray() }
			} catch (exception: Exception) {
				setStatus(UiStrings.statusImportFailed + " " + (exception.message ?: ""), true)

				return false
			}

		return when (
			val result =
				interopAdapter.ingest(
					fileName = path,
					content = content,
					textureBasePath = settings.value.texturePath,
					projectType = "normal",
					noTextureScale = textureScaleDivisor(),
					textureFileExists = ::textureFileExists,
				)
		) {
			is DocumentLoadResult.Loaded -> {
				textureBitmapCache.clear()
				session.updateDocument { current ->
					interopAdapter.merge(current, result.document)
				}
				refreshTextureWatcher()
				setStatus(UiStrings.statusOpened(path))

				true
			}

			is DocumentLoadResult.Failed -> {
				setStatus(UiStrings.statusImportFailed + " " + result.reason, true)

				false
			}
		}
	}

	/**
	 * Saves the current document to its remembered path, or opens Save As when it has never been saved.
	 */
	fun saveDocument() {
		val path = session.document.filePath

		if (path == null) {
			saveDocumentAs()
		} else {
			saveDocumentToPath(path)
		}
	}

	/**
	 * Opens a save picker and saves the document to the chosen path.
	 */
	fun saveDocumentAs() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickSaveFile(UiStrings.filePickerSaveJson, "model.json", listOf("json")) { path ->
			if (path != null) {
				val ensuredPath = if (path.endsWith(".json", ignoreCase = true)) path else "$path.json"
				saveDocumentToPath(ensuredPath)
			}
		}
	}

	/**
	 * Encodes and writes the current document to one path, then marks the session saved.
	 *
	 * @param String path The destination path.
	 * @return Boolean True when the write succeeded.
	 */
	fun saveDocumentToPath(path: String): Boolean =
		try {
			val bytes =
				interopAdapter.export(
					fileName = path,
					document = session.document,
					saveDisabledFaces = settings.value.saveDisabledFaces,
					textureBasePath = settings.value.texturePath,
				)
			writeBytes(path, bytes)
			session.markSaved(path)
			settingsStore.setFilePath(path)
			setStatus(UiStrings.statusSaved(path))

			true
		} catch (exception: Exception) {
			setStatus(UiStrings.statusSaveFailed + " " + (exception.message ?: ""), true)

			false
		}

	/**
	 * Opens a directory picker for the texture base path setting.
	 */
	fun chooseTextureBasePath() {
		chooseBasePath(UiStrings.filePickerTexturePath, directories = true) { path ->
			settingsStore.setTexturePath(path)
			refreshTextureWatcher()
		}
	}

	/**
	 * Opens the shape base path picker.
	 */
	fun chooseShapeBasePath() {
		chooseBasePath(UiStrings.filePickerShapePath, directories = true) { path ->
			settingsStore.setShapePath(path)
		}
	}

	/**
	 * Opens the color configuration file picker.
	 */
	fun chooseColorConfigPath() {
		chooseBasePath(UiStrings.filePickerColorPath, directories = false) { path ->
			settingsStore.setColorPath(path)
			reloadColorConfig()
		}
	}

	/**
	 * Reloads the element color config from the configured path, clearing stale colors first.
	 *
	 * @return Boolean True when the file was readable and decoded.
	 */
	fun reloadColorConfig(): Boolean {
		val path = settings.value.colorPath

		if (path == null) {
			mutableColorConfig.value = emptyMap()
			setStatus(UiStrings.statusColorConfigNotFound, true)

			return false
		}

		return loadColorConfigFromPath(path, reportStatus = true)
	}

	/**
	 * Reads and decodes one color config file into the observable color map.
	 *
	 * @param String path The color config file path.
	 * @param Boolean reportStatus Whether to publish a status line for the result.
	 * @return Boolean True when the file was readable and decoded.
	 */
	private fun loadColorConfigFromPath(path: String, reportStatus: Boolean): Boolean {
		mutableColorConfig.value = emptyMap()
		val target = path.toPath()

		if (!fileSystem.exists(target)) {
			if (reportStatus) {
				setStatus(UiStrings.statusColorConfigNotFound, true)
			}

			return false
		}

		return try {
			val text = fileSystem.read(target) { readUtf8() }
			val decoded = ColorConfigCodec.decode(text)
			mutableColorConfig.value = decoded.colors

			if (reportStatus) {
				val warning = decoded.warnings.firstOrNull()

				if (warning != null && decoded.colors.isEmpty()) {
					setStatus(UiStrings.statusColorConfigFailed + " " + warning, true)

					false
				} else {
					setStatus(UiStrings.statusColorConfigLoaded)

					true
				}
			} else {
				true
			}
		} catch (exception: Exception) {
			if (reportStatus) {
				setStatus(UiStrings.statusColorConfigFailed + " " + (exception.message ?: ""), true)
			}

			false
		}
	}

	/**
	 * Runs a picker request and stores the chosen path in settings.
	 *
	 * @param String title The dialog title.
	 * @param Boolean directories Whether directories are chosen.
	 * @param Function onChosen Stores the chosen path.
	 */
	private fun chooseBasePath(title: String, directories: Boolean, onChosen: (String) -> Unit) {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickPath(title, directories) { path ->
			if (path != null) {
				onChosen(path)
			}
		}
	}

	/**
	 * Opens a backdrop model picker and attaches it to the document.
	 */
	fun chooseBackdrop() {
		chooseBackdropFlow(mount = false)
	}

	/**
	 * Opens a mount backdrop model picker and attaches it to the document.
	 */
	fun chooseMountBackdrop() {
		chooseBackdropFlow(mount = true)
	}

	/**
	 * Loads a backdrop file and stores it beside the document.
	 *
	 * @param Boolean mount Whether this is the mount backdrop rather than the main backdrop.
	 */
	private fun chooseBackdropFlow(mount: Boolean) {
		val title = if (mount) UiStrings.filePickerOpenMountBackdrop else UiStrings.filePickerOpenBackdrop

		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickOpenFile(title, listOf("json")) { path ->
			if (path != null) {
				loadBackdropFromPath(path, mount)
			}
		}
	}

	/**
	 * Reads a backdrop file, attaches its document, and records its path on the document.
	 *
	 * @param String path The backdrop document path.
	 * @param Boolean mount Whether this is the mount backdrop.
	 * @return Boolean True when the backdrop loaded.
	 */
	fun loadBackdropFromPath(path: String, mount: Boolean): Boolean {
		val content =
			try {
				fileSystem.read(path.toPath()) { readByteArray() }
			} catch (exception: Exception) {
				setStatus(UiStrings.statusOpenFailed + " " + (exception.message ?: ""), true)

				return false
			}

		val shapePath = deriveBackdropShapePath(path, settings.value.shapePath)

		return when (
			val result =
				interopAdapter.ingest(
					fileName = path,
					content = content,
					textureBasePath = settings.value.texturePath,
					projectType = if (mount) "mountbackdrop" else "backdrop",
					noTextureScale = textureScaleDivisor(),
					textureFileExists = ::textureFileExists,
				)
		) {
			is DocumentLoadResult.Loaded -> {
				textureBitmapCache.clear()

				if (mount) {
					mutableMountBackdrop.value = result.document
					mountAnimationFrames.clear()
					mutableMountBackdropPlayback.value =
						MountBackdropPlayback(
							animationId = result.document.animations.firstOrNull()?.name,
							currentFrame = 0,
						)
					session.setMountBackDropShape(shapePath)
				} else {
					mutableBackdrop.value = result.document
					session.setBackDropShape(shapePath)
				}

				refreshTextureWatcher()

				true
			}

			is DocumentLoadResult.Failed -> {
				setStatus(UiStrings.statusOpenFailed + " " + result.reason, true)

				false
			}
		}
	}

	/**
	 * Clears the main backdrop document and its shape reference.
	 */
	fun clearBackdrop() {
		mutableBackdrop.value = null
		session.setBackDropShape(null)
		refreshTextureWatcher()
	}

	/**
	 * Clears the mount backdrop document and its shape reference.
	 */
	fun clearMountBackdrop() {
		mutableMountBackdrop.value = null
		mountAnimationFrames.clear()
		mutableMountBackdropPlayback.value = MountBackdropPlayback()
		session.setMountBackDropShape(null)
		refreshTextureWatcher()
	}

	/**
	 * Selects one mount backdrop animation without changing the main document's animation.
	 *
	 * @param Animation animation The mount animation template to select.
	 * @return Boolean True when the mount selection changed.
	 */
	fun selectMountBackdropAnimation(animation: Animation): Boolean {
		val mountDocument = mutableMountBackdrop.value ?: return false
		val resolved = mountDocument.findAnimation(animation.name) ?: animation
		val currentPlayback = mutableMountBackdropPlayback.value

		if (currentPlayback.animationId == resolved.name) {
			return false
		}

		val storedFrame = mountAnimationFrames[resolved.name] ?: 0
		mutableMountBackdropPlayback.value =
			MountBackdropPlayback(animationId = resolved.name, currentFrame = storedFrame)

		return true
	}

	/**
	 * Sets the main playhead frame and advances the mount backdrop frame by the same delta.
	 *
	 * @param Int frameNumber The new main playhead frame.
	 * @return Boolean True when the main playhead changed.
	 */
	fun selectFrame(frameNumber: Int): Boolean {
		val previousFrame = session.selection.currentFrame
		val changed = session.setCurrentFrame(frameNumber)

		if (!changed) {
			return false
		}

		val delta = frameNumber - previousFrame
		val mountPlayback = mutableMountBackdropPlayback.value
		val mountAnimation = mountPlayback.animationId?.let { animationId -> mutableMountBackdrop.value?.findAnimation(animationId) }

		if (mountAnimation != null) {
			var nextMountFrame = mountPlayback.currentFrame

			if (delta != 0) {
				val length = mountAnimation.quantityFrames.coerceAtLeast(1)
				nextMountFrame = wrapFrame(nextMountFrame + delta, length)
			}

			if (frameNumber == 0) {
				nextMountFrame = 0
			}

			setMountBackdropFrame(nextMountFrame)
		}

		return true
	}

	/**
	 * Advances the main playhead one frame and advances the mount backdrop one frame.
	 *
	 * @return Boolean True when the main playhead changed.
	 */
	fun nextFrame(): Boolean {
		val changed = session.nextFrame()

		if (!changed) {
			return false
		}

		val mountPlayback = mutableMountBackdropPlayback.value
		val mountAnimation = mountPlayback.animationId?.let { animationId -> mutableMountBackdrop.value?.findAnimation(animationId) }

		if (mountAnimation != null) {
			setMountBackdropFrame(wrapFrame(mountPlayback.currentFrame + 1, mountAnimation.quantityFrames.coerceAtLeast(1)))
		}

		return true
	}

	/**
	 * Moves the main playhead back one frame and moves the mount backdrop back one frame.
	 *
	 * @return Boolean True when the main playhead changed.
	 */
	fun previousFrame(): Boolean {
		val changed = session.previousFrame()

		if (!changed) {
			return false
		}

		val mountPlayback = mutableMountBackdropPlayback.value
		val mountAnimation = mountPlayback.animationId?.let { animationId -> mutableMountBackdrop.value?.findAnimation(animationId) }

		if (mountAnimation != null) {
			var nextMountFrame = wrapFrame(mountPlayback.currentFrame - 1, mountAnimation.quantityFrames.coerceAtLeast(1))

			if (session.selection.currentFrame == 0) {
				nextMountFrame = 0
			}

			setMountBackdropFrame(nextMountFrame)
		}

		return true
	}

	/**
	 * Stores one mount backdrop playhead frame and publishes the new playback snapshot.
	 *
	 * @param Int frame The mount backdrop frame.
	 */
	private fun setMountBackdropFrame(frame: Int) {
		val currentPlayback = mutableMountBackdropPlayback.value
		val animationId = currentPlayback.animationId

		if (animationId != null) {
			mountAnimationFrames[animationId] = frame
		}

		mutableMountBackdropPlayback.value = currentPlayback.copy(currentFrame = frame)
	}

	/**
	 * Wraps a frame number into the zero-to-length range.
	 *
	 * @param Int frame The unwrapped frame number.
	 * @param Int length The positive animation frame count.
	 * @return Int The wrapped frame number.
	 */
	private fun wrapFrame(frame: Int, length: Int): Int = ((frame % length) + length) % length

	/**
	 * Selects one backdrop animation in the main document and copies matching key frame values into the backdrop.
	 *
	 * @param Animation animation The chosen backdrop animation template.
	 * @return Boolean True when the backdrop document changed.
	 */
	fun selectBackdropAnimation(animation: Animation): Boolean {
		session.ensureAnimationSelected(animation)
		val backdropDocument = mutableBackdrop.value ?: return false
		val mainAnimation = session.document.findAnimation(animation.name) ?: return false
		val updatedAnimations =
			backdropDocument.animations.map { target ->
				if (target.name == animation.name) {
					mainAnimation.copyKeyFrameElementsToBackdrop(target)
				} else {
					target
				}
			}

		if (updatedAnimations == backdropDocument.animations) {
			return false
		}

		mutableBackdrop.value = backdropDocument.copy(animations = updatedAnimations)

		return true
	}

	/**
	 * Copies one edited key frame element from the main animation into the matching backdrop animation.
	 *
	 * @param ElementId elementId The animated element whose entry changed.
	 * @param Int frameNumber The key frame number that was edited.
	 * @return Boolean True when the backdrop document changed.
	 */
	fun syncKeyFrameElementToBackdrop(elementId: ElementId, frameNumber: Int): Boolean {
		val backdropDocument = mutableBackdrop.value ?: return false
		val mainAnimationId = session.selection.selectedAnimationId ?: return false
		val mainAnimation = session.document.findAnimation(mainAnimationId) ?: return false
		val mainEntry = mainAnimation.keyFrameAt(frameNumber)?.keyFrameElementFor(elementId) ?: return false
		var changed = false
		val updatedAnimations =
			backdropDocument.animations.map { target ->
				if (target.name != mainAnimationId) {
					return@map target
				}

				val ensured = target.getOrCreateKeyFrameElement(elementId, frameNumber)
				val copiedEntry = ensured.element.copyValuesFrom(mainEntry)
				val updatedAnimation =
					ensured.animation.copy(
						keyframes =
							ensured.animation.keyframes.map { keyFrame ->
								if (keyFrame.frameNumber != frameNumber) {
									keyFrame
								} else {
									keyFrame.copy(
										elements =
											keyFrame.elements.map { entry ->
												if (entry.animatedElementId == copiedEntry.animatedElementId) copiedEntry else entry
											},
									)
								}
							},
					)

				if (updatedAnimation != target) {
					changed = true
				}

				updatedAnimation
			}

		if (!changed) {
			return false
		}

		mutableBackdrop.value = backdropDocument.copy(animations = updatedAnimations)

		return true
	}

	/**
	 * Adds a default cube element as a child of the selected element or as a root.
	 */
	fun addCubeElement() {
		session.addElementAsChild(Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0)))
	}

	/**
	 * Adds a single-face element as a child of the selected element or as a root.
	 */
	fun addFaceElement() {
		val faces = BlockFacing.entries.associateWith { side -> Face(side = side, enabled = side == BlockFacing.NORTH) }
		session.addElementAsChild(
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
				faces = faces,
			),
		)
	}

	/**
	 * Mirrors the settings grid toggle.
	 *
	 * @param Boolean enabled Whether the grid is shown.
	 */
	fun setShowGrid(enabled: Boolean) {
		settingsStore.setShowGrid(enabled)
	}

	/**
	 * Mirrors the UV element names toggle.
	 *
	 * @param Boolean enabled Whether names are drawn in the UV editor.
	 */
	fun setUvShowNames(enabled: Boolean) {
		settingsStore.setUvShowNames(enabled)
	}

	/**
	 * Mirrors the element shade toggle.
	 *
	 * @param Boolean enabled Whether element shading is drawn.
	 */
	fun setShowShade(enabled: Boolean) {
		settingsStore.setShowShade(enabled)
	}

	/**
	 * Mirrors the dark mode toggle.
	 *
	 * @param Boolean enabled Whether the dark palette is selected.
	 */
	fun setDarkMode(enabled: Boolean) {
		settingsStore.setDarkMode(enabled)
	}

	/**
	 * Mirrors the transparent rendering toggle.
	 *
	 * @param Boolean enabled Whether transparency is drawn.
	 */
	fun setTransparent(enabled: Boolean) {
		mutableTransparent.value = enabled
	}

	/**
	 * Mirrors the round UV mode setting into the session view state.
	 *
	 * @param Boolean enabled Whether auto-UV rounds the extent.
	 */
	fun setRoundUvMode(enabled: Boolean) {
		settingsStore.setRoundUVMode(enabled)
		session.setRoundUvMode(enabled)
	}

	/**
	 * Mirrors the Saraty mode preference stored under `uvRotateRename`.
	 *
	 * @param Boolean enabled Whether Saraty compatibility mode is active.
	 */
	fun setSaratyMode(enabled: Boolean) {
		settingsStore.setUvRotateRename(enabled)
	}

	/**
	 * Mirrors the save-disabled-faces preference.
	 *
	 * @param Boolean enabled Whether disabled faces are written.
	 */
	fun setSaveDisabledFaces(enabled: Boolean) {
		settingsStore.setSaveDisabledFaces(enabled)
	}

	/**
	 * Mirrors the texture autoreload preference.
	 *
	 * @param Boolean enabled Whether changed textures reload automatically.
	 */
	fun setAutoreloadTexture(enabled: Boolean) {
		settingsStore.setAutoreloadTexture(enabled)
		refreshTextureWatcher()
	}

	/**
	 * Mirrors the reparented element position preference.
	 *
	 * @param Boolean enabled Whether reparented elements stay in place.
	 */
	fun setRepositionWhenReparented(enabled: Boolean) {
		settingsStore.setRepositionWhenReparented(enabled)
	}

	/**
	 * Sets the wind preview mode.
	 *
	 * @param Int mode The mode: 0 off, 1 selected element, 2 all elements.
	 */
	fun setWindPreviewMode(mode: Int) {
		mutableWindPreviewMode.value = mode
	}

	/**
	 * Updates the treadmill playback toggle and speed read by the viewport.
	 *
	 * @param Boolean enabled Whether treadmill playback is enabled.
	 * @param Float speed The treadmill speed multiplier.
	 */
	fun setTreadmill(enabled: Boolean, speed: Float) {
		mutableTreadmillEnabled.value = enabled
		mutableTreadmillSpeed.value = speed
	}

	/**
	 * Sets the angle unlock flag on the document and in settings.
	 *
	 * @param Boolean enabled Whether all angles are unlocked.
	 */
	fun setUnlockAngles(enabled: Boolean) {
		session.setAllAngles(enabled)
		settingsStore.setUnlockAngles(enabled)
	}

	/**
	 * Sets the entity texture mode on the document.
	 *
	 * @param Boolean enabled Whether entity texturing mode is active.
	 */
	fun setEntityTextureMode(enabled: Boolean) {
		session.setEntityTextureMode(enabled)
	}

	/**
	 * Sets the right sidebar width in pixels.
	 *
	 * @param Int width The sidebar width.
	 */
	fun setRightBarWidth(width: Int) {
		settingsStore.setRightBarWidth(width.coerceIn(160, 520))
	}

	/**
	 * Sets the element tree height in pixels.
	 *
	 * @param Int height The tree height.
	 */
	fun setElementTreeHeight(height: Int) {
		settingsStore.setElementTreeHeight(height.coerceAtLeast(80))
	}

	/**
	 * Sets the fallback texture scale used by the UV preview and UV map export.
	 *
	 * @param Float scale The pixels-per-voxel scale.
	 */
	fun setNoTextureScale(scale: Float) {
		settingsStore.setNoTexScale(scale)
		settingsStore.setTexScale(scale)
		session.setNoTextureScale(scale.toDouble())
	}

	/**
	 * Deletes texture entries no face references.
	 */
	fun deleteUnusedTextures() {
		session.clearUnusedTextures()
		refreshTextureWatcher()
	}

	/**
	 * Generates snow layers on horizontal top faces.
	 */
	fun generateSnowLayers() {
		session.generateSnowLayers()
		refreshTextureWatcher()
	}

	/**
	 * Rounds element positions and sizes to one decimal place.
	 */
	fun reduceDecimals() {
		session.reduceDecimals()
	}

	/**
	 * Rotates the selected element tree 90 degrees clockwise around the Y axis.
	 *
	 * @return Boolean True when an element was selected and rotated.
	 */
	fun rotateSelectedClockwise(): Boolean = session.rotateSelectedElement90(0, -1, 0)

	/**
	 * Rotates the selected element tree 90 degrees anticlockwise around the Y axis.
	 *
	 * @return Boolean True when an element was selected and rotated.
	 */
	fun rotateSelectedAntiClockwise(): Boolean = session.rotateSelectedElement90(0, 1, 0)

	/**
	 * Guesses wind modes for the selected element, or every root when none is selected.
	 *
	 * @param Int mode The Java auto-wind mode number.
	 * @return Boolean True when the document changed.
	 */
	fun autoGuessWindMode(mode: Int): Boolean = session.autoGuessWindModes(mode)

	/**
	 * Resizes the selected element tree by a multiplier with optional UV scaling.
	 *
	 * @param Float multiplier The size multiplier.
	 * @param Boolean scaleUv The Scale UV checkbox state passed through to the editing layer.
	 * @return Boolean True when an element was selected and resized.
	 */
	fun resizeSelectedElement(multiplier: Float, scaleUv: Boolean): Boolean =
		session.resizeSelectedElement(multiplier, scaleUv)

	/**
	 * Publishes the current triangle count as a status message.
	 */
	fun countTriangles() {
		setStatus(UiStrings.statusTriangleCount(session.countTriangles()))
	}

	/**
	 * Rewrites every animation code from its lowercased name with spaces replaced by dashes.
	 */
	fun autoGenerateAnimationCodes() {
		session.updateDocument { document ->
			document.copy(
				animations =
					document.animations.map { animation ->
						animation.copy(code = animation.name.value.lowercase().replace(' ', '-'))
					},
			)
		}
	}

	/**
	 * Randomizes every root element's texture placement, including children.
	 */
	fun randomizeAllElementTextures() {
		val context = session.uvContext()
		session.updateDocument { document ->
			document.copy(
				rootElements =
					document.rootElements.map { element ->
						element.randomizeTexture(context, Random.Default, true)
					},
			)
		}
	}

	/**
	 * Randomizes the selected element's texture placement, including children.
	 */
	fun randomizeSelectedElementTexture() {
		session.randomizeSelectedElementTexture(true)
	}

	/**
	 * Decodes and caches one document texture bitmap for the UV sidebar and face previews.
	 *
	 * The cache key includes the texture revision, the configured base path, and the entry path and
	 * dimensions, so a reload or a path change drops every stale bitmap automatically.
	 *
	 * @param TextureCode? textureCode The texture code to decode, or null when no texture is selected.
	 * @return ImageBitmap? The decoded bitmap, or null when the texture is absent or unreadable.
	 */
	fun textureBitmap(textureCode: TextureCode?): ImageBitmap? {
		if (textureCode == null) {
			return null
		}

		val entry = session.document.texturesByCode[textureCode] ?: return null
		val basePath = settings.value.texturePath
		val key = "${mutableTextureRevision.value}|$basePath|${entry.filePath}|${entry.width}|${entry.height}"

		if (textureBitmapCache.containsKey(key)) {
			return textureBitmapCache[key]
		}

		val resolvedPath = resolveTextureImagePath(entry.filePath, basePath, fileSystem)
		val bitmap = if (resolvedPath != null) loadTexturePreviewBitmap(resolvedPath) else null

		if (textureBitmapCache.size >= MAX_TEXTURE_BITMAP_CACHE_ENTRIES) {
			textureBitmapCache.clear()
		}

		textureBitmapCache[key] = bitmap

		return bitmap
	}

	/**
	 * Copies one texture code into the shell's face texture clipboard.
	 *
	 * @param TextureCode textureCode The texture code to remember for paste actions.
	 */
	fun copyTextureToClipboard(textureCode: TextureCode) {
		mutableTextureClipboard.value = textureCode
	}

	/**
	 * Increments the texture revision and asks the viewport to drop its uploaded textures.
	 */
	fun reloadTextures() {
		performTextureReload(showStatus = true)
	}

	/**
	 * Reloads every texture view and uploads, optionally publishing the reloaded status line.
	 *
	 * @param Boolean showStatus Whether to publish the reloaded status message.
	 */
	private fun performTextureReload(showStatus: Boolean) {
		textureBitmapCache.clear()
		mutableTextureRevision.value = mutableTextureRevision.value + 1
		viewportController?.reloadTextures()
		refreshTextureWatcher()

		if (showStatus) {
			setStatus(UiStrings.statusReloadedTextures)
		}
	}

	/**
	 * Checks the configured snow texture candidates and loads snowcover when one is valid.
	 *
	 * Java Project.loadSnowTexture checked block/snow/normal1.png under the working directory and then
	 * the configured texture base path.  The loaded texture gets the snowcover code and its voxel size.
	 */
	fun requestSnowTexture() {
		val basePath = settings.value.texturePath.ifBlank { "." }
		val candidates =
			linkedSetOf(
				"block/snow/normal1.png".toPath(),
				basePath.toPath() / "block" / "snow" / "normal1.png",
			)

		for (candidate in candidates) {
			if (!fileSystem.exists(candidate)) {
				continue
			}

			val bytes =
				try {
					fileSystem.read(candidate) { readByteArray() }
				} catch (exception: Exception) {
					null
				}

			if (bytes == null) {
				continue
			}

			val dimensions = readPngDimensions(bytes) ?: continue

			if (dimensions.width % 8 != 0 || dimensions.height % 8 != 0) {
				continue
			}

			val textureCode = TextureCode("snowcover")

			session.putTexture(
				TextureEntry(
					code = textureCode,
					filePath = candidate.toString(),
					projectType = "normal",
					width = dimensions.width,
					height = dimensions.height,
				),
			)
			val scale = settings.value.noTexScale.coerceAtLeast(0.01f).toDouble()

			session.setTextureSize(
				textureCode,
				Sized(dimensions.width / scale, dimensions.height / scale),
			)
			performTextureReload(showStatus = false)

			return
		}

		setStatus(UiStrings.statusSnowTextureRequested, true)
	}

	/**
	 * Builds the UV map layout from the current document and writes it as a PNG file.
	 *
	 * @param String path The destination PNG path.
	 * @return Boolean True when the file was written.
	 */
	fun exportUvMapToPath(path: String): Boolean =
		try {
			val document = session.document
			val layout =
				UvMapLayout(
					textureWidth = document.textureWidth,
					textureHeight = document.textureHeight,
					textureScale = settings.value.noTexScale.coerceAtLeast(0.01f),
					elements =
						document.rootElements.map { element ->
							toUvMapElement(element, identityMatrix())
						},
				)
			val bytes = encodeUvMapPng(layout)
			writeBytes(path, bytes)
			setStatus(UiStrings.statusUvMapExported(path))

			true
		} catch (exception: Exception) {
			setStatus(UiStrings.statusSaveFailed + " " + (exception.message ?: ""), true)

			false
		}

	/**
	 * Opens a save picker and exports the UV map.
	 */
	fun exportUvMap() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickSaveFile(UiStrings.filePickerOutputUvMap, "uvmap.png", listOf("png")) { path ->
			if (path != null) {
				val ensuredPath = if (path.endsWith(".png", ignoreCase = true)) path else "$path.png"
				exportUvMapToPath(ensuredPath)
			}
		}
	}

	/**
	 * Converts an element subtree into the neutral UV map layout tree.
	 *
	 * @param Element element The element subtree root.
	 * @param FloatArray parentTransform The accumulated parent transform matrix.
	 * @return UvMapElement The neutral node.
	 */
	private fun toUvMapElement(element: Element, parentTransform: FloatArray): UvMapElement {
		val transform = applyElementTransform(parentTransform, element)

		return UvMapElement(
			faces =
				BlockFacing.entries.map { side ->
					val face = element.face(side)
					val uvMapSide = UvMapSide.entries[side.index]
					val brightness = if (element.shade) faceBrightnessForTransform(transform, side) else 1f

					UvMapFace(
						side = uvMapSide,
						enabled = face.enabled,
						startU = face.textureU,
						startV = face.textureV,
						endU = face.textureUEnd,
						endV = face.textureVEnd,
						brightness = brightness,
					)
				},
			children =
				element.children.map { child ->
					toUvMapElement(child, transform)
				},
		)
	}

	/**
	 * Opens a save picker and writes a screenshot of the current viewport to disk.
	 */
	fun saveScreenshot() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickSaveFile(UiStrings.filePickerSaveScreenshot, "screenshot.png", listOf("png")) { path ->
			if (path != null) {
				val ensuredPath = if (path.endsWith(".png", ignoreCase = true)) path else "$path.png"
				saveScreenshotToPath(ensuredPath)
			}
		}
	}

	/**
	 * Captures the current viewport frame to one PNG path.
	 *
	 * @param String path The destination PNG path.
	 * @return Boolean True when the screenshot was written.
	 */
	fun saveScreenshotToPath(path: String): Boolean {
		val frame =
			viewportController?.grabFrame() ?: run {
				setStatus(UiStrings.statusOperationNotAvailable, true)

				return false
			}

		return try {
			val capture = ScreenshotCapture(fileSystem)
			capture.capture({ frame.toPixelFrame() }, path.toPath())
			settingsStore.setFilePath(path)
			setStatus(UiStrings.statusScreenshotSaved(path))

			true
		} catch (exception: Exception) {
			setStatus(UiStrings.statusSaveFailed + " " + (exception.message ?: ""), true)

			false
		}
	}

	/**
	 * Opens the Imgur client-id editor without triggering an immediate upload.
	 */
	fun chooseImgurClientId() {
		pendingScreenshotUpload = false
		showDialog(UiDialog.ImgurClientId)
	}

	/**
	 * Stores an Imgur client id and continues a pending upload when the dialog came from one.
	 *
	 * @param String text The client id text entered by the user.
	 */
	fun applyImgurClientId(text: String) {
		val trimmed = text.trim()
		val value = trimmed.ifEmpty { null }

		settingsStore.setImgurClientId(value)

		if (value == null) {
			pendingScreenshotUpload = false

			return
		}

		if (pendingScreenshotUpload) {
			pendingScreenshotUpload = false
			uploadScreenshot()
		}
	}

	/**
	 * Captures a temporary screenshot and uploads it through the configured uploader.
	 */
	fun uploadScreenshot() {
		if (settings.value.imgurClientId.isNullOrBlank()) {
			pendingScreenshotUpload = true
			showDialog(UiDialog.ImgurClientId)

			return
		}

		val frame =
			viewportController?.grabFrame() ?: run {
				setStatus(UiStrings.statusOperationNotAvailable, true)

				return
			}

		try {
			val capture = ScreenshotCapture(fileSystem)
			val file = capture.captureTemporary({ frame.toPixelFrame() }, screenshotsDirectory)
			val link = screenshotUploader.upload(file.toString())

			if (ShareLinks.isValidLink(link)) {
				val validLink = link!!

				clipboardWriter.writeText(validLink)
				setStatus(UiStrings.statusUploadSucceeded(validLink))
			} else {
				setStatus(UiStrings.statusUploadFailed, true)
			}
		} catch (exception: Exception) {
			setStatus(UiStrings.statusUploadFailed + " " + (exception.message ?: ""), true)
		}
	}

	/**
	 * Opens a save picker and exports the selected animation as a looping GIF.
	 */
	fun exportAnimationGif() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickSaveFile(UiStrings.filePickerSaveGif, "animation.gif", listOf("gif")) { path ->
			if (path != null) {
				val ensuredPath = if (path.endsWith(".gif", ignoreCase = true)) path else "$path.gif"
				exportAnimationCapture(ensuredPath, gif = true)
			}
		}
	}

	/**
	 * Opens a save picker and exports the selected animation as numbered PNG files.
	 */
	fun exportAnimationPng() {
		if (!filePicker.isAvailable) {
			setStatus(UiStrings.statusNoFilePicker, true)

			return
		}

		filePicker.pickSaveFile(UiStrings.filePickerSavePng, "animation.png", listOf("png")) { path ->
			if (path != null) {
				val ensuredPath = if (path.endsWith(".png", ignoreCase = true)) path else "$path.png"
				exportAnimationCapture(ensuredPath, gif = false)
			}
		}
	}

	/**
	 * Steps the selected animation through its frames, grabbing each viewport frame into the capture writer.
	 *
	 * @param String path The destination file path.
	 * @param Boolean gif True for a GIF, false for numbered PNG files.
	 * @return Boolean True when the capture completed.
	 */
	fun exportAnimationCapture(path: String, gif: Boolean): Boolean {
		val animationId =
			session.selection.selectedAnimationId ?: run {
				setStatus(UiStrings.statusOperationNotAvailable, true)

				return false
			}
		val animation =
			session.document.findAnimation(animationId) ?: run {
				setStatus(UiStrings.statusOperationNotAvailable, true)

				return false
			}
		val controller =
			viewportController ?: run {
				setStatus(UiStrings.statusOperationNotAvailable, true)

				return false
			}
		val frameCount = animation.quantityFrames.coerceAtLeast(1)
		val previousFrame = session.selection.currentFrame
		val preparer: (Int) -> Unit = { frameIndex ->
			session.setCurrentFrame(frameIndex)
		}

		return try {
			val capture: AnimationCapture =
				if (gif) {
					AnimatedGifCapture(path.toPath(), frameCount, preparer, fileSystem = fileSystem)
				} else {
					AnimationPngCapture(path.toPath(), frameCount, preparer, fileSystem = fileSystem)
				}

			while (!capture.isComplete()) {
				capture.prepareFrame()
				val frame = controller.grabFrame() ?: throw IllegalStateException("No viewport frame available")
				capture.captureFrame(FrameSource { frame.toPixelFrame() })
			}

			session.setCurrentFrame(previousFrame)
			setStatus(UiStrings.statusAnimationExported(path))

			true
		} catch (exception: Exception) {
			session.setCurrentFrame(previousFrame)
			setStatus(UiStrings.statusSaveFailed + " " + (exception.message ?: ""), true)

			false
		}
	}

	/**
	 * Reports that an action has no editing-layer operation yet.
	 */
	fun notifyOperationNotAvailable() {
		setStatus(UiStrings.statusOperationNotAvailable, true)
	}

	/**
	 * Asks the host window to exit, or reports that no exit handler is connected.
	 */
	fun requestExit() {
		val handler = exitHandler

		if (handler == null) {
			setStatus(UiStrings.statusOperationNotAvailable, true)
		} else {
			handler()
		}
	}

	/**
	 * Closes the shell window, confirming first when the document has unsaved edits.
	 *
	 * @param Function onExit The platform exit action invoked once closing is confirmed.
	 */
	fun requestClose(onExit: () -> Unit) {
		if (!session.document.needsSaving) {
			onExit()

			return
		}

		showDialog(UiDialog.ConfirmExit(onExit))
	}

	/**
	 * Reports a validated dialog error.
	 *
	 * @param String message The error message.
	 */
	fun reportDialogError(message: String) {
		setStatus(message, true)
	}

	/**
	 * Converts the floating texture scale setting to the integer divisor TextureReconcile expects.
	 *
	 * @return Int The positive pixel-to-voxel divisor.
	 */
	private fun textureScaleDivisor(): Int = settings.value.noTexScale.toInt().coerceAtLeast(1)

	/**
	 * Probes whether one resolved texture path exists on the document file system.
	 *
	 * @param String candidate The resolved texture path.
	 * @return Boolean True when the path exists.
	 */
	private fun textureFileExists(candidate: String): Boolean =
		try {
			fileSystem.exists(candidate.toPath())
		} catch (exception: Exception) {
			false
		}

	/**
	 * Lists the resolved texture file paths referenced by the main and backdrop documents.
	 *
	 * @return List<String> The unique resolved texture paths to watch.
	 */
	private fun collectWatchedTexturePaths(): List<String> {
		val basePath = settings.value.texturePath
		val documents = listOfNotNull(session.document, mutableBackdrop.value, mutableMountBackdrop.value)
		val paths = LinkedHashSet<String>()

		for (document in documents) {
			for (entry in document.texturesByCode.values) {
				val resolved = resolveTextureImagePath(entry.filePath, basePath, fileSystem)

				if (resolved != null) {
					paths.add(resolved)
				}
			}
		}

		return paths.toList()
	}

	/**
	 * Rebuilds the texture file watcher subscriptions from the current settings and documents.
	 */
	private fun refreshTextureWatcher() {
		if (!settings.value.autoreloadTexture) {
			activeTextureWatchSignature = ""
			textureWatcher.stop()

			return
		}

		val paths = collectWatchedTexturePaths()
		val signature = paths.joinToString("\n")

		if (signature == activeTextureWatchSignature) {
			return
		}

		activeTextureWatchSignature = signature
		textureWatcher.stop()

		if (paths.isEmpty()) {
			return
		}

		textureWatcher.start(paths) { _ -> scheduleTextureAutoReload() }
	}

	/**
	 * Schedules one debounced texture reload after a watched texture file modification.
	 *
	 * Java enqueued a pending texture with a three-frame delay so an editor's partial save could finish.
	 */
	private fun scheduleTextureAutoReload() {
		if (!settings.value.autoreloadTexture) {
			return
		}

		pendingAutoReloadJob?.cancel()
		pendingAutoReloadJob =
			watcherScope.launch {
				delay(textureAutoReloadDelayMillis)
				performTextureReload(showStatus = false)
			}
	}

	/**
	 * Writes bytes to a path, creating its parent directories when needed.
	 *
	 * @param String path The destination path.
	 * @param ByteArray bytes The bytes to write.
	 */
	private fun writeBytes(path: String, bytes: ByteArray) {
		val target: Path = path.toPath()
		val parent = target.parent

		if (parent != null) {
			fileSystem.createDirectories(parent)
		}

		fileSystem.write(target) { write(bytes) }
	}

	private companion object {
		/** The number of decoded texture bitmaps kept before the cache is cleared. */
		const val MAX_TEXTURE_BITMAP_CACHE_ENTRIES: Int = 64
	}
}