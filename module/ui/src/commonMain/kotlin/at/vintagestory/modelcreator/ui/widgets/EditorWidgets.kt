package at.vintagestory.modelcreator.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import at.vintagestory.modelcreator.ui.theme.LocalEditorColors
import kotlinx.coroutines.delay

/**
 * The keyboard modifiers active during one pointer click.
 *
 * @property Boolean shiftPressed Whether Shift was held for a fine step or multi-face action.
 * @property Boolean ctrlPressed Whether Control was held for a snap, recursion, or precision action.
 * @property Boolean altPressed Whether Alt was held for a whole-element UV action.
 */
data class EditorClickModifiers(
	val shiftPressed: Boolean,
	val ctrlPressed: Boolean,
	val altPressed: Boolean,
) {
	companion object {
		/** The modifier state used when no keyboard modifiers are reported. */
		val None: EditorClickModifiers = EditorClickModifiers(shiftPressed = false, ctrlPressed = false, altPressed = false)
	}
}

/**
 * Mutable holder that records the latest pointer keyboard modifiers for a clickable control.
 */
class EditorClickModifierState {
	/** The keyboard modifiers from the most recent pointer event. */
	var modifiers: EditorClickModifiers = EditorClickModifiers.None
}

/**
 * Records the keyboard modifiers carried by pointer events over a control.
 *
 * The state is written on the initial pass without consuming events so the control's clickable
 * handler still receives its normal press and release.
 *
 * @param EditorClickModifierState state The holder updated by pointer events.
 * @return Modifier The modifier attached to the control.
 */
internal fun Modifier.trackEditorClickModifiers(state: EditorClickModifierState): Modifier =
	pointerInput(state) {
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)
				val keyboard = event.keyboardModifiers

				state.modifiers =
					EditorClickModifiers(
						shiftPressed = keyboard.isShiftPressed,
						ctrlPressed = keyboard.isCtrlPressed,
						altPressed = keyboard.isAltPressed,
					)
			}
		}
	}

/**
 * Reports wheel steps on a control after converting the scroll direction to a Java wheel rotation.
 *
 * @param Boolean enabled Whether wheel input changes the value.
 * @param Function onStep Called with the rotation direction and active keyboard modifiers.
 * @return Modifier The pointer input modifier attached to the field.
 */
internal fun Modifier.editorScrollStep(
	enabled: Boolean,
	onStep: (Int, EditorClickModifiers) -> Unit,
): Modifier =
	pointerInput(enabled, onStep) {
		if (!enabled) {
			return@pointerInput
		}

		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)

				if (event.type == PointerEventType.Scroll) {
					val change = event.changes.firstOrNull() ?: continue
					val verticalScroll = change.scrollDelta.y

					if (verticalScroll != 0f) {
						val keyboard = event.keyboardModifiers
						val modifiers =
							EditorClickModifiers(
								shiftPressed = keyboard.isShiftPressed,
								ctrlPressed = keyboard.isCtrlPressed,
								altPressed = keyboard.isAltPressed,
							)
						change.consume()
						onStep(if (verticalScroll > 0f) 1 else -1, modifiers)
					}
				}
			}
		}
	}

/**
 * Tracks whether a hovered control should currently display its tooltip after a short delay.
 *
 * @param String? tooltip The tooltip text, or null when the control has none.
 * @param Boolean hovered Whether the pointer is currently over the control.
 * @return Boolean True when the delayed tooltip should be visible.
 */
@Composable
internal fun rememberTooltipVisible(tooltip: String?, hovered: Boolean): Boolean {
	var visible by remember { mutableStateOf(false) }

	LaunchedEffect(tooltip, hovered) {
		if (hovered && !tooltip.isNullOrEmpty()) {
			delay(TOOLTIP_SHOW_DELAY_MILLIS)
			visible = true
		} else {
			visible = false
		}
	}

	return visible
}

/**
 * Draws one lightweight tooltip bubble popup below its anchor control.
 *
 * @param String text The tooltip text to show.
 * @param Dp offsetY The vertical offset below the anchor in density-independent pixels.
 */
@Composable
internal fun EditorTooltipPopup(text: String, offsetY: Dp = 28.dp) {
	val colors = LocalEditorColors.current
	val offsetYpx = with(LocalDensity.current) { offsetY.roundToPx() }

	Popup(
		alignment = Alignment.TopStart,
		offset = IntOffset(0, offsetYpx),
		onDismissRequest = {},
		properties = PopupProperties(focusable = false, dismissOnClickOutside = false, dismissOnBackPress = false),
	) {
		Box(
			modifier =
				Modifier
					.background(colors.panelAlt)
					.border(1.dp, colors.border)
					.padding(horizontal = 6.dp, vertical = 3.dp),
		) {
			EditorText(text = text, fontSize = 11.sp)
		}
	}
}

