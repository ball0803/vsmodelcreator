package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The live viewport transform tool state remembered by the viewport surface.
 *
 * The active tool, hovered gizmo handle, and modal gesture latch are Compose snapshot state so the
 * toolbar, gizmo canvas, and HUD recompose as the pointer moves between tools and handles.
 */
@Stable
class ViewportToolState {
	/** The active viewport tool; defaults to Select. */
	var activeTool: ViewportTool by mutableStateOf(ViewportTool.Select)

	/** The gizmo handle currently under the pointer, or null when none is hovered. */
	var hoveredHandle: GizmoHandle? by mutableStateOf(null)

	/** The active modal transform or handle-drag gesture state. */
	val gesture: ViewportModalGestureState = ViewportModalGestureState()

	/** The most recent pointer position in viewport pixels, used to anchor keyboard-started modal transforms. */
	var lastPointer: ScreenPosition? = null

	/** Whether Shift was held on the latest pointer or modifier key event. */
	var fineModifier: Boolean = false

	/** Whether Ctrl was held on the latest pointer or modifier key event. */
	var snapModifier: Boolean = false

	/**
	 * Selects one tool and clears any stale hovered handle highlight.
	 *
	 * @param ViewportTool tool The tool to activate.
	 */
	fun selectTool(tool: ViewportTool) {
		activeTool = tool
		hoveredHandle = null
	}
}