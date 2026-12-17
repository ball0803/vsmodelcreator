package at.vintagestory.modelcreator.ui.attachmentpoints

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.Tooltip
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.FieldStepModifiers
import at.vintagestory.modelcreator.ui.kit.field.KeyedFieldState
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.round

/**
 * The P tab holding the attachment point list with add and remove controls.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun AttachmentPointsPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val document = state.document
	val selectedElement = state.selection.selectedElementId?.let { elementId -> document.findElement(elementId) }
	val selectedPoint = selectedElement?.attachmentPoints?.firstOrNull { point -> point.code == state.selection.selectedAttachmentPointId }
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	var detailsExpanded by remember { mutableStateOf(true) }

	LaunchedEffect(selectedElement?.name, state.selection.selectedAttachmentPointId) {
		val selectedCode = session.selection.selectedAttachmentPointId

		if (selectedCode != null) {
			val element = session.selection.selectedElementId?.let { elementId -> session.document.findElement(elementId) }
			val present = element?.attachmentPoints?.any { point -> point.code == selectedCode } == true

			if (!present) {
				session.selectAttachmentPoint(null)
			}
		}
	}

	var codeText by remember(selectedPoint?.code) { mutableStateOf(selectedPoint?.code?.value ?: "") }
	val codeInUse =
		selectedPoint != null &&
			codeText != selectedPoint.code.value &&
			isAttachmentPointCodeUsed(document.rootElements, AttachmentPointId(codeText), selectedPoint)

	Column(modifier = modifier.fillMaxWidth()) {
		SectionCard(
			title = UiStrings.attachmentPointsTitle,
			expanded = detailsExpanded,
			onToggle = { detailsExpanded = !detailsExpanded },
		) {
			if (selectedElement == null) {
				Text(
					text = UiStrings.attachmentPointsNoElement,
					style = LocalEditorTypography.current.bodySmall,
					color = colors.textMuted,
					modifier = Modifier.padding(vertical = 4.dp),
				)
			} else {
				if (selectedElement.attachmentPoints.isEmpty()) {
					Text(
						text = UiStrings.attachmentPointsEmpty,
						style = LocalEditorTypography.current.bodySmall,
						color = colors.textMuted,
						modifier = Modifier.padding(vertical = 4.dp),
					)
				}

				Surface(
					modifier = Modifier.fillMaxWidth(),
					color = colors.panelBackground,
					shape = shapes.small,
					border = BorderStroke(1.dp, colors.panelBorder),
				) {
					Column(modifier = Modifier.fillMaxWidth().padding(2.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
						for (point in selectedElement.attachmentPoints) {
							AttachmentPointListRow(
								point = point,
								selected = selectedPoint?.code == point.code,
								onClick = { session.selectAttachmentPoint(point.code) },
							)
						}
					}
				}

				Spacer(Modifier.height(4.dp))

				Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
					Tooltip(text = UiStrings.tooltipAttachmentAdd, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.attachmentPointsAdd,
							enabled = true,
							modifier = Modifier.fillMaxWidth(),
							onClick = {
								val elementId = session.selection.selectedElementId

								if (elementId != null) {
									val code = nextAttachmentPointCode(session.document.rootElements)
									val changed =
										// document: element field attachmentPoints
										session.updateElement(elementId) { element -> addAttachmentPoint(element, code) }

									if (changed) {
										session.selectAttachmentPoint(code)
									}
								}
							},
						)
					}
					Tooltip(text = UiStrings.tooltipAttachmentRemove, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.attachmentPointsRemove,
							enabled = selectedPoint != null,
							primary = false,
							modifier = Modifier.fillMaxWidth(),
							onClick = {
								val elementId = session.selection.selectedElementId
								val pointCode = session.selection.selectedAttachmentPointId
								val element = elementId?.let { id -> session.document.findElement(id) }

								if (element != null && pointCode != null) {
									val pointIndex = findAttachmentPointIndex(element, pointCode)

									if (pointIndex >= 0) {
										// document: element field attachmentPoints
										session.updateElement(element.name) { current -> removeAttachmentPointAt(current, pointIndex) }
										session.selectAttachmentPoint(null)
									}
								}
							},
						)
					}
				}

				Spacer(Modifier.height(6.dp))

				Text(
					text = UiStrings.attachmentPointCodeLabel,
					style = LocalEditorTypography.current.bodySmall,
					color = colors.textMuted,
				)
				Spacer(Modifier.height(2.dp))
				TextField(
					value = codeText,
					enabled = selectedPoint != null,
					modifier = Modifier.fillMaxWidth(),
					keyState = if (codeInUse) KeyedFieldState.ModifiedUnkeyed else KeyedFieldState.None,
					onValueChange = { value ->
						codeText = value
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val newCode = AttachmentPointId(value)

							if (newCode != point.code && !isAttachmentPointCodeUsed(document.rootElements, newCode, point)) {
								val pointIndex = findAttachmentPointIndex(element, point.code)

								if (pointIndex >= 0) {
									// document: element field attachmentPoints
									session.updateElement(element.name) { current -> renameAttachmentPointAt(current, pointIndex, newCode) }
									session.selectAttachmentPoint(newCode)
								}
							}
						}
					},
				)

				if (codeInUse) {
					Text(
						text = UiStrings.attachmentPointCodeInUse,
						style = LocalEditorTypography.current.bodySmall,
						color = colors.signalBad,
						modifier = Modifier.padding(top = 2.dp),
					)
				}
			}
		}

		Spacer(Modifier.height(8.dp))

		AttachmentPointPosPanel(session = session)

		Spacer(Modifier.height(8.dp))

		AttachmentPointRotPanel(session = session)
	}
}

/**
 * Draws one selectable attachment point list row with selection and hover highlights.
 *
 * @param AttachmentPoint point The attachment point shown in the row.
 * @param Boolean selected Whether the point is selected.
 * @param Function onClick Called when the row is clicked.
 */
