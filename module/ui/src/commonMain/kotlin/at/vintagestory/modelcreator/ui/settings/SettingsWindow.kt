package at.vintagestory.modelcreator.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.CommandId
import at.vintagestory.modelcreator.edit.EditorCommandIds
import at.vintagestory.modelcreator.ui.commands.UiCommandIds
import at.vintagestory.modelcreator.ui.commands.commandRowFor
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.CloseButton
import at.vintagestory.modelcreator.ui.kit.field.Checkbox
import at.vintagestory.modelcreator.ui.kit.field.FieldRow
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.kit.field.SelectField
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/** The fixed width of the settings category rail. */
private val CATEGORY_RAIL_WIDTH = 168.dp

/** The fixed label column width for settings field rows. */
private val SETTINGS_LABEL_WIDTH = 200.dp

/** The spacing between settings rows and controls. */
private val SETTINGS_ROW_SPACING = 8.dp

/** The preferences categories shown in the left rail, in display order. */
internal enum class SettingsCategory(val titleKey: String) {
	/** Appearance and editor behavior toggles. */
	Interface("settings.category.interface"),

	/** Base directory paths and color configuration path. */
	Paths("settings.category.paths"),

	/** Read-only shortcut reference from the shared keymap. */
	Keybindings("settings.category.keybindings"),

	/** Screenshot upload credentials. */
	Imgur("settings.category.imgur"),
}

/**
 * The in-shell preferences overlay: a modal card with a category rail and auto-saving controls bound to
 * the shell's typed settings store and editor state.
 *
 * @param AppState appState The shell state providing settings, session toggles, and keymap shortcuts.
 * @param Function onDismiss Closes the window from the scrim or the header close button.
 * @param Modifier modifier The modifier applied to the settings card.
 */
@Composable
fun SettingsWindow(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val shapes = LocalEditorShapes.current
	var category by remember { mutableStateOf(SettingsCategory.Interface) }

	Box(
		modifier =
			Modifier
				.fillMaxSize()
				.background(colors.overlayScrim)
				.pointerInput(Unit) { detectTapGestures { onDismiss() } },
		contentAlignment = Alignment.Center,
	) {
		Surface(
			modifier =
				modifier
					.fillMaxWidth(0.82f)
					.fillMaxHeight(0.82f)
					.widthIn(max = 760.dp)
					.heightIn(max = 560.dp)
					.pointerInput(Unit) { detectTapGestures {} },
			color = colors.panelBackground,
			shape = shapes.medium,
			border = BorderStroke(1.dp, colors.panelBorder),
			shadowElevation = 8.dp,
		) {
			Column(modifier = Modifier.fillMaxSize()) {
				Row(
					modifier =
						Modifier
							.fillMaxWidth()
							.background(colors.headerBackground)
							.padding(horizontal = 16.dp, vertical = 10.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					Text(
						text = UiStrings.localized("settings.title"),
						style = typography.titleSmall,
						modifier = Modifier.weight(1f),
					)
					CloseButton(onClick = onDismiss, contentDescription = UiStrings.localized("settings.close"))
				}
				Divider()
				Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
					CategoryRail(
						selected = category,
						onSelect = { entry -> category = entry },
						modifier = Modifier.width(CATEGORY_RAIL_WIDTH).fillMaxHeight(),
					)
					Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))
					key(category) {
						val scrollState = rememberScrollState()

						Column(
							modifier =
								Modifier
									.fillMaxSize()
									.verticalScroll(scrollState)
									.padding(20.dp),
						) {
							when (category) {
								SettingsCategory.Interface -> {
									InterfaceSection(appState)
								}

								SettingsCategory.Paths -> {
									PathsSection(appState)
								}

								SettingsCategory.Keybindings -> {
									KeybindingsSection(appState)
								}

								SettingsCategory.Imgur -> {
									ImgurSection(appState)
								}
							}
						}
					}
				}
			}
		}
	}
}

/**
 * The left rail of category rows, with selection and hover fills following the kit row idiom.
 *
 * @param SettingsCategory selected The currently selected category.
 * @param Function onSelect Called with a category when its row is clicked.
 * @param Modifier modifier Layout modifier for the rail column.
 */
@Composable
private fun CategoryRail(selected: SettingsCategory, onSelect: (SettingsCategory) -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Column(modifier = modifier.padding(vertical = 6.dp)) {
		for (entry in SettingsCategory.entries) {
			val isSelected = entry == selected
			val interaction = remember { MutableInteractionSource() }
			val hovered by interaction.collectIsHoveredAsState()

			Row(
				modifier =
					Modifier
						.fillMaxWidth()
						.background(
							when {
								isSelected -> {
									colors.selection
								}

								hovered -> {
									colors.rowHover
								}

								else -> {
									Color.Transparent
								}
							},
						).clickable(interactionSource = interaction, indication = null) { onSelect(entry) }
						.padding(horizontal = 16.dp, vertical = 8.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					text = UiStrings.localized(entry.titleKey),
					style = typography.labelMedium,
					color = if (isSelected) colors.selectionText else colors.text,
				)
			}
		}
	}
}

