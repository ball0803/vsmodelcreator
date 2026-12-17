package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.edit.EditorState
import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.shell.AppState

/**
 * Builds the viewport right-click context menu from the live editor state.
 *
 * The menu groups viewport tools, element operations, and view toggles, with tool rows and view toggles
 * showing their current checked state and element operations enabled only when an element is selected.
 *
 * @param AppState appState The shell state owning the session, settings, and viewport reset action.
 * @param ViewportToolState toolState The viewport tool state the tool rows read and update.
 * @param EditorState editorState The current editing state supplying selection and texture-rendering view flags.
 * @param Settings settings The current settings snapshot supplying the grid switch.
 * @param Function onResetView Called when the Reset View row is chosen.
 * @return List<MenuItem> The menu entries in display order.
 */
fun viewportContextMenuItems(
	appState: AppState,
	toolState: ViewportToolState,
	editorState: EditorState,
	settings: Settings,
	onResetView: () -> Unit,
): List<MenuItem> {
	val hasSelection = editorState.selection.selectedElementId != null
	val items = mutableListOf<MenuItem>()

	for (tool in ViewportTool.entries.filter { entry -> entry != ViewportTool.Hand }) {
		items.add(
			MenuItem.Action(
				label = ViewportToolStrings.toolTitle(tool),
				shortcut = ViewportToolStrings.toolShortcut(tool),
				checked = toolState.activeTool == tool,
				onSelect = {
					toolState.selectTool(tool)
				},
			),
		)
	}

	items.add(MenuItem.Separator)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuAddCube,
			onSelect = {
				appState.addCubeElement()
			},
		),
	)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuDuplicateElement,
			enabled = hasSelection,
			onSelect = {
				appState.session.duplicateSelectedElement()
			},
		),
	)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuDeleteElement,
			enabled = hasSelection,
			onSelect = {
				appState.session.removeSelectedElement()
			},
		),
	)
	items.add(MenuItem.Separator)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuToggleGrid,
			checked = settings.showGrid,
			onSelect = {
				appState.setShowGrid(!settings.showGrid)
			},
		),
	)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuShowTextures,
			checked = editorState.view.textureRenderingEnabled,
			onSelect = {
				appState.session.toggleTextureRendering()
			},
		),
	)
	items.add(
		MenuItem.Action(
			label = ViewportToolStrings.menuResetView,
			onSelect = onResetView,
		),
	)

	return items
}