/**
 * Wraps content with hover tracking and a delayed tooltip popup.
 *
 * @param String? tooltip The tooltip text, or null when no tooltip is shown.
 * @param Modifier modifier The modifier applied to the wrapper box.
 * @param Function content The content that receives hover tracking.
 */
@Composable
internal fun EditorTooltip(
	tooltip: String?,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	if (tooltip.isNullOrEmpty()) {
		Box(modifier) {
			content()
		}

		return
	}

	val interactionSource = remember { MutableInteractionSource() }
	val hovered by interactionSource.collectIsHoveredAsState()
	val visible = rememberTooltipVisible(tooltip, hovered)

	Box(modifier.hoverable(interactionSource)) {
		content()

		if (visible) {
			EditorTooltipPopup(tooltip)
		}
	}
}

/**
 * Draws a single foundation text line in the shell palette.
 *
 * @param String text The text to draw.
 * @param Modifier modifier The modifier applied to the text.
 * @param TextUnit fontSize The text size.
 * @param FontWeight fontWeight The text weight.
 * @param Boolean muted Whether the secondary muted color is used.
 * @param Boolean danger Whether the validation error color is used.
 */
@Composable
fun EditorText(
	text: String,
	modifier: Modifier = Modifier,
	fontSize: TextUnit = 13.sp,
	fontWeight: FontWeight = FontWeight.Normal,
	muted: Boolean = false,
	danger: Boolean = false,
) {
	val colors = LocalEditorColors.current
	val color =
		when {
			danger -> {
				colors.danger
			}

			muted -> {
				colors.mutedText
			}

			else -> {
				colors.text
			}
		}

	BasicText(
		text = text,
		modifier = modifier,
		style = TextStyle(color = color, fontSize = fontSize, fontWeight = fontWeight),
		maxLines = Int.MAX_VALUE,
		overflow = TextOverflow.Clip,
	)
}

/**
 * Draws a clickable foundation button with optional selected highlight.
 *
 * @param String label The button label.
 * @param Function onClick The click handler.
 * @param Modifier modifier The modifier applied to the button.
 * @param Boolean enabled Whether the button accepts clicks.
 * @param Boolean selected Whether the button is highlighted as active.
 * @param Function? onModifierClick Optional handler receiving pointer keyboard modifiers instead of onClick.
 * @param String? tooltip Optional hover tooltip text.
 */
@Composable
fun EditorButton(
	label: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	selected: Boolean = false,
	onModifierClick: ((EditorClickModifiers) -> Unit)? = null,
	tooltip: String? = null,
) {
	val colors = LocalEditorColors.current
	val modifierState = remember { EditorClickModifierState() }
	val tooltipInteractionSource = remember { MutableInteractionSource() }
	val tooltipHovered by tooltipInteractionSource.collectIsHoveredAsState()
	val tooltipVisible = rememberTooltipVisible(tooltip, tooltipHovered)
	val background =
		when {
			selected -> {
				colors.accent
			}

			!enabled -> {
				colors.panelAlt
			}

			else -> {
				colors.panel
			}
		}
	val textColor =
		when {
			selected -> {
				colors.onAccent
			}

			!enabled -> {
				colors.mutedText
			}

			else -> {
				colors.text
			}
		}

	Box(
		modifier =
			modifier
				.background(background)
				.border(1.dp, colors.border)
				.hoverable(tooltipInteractionSource)
				.then(if (onModifierClick != null) Modifier.trackEditorClickModifiers(modifierState) else Modifier)
				.clickable(enabled = enabled) {
					if (onModifierClick != null) {
						onModifierClick(modifierState.modifiers)
					} else {
						onClick()
					}
				}.padding(horizontal = 8.dp, vertical = 4.dp),
		contentAlignment = Alignment.Center,
	) {
		BasicText(
			text = label,
			style = TextStyle(color = textColor, fontSize = 12.sp),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)

		if (tooltip != null && tooltipVisible) {
			EditorTooltipPopup(text = tooltip)
		}
	}
}

/**
 * Draws a labeled checkbox row built from foundation primitives.
 *
 * @param String label The row label.
 * @param Boolean checked Whether the checkbox is checked.
 * @param Function onCheckedChange Called with the new checked state.
 * @param Modifier modifier The modifier applied to the row.
 * @param Boolean enabled Whether the row accepts clicks.
 * @param Function? onModifierCheckedChange Optional handler receiving keyboard modifiers with the new state.
 */
