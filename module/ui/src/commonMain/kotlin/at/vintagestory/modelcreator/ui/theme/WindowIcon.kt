package at.vintagestory.modelcreator.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.painterResource
import vsmodelcreator.ui.generated.resources.Res
import vsmodelcreator.ui.generated.resources.appicon_128x

/**
 * Loads the bundled 128-pixel application icon for the desktop window chrome.
 *
 * @return Painter The window icon painter.
 */
@Composable
fun editorWindowIcon(): Painter = painterResource(Res.drawable.appicon_128x)