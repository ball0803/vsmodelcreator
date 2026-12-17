package at.vintagestory.modelcreator.ui.kit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes

/**
 * A modal-card header close button, the way out on a keyboardless tablet where Escape is unavailable.  A
 * preset of [IconButton] that, sitting in stable dialog chrome, keeps keyboard focus.
 *
 * @param Function onClick Click callback (closes the window).
 * @param String contentDescription The accessible label (the face is only a glyph).
 * @param Modifier modifier Layout modifier.
 */
@Composable
fun CloseButton(onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier) {
	IconButton(
		icon = LocalEditorIcons.current.close,
		onClick = onClick,
		contentDescription = contentDescription,
		modifier = modifier,
		size = DpSize(20.dp, 20.dp),
		glyphSize = 20.dp,
		suppressFocus = false,
		appearance = IconButtonAppearance.Filled(LocalEditorShapes.current.small),
	)
}