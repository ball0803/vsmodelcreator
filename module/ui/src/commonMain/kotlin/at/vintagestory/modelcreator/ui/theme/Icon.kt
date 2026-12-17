package at.vintagestory.modelcreator.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

/**
 * How an icon's path is painted.  Bundling this with the path lets call sites draw an icon without
 * restating fill-versus-stroke or the stroke weight every time.
 */
sealed interface IconStyle {
	/** Paint the path as a solid filled shape (glyph-style icons). */
	data object Filled : IconStyle

	/**
	 * Paint the path as a stroked outline (line icons).  Caps and joins are always rounded to match the
	 * source set, so only the line weight varies.
	 *
	 * @param Float strokeWidth Line weight in the icon's own viewport units.
	 */
	data class Outlined(val strokeWidth: Float = 2f) : IconStyle
}

/**
 * One paint layer of an icon: a parsed path, how it is painted, and its opacity relative to the tint
 * color the caller draws with.  A layer may instead carry its own color for genuinely multi-color art,
 * overriding the caller tint for that layer only; theme-following icons leave it null.
 *
 * @param Path path The parsed vector outline.
 * @param IconStyle style Fill-versus-stroke descriptor used when drawing.
 * @param Float opacity The layer's opacity multiplier over the paint color (1 = full strength).
 * @param Color? color The layer's own paint color, or null to take the caller's tint.
 */
data class IconLayer(
	val path: Path,
	val style: IconStyle = IconStyle.Outlined(),
	val opacity: Float = 1f,
	val color: Color? = null,
)

/**
 * A single themed vector icon: its paint layers in draw order and the square viewport their coordinates
 * are authored in.
 *
 * @param List<IconLayer> layers The paint layers, drawn first to last.
 * @param Float viewportSize Edge length of the square coordinate box the paths are authored in.
 */
data class EditorIcon(
	val layers: List<IconLayer>,
	val viewportSize: Float = 24f,
)

/** The bundled subset of editor chrome icons, each a fully described [EditorIcon]. */
data class EditorIcons(
	val chevronUp: EditorIcon,
	val chevronDown: EditorIcon,
	val chevronLeft: EditorIcon,
	val chevronRight: EditorIcon,
	val close: EditorIcon,
	val plus: EditorIcon,
	val minus: EditorIcon,
	val search: EditorIcon,
	val eye: EditorIcon,
	val eyeOff: EditorIcon,
	val dots: EditorIcon,
	val copy: EditorIcon,
	val play: EditorIcon,
	val pause: EditorIcon,
	val previous: EditorIcon,
	val next: EditorIcon,
	val refresh: EditorIcon,
	val folder: EditorIcon,
	val folderPlus: EditorIcon,
	val cube: EditorIcon,
	val expandAll: EditorIcon,
	val collapseAll: EditorIcon,
	val file: EditorIcon,
	val save: EditorIcon,
	val check: EditorIcon,
	val select: EditorIcon,
	val move: EditorIcon,
	val rotate: EditorIcon,
	val scale: EditorIcon,
	val hand: EditorIcon,
)

/**
 * Builds a stroked icon from its SVG path data.  The bundled icons share a 24x24 viewport and a 2-unit round
 * stroke, so this captures those defaults in one place.
 *
 * @param String pathData SVG "d" attribute contents; may hold several "M..." subpaths.
 * @return EditorIcon The icon ready to draw.
 */
private fun simpleIcon(pathData: String): EditorIcon = EditorIcon(layers = listOf(IconLayer(path = PathParser().parsePathString(pathData).toPath())))

