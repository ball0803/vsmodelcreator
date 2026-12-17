package at.vintagestory.modelcreator.settings

import at.vintagestory.modelcreator.storage.AppStorage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import okio.Path

/**
 * The app's settings as a merged JSON tree of bundled defaults overlaid with user overrides, addressed
 * by dotted keys (`getString("interface.theme")`).  No caller passes a default value: the bundled
 * `defaultSettings.json` is the single baseline, so reads are default-by-construction.  Writes go to
 * the user layer only, re-merge over the defaults, persist through [AppStorage], and emit the changed
 * key on [changes].
 *
 * Build it with [load].  The tree is held as a dynamic [JsonObject] rather than typed serializable
 * classes because settings are open-ended and merged; the typed [Settings] snapshot layers on top in
 * [SettingsStore].
 *
 * @property Boolean foundUserFile Whether a user settings file was on disk when these settings loaded:
 *   false on a first launch.  A fact about the load, so it stays false for this instance's whole life,
 *   even after the first write creates the file.  A file that exists but does not parse still counts
 *   as found.
 */
class SettingsDocument private constructor(
	private val storage: AppStorage,
	private val userFile: Path,
	private val defaults: JsonObject,
	private var user: JsonObject,
	val foundUserFile: Boolean,
	private val json: Json,
) {
	private var merged: JsonObject = deepMerge(defaults, user)
	private val mutableChanges = MutableSharedFlow<String>(extraBufferCapacity = 64)

	/** Emits a setting's dotted key whenever it is written, so consumers re-read just what changed. */
	val changes: SharedFlow<String> = mutableChanges.asSharedFlow()

	/**
	 * Resolves a dotted [key] to its merged value.
	 *
	 * @param String key Dotted key, for example `"interface.theme"`.
	 * @return JsonElement? The value (user override, else default), or null if absent.
	 */
	fun get(key: String): JsonElement? {
		var current: JsonElement = merged

		for (segment in key.split('.')) {
			current = (current as? JsonObject)?.get(segment) ?: return null
		}

		return current
	}

	/**
	 * Reads a string setting.
	 *
	 * @param String key The dotted key.
	 * @return String? The key's string value, or null if absent or not a string.
	 */
	fun getString(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { value -> value.isString }?.content

	/**
	 * Reads a boolean setting.
	 *
	 * @param String key The dotted key.
	 * @return Boolean? The key's boolean value, or null if absent or not a boolean.
	 */
	fun getBoolean(key: String): Boolean? = (get(key) as? JsonPrimitive)?.booleanOrNull

	/**
	 * Reads an integer setting.
	 *
	 * @param String key The dotted key.
	 * @return Int? The key's integer value, or null if absent or not an integer.
	 */
	fun getInt(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull

	/**
	 * Reads a number setting.
	 *
	 * @param String key The dotted key.
	 * @return Double? The key's number value, or null if absent or not a number.
	 */
	fun getDouble(key: String): Double? = (get(key) as? JsonPrimitive)?.doubleOrNull

	/**
	 * Sets a string value at [key].
	 *
	 * @param String key The dotted key.
	 * @param String value The string to store.
	 */
	fun setString(key: String, value: String) = set(key, JsonPrimitive(value))

	/**
	 * Sets a boolean value at [key].
	 *
	 * @param String key The dotted key.
	 * @param Boolean value The boolean to store.
	 */
	fun setBoolean(key: String, value: Boolean) = set(key, JsonPrimitive(value))

	/**
	 * Sets an integer value at [key].
	 *
	 * @param String key The dotted key.
	 * @param Int value The integer to store.
	 */
	fun setInt(key: String, value: Int) = set(key, JsonPrimitive(value))

	/**
	 * Sets a number value at [key].
	 *
	 * @param String key The dotted key.
	 * @param Double value The number to store.
	 */
	fun setDouble(key: String, value: Double) = set(key, JsonPrimitive(value))

	/**
	 * Writes [value] into the user layer at dotted [key] (creating intermediate objects), re-merges over
	 * the defaults, persists the user layer atomically, and emits [key] on [changes].
	 *
	 * @param String key The dotted key.
	 * @param JsonElement value The value to store.
	 */
	fun set(key: String, value: JsonElement) {
		user = putAtPath(user, key.split('.'), value)
		merged = deepMerge(defaults, user)
		storage.writeText(userFile, json.encodeToString(JsonObject.serializer(), user))
		mutableChanges.tryEmit(key)
	}

	/**
	 * The merged defaults and user overrides as one object.
	 *
	 * @return JsonObject The current merged tree.
	 */
	internal fun mergedObject(): JsonObject = merged

	/**
	 * Replaces the whole user layer with [values], re-merges over the defaults, and persists it.
	 * Used by the typed [SettingsStore] adapter so one update writes the file once.
	 *
	 * @param JsonObject values The complete user layer to install.
	 */
	internal fun replaceUserLayer(values: JsonObject) {
		user = values
		merged = deepMerge(defaults, user)
		storage.writeText(userFile, json.encodeToString(JsonObject.serializer(), user))
	}

	companion object {
		private val DEFAULT_JSON =
			Json {
				ignoreUnknownKeys = true
				prettyPrint = true
			}

		/**
		 * Loads settings: parses bundled [defaultSettingsJson] as the baseline and overlays the user
		 * file ([fileName] under [storage]'s config directory) if present and valid.  A missing or
		 * corrupt user file falls back to defaults-only and never throws.
		 *
		 * @param AppStorage storage Where the user file lives and IO.
		 * @param String defaultSettingsJson The bundled `defaultSettings.json` contents.
		 * @param String fileName The user settings file name under the config directory.
		 * @param Json json The JSON codec, defaulting to an ignoring, pretty-printing one.
		 * @return SettingsDocument The loaded settings.
		 */
		fun load(
			storage: AppStorage,
			defaultSettingsJson: String,
			fileName: String = "settings.json",
			json: Json = DEFAULT_JSON,
		): SettingsDocument = loadAt(storage, defaultSettingsJson, storage.configDirectory / fileName, json)

		/**
		 * Loads settings from an explicit user file path, used by [SettingsStore] when it owns a
		 * [okio.FileSystem] and path directly rather than an [AppStorage].
		 *
		 * @param AppStorage storage Where IO goes.
		 * @param String defaultSettingsJson The bundled defaults JSON.
		 * @param Path userFile The user settings file path.
		 * @param Json json The JSON codec.
		 * @return SettingsDocument The loaded settings.
		 */
		internal fun loadAt(
			storage: AppStorage,
			defaultSettingsJson: String,
			userFile: Path,
			json: Json = DEFAULT_JSON,
		): SettingsDocument {
			val defaults = parseObjectOrEmpty(json, defaultSettingsJson)
			val userText = runCatching { storage.readText(userFile) }.getOrNull()
			val user = userText?.let { text -> parseObjectOrEmpty(json, text) } ?: JsonObject(emptyMap())
			val foundUserFile = userText != null || runCatching { storage.exists(userFile) }.getOrDefault(false)

			return SettingsDocument(storage, userFile, defaults, user, foundUserFile, json)
		}

		/**
		 * Parses [text] to a [JsonObject], or an empty object when it is absent, blank, not an object,
		 * or invalid.
		 *
		 * @param Json json The JSON codec.
		 * @param String text The JSON text.
		 * @return JsonObject The parsed object, or an empty one.
		 */
		private fun parseObjectOrEmpty(json: Json, text: String): JsonObject =
			runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: JsonObject(emptyMap())

		/**
		 * Deep-merges [overlay] onto [base]: nested objects merge recursively; any other value is
		 * replaced.
		 *
		 * @param JsonObject base The object underneath.
		 * @param JsonObject overlay The object whose values win.
		 * @return JsonObject The merged object.
		 */
		private fun deepMerge(base: JsonObject, overlay: JsonObject): JsonObject {
			val result = base.toMutableMap()

			for ((key, overlayValue) in overlay) {
				val baseValue = result[key]
				result[key] =
					if (baseValue is JsonObject && overlayValue is JsonObject) {
						deepMerge(baseValue, overlayValue)
					} else {
						overlayValue
					}
			}

			return JsonObject(result)
		}

		/**
		 * Returns a copy of [root] with [value] set at the dotted [path], creating intermediate
		 * objects.
		 *
		 * @param JsonObject root The object to copy.
		 * @param List<String> path The key path, one segment per level.
		 * @param JsonElement value The value to set.
		 * @return JsonObject The copy with the value set.
		 */
		private fun putAtPath(root: JsonObject, path: List<String>, value: JsonElement): JsonObject {
			if (path.isEmpty()) {
				return root
			}

			val head = path.first()
			val child =
				if (path.size == 1) {
					value
				} else {
					putAtPath(root[head] as? JsonObject ?: JsonObject(emptyMap()), path.drop(1), value)
				}

			return JsonObject(root.toMutableMap().apply { put(head, child) })
		}
	}
}