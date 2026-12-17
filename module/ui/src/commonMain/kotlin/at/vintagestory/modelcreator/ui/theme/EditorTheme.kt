// Compatibility shim over the editor design system: the old token names remain available to panels that
// have not migrated to EditorUiColors yet, and ModelCreatorTheme delegates to EditorTheme so both
// palettes stay in lockstep.
package at.vintagestory.modelcreator.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The legacy palette used by the foundation-only shell widgets.
 *
 * @property Color background The window background.
 * @property Color panel The ordinary panel surface.
 * @property Color panelAlt The alternate panel and field surface.
 * @property Color border The divider and outline color.
 * @property Color text The primary text color.
 * @property Color mutedText The secondary text and placeholder color.
 * @property Color accent The selection and focus accent.
 * @property Color onAccent The text drawn on the accent color.
 * @property Color danger The validation error color.
 * @property Color menuBackground The menu bar and popup surface.
 * @property Color menuHighlight The hovered menu row background.
 */
@Immutable
data class EditorColors(
	val background: Color,
	val panel: Color,
	val panelAlt: Color,
	val border: Color,
	val text: Color,
	val mutedText: Color,
	val accent: Color,
	val onAccent: Color,
	val danger: Color,
	val menuBackground: Color,
	val menuHighlight: Color,
)

/**
 * Maps the design-system palette onto the legacy token names.
 *
 * @return EditorColors The legacy palette carrying the same resolved scheme.
 */
fun EditorUiColors.toEditorColors(): EditorColors =
	EditorColors(
		background = windowBackground,
		panel = panelBackground,
		panelAlt = controlBackground,
		border = panelBorder,
		text = text,
		mutedText = textMuted,
		accent = accent,
		onAccent = accentText,
		danger = signalBad,
		menuBackground = menuBackground,
		menuHighlight = rowHover,
	)

/** The legacy light palette derived from [editorLightColors]. */
val LightEditorColors: EditorColors = editorLightColors.toEditorColors()

/** The legacy dark palette derived from [editorDarkColors]. */
val DarkEditorColors: EditorColors = editorDarkColors.toEditorColors()

/** The active legacy palette supplied down the composition. */
val LocalEditorColors = staticCompositionLocalOf { LightEditorColors }

/**
 * Wraps a composition in the selected palette and paints its background, delegating to [EditorTheme].
 *
 * @param Boolean darkMode Whether the dark palette is active.
 * @param Modifier modifier The modifier applied to the themed root box.
 * @param Function content The content drawn in the theme.
 */
@Composable
fun ModelCreatorTheme(
	darkMode: Boolean,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val mode = if (darkMode) "dark" else "light"

	EditorTheme(mode = mode, modifier = modifier, content = content)
}