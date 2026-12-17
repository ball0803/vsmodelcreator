package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.dragResizes
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.roundToInt

/** The draggable thickness of the shell's sidebar splitter. */
private val SPLITTER_THICKNESS = 4.dp

/**
 * Draws the draggable vertical splitter between the viewport and the right sidebar, resizing the
 * sidebar through the kit's resize-drag modifier and persisting its width through the shell setting.
 *
 * @param AppState appState The shell state supplying the right bar width setting.
 * @param Modifier modifier The modifier applied to the splitter bar.
 * @param Dp minWidth The smallest sidebar width the drag allows.
 * @param Dp maxWidth The largest sidebar width the drag allows.
 */
@Composable
fun EditorSidebarSplitter(
	appState: AppState,
	modifier: Modifier = Modifier,
	minWidth: Dp = 160.dp,
	maxWidth: Dp = 520.dp,
) {
	val settings by appState.settings.collectAsState()
	val colors = LocalEditorUiColors.current

	Box(
		modifier =
			modifier
				.width(SPLITTER_THICKNESS)
				.fillMaxHeight()
				.background(colors.divider)
				.dragResizes(
					size = { settings.rightBarWidth.dp },
					min = minWidth,
					max = maxWidth,
					orientation = Orientation.Horizontal,
					hoverIcon = PointerIcon.Hand,
					onResize = { width -> appState.setRightBarWidth(width.value.roundToInt()) },
					growsBackward = true,
				),
	)
}