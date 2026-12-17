package at.vintagestory.modelcreator.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import at.vintagestory.modelcreator.edit.CommandId
import at.vintagestory.modelcreator.edit.EditorCommandIds
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSelection
import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.ui.commands.UiCommandIds
import at.vintagestory.modelcreator.ui.commands.commandRowFor
import at.vintagestory.modelcreator.ui.strings.UiStrings

/**
 * One row in a shell menu.
 */
sealed interface MenuEntry {
	/** A clickable menu action, optionally a checkbox row and optionally bound to a command identifier. */
	data class Action(
		val label: String,
		val tooltip: String? = null,
		val commandId: CommandId? = null,
		val chordLabel: String? = null,
		val checked: Boolean? = null,
		val enabled: Boolean = true,
		val onClick: () -> Unit,
	) : MenuEntry

	/** A nested submenu rendered when expanded. */
	data class Submenu(
		val label: String,
		val tooltip: String? = null,
		val entries: List<MenuEntry>,
	) : MenuEntry

	/** A horizontal separator rule. */
	data object Separator : MenuEntry
}

/**
 * The Java GuiMenu auto-wind presets mapped to the mode numbers passed to the editing layer.
 *
 * @property Int mode The mode number the Java menu handler passed to `AutoguessWindMode`.
 */
internal enum class AutoWindPreset(val mode: Int) {
	/** Normal wind on all faces. */
	NORMAL(2),

	/** Weak wind on all faces. */
	WEAK(1),

	/** Bend mode. */
	BEND(4),

	/** Tall bend mode. */
	TALL_BEND(5),

	/** Weak wind without bending. */
	WEAK_NO_BEND(9),

	/** Bend with weak wind on single faces. */
	WEAK_BEND(-1),

	/** Disable every wind mode. */
	ALL_OFF(0),

	/** Extra weak wind. */
	EXTRA_WEAK(7),
}

/**
 * One top-level menu with its title and ordered entries.
 *
 * @property String title The menu title shown in the menu bar.
 * @property List<MenuEntry> entries The menu rows in order.
 */
data class MenuDefinition(
	val title: String,
	val entries: List<MenuEntry>,
)

/**
 * Builds a command-bound menu action whose chord label comes from the shared keymap.
 *
 * @param AppState appState The shell state owning the keymap and command dispatch.
 * @param CommandId commandId The command identifier to dispatch.
 * @param String label The localized row label.
 * @param String tooltip The localized tooltip text.
 * @param Boolean enabled Whether the row can be invoked.
 * @return MenuEntry.Action The menu action.
 */
private fun commandAction(
	appState: AppState,
	commandId: CommandId,
	label: String,
	tooltip: String,
	enabled: Boolean = true,
): MenuEntry.Action =
	MenuEntry.Action(
		label = label,
		tooltip = tooltip,
		commandId = commandId,
		chordLabel = commandRowFor(appState.keymap, commandId).chordLabel,
		enabled = enabled,
		onClick = { appState.dispatch(commandId) },
	)

/**
 * Builds a command-bound checkbox menu row whose chord label comes from the shared keymap.
 *
 * @param AppState appState The shell state owning the keymap and command dispatch.
 * @param CommandId commandId The command identifier to dispatch.
 * @param String label The localized row label.
 * @param String tooltip The localized tooltip text.
 * @param Boolean checked Whether the command's toggle state is on.
 * @param Boolean enabled Whether the row can be invoked.
 * @return MenuEntry.Action The menu action.
 */
private fun commandCheckbox(
	appState: AppState,
	commandId: CommandId,
	label: String,
	tooltip: String,
	checked: Boolean,
	enabled: Boolean = true,
): MenuEntry.Action =
	MenuEntry.Action(
		label = label,
		tooltip = tooltip,
		commandId = commandId,
		chordLabel = commandRowFor(appState.keymap, commandId).chordLabel,
		checked = checked,
		enabled = enabled,
		onClick = { appState.dispatch(commandId) },
	)

/**
 * Rebuilds the seven shell menus from the shell's live state snapshots.
 *
 * @param AppState appState The shell state providing session, settings, and actions.
 * @return List<MenuDefinition> The current menu bar definitions.
 */