/**
 * One labelled settings field row built on the kit's [FieldRow] with the settings label width.
 *
 * @param String label The already-localized row label.
 * @param Function control The control composable placed beside the label.
 */
@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
	FieldRow(label = label, labelWidth = SETTINGS_LABEL_WIDTH, control = control)
}

/**
 * The Interface section: all appearance, model, and editor behavior toggles, auto-saved to the typed
 * store or session state as they change.
 *
 * @param AppState appState The shell state providing settings and session toggles.
 */
@Composable
private fun InterfaceSection(appState: AppState) {
	val settings by appState.settings.collectAsState()
	val editorState by appState.editorState.collectAsState()
	val windPreviewMode by appState.windPreviewMode.collectAsState()
	val windLabels =
		linkedMapOf(
			0 to UiStrings.localized("menu.windOff"),
			1 to UiStrings.localized("menu.windSelected"),
			2 to UiStrings.localized("menu.windAll"),
		)

	Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SETTINGS_ROW_SPACING)) {
		Checkbox(
			checked = settings.darkMode,
			onCheckedChange = { enabled -> appState.setDarkMode(enabled) },
			label = UiStrings.localized("menu.darkMode"),
		)
		Checkbox(
			checked = settings.showGrid,
			onCheckedChange = { enabled -> appState.setShowGrid(enabled) },
			label = UiStrings.localized("menu.showGrid"),
		)
		Checkbox(
			checked = settings.showShade,
			onCheckedChange = { enabled -> appState.setShowShade(enabled) },
			label = UiStrings.localized("menu.showShade"),
		)
		Checkbox(
			checked = settings.uvShowNames,
			onCheckedChange = { enabled -> appState.setUvShowNames(enabled) },
			label = UiStrings.localized("menu.uvShowNames"),
		)
		Checkbox(
			checked = settings.roundUVMode,
			onCheckedChange = { enabled -> appState.setRoundUvMode(enabled) },
			label = UiStrings.localized("menu.roundUvMode"),
		)
		Checkbox(
			checked = settings.uvRotateRename,
			onCheckedChange = { enabled -> appState.setSaratyMode(enabled) },
			label = UiStrings.localized("menu.saratyMode"),
		)
		Checkbox(
			checked = editorState.document.entityTextureMode,
			onCheckedChange = { enabled -> appState.setEntityTextureMode(enabled) },
			label = UiStrings.localized("menu.entityTextureMode"),
		)
		Checkbox(
			checked = settings.saveDisabledFaces,
			onCheckedChange = { enabled -> appState.setSaveDisabledFaces(enabled) },
			label = UiStrings.localized("menu.saveDisabledFaces"),
		)
		Checkbox(
			checked = settings.repositionWhenReparented,
			onCheckedChange = { enabled -> appState.setRepositionWhenReparented(enabled) },
			label = UiStrings.localized("menu.repositionWhenReparented"),
		)
		Checkbox(
			checked = settings.autoreloadTexture,
			onCheckedChange = { enabled -> appState.setAutoreloadTexture(enabled) },
			label = UiStrings.localized("menu.autoreloadTextures"),
		)
		SettingRow(label = UiStrings.localized("settings.interface.windPreview")) {
			SelectField(
				selected = windPreviewMode,
				options = listOf(0, 1, 2),
				label = { mode -> windLabels[mode] ?: mode.toString() },
				onSelect = { mode -> appState.setWindPreviewMode(mode) },
			)
		}
		SettingRow(label = UiStrings.localized("settings.interface.elementTreeHeight")) {
			NumberField(
				value = settings.elementTreeHeight,
				onValueChange = { height -> appState.setElementTreeHeight(height) },
				range = 80..2000,
				modifier = Modifier.width(100.dp),
			)
		}
		SettingRow(label = UiStrings.localized("settings.interface.noTextureScale")) {
			NumberField(
				value = settings.noTexScale,
				onValueChange = { scale -> appState.setNoTextureScale(scale) },
				range = 0.25f..16f,
				modifier = Modifier.width(100.dp),
				decimals = 2,
				step = 0.25f,
			)
		}
	}
}

/**
 * The Paths section: the texture, shape, and color-config base paths, auto-saved through the typed
 * settings store as they are edited.
 *
 * @param AppState appState The shell state providing the settings store and current snapshot.
 */