@Composable
private fun AttachmentPointListRow(point: AttachmentPoint, selected: Boolean, onClick: () -> Unit) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val background =
		when {
			selected -> {
				colors.selection
			}

			hovered -> {
				colors.rowHover
			}

			else -> {
				Color.Transparent
			}
		}

	Column(
		modifier =
			Modifier
				.fillMaxWidth()
				.background(background)
				.hoverable(interaction)
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, onClick = onClick)
				.padding(horizontal = 6.dp, vertical = 3.dp),
	) {
		Text(
			text = point.code.value,
			style = LocalEditorTypography.current.labelMedium,
			color = if (selected) colors.selectionText else colors.text,
		)
		Text(
			text = formatAttachmentPointPosition(point),
			style = LocalEditorTypography.current.labelSmall,
			color = if (selected) colors.selectionText else colors.textMuted,
		)
	}
}

/**
 * Formats one attachment point's position for the list summary row.
 *
 * @param AttachmentPoint point The attachment point to summarize.
 * @return String The formatted X, Y, and Z position.
 */
private fun formatAttachmentPointPosition(point: AttachmentPoint): String {
	val posX = formatAttachmentNumber(point.posX)
	val posY = formatAttachmentNumber(point.posY)
	val posZ = formatAttachmentNumber(point.posZ)

	return "($posX, $posY, $posZ)"
}

/**
 * Converts a number field's float value into a clean four-decimal document value.
 *
 * @param Float value The field value.
 * @return Double The rounded document value.
 */
private fun attachmentFieldValue(value: Float): Double = round(value.toDouble() * 10000.0) / 10000.0

/**
 * Converts pointer keyboard modifiers into the kit field step modifier shape.
 *
 * @param PointerKeyboardModifiers modifiers The pointer gesture modifiers.
 * @return FieldStepModifiers The equivalent field step modifiers.
 */
