package at.vintagestory.modelcreator.ui.kit.chip

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.theme.EditorIcon
import at.vintagestory.modelcreator.ui.theme.IconLayer
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

// Tabler "filter" (24x24 viewport, stroked): the funnel marking a filter chip until a panel supplies its own.
private val filterFunnelIcon: EditorIcon =
	EditorIcon(
		layers =
			listOf(
				IconLayer(
					path =
						PathParser()
							.parsePathString("M4 4h16v2.172a2 2 0 0 1 -.586 1.414l-4.414 4.414v7l-6 2v-8.5l-4.48 -4.928a2 2 0 0 1 -.52 -1.345v-2.227")
							.toPath(),
				),
			),
	)

/**
 * A header filter dropdown: the shared [PopupChip] wearing a funnel, holding a panel of view toggles.
 * The panel stays open while toggling, so several filters can be flipped in one visit, and the open
 * state stays inside the chip - a panel adds a filter menu by supplying only its toggle rows.
 *
 * @param String contentDescription The accessible label for the chip (the face is icon-only).
 * @param Modifier modifier The layout modifier.
 * @param EditorIcon icon The chip's leading glyph; the funnel by default.
 * @param Boolean enabled When false the chip dims and clicks are inert.
 * @param Function content The toggle rows, stacked in the popup panel.
 */
@Composable
fun FilterPopupChip(
	contentDescription: String,
	modifier: Modifier = Modifier,
	icon: EditorIcon = filterFunnelIcon,
	enabled: Boolean = true,
	content: @Composable ColumnScope.() -> Unit,
) {
	PopupChip(
		contentDescription = contentDescription,
		modifier = modifier,
		icon = icon,
		enabled = enabled,
		content = content,
	)
}

/**
 * A muted caption heading one group of rows inside a [FilterPopupChip] panel.  Extracted so every
 * filter panel's section headings share one type style and inset.  One line, ellipsized: a heading
 * that names a document object (an artwork file) can be arbitrarily long, and it must not widen or
 * wrap the panel the rows beneath it are sized for.
 *
 * @param String text The heading text.
 * @param Modifier modifier The layout modifier.
 */
@Composable
fun FilterSectionLabel(text: String, modifier: Modifier = Modifier) {
	Text(
		text = text,
		style = LocalEditorTypography.current.labelSmall,
		color = LocalEditorUiColors.current.textMuted,
		maxLines = 1,
		overflow = TextOverflow.Ellipsis,
		modifier = modifier.padding(horizontal = 8.dp, vertical = 2.dp),
	)
}