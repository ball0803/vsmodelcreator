package at.vintagestory.modelcreator.ui.element

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.EditorState
import at.vintagestory.modelcreator.edit.updateUV
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.kit.StackPosition
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.FieldStack
import at.vintagestory.modelcreator.ui.kit.field.FieldStepModifiers
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.kit.field.PropertyCheckboxRow
import at.vintagestory.modelcreator.ui.kit.field.PropertyFieldRow
import at.vintagestory.modelcreator.ui.kit.field.SelectField
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.UiDialog
import at.vintagestory.modelcreator.ui.strings.UiStrings
import kotlin.math.max
import kotlin.math.round

/** An unbounded float range for element fields that clamp only in their edit callback. */
private val ELEMENT_UNBOUNDED_RANGE = Float.NEGATIVE_INFINITY..Float.POSITIVE_INFINITY

/** A non-negative float range for element sizes. */
private val ELEMENT_SIZE_RANGE = 0f..Float.POSITIVE_INFINITY

/**
 * Formats a number the way the Java panels showed it: at most two decimals, no trailing zeros.
 *
 * @param Double value The value to format.
 * @return String The display text.
 */
internal fun formatEditorNumber(value: Double): String {
	val rounded = round(value * 100.0) / 100.0

	if (rounded == 0.0) {
		return "0"
	}

	if (rounded % 1.0 == 0.0) {
		return rounded.toLong().toString()
	}

	return rounded.toString().trimEnd('0').trimEnd('.')
}

/**
 * Parses one numeric field value, rejecting blank, malformed, and non-finite input.
 *
 * @param String text The field text to parse.
 * @return Double? The parsed number, or null when the text is not a usable number.
 */
internal fun parseEditorNumber(text: String): Double? =
	text.trim().toDoubleOrNull()?.takeIf { parsed -> parsed.isFinite() }

/**
 * Parses one integer field value, rejecting blank and malformed input.
 *
 * @param String text The field text to parse.
 * @return Int? The parsed integer, or null when the text is not an integer.
 */
internal fun parseEditorInteger(text: String): Int? = text.trim().toIntOrNull()

/**
 * The rotation step for one element rotation control.
 *
 * The step buttons follow the Java sliders: 22.5 degrees per step until all angles are unlocked, then one
 * degree per step.
 *
 * @param Boolean allAngles Whether the document allows single-degree angle stepping.
 * @return Double The rotation step in degrees.
 */
internal fun elementRotationStep(allAngles: Boolean): Double =
	if (allAngles) {
		1.0
	} else {
		22.5
	}

/**
 * The signed delta of one element position step, preserving the Shift fine step.
 *
 * @param Int direction The step direction, one to increase or minus one to decrease.
 * @param Boolean shiftPressed Whether Shift was held for the fine step.
 * @return Double The signed position delta.
 */
internal fun elementPositionStepDelta(direction: Int, shiftPressed: Boolean): Double =
	direction * (if (shiftPressed) 0.1 else 1.0)

/**
 * Looks up the element selected in an editor state snapshot.
 *
 * @param EditorState editorState The editor state to read.
 * @return Element? The selected element, or null when none is selected or present.
 */
internal fun selectedElementOf(editorState: EditorState): Element? =
	editorState.selection.selectedElementId?.let { elementId -> editorState.document.findElement(elementId) }

/**
 * One labelled axis row: a right-aligned label and a kit numeric field that keeps the Shift fine step and
 * optional custom stepping.
 *
 * @param String label The axis label.
 * @param Double? value The current number, or null when no element is selected.
 * @param Boolean enabled Whether the field accepts edits.
 * @param Function onValueChange Called with each committed number.
 * @param Modifier modifier The layout modifier applied to the row.
 * @param StackPosition stackPosition The field's position in a stacked run of rows.
 * @param Float step The ordinary step magnitude.
 * @param Float fineStep The Shift fine-step magnitude.
 * @param Int decimals The fractional places shown.
 * @param String? unitSuffix An optional trailing unit shown in the idle field.
 * @param ClosedFloatingPointRange<Float> range The range the value is clamped to.
 * @param Boolean showFill Whether to draw the magnitude fill for a bounded range.
 * @param Function? onStep Optional custom step handler receiving the direction and keyboard modifiers.
 */
