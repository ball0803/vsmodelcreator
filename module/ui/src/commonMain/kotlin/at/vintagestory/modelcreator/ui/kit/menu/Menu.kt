package at.vintagestory.modelcreator.ui.kit.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.LocalPopupDismissOwned
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon
import kotlinx.coroutines.delay
import kotlin.math.max

/*
 * The kit's menus: the popup menu and its rows (this file), the item model (MenuItem.kt), the in-window
 * menu bar (MenuBar.kt), and the right-click wrapper with its platform gesture (ContextMenu.kt).  Where a
 * popup sits is decided at the kit root (PopupPlacement.kt), so a widget that only positions a popup
 * imports nothing from here.
 */

/** How long the pointer may be off both a submenu row and its flyout before the flyout closes. */
private const val SUBMENU_CLOSE_GRACE_MS = 180L

/** The guaranteed gap between a row's label and its trailing shortcut or submenu arrow. */
private val ROW_TRAILING_GAP = 24.dp

/** Edge length of a row's leading icon, matching the kit's other 16.dp Canvas icons. */
private val MENU_ICON_SIZE = 16.dp

/** Edge length of a row's trailing submenu arrow. */
private val MENU_ARROW_SIZE = 12.dp

/** The gap between a check column and the icon column beside it. */
private val MENU_CHECK_LABEL_GAP = 4.dp

/**
 * The breathing room kept between a menu and the window edge.  A menu grows to the window minus this and
 * only then scrolls, so a long-but-fitting list shows in full rather than being cut off.
 */
private val MENU_WINDOW_MARGIN = 16.dp

/** The shortest a menu is ever capped to, so a tiny window still shows a usable strip of rows. */
private val MENU_MIN_HEIGHT = 96.dp

/** The cap used when a menu is measured unbounded (no window height to subtract from). */
private val MENU_FALLBACK_MAX_HEIGHT = 360.dp

/** The gap between a row's leading icon (or its reserved slot) and the label. */
private val MENU_ICON_LABEL_GAP = 8.dp

/**
 * A popup menu rendered from a [MenuItem] list - the one menu surface used across the menu bar, context
 * menus, and every picker.  Hosted in a [Popup] so it escapes its parent's bounds; renders
 * [MenuItem.Submenu] entries as nested flyouts.
 *
 * @param List<MenuItem> items The entries to render.
 * @param Function onDismissRequest Called to close the whole menu tree (outside click / Esc / selection).
 * @param PopupPositionProvider positionProvider Where the popup is placed relative to its anchor.
 * @param Modifier modifier Modifier for the menu's content column.
 * @param Boolean focusable Whether this popup owns focus and the dismiss - true for a root menu, false
 *   for a nested submenu flyout (only one popup in the tree may be focusable, or they fight over focus).
 *   Defaults to yielding whenever an enclosing popup already owns it (see [LocalPopupDismissOwned]).
 */
@Composable
fun Menu(
	items: List<MenuItem>,
	onDismissRequest: () -> Unit,
	positionProvider: PopupPositionProvider,
	modifier: Modifier = Modifier,
	focusable: Boolean = !LocalPopupDismissOwned.current,
) {
	Popup(
		popupPositionProvider = positionProvider,
		onDismissRequest = onDismissRequest,
		properties = PopupProperties(focusable = focusable),
	) {
		MenuPanel(items = items, dismissRoot = onDismissRequest, modifier = modifier)
	}
}

/**
 * The styled column of rows inside a [Menu]'s popup, showing at most one submenu flyout per level.  When
 * any action row in this panel carries an icon, every row reserves the icon slot so all labels share one
 * column (Blender-style); each flyout is its own panel, so the decision never leaks across nesting levels.
 * A checkable action adds a leading check column across the panel in the same way.
 *
 * @param List<MenuItem> items The entries to render.
 * @param Function dismissRoot Closes the entire menu tree.
 * @param Modifier modifier Modifier for the column.
 * @param List<MutableInteractionSource> enclosingFlyoutHovers The hover sources of the flyouts this panel
 *   sits inside, empty for a root menu.  Each flyout this panel opens reports its hover to them too.
 */
