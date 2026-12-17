package at.vintagestory.modelcreator.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.settings.SettingsStore

/**
 * A write-through, reactive binding to one string setting: reading the returned state yields the
 * current typed value, and assigning to it persists immediately through [SettingsStore] with no
 * commit step.
 *
 * @param String key The flat settings key, for example "texturePath".
 * @param String default The value used when the key is absent.
 * @return MutableState<String> A state whose getter reads the current value and whose setter
 *   persists to the settings store.
 */
@Composable
fun rememberStringSetting(key: String, default: String): MutableState<String> {
	val settingsStore = LocalSettings.current
	val backing = remember(settingsStore, key) { mutableStateOf(readStringSetting(settingsStore.settings.value, key) ?: default) }
	LaunchedEffect(settingsStore, key) {
		settingsStore.settings.collect { snapshot ->
			val currentValue = readStringSetting(snapshot, key) ?: default

			if (backing.value != currentValue) {
				backing.value = currentValue
			}
		}
	}

	return remember(settingsStore, key, backing) { WriteThroughStringSettingState(settingsStore, key, backing) }
}

/**
 * A write-through, reactive binding to one integer setting.
 *
 * @param String key The flat settings key, for example "elementTreeHeight".
 * @param Int default The value used when the key is absent.
 * @return MutableState<Int> A state whose getter reads the current value and whose setter persists
 *   to the settings store.
 */
@Composable
fun rememberIntSetting(key: String, default: Int): MutableState<Int> {
	val settingsStore = LocalSettings.current
	val backing = remember(settingsStore, key) { mutableStateOf(readIntSetting(settingsStore.settings.value, key) ?: default) }
	LaunchedEffect(settingsStore, key) {
		settingsStore.settings.collect { snapshot ->
			val currentValue = readIntSetting(snapshot, key) ?: default

			if (backing.value != currentValue) {
				backing.value = currentValue
			}
		}
	}

	return remember(settingsStore, key, backing) { WriteThroughIntSettingState(settingsStore, key, backing) }
}

/**
 * A write-through, reactive binding to one number-valued setting.
 *
 * @param String key The flat settings key, for example "noTexScale".
 * @param Double default The value used when the key is absent.
 * @return MutableState<Double> A state whose getter reads the current value and whose setter
 *   persists to the settings store.
 */
@Composable
fun rememberDoubleSetting(key: String, default: Double): MutableState<Double> {
	val settingsStore = LocalSettings.current
	val backing = remember(settingsStore, key) { mutableStateOf(readDoubleSetting(settingsStore.settings.value, key) ?: default) }
	LaunchedEffect(settingsStore, key) {
		settingsStore.settings.collect { snapshot ->
			val currentValue = readDoubleSetting(snapshot, key) ?: default

			if (backing.value != currentValue) {
				backing.value = currentValue
			}
		}
	}

	return remember(settingsStore, key, backing) { WriteThroughDoubleSettingState(settingsStore, key, backing) }
}

/**
 * A write-through, reactive binding to one boolean setting.
 *
 * @param String key The flat settings key, for example "showGrid".
 * @param Boolean default The value used when the key is absent.
 * @return MutableState<Boolean> A state whose getter reads the current value and whose setter
 *   persists to the settings store.
 */
@Composable
fun rememberBooleanSetting(key: String, default: Boolean): MutableState<Boolean> {
	val settingsStore = LocalSettings.current
	val backing = remember(settingsStore, key) { mutableStateOf(readBooleanSetting(settingsStore.settings.value, key) ?: default) }
	LaunchedEffect(settingsStore, key) {
		settingsStore.settings.collect { snapshot ->
			val currentValue = readBooleanSetting(snapshot, key) ?: default

			if (backing.value != currentValue) {
				backing.value = currentValue
			}
		}
	}

	return remember(settingsStore, key, backing) { WriteThroughBooleanSettingState(settingsStore, key, backing) }
}

/**
 * A write-through, reactive binding to the theme mode ("dark" or "light") backed by the typed
 * `darkMode` preference.
 *
 * @param String default The mode used before a stored value is observed; "light" matches the Java
 *   default.
 * @return MutableState<String> A state whose value is "dark" or "light" and whose setter persists
 *   through [SettingsStore.setDarkMode].
 */
