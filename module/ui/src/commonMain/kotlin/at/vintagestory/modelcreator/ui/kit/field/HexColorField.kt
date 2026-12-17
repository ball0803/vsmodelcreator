package at.vintagestory.modelcreator.ui.kit.field

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import at.vintagestory.modelcreator.ui.kit.BelowAnchorPositionProvider
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.popupAnchorClickable
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.roundToInt

/**
 * Parses a hex color string into a Compose color: 8 hex digits are AARRGGBB, 6 are RRGGBB with an opaque
 * alpha.  A leading '#' and surrounding whitespace are tolerated.  Returns null for anything else (wrong
 * length, non-hex characters, empty), so callers can fall back to a default rather than render garbage.
 *
 * @param String text The hex string to parse (e.g. "#CCFF9800" or "2962FF").
 * @return Color? The parsed color, or null when [text] is not a valid hex color.
 */
internal fun parseHexColor(text: String): Color? {
	val cleaned = text.trim().removePrefix("#")

	// Reject signs and whitespace that toLongOrNull would tolerate: hex digits only.
	if (!cleaned.all { character -> character.isDigit() || character in 'a'..'f' || character in 'A'..'F' }) {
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
 * Formats a color as the canonical uppercase "#AARRGGBB" hex string [parseHexColor] accepts, so a parsed
 * and re-formatted value round-trips exactly (the settings layer stores this canonical form).
 *
 * @param Color color The color to format.
 * @return String The canonical "#AARRGGBB" string.
 */
internal fun formatHexColor(color: Color): String {
	val packed = color.toArgb().toLong() and 0xFFFFFFFFL

	return "#" + packed.toString(16).uppercase().padStart(8, '0')
}

/**
 * A compact hex color entry: a live swatch beside a text field accepting "#AARRGGBB" (or "#RRGGBB",
 * treated as opaque), the swatch opening an RGB-slider popover.  Every keystroke that parses commits
 * immediately through [onValueChange] in canonical form, so any live consumer follows the typing with no
 * confirm step; text that does not parse stays local to the field until focus loss re-seeds it.
 *
 * @param String value The persisted color as canonical "#AARRGGBB" text.
 * @param Function onValueChange Called with the canonical hex of each parseable edit.
 * @param Modifier modifier Layout modifier (the caller supplies the width).
 * @param KeyedFieldState keyState The keyed state to tint the field with (outline on the swatch, background
 *   fill on the text field).
 */
@Composable
fun HexColorField(
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	keyState: KeyedFieldState = KeyedFieldState.None,
) {
	val colors = LocalEditorUiColors.current
	// The SWATCH keeps the outline form of the keyed tint, because its background IS the user's own color and
	// has nothing to spare; the hex field beside it takes the tint as a fill, like every other text control.
	val swatchBorderColor = keyState.tint(colors) ?: colors.controlBorder
	val keyedFill = keyState.backgroundTint(colors) ?: Color.Transparent
	val shapes = LocalEditorShapes.current
	val focusManager = LocalFocusManager.current
	var focused by remember { mutableStateOf(false) }
	// A TextFieldValue rather than a String so the caret and selection behave like a normal text field.
	var text by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
	var pickerOpen by remember { mutableStateOf(false) }

	// Mirror the external value - and do it EVEN WHILE FOCUSED, because this field is not the only writer
	// of what it shows.  The swatch's own picker, a parameter scrub moving a keyed channel, and undo all
	// change the value underneath it; skipping the mirror while focused would pin the field to whatever it
	// last held, and since nothing takes focus back off it, a keyed color would stay frozen on its first key
	// while the viewport went on blending.
	//
	// The compare is on the PARSED color, not the text, and that is what keeps this from fighting the
	// typist: the user's own keystroke round-trips out through onValueChange and comes back equal, so it
	// re-seeds nothing.  Half-typed text that does not parse is left alone for the same reason.
	LaunchedEffect(value, focused) {
		val typed = parseHexColor(text.text)

		if (!focused || (typed != null && typed != parseHexColor(value))) {
			text = TextFieldValue(value, TextRange(value.length))
		}
	}

	Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
		// The live swatch: the color being typed when parseable, else the last persisted one.  Clicking it
		// opens the slider popover, anchored to this swatch (the Box wrapper is the popup's anchor bounds).
		val swatchColor = parseHexColor(text.text) ?: parseHexColor(value) ?: Color.Transparent
		Box {
			Box(
				modifier =
					Modifier
						.size(18.dp)
						.clip(shapes.small)
						.background(swatchColor)
						.border(1.dp, swatchBorderColor, shapes.small)
						.popupAnchorClickable(
							expanded = pickerOpen,
							interactionSource = null,
							indication = LocalIndication.current,
						) {
							pickerOpen = true
						},
			)

			if (pickerOpen) {
				Popup(
					popupPositionProvider = BelowAnchorPositionProvider,
					onDismissRequest = { pickerOpen = false },
					// NOT focusable: a focusable popup pulls focus off the shell root, and nothing restores it
					// on dismiss - every keyboard shortcut stays dead until Tab traversal reclaims it.  The
					// sliders are pointer-driven, so the popover needs no focus of its own; dismissal still
					// works via the outside-click handler.
					properties = PopupProperties(focusable = false),
				) {
					// The popover edits the persisted color; a slider commit round-trips through onValueChange
					// (canonical hex), which re-seeds the swatch and the text field.
					ColorSliderPopover(
						color = parseHexColor(value) ?: Color.Black,
						onColorChange = { picked -> onValueChange(formatHexColor(picked)) },
					)
				}
			}
		}
		Spacer(modifier = Modifier.width(6.dp))
		BasicTextField(
			value = text,
			onValueChange = { edited ->
				commitHexEdit(
					edited = edited,
					previous = text,
					onValueChange = onValueChange,
					show = { updated -> text = updated },
				)
			},
			textStyle = LocalEditorTypography.current.bodySmall.copy(color = colors.text),
			singleLine = true,
			cursorBrush = SolidColor(colors.text),
			modifier =
				Modifier
					.weight(1f)
					.clip(shapes.small)
					.background(colors.controlBackground)
					.background(keyedFill, shapes.small)
					.border(1.dp, if (focused) colors.accent else colors.controlBorder, shapes.small)
					.padding(horizontal = 6.dp, vertical = 4.dp)
					.onFocusChanged { focusState ->
						// hasFocus (not isFocused): BasicTextField focuses an internal child, so this node only
						// ever sees its subtree's focus.
						focused = focusState.hasFocus
					}.onKeyEvent { event ->
						if (
							event.type == KeyEventType.KeyDown &&
							(event.key == Key.Enter || event.key == Key.NumPadEnter)
						) {
							// Hardware Enter confirms by clearing focus (edits are already persisted live).
							focusManager.clearFocus()
							true
						} else if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
							focusManager.clearFocus()
							true
						} else {
							false
						}
					},
		)
	}
}