@Composable
private fun MenuPanel(
	items: List<MenuItem>,
	dismissRoot: () -> Unit,
	modifier: Modifier = Modifier,
	enclosingFlyoutHovers: List<MutableInteractionSource> = emptyList(),
) {
	val colors = LocalEditorUiColors.current
	var openSubmenuIndex by remember { mutableStateOf<Int?>(null) }
	val reserveIconSlot = items.any { menuEntry -> menuEntry is MenuItem.Action && menuEntry.icon != null }
	val reserveCheckSlot = items.any { menuEntry -> menuEntry is MenuItem.Action && menuEntry.checked != null }
	val scrollState = rememberScrollState()

	Surface(color = colors.menuBackground, shape = LocalEditorShapes.current.medium) {
		Column {
			// A popup is measured against the window, so its incoming max height IS the window height: cap the
			// rows to that minus a margin and only then scroll.  A long-but-fitting menu shows in full instead
			// of being cut off at an arbitrary constant.
			BoxWithConstraints {
				val available = this@BoxWithConstraints.maxHeight
				val windowCap =
					if (available == Dp.Infinity) {
						MENU_FALLBACK_MAX_HEIGHT
					} else {
						(available - MENU_WINDOW_MARGIN).coerceAtLeast(MENU_MIN_HEIGHT)
					}

				Box {
					// The cap and the scroll ride on an OUTER column so the row column below keeps measuring its
					// own IntrinsicSize.Max width - intrinsics are asked of that node, never through the
					// scrolling one.
					Column(modifier = Modifier.heightIn(max = windowCap).verticalScroll(scrollState)) {
						Column(modifier = modifier.width(IntrinsicSize.Max).padding(vertical = 2.dp)) {
							items.forEachIndexed { index, item ->
								when (item) {
									is MenuItem.Action -> {
										MenuActionRow(
											item = item,
											reserveIconSlot = reserveIconSlot,
											reserveCheckSlot = reserveCheckSlot,
											onClick = {
												item.onSelect()
												dismissRoot()
											},
										)
									}

									is MenuItem.Separator -> {
										MenuSeparatorRow()
									}

									is MenuItem.Heading -> {
										MenuHeadingRow(item)
									}

									is MenuItem.Submenu -> {
										MenuSubmenuRow(
											item = item,
											reserveIconSlot = reserveIconSlot,
											reserveCheckSlot = reserveCheckSlot,
											expanded = openSubmenuIndex == index,
											onRequestOpen = { openSubmenuIndex = index },
											onRequestClose = {
												if (openSubmenuIndex == index) {
													openSubmenuIndex = null
												}
											},
											dismissRoot = dismissRoot,
											enclosingFlyoutHovers = enclosingFlyoutHovers,
										)
									}
								}
							}
						}
					}

					// matchParentSize keeps the scrollbar a pure overlay: it fills its own box rather than the
					// popup's window-sized constraints, so it cannot inflate the menu to full height.
					Box(modifier = Modifier.matchParentSize()) {
						VerticalScrollbarOverlay(scrollState)
					}
				}
			}
		}
	}
}

/**
 * A section heading: a muted caption over the rows that follow it, inert and outside the icon and check
 * columns.
 *
 * @param MenuItem.Heading item The heading entry.
 */
@Composable
private fun MenuHeadingRow(item: MenuItem.Heading) {
	Text(
		text = item.label,
		style = LocalEditorTypography.current.labelSmall,
		color = LocalEditorUiColors.current.textMuted,
		maxLines = 1,
		overflow = TextOverflow.Ellipsis,
		modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
	)
}

/**
 * One selectable menu row: an optional check box, an optional leading icon, the label, and an optional
 * shortcut hint right-aligned.  A disabled row is dimmed (icon included) and neither hovers nor clicks.
 * An icon-less row in a panel that reserves the slot indents its label to the shared column.
 *
 * @param MenuItem.Action item The row to render.
 * @param Boolean reserveIconSlot Whether icon-less rows indent to the panel's shared label column.
 * @param Boolean reserveCheckSlot Whether every action row carries the panel's leading check column.
 * @param Function onClick Invoked when an enabled row is chosen.
 */
