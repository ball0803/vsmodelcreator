package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.dialogs.DialogHost
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.field.LocalScrubCancel
import at.vintagestory.modelcreator.ui.kit.field.ScrubCancelController
import at.vintagestory.modelcreator.ui.kit.menu.LocalMenuBarController
import at.vintagestory.modelcreator.ui.kit.menu.MenuBarController
import at.vintagestory.modelcreator.ui.kit.textentry.InlineEditController
import at.vintagestory.modelcreator.ui.kit.textentry.LocalInlineEditController
import at.vintagestory.modelcreator.ui.l10n.FALLBACK_LOCALE_TAG
import at.vintagestory.modelcreator.ui.l10n.ProvideAppLocale
import at.vintagestory.modelcreator.ui.rowdrag.LocalRowDragCancel
import at.vintagestory.modelcreator.ui.rowdrag.RowDragCancelController
import at.vintagestory.modelcreator.ui.settings.ProvideSettings
import at.vintagestory.modelcreator.ui.theme.EditorTheme
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.LocalThemeMode
import at.vintagestory.modelcreator.ui.workspace.LayoutSavePacer
import at.vintagestory.modelcreator.ui.workspace.WorkspaceLayoutController
import at.vintagestory.modelcreator.ui.workspace.area.AreaDragController
import at.vintagestory.modelcreator.ui.workspace.area.AreaDragOverlay
import at.vintagestory.modelcreator.ui.workspace.area.AreaTree
import at.vintagestory.modelcreator.ui.workspace.area.LocalAreaDragController
import at.vintagestory.modelcreator.ui.workspace.area.LocalSplitterDragCancel
import at.vintagestory.modelcreator.ui.workspace.area.SPLIT_ARM_DISTANCE
import at.vintagestory.modelcreator.ui.workspace.area.SplitterDragCancelController
import at.vintagestory.modelcreator.ui.workspace.saveLayoutText
import at.vintagestory.modelcreator.ui.workspace.shell.WorkspaceTabs
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop

/** How long to coalesce rapid structural layout edits before writing to disk. */
private const val LAYOUT_SAVE_DEBOUNCE_MS = 400L

/**
 * The root Compose application shell: locale and theme wrappers, the kit menu bar, the workspace tab
 * strip, the active workspace's recursive area tree with splitter and corner-drag compositing, the
 * status bar, and the palette and dialog overlay layers.  Layout edits persist to the settings store
 * through a debounced snapshot flow paced by [LayoutSavePacer].
 *
 * @param AppState appState The application state shared by every panel.
 * @param Modifier modifier The modifier applied to the shell root.
 */
