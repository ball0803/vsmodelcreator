package at.vintagestory.modelcreator.ui.kit

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/*
 * The editor design system kit: small, flat, hover-driven widgets on Compose Foundation, with no
 * Material.  Names are unprefixed and read the theme tokens (LocalEditorUiColors / LocalEditorTypography /
 * LocalEditorShapes) directly.  There is no ripple - interaction feedback is hover-highlight throughout.
 *
 * This package root holds the primitives the rest of the kit is built on - text, surface, tooltip,
 * scrollbar, progress bar, stacked shapes, click gestures, resize drags, thumbnails, file drops, icon
 * slots, and popup placement - and imports none of the subpackages.
 */

/**
 * Renders text.  Wraps Foundation's [BasicText] with the kit's type scale and color: the [style] defaults
 * to the body style, and the color resolves to [color] -> the style's own color -> the theme's text color.
 *
 * @param String text The text to render.
 * @param Modifier modifier Layout modifier.
 * @param TextStyle style The text style (defaults to the body scale).
 * @param Color color Explicit color, or Unspecified to inherit from the style/theme.
 * @param TextAlign? textAlign Optional horizontal alignment override.
 * @param Int maxLines Maximum line count before truncation.
 * @param TextOverflow overflow How overflowing text is handled.
 * @param Function? onTextLayout Called with the measured layout result, or null to skip it.
 */
@Composable
fun Text(
	text: String,
	modifier: Modifier = Modifier,
	style: TextStyle = LocalEditorTypography.current.bodyMedium,
	color: Color = Color.Unspecified,
	textAlign: TextAlign? = null,
	maxLines: Int = Int.MAX_VALUE,
	overflow: TextOverflow = TextOverflow.Clip,
	onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
	val resolvedColor = color.takeOrElse { style.color.takeOrElse { LocalEditorUiColors.current.text } }
	val resolvedStyle = style.copy(color = resolvedColor, textAlign = textAlign ?: style.textAlign)

	BasicText(
		text = text,
		modifier = modifier,
		style = resolvedStyle,
		onTextLayout = onTextLayout,
		maxLines = maxLines,
		overflow = overflow,
	)
}