@Composable
private fun MenuActionRow(item: MenuItem.Action, reserveIconSlot: Boolean, reserveCheckSlot: Boolean, onClick: () -> Unit) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val icons = LocalEditorIcons.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val rowModifier =
		if (item.enabled) {
			Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
		} else {
			Modifier
		}
	val contentColor = if (item.enabled) colors.text else colors.textDisabled

	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.padding(horizontal = 4.dp, vertical = 1.dp)
				.then(rowModifier)
				.background(
					when {
						hovered && item.enabled -> {
							colors.rowHover
						}

						else -> {
							Color.Transparent
						}
					},
					shape = LocalEditorShapes.current.small,
				).padding(horizontal = 4.dp, vertical = 2.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		if (reserveCheckSlot) {
			Box(modifier = Modifier.size(MENU_ICON_SIZE), contentAlignment = Alignment.Center) {
				if (item.checked == true) {
					Canvas(modifier = Modifier.size(MENU_ICON_SIZE)) {
						drawIcon(icons.check, contentColor)
					}
				}
			}
			Spacer(modifier = Modifier.width(MENU_CHECK_LABEL_GAP))
		}

		if (item.icon != null) {
			Canvas(modifier = Modifier.size(MENU_ICON_SIZE)) {
				drawIcon(item.icon, contentColor)
			}
			Spacer(modifier = Modifier.width(MENU_ICON_LABEL_GAP))
		} else if (reserveIconSlot) {
			Spacer(modifier = Modifier.width(MENU_ICON_SIZE + MENU_ICON_LABEL_GAP))
		}

		// One line, ellipsized, and the row's slack is the label's: a fixed-width menu must never wrap a
		// long name, and the shortcut stays at the row's end.  A hugging menu is as wide as its widest row,
		// so its labels never ellipsize.
		Text(
			text = item.label,
			style = typography.labelMedium,
			color = contentColor,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f),
		)

		if (item.shortcut != null) {
			Spacer(modifier = Modifier.width(ROW_TRAILING_GAP))
			Text(text = item.shortcut, style = typography.labelSmall, color = colors.textMuted, maxLines = 1)
		}
	}
}

/** A separator rule between groups of rows, inset so it does not touch the menu's rounded corners. */
@Composable
private fun MenuSeparatorRow() {
	Divider(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = LocalEditorUiColors.current.guideLine)
}

/**
 * A submenu row: label, a trailing arrow, and a nested flyout that opens to its right on hover (desktop)
 * or tap (touch).  The flyout popup is non-focusable so the focusable root menu stays the sole owner of
 * the outside-click / Esc dismiss for the whole tree.
 *
 * @param MenuItem.Submenu item The submenu row.
 * @param Boolean reserveIconSlot Whether this row indents its label to the panel's shared icon column.
 * @param Boolean reserveCheckSlot Whether this row indents its label to the panel's check column.
 * @param Boolean expanded Whether this row's flyout is currently shown.
 * @param Function onRequestOpen Asks the panel to open this row's flyout (closing any sibling's).
 * @param Function onRequestClose Asks the panel to close this row's flyout.
 * @param Function dismissRoot Closes the entire menu tree (forwarded to the flyout).
 * @param List<MutableInteractionSource> enclosingFlyoutHovers The hover sources of the flyouts this row
 *   sits inside, which this row's flyout also reports its hover to.
 */