@Composable
private fun ElementAxisNumberRow(
	label: String,
	value: Double?,
	enabled: Boolean,
	onValueChange: (Double) -> Unit,
	modifier: Modifier = Modifier,
	stackPosition: StackPosition = StackPosition.Single,
	step: Float = 1f,
	fineStep: Float = 0.1f,
	decimals: Int = 2,
	unitSuffix: String? = null,
	range: ClosedFloatingPointRange<Float> = ELEMENT_UNBOUNDED_RANGE,
	showFill: Boolean = false,
	onStep: ((Int, FieldStepModifiers) -> Unit)? = null,
) {
	PropertyFieldRow(label = label, modifier = modifier) {
		NumberField(
			value = value?.toFloat() ?: 0f,
			onValueChange = { newValue -> onValueChange(newValue.toDouble()) },
			range = range,
			modifier = Modifier.fillMaxWidth(),
			decimals = decimals,
			step = step,
			fineStep = fineStep,
			unitSuffix = unitSuffix,
			showFill = showFill,
			enabled = enabled,
			stackPosition = stackPosition,
			onStep = onStep,
		)
	}
}

/**
 * The Cube tab containing the element size, position, rotation origin, rotation, and properties editors.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state when a modal step-parent dialog is available.
 */
@Composable
fun ElementPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	Column(
		modifier = modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(6.dp),
	) {
		ElementSizePanel(session = session, modifier = Modifier.fillMaxWidth())
		ElementPositionPanel(session = session, modifier = Modifier.fillMaxWidth())
		ElementRotationOriginPanel(session = session, modifier = Modifier.fillMaxWidth())
		ElementRotationPanel(session = session, modifier = Modifier.fillMaxWidth())
		ElementPropertiesPanel(session = session, modifier = Modifier.fillMaxWidth(), appState = appState)
	}
}

