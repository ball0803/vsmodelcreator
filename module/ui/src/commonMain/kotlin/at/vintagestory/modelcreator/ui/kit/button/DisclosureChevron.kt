package at.vintagestory.modelcreator.ui.kit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.IconSlot
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons

/**
 * The expand / collapse chevron every tree in the app draws: a down glyph while open, a right glyph while
 * closed, named for the action a click performs.  Shared so the art and the label stay in one place.
 *
 * The default label matters more than it looks: a disclosure row's visible text names the section but never
 * says whether it is open, so the chevron's accessible name is the only place that state is exposed.  The
 * caller supplies the localized label; the tooltip is off by default because the chevron always sits
 * beside its own readable label, and a hover card repeating on-screen text is noise.  A caller with a
 * genuinely icon-only chevron passes [hoverLabel].
 *
 * @param Boolean expanded Whether the section is open (down glyph) or closed (right glyph).
 * @param Color tint The glyph color, resolved by the caller against its own row state.
 * @param String contentDescription The accessible name, supplied by the caller from the string catalog.
 * @param Modifier modifier Applied to the glyph's box, so a caller's toggle gesture covers it.
 * @param Dp glyphSize The drawn chevron size; the hit box matches it.
 * @param String hoverLabel The tooltip text; blank (the default) attaches none.
 */
@Composable
fun DisclosureChevron(
	expanded: Boolean,
	tint: Color,
	contentDescription: String,
	modifier: Modifier = Modifier,
	glyphSize: Dp = 12.dp,
	hoverLabel: String = "",
) {
	val icons = LocalEditorIcons.current

	IconSlot(
		icon = if (expanded) icons.chevronDown else icons.chevronRight,
		contentDescription = contentDescription,
		tint = tint,
		modifier = modifier,
		slotSize = DpSize(glyphSize, glyphSize),
		glyphSize = glyphSize,
		hoverLabel = hoverLabel,
	)
}