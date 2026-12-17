package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/*
 * The viewport overlay palette: the colors drawn over the model art for selection, mesh edit hints,
 * and placement warnings.  The bundled defaults match the Java and umamo values; callers can later
 * bind them to user settings through viewportOverlayColorsFromSettings without changing the overlay
 * composables.
 */

/**
 * The settings keys and bundled defaults for the viewport overlay colors, one #AARRGGBB hex string
 * each.  The defaults are the Kotlin-side fallback for a missing or unparseable value.
 */
internal object ViewportColorSettings {
	const val VERTEX_IDLE_KEY = "viewport.meshEdit.vertexIdle"
	const val VERTEX_SELECTED_KEY = "viewport.meshEdit.vertexSelected"
	const val VERTEX_ACTIVE_KEY = "viewport.meshEdit.vertexActive"
	const val VERTEX_OFFKEY_KEY = "viewport.meshEdit.vertexOffKey"
	const val EDGE_IDLE_KEY = "viewport.meshEdit.edgeIdle"
	const val EDGE_SELECTED_KEY = "viewport.meshEdit.edgeSelected"
	const val EDGE_ACTIVE_KEY = "viewport.meshEdit.edgeActive"
	const val EDGE_OFFKEY_KEY = "viewport.meshEdit.edgeOffKey"
	const val FACE_IDLE_KEY = "viewport.meshEdit.faceIdle"
	const val FACE_SELECTED_KEY = "viewport.meshEdit.faceSelected"
	const val FACE_ACTIVE_KEY = "viewport.meshEdit.faceActive"
	const val FACE_OFFKEY_KEY = "viewport.meshEdit.faceOffKey"
	const val WARNING_COLOR_KEY = "viewport.warningColor"
	const val PINNED_PLACEMENT_COLOR_KEY = "viewport.pinnedPlacementColor"
	const val SELECTION_HIGHLIGHT_KEY = "viewport.selectionHighlightColor"
	const val ACTIVE_SELECTION_HIGHLIGHT_KEY = "viewport.activeSelectionHighlightColor"

	const val VERTEX_IDLE_DEFAULT = "#FFFF00EC"
	const val VERTEX_SELECTED_DEFAULT = "#FFFF7A00"
	const val VERTEX_ACTIVE_DEFAULT = "#FF7DE400"
	const val VERTEX_OFFKEY_DEFAULT = "#66888888"
	const val EDGE_IDLE_DEFAULT = "#99000000"
	const val EDGE_SELECTED_DEFAULT = "#FFFF7A00"
	const val EDGE_ACTIVE_DEFAULT = "#FF7DE400"
	const val EDGE_OFFKEY_DEFAULT = "#44888888"
	const val FACE_IDLE_DEFAULT = "#22000000"
	const val FACE_SELECTED_DEFAULT = "#66FF7A00"
	const val FACE_ACTIVE_DEFAULT = "#FF7DE400"
	const val FACE_OFFKEY_DEFAULT = "#44888888"
	const val WARNING_COLOR_DEFAULT = "#FFFF5A5A"
	const val PINNED_PLACEMENT_COLOR_DEFAULT = "#FFB266FF"
	const val SELECTION_HIGHLIGHT_DEFAULT = "#FF338CFF"
	const val ACTIVE_SELECTION_HIGHLIGHT_DEFAULT = "#FF7DE400"
}

/**
 * The resolved viewport overlay palette, one Compose color per role.
 *
 * @property Color vertexIdle Unselected vertex dots.
 * @property Color vertexSelected Selected vertex dots.
 * @property Color vertexActive The active vertex dot.
 * @property Color vertexOffKey Vertex dots while the pose is between keys.
 * @property Color edgeIdle Unselected wireframe edges.
 * @property Color edgeSelected Selected wireframe edges.
 * @property Color edgeActive The active edge.
 * @property Color edgeOffKey Edges while the pose is between keys.
 * @property Color faceIdle Unselected face fills.
 * @property Color faceSelected Selected face fills.
 * @property Color faceActive The active face marker.
 * @property Color faceOffKey Face fills while the pose is between keys.
 * @property Color warning Placement warning affordance stroke.
 * @property Color pinnedPlacement Pinned placement island edges.
 * @property Color selectionHighlight The tint mixed over selected drawables.
 * @property Color activeSelectionHighlight The tint mixed over the active drawable.
 */