/**
 * The element size editor for width, height, and depth.
 *
 * Editing a size moves the `to` corner and refreshes the face UV rectangles, matching the Java panel.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun ElementSizePanel(session: EditorSession, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val element = selectedElementOf(editorState)
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.elementSectionSize,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			FieldStack(
				listOf(
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisX,
							value = element?.width,
							enabled = element != null,
							range = ELEMENT_SIZE_RANGE,
							stackPosition = stackPosition,
							onValueChange = { newWidth ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val clampedWidth = max(0.0, newWidth)
										val resized = current.copy(to = Vector3(current.from.x + clampedWidth, current.to.y, current.to.z))

										resized.updateUV(session.uvContext())
									}
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisY,
							value = element?.height,
							enabled = element != null,
							range = ELEMENT_SIZE_RANGE,
							stackPosition = stackPosition,
							onValueChange = { newHeight ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val clampedHeight = max(0.0, newHeight)
										val resized = current.copy(to = Vector3(current.to.x, current.from.y + clampedHeight, current.to.z))

										resized.updateUV(session.uvContext())
									}
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisZ,
							value = element?.depth,
							enabled = element != null,
							range = ELEMENT_SIZE_RANGE,
							stackPosition = stackPosition,
							onValueChange = { newDepth ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val clampedDepth = max(0.0, newDepth)
										val resized = current.copy(to = Vector3(current.to.x, current.to.y, current.from.z + clampedDepth))

										resized.updateUV(session.uvContext())
									}
								}
							},
						)
					},
				),
			)
		}
	}
}

/**
 * The element position editor for the starting corner.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun ElementPositionPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val element = selectedElementOf(editorState)
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.elementSectionPosition,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			FieldStack(
				listOf(
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisX,
							value = element?.from?.x,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newX ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = newX - current.from.x
										val moved =
											current.copy(
												from = current.from.copy(x = newX),
												to = current.to.copy(x = current.to.x + delta),
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
							onStep = { direction, modifiers ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = elementPositionStepDelta(direction, modifiers.shiftPressed)
										val moved =
											current.copy(
												from = current.from.copy(x = current.from.x + delta),
												to = current.to.copy(x = current.to.x + delta),
												originX = if (modifiers.ctrlPressed) current.originX else current.originX + delta,
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisY,
							value = element?.from?.y,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newY ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = newY - current.from.y
										val moved =
											current.copy(
												from = current.from.copy(y = newY),
												to = current.to.copy(y = current.to.y + delta),
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
							onStep = { direction, modifiers ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = elementPositionStepDelta(direction, modifiers.shiftPressed)
										val moved =
											current.copy(
												from = current.from.copy(y = current.from.y + delta),
												to = current.to.copy(y = current.to.y + delta),
												originY = if (modifiers.ctrlPressed) current.originY else current.originY + delta,
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisZ,
							value = element?.from?.z,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newZ ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = newZ - current.from.z
										val moved =
											current.copy(
												from = current.from.copy(z = newZ),
												to = current.to.copy(z = current.to.z + delta),
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
							onStep = { direction, modifiers ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current ->
										val delta = elementPositionStepDelta(direction, modifiers.shiftPressed)
										val moved =
											current.copy(
												from = current.from.copy(z = current.from.z + delta),
												to = current.to.copy(z = current.to.z + delta),
												originZ = if (modifiers.ctrlPressed) current.originZ else current.originZ + delta,
											)

										moved.updateUV(session.uvContext())
									}
								}
							},
						)
					},
				),
			)
		}
	}
}

/**
 * The element rotation origin editor.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun ElementRotationOriginPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val element = selectedElementOf(editorState)
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.elementSectionOrigin,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			FieldStack(
				listOf(
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisX,
							value = element?.originX,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newOrigin ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(originX = newOrigin) }
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisY,
							value = element?.originY,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newOrigin ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(originY = newOrigin) }
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisZ,
							value = element?.originZ,
							enabled = element != null,
							stackPosition = stackPosition,
							onValueChange = { newOrigin ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(originZ = newOrigin) }
								}
							},
						)
					},
				),
			)
		}
	}
}

/**
 * The element rotation editor for the three axes.
 *
 * The step buttons follow the Java sliders: 22.5 degrees per step until all angles are unlocked,
 * then one degree per step.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun ElementRotationPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val element = selectedElementOf(editorState)
	val rotationStep = elementRotationStep(editorState.document.allAngles).toFloat()
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.elementSectionRotation,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			FieldStack(
				listOf(
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisX,
							value = element?.rotationX,
							enabled = element != null,
							step = rotationStep,
							fineStep = 0.1f,
							unitSuffix = "°",
							stackPosition = stackPosition,
							onValueChange = { newRotation ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(rotationX = newRotation) }
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisY,
							value = element?.rotationY,
							enabled = element != null,
							step = rotationStep,
							fineStep = 0.1f,
							unitSuffix = "°",
							stackPosition = stackPosition,
							onValueChange = { newRotation ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(rotationY = newRotation) }
								}
							},
						)
					},
					{ stackPosition ->
						ElementAxisNumberRow(
							label = UiStrings.elementAxisZ,
							value = element?.rotationZ,
							enabled = element != null,
							step = rotationStep,
							fineStep = 0.1f,
							unitSuffix = "°",
							stackPosition = stackPosition,
							onValueChange = { newRotation ->
								val elementId = element?.name

								if (elementId != null) {
									session.updateElement(elementId) { current -> current.copy(rotationZ = newRotation) }
								}
							},
						)
					},
				),
			)
			PropertyCheckboxRow(
				checked = element?.rescale ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current -> current.copy(rescale = checked) }
					}
				},
				label = UiStrings.elementRotationRescale,
				enabled = element != null,
			)
		}
	}
}

/**
 * The element properties editor for shading, color maps, render pass, depth offset, and step parent.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state when the modal step-parent chooser is available.
 */
