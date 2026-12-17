package at.vintagestory.modelcreator.ui.action

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.EditorIcon
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon

/** A row's glyph size inside the palette list. */
private val PALETTE_ICON_SIZE = 16.dp

/** The gap between a palette row's glyph slot and its label. */
private val PALETTE_ICON_LABEL_GAP = 8.dp

/** The palette card's maximum list height before the results scroll. */
private val PALETTE_LIST_MAX_HEIGHT = 360.dp

/**
 * One invokable entry in the command palette: a menu leaf or command row flattened with its section
 * heading, shortcut label, enabled state, and invocation callback.
 *
 * @property String id The command's dotted id, or a synthetic stable id for a menu-only action.
 * @property String label The user-visible label.
 * @property String section The menu heading the action came from.
 * @property String? shortcut The formatted shortcut label, or null when unbound.
 * @property Boolean enabled Whether the entry can be invoked.
 * @property EditorIcon? icon The optional leading glyph, or null for a text-only row.
 * @property Function onClick Invoked when the entry is chosen.
 */
data class PaletteEntry(
	val id: String,
	val label: String,
	val section: String,
	val shortcut: String? = null,
	val enabled: Boolean = true,
	val icon: EditorIcon? = null,
	val onClick: () -> Unit,
)

/**
 * The searchable command overlay: a scrim over the shell with a search field and a filtered list of
 * palette entries, each shown with its glyph and bound shortcut and invokable by click or by keyboard.
 *
 * It is keyboard-first: Up/Down move the highlight, Enter invokes it, and Escape or a scrim click
 * dismisses.  The shell yields every non-Escape key to this overlay while it is open.
 *
 * @param List<PaletteEntry> entries The entries to list, in menu order.
 * @param Function onDismiss Called to close the palette without invoking.
 * @param Function onInvoke Called with the chosen entry.
 * @param Modifier modifier The modifier applied to the overlay root.
 */
@Composable
fun CommandPalette(
	entries: List<PaletteEntry>,
	onDismiss: () -> Unit,
	onInvoke: (PaletteEntry) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val shapes = LocalEditorShapes.current
	var query by remember { mutableStateOf("") }
	var selectedIndex by remember { mutableStateOf(0) }
	val searchFocus = remember { FocusRequester() }
	val listState = rememberLazyListState()
	val filtered =
		if (query.isBlank()) {
			entries
		} else {
			rankCommandMatches(entries, query, labelOf = { entry -> entry.label }, idOf = { entry -> entry.id })
		}
	val safeIndex = selectedIndex.coerceIn(0, maxOf(0, filtered.size - 1))

	LaunchedEffect(query) {
		selectedIndex = 0
	}

	LaunchedEffect(Unit) {
		searchFocus.requestFocus()
	}

	LaunchedEffect(safeIndex) {
		if (filtered.isNotEmpty()) {
			listState.scrollToItem(safeIndex)
		}
	}

	Box(
		modifier =
			modifier
				.fillMaxSize()
				.background(colors.overlayScrim)
				.pointerInput(Unit) { detectTapGestures { onDismiss() } },
		contentAlignment = Alignment.TopCenter,
	) {
		Surface(
			modifier =
				Modifier
					.padding(top = 80.dp)
					.width(480.dp)
					.pointerInput(Unit) { detectTapGestures {} }
					.onPreviewKeyEvent { event ->
						if (event.type != KeyEventType.KeyDown) {
							false
						} else {
							when (event.key) {
								Key.DirectionDown -> {
									if (filtered.isNotEmpty()) {
										selectedIndex = (safeIndex + 1) % filtered.size
									}

									true
								}

								Key.DirectionUp -> {
									if (filtered.isNotEmpty()) {
										selectedIndex = (safeIndex - 1 + filtered.size) % filtered.size
									}

									true
								}

								Key.Enter, Key.NumPadEnter -> {
									filtered.getOrNull(safeIndex)?.takeIf { entry -> entry.enabled }?.let { entry -> onInvoke(entry) }

									true
								}

								Key.Escape -> {
									onDismiss()

									true
								}

								else -> {
									false
								}
							}
						}
					},
			color = colors.menuBackground,
			shape = shapes.medium,
			border = BorderStroke(1.dp, colors.panelBorder),
			shadowElevation = 8.dp,
		) {
			Column(modifier = Modifier.fillMaxWidth()) {
				TextField(
					value = query,
					onValueChange = { newQuery -> query = newQuery },
					modifier = Modifier.fillMaxWidth().focusRequester(searchFocus).padding(8.dp),
					placeholder = UiStrings.localized("palette.placeholder"),
				)

				if (filtered.isEmpty()) {
					Text(
						text = UiStrings.localized("palette.empty"),
						style = typography.bodySmall,
						color = colors.textMuted,
						modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
					)
				} else {
					LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = PALETTE_LIST_MAX_HEIGHT)) {
						itemsIndexed(filtered) { index, entry ->
							val previousSection = filtered.getOrNull(index - 1)?.section

							Column(modifier = Modifier.fillMaxWidth()) {
								if (entry.section != previousSection) {
									Text(
										text = entry.section,
										style = typography.labelSmall,
										color = colors.textMuted,
										modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
									)
								}

								PaletteRow(
									entry = entry,
									selected = index == safeIndex,
									onInvoke = onInvoke,
								)
							}
						}
					}
				}
			}
		}
	}
}

/**
 * One selectable command row inside the palette.
 *
 * @param PaletteEntry entry The command entry to draw.
 * @param Boolean selected Whether this row is the keyboard-highlighted result.
 * @param Function onInvoke Called with the entry when the row is clicked.
 */
@Composable
private fun PaletteRow(entry: PaletteEntry, selected: Boolean, onInvoke: (PaletteEntry) -> Unit) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val shapes = LocalEditorShapes.current
	val interaction = remember { MutableInteractionSource() }
	val rowColor =
		when {
			!entry.enabled -> {
				colors.textDisabled
			}

			selected -> {
				colors.selectionText
			}

			else -> {
				colors.text
			}
		}

	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.padding(horizontal = 4.dp, vertical = 2.dp)
				.background(if (selected) colors.selection else Color.Transparent, shape = shapes.small)
				.clickable(
					interactionSource = interaction,
					indication = null,
					enabled = entry.enabled,
					onClick = { onInvoke(entry) },
				).padding(horizontal = 6.dp, vertical = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Canvas(modifier = Modifier.size(PALETTE_ICON_SIZE)) {
			entry.icon?.let { icon -> drawIcon(icon, rowColor) }
		}
		Spacer(modifier = Modifier.width(PALETTE_ICON_LABEL_GAP))
		Text(
			text = entry.label,
			style = typography.bodyMedium,
			color = rowColor,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f),
		)
		entry.shortcut?.let { shortcut ->
			Text(
				text = shortcut,
				style = typography.bodySmall,
				color = if (selected) colors.selectionText else colors.textMuted,
			)
		}
	}
}