@Composable
fun rememberThemeMode(default: String = "light"): MutableState<String> {
	val settingsStore = LocalSettings.current
	val backing =
		remember(settingsStore) {
			mutableStateOf(
				if (settingsStore.settings.value.darkMode) {
					"dark"
				} else {
					default
				},
			)
		}
	LaunchedEffect(settingsStore) {
		settingsStore.settings.collect { snapshot ->
			val currentMode =
				if (snapshot.darkMode) {
					"dark"
				} else {
					"light"
				}

			if (backing.value != currentMode) {
				backing.value = currentMode
			}
		}
	}

	return remember(settingsStore, backing) { WriteThroughThemeModeState(settingsStore, backing) }
}

/**
 * Reads a string setting from the typed snapshot by its flat key.
 *
 * @param Settings settings The typed settings snapshot.
 * @param String key The flat settings key.
 * @return String? The string value, or null when the key is not a string setting.
 */
internal fun readStringSetting(settings: Settings, key: String): String? =
	when (key) {
		"texturePath" -> settings.texturePath
		"shapePath" -> settings.shapePath
		"filePath" -> settings.filePath
		"colorPath" -> settings.colorPath
		"imgurClientId" -> settings.imgurClientId
		else -> null
	}

/**
 * Writes a string setting through the typed store.
 *
 * @param SettingsStore settingsStore The store to update.
 * @param String key The flat settings key.
 * @param String value The string value to store.
 */
internal fun writeStringSetting(settingsStore: SettingsStore, key: String, value: String) {
	when (key) {
		"texturePath" -> settingsStore.setTexturePath(value)
		"shapePath" -> settingsStore.setShapePath(value)
		"filePath" -> settingsStore.setFilePath(value)
		"colorPath" -> settingsStore.setColorPath(value)
		"imgurClientId" -> settingsStore.setImgurClientId(value)
		else -> error("Unknown string settings key: $key")
	}
}

/**
 * Reads a boolean setting from the typed snapshot by its flat key.
 *
 * @param Settings settings The typed settings snapshot.
 * @param String key The flat settings key.
 * @return Boolean? The boolean value, or null when the key is not a boolean setting.
 */
internal fun readBooleanSetting(settings: Settings, key: String): Boolean? =
	when (key) {
		"showGrid" -> settings.showGrid
		"uvRotateRename" -> settings.uvRotateRename
		"roundUVMode" -> settings.roundUVMode
		"saveDisabledFaces" -> settings.saveDisabledFaces
		"uvShowNames" -> settings.uvShowNames
		"darkMode" -> settings.darkMode
		"autoreloadTexture" -> settings.autoreloadTexture
		"repositionWhenReparented" -> settings.repositionWhenReparented
		"showShade" -> settings.showShade
		"unlockAngles" -> settings.unlockAngles
		else -> null
	}

/**
 * Writes a boolean setting through the typed store.
 *
 * @param SettingsStore settingsStore The store to update.
 * @param String key The flat settings key.
 * @param Boolean value The boolean value to store.
 */
internal fun writeBooleanSetting(settingsStore: SettingsStore, key: String, value: Boolean) {
	when (key) {
		"showGrid" -> settingsStore.setShowGrid(value)
		"uvRotateRename" -> settingsStore.setUvRotateRename(value)
		"roundUVMode" -> settingsStore.setRoundUVMode(value)
		"saveDisabledFaces" -> settingsStore.setSaveDisabledFaces(value)
		"uvShowNames" -> settingsStore.setUvShowNames(value)
		"darkMode" -> settingsStore.setDarkMode(value)
		"autoreloadTexture" -> settingsStore.setAutoreloadTexture(value)
		"repositionWhenReparented" -> settingsStore.setRepositionWhenReparented(value)
		"showShade" -> settingsStore.setShowShade(value)
		"unlockAngles" -> settingsStore.setUnlockAngles(value)
		else -> error("Unknown boolean settings key: $key")
	}
}

/**
 * Reads an integer setting from the typed snapshot by its flat key.
 *
 * @param Settings settings The typed settings snapshot.
 * @param String key The flat settings key.
 * @return Int? The integer value, or null when the key is not an integer setting.
 */
internal fun readIntSetting(settings: Settings, key: String): Int? =
	when (key) {
		"elementTreeHeight" -> settings.elementTreeHeight
		"rightBarWidth" -> settings.rightBarWidth
		else -> null
	}

/**
 * Writes an integer setting through the typed store.
 *
 * @param SettingsStore settingsStore The store to update.
 * @param String key The flat settings key.
 * @param Int value The integer value to store.
 */
internal fun writeIntSetting(settingsStore: SettingsStore, key: String, value: Int) {
	when (key) {
		"elementTreeHeight" -> settingsStore.setElementTreeHeight(value)
		"rightBarWidth" -> settingsStore.setRightBarWidth(value)
		else -> error("Unknown integer settings key: $key")
	}
}