/** The bundled chrome icons. */
val editorIcons =
	EditorIcons(
		// Chevron up (24x24, stroked).
		chevronUp = simpleIcon("M6 15l6 -6l6 6"),
		// Chevron down (24x24, stroked).
		chevronDown = simpleIcon("M6 9l6 6l6 -6"),
		// Chevron left (24x24, stroked).
		chevronLeft = simpleIcon("M15 6l-6 6l6 6"),
		// Chevron right (24x24, stroked).
		chevronRight = simpleIcon("M9 6l6 6l-6 6"),
		// Close (24x24, stroked).
		close = simpleIcon("M18 6l-12 12 M6 6l12 12"),
		// Plus (24x24, stroked).
		plus = simpleIcon("M12 5l0 14 M5 12l14 0"),
		// Minus (24x24, stroked).
		minus = simpleIcon("M5 12l14 0"),
		// Search (24x24, stroked).
		search = simpleIcon("M3 10a7 7 0 1 0 14 0a7 7 0 1 0 -14 0 M21 21l-6 -6"),
		// Eye visible (24x24, stroked).
		eye = simpleIcon("M10 12a2 2 0 1 0 4 0a2 2 0 0 0 -4 0 M21 12c-2.4 4 -5.4 6 -9 6c-3.6 0 -6.6 -2 -9 -6c2.4 -4 5.4 -6 9 -6c3.6 0 6.6 2 9 6"),
		// Eye hidden (24x24, stroked).
		eyeOff = simpleIcon("M10.585 10.587a2 2 0 0 0 2.829 2.828 M16.681 16.673a8.717 8.717 0 0 1 -4.681 1.327c-3.6 0 -6.6 -2 -9 -6c1.272 -2.12 2.712 -3.678 4.32 -4.674m2.86 -1.146a9.055 9.055 0 0 1 1.82 -.18c3.6 0 6.6 2 9 6c-.666 1.11 -1.379 2.067 -2.138 2.87 M3 3l18 18"),
		// More dots (24x24, stroked).
		dots = simpleIcon("M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0 M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0 M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0"),
		// Copy (24x24, stroked).
		copy = simpleIcon("M7 9.667a2.667 2.667 0 0 1 2.667 -2.667h8.666a2.667 2.667 0 0 1 2.667 2.667v8.666a2.667 2.667 0 0 1 -2.667 2.667h-8.666a2.667 2.667 0 0 1 -2.667 -2.667l0 -8.66 M4.012 16.737a2.005 2.005 0 0 1 -1.012 -1.737v-10c0 -1.1 .9 -2 2 -2h10c.75 0 1.158 .385 1.5 1"),
		// Play (24x24, stroked).
		play = simpleIcon("M7 4v16l13 -8z"),
		// Pause (24x24, stroked).
		pause = simpleIcon("M6 5m0 1a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1z M15 5m0 1a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1z"),
		// Previous / skip backward (24x24, stroked).
		previous = simpleIcon("M20 5l-10 7l10 7v-14z M5 5l0 14"),
		// Next / skip forward (24x24, stroked).
		next = simpleIcon("M4 5l10 7l-10 7v-14z M19 5l0 14"),
		// Refresh (24x24, stroked).
		refresh = simpleIcon("M20 11a8.1 8.1 0 0 0 -15.5 -2m-.5 -4v4h4 M4 13a8.1 8.1 0 0 0 15.5 2m.5 4v-4h-4"),
		// Folder (24x24, stroked).
		folder = simpleIcon("M5 4h4l3 3h7a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-11a2 2 0 0 1 2 -2"),
		// Folder with plus (24x24, stroked).
		folderPlus = simpleIcon("M5 4h4l3 3h7a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-11a2 2 0 0 1 2 -2 M12 11l0 5 M9.5 13.5l5 0"),
		// Cube / layer element (24x24, stroked).
		cube = simpleIcon("M12 3l8 4.5l0 9l-8 4.5l-8 -4.5l0 -9z M4 7.5l8 4.5l8 -4.5 M12 12l0 9"),
		// Expand all branches (24x24, stroked).
		expandAll = simpleIcon("M7 4l5 5l5 -5 M7 20l5 -5l5 5"),
		// Collapse all branches (24x24, stroked).
		collapseAll = simpleIcon("M7 9l5 -5l5 5 M7 15l5 5l5 -5"),
		// File (24x24, stroked).
		file = simpleIcon("M14 3v4a1 1 0 0 0 1 1h4 M17 21h-10a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2h7l5 5v11a2 2 0 0 1 -2 2z"),
		// Save / floppy (24x24, stroked).
		save = simpleIcon("M6 4h10l4 4v10a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2 M10 14a2 2 0 1 0 4 0a2 2 0 1 0 -4 0 M14 4l0 4l-6 0l0 -4"),
		// Check (24x24, stroked).
		check = simpleIcon("M5 12l5 5l10 -10"),
		// Select cursor arrow (24x24, stroked).
		select = simpleIcon("M5 3l14 8l-6 1.5l-3 6z"),
		// Move four-way arrows (24x24, stroked).
		move = simpleIcon("M12 3l0 18 M3 12l18 0 M12 3l-3 3 M12 3l3 3 M12 21l-3 -3 M12 21l3 -3 M3 12l3 -3 M3 12l3 3 M21 12l-3 -3 M21 12l-3 3"),
		// Rotate circular arrow (24x24, stroked).
		rotate = simpleIcon("M20 12a8 8 0 1 1 -2.34 -5.66 M20 4l0 5l-5 0"),
		// Scale diagonal arrows with corner cubes (24x24, stroked).
		scale = simpleIcon("M4 20l16 -16 M4 20l0 -5 M4 20l5 0 M20 4l0 5 M20 4l-5 0 M4 4l5 0l0 5l-5 0z M20 20l-5 0l0 -5l5 0z"),
		// Open hand pan tool (24x24, stroked).
		hand = simpleIcon("M8 13v-8.5a1.5 1.5 0 0 1 3 0v7.5 M11 11v-9a1.5 1.5 0 0 1 3 0v9 M14 11v-8a1.5 1.5 0 0 1 3 0v10 M17 11v-5a1.5 1.5 0 0 1 3 0v8a8 8 0 0 1 -8 8h-1.5a6 6 0 0 1 -4.24 -1.76l-2.5 -2.5a1.5 1.5 0 0 1 2.12 -2.12l1.12 1.12"),
	)

/** The active icon set (defaults to [editorIcons]; a theme may override it later). */
val LocalEditorIcons = staticCompositionLocalOf { editorIcons }

/**
 * Draws [icon] scaled about the origin to fill the current square [DrawScope], painting its layers in
 * order with each layer's style and opacity.  The caller supplies one tint; a two-tone icon's muted layer
 * derives from it via the layer opacity, so both tones follow the theme without a second color.
 *
 * @param EditorIcon icon The icon to paint.
 * @param Color color The paint color (icons are monochrome and tinted by the caller).
 */
fun DrawScope.drawIcon(icon: EditorIcon, color: Color) {
	// The paths live in a square viewport; scale it about the origin so it fills the (square) canvas.
	val drawScale = size.minDimension / icon.viewportSize

	withTransform({ scale(scaleX = drawScale, scaleY = drawScale, pivot = Offset.Zero) }) {
		for (layer in icon.layers) {
			val drawStyle =
				when (val style = layer.style) {
					IconStyle.Filled -> {
						Fill
					}

					is IconStyle.Outlined -> {
						Stroke(
							width = style.strokeWidth,
							cap = StrokeCap.Round,
							join = StrokeJoin.Round,
						)
					}
				}

			drawPath(path = layer.path, color = layer.color ?: color, alpha = layer.opacity, style = drawStyle)
		}
	}
}