private fun pointerStepModifiers(modifiers: PointerKeyboardModifiers): FieldStepModifiers =
	FieldStepModifiers(
		shiftPressed = modifiers.isShiftPressed,
		ctrlPressed = modifiers.isCtrlPressed,
		altPressed = modifiers.isAltPressed,
	)

/**
 * The selected attachment point's position editor.
 *
 * @param EditorSession session The editing session holding the selected attachment point.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun AttachmentPointPosPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val document = state.document
	val selectedElement = state.selection.selectedElementId?.let { elementId -> document.findElement(elementId) }
	val selectedPoint = selectedElement?.attachmentPoints?.firstOrNull { point -> point.code == state.selection.selectedAttachmentPointId }
	val enabled = selectedPoint != null
	val colors = LocalEditorUiColors.current
	var positionExpanded by remember { mutableStateOf(true) }
	val posX = selectedPoint?.posX?.toFloat() ?: 0f
	val posY = selectedPoint?.posY?.toFloat() ?: 0f
	val posZ = selectedPoint?.posZ?.toFloat() ?: 0f

	Column(modifier = modifier.fillMaxWidth()) {
		SectionCard(
			title = UiStrings.attachmentPositionTitle,
			expanded = positionExpanded,
			onToggle = { positionExpanded = !positionExpanded },
		) {
			Row(
				modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
				horizontalArrangement = Arrangement.spacedBy(4.dp),
			) {
				AttachmentAxisField(
					label = UiStrings.attachmentAxisX,
					value = posX,
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onValueChange = { value ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val parsed = attachmentFieldValue(value)

							if (parsed != point.posX) {
								// document: attachment point field posX
								updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posX = parsed) }
							}
						}
					},
					onStep = { direction, modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = direction * (if (modifiers.shiftPressed) 0.1 else 1.0)

							// document: attachment point field posX
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posX = current.posX + step) }
						}
					},
				)
				AttachmentAxisField(
					label = UiStrings.attachmentAxisY,
					value = posY,
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onValueChange = { value ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val parsed = attachmentFieldValue(value)

							if (parsed != point.posY) {
								// document: attachment point field posY
								updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posY = parsed) }
							}
						}
					},
					onStep = { direction, modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = direction * (if (modifiers.shiftPressed) 0.1 else 1.0)

							// document: attachment point field posY
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posY = current.posY + step) }
						}
					},
				)
				AttachmentAxisField(
					label = UiStrings.attachmentAxisZ,
					value = posZ,
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onValueChange = { value ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val parsed = attachmentFieldValue(value)

							if (parsed != point.posZ) {
								// document: attachment point field posZ
								updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posZ = parsed) }
							}
						}
					},
					onStep = { direction, modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = direction * (if (modifiers.shiftPressed) 0.1 else 1.0)

							// document: attachment point field posZ
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posZ = current.posZ + step) }
						}
					},
				)
			}

			Row(
				modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
				horizontalArrangement = Arrangement.spacedBy(4.dp),
			) {
				AttachmentStepButton(
					label = UiStrings.attachmentIncreaseAxis(UiStrings.attachmentAxisX),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posX
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posX = current.posX + step) }
						}
					},
				)
				AttachmentStepButton(
					label = UiStrings.attachmentIncreaseAxis(UiStrings.attachmentAxisY),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posY
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posY = current.posY + step) }
						}
					},
				)
				AttachmentStepButton(
					label = UiStrings.attachmentIncreaseAxis(UiStrings.attachmentAxisZ),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posZ
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posZ = current.posZ + step) }
						}
					},
				)
			}

			Spacer(Modifier.height(2.dp))

			Row(
				modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
				horizontalArrangement = Arrangement.spacedBy(4.dp),
			) {
				AttachmentStepButton(
					label = UiStrings.attachmentDecreaseAxis(UiStrings.attachmentAxisX),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posX
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posX = current.posX - step) }
						}
					},
				)
				AttachmentStepButton(
					label = UiStrings.attachmentDecreaseAxis(UiStrings.attachmentAxisY),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posY
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posY = current.posY - step) }
						}
					},
				)
				AttachmentStepButton(
					label = UiStrings.attachmentDecreaseAxis(UiStrings.attachmentAxisZ),
					enabled = enabled,
					modifier = Modifier.weight(1f),
					onClick = { modifiers ->
						val point = selectedPoint
						val element = selectedElement

						if (point != null && element != null) {
							val step = if (modifiers.shiftPressed) 0.1 else 1.0

							// document: attachment point field posZ
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(posZ = current.posZ - step) }
						}
					},
				)
			}
		}
	}
}

/**
 * The selected attachment point's rotation editor.
 *
 * @param EditorSession session The editing session holding the selected attachment point.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun AttachmentPointRotPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val document = state.document
	val selectedElement = state.selection.selectedElementId?.let { elementId -> document.findElement(elementId) }
	val selectedPoint = selectedElement?.attachmentPoints?.firstOrNull { point -> point.code == state.selection.selectedAttachmentPointId }
	val enabled = selectedPoint != null
	val rotationStep = if (document.allAngles) 1.0 else 22.5
	val colors = LocalEditorUiColors.current
	var rotationExpanded by remember { mutableStateOf(true) }
	val rotationX = selectedPoint?.rotationX?.toFloat() ?: 0f
	val rotationY = selectedPoint?.rotationY?.toFloat() ?: 0f
	val rotationZ = selectedPoint?.rotationZ?.toFloat() ?: 0f

	Column(modifier = modifier.fillMaxWidth()) {
		SectionCard(
			title = UiStrings.attachmentRotationTitle,
			expanded = rotationExpanded,
			onToggle = { rotationExpanded = !rotationExpanded },
		) {
			AttachmentRotationRow(
				axisLabel = UiStrings.attachmentAxisX,
				value = rotationX,
				step = rotationStep.toFloat(),
				enabled = enabled,
				modifier = Modifier.padding(vertical = 2.dp),
				onValueChange = { value ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						val parsed = attachmentFieldValue(value)

						if (parsed != point.rotationX) {
							// document: attachment point field rotationX
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(rotationX = parsed) }
						}
					}
				},
				onDecrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationX
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationX = (current.rotationX - effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
				onIncrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationX
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationX = (current.rotationX + effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
			)

			AttachmentRotationRow(
				axisLabel = UiStrings.attachmentAxisY,
				value = rotationY,
				step = rotationStep.toFloat(),
				enabled = enabled,
				modifier = Modifier.padding(vertical = 2.dp),
				onValueChange = { value ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						val parsed = attachmentFieldValue(value)

						if (parsed != point.rotationY) {
							// document: attachment point field rotationY
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(rotationY = parsed) }
						}
					}
				},
				onDecrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationY
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationY = (current.rotationY - effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
				onIncrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationY
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationY = (current.rotationY + effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
			)

			AttachmentRotationRow(
				axisLabel = UiStrings.attachmentAxisZ,
				value = rotationZ,
				step = rotationStep.toFloat(),
				enabled = enabled,
				modifier = Modifier.padding(vertical = 2.dp),
				onValueChange = { value ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						val parsed = attachmentFieldValue(value)

						if (parsed != point.rotationZ) {
							// document: attachment point field rotationZ
							updateAttachmentPointInSession(session, element.name, point.code) { current -> current.copy(rotationZ = parsed) }
						}
					}
				},
				onDecrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationZ
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationZ = (current.rotationZ - effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
				onIncrease = { modifiers ->
					val point = selectedPoint
					val element = selectedElement

					if (point != null && element != null) {
						// document: attachment point field rotationZ
						updateAttachmentPointInSession(session, element.name, point.code) { current ->
							val effectiveStep = if (modifiers.shiftPressed) 0.1 else rotationStep

							current.copy(rotationZ = (current.rotationZ + effectiveStep).coerceIn(-180.0, 180.0))
						}
					}
				},
			)
		}
	}
}

/**
 * Draws one labeled attachment point coordinate field.
 *
 * @param String label The axis label shown above the field.
 * @param Float value The current coordinate value.
 * @param Boolean enabled Whether the field accepts edits.
 * @param Function onValueChange Called with the edited value.
 * @param Modifier modifier The modifier applied to the field column.
 * @param Function? onStep Optional step handler receiving the direction and keyboard modifiers.
 */