internal data class ViewportOverlayColors(
	val vertexIdle: Color,
	val vertexSelected: Color,
	val vertexActive: Color,
	val vertexOffKey: Color,
	val edgeIdle: Color,
	val edgeSelected: Color,
	val edgeActive: Color,
	val edgeOffKey: Color,
	val faceIdle: Color,
	val faceSelected: Color,
	val faceActive: Color,
	val faceOffKey: Color,
	val warning: Color,
	val pinnedPlacement: Color,
	val selectionHighlight: Color,
	val activeSelectionHighlight: Color,
)

/**
 * Parses a hex color string into a Compose color: eight digits are AARRGGBB, six digits are RRGGBB
 * with opaque alpha.  A leading '#' and surrounding whitespace are tolerated.
 *
 * @param String text The hex string to parse.
 * @return Color? The parsed color, or null when [text] is not a six- or eight-digit hex color.
 */
internal fun parseHexColor(text: String): Color? {
	val cleaned = text.trim().removePrefix("#")
	val isHex = cleaned.isNotEmpty() && cleaned.all { character -> character.isDigit() || character in 'a'..'f' || character in 'A'..'F' }

	if (!isHex) {
		return null
	}

	val packed = cleaned.toLongOrNull(16) ?: return null

	return when (cleaned.length) {
		8 -> {
			Color(packed and 0xFFFFFFFFL)
		}

		6 -> {
			Color(packed or 0xFF000000L)
		}

		else -> {
			null
		}
	}
}

/**
 * Parses a configured hex color, falling back to a bundled default when the text is absent or
 * malformed.
 *
 * @param String? hex The configured hex color, or null when unset.
 * @param String defaultHex The bundled default #AARRGGBB string.
 * @return Color The parsed color or the parsed default.
 */
internal fun parseHexColorOrDefault(hex: String?, defaultHex: String): Color {
	val parsed = hex?.let(::parseHexColor)

	if (parsed != null) {
		return parsed
	}

	return parseHexColor(defaultHex) ?: Color.Transparent
}

/**
 * Resolves the overlay palette from a settings lookup, falling back to the bundled defaults for a
 * missing or unparseable value.
 *
 * @param Function readSetting Returns the stored string for a settings key, or null when absent.
 * @return ViewportOverlayColors The resolved palette.
 */
