package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * A coordination seam between an in-flight splitter drag and the editor shell's Escape precedence.
 *
 * A splitter drag keeps its session inside the dragged split container, which the shell cannot reach.
 * Without this seam Escape mid-drag would fall through to the shell's other Escape branches while the
 * user is merely resizing a panel.  Nested splits share one slot because one pointer means at most one
 * divider drag is in flight; owners clear the slot by identity so a sibling recomposition never blanks
 * the dragging container's callback.  Holds null whenever no divider drag is in flight.
 *
 * @property Function? cancel Cancels the in-flight divider drag, or null when none is in flight.
 */
class SplitterDragCancelController {
	/** The parked cancel callback for the single in-flight divider drag, or null. */
	var cancel: (() -> Unit)? by mutableStateOf(null)
}

/**
 * Supplies the [SplitterDragCancelController] the shell shares with the area tree beneath it.  Defaults
 * to a standalone instance so an area tree hosted without the shell still composes, with divider drags
 * that simply cannot be cancelled from the keyboard.
 */
val LocalSplitterDragCancel = staticCompositionLocalOf { SplitterDragCancelController() }