@Composable
fun rememberEditorMenuDefinitions(appState: AppState): List<MenuDefinition> {
	val settings by appState.settings.collectAsState()
	val editorState by appState.editorState.collectAsState()
	val transparent by appState.transparent.collectAsState()
	val windPreviewMode by appState.windPreviewMode.collectAsState()
	val backdrop by appState.backdrop.collectAsState()
	val mountBackdrop by appState.mountBackdrop.collectAsState()

	return buildEditorMenus(
		appState = appState,
		settings = settings,
		document = editorState.document,
		selection = editorState.selection,
		textureRenderingEnabled = editorState.view.textureRenderingEnabled,
		transparent = transparent,
		windPreviewMode = windPreviewMode,
		backdropAvailable = backdrop != null,
		mountBackdropAvailable = mountBackdrop != null,
	)
}

/**
 * Builds the seven shell menus in the Java menu bar order with every entry wired to the shell state.
 *
 * @param AppState appState The shell state providing session, settings, and actions.
 * @param Settings settings The current settings snapshot.
 * @param EditorDocument document The current document snapshot.
 * @param EditorSelection selection The current selection snapshot.
 * @param Boolean textureRenderingEnabled Whether textures are drawn.
 * @param Boolean transparent Whether transparent rendering is enabled.
 * @param Int windPreviewMode The wind preview mode.
 * @param Boolean backdropAvailable Whether a main backdrop is loaded.
 * @param Boolean mountBackdropAvailable Whether a mount backdrop is loaded.
 * @return List<MenuDefinition> The menu bar definitions.
 */