@Composable
private fun AttachmentAxisField(
	label: String,
	value: Float,
	enabled: Boolean,
	onValueChange: (Float) -> Unit,
	modifier: Modifier = Modifier,
	onStep: ((Int, FieldStepModifiers) -> Unit)? = null,
) {
	val colors = LocalEditorUiColors.current

	Column(modifier = modifier) {
		Text(
			text = label,
			style = LocalEditorTypography.current.labelSmall,
			color = colors.textMuted,
		)
		Spacer(Modifier.height(2.dp))
		NumberField(
			value = value,
			onValueChange = onValueChange,
			range = -Float.MAX_VALUE..Float.MAX_VALUE,
			modifier = Modifier.fillMaxWidth(),
			decimals = 4,
			step = 1f,
			fineStep = 0.1f,
			showFill = false,
			enabled = enabled,
			onStep = onStep,
		)
	}
}

/**
 * Draws one row of the rotation editor with a field and decrement and increment buttons.
 *
 * @param String axisLabel The axis label shown before the controls.
 * @param Float value The current rotation value.
 * @param Float step The ordinary rotation step in degrees.
 * @param Boolean enabled Whether the controls accept input.
 * @param Function onValueChange Called with the edited value.
 * @param Function onDecrease Called when the decrement button is clicked.
 * @param Function onIncrease Called when the increment button is clicked.
 * @param Modifier modifier The modifier applied to the row.
 */
