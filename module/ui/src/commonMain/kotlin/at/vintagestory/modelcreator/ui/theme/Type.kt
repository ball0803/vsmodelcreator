package at.vintagestory.modelcreator.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import vsmodelcreator.ui.generated.resources.Res
import vsmodelcreator.ui.generated.resources.inter_regular

/*
 * The custom type scale.  The 15 role names mirror the familiar scale (displayLarge ... labelSmall) so
 * call sites only swap the accessor (MaterialTheme.typography.X -> LocalEditorTypography.current.X).
 * Inter Regular for Latin text, bundled as a Compose resource under the SIL Open Font License 1.1
 * (upstream: https://github.com/rsms/inter; see https://raw.githubusercontent.com/rsms/inter/v4.1/LICENSE.txt).
 * Heavier weights synthesize from Regular.
 */

/**
 * The fallback UI font family, used outside a composition that can load the bundled Inter resource.
 */
val EditorFontFamily: FontFamily = FontFamily.Default

/**
 * The UI font family: the bundled Inter Regular resource.
 *
 * @return FontFamily The Inter family.
 */
@Composable
fun rememberEditorFontFamily(): FontFamily = FontFamily(Font(Res.font.inter_regular, FontWeight.Normal))

/**
 * The role-named text styles.  Same 15 roles as the familiar scale, so migrating a call site is a one-token
 * change.
 */
data class EditorTypography(
	val displayLarge: TextStyle,
	val displayMedium: TextStyle,
	val displaySmall: TextStyle,
	val headlineLarge: TextStyle,
	val headlineMedium: TextStyle,
	val headlineSmall: TextStyle,
	val titleLarge: TextStyle,
	val titleMedium: TextStyle,
	val titleSmall: TextStyle,
	val bodyLarge: TextStyle,
	val bodyMedium: TextStyle,
	val bodySmall: TextStyle,
	val labelLarge: TextStyle,
	val labelMedium: TextStyle,
	val labelSmall: TextStyle,
)

/**
 * Builds the type scale on [family].  Pure (no composition), so it backs both the composable
 * [editorTypography] and the [LocalEditorTypography] fallback.  Sizes mirror the conventional scale;
 * titles and labels use Medium (synthesized from the bundled Regular).
 *
 * @param FontFamily family The family to apply to every style.
 * @return EditorTypography The built scale.
 */
fun editorTypography(family: FontFamily): EditorTypography {
	/**
	 * Builds one text style of the scale, in the given family.
	 *
	 * @param Int sizeSp The font size, in sp.
	 * @param Int lineSp The line height, in sp.
	 * @param FontWeight weight The font weight.
	 * @return TextStyle The style.
	 */
	fun style(sizeSp: Int, lineSp: Int, weight: FontWeight = FontWeight.Normal): TextStyle =
		TextStyle(fontFamily = family, fontSize = sizeSp.sp, lineHeight = lineSp.sp, fontWeight = weight)

	return EditorTypography(
		displayLarge = style(57, 64),
		displayMedium = style(45, 52),
		displaySmall = style(36, 44),
		headlineLarge = style(32, 40),
		headlineMedium = style(28, 36),
		headlineSmall = style(24, 32),
		titleLarge = style(22, 28),
		titleMedium = style(16, 24, FontWeight.Medium),
		titleSmall = style(14, 20, FontWeight.Medium),
		bodyLarge = style(16, 24),
		bodyMedium = style(14, 20),
		bodySmall = style(12, 16),
		labelLarge = style(14, 20, FontWeight.Medium),
		labelMedium = style(12, 16, FontWeight.Medium),
		labelSmall = style(11, 16, FontWeight.Medium),
	)
}

/**
 * The type scale bound to the bundled Inter family.
 *
 * @return EditorTypography The scale [EditorTheme] provides.
 */
@Composable
fun editorTypography(): EditorTypography = editorTypography(rememberEditorFontFamily())

/** The active type scale (defaults to the system family; [EditorTheme] provides the Inter scale). */
val LocalEditorTypography = staticCompositionLocalOf { editorTypography(FontFamily.Default) }