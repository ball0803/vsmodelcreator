package at.vintagestory.modelcreator.ui.shell

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import at.vintagestory.modelcreator.ui.kit.field.ScrubCancelController
import at.vintagestory.modelcreator.ui.kit.menu.MenuBarController
import at.vintagestory.modelcreator.ui.kit.textentry.InlineEditController
import at.vintagestory.modelcreator.ui.rowdrag.RowDragCancelController
import at.vintagestory.modelcreator.ui.workspace.area.AreaDragController
import at.vintagestory.modelcreator.ui.workspace.area.SplitterDragCancelController

/**
 * Routes one shell-root preview key event through the modal precedence ladder before it reaches the
 * app shortcut keymap: an in-flight splitter or area corner drag cancels first, an open menu closes on
 * Escape, the palette owns Escape (and yields other keys to its search field), a dialog owns Escape and
 * swallows app shortcuts, an in-flight scrub or inline edit claims Escape, and an in-flight row drag
 * cancels on Escape.
 *
 * @param KeyEvent event The Compose key event seen by the root preview handler.
 * @param AppState appState The shell state owning the palette, dialog, and shortcut keymap.
 * @param MenuBarController menuBarController The shared menu-bar close seam.
 * @param InlineEditController inlineEditController The shared inline-editor cancel seam.
 * @param ScrubCancelController scrubCancel The shared number-field scrub cancel seam.
 * @param RowDragCancelController rowDragCancel The shared row-drag cancel seam.
 * @param Boolean paletteOpen Whether the command palette overlay is open.
 * @param Boolean dialogOpen Whether a modal dialog is open.
 * @param AreaDragController? areaDragController The area corner-drag controller whose in-flight drag
 *   claims Escape, or null when no shell area controller is provided.
 * @param SplitterDragCancelController? splitterDragCancel The divider-drag cancel seam whose in-flight
 *   drag claims Escape, or null when no shell seam is provided.
 * @return Boolean True when the ladder consumed the key event.
 */
internal fun handleShellRootKeyEvent(
	event: KeyEvent,
	appState: AppState,
	menuBarController: MenuBarController,
	inlineEditController: InlineEditController,
	scrubCancel: ScrubCancelController,
	rowDragCancel: RowDragCancelController,
	paletteOpen: Boolean,
	dialogOpen: Boolean,
	areaDragController: AreaDragController? = null,
	splitterDragCancel: SplitterDragCancelController? = null,
): Boolean {
	val isEscapeDown = event.type == KeyEventType.KeyDown && event.key == Key.Escape
	val cancelSplitterDrag = splitterDragCancel?.cancel

	if (isEscapeDown && cancelSplitterDrag != null) {
		cancelSplitterDrag()

		return true
	}

	if (isEscapeDown && areaDragController?.isDragging == true) {
		areaDragController.cancelDrag()

		return true
	}

	val closeOpenMenu = menuBarController.closeOpenMenu

	if (closeOpenMenu != null) {
		if (isEscapeDown) {
			closeOpenMenu()

			return true
		}

		return false
	}

	if (paletteOpen) {
		if (isEscapeDown) {
			appState.closePalette()

			return true
		}

		return false
	}

	if (dialogOpen) {
		if (isEscapeDown) {
			val cancelScrub = scrubCancel.cancel

			if (cancelScrub != null) {
				cancelScrub()

				return true
			}

			val cancelInlineEdit = inlineEditController.cancel

			if (cancelInlineEdit != null) {
				cancelInlineEdit()

				return true
			}

			appState.dismissDialog()

			return true
		}

		return false
	}

	val cancelScrub = scrubCancel.cancel

	if (isEscapeDown && cancelScrub != null) {
		cancelScrub()

		return true
	}

	val cancelInlineEdit = inlineEditController.cancel

	if (cancelInlineEdit != null) {
		if (isEscapeDown) {
			cancelInlineEdit()

			return true
		}

		return false
	}

	val cancelRowDrag = rowDragCancel.cancel

	if (isEscapeDown && cancelRowDrag != null) {
		cancelRowDrag()

		return true
	}

	return appState.handleKeyEvent(event)
}