fun buildEditorMenus(
	appState: AppState,
	settings: Settings,
	document: EditorDocument,
	selection: EditorSelection,
	textureRenderingEnabled: Boolean,
	transparent: Boolean,
	windPreviewMode: Int,
	backdropAvailable: Boolean,
	mountBackdropAvailable: Boolean,
): List<MenuDefinition> {
	val playing = selection.playAnimation
	val hasSelection = selection.selectedElementId != null
	val hasAnimation = selection.selectedAnimationId != null

	val fileMenu =
		MenuDefinition(
			title = UiStrings.menuFile,
			entries =
				listOf(
					commandAction(appState, UiCommandIds.fileNew, UiStrings.menuNew, UiStrings.menuNewTooltip),
					MenuEntry.Separator,
					commandAction(appState, UiCommandIds.fileOpen, UiStrings.menuOpen, UiStrings.menuOpenTooltip),
					commandAction(appState, UiCommandIds.fileImport, UiStrings.menuImport, UiStrings.menuImportTooltip),
					commandAction(appState, EditorCommandIds.save, UiStrings.menuSave, UiStrings.menuSaveTooltip),
					MenuEntry.Action(
						label = UiStrings.menuSaveAs,
						tooltip = UiStrings.menuSaveAsTooltip,
						onClick = { appState.saveDocumentAs() },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuTexturePath,
						tooltip = UiStrings.menuTexturePathTooltip,
						onClick = { appState.chooseTextureBasePath() },
					),
					MenuEntry.Action(
						label = UiStrings.menuShapePath,
						tooltip = UiStrings.menuShapePathTooltip,
						onClick = { appState.chooseShapeBasePath() },
					),
					MenuEntry.Action(
						label = UiStrings.menuColorPath,
						tooltip = UiStrings.menuColorPathTooltip,
						onClick = { appState.chooseColorConfigPath() },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuExit,
						tooltip = UiStrings.menuExitTooltip,
						onClick = { appState.requestExit() },
					),
				),
		)

	val editMenu =
		MenuDefinition(
			title = UiStrings.menuEdit,
			entries =
				listOf(
					commandAction(
						appState,
						EditorCommandIds.undo,
						UiStrings.menuUndo,
						UiStrings.menuUndoTooltip,
						enabled = !playing && appState.session.canUndo(),
					),
					commandAction(
						appState,
						EditorCommandIds.redo,
						UiStrings.menuRedo,
						UiStrings.menuRedoTooltip,
						enabled = !playing && appState.session.canRedo(),
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuAddCube,
						tooltip = UiStrings.menuAddCubeTooltip,
						enabled = !playing,
						onClick = { appState.addCubeElement() },
					),
					MenuEntry.Action(
						label = UiStrings.menuAddFace,
						tooltip = UiStrings.menuAddFaceTooltip,
						enabled = !playing,
						onClick = { appState.addFaceElement() },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuRepositionWhenReparented,
						tooltip = UiStrings.menuRepositionWhenReparentedTooltip,
						checked = settings.repositionWhenReparented,
						onClick = { appState.setRepositionWhenReparented(!settings.repositionWhenReparented) },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuSettings,
						tooltip = UiStrings.menuSettingsTooltip,
						onClick = { appState.showDialog(UiDialog.Settings) },
					),
				),
		)

	val viewMenu =
		MenuDefinition(
			title = UiStrings.menuView,
			entries =
				listOf(
					MenuEntry.Action(
						label = UiStrings.menuShowGrid,
						tooltip = UiStrings.menuShowGridTooltip,
						checked = settings.showGrid,
						onClick = { appState.setShowGrid(!settings.showGrid) },
					),
					MenuEntry.Action(
						label = UiStrings.menuUvShowNames,
						tooltip = UiStrings.menuUvShowNamesTooltip,
						checked = settings.uvShowNames,
						onClick = { appState.setUvShowNames(!settings.uvShowNames) },
					),
					MenuEntry.Action(
						label = UiStrings.menuShowShade,
						tooltip = UiStrings.menuShowShadeTooltip,
						checked = settings.showShade,
						onClick = { appState.setShowShade(!settings.showShade) },
					),
					commandCheckbox(
						appState,
						EditorCommandIds.toggleTexture,
						UiStrings.menuRenderTextures,
						UiStrings.menuRenderTexturesTooltip,
						textureRenderingEnabled,
					),
					MenuEntry.Action(
						label = UiStrings.menuRenderTransparency,
						tooltip = UiStrings.menuRenderTransparencyTooltip,
						checked = transparent,
						onClick = { appState.setTransparent(!transparent) },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuDarkMode,
						tooltip = UiStrings.menuDarkModeTooltip,
						checked = settings.darkMode,
						onClick = { appState.setDarkMode(!settings.darkMode) },
					),
					MenuEntry.Submenu(
						label = UiStrings.menuWindPreview,
						tooltip = UiStrings.menuWindPreviewTooltip,
						entries =
							listOf(
								MenuEntry.Action(
									label = UiStrings.menuWindOff,
									checked = windPreviewMode == 0,
									onClick = { appState.setWindPreviewMode(0) },
								),
								MenuEntry.Action(
									label = UiStrings.menuWindSelected,
									checked = windPreviewMode == 1,
									onClick = { appState.setWindPreviewMode(1) },
								),
								MenuEntry.Action(
									label = UiStrings.menuWindAll,
									checked = windPreviewMode == 2,
									onClick = { appState.setWindPreviewMode(2) },
								),
							),
					),
					MenuEntry.Action(
						label = UiStrings.menuElementTreeHeight,
						tooltip = UiStrings.menuElementTreeHeightTooltip,
						onClick = { appState.showDialog(UiDialog.ElementTreeHeight) },
					),
					MenuEntry.Separator,
					commandAction(
						appState,
						UiCommandIds.paletteOpen,
						UiStrings.menuCommandPalette,
						UiStrings.menuCommandPaletteTooltip,
					),
				),
		)

	val projectMenu =
		MenuDefinition(
			title = UiStrings.menuProject,
			entries =
				listOf(
					MenuEntry.Action(
						label = UiStrings.menuUnlockAngles,
						tooltip = UiStrings.menuUnlockAnglesTooltip,
						checked = document.allAngles,
						onClick = { appState.setUnlockAngles(!document.allAngles) },
					),
					MenuEntry.Action(
						label = UiStrings.menuEntityTextureMode,
						tooltip = UiStrings.menuEntityTextureModeTooltip,
						checked = document.entityTextureMode,
						onClick = { appState.setEntityTextureMode(!document.entityTextureMode) },
					),
					MenuEntry.Action(
						label = UiStrings.menuTextureSize,
						tooltip = UiStrings.menuTextureSizeTooltip,
						onClick = { appState.showDialog(UiDialog.TextureSize) },
					),
					MenuEntry.Action(
						label = UiStrings.menuRoundUvMode,
						tooltip = UiStrings.menuRoundUvModeTooltip,
						checked = settings.roundUVMode,
						onClick = { appState.setRoundUvMode(!settings.roundUVMode) },
					),
					MenuEntry.Action(
						label = UiStrings.menuSaratyMode,
						tooltip = UiStrings.menuSaratyModeTooltip,
						checked = settings.uvRotateRename,
						onClick = { appState.setSaratyMode(!settings.uvRotateRename) },
					),
					MenuEntry.Action(
						label = UiStrings.menuSaveDisabledFaces,
						tooltip = UiStrings.menuSaveDisabledFacesTooltip,
						checked = settings.saveDisabledFaces,
						onClick = { appState.setSaveDisabledFaces(!settings.saveDisabledFaces) },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuAutoreloadTextures,
						tooltip = UiStrings.menuAutoreloadTexturesTooltip,
						checked = settings.autoreloadTexture,
						onClick = { appState.setAutoreloadTexture(!settings.autoreloadTexture) },
					),
					commandAction(
						appState,
						EditorCommandIds.reloadTexture,
						UiStrings.menuReloadTextures,
						UiStrings.menuReloadTexturesTooltip,
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuSetBackdrop,
						tooltip = UiStrings.menuSetBackdropTooltip,
						onClick = { appState.chooseBackdrop() },
					),
					MenuEntry.Action(
						label = UiStrings.menuClearBackdrop,
						tooltip = UiStrings.menuClearBackdropTooltip,
						enabled = backdropAvailable,
						onClick = { appState.clearBackdrop() },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuSetMountBackdrop,
						tooltip = UiStrings.menuSetMountBackdropTooltip,
						onClick = { appState.chooseMountBackdrop() },
					),
					MenuEntry.Action(
						label = UiStrings.menuClearMountBackdrop,
						tooltip = UiStrings.menuClearMountBackdropTooltip,
						enabled = mountBackdropAvailable,
						onClick = { appState.clearMountBackdrop() },
					),
				),
		)

	val toolsMenu =
		MenuDefinition(
			title = UiStrings.menuTools,
			entries =
				listOf(
					MenuEntry.Action(
						label = UiStrings.menuResizeElement,
						tooltip = UiStrings.menuResizeElementTooltip,
						enabled = hasSelection,
						onClick = { appState.showDialog(UiDialog.Resize) },
					),
					MenuEntry.Submenu(
						label = UiStrings.menuRandomizeTexture,
						tooltip = UiStrings.menuRandomizeTextureTooltip,
						entries =
							listOf(
								MenuEntry.Action(
									label = UiStrings.menuRandomizeSelected,
									tooltip = UiStrings.menuRandomizeSelectedTooltip,
									enabled = hasSelection,
									onClick = { appState.session.randomizeSelectedElementTexture(false) },
								),
								commandAction(
									appState,
									EditorCommandIds.randomizeTexture,
									UiStrings.menuRandomizeSelectedChildren,
									UiStrings.menuRandomizeSelectedChildrenTooltip,
									enabled = hasSelection,
								),
								MenuEntry.Action(
									label = UiStrings.menuRandomizeAll,
									tooltip = UiStrings.menuRandomizeAllTooltip,
									onClick = { appState.randomizeAllElementTextures() },
								),
							),
					),
					MenuEntry.Action(
						label = UiStrings.menuDeleteUnusedTextures,
						tooltip = UiStrings.menuDeleteUnusedTexturesTooltip,
						onClick = { appState.deleteUnusedTextures() },
					),
					MenuEntry.Action(
						label = UiStrings.menuGenerateSnowLayer,
						tooltip = UiStrings.menuGenerateSnowLayerTooltip,
						enabled = hasSelection,
						onClick = { appState.generateSnowLayers() },
					),
					MenuEntry.Action(
						label = UiStrings.menuUnwrapAllUvs,
						tooltip = UiStrings.menuUnwrapAllUvsTooltip,
						enabled = false,
						onClick = {},
					),
					MenuEntry.Action(
						label = UiStrings.menuReloadColorConfig,
						tooltip = UiStrings.menuReloadColorConfigTooltip,
						onClick = { appState.reloadColorConfig() },
					),
					MenuEntry.Action(
						label = UiStrings.menuReduceDecimals,
						tooltip = UiStrings.menuReduceDecimalsTooltip,
						onClick = { appState.reduceDecimals() },
					),
					MenuEntry.Submenu(
						label = UiStrings.menuRotate90,
						tooltip = UiStrings.menuRotate90Tooltip,
						entries =
							listOf(
								MenuEntry.Action(
									label = UiStrings.menuRotateClockwise,
									enabled = hasSelection,
									onClick = { appState.rotateSelectedClockwise() },
								),
								MenuEntry.Action(
									label = UiStrings.menuRotateAntiClockwise,
									enabled = hasSelection,
									onClick = { appState.rotateSelectedAntiClockwise() },
								),
							),
					),
					MenuEntry.Submenu(
						label = UiStrings.menuAutoWind,
						tooltip = UiStrings.menuAutoWindTooltip,
						entries =
							listOf(
								MenuEntry.Action(
									label = UiStrings.menuAutoWindNormal,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.NORMAL.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindWeak,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.WEAK.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindBend,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.BEND.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindTallBend,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.TALL_BEND.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindWeakNoBend,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.WEAK_NO_BEND.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindWeakBend,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.WEAK_BEND.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindAllOff,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.ALL_OFF.mode) },
								),
								MenuEntry.Action(
									label = UiStrings.menuAutoWindExtraWeak,
									onClick = { appState.autoGuessWindMode(AutoWindPreset.EXTRA_WEAK.mode) },
								),
							),
					),
					MenuEntry.Action(
						label = UiStrings.menuCountTriangles,
						tooltip = UiStrings.menuCountTrianglesTooltip,
						onClick = { appState.countTriangles() },
					),
					MenuEntry.Action(
						label = UiStrings.menuAutoAnimationCodes,
						tooltip = UiStrings.menuAutoAnimationCodesTooltip,
						onClick = { appState.autoGenerateAnimationCodes() },
					),
				),
		)

	val exportMenu =
		MenuDefinition(
			title = UiStrings.menuExport,
			entries =
				listOf(
					MenuEntry.Action(
						label = UiStrings.menuExportUvMap,
						tooltip = UiStrings.menuExportUvMapTooltip,
						enabled = document.entityTextureMode,
						onClick = { appState.exportUvMap() },
					),
					MenuEntry.Action(
						label = UiStrings.menuSaveScreenshot,
						tooltip = UiStrings.menuSaveScreenshotTooltip,
						onClick = { appState.saveScreenshot() },
					),
					MenuEntry.Action(
						label = UiStrings.menuImgurLink,
						tooltip = UiStrings.menuImgurLinkTooltip,
						onClick = { appState.uploadScreenshot() },
					),
					MenuEntry.Action(
						label = UiStrings.menuImgurClientId,
						tooltip = UiStrings.menuImgurClientIdTooltip,
						onClick = { appState.chooseImgurClientId() },
					),
					MenuEntry.Separator,
					MenuEntry.Action(
						label = UiStrings.menuExportGif,
						tooltip = UiStrings.menuExportGifTooltip,
						enabled = hasAnimation,
						onClick = { appState.exportAnimationGif() },
					),
					MenuEntry.Action(
						label = UiStrings.menuExportPng,
						tooltip = UiStrings.menuExportPngTooltip,
						enabled = hasAnimation,
						onClick = { appState.exportAnimationPng() },
					),
				),
		)

	val helpMenu =
		MenuDefinition(
			title = UiStrings.menuHelp,
			entries =
				listOf(
					MenuEntry.Action(
						label = UiStrings.menuControls,
						tooltip = UiStrings.menuControlsTooltip,
						onClick = { appState.showDialog(UiDialog.Controls) },
					),
					MenuEntry.Action(
						label = UiStrings.menuCredits,
						tooltip = UiStrings.menuCreditsTooltip,
						onClick = { appState.showDialog(UiDialog.Credits) },
					),
				),
		)

	return listOf(fileMenu, editMenu, viewMenu, projectMenu, toolsMenu, exportMenu, helpMenu)
}