/**
 * Applies one hex-field edit: shows it, and persists it when the TEXT changed and parses.  Shared by the
 * field and its context menu so a pasted color takes effect exactly like a typed one.
 *
 * @param TextFieldValue edited The value the field or menu produced.
 * @param TextFieldValue previous The value it replaces, for telling an edit from a selection move.
 * @param Function onValueChange The caller's persist callback, given canonical hex.
 * @param Function show Writes the edited value back to the field's own state.
 */
private fun commitHexEdit(
	edited: TextFieldValue,
	previous: TextFieldValue,
	onValueChange: (String) -> Unit,
	show: (TextFieldValue) -> Unit,
) {
	show(edited)

	// A caret or selection move arrives through the same callback as an edit; persisting it would make an
	// undo step on a keyed channel for a value that never changed.
	if (edited.text == previous.text) {
		return
	}

	parseHexColor(edited.text)?.let { parsed -> onValueChange(formatHexColor(parsed)) }
}

/**
 * The RGB-slider popover a [HexColorField] swatch opens: a preview strip over three channel sliders.  The
 * sliders drive a local draft so the preview follows every frame, but [onColorChange] fires only when a
 * slider gesture ends, so a whole drag is one commit (and one undo step).
 *
 * @param Color color The current committed color the sliders start from.
 * @param Function onColorChange Commits a picked color (fired at each slider gesture's end).
 */
@Composable
private fun ColorSliderPopover(color: Color, onColorChange: (Color) -> Unit) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	var draft by remember { mutableStateOf(color) }
	LaunchedEffect(color) {
		draft = color
	}
	Surface(color = colors.menuBackground, shape = shapes.medium) {
		Column(
			modifier = Modifier.width(184.dp).padding(8.dp),
			verticalArrangement = Arrangement.spacedBy(6.dp),
		) {
			Box(
				modifier =
					Modifier
						.fillMaxWidth()
						.height(22.dp)
						.clip(shapes.small)
						.background(draft)
						.border(1.dp, colors.controlBorder, shapes.small),
			)
			ColorChannelSlider(
				label = "R",
				channel = draft.red,
				onChannel = { channel -> draft = draft.copy(red = channel) },
				onCommit = { onColorChange(draft) },
			)
			ColorChannelSlider(
				label = "G",
				channel = draft.green,
				onChannel = { channel -> draft = draft.copy(green = channel) },
				onCommit = { onColorChange(draft) },
			)
			ColorChannelSlider(
				label = "B",
				channel = draft.blue,
				onChannel = { channel -> draft = draft.copy(blue = channel) },
				onCommit = { onColorChange(draft) },
			)
		}
	}
}

/**
 * One 0..255 channel row inside [ColorSliderPopover]: a letter label, the slider, and a numeric readout.
 * The slider streams its channel value as a 0..1 fraction to [onChannel] for the live preview and calls
 * [onCommit] once when the gesture ends.
 *
 * @param String label The channel letter ("R" / "G" / "B").
 * @param Float channel The channel's current 0..1 value.
 * @param Function onChannel Called with the new 0..1 channel value on each slider frame.
 * @param Function onCommit Called once when the slider gesture ends.
 */
@Composable
private fun ColorChannelSlider(label: String, channel: Float, onChannel: (Float) -> Unit, onCommit: () -> Unit) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	Row(verticalAlignment = Alignment.CenterVertically) {
		Text(text = label, style = typography.labelSmall, color = colors.textMuted, modifier = Modifier.width(12.dp))
		Slider(
			value = channel * 255f,
			onValueChange = { raw -> onChannel((raw / 255f).coerceIn(0f, 1f)) },
			modifier = Modifier.weight(1f),
			onValueChangeFinished = onCommit,
			valueRange = 0f..255f,
		)
		Spacer(modifier = Modifier.width(6.dp))
		Text(
			text = (channel * 255f).roundToInt().toString(),
			style = typography.labelSmall,
			color = colors.text,
			textAlign = TextAlign.End,
			modifier = Modifier.width(28.dp),
		)
	}
}