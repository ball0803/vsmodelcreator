package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.kit.menu.TopLevelMenu
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.kit.menu.MenuBar as KitMenuBar

/**
 * Renders the seven-menu shell menu bar through the kit in-window menu bar, mapping the shell's
 * [MenuEntry] model onto kit [MenuItem] rows.
 *
 * @param AppState appState The shell state supplying menus, commands, and settings.
 * @param Modifier modifier The modifier applied to the menu bar.
 */
@Composable
fun EditorMenuBar(appState: AppState, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val definitions = rememberEditorMenuDefinitions(appState)
	val menus =
		definitions.map { definition ->
			TopLevelMenu(
				label = definition.title,
				items = { definition.entries.map(::toKitMenuItem) },
			)
		}

	Surface(modifier = modifier.fillMaxWidth(), color = colors.menuBackground) {
		Column(modifier = Modifier.fillMaxWidth()) {
			KitMenuBar(
				menus = menus,
				modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
			)
			Divider()
		}
	}
}

/**
 * Maps one shell menu entry to its kit menu item representation.
 *
 * @param MenuEntry entry The shell menu entry to convert.
 * @return MenuItem The kit menu item.
 */
private fun toKitMenuItem(entry: MenuEntry): MenuItem =
	when (entry) {
		MenuEntry.Separator -> {
			MenuItem.Separator
		}

		is MenuEntry.Submenu -> {
			MenuItem.Submenu(
				label = entry.label,
				items = entry.entries.map(::toKitMenuItem),
			)
		}

		is MenuEntry.Action -> {
			MenuItem.Action(
				label = entry.label,
				onSelect = entry.onClick,
				shortcut = entry.chordLabel,
				enabled = entry.enabled,
				checked = entry.checked,
			)
		}
	}