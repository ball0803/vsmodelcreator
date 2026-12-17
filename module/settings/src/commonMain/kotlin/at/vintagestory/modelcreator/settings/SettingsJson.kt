package at.vintagestory.modelcreator.settings

import kotlinx.serialization.json.Json

/**
 * The JSON codec for [Settings].
 *
 * Unknown keys are ignored so a file written by a newer build still loads, and defaults are
 * encoded so every preference key is present for hand editing.
 */
object SettingsJson {
	/** The shared JSON format used by the settings store. */
	val format: Json =
		Json {
			ignoreUnknownKeys = true
			encodeDefaults = true
			prettyPrint = true
		}

	/**
	 * Serializes settings to JSON text.
	 *
	 * @param Settings settings The settings to serialize.
	 * @return String The JSON text.
	 */
	fun encode(settings: Settings): String = format.encodeToString(Settings.serializer(), settings)

	/**
	 * Deserializes settings from JSON text, filling absent keys with their defaults.
	 *
	 * @param String content The JSON text.
	 * @return Settings The decoded settings.
	 */
	fun decode(content: String): Settings = format.decodeFromString(Settings.serializer(), content)
}