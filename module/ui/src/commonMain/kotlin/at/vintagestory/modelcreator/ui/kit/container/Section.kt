package at.vintagestory.modelcreator.ui.kit.container

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon

/*
 * The kit's containers, which hold content they know nothing about: the section header row and the
 * collapsible section card (this file), the tab strip (Tabs.kt), and the strip that collapses what does not
 * fit into an overflow chip (OverflowRow.kt, over the pure packing in OverflowRowPacking.kt).
 */

/**
 * Draws the small disclosure chevron for a section header: right when collapsed, down when expanded.
 *
 * @param Boolean expanded Whether the section is open.
 * @param Color tint The glyph color.
 * @param Dp glyphSize The drawn glyph size.
 */
@Composable
private fun SectionChevron(expanded: Boolean, tint: Color, glyphSize: Dp) {
	val icons = LocalEditorIcons.current

	Canvas(modifier = Modifier.size(glyphSize)) {
		drawIcon(if (expanded) icons.chevronDown else icons.chevronRight, tint)
	}
}

/**
 * A disclosure row: a small chevron (right when collapsed, down when expanded) plus a label, the whole row
 * clickable to [onToggle], with a hover highlight.
 *
 * @param String label The section label.
 * @param Boolean expanded Whether the section is open.
 * @param Function onToggle Toggle callback.
 * @param Modifier modifier Layout modifier (e.g. a leading indent for a nested section).
 */
@Composable
fun SectionHeader(label: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()

	Row(
		modifier =
			modifier
				.fillMaxWidth()
				.height(22.dp)
				.background(if (hovered) colors.rowHover else Color.Transparent)
				// NOT focusable: a header can sit in chrome that leaves the composition on the next edit, and
				// Compose leaves focus null when the focused node is disposed - every keyboard shortcut then dies
				// until something focusable is clicked again.  The keyboard belongs to the shell root.
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, onClick = onToggle)
				.padding(horizontal = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		SectionChevron(expanded = expanded, tint = colors.text, glyphSize = 10.dp)
		Spacer(modifier = Modifier.width(5.dp))
		Text(text = label, style = LocalEditorTypography.current.labelMedium)
	}
}

/**
 * A collapsible section card: a [SectionHeader] over the section's rows, raised one step above the panel
 * it sits on unless a card floating over a work surface passes its own [fill] and [border].  The card
 * fills the width it is offered; a caller that sizes it itself does so through [modifier], which comes
 * first.
 *
 * @param String title The section heading.
 * @param Boolean expanded Whether the rows are shown.
 * @param Function onToggle Called when the header is clicked, to open or fold the section.
 * @param Modifier modifier Layout modifier.
 * @param Color fill The card's fill, or Unspecified for the raised panelThirdElevation.
 * @param Color border The card's hairline border, or Unspecified for the one paired with the raised fill.
 * @param Function content The section's rows, top to bottom.
 */
@Composable
fun SectionCard(
	title: String,
	expanded: Boolean,
	onToggle: () -> Unit,
	modifier: Modifier = Modifier,
	fill: Color = Color.Unspecified,
	border: Color = Color.Unspecified,
	content: @Composable ColumnScope.() -> Unit,
) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current

	Column(
		modifier =
			modifier
				.fillMaxWidth()
				.clip(shapes.medium)
				.background(fill.takeOrElse { colors.panelThirdElevation }, shape = shapes.medium)
				.border(width = 1.dp, color = border.takeOrElse { colors.panelThirdElevationBorder }, shape = shapes.medium),
	) {
		SectionHeader(label = title, expanded = expanded, onToggle = onToggle)

		if (expanded) {
			Column(
				modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
				// Breathing room between separate rows so filled controls do not touch; a stacked group's own
				// 1.dp seam is internal, so stacked groups stay tight.
				verticalArrangement = Arrangement.spacedBy(4.dp),
				content = content,
			)
		}
	}
}