package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import at.vintagestory.modelcreator.ui.shell.AppState

/**
 * The middle column viewport surface.
 *
 * Declared as an expect composable so the common shell never depends on the jvmMain GPU renderer.
 *
 * @param AppState appState The shell state holding the session and viewport controller registration.
 * @param Modifier modifier The modifier applied to the viewport surface.
 */
@Composable
expect fun ViewportSurface(appState: AppState, modifier: Modifier = Modifier)