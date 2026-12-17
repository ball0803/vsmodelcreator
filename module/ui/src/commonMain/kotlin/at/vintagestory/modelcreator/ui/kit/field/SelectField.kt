package at.vintagestory.modelcreator.ui.kit.field

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import at.vintagestory.modelcreator.ui.kit.BelowAnchorPositionProvider
import at.vintagestory.modelcreator.ui.kit.LocalPopupDismissOwned
import at.vintagestory.modelcreator.ui.kit.StackAxis
import at.vintagestory.modelcreator.ui.kit.StackPosition
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.popupAnchorClickable
import at.vintagestory.modelcreator.ui.kit.stackedShape
import at.vintagestory.modelcreator.ui.theme.EditorIcon
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon

/**
 * A single-choice form dropdown: the current selection's (optional) icon and label shown in a compact
 * field face, opening a popup list of the options beneath it.  The popup opens at least as wide as the
 * field, so a value picked near the field's trailing edge stays under the pointer.  While the kit's chip
 * and menu packages are still being ported this field carries its own minimal face and popup list built on
 * the kit's popup-anchor and placement primitives.
 *
 * @param T selected The currently selected option.
 * @param List<T> options The options to choose from, in display order.
 * @param Function label Resolves an option to its display string (localized chrome or verbatim data).
 * @param Function onSelect Called with the chosen option.
 * @param Modifier modifier Layout modifier for the field (pass fillMaxWidth to span a form column).
 * @param Function? icon Optional per-option leading glyph (e.g. a blend-mode icon), or null for none.
 * @param Boolean enabled Whether the field opens its popup and accepts selections.
 * @param KeyedFieldState keyState The keyed state to tint the field's border with.
 * @param StackPosition stackPosition The field's position in a vertical stack (corner rounding).
 */
@Composable
fun <T> SelectField(
	selected: T,
	options: List<T>,
	label: (T) -> String,
	onSelect: (T) -> Unit,
	modifier: Modifier = Modifier,
	icon: ((T) -> EditorIcon?)? = null,
	enabled: Boolean = true,
	keyState: KeyedFieldState = KeyedFieldState.None,
	stackPosition: StackPosition = StackPosition.Single,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val shapes = LocalEditorShapes.current
	val density = LocalDensity.current
	val shape = stackedShape(shapes.small, stackPosition, StackAxis.Vertical)
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	var expanded by remember { mutableStateOf(false) }
	var anchorWidth by remember { mutableStateOf(0.dp) }
	val selectedIcon = icon?.invoke(selected)
	val chevronIcon = LocalEditorIcons.current.chevronDown
	Box(modifier = modifier.onSizeChanged { size -> anchorWidth = with(density) { size.width.toDp() } }) {
		Surface(
			modifier =
				Modifier
					.fillMaxWidth()
					.height(FIELD_CONTROL_HEIGHT)
					.popupAnchorClickable(
						expanded = expanded,
						interactionSource = interaction,
						indication = null,
						enabled = enabled,
					) {
						expanded = true
					},
			color = if (hovered && enabled) colors.controlBackgroundHover else colors.controlBackground,
			shape = shape,
			border = BorderStroke(1.dp, keyState.tint(colors) ?: colors.controlBorder),
		) {
			Row(
				modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				if (selectedIcon != null) {
					Canvas(modifier = Modifier.size(14.dp)) {
						drawIcon(selectedIcon, if (enabled) colors.controlGlyph else colors.textDisabled)
					}
					Spacer(modifier = Modifier.width(4.dp))
				}

				Text(
					text = label(selected),
					style = typography.bodySmall,
					color = if (enabled) colors.text else colors.textDisabled,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.weight(1f),
				)
				Spacer(modifier = Modifier.width(4.dp))
				Canvas(modifier = Modifier.size(12.dp)) {
					drawIcon(chevronIcon, if (enabled) colors.controlGlyph else colors.textDisabled)
				}
			}
		}

		if (expanded) {
			Popup(
				popupPositionProvider = BelowAnchorPositionProvider,
				onDismissRequest = { expanded = false },
				properties = PopupProperties(focusable = !LocalPopupDismissOwned.current),
			) {
				Surface(
					modifier = Modifier.widthIn(min = anchorWidth),
					color = colors.menuBackground,
					shape = shapes.small,
					border = BorderStroke(1.dp, colors.panelBorder),
					shadowElevation = 4.dp,
				) {
					Column(modifier = Modifier.padding(vertical = 2.dp)) {
						for (option in options) {
							SelectOptionRow(
								label = label(option),
								icon = icon?.invoke(option),
								selected = option == selected,
								onSelect = {
									expanded = false
									onSelect(option)
								},
							)
						}
					}
				}
			}
		}
	}
}

/**
 * One option row inside a [SelectField]'s popup list, highlighting on hover and marking the current
 * selection with a trailing check glyph.
 *
 * @param String label The option's display text.
 * @param EditorIcon? icon The option's optional leading glyph, or null for none.
 * @param Boolean selected Whether this option is the field's current selection.
 * @param Function onSelect Called when the row is clicked.
 */
@Composable
private fun SelectOptionRow(
	label: String,
	icon: EditorIcon?,
	selected: Boolean,
	onSelect: () -> Unit,
) {
	val colors = LocalEditorUiColors.current
	val checkIcon = LocalEditorIcons.current.check
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.height(24.dp)
				.background(if (hovered) colors.rowHover else Color.Transparent)
				.clickable(
					interactionSource = interaction,
					indication = null,
					onClick = onSelect,
				).padding(horizontal = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		if (icon != null) {
			Canvas(modifier = Modifier.size(14.dp)) {
				drawIcon(icon, colors.controlGlyph)
			}
			Spacer(modifier = Modifier.width(4.dp))
		}

		Text(
			text = label,
			style = LocalEditorTypography.current.bodySmall,
			color = colors.text,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f),
		)

		if (selected) {
			Spacer(modifier = Modifier.width(4.dp))
			Canvas(modifier = Modifier.size(12.dp)) {
				drawIcon(checkIcon, colors.accent)
			}
		}
	}
}