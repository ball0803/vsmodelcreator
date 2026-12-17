package at.vintagestory.modelcreator.ui.kit.menu

import at.vintagestory.modelcreator.ui.theme.EditorIcon

/**
 * One entry in a [Menu]: a clickable action, a nested submenu, a separator, or a section heading.  This
 * is a data model, not a Compose slot DSL, so one renderer draws every menu identically.
 *
 * The label is a plain String because menus mix localized chrome ("Open") with user data (a recent-file
 * name, an element name) that has no catalog entry; the call site resolves the chrome and supplies the
 * data.  An [Action] carries an onSelect lambda rather than a command id because not every item is
 * command-bound; command binding layers on top (commandMenuItem, beside the command registry).
 */
sealed interface MenuItem {
	/**
	 * A selectable row: an optional leading [icon], the [label], an optional [shortcut] accelerator
	 * right-aligned, running [onSelect] on click.  A disabled row renders dimmed and ignores clicks.  A
	 * non-null [checked] makes the row a toggle entry: the leading check column shows a tick when true and
	 * stays blank when false.
	 *
	 * @property String label The display text (already-resolved chrome or user data).
	 * @property Function onSelect Invoked when the row is chosen.
	 * @property String? shortcut The right-aligned accelerator hint (e.g. "Ctrl+O"), or null for none.
	 * @property Boolean enabled Whether the row is interactive.
	 * @property EditorIcon? icon The leading glyph, or null for a text-only row.
	 * @property Boolean? checked Whether this is a checkable toggle and its state, or null for a plain action.
	 */
	data class Action(
		val label: String,
		val onSelect: () -> Unit,
		val shortcut: String? = null,
		val enabled: Boolean = true,
		val icon: EditorIcon? = null,
		val checked: Boolean? = null,
	) : MenuItem

	/**
	 * A row that opens a nested flyout of [items], marked with a trailing arrow.  On desktop the flyout
	 * opens on hover; on a touch screen (no hover) it opens on tap.  A disabled submenu cannot open.
	 *
	 * @property String label The display text.
	 * @property List<MenuItem> items The submenu entries.
	 * @property Boolean enabled Whether the submenu can be opened.
	 */
	data class Submenu(
		val label: String,
		val items: List<MenuItem>,
		val enabled: Boolean = true,
	) : MenuItem

	/** A horizontal rule separating groups of rows. */
	data object Separator : MenuItem

	/**
	 * A muted caption over the rows that follow it - a file name over its layers, a group's title over
	 * its entries.  Inert: it neither hovers nor clicks nor dismisses, and it ignores the icon column the
	 * action rows share.  One line, ellipsized, because a heading naming a document object can be
	 * arbitrarily long and must not widen the menu the rows beneath it are sized for.
	 *
	 * @property String label The heading text.
	 */
	data class Heading(
		val label: String,
	) : MenuItem
}

/**
 * One top-level menu-bar entry: a [label] (File, Help, ...) that opens a [Menu] dropped beneath it.
 *
 * The entries are built each time the menu opens rather than held, because the bar stays composed for the
 * whole session while what its rows read - whether there is anything to undo, whether the document can be
 * saved - changes under it without recomposing it.  [items] is plain code, so localized labels are resolved
 * in composition beforehand and captured.
 *
 * @property String label The menu-bar label.
 * @property Function items Builds the menu opened beneath the label; called as it opens.
 */
data class TopLevelMenu(
	val label: String,
	val items: () -> List<MenuItem>,
)