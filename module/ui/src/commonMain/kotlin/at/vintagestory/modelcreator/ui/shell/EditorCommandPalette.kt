package at.vintagestory.modelcreator.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import at.vintagestory.modelcreator.ui.action.CommandPalette

/**
 * Hosts the command palette overlay, building its entries from the live menu definitions.
 *
 * @param AppState appState The shell state supplying menus, palette visibility, and actions.
 * @param Modifier modifier The modifier applied to the palette overlay.
 */
@Composable
fun EditorCommandPalette(appState: AppState, modifier: Modifier = Modifier) {
	val menus = rememberEditorMenuDefinitions(appState)
	val entries = paletteEntriesFor(menus)

	CommandPalette(
		entries = entries,
		onDismiss = { appState.closePalette() },
		onInvoke = { entry ->
			appState.closePalette()
			entry.onClick()
		},
		modifier = modifier,
	)
}