@OptIn(FlowPreview::class)
@Composable
fun ModelCreatorApp(appState: AppState, modifier: Modifier = Modifier) {
	val settings by appState.settings.collectAsState()
	val dialog by appState.dialog.collectAsState()
	val paletteOpen by appState.paletteOpen.collectAsState()
	val mode = if (settings.darkMode) "dark" else "light"
	val menuBarController = remember { MenuBarController() }
	val inlineEditController = remember { InlineEditController() }
	val scrubCancel = remember { ScrubCancelController() }
	val rowDragCancel = remember { RowDragCancelController() }
	val splitterDragCancel = remember { SplitterDragCancelController() }
	val areaDragController = remember { AreaDragController() }
	val workspaceController = appState.workspaceLayoutController
	val savePacer =
		remember(workspaceController, appState.settingsStore) {
			LayoutSavePacer(workspaceController.layout) { layout ->
				appState.settingsStore.setWorkspaceLayout(saveLayoutText(layout))
			}
		}
	areaDragController.splitThresholdPx = with(LocalDensity.current) { SPLIT_ARM_DISTANCE.toPx() }
	val focusRequester = remember { FocusRequester() }
	val menuOpen = menuBarController.closeOpenMenu != null
	val inlineEditActive = inlineEditController.cancel != null
	val dialogOpen = dialog != null
	val structuralEdits = workspaceController.structuralEditCount

	// Persist layout edits, debounced: snapshotFlow observes the latest layout, drop(1) skips the
	// initial value, and debounce coalesces a structural burst into one disk write.  The pacer holds
	// the write while a splitter drag is live and suppresses the duplicate after a drag-end commit.
	LaunchedEffect(workspaceController, savePacer) {
		snapshotFlow { workspaceController.layout }
			.drop(1)
			.debounce(LAYOUT_SAVE_DEBOUNCE_MS)
			.collect { layout -> savePacer.saveDebounced(layout) }
	}

	LaunchedEffect(paletteOpen, menuOpen, inlineEditActive, dialogOpen, structuralEdits) {
		if (paletteOpen || menuOpen || inlineEditActive) {
			return@LaunchedEffect
		}

		withFrameNanos {}
		withFrameNanos {}
		focusRequester.requestFocus()
	}

	ProvideAppLocale(FALLBACK_LOCALE_TAG) {
		CompositionLocalProvider(LocalThemeMode provides mode) {
			EditorTheme(mode = mode, modifier = modifier) {
				ProvideSettings(appState.settingsStore) {
					CompositionLocalProvider(
						LocalMenuBarController provides menuBarController,
						LocalInlineEditController provides inlineEditController,
						LocalScrubCancel provides scrubCancel,
						LocalRowDragCancel provides rowDragCancel,
						LocalSplitterDragCancel provides splitterDragCancel,
						LocalAreaDragController provides areaDragController,
					) {
						val colors = LocalEditorUiColors.current

						Box(
							modifier =
								Modifier
									.fillMaxSize()
									.focusRequester(focusRequester)
									.focusable()
									.onPreviewKeyEvent { event ->
										handleShellRootKeyEvent(
											event = event,
											appState = appState,
											menuBarController = menuBarController,
											inlineEditController = inlineEditController,
											scrubCancel = scrubCancel,
											rowDragCancel = rowDragCancel,
											paletteOpen = paletteOpen,
											dialogOpen = dialogOpen,
											areaDragController = areaDragController,
											splitterDragCancel = splitterDragCancel,
										)
									},
						) {
							Surface(modifier = Modifier.fillMaxSize(), color = colors.windowBackground) {
								Column(modifier = Modifier.fillMaxSize()) {
									EditorMenuBar(appState)
									WorkspaceTabs(workspaceController, Modifier.fillMaxWidth())
									ShellAreaHost(
										appState = appState,
										workspaceController = workspaceController,
										dragController = areaDragController,
										onSplitterDragChange = { dragActive ->
											savePacer.setDragActive(dragActive, workspaceController.layout)
										},
										modifier = Modifier.weight(1f).fillMaxWidth(),
									)
									StatusBar(appState, Modifier.fillMaxWidth())
								}
							}

							if (paletteOpen) {
								EditorCommandPalette(appState)
							}

							DialogHost(appState)
						}
					}
				}
			}
		}
	}
}

/**
 * The active workspace's area tree, with the corner-drag preview painted over it.  The host Box is the
 * one shared coordinate space every leaf rectangle and the drag overlay resolve against.
 *
 * @param AppState appState The shell state handed to the leaf spaces.
 * @param WorkspaceLayoutController workspaceController The layout whose active workspace this shows.
 * @param AreaDragController dragController The corner-drag state resolved against this host's bounds.
 * @param Function onSplitterDragChange Called with true when a divider drag begins and false when it ends.
 * @param Modifier modifier The size the shell gives the host.
 */
@Composable
private fun ShellAreaHost(
	appState: AppState,
	workspaceController: WorkspaceLayoutController,
	dragController: AreaDragController,
	onSplitterDragChange: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier =
			modifier
				.onGloballyPositioned { coordinates ->
					dragController.contentCoords = coordinates
					dragController.refreshBounds()
				},
	) {
		val active = workspaceController.layout.activeWorkspace()
		dragController.currentRoot = active?.root

		DisposableEffect(active?.id) {
			onDispose { dragController.cancelDrag() }
		}

		if (active != null) {
			AreaTree(
				node = active.root,
				appState = appState,
				onNodeChange = { newRoot -> workspaceController.updateActiveRoot(newRoot) },
				onCommand = { command -> workspaceController.applyAreaCommand(command) },
				modifier = Modifier.padding(4.dp),
				onSplitterDragChange = onSplitterDragChange,
			)
		}

		AreaDragOverlay(controller = dragController, modifier = Modifier.fillMaxSize())
	}
}