@Composable
private fun MenuSubmenuRow(
	item: MenuItem.Submenu,
	reserveIconSlot: Boolean,
	reserveCheckSlot: Boolean,
	expanded: Boolean,
	onRequestOpen: () -> Unit,
	onRequestClose: () -> Unit,
	dismissRoot: () -> Unit,
	enclosingFlyoutHovers: List<MutableInteractionSource>,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val icons = LocalEditorIcons.current
	val rowInteraction = remember { MutableInteractionSource() }
	val rowHovered by rowInteraction.collectIsHoveredAsState()
	val flyoutInteraction = remember { MutableInteractionSource() }
	val flyoutHovered by flyoutInteraction.collectIsHoveredAsState()
	val contentColor = if (item.enabled) colors.text else colors.textDisabled

	// Open on hover (desktop only - touch never reports hover, so the row's clickable carries that there).
	LaunchedEffect(rowHovered) {
		if (rowHovered && item.enabled) {
			onRequestOpen()
		}
	}
	// Close after a grace once neither the row nor the flyout is hovered, re-checking after the delay so a
	// diagonal move from the row across the gap onto the flyout keeps it open.
	LaunchedEffect(rowHovered, flyoutHovered) {
		if (!rowHovered && !flyoutHovered) {
			delay(SUBMENU_CLOSE_GRACE_MS)

			if (!rowHovered && !flyoutHovered) {
				onRequestClose()
			}
		}
	}

	// clickable feeds hover into rowInteraction (so rowHovered tracks the desktop pointer) and toggles the
	// flyout on tap (the touch path, where hover never fires).
	val rowModifier =
		if (item.enabled) {
			Modifier.clickable(indication = null, interactionSource = rowInteraction) {
				if (expanded) {
					onRequestClose()
				} else {
					onRequestOpen()
				}
			}
		} else {
			Modifier
		}

	Box {
		Row(
			modifier =
				Modifier
					.fillMaxWidth()
					.padding(horizontal = 4.dp, vertical = 1.dp)
					.then(rowModifier)
					.background(
						when {
							(rowHovered || expanded) && item.enabled -> {
								colors.rowHover
							}

							else -> {
								Color.Transparent
							}
						},
						shape = LocalEditorShapes.current.small,
					).padding(horizontal = 4.dp, vertical = 2.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			if (reserveCheckSlot) {
				Spacer(modifier = Modifier.width(MENU_ICON_SIZE + MENU_CHECK_LABEL_GAP))
			}

			if (reserveIconSlot) {
				Spacer(modifier = Modifier.width(MENU_ICON_SIZE + MENU_ICON_LABEL_GAP))
			}

			Text(
				text = item.label,
				style = typography.labelMedium,
				color = contentColor,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.weight(1f),
			)
			Spacer(modifier = Modifier.width(ROW_TRAILING_GAP))
			Canvas(modifier = Modifier.size(MENU_ARROW_SIZE)) {
				drawIcon(icons.chevronRight, colors.textMuted)
			}
		}

		if (expanded) {
			// A nested flyout is its own popup, outside its parent flyout's bounds, so the parent alone never
			// sees the pointer resting on it.  Each flyout therefore reports hover to every enclosing flyout as
			// well as its own, and a pointer anywhere down the chain holds each ancestor open.
			val flyoutHovers = enclosingFlyoutHovers + flyoutInteraction

			Popup(
				popupPositionProvider = SubmenuPositionProvider,
				onDismissRequest = dismissRoot,
				properties = PopupProperties(focusable = false),
			) {
				Box(modifier = flyoutHovers.fold<MutableInteractionSource, Modifier>(Modifier) { chain, source -> chain.hoverable(source) }) {
					MenuPanel(items = item.items, dismissRoot = dismissRoot, enclosingFlyoutHovers = flyoutHovers)
				}
			}
		}
	}
}

/**
 * Positions a submenu flyout flush to the right of its parent row, aligned with the row's top, flipping
 * to the row's left when a right-side flyout would overflow the window, and clamping the top so a tall
 * flyout near the window bottom stays on screen.
 */
private object SubmenuPositionProvider : PopupPositionProvider {
	/**
	 * Computes the flyout's top-left, preferring the parent row's right edge and flipping left on overflow.
	 *
	 * @param IntRect anchorBounds The parent row's bounds in the window.
	 * @param IntSize windowSize The host window size.
	 * @param LayoutDirection layoutDirection The layout direction (unused by the right-or-left placement).
	 * @param IntSize popupContentSize The measured flyout size.
	 * @return IntOffset The flyout's top-left.
	 */
	override fun calculatePosition(
		anchorBounds: IntRect,
		windowSize: IntSize,
		layoutDirection: LayoutDirection,
		popupContentSize: IntSize,
	): IntOffset {
		val fitsRight = anchorBounds.right + popupContentSize.width <= windowSize.width
		val left =
			if (fitsRight) {
				anchorBounds.right
			} else {
				max(0, anchorBounds.left - popupContentSize.width)
			}
		val top = anchorBounds.top.coerceIn(0, max(0, windowSize.height - popupContentSize.height))

		return IntOffset(left, top)
	}
}