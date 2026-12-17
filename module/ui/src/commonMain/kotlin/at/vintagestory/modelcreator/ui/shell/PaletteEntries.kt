package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.ui.action.PaletteEntry

/**
 * Flattens the shell menu definitions into palette entries, carrying each menu title as the entry's
 * section heading and each action leaf with its shortcut, enabled state, and click callback.
 *
 * @param List<MenuDefinition> menus The menu definitions in bar order.
 * @return List<PaletteEntry> The flattened palette entries in menu order.
 */
fun paletteEntriesFor(menus: List<MenuDefinition>): List<PaletteEntry> {
	val entries = ArrayList<PaletteEntry>()

	for (menu in menus) {
		collectPaletteEntries(menu.title, menu.entries, entries)
	}

	return entries
}

/**
 * Appends the action leaves of one menu entry list to the palette list, recursing into submenus.
 *
 * @param String section The top-level menu title used as the section heading.
 * @param List<MenuEntry> menuEntries The entries to flatten.
 * @param MutableList<PaletteEntry> target The list receiving the flattened actions.
 */
private fun collectPaletteEntries(section: String, menuEntries: List<MenuEntry>, target: MutableList<PaletteEntry>) {
	for (entry in menuEntries) {
		when (entry) {
			MenuEntry.Separator -> {
				continue
			}

			is MenuEntry.Submenu -> {
				collectPaletteEntries(section, entry.entries, target)
			}

			is MenuEntry.Action -> {
				val id = entry.commandId?.value ?: "menu.$section.${entry.label}"

				target +=
					PaletteEntry(
						id = id,
						label = entry.label,
						section = section,
						shortcut = entry.chordLabel,
						enabled = entry.enabled,
						onClick = entry.onClick,
					)
			}
		}
	}
}