@Composable
fun ElementPropertiesPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val editorState by session.state.collectAsState()
	val document = editorState.document
	val element = selectedElementOf(editorState)
	val renderPassOptions =
		listOf(
			UiStrings.elementRenderPassDefault,
			UiStrings.elementRenderPassOpaque,
			UiStrings.elementRenderPassOpaqueNoCull,
			UiStrings.elementRenderPassBlendNoCull,
			UiStrings.elementRenderPassTransparent,
			UiStrings.elementRenderPassLiquid,
			UiStrings.elementRenderPassTopSoil,
			UiStrings.elementRenderPassMeta,
		)
	val candidateElements = remember(document.rootElements) { document.flattenElements() }
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.elementSectionProperties,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			PropertyCheckboxRow(
				checked = element?.shade ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current -> current.copy(shade = checked) }
					}
				},
				label = UiStrings.elementPropertiesShade,
				enabled = element != null,
			)
			PropertyCheckboxRow(
				checked = element?.gradientShade ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current -> current.copy(gradientShade = checked) }
					}
				},
				label = UiStrings.elementPropertiesGradientShade,
				enabled = element != null,
			)
			PropertyCheckboxRow(
				checked = element?.renderInEditor ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current -> current.copy(renderInEditor = checked) }
					}
				},
				label = UiStrings.elementPropertiesRenderInEditor,
				enabled = element != null,
			)

			PropertyFieldRow(label = UiStrings.elementPropertiesClimateColorMap) {
				TextField(
					value = element?.climateColorMap ?: "",
					onValueChange = { newValue ->
						val elementId = element?.name

						if (elementId != null) {
							session.updateElement(elementId) { current -> current.copy(climateColorMap = newValue) }
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = element != null,
				)
			}
			PropertyFieldRow(label = UiStrings.elementPropertiesSeasonColorMap) {
				TextField(
					value = element?.seasonColorMap ?: "",
					onValueChange = { newValue ->
						val elementId = element?.name

						if (elementId != null) {
							session.updateElement(elementId) { current -> current.copy(seasonColorMap = newValue) }
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = element != null,
				)
			}

			PropertyFieldRow(label = UiStrings.elementPropertiesRenderPass) {
				SelectField(
					selected = element?.renderPass ?: -1,
					options = (-1..6).toList(),
					label = { optionIndex -> renderPassOptions.getOrElse(optionIndex + 1) { UiStrings.elementRenderPassDefault } },
					onSelect = { optionIndex ->
						val elementId = element?.name

						if (elementId != null) {
							session.updateElement(elementId) { current -> current.copy(renderPass = optionIndex) }
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = element != null,
				)
			}

			PropertyFieldRow(label = UiStrings.elementPropertiesZOffset) {
				NumberField(
					value = element?.zOffset ?: 0,
					onValueChange = { newOffset ->
						val elementId = element?.name

						if (elementId != null) {
							session.updateElement(elementId) { current -> current.copy(zOffset = newOffset) }
						}
					},
					range = Int.MIN_VALUE..Int.MAX_VALUE,
					modifier = Modifier.fillMaxWidth(),
					step = 1,
					fineStep = 1,
					showFill = false,
					enabled = element != null,
				)
			}

			PropertyFieldRow(label = UiStrings.elementPropertiesStepParent) {
				if (appState != null) {
					Button(
						label = element?.stepParentId?.value ?: UiStrings.elementPropertiesStepParentUnset,
						onClick = {
							val elementId = element?.name

							if (elementId != null) {
								appState.showDialog(UiDialog.StepParent(elementId))
							}
						},
						modifier = Modifier.fillMaxWidth(),
						primary = false,
						enabled = element != null,
					)
				} else {
					val stepParentOptions: List<ElementId?> =
						listOf<ElementId?>(null) +
							candidateElements
								.filter { candidate -> candidate.name != element?.name }
								.map { candidate -> candidate.name }

					SelectField(
						selected = element?.stepParentId,
						options = stepParentOptions,
						label = { candidate -> candidate?.value ?: UiStrings.elementPropertiesStepParentUnset },
						onSelect = { candidate ->
							val elementId = element?.name

							if (elementId != null) {
								if (candidate == null) {
									session.clearStepParent(elementId)
								} else {
									session.setStepParent(elementId, candidate)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						enabled = element != null,
					)
				}
			}
		}
	}
}