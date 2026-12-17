package at.vintagestory.modelcreator.settings

/**
 * One persisted settings update.
 *
 * @property Settings previous The settings before the update.
 * @property Settings current The settings after the update.
 * @property Set<String> changedKeys The JSON keys whose values changed.
 */
data class SettingsChange(
	val previous: Settings,
	val current: Settings,
	val changedKeys: Set<String>,
)