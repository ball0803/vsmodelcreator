package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.ui.graphics.Color
import at.vintagestory.modelcreator.render.RgbaColor
import at.vintagestory.modelcreator.render.ViewportPalette
import at.vintagestory.modelcreator.ui.theme.EditorUiColors

/**
 * Converts one Compose theme color into the renderer's neutral color type.
 *
 * @return RgbaColor The equivalent renderer color.
 */
internal fun Color.toRgbaColor(): RgbaColor = RgbaColor(red, green, blue, alpha)

/**
 * Builds the renderer palette from the active editor theme tokens and the viewport overlay palette.
 *
 * The canvas background, grid, compass, drop bands, and HUD-adjacent text colors come from the
 * theme tokens; selection and hover tints come from the overlay palette so they stay legible over
 * the model art.  The three grid tiers blend the theme tokens toward text and the caution accent so
 * every scheme gets visible, distinct boundaries, centers, and subdivisions.
 *
 * @param EditorUiColors colors The active theme token palette.
 * @param ViewportOverlayColors overlayColors The resolved viewport overlay palette.
 * @return ViewportPalette The palette passed to the renderer.
 */
internal fun viewportPaletteFrom(colors: EditorUiColors, overlayColors: ViewportOverlayColors): ViewportPalette {
	val darkCanvas = colors.viewportGridBackground.red < 0.5f
	val blockLine = blendColors(colors.viewportGridLineMajor, colors.text, 0.6f)
	val centerBlend = if (darkCanvas) 0.1f else 0.35f
	val centerLine = blendColors(colors.signalCaution, colors.text, centerBlend)
	val subdivisionLine = blendColors(colors.viewportGridLineMinor, colors.text, 0.25f)
	val axisX = if (darkCanvas) RgbaColor(1f, 0.36f, 0.36f, 1f) else RgbaColor(0.78f, 0.12f, 0.12f, 1f)
	val axisY = if (darkCanvas) RgbaColor(0.49f, 1f, 0.49f, 1f) else RgbaColor(0.08f, 0.48f, 0.08f, 1f)
	val axisZ = if (darkCanvas) RgbaColor(0.48f, 0.61f, 1f, 1f) else RgbaColor(0.12f, 0.25f, 0.78f, 1f)

	return ViewportPalette(
		gridBackground = colors.viewportGridBackground.toRgbaColor(),
		gridBlockLine = blockLine,
		gridCenterLine = centerLine,
		gridSubdivisionLine = subdivisionLine,
		gridLineMajor = colors.viewportGridLineMajor.toRgbaColor(),
		gridLineMinor = colors.viewportGridLineMinor.toRgbaColor(),
		gridLineOutline = colors.guideLine.toRgbaColor(),
		guideLine = colors.guideLine.toRgbaColor(),
		compassLine = colors.guideLine.toRgbaColor(),
		compassArrow = colors.accent.toRgbaColor(),
		compassLabel = colors.text.toRgbaColor(),
		sceneLabel = colors.textMuted.toRgbaColor(),
		entityLabel = colors.textMuted.toRgbaColor(),
		dropZoneFill = colors.dropZoneFill.toRgbaColor(),
		dropZoneEmphasis = colors.dropZoneEmphasis.toRgbaColor(),
		dropZoneText = colors.viewportBadgeText.toRgbaColor(),
		dropZoneTextMuted = colors.textMuted.toRgbaColor(),
		selectionOutline = overlayColors.selectionHighlight.toRgbaColor(),
		selectionMarquee = colors.viewportMarquee.toRgbaColor(),
		selectionContrast = colors.viewportMarqueeContrast.toRgbaColor(),
		hoveredElement = overlayColors.vertexSelected.toRgbaColor(),
		hoveredFace = overlayColors.faceSelected.toRgbaColor(),
		hoveredVertex = overlayColors.vertexActive.toRgbaColor(),
		originMarker = colors.textMuted.toRgbaColor(),
		axisX = axisX,
		axisY = axisY,
		axisZ = axisZ,
		attachmentPoint = colors.signalGood.toRgbaColor(),
		attachmentAxisX = colors.signalBad.toRgbaColor(),
		attachmentAxisY = colors.signalGood.toRgbaColor(),
		attachmentAxisZ = colors.accent.toRgbaColor(),
	)
}

/**
 * Blends two theme colors into an opaque renderer color.
 *
 * @param Color first The starting color.
 * @param Color second The destination color.
 * @param Float amount The blend fraction from zero to one.
 * @return RgbaColor The blended renderer color.
 */
private fun blendColors(first: Color, second: Color, amount: Float): RgbaColor =
	RgbaColor(
		r = first.red + (second.red - first.red) * amount,
		g = first.green + (second.green - first.green) * amount,
		b = first.blue + (second.blue - first.blue) * amount,
		alpha = 1f,
	)