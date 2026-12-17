package at.vintagestory.modelcreator.ui.kit.textentry

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/** The wash alpha behind an invalid rename field, low enough to keep the text legible. */
private const val INVALID_FIELD_FILL_ALPHA = 0.16f

/**
 * A single-line inline rename text field, the shared core behind every in-place rename in the editor.  The
 * whole name starts selected so typing replaces it; it commits on Enter or click-away and cancels on
 * Escape, which the host routes in through [LocalInlineEditController].  The caller supplies the
 * surrounding styling; this owns only the field and its commit/cancel lifecycle.
 *
 * When [isInvalid] reports true for the current text, the field switches its text to the invalid color
 * and draws a signal border and wash behind itself without changing layout.
 *
 * @param String initialName The current name, pre-selected for replacement.
 * @param TextStyle textStyle The text style (the caller supplies the color to match its context).
 * @param Color cursorColor The text-cursor color.
 * @param Function onCommit Called with the trimmed new name when the edit is confirmed (never blank).
 * @param Function onCancel Called when the edit is abandoned (Escape or a blank name).
 * @param Modifier modifier The layout modifier for the field.
 * @param Function isInvalid Reports whether the given text is currently invalid; defaults to never.
 * @param Color invalidColor The invalid border and text color, or Unspecified for the theme's signalBad.
 */
@Composable
fun InlineRenameField(
	initialName: String,
	textStyle: TextStyle,
	cursorColor: Color,
	onCommit: (String) -> Unit,
	onCancel: () -> Unit,
	modifier: Modifier = Modifier,
	isInvalid: (String) -> Boolean = { false },
	invalidColor: Color = Color.Unspecified,
) {
	val controller = LocalInlineEditController.current
	val focusRequester = remember { FocusRequester() }
	var fieldValue by remember {
		mutableStateOf(TextFieldValue(initialName, selection = TextRange(0, initialName.length)))
	}
	// Guards against resolving twice: e.g. Enter commits, then the editor's disposal fires onFocusChanged,
	// which would otherwise commit again.
	var resolved by remember { mutableStateOf(false) }
	var hasFocused by remember { mutableStateOf(false) }
	val resolvedInvalidColor = invalidColor.takeOrElse { LocalEditorUiColors.current.signalBad }
	val fieldIsInvalid = isInvalid(fieldValue.text)
	val resolvedTextStyle = if (fieldIsInvalid) textStyle.copy(color = resolvedInvalidColor) else textStyle

	/**
	 * Resolves the edit once: commits the trimmed text, or cancels when it is empty.
	 */
	fun commit() {
		if (resolved) {
			return
		}

		resolved = true
		val trimmed = fieldValue.text.trim()

		if (trimmed.isEmpty()) {
			onCancel()
		} else {
			onCommit(trimmed)
		}
	}

	/**
	 * Resolves the edit once, as a cancel.
	 */
	fun cancel() {
		if (resolved) {
			return
		}

		resolved = true
		onCancel()
	}

	// While mounted, lend the shell this editor's cancel so it can route Escape here (it intercepts Escape
	// before the field would receive it); clear the hook on dispose.
	DisposableEffect(Unit) {
		controller.cancel = { cancel() }

		onDispose { controller.cancel = null }
	}
	LaunchedEffect(Unit) {
		focusRequester.requestFocus()
	}

	BasicTextField(
		value = fieldValue,
		onValueChange = { newValue -> fieldValue = newValue },
		singleLine = true,
		textStyle = resolvedTextStyle,
		cursorBrush = SolidColor(cursorColor),
		keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
		keyboardActions = KeyboardActions(onDone = { commit() }),
		modifier =
			modifier
				.textEntrySurface(controller)
				.focusRequester(focusRequester)
				.onFocusChanged { focusState ->
					// hasFocus, not isFocused: BasicTextField focuses an internal child node, so this node is
					// never itself focused - only its subtree is.  isFocused would never fire, and the click-away
					// commit below would never run.
					if (focusState.hasFocus) {
						hasFocused = true
					} else if (hasFocused) {
						// Clicking away commits, mirroring renaming a file in an explorer.
						commit()
					}
				}.onKeyEvent { event ->
					// Hardware Enter confirms (the soft-keyboard Done action is wired above).  Escape is left for
					// the shell to route into cancel(), so it is deliberately not handled here.
					if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
						commit()
						true
					} else {
						false
					}
				}.drawBehind {
					if (fieldIsInvalid) {
						drawRect(resolvedInvalidColor.copy(alpha = INVALID_FIELD_FILL_ALPHA))
						drawRect(resolvedInvalidColor, style = Stroke(width = 1.dp.toPx()))
					}
				},
	)
}