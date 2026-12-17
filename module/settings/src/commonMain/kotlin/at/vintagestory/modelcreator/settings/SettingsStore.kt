package at.vintagestory.modelcreator.settings

import at.vintagestory.modelcreator.storage.AppStorage
import at.vintagestory.modelcreator.storage.OkioAppStorage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * Holds the current typed settings snapshot and persists every change to a JSON file.
 *
 * This is the compatibility adapter over [SettingsDocument], the merged-JSON engine: writes go to the
 * user layer only through an atomic sibling temporary and move, and an equal-value update is a no-op
 * that skips the write.  The Java implementation used `java.util.prefs.Preferences` and wrote each
 * `put` immediately, so a crash could not lose the path the user had just chosen; this store keeps the
 * same write-through behaviour by writing the file before publishing the new state.
 *
 * @param FileSystem fileSystem The file system that holds the settings file.
 * @param Path settingsPath The path of the JSON settings file.
 * @param Json json The JSON codec, defaulting to [SettingsJson.format].
 */
class SettingsStore private constructor(
	private val storage: AppStorage,
	private val userFile: Path,
	private val defaultsJson: String,
	private val json: Json,
) {
	constructor(fileSystem: FileSystem, settingsPath: Path, json: Json = SettingsJson.format) : this(
		storage =
			OkioAppStorage(
				fileSystem = fileSystem,
				configDirectory = settingsPath.parent ?: ".".toPath(),
				dataDirectory = settingsPath.parent ?: ".".toPath(),
			),
		userFile = settingsPath,
		defaultsJson = SettingsJson.encode(Settings()),
		json = json,
	)

	private var document: SettingsDocument? = null
	private var loadedFoundUserFile = false
	private val mutableSettings = MutableStateFlow(Settings())
	private val mutableChanges = MutableSharedFlow<SettingsChange>(extraBufferCapacity = 16)
	private val mutableKeyChanges = MutableSharedFlow<String>(extraBufferCapacity = 64)

	/** The current settings; starts at the Java defaults until [load] runs. */
	val settings: StateFlow<Settings> = mutableSettings.asStateFlow()

	/** A hot stream of each persisted update, for observers that react to changes. */
	val changes: SharedFlow<SettingsChange> = mutableChanges.asSharedFlow()

	/** Emits each changed preference key after a persisted update, for per-key observers. */
	val keyChanges: SharedFlow<String> = mutableKeyChanges.asSharedFlow()

	/**
	 * Whether a user settings file was on disk when the store last loaded: false on a first launch.
	 * A fact about the load, so it stays fixed for this store instance until another [load] runs.
	 */
	val foundUserFile: Boolean
		get() = loadedFoundUserFile

	/**
	 * Loads the settings file into the current state through the merged-JSON engine.
	 *
	 * An absent, empty, or unreadable-as-JSON file yields the Java defaults.
	 *
	 * @return Settings The loaded settings.
	 */
	fun load(): Settings {
		val loadedDocument = SettingsDocument.loadAt(storage, defaultsJson, userFile, json)
		document = loadedDocument
		loadedFoundUserFile = loadedDocument.foundUserFile
		val loadedSettings = decodeSettings(loadedDocument.mergedObject())
		mutableSettings.value = loadedSettings

		return loadedSettings
	}

	/**
	 * Persists the current settings to the settings file.
	 */
	fun save() {
		val currentDocument = ensureDocument()

		currentDocument.replaceUserLayer(encodeSettingsObject(mutableSettings.value))
	}

	/**
	 * Replaces the current settings as one update and persists the result.
	 *
	 * @param Settings settings The complete settings to install.
	 * @return Settings The installed settings.
	 */
	fun replace(settings: Settings): Settings = update { settings }

	/**
	 * Applies a transform to the current settings, persists the result, and publishes the change.
	 *
	 * @param Function transform Computes the new settings from the current ones.
	 * @return Settings The resulting settings.
	 * @note A transform that returns the current settings is a no-op and skips the file write.
	 */
	fun update(transform: (Settings) -> Settings): Settings {
		val previousSettings = mutableSettings.value
		val updatedSettings = transform(previousSettings)

		if (updatedSettings == previousSettings) {
			return previousSettings
		}

		val currentDocument = ensureDocument()
		currentDocument.replaceUserLayer(encodeSettingsObject(updatedSettings))
		mutableSettings.value = updatedSettings
		val changedKeys = changedKeysBetween(previousSettings, updatedSettings)
		mutableChanges.tryEmit(
			SettingsChange(
				previous = previousSettings,
				current = updatedSettings,
				changedKeys = changedKeys,
			),
		)

		for (changedKey in changedKeys) {
			mutableKeyChanges.tryEmit(changedKey)
		}

		return updatedSettings
	}

	/**
	 * Sets the viewport grid preference.
	 *
	 * @param Boolean value Whether to show the grid.
	 * @return Settings The resulting settings.
	 */
	fun setShowGrid(value: Boolean): Settings = update { settings -> settings.copy(showGrid = value) }

	/**
	 * Sets the UV rotate-rename preference stored under `uvRotateRename`.
	 *
	 * @param Boolean value Whether the alternate UV rename mode is active.
	 * @return Settings The resulting settings.
	 */
	fun setUvRotateRename(value: Boolean): Settings = update { settings -> settings.copy(uvRotateRename = value) }

	/**
	 * Sets the rounded UV mode preference.
	 *
	 * @param Boolean value Whether UV extents round instead of floor.
	 * @return Settings The resulting settings.
	 */
	fun setRoundUVMode(value: Boolean): Settings = update { settings -> settings.copy(roundUVMode = value) }

	/**
	 * Sets the save disabled faces preference.
	 *
	 * @param Boolean value Whether disabled faces are written into documents.
	 * @return Settings The resulting settings.
	 */
	fun setSaveDisabledFaces(value: Boolean): Settings = update { settings -> settings.copy(saveDisabledFaces = value) }

	/**
	 * Sets the UV name display preference.
	 *
	 * @param Boolean value Whether names show in the UV sidebar.
	 * @return Settings The resulting settings.
	 */
	fun setUvShowNames(value: Boolean): Settings = update { settings -> settings.copy(uvShowNames = value) }

	/**
	 * Sets the dark palette preference.
	 *
	 * @param Boolean value Whether the dark palette is selected.
	 * @return Settings The resulting settings.
	 */
	fun setDarkMode(value: Boolean): Settings = update { settings -> settings.copy(darkMode = value) }

	/**
	 * Sets the fallback texture scale.
	 *
	 * @param Float value The scale used when a texture has no entry.
	 * @return Settings The resulting settings.
	 */
	fun setNoTexScale(value: Float): Settings = update { settings -> settings.copy(noTexScale = value) }

	/**
	 * Sets the texture auto-reload preference.
	 *
	 * @param Boolean value Whether textures reload when their files change.
	 * @return Settings The resulting settings.
	 */
	fun setAutoreloadTexture(value: Boolean): Settings = update { settings -> settings.copy(autoreloadTexture = value) }

	/**
	 * Sets the reparenting position preference.
	 *
	 * @param Boolean value Whether an element moves when it is re-parented.
	 * @return Settings The resulting settings.
	 */
	fun setRepositionWhenReparented(value: Boolean): Settings = update { settings -> settings.copy(repositionWhenReparented = value) }

	/**
	 * Sets the element tree panel height.
	 *
	 * @param Int value The panel height in pixels.
	 * @return Settings The resulting settings.
	 */
	fun setElementTreeHeight(value: Int): Settings = update { settings -> settings.copy(elementTreeHeight = value) }

	/**
	 * Sets the texture base directory persisted by the `-t` flag and the File menu.
	 *
	 * @param String value The texture base directory.
	 * @return Settings The resulting settings.
	 */
	fun setTexturePath(value: String): Settings = update { settings -> settings.copy(texturePath = value) }

	/**
	 * Sets the shape base directory persisted by the `-s` flag and the File menu.
	 *
	 * @param String value The shape base directory.
	 * @return Settings The resulting settings.
	 */
	fun setShapePath(value: String): Settings = update { settings -> settings.copy(shapePath = value) }

	/**
	 * Sets the last document location remembered by the file dialogs.
	 *
	 * @param String value The document path or directory.
	 * @return Settings The resulting settings.
	 */
	fun setFilePath(value: String): Settings = update { settings -> settings.copy(filePath = value) }

	/**
	 * Sets the element color configuration path, or clears it with null.
	 *
	 * @param String? value The color configuration path, or null to clear it.
	 * @return Settings The resulting settings.
	 */
	fun setColorPath(value: String?): Settings = update { settings -> settings.copy(colorPath = value) }

	/**
	 * Sets the shading preference.
	 *
	 * @param Boolean value Whether shading is shown.
	 * @return Settings The resulting settings.
	 */
	fun setShowShade(value: Boolean): Settings = update { settings -> settings.copy(showShade = value) }

	/**
	 * Sets the angle unlock preference.
	 *
	 * @param Boolean value Whether element angles are unlocked.
	 * @return Settings The resulting settings.
	 */
	fun setUnlockAngles(value: Boolean): Settings = update { settings -> settings.copy(unlockAngles = value) }

	/**
	 * Sets the scale preference written by the texture size dialog.
	 *
	 * @param Float value The texture scale.
	 * @return Settings The resulting settings.
	 */
	fun setTexScale(value: Float): Settings = update { settings -> settings.copy(texScale = value) }

	/**
	 * Sets the right sidebar width.
	 *
	 * @param Int value The sidebar width in pixels.
	 * @return Settings The resulting settings.
	 */
	fun setRightBarWidth(value: Int): Settings = update { settings -> settings.copy(rightBarWidth = value) }

	/**
	 * Sets the Imgur client id used for screenshot uploads, or clears it with null.
	 *
	 * The Java build hard-coded this credential in Uploader.java; the setting replaces it so the
	 * repository ships no secret, and null keeps screenshot uploads disabled.
	 *
	 * @param String? value The Imgur client id, or null to disable uploads.
	 * @return Settings The resulting settings.
	 */
	fun setImgurClientId(value: String?): Settings = update { settings -> settings.copy(imgurClientId = value) }

	/**
	 * Sets the persisted workspace layout JSON, or clears it with null.
	 *
	 * @param String? value The encoded workspace layout, or null to clear it.
	 * @return Settings The resulting settings.
	 */
	fun setWorkspaceLayout(value: String?): Settings = update { settings -> settings.copy(workspaceLayout = value) }

	/**
	 * Returns the loaded document, loading it from disk on first use when no explicit [load] ran.
	 *
	 * @return SettingsDocument The document backing this store.
	 */
	private fun ensureDocument(): SettingsDocument =
		document ?: SettingsDocument.loadAt(storage, defaultsJson, userFile, json).also { loadedDocument ->
			document = loadedDocument
			loadedFoundUserFile = loadedDocument.foundUserFile
		}

	/**
	 * Decodes the merged JSON tree into the typed snapshot, falling back to defaults when it does not
	 * conform to the typed shape.
	 *
	 * @param JsonObject merged The merged JSON object.
	 * @return Settings The decoded settings snapshot.
	 */
	private fun decodeSettings(merged: JsonObject): Settings =
		runCatching {
			val content = json.encodeToString(JsonObject.serializer(), merged)

			json.decodeFromString(Settings.serializer(), content)
		}.getOrElse { Settings() }

	/**
	 * Encodes a typed settings snapshot as the flat JSON object written to the user layer.
	 *
	 * @param Settings settings The snapshot to encode.
	 * @return JsonObject The flat settings object.
	 */
	private fun encodeSettingsObject(settings: Settings): JsonObject =
		SettingsJson.format.encodeToJsonElement(Settings.serializer(), settings).jsonObject

	/**
	 * Lists the serialized keys whose values differ between two settings snapshots.
	 *
	 * @param Settings previous The settings before the update.
	 * @param Settings current The settings after the update.
	 * @return Set<String> The changed JSON keys.
	 */
	private fun changedKeysBetween(previous: Settings, current: Settings): Set<String> {
		val previousFields = encodeSettingsObject(previous)
		val currentFields = encodeSettingsObject(current)
		val allKeys = previousFields.keys + currentFields.keys

		return allKeys.filterTo(linkedSetOf()) { key -> previousFields[key] != currentFields[key] }
	}

	companion object {
		/**
		 * Opens a store over the platform [AppStorage], using the bundled default settings JSON and
		 * the configured file name under the config directory.  The caller calls [load] when ready.
		 *
		 * @param AppStorage storage Where the user settings file lives and IO.
		 * @param String defaultSettingsJson The bundled `defaultSettings.json` contents.
		 * @param String fileName The user settings file name under the config directory.
		 * @param Json json The JSON codec.
		 * @return SettingsStore The unloaded settings store.
		 */
		fun open(
			storage: AppStorage,
			defaultSettingsJson: String = SettingsJson.encode(Settings()),
			fileName: String = "settings.json",
			json: Json = SettingsJson.format,
		): SettingsStore = SettingsStore(storage, storage.configDirectory / fileName, defaultSettingsJson, json)
	}
}