@Composable
fun EditorCheckboxRow(
	label: String,
	checked: Boolean,
	onCheckedChange: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	onModifierCheckedChange: ((Boolean, EditorClickModifiers) -> Unit)? = null,
) {
	val colors = LocalEditorColors.current
	val modifierState = remember { EditorClickModifierState() }

	Row(
		modifier =
			modifier
				.fillMaxWidth()
				.then(
					if (onModifierCheckedChange != null) {
						Modifier.trackEditorClickModifiers(modifierState)
					} else {
						Modifier
					},
				).clickable(enabled = enabled) {
					if (onModifierCheckedChange != null) {
						onModifierCheckedChange(!checked, modifierState.modifiers)
					} else {
						onCheckedChange(!checked)
					}
				}.padding(horizontal = 8.dp, vertical = 5.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Box(
			modifier =
				Modifier
					.size(14.dp)
					.border(1.dp, colors.border)
					.background(colors.panelAlt),
			contentAlignment = Alignment.Center,
		) {
			if (checked) {
				Box(Modifier.size(8.dp).background(colors.accent))
			}
		}

		Spacer(Modifier.width(8.dp))

		EditorText(
			text = label,
			muted = !enabled,
			modifier = Modifier.weight(1f),
		)
	}
}

/**
 * Draws a single-line foundation text field with a placeholder.
 *
 * @param String value The current field text.
 * @param Function onValueChange Called with the edited text.
 * @param Modifier modifier The modifier applied to the field.
 * @param String placeholder The placeholder shown while empty.
 * @param Boolean enabled Whether the field accepts edits.
 */
@Composable
fun EditorTextField(
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	placeholder: String = "",
	enabled: Boolean = true,
) {
	val colors = LocalEditorColors.current
	val textStyle = TextStyle(color = colors.text, fontSize = 13.sp)

	BasicTextField(
		value = value,
		onValueChange = onValueChange,
		modifier = modifier,
		enabled = enabled,
		singleLine = true,
		textStyle = textStyle,
		cursorBrush = SolidColor(colors.accent),
		decorationBox = { innerTextField ->
			Box(
				modifier =
					Modifier
						.fillMaxWidth()
						.background(colors.panelAlt)
						.border(1.dp, colors.border)
						.padding(horizontal = 6.dp, vertical = 4.dp),
			) {
				if (value.isEmpty() && placeholder.isNotEmpty()) {
					BasicText(
						text = placeholder,
						style = TextStyle(color = colors.mutedText, fontSize = 13.sp),
					)
				}

				innerTextField()
			}
		},
	)
}

/**
 * Draws a one-pixel horizontal rule in the border color.
 *
 * @param Modifier modifier The modifier applied to the divider.
 */
@Composable
fun EditorDivider(modifier: Modifier = Modifier) {
	val colors = LocalEditorColors.current

	Box(modifier.fillMaxWidth().height(1.dp).background(colors.border))
}

/**
 * Draws a tab strip from foundation primitives.
 *
 * @param List<String> labels The tab labels in order.
 * @param Int selectedIndex The selected tab index.
 * @param Function onSelected Called with the clicked tab index.
 * @param Modifier modifier The modifier applied to the strip.
 */
@Composable
fun EditorTabStrip(
	labels: List<String>,
	selectedIndex: Int,
	onSelected: (Int) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorColors.current

	Row(
		modifier = modifier.fillMaxWidth().background(colors.panelAlt),
	) {
		for ((index, label) in labels.withIndex()) {
			val selected = index == selectedIndex

			Box(
				modifier =
					Modifier
						.background(if (selected) colors.accent else colors.panelAlt)
						.clickable { onSelected(index) }
						.padding(horizontal = 10.dp, vertical = 5.dp),
			) {
				BasicText(
					text = label,
					style =
						TextStyle(
							color = if (selected) colors.onAccent else colors.text,
							fontSize = 12.sp,
							fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
						),
				)
			}
		}
	}
}

/**
 * Draws a small section header inside a panel.
 *
 * @param String title The header text.
 * @param Modifier modifier The modifier applied to the header row.
 */
@Composable
fun EditorSectionHeader(title: String, modifier: Modifier = Modifier) {
	val colors = LocalEditorColors.current

	Column(modifier.fillMaxWidth()) {
		EditorText(
			text = title,
			fontWeight = FontWeight.SemiBold,
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
		)
		Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
	}
}

/**
 * Draws the placeholder body shared by panels that are scheduled for a later pass.
 *
 * @param String label The placeholder label from the string catalog.
 * @param Modifier modifier The modifier applied to the placeholder.
 * @param Dp padding The inner padding.
 */
@Composable
fun StubPanelBody(label: String, modifier: Modifier = Modifier, padding: Dp = 10.dp) {
	Box(modifier.fillMaxWidth().padding(padding)) {
		EditorText(text = label, muted = true)
	}
}

/** The delay before a hovered control shows its tooltip. */
private const val TOOLTIP_SHOW_DELAY_MILLIS: Long = 500L