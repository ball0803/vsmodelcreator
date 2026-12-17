package at.vintagestory.modelcreator.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import at.vintagestory.modelcreator.settings.Settings

/** The built-in fallback for the UI theme mode: "dark" | "light" | "system". */
private const val DEFAULT_THEME_MODE = "dark"

/**
 * The active theme mode ("dark" | "light" | "system") for the composition.  A static local with a sensible
 * default, so [EditorTheme] is safe to use even where settings are never provided (a preview, or a subtree
 * mounted outside the settings scope) - it simply renders the default mode there.
 */
val LocalThemeMode = staticCompositionLocalOf { DEFAULT_THEME_MODE }

/**
 * Resolves whether a theme mode picks the dark scheme.
 *
 * @param String mode The theme mode ("dark", "light", or "system").
 * @param Boolean systemIsDark Whether the operating system reports a dark appearance.
 * @return Boolean True when the dark palette should be used.
 */
internal fun editorUsesDarkScheme(mode: String, systemIsDark: Boolean): Boolean =
	when (mode) {
		"light" -> {
			false
		}

		"system" -> {
			systemIsDark
		}

		else -> {
			true
		}
	}

/**
 * The editor theme: resolves the palette (dark or light per [mode]) and provides the custom design
 * tokens - [LocalEditorUiColors], [LocalEditorTypography], [LocalEditorShapes], and the legacy
 * [LocalEditorColors] mapping - to the subtree, painting the window background.  There is no Material
 * here; the kit widgets read these locals directly.
 *
 * @param String mode The theme mode ("dark", "light", or "system"); defaults to [LocalThemeMode].
 * @param Modifier modifier The modifier applied to the themed root box.
 * @param Function content The UI to render under the theme.
 */
@Composable
fun EditorTheme(
	mode: String = LocalThemeMode.current,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val useDarkScheme = editorUsesDarkScheme(mode, isSystemInDarkTheme())
	val colors = if (useDarkScheme) editorDarkColors else editorLightColors

	CompositionLocalProvider(
		LocalEditorUiColors provides colors,
		LocalEditorColors provides colors.toEditorColors(),
		LocalEditorTypography provides editorTypography(),
		LocalEditorShapes provides editorShapes,
		content = {
			Box(modifier = modifier.fillMaxSize().background(colors.windowBackground)) {
				content()
			}
		},
	)
}

/**
 * Resolves the theme mode from [Settings] and provides it as [LocalThemeMode], rendering [content] under
 * [EditorTheme] with the resolved palette.  The settings snapshot is already reactive through the shell's
 * StateFlow, so a dark-mode change re-themes the running app when the caller recomposes with the new
 * snapshot.
 *
 * @param Settings settings The current settings snapshot supplying the dark-mode preference.
 * @param Modifier modifier The modifier applied to the themed root box.
 * @param Function content The subtree to render under the resolved theme.
 */
@Composable
fun ProvideEditorThemeFromSettings(
	settings: Settings,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val mode = if (settings.darkMode) "dark" else "light"

	CompositionLocalProvider(LocalThemeMode provides mode) {
		EditorTheme(mode = mode, modifier = modifier, content = content)
	}
}