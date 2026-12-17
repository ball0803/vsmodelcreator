package at.vintagestory.modelcreator.ui.workspace

import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.settings.SettingsStore
import kotlinx.serialization.json.Json

/** The settings key the whole interface layout is stored under. */
const val WORKSPACE_LAYOUT_KEY: String = "workspaceLayout"

/**
 * The JSON configuration for serializing the area-tree layout.  classDiscriminator = "type" pairs
 * with each AreaNode subtype's SerialName, encodeDefaults keeps ratio and other defaulted fields in
 * the stored text, and ignoreUnknownKeys lets a layout written by a newer build still load.
 */
internal val LayoutJson: Json =
	Json {
		classDiscriminator = "type"
		encodeDefaults = true
		ignoreUnknownKeys = true
		prettyPrint = false
	}

/**
 * The same scheme as [LayoutJson] but pretty-printed, used for human-facing layout and workspace
 * export files.  Import parses compact and pretty text alike, so the two stay interchangeable.
 */
internal val LayoutExportJson: Json =
	Json {
		classDiscriminator = "type"
		encodeDefaults = true
		ignoreUnknownKeys = true
		prettyPrint = true
	}

/**
 * Encodes [layout] as compact JSON text for the workspaceLayout settings key.
 *
 * @param InterfaceLayout layout The layout to encode.
 * @return String The encoded layout text.
 */
fun encodeLayoutText(layout: InterfaceLayout): String = LayoutJson.encodeToString(InterfaceLayout.serializer(), layout)

/**
 * Encodes [layout] as compact JSON text, the alias persistence callers use.
 *
 * @param InterfaceLayout layout The layout to encode.
 * @return String The encoded layout text.
 */
fun saveLayout(layout: InterfaceLayout): String = encodeLayoutText(layout)

/**
 * Encodes [layout] as compact JSON text, matching the saveLayout helper name used by the shell.
 *
 * @param InterfaceLayout layout The layout to encode.
 * @return String The encoded layout text.
 */
fun saveLayoutText(layout: InterfaceLayout): String = saveLayout(layout)

/**
 * Decodes compact or pretty layout [text] into a validated [InterfaceLayout], or null when malformed
 * or empty.  Never throws, because a corrupt stored layout must not prevent the editor from opening.
 *
 * @param String text The raw layout JSON.
 * @return InterfaceLayout? The decoded layout, or null to signal defaults should be used.
 */
fun decodeLayoutText(text: String): InterfaceLayout? =
	runCatching { LayoutJson.decodeFromString(InterfaceLayout.serializer(), text) }
		.getOrNull()
		?.takeIf { layout -> layout.workspaces.isNotEmpty() }

/**
 * Decodes layout text when present, returning null for a null or invalid value.
 *
 * @param String? text The raw layout JSON, or null when nothing is stored.
 * @return InterfaceLayout? The decoded layout, or null when absent or invalid.
 */
fun loadLayoutFromText(text: String?): InterfaceLayout? = text?.let { rawText -> decodeLayoutText(rawText) }

/**
 * Encodes a single [workspace] as compact JSON text for workspace export and import.
 *
 * @param Workspace workspace The workspace to encode.
 * @return String The encoded workspace text.
 */
fun encodeWorkspaceText(workspace: Workspace): String = LayoutJson.encodeToString(Workspace.serializer(), workspace)

/**
 * Decodes a single workspace from [text], or null when it is malformed or not a single workspace.
 * A full-layout file fails here, so import can try layouts first and workspaces second.  The caller
 * re-mints ids before inserting the result.  Never throws.
 *
 * @param String text The raw workspace JSON.
 * @return Workspace? The decoded workspace, or null when it is not a valid single workspace.
 */
fun decodeWorkspaceText(text: String): Workspace? =
	runCatching { LayoutJson.decodeFromString(Workspace.serializer(), text) }.getOrNull()

/**
 * Renders [layout] as pretty-printed JSON for export.
 *
 * @param InterfaceLayout layout The layout to encode.
 * @return String The pretty-printed layout JSON.
 */
fun exportLayoutText(layout: InterfaceLayout): String = LayoutExportJson.encodeToString(InterfaceLayout.serializer(), layout)

/**
 * Renders a single [workspace] as pretty-printed JSON for export.
 *
 * @param Workspace workspace The workspace to encode.
 * @return String The pretty-printed workspace JSON.
 */
fun exportWorkspaceText(workspace: Workspace): String = LayoutExportJson.encodeToString(Workspace.serializer(), workspace)

/**
 * Loads the layout from an immutable [settingsSnapshot], seeding [defaultLayout] when the stored
 * value is absent or corrupt.  This pure overload does not write the seed back; callers with a store
 * use [loadLayout] over [SettingsStore] so the seed is persisted.
 *
 * @param Settings settingsSnapshot The typed settings snapshot.
 * @return InterfaceLayout The stored layout, or fresh defaults.
 */
fun loadLayout(settingsSnapshot: Settings): InterfaceLayout = loadLayoutFromText(settingsSnapshot.workspaceLayout) ?: defaultLayout()

/**
 * Loads the persisted layout from [settingsStore], seeding [defaultLayout] and writing it back when
 * the stored value is missing or corrupt, so the layout is materialized on first run.
 *
 * @param SettingsStore settingsStore The settings store to read and seed.
 * @return InterfaceLayout The loaded or freshly seeded layout.
 */
fun loadLayout(settingsStore: SettingsStore): InterfaceLayout {
	val stored = loadLayoutFromText(settingsStore.settings.value.workspaceLayout)

	if (stored != null) {
		return stored
	}

	val seeded = defaultLayout()
	settingsStore.setWorkspaceLayout(saveLayout(seeded))

	return seeded
}

/**
 * Persists [layout] into [settingsStore] under the workspaceLayout setting.
 *
 * @param SettingsStore settingsStore The settings store to write to.
 * @param InterfaceLayout layout The layout to persist.
 * @return Settings The resulting settings snapshot.
 */
fun saveLayout(settingsStore: SettingsStore, layout: InterfaceLayout): Settings = settingsStore.setWorkspaceLayout(saveLayout(layout))