@Composable
private fun AttachmentRotationRow(
	axisLabel: String,
	value: Float,
	step: Float,
	enabled: Boolean,
	onValueChange: (Float) -> Unit,
	onDecrease: (FieldStepModifiers) -> Unit,
	onIncrease: (FieldStepModifiers) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current

	Row(
		modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(
			text = axisLabel,
			style = LocalEditorTypography.current.bodySmall,
			color = colors.textMuted,
			modifier = Modifier.width(18.dp),
		)
		AttachmentStepButton(
			label = UiStrings.attachmentStepDecrease,
			enabled = enabled,
			modifier = Modifier.width(30.dp),
			onClick = onDecrease,
		)
		Spacer(Modifier.width(3.dp))
		NumberField(
			value = value,
			onValueChange = onValueChange,
			range = -180f..180f,
			modifier = Modifier.weight(1f),
			decimals = 4,
			step = step,
			fineStep = 0.1f,
			enabled = enabled,
			onStep = { direction, modifiers ->
				if (direction > 0) {
					onIncrease(modifiers)
				} else {
					onDecrease(modifiers)
				}
			},
		)
		Spacer(Modifier.width(3.dp))
		AttachmentStepButton(
			label = UiStrings.attachmentStepIncrease,
			enabled = enabled,
			modifier = Modifier.width(30.dp),
			onClick = onIncrease,
		)
	}
}

/**
 * Draws a compact step button used by the position and rotation editors.
 *
 * @param String label The button label.
 * @param Boolean enabled Whether the button accepts clicks.
 * @param Function onClick Called with the keyboard modifiers when the button is clicked.
 * @param Modifier modifier The modifier applied to the button.
 */
@Composable
private fun AttachmentStepButton(
	label: String,
	enabled: Boolean,
	onClick: (FieldStepModifiers) -> Unit,
	modifier: Modifier = Modifier,
) {
	Button(
		label = label,
		enabled = enabled,
		onClick = {},
		onModifierClick = { modifiers -> onClick(pointerStepModifiers(modifiers)) },
		primary = false,
		modifier = modifier,
	)
}