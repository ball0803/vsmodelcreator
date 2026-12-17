package at.vintagestory.modelcreator.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.storage.AppStorage
import vsmodelcreator.ui.generated.resources.Res

/**
 * App-wide settings store, provided once at the Compose root by [ProvideSettings].  Reading it
 * before it is provided is a programming error (the `error` default fires).  `static` because the
 * [SettingsStore] instance is stable for the app's life: individual values change through its
 * [SettingsStore.settings] state flow and [SettingsStore.keyChanges] flow, not by swapping the local.
 */
val LocalSettings = staticCompositionLocalOf<SettingsStore> { error("LocalSettings not provided — wrap content in ProvideSettings") }

/**
 * Provides an already loaded [SettingsStore] as [LocalSettings] to [content].
 *
 * @param SettingsStore store The settings store to provide.
 * @param Function content The app content that may read [LocalSettings].
 */
@Composable
fun ProvideSettings(store: SettingsStore, content: @Composable () -> Unit) {
	CompositionLocalProvider(LocalSettings provides store, content = content)
}

/**
 * Loads settings over the platform [storage] (bundled `defaultSettings.json` overlaid with the user's
 * file) and provides the store as [LocalSettings] to [content].  The load is async because the
 * bundled default is a Compose resource, so [content] renders once settings are ready.
 *
 * @param AppStorage storage The platform storage (config directory and IO).
 * @param Function content The app content that may read [LocalSettings].
 */
@Composable
fun ProvideSettings(storage: AppStorage, content: @Composable () -> Unit) {
	val store by produceState<SettingsStore?>(initialValue = null, storage) {
		value = loadAppSettings(storage)
	}

	store?.let { loadedStore ->
		ProvideSettings(loadedStore, content)
	}
}

/**
 * Reads the bundled `defaultSettings.json` Compose resource as text.
 *
 * @return String The default settings JSON.
 */
suspend fun defaultSettingsJson(): String = Res.readBytes("files/defaultSettings.json").decodeToString()

/**
 * Loads the app's settings store over [storage], with the bundled defaults under the user settings
 * file.  This is the one load path both platforms can take.
 *
 * @param AppStorage storage The platform storage (config directory and IO).
 * @return SettingsStore The loaded settings store.
 */
suspend fun loadAppSettings(storage: AppStorage): SettingsStore =
	SettingsStore.open(storage, defaultSettingsJson()).also { store -> store.load() }