internal fun viewportOverlayColorsFromSettings(readSetting: (String) -> String?): ViewportOverlayColors =
	ViewportOverlayColors(
		vertexIdle = parseHexColorOrDefault(readSetting(ViewportColorSettings.VERTEX_IDLE_KEY), ViewportColorSettings.VERTEX_IDLE_DEFAULT),
		vertexSelected =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.VERTEX_SELECTED_KEY),
				ViewportColorSettings.VERTEX_SELECTED_DEFAULT,
			),
		vertexActive =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.VERTEX_ACTIVE_KEY),
				ViewportColorSettings.VERTEX_ACTIVE_DEFAULT,
			),
		vertexOffKey =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.VERTEX_OFFKEY_KEY),
				ViewportColorSettings.VERTEX_OFFKEY_DEFAULT,
			),
		edgeIdle = parseHexColorOrDefault(readSetting(ViewportColorSettings.EDGE_IDLE_KEY), ViewportColorSettings.EDGE_IDLE_DEFAULT),
		edgeSelected =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.EDGE_SELECTED_KEY),
				ViewportColorSettings.EDGE_SELECTED_DEFAULT,
			),
		edgeActive =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.EDGE_ACTIVE_KEY),
				ViewportColorSettings.EDGE_ACTIVE_DEFAULT,
			),
		edgeOffKey =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.EDGE_OFFKEY_KEY),
				ViewportColorSettings.EDGE_OFFKEY_DEFAULT,
			),
		faceIdle = parseHexColorOrDefault(readSetting(ViewportColorSettings.FACE_IDLE_KEY), ViewportColorSettings.FACE_IDLE_DEFAULT),
		faceSelected =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.FACE_SELECTED_KEY),
				ViewportColorSettings.FACE_SELECTED_DEFAULT,
			),
		faceActive =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.FACE_ACTIVE_KEY),
				ViewportColorSettings.FACE_ACTIVE_DEFAULT,
			),
		faceOffKey =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.FACE_OFFKEY_KEY),
				ViewportColorSettings.FACE_OFFKEY_DEFAULT,
			),
		warning = parseHexColorOrDefault(readSetting(ViewportColorSettings.WARNING_COLOR_KEY), ViewportColorSettings.WARNING_COLOR_DEFAULT),
		pinnedPlacement =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.PINNED_PLACEMENT_COLOR_KEY),
				ViewportColorSettings.PINNED_PLACEMENT_COLOR_DEFAULT,
			),
		selectionHighlight =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.SELECTION_HIGHLIGHT_KEY),
				ViewportColorSettings.SELECTION_HIGHLIGHT_DEFAULT,
			),
		activeSelectionHighlight =
			parseHexColorOrDefault(
				readSetting(ViewportColorSettings.ACTIVE_SELECTION_HIGHLIGHT_KEY),
				ViewportColorSettings.ACTIVE_SELECTION_HIGHLIGHT_DEFAULT,
			),
	)

/**
 * Returns the bundled default viewport overlay palette.
 *
 * @return ViewportOverlayColors The default palette.
 */
internal fun defaultViewportOverlayColors(): ViewportOverlayColors = viewportOverlayColorsFromSettings { null }

/**
 * Resolves the default viewport overlay colors for the composition while settings-backed keys are
 * not yet exposed by the typed settings model.
 *
 * @return ViewportOverlayColors The current overlay palette.
 */
@Composable
internal fun rememberViewportOverlayColors(): ViewportOverlayColors = remember { defaultViewportOverlayColors() }

/**
 * Parses a selection-highlight hex color (#RRGGBB or #AARRGGBB, the # optional) into its three
 * zero-to-one sRGB components, falling back to the built-in highlight color when the string is
 * absent or malformed.  The alpha byte is ignored because the highlight mix has no alpha term.
 *
 * @param String? hex The configured hex color, or null when unset.
 * @return Triple The red, green, and blue components, each in the zero-to-one range.
 */
internal fun parseSelectionHighlightColor(hex: String?): Triple<Float, Float, Float> {
	val cleaned = (hex ?: ViewportColorSettings.SELECTION_HIGHLIGHT_DEFAULT).trim().removePrefix("#")
	val isHex = cleaned.isNotEmpty() && cleaned.all { character -> character.isDigit() || character in 'a'..'f' || character in 'A'..'F' }
	val packed =
		when {
			!isHex -> {
				null
			}

			cleaned.length == 6 -> {
				cleaned.toLongOrNull(16)
			}

			cleaned.length == 8 -> {
				cleaned.toLongOrNull(16)?.and(0xFFFFFF)
			}

			else -> {
				null
			}
		} ?: (ViewportColorSettings.SELECTION_HIGHLIGHT_DEFAULT.removePrefix("#").toLong(16) and 0xFFFFFF)

	return Triple(
		((packed shr 16) and 0xFF) / 255f,
		((packed shr 8) and 0xFF) / 255f,
		(packed and 0xFF) / 255f,
	)
}