/**
 * Reads a number-valued setting from the typed snapshot by its flat key.
 *
 * @param Settings settings The typed settings snapshot.
 * @param String key The flat settings key.
 * @return Double? The numeric value, or null when the key is not a number setting.
 */
internal fun readDoubleSetting(settings: Settings, key: String): Double? =
	when (key) {
		"noTexScale" -> settings.noTexScale.toDouble()
		"texScale" -> settings.texScale.toDouble()
		else -> null
	}

/**
 * Writes a number-valued setting through the typed store.
 *
 * @param SettingsStore settingsStore The store to update.
 * @param String key The flat settings key.
 * @param Double value The numeric value to store.
 */
internal fun writeDoubleSetting(settingsStore: SettingsStore, key: String, value: Double) {
	when (key) {
		"noTexScale" -> settingsStore.setNoTexScale(value.toFloat())
		"texScale" -> settingsStore.setTexScale(value.toFloat())
		else -> error("Unknown number settings key: $key")
	}
}

/**
 * The [MutableState] returned by [rememberStringSetting]: reads delegate to [backing] and a write
 * persists through [SettingsStore].
 *
 * @property SettingsStore settingsStore The store the write persists into.
 * @property String key The flat key being bound.
 * @property MutableState backing The local state mirroring the typed value.
 */
private class WriteThroughStringSettingState(
	private val settingsStore: SettingsStore,
	private val key: String,
	private val backing: MutableState<String>,
) : MutableState<String> {
	override var value: String
		get() = backing.value
		set(newValue) {
			backing.value = newValue
			writeStringSetting(settingsStore, key, newValue)
		}

	override fun component1(): String = value

	override fun component2(): (String) -> Unit = { newValue -> value = newValue }
}

/**
 * The [MutableState] returned by [rememberIntSetting].
 *
 * @property SettingsStore settingsStore The store the write persists into.
 * @property String key The flat key being bound.
 * @property MutableState backing The local state mirroring the typed value.
 */
private class WriteThroughIntSettingState(
	private val settingsStore: SettingsStore,
	private val key: String,
	private val backing: MutableState<Int>,
) : MutableState<Int> {
	override var value: Int
		get() = backing.value
		set(newValue) {
			backing.value = newValue
			writeIntSetting(settingsStore, key, newValue)
		}

	override fun component1(): Int = value

	override fun component2(): (Int) -> Unit = { newValue -> value = newValue }
}

/**
 * The [MutableState] returned by [rememberDoubleSetting].
 *
 * @property SettingsStore settingsStore The store the write persists into.
 * @property String key The flat key being bound.
 * @property MutableState backing The local state mirroring the typed value.
 */
private class WriteThroughDoubleSettingState(
	private val settingsStore: SettingsStore,
	private val key: String,
	private val backing: MutableState<Double>,
) : MutableState<Double> {
	override var value: Double
		get() = backing.value
		set(newValue) {
			backing.value = newValue
			writeDoubleSetting(settingsStore, key, newValue)
		}

	override fun component1(): Double = value

	override fun component2(): (Double) -> Unit = { newValue -> value = newValue }
}

/**
 * The [MutableState] returned by [rememberBooleanSetting].
 *
 * @property SettingsStore settingsStore The store the write persists into.
 * @property String key The flat key being bound.
 * @property MutableState backing The local state mirroring the typed value.
 */
private class WriteThroughBooleanSettingState(
	private val settingsStore: SettingsStore,
	private val key: String,
	private val backing: MutableState<Boolean>,
) : MutableState<Boolean> {
	override var value: Boolean
		get() = backing.value
		set(newValue) {
			backing.value = newValue
			writeBooleanSetting(settingsStore, key, newValue)
		}

	override fun component1(): Boolean = value

	override fun component2(): (Boolean) -> Unit = { newValue -> value = newValue }
}

/**
 * The [MutableState] returned by [rememberThemeMode].
 *
 * @property SettingsStore settingsStore The store the write persists into.
 * @property MutableState backing The local state mirroring the theme mode string.
 */
private class WriteThroughThemeModeState(
	private val settingsStore: SettingsStore,
	private val backing: MutableState<String>,
) : MutableState<String> {
	override var value: String
		get() = backing.value
		set(newValue) {
			backing.value = newValue
			settingsStore.setDarkMode(newValue == "dark")
		}

	override fun component1(): String = value

	override fun component2(): (String) -> Unit = { newValue -> value = newValue }
}