@Composable
private fun PathsSection(appState: AppState) {
	val settings by appState.settings.collectAsState()
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	var texturePath by remember(settings.texturePath) { mutableStateOf(settings.texturePath) }
	var shapePath by remember(settings.shapePath) { mutableStateOf(settings.shapePath) }
	var colorPath by remember(settings.colorPath) { mutableStateOf(settings.colorPath.orEmpty()) }

	Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
		SettingRow(label = UiStrings.localized("settings.paths.texture")) {
			Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				TextField(
					value = texturePath,
					onValueChange = { value ->
						texturePath = value
						appState.settingsStore.setTexturePath(value)
					},
					modifier = Modifier.fillMaxWidth(),
				)
				Text(
					text = UiStrings.localized("settings.paths.textureHint"),
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			}
		}
		SettingRow(label = UiStrings.localized("settings.paths.shape")) {
			Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				TextField(
					value = shapePath,
					onValueChange = { value ->
						shapePath = value
						appState.settingsStore.setShapePath(value)
					},
					modifier = Modifier.fillMaxWidth(),
				)
				Text(
					text = UiStrings.localized("settings.paths.shapeHint"),
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			}
		}
		SettingRow(label = UiStrings.localized("settings.paths.color")) {
			Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				TextField(
					value = colorPath,
					onValueChange = { value ->
						colorPath = value
						appState.settingsStore.setColorPath(value.ifEmpty { null })
					},
					modifier = Modifier.fillMaxWidth(),
				)
				Text(
					text = UiStrings.localized("settings.paths.colorHint"),
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			}
		}
	}
}

/**
 * The Keybindings section: a read-only list of the shared keymap's command rows with their resolved
 * labels and chord labels.
 *
 * @param AppState appState The shell state providing the shared keymap.
 */
@Composable
private fun KeybindingsSection(appState: AppState) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
		Text(
			text = UiStrings.localized("settings.keybindings.title"),
			style = typography.labelMedium,
		)
		Text(
			text = UiStrings.localized("settings.keybindings.note"),
			style = typography.bodySmall,
			color = colors.textMuted,
		)

		for (entry in appState.keymap.entries) {
			val row = commandRowFor(appState.keymap, entry.commandId)
			val chordLabel = row.chordLabel ?: UiStrings.localized("settings.keybindings.unbound")

			Row(
				modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					text = commandLabel(entry.commandId),
					style = typography.bodyMedium,
					color = colors.text,
					modifier = Modifier.weight(1f),
				)
				Text(
					text = chordLabel,
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			}
		}
	}
}

/**
 * The Imgur section: the screenshot upload client id, auto-saved through the typed settings store.
 *
 * @param AppState appState The shell state providing the settings store and current snapshot.
 */
@Composable
private fun ImgurSection(appState: AppState) {
	val settings by appState.settings.collectAsState()
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	var clientId by remember(settings.imgurClientId) { mutableStateOf(settings.imgurClientId.orEmpty()) }

	Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
		SettingRow(label = UiStrings.localized("settings.imgur.clientId")) {
			Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				TextField(
					value = clientId,
					onValueChange = { value ->
						clientId = value
						appState.settingsStore.setImgurClientId(value.trim().ifEmpty { null })
					},
					modifier = Modifier.fillMaxWidth(),
				)
				Text(
					text = UiStrings.localized("settings.imgur.hint"),
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			}
		}
	}
}

/**
 * Resolves the user-facing label of a command identifier for the read-only keybinding list.
 *
 * @param CommandId commandId The command identifier to label.
 * @return String The localized label, or the raw command id when no label is catalogued.
 */
@Composable
private fun commandLabel(commandId: CommandId): String {
	val key =
		when (commandId) {
			EditorCommandIds.undo -> {
				"menu.undo"
			}

			EditorCommandIds.redo -> {
				"menu.redo"
			}

			EditorCommandIds.save -> {
				"menu.save"
			}

			EditorCommandIds.reloadTexture -> {
				"menu.reloadTextures"
			}

			EditorCommandIds.toggleTexture -> {
				"menu.renderTextures"
			}

			EditorCommandIds.randomizeTexture -> {
				"menu.randomizeTexture"
			}

			EditorCommandIds.moveUp -> {
				"keybinding.moveUp"
			}

			EditorCommandIds.moveForward -> {
				"keybinding.moveForward"
			}

			EditorCommandIds.moveRight -> {
				"keybinding.moveRight"
			}

			EditorCommandIds.moveBackward -> {
				"keybinding.moveBackward"
			}

			EditorCommandIds.moveLeft -> {
				"keybinding.moveLeft"
			}

			EditorCommandIds.moveDown -> {
				"keybinding.moveDown"
			}

			UiCommandIds.fileNew -> {
				"menu.new"
			}

			UiCommandIds.fileOpen -> {
				"menu.open"
			}

			UiCommandIds.paletteOpen -> {
				"menu.commandPalette"
			}

			else -> {
				null
			}
		}

	return if (key != null) UiStrings.localized(key) else commandId.value
}