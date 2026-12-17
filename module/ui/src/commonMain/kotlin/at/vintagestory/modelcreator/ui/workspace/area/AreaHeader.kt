package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.BelowAnchorPositionProvider
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.chip.DropdownChip
import at.vintagestory.modelcreator.ui.kit.menu.Menu
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.EditorIcon
import at.vintagestory.modelcreator.ui.theme.IconLayer
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import at.vintagestory.modelcreator.ui.workspace.spaceTitle

/** Header bar height, compact since every area carries one. */
private val AREA_HEADER_HEIGHT = 28.dp

/**
 * Builds a small stroked icon from its SVG path data for the area header's split controls.
 *
 * @param String pathData SVG path data for the glyph.
 * @return EditorIcon The drawable icon.
 */
private fun areaHeaderIcon(pathData: String): EditorIcon = EditorIcon(layers = listOf(IconLayer(path = PathParser().parsePathString(pathData).toPath())))

/** The split left/right glyph: an outer frame with a vertical divider. */
private val splitHorizontalIcon: EditorIcon = areaHeaderIcon("M4 5h16v14h-16z M12 5v14")

/** The split top/bottom glyph: an outer frame with a horizontal divider. */
private val splitVerticalIcon: EditorIcon = areaHeaderIcon("M4 5h16v14h-16z M4 12h16")

/**
 * The top strip of every leaf area: the space-switcher dropdown on the left and the split and close
 * controls on the right.  All structural edits emitted from here are [AreaCommand]s through [onCommand],
 * the single choke point the shell routes through the layout controller; the header never mutates the
 * tree itself.  Closing the workspace's only area is refused by the reducer, so the close control is
 * always present and the last leaf's close is a safe no-op.
 *
 * @param LeafArea area The area this header belongs to.
 * @param Function onCommand Sink for structural edits.
 * @param Modifier modifier The layout modifier.
 */
@Composable
fun AreaHeader(area: LeafArea, onCommand: (AreaCommand) -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val icons = LocalEditorIcons.current

	Surface(modifier = modifier.fillMaxWidth(), color = colors.headerBackground) {
		Row(
			modifier = Modifier.fillMaxWidth().height(AREA_HEADER_HEIGHT).padding(start = 6.dp, end = 4.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			AreaTypeDropdown(area = area, onCommand = onCommand)
			Spacer(modifier = Modifier.weight(1f))
			Row(
				horizontalArrangement = Arrangement.spacedBy(2.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				IconButton(
					icon = splitHorizontalIcon,
					onClick = { onCommand(AreaCommand.SplitArea(area.id, SplitOrientation.Horizontal)) },
					contentDescription = UiStrings.localized("workspace.area.splitHorizontal"),
					size = DpSize(20.dp, 20.dp),
					glyphSize = 14.dp,
				)
				IconButton(
					icon = splitVerticalIcon,
					onClick = { onCommand(AreaCommand.SplitArea(area.id, SplitOrientation.Vertical)) },
					contentDescription = UiStrings.localized("workspace.area.splitVertical"),
					size = DpSize(20.dp, 20.dp),
					glyphSize = 14.dp,
				)
				IconButton(
					icon = icons.close,
					onClick = { onCommand(AreaCommand.CloseArea(area.id)) },
					contentDescription = UiStrings.localized("workspace.area.close"),
					size = DpSize(20.dp, 20.dp),
					glyphSize = 14.dp,
				)
			}
		}
	}
}

/**
 * The space switcher, Blender-style: a [DropdownChip] menu of every [SpaceKind], whose choice emits a
 * SwitchSpace command.  The area keeps its id, so per-area state survives switching away and back.
 *
 * @param LeafArea area The area whose space is being chosen.
 * @param Function onCommand Sink for the SwitchSpace command.
 */
@Composable
private fun AreaTypeDropdown(area: LeafArea, onCommand: (AreaCommand) -> Unit) {
	val currentTitle = spaceTitle(area.space)
	var expanded by remember { mutableStateOf(false) }
	val items =
		SpaceKind.entries.map { kind ->
			MenuItem.Action(
				label = spaceTitle(kind),
				onSelect = { onCommand(AreaCommand.SwitchSpace(area.id, kind)) },
				checked = kind == area.space,
			)
		}

	DropdownChip(
		expanded = expanded,
		onExpandRequest = { expanded = true },
		contentDescription = currentTitle,
		label = currentTitle,
	) {
		Menu(
			items = items,
			onDismissRequest = { expanded = false },
			positionProvider = BelowAnchorPositionProvider,
		)
	}
}