package at.vintagestory.modelcreator.ui.face

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.firstEnabledFace
import at.vintagestory.modelcreator.edit.moveTexUV
import at.vintagestory.modelcreator.edit.updateUV
import at.vintagestory.modelcreator.edit.voxelToPixelScale
import at.vintagestory.modelcreator.edit.withAutoUnwrap
import at.vintagestory.modelcreator.edit.withRotation
import at.vintagestory.modelcreator.edit.withTexUVStart
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.ui.element.selectedElementOf
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.ThumbnailSlot
import at.vintagestory.modelcreator.ui.kit.Tooltip
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.chip.DropdownChip
import at.vintagestory.modelcreator.ui.kit.chip.DropdownChipStyle
import at.vintagestory.modelcreator.ui.kit.chip.PopupPanel
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.FieldStepModifiers
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.kit.field.PropertyCheckboxRow
import at.vintagestory.modelcreator.ui.kit.field.PropertyFieldRow
import at.vintagestory.modelcreator.ui.kit.field.SelectField
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.HoveredFaceVertex
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon
import at.vintagestory.modelcreator.ui.transform.applyElementTransform
import at.vintagestory.modelcreator.ui.transform.findElementPath
import at.vintagestory.modelcreator.ui.transform.identityMatrix
import at.vintagestory.modelcreator.ui.transform.multiplyMatrixVector
import at.vintagestory.modelcreator.ui.transform.rotatedFaceOrder
import at.vintagestory.modelcreator.ui.uv.uvStepSize
import kotlin.math.roundToInt

/** An unbounded float range for face and UV fields. */
private val FACE_UNBOUNDED_RANGE = Float.NEGATIVE_INFINITY..Float.POSITIVE_INFINITY

/** The largest height a face choice popup grows before it scrolls. */
private val FACE_CHOICE_POPUP_MAX_HEIGHT = 260.dp

/**
 * Converts a pointer event's keyboard modifiers into the field step modifiers the kit uses.
 *
 * @return FieldStepModifiers The matching shift, control, and alt flags.
 */
internal fun PointerKeyboardModifiers.toFieldStepModifiers(): FieldStepModifiers =
	FieldStepModifiers(
		shiftPressed = isShiftPressed,
		ctrlPressed = isCtrlPressed,
		altPressed = isAltPressed,
	)

/**
 * Mutable holder for the keyboard modifiers of the most recent pointer event over a control.
 */
private class FacePointerModifierTracker {
	/** The keyboard modifiers from the most recent pointer event. */
	var modifiers: FieldStepModifiers = FieldStepModifiers.None
}

/**
 * Records pointer keyboard modifiers on the initial pass without consuming events, so a descendant
 * clickable still receives its normal click.
 *
 * @param FacePointerModifierTracker tracker The holder updated by pointer events.
 * @return Modifier The modifier with the pointer listener attached.
 */
private fun Modifier.trackFacePointerModifiers(tracker: FacePointerModifierTracker): Modifier =
	pointerInput(tracker) {
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent(PointerEventPass.Initial)
				tracker.modifiers = event.keyboardModifiers.toFieldStepModifiers()
			}
		}
	}

/**
 * Returns the localized label for one block side.
 *
 * @param BlockFacing side The side to label.
 * @return String The localized side name.
 */
internal fun faceLabel(side: BlockFacing): String =
	when (side) {
		BlockFacing.NORTH -> {
			UiStrings.faceSideNorth
		}

		BlockFacing.EAST -> {
			UiStrings.faceSideEast
		}

		BlockFacing.SOUTH -> {
			UiStrings.faceSideSouth
		}

		BlockFacing.WEST -> {
			UiStrings.faceSideWest
		}

		BlockFacing.UP -> {
			UiStrings.faceSideUp
		}

		BlockFacing.DOWN -> {
			UiStrings.faceSideDown
		}
	}

/**
 * Converts one face rotation choice in degrees to its stored quarter-turn index.
 *
 * @param Float degrees The selected rotation in degrees.
 * @return Int The clamped rotation index in 0..3.
 */
internal fun faceRotationIndexForDegrees(degrees: Float): Int = (degrees / 90f).roundToInt().coerceIn(0, 3)

/**
 * Derives the four wind height values a face gets when its wind mode is changed.
 *
 * This ports the Java FacePropertiesPanel.getWindData vertex transform over the root-to-element
 * ancestor matrix chain.
 *
 * @param List<Element> rootElements The document forest supplying ancestor transforms.
 * @param ElementId elementId The element owning the face.
 * @param BlockFacing side The face side whose corners are measured.
 * @return List<Int>? The four integer heights, or null when the element is absent.
 */
internal fun deriveFaceWindData(
	rootElements: List<Element>,
	elementId: ElementId,
	side: BlockFacing,
): List<Int>? {
	val path = findElementPath(rootElements, elementId) ?: return null

	return deriveFaceWindData(path, side)
}

/**
 * Derives one face's wind height values from an explicit root-to-element path.
 *
 * @param List<Element> path The root-to-element path including the owning element last.
 * @param BlockFacing side The face side whose corners are measured.
 * @return List<Int> The four integer heights in vertex order.
 */
internal fun deriveFaceWindData(path: List<Element>, side: BlockFacing): List<Int> {
	var matrix = identityMatrix()

	for (element in path) {
		matrix = applyElementTransform(matrix, element)
	}

	val element = path.last()
	val sizeX = element.width.toFloat()
	val sizeY = element.height.toFloat()
	val sizeZ = element.depth.toFloat()
	val centerX = sizeX / 2f
	val centerY = sizeY / 2f
	val centerZ = sizeZ / 2f
	val coordIndex = side.index * 12
	val windData = IntArray(4)

	for (vertexIndex in 0 until 4) {
		val cubeIndex = coordIndex + vertexIndex * 3
		val vertexX = centerX + sizeX * Face.cubeVertices[cubeIndex] / 2f
		val vertexY = centerY + sizeY * Face.cubeVertices[cubeIndex + 1] / 2f
		val vertexZ = centerZ + sizeZ * Face.cubeVertices[cubeIndex + 2] / 2f
		val transformed = multiplyMatrixVector(matrix, floatArrayOf(vertexX, vertexY, vertexZ, 1f))

		windData[vertexIndex] = (transformed[1] / 16f).toInt()
	}

	return windData.toList()
}

/**
 * Applies one wind-mode picker change to the selected face and derives its wind height data.
 *
 * @param List<Element> rootElements The document forest supplying ancestor transforms.
 * @param ElementId elementId The element owning the face.
 * @param Element element The current element snapshot to transform.
 * @param BlockFacing side The selected face side.
 * @param Int vertexIndex The selected wind vertex index.
 * @param Int newMode The wind mode number, with minus one meaning Default.
 * @param Boolean allFaces Whether Shift and Ctrl request the mode on every enabled face.
 * @return Element The element with updated wind modes and derived wind data.
 */
internal fun applyWindModeChange(
	rootElements: List<Element>,
	elementId: ElementId,
	element: Element,
	side: BlockFacing,
	vertexIndex: Int,
	newMode: Int,
	allFaces: Boolean,
): Element {
	val updatedFaces = LinkedHashMap<BlockFacing, Face>(element.faces)

	for ((sideKey, face) in element.faces) {
		updatedFaces[sideKey] = face
	}

	val selectedFace = element.face(side)
	val selectedModes = ensureWindModeList(selectedFace.windModes)

	selectedModes[vertexIndex] = newMode
	updatedFaces[side] = selectedFace.copy(windModes = selectedModes.toList())

	if (allFaces) {
		for ((sideKey, face) in element.faces) {
			if (!face.enabled) {
				continue
			}

			val modes = ensureWindModeList(face.windModes)

			for (modeIndex in 0 until 4) {
				modes[modeIndex] = newMode
			}

			updatedFaces[sideKey] = face.copy(windModes = modes.toList())
		}
	}

	val ancestorPath = findElementPath(rootElements, elementId)?.dropLast(1).orEmpty()
	val currentPath = ancestorPath + element
	val targetSides = if (allFaces) BlockFacing.entries else listOf(side)

	for (targetSide in targetSides) {
		val face = updatedFaces.getValue(targetSide)
		val windData = deriveFaceWindData(currentPath, targetSide)

		if (face.windData != null || windData.any { value -> value != 0 }) {
			updatedFaces[targetSide] = face.copy(windData = windData)
		}
	}

	return element.copy(faces = updatedFaces)
}

/**
 * Copies a face wind mode list into a mutable four-entry list.
 *
 * @param List<Int>? modes The existing modes, or null for all Default entries.
 * @return MutableList<Int> The mutable four-entry mode list.
 */
private fun ensureWindModeList(modes: List<Int>?): MutableList<Int> {
	val result = (modes ?: listOf(-1, -1, -1, -1)).toMutableList()

	while (result.size < 4) {
		result.add(-1)
	}

	return result
}

/**
 * Assigns one texture code to an element's faces and optionally to all descendant faces.
 *
 * @param Element element The element subtree to update.
 * @param TextureCode textureCode The code to assign, with an empty code clearing the face.
 * @param Boolean recursive Whether descendant elements are also updated.
 * @return Element The updated element subtree.
 */
internal fun applyTextureCodeToElement(
	element: Element,
	textureCode: TextureCode,
	recursive: Boolean,
): Element {
	val updatedFaces = element.faces.mapValues { entry -> entry.value.copy(textureCode = textureCode) }
	val updatedChildren =
		if (recursive) {
			element.children.map { child -> applyTextureCodeToElement(child, textureCode, true) }
		} else {
			element.children
		}

	return element.copy(faces = updatedFaces, children = updatedChildren)
}

/**
 * Builds the unwrap-order option labels for the current Saraty mode and element rotation.
 *
 * @param Boolean saratyMode Whether the uvRotateRename preference is enabled.
 * @param List<BlockFacing> rotatedFaces The rotated facing per original side.
 * @return List<String> The labels in unwrap mode index order.
 */
internal fun unwrapOrderLabels(saratyMode: Boolean, rotatedFaces: List<BlockFacing>): List<String> {
	val labels = ArrayList<String>()
	val orderedSides = rotatedFaces.take(6).ifEmpty { BlockFacing.entries }

	labels.add(UiStrings.faceUnwrapCompact)

	if (saratyMode) {
		for (side in orderedSides) {
			labels.add(UiStrings.faceUnwrapSideFront(side.displayName))
		}

		labels.add(UiStrings.faceUnwrapSideFrontSaraty(orderedSides.getOrElse(4) { BlockFacing.UP }.displayName))
	} else {
		labels.add(UiStrings.faceUnwrapNorthFront)
		labels.add(UiStrings.faceUnwrapEastFront)
		labels.add(UiStrings.faceUnwrapSouthFront)
		labels.add(UiStrings.faceUnwrapWestFront)
		labels.add(UiStrings.faceUnwrapUpFront)
		labels.add(UiStrings.faceUnwrapDownFront)
	}

	return labels
}

/**
 * One labelled numeric row using the kit's compact field.
 *
 * @param String label The field label.
 * @param Double? value The current number, or null when no face is selected.
 * @param Boolean enabled Whether the field accepts edits.
 * @param Function onValueChange Called with each committed number.
 * @param Modifier modifier The layout modifier applied to the row.
 * @param Float step The ordinary step magnitude.
 * @param Float fineStep The Shift fine-step magnitude.
 * @param Int decimals The fractional places shown.
 * @param String? unitSuffix An optional trailing unit shown in the idle field.
 * @param ClosedFloatingPointRange<Float> range The range the value is clamped to.
 * @param Function? onStep Optional custom step handler receiving the direction and keyboard modifiers.
 */
@Composable
private fun FaceNumberRow(
	label: String,
	value: Double?,
	enabled: Boolean,
	onValueChange: (Double) -> Unit,
	modifier: Modifier = Modifier,
	step: Float = 1f,
	fineStep: Float = 0.1f,
	decimals: Int = 2,
	unitSuffix: String? = null,
	range: ClosedFloatingPointRange<Float> = FACE_UNBOUNDED_RANGE,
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
			showFill = false,
			enabled = enabled,
			onStep = onStep,
		)
	}
}

/**
 * A checkbox row whose toggle also receives the pointer's keyboard modifiers.
 *
 * @param String label The checkbox label.
 * @param Boolean checked The current state.
 * @param Boolean enabled Whether the checkbox accepts clicks.
 * @param Function onCheckedChange Called with the next state and the active keyboard modifiers.
 */
@Composable
private fun ModifierCheckboxRow(
	label: String,
	checked: Boolean,
	enabled: Boolean,
	onCheckedChange: (Boolean, FieldStepModifiers) -> Unit,
) {
	val tracker = remember { FacePointerModifierTracker() }

	Box(modifier = Modifier.fillMaxWidth().trackFacePointerModifiers(tracker)) {
		PropertyCheckboxRow(
			checked = checked,
			onCheckedChange = { next -> onCheckedChange(next, tracker.modifiers) },
			label = label,
			enabled = enabled,
		)
	}
}

/**
 * One selectable row in a face choice popup, reporting hover and carrying pointer modifiers on select.
 *
 * @param String label The option label.
 * @param Boolean selected Whether this option is the current value.
 * @param Function onSelect Called with the click's active keyboard modifiers.
 * @param Function? onHoverChange Reports hover changes, or null when hover is not tracked.
 */
@Composable
private fun FaceChoiceOptionRow(
	label: String,
	selected: Boolean,
	onSelect: (FieldStepModifiers) -> Unit,
	onHoverChange: ((Boolean) -> Unit)? = null,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val icons = LocalEditorIcons.current
	val tracker = remember { FacePointerModifierTracker() }
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()

	LaunchedEffect(hovered) {
		onHoverChange?.invoke(hovered)
	}

	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.height(24.dp)
				.background(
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
					},
				).hoverable(interaction)
				.trackFacePointerModifiers(tracker)
				.clickable(interactionSource = interaction, indication = null) { onSelect(tracker.modifiers) }
				.padding(horizontal = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(
			text = label,
			style = typography.bodySmall,
			color = if (selected) colors.selectionText else colors.text,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.weight(1f),
		)

		if (selected) {
			Spacer(modifier = Modifier.width(4.dp))
			Canvas(modifier = Modifier.size(12.dp)) {
				drawIcon(icons.check, colors.accent)
			}
		}
	}
}

/**
 * A field-styled dropdown over a scrollable popup list of options, used where a choice needs hover
 * reporting or pointer keyboard modifiers that the plain select field does not carry.
 *
 * @param String contentDescription The accessible label and tooltip for the dropdown chip.
 * @param List<String> options The option labels in display order.
 * @param Int selectedIndex The selected option index.
 * @param Boolean enabled Whether the dropdown accepts input.
 * @param Function onSelect Called with the chosen option index and active keyboard modifiers.
 * @param Modifier modifier The layout modifier applied to the chip.
 * @param Function? onHoverOption Reports the hovered option index, or null when none is hovered.
 */
@Composable
private fun FaceChoiceDropdown(
	contentDescription: String,
	options: List<String>,
	selectedIndex: Int,
	enabled: Boolean,
	onSelect: (Int, FieldStepModifiers) -> Unit,
	modifier: Modifier = Modifier,
	onHoverOption: ((Int?) -> Unit)? = null,
) {
	val safeIndex = selectedIndex.coerceIn(0, options.lastIndex.coerceAtLeast(0))
	val hoverCallback = onHoverOption
	var expanded by remember { mutableStateOf(false) }

	LaunchedEffect(enabled) {
		if (!enabled) {
			expanded = false
			hoverCallback?.invoke(null)
		}
	}

	if (hoverCallback != null) {
		DisposableEffect(Unit) {
			onDispose { hoverCallback.invoke(null) }
		}
	}

	DropdownChip(
		expanded = expanded,
		onExpandRequest = {
			if (enabled) {
				expanded = true
			}
		},
		contentDescription = contentDescription,
		modifier = modifier,
		label = options.getOrElse(safeIndex) { "" },
		enabled = enabled,
		style = DropdownChipStyle.Field,
	) {
		PopupPanel(
			onDismissRequest = {
				expanded = false
				hoverCallback?.invoke(null)
			},
			minContentWidth = 140.dp,
		) {
			val scrollState = rememberScrollState()

			Box(modifier = Modifier.heightIn(max = FACE_CHOICE_POPUP_MAX_HEIGHT)) {
				Column(modifier = Modifier.verticalScroll(scrollState)) {
					for ((optionIndex, optionLabel) in options.withIndex()) {
						FaceChoiceOptionRow(
							label = optionLabel,
							selected = optionIndex == safeIndex,
							onSelect = { modifiers ->
								expanded = false
								hoverCallback?.invoke(null)
								onSelect(optionIndex, modifiers)
							},
							onHoverChange =
								hoverCallback?.let { callback ->
									{ hovered ->
										callback(if (hovered) optionIndex else null)
									}
								},
						)
					}
				}

				VerticalScrollbarOverlay(scrollState)
			}
		}
	}
}

/**
 * The Face tab containing the side selector, UV editor, texture chooser, and face properties.
 *
 * @param EditorSession session The editing session holding the selected face.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state supplying settings and texture previews.
 */
@Composable
fun FacePanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val editorState by session.state.collectAsState()
	val document = editorState.document
	val element = selectedElementOf(editorState)
	val selectedFace = editorState.selection.selectedFace ?: element?.firstEnabledFace()
	val face = if (element != null && selectedFace != null) element.faces[selectedFace] else null
	val manualUnwrap =
		!document.entityTextureMode ||
			element == null ||
			!element.autoUnwrap ||
			(face != null && !face.autoUV)

	Column(
		modifier = modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(6.dp),
	) {
		ElementUVPanel(session = session, modifier = Modifier.fillMaxWidth(), appState = appState)
		FaceSidePanel(
			session = session,
			enabled = element != null,
			selectedSide = selectedFace,
			modifier = Modifier.fillMaxWidth(),
		)
		FaceTexturePanel(session = session, modifier = Modifier.fillMaxWidth(), appState = appState)

		if (manualUnwrap) {
			FaceUVPanel(session = session, modifier = Modifier.fillMaxWidth())
		}

		FacePropertiesPanel(session = session, modifier = Modifier.fillMaxWidth(), appState = appState)
	}
}

/**
 * Draws the side selector that picks the face edited by the Face tab.
 *
 * @param EditorSession session The editing session holding the face selection.
 * @param Boolean enabled Whether a face can be selected.
 * @param BlockFacing? selectedSide The currently selected side, or null when none is selected.
 * @param Modifier modifier The modifier applied to the side panel.
 */
@Composable
private fun FaceSidePanel(
	session: EditorSession,
	enabled: Boolean,
	selectedSide: BlockFacing?,
	modifier: Modifier = Modifier,
) {
	var expanded by remember { mutableStateOf(true) }
	val sideOptions = BlockFacing.entries.map { side -> faceLabel(side) }
	val selectedSideIndex = selectedSide?.let { side -> BlockFacing.entries.indexOf(side) } ?: 0

	SectionCard(
		title = UiStrings.faceSectionSide,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		FaceChoiceDropdown(
			contentDescription = UiStrings.faceSectionSide,
			options = sideOptions,
			selectedIndex = selectedSideIndex,
			enabled = enabled,
			onSelect = { optionIndex, _ ->
				session.selectFace(BlockFacing.entries[optionIndex])
			},
			modifier = Modifier.fillMaxWidth(),
		)
	}
}

/**
 * The element's own UV origin editor shown in entity texturing mode.
 *
 * @param EditorSession session The editing session holding the selected element.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state supplying the Saraty mode setting.
 */
@Composable
fun ElementUVPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val editorState by session.state.collectAsState()
	val settingsState = appState?.settings?.collectAsState()

	if (!editorState.document.entityTextureMode) {
		return
	}

	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val element = selectedElementOf(editorState)
	val autoUnwrapEnabled = element != null && element.autoUnwrap
	val saratyMode = settingsState?.value?.uvRotateRename ?: true
	val rotatedFaces =
		remember(editorState.document.rootElements, element?.name) {
			val elementId = element?.name

			if (elementId != null) {
				rotatedFaceOrder(editorState.document.rootElements, elementId)
			} else {
				BlockFacing.entries
			}
		}
	val unwrapOptions = remember(saratyMode, rotatedFaces) { unwrapOrderLabels(saratyMode, rotatedFaces) }
	val selectedSide = editorState.selection.selectedFace ?: element?.firstEnabledFace()
	val selectedFace = if (element != null && selectedSide != null) element.faces[selectedSide] else null
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.faceSectionElementUv,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name) {
			PropertyCheckboxRow(
				checked = element?.autoUnwrap ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current ->
							current.withAutoUnwrap(checked).updateUV(session.uvContext())
						}
					}
				},
				label = UiStrings.faceElementUvAutoUnwrap,
				enabled = element != null,
			)
			Text(
				text = UiStrings.faceElementUvPositionTitle,
				style = typography.bodySmall,
				color = if (autoUnwrapEnabled) colors.text else colors.textDisabled,
			)
			FaceNumberRow(
				label = UiStrings.elementAxisX,
				value = element?.texUStart,
				enabled = autoUnwrapEnabled,
				onValueChange = { newStartU ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current ->
							current.withTexUVStart(newStartU, current.texVStart, session.uvContext())
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null) {
						val stepSize =
							uvStepSize(
								horizontal = true,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = selectedFace?.snapUV ?: true,
								pixelsPerVoxelU = selectedFace?.voxelToPixelScale(session.uvContext())?.width ?: 1.0,
								pixelsPerVoxelV = selectedFace?.voxelToPixelScale(session.uvContext())?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							if (modifiers.altPressed) {
								current.moveTexUV(stepSize, 0.0)
							} else {
								current.withTexUVStart(current.texUStart + stepSize, current.texVStart, session.uvContext())
							}
						}
					}
				},
			)
			FaceNumberRow(
				label = UiStrings.elementAxisY,
				value = element?.texVStart,
				enabled = autoUnwrapEnabled,
				onValueChange = { newStartV ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current ->
							current.withTexUVStart(current.texUStart, newStartV, session.uvContext())
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null) {
						val stepSize =
							uvStepSize(
								horizontal = false,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = selectedFace?.snapUV ?: true,
								pixelsPerVoxelU = selectedFace?.voxelToPixelScale(session.uvContext())?.width ?: 1.0,
								pixelsPerVoxelV = selectedFace?.voxelToPixelScale(session.uvContext())?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							if (modifiers.altPressed) {
								current.moveTexUV(0.0, stepSize)
							} else {
								current.withTexUVStart(current.texUStart, current.texVStart + stepSize, session.uvContext())
							}
						}
					}
				},
			)
			PropertyFieldRow(label = UiStrings.faceElementUvUnwrapOrder) {
				SelectField(
					selected = (element?.unwrapMode ?: 0).coerceIn(0, unwrapOptions.lastIndex),
					options = unwrapOptions.indices.toList(),
					label = { optionIndex -> unwrapOptions.getOrElse(optionIndex) { "" } },
					onSelect = { optionIndex ->
						val elementId = element?.name

						if (elementId != null) {
							session.updateElement(elementId) { current ->
								current.copy(unwrapMode = optionIndex).updateUV(session.uvContext())
							}
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = autoUnwrapEnabled,
				)
			}
			PropertyCheckboxRow(
				checked = (element?.unwrapRotation ?: 0) > 0,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null) {
						session.updateElement(elementId) { current ->
							current.copy(unwrapRotation = if (checked) 1 else 0).updateUV(session.uvContext())
						}
					}
				},
				label = UiStrings.faceElementUvAlternateUnwrap,
				enabled = autoUnwrapEnabled,
			)
		}
	}
}

/**
 * The selected face's UV rectangle editor.
 *
 * @param EditorSession session The editing session holding the selected face.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun FaceUVPanel(session: EditorSession, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val element = selectedElementOf(editorState)
	val side = editorState.selection.selectedFace ?: element?.firstEnabledFace()
	val face = if (element != null && side != null) element.faces[side] else null
	val uvContext = session.uvContext()
	val scale = face?.voxelToPixelScale(uvContext)
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.faceSectionUv,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name, side) {
			FaceNumberRow(
				label = UiStrings.faceUvStartU,
				value = face?.textureU,
				enabled = face != null,
				onValueChange = { newStartU ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)
							val nextFace =
								currentFace.copy(textureU = newStartU).updateUV(current, session.uvContext())

							current.copy(faces = current.faces + (side to nextFace))
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						val stepSize =
							uvStepSize(
								horizontal = true,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = face?.snapUV ?: true,
								pixelsPerVoxelU = scale?.width ?: 1.0,
								pixelsPerVoxelV = scale?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							if (modifiers.altPressed) {
								current.moveTexUV(stepSize, 0.0)
							} else {
								val currentFace = current.face(side)
								val nextFace =
									currentFace
										.copy(textureU = currentFace.textureU + stepSize)
										.updateUV(current, session.uvContext())

								current.copy(faces = current.faces + (side to nextFace))
							}
						}
					}
				},
			)
			FaceNumberRow(
				label = UiStrings.faceUvStartV,
				value = face?.textureV,
				enabled = face != null,
				onValueChange = { newStartV ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)
							val nextFace =
								currentFace.copy(textureV = newStartV).updateUV(current, session.uvContext())

							current.copy(faces = current.faces + (side to nextFace))
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						val stepSize =
							uvStepSize(
								horizontal = false,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = face?.snapUV ?: true,
								pixelsPerVoxelU = scale?.width ?: 1.0,
								pixelsPerVoxelV = scale?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							if (modifiers.altPressed) {
								current.moveTexUV(0.0, stepSize)
							} else {
								val currentFace = current.face(side)
								val nextFace =
									currentFace
										.copy(textureV = currentFace.textureV + stepSize)
										.updateUV(current, session.uvContext())

								current.copy(faces = current.faces + (side to nextFace))
							}
						}
					}
				},
			)
			FaceNumberRow(
				label = UiStrings.faceUvEndU,
				value = face?.textureUEnd,
				enabled = face != null,
				onValueChange = { newEndU ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)

							if (currentFace.textureUEnd == newEndU) {
								current
							} else {
								val updatedFace = currentFace.copy(textureUEnd = newEndU, autoUV = false)

								current.copy(faces = current.faces + (side to updatedFace))
							}
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null && !modifiers.altPressed) {
						val stepSize =
							uvStepSize(
								horizontal = true,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = face?.snapUV ?: true,
								pixelsPerVoxelU = scale?.width ?: 1.0,
								pixelsPerVoxelV = scale?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)
							val nextFace =
								currentFace
									.copy(textureUEnd = currentFace.textureUEnd + stepSize)
									.updateUV(current, session.uvContext())

							current.copy(faces = current.faces + (side to nextFace))
						}
					}
				},
			)
			FaceNumberRow(
				label = UiStrings.faceUvEndV,
				value = face?.textureVEnd,
				enabled = face != null,
				onValueChange = { newEndV ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)

							if (currentFace.textureVEnd == newEndV) {
								current
							} else {
								val updatedFace = currentFace.copy(textureVEnd = newEndV, autoUV = false)

								current.copy(faces = current.faces + (side to updatedFace))
							}
						}
					}
				},
				onStep = { direction, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null && !modifiers.altPressed) {
						val stepSize =
							uvStepSize(
								horizontal = false,
								direction = direction,
								shiftPressed = modifiers.shiftPressed,
								ctrlPressed = modifiers.ctrlPressed,
								snapUV = face?.snapUV ?: true,
								pixelsPerVoxelU = scale?.width ?: 1.0,
								pixelsPerVoxelV = scale?.height ?: 1.0,
							)

						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)
							val nextFace =
								currentFace
									.copy(textureVEnd = currentFace.textureVEnd + stepSize)
									.updateUV(current, session.uvContext())

							current.copy(faces = current.faces + (side to nextFace))
						}
					}
				},
			)
			FaceNumberRow(
				label = UiStrings.faceSectionRotation,
				value = ((face?.rotation ?: 0) * 90).toDouble(),
				enabled = face != null,
				step = 90f,
				fineStep = 90f,
				decimals = 0,
				unitSuffix = "°",
				range = 0f..270f,
				onValueChange = { newDegrees ->
					val elementId = element?.name
					val rotationIndex = faceRotationIndexForDegrees(newDegrees.toFloat())

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)
							val nextFace = currentFace.withRotation(rotationIndex, current, session.uvContext())

							current.copy(faces = current.faces + (side to nextFace))
						}
					}
				},
			)
		}
	}
}

/**
 * The selected face's texture assignment widget with a live preview and texture clipboard actions.
 *
 * @param EditorSession session The editing session holding the selected face.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state supplying texture previews and the texture clipboard.
 */
@Composable
fun FaceTexturePanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val editorState by session.state.collectAsState()
	val document = editorState.document
	val element = selectedElementOf(editorState)
	val side = editorState.selection.selectedFace ?: element?.firstEnabledFace()
	val face = if (element != null && side != null) element.faces[side] else null
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val textureCodes = document.texturesByCode.keys.toList()
	val currentCode = face?.textureCode
	val currentMissing = currentCode != null && currentCode.value.isNotEmpty() && currentCode !in document.texturesByCode
	val clipboardState = appState?.textureClipboard?.collectAsState()
	val clipboardCode = clipboardState?.value
	val previewRevisionState = appState?.textureRevision?.collectAsState()
	val previewSettingsState = appState?.settings?.collectAsState()
	val previewRevision = previewRevisionState?.value ?: 0
	val previewTexturePath = previewSettingsState?.value?.texturePath ?: ""
	val previewBitmap =
		remember(currentCode, document.texturesByCode, previewRevision, previewTexturePath, appState) {
			appState?.textureBitmap(currentCode)
		}
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.faceSectionTexture,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name, side) {
			Surface(
				modifier = Modifier.fillMaxWidth().height(96.dp),
				color = colors.controlBackground,
				shape = LocalEditorShapes.current.small,
				border = BorderStroke(1.dp, colors.controlBorder),
			) {
				Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
					if (previewBitmap != null) {
						ThumbnailSlot(thumbnail = previewBitmap, size = 96.dp)
					} else {
						Text(
							text =
								if (currentMissing) {
									UiStrings.faceTextureMissing
								} else if (currentCode == null || currentCode.value.isEmpty()) {
									UiStrings.faceTextureNone
								} else {
									UiStrings.texturePreviewUnavailable
								},
							style = typography.bodySmall,
							color = if (currentMissing) colors.signalBad else colors.textMuted,
							textAlign = TextAlign.Center,
						)
					}
				}
			}

			PropertyFieldRow(label = UiStrings.faceTextureCode) {
				TextField(
					value = face?.textureCode?.value ?: "",
					onValueChange = { newCode ->
						val elementId = element?.name

						if (elementId != null && side != null) {
							session.updateElement(elementId) { current ->
								val currentFace = current.face(side)

								current.copy(faces = current.faces + (side to currentFace.copy(textureCode = TextureCode(newCode))))
							}
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = face != null,
				)
			}

			if (currentMissing) {
				Text(
					text = UiStrings.faceTextureMissing,
					style = typography.bodySmall,
					color = colors.signalBad,
				)
			}

			val clearTexture: (FieldStepModifiers) -> Unit = { modifiers ->
				val elementId = element?.name

				if (elementId != null && side != null) {
					session.updateElement(elementId) { current ->
						if (modifiers.shiftPressed) {
							applyTextureCodeToElement(current, TextureCode(""), modifiers.ctrlPressed)
						} else {
							val currentFace = current.face(side)

							current.copy(faces = current.faces + (side to currentFace.copy(textureCode = TextureCode(""))))
						}
					}
				}
			}
			val copyTexture: (FieldStepModifiers) -> Unit = { _ ->
				val copiedCode = face?.textureCode

				if (copiedCode != null && appState != null) {
					appState.copyTextureToClipboard(copiedCode)
				}
			}
			val pasteTexture: (FieldStepModifiers) -> Unit = { modifiers ->
				val elementId = element?.name
				val pastedCode = clipboardCode

				if (elementId != null && side != null && pastedCode != null) {
					session.updateElement(elementId) { current ->
						if (modifiers.shiftPressed) {
							applyTextureCodeToElement(current, pastedCode, modifiers.ctrlPressed)
						} else {
							val currentFace = current.face(side)

							current.copy(faces = current.faces + (side to currentFace.copy(textureCode = pastedCode)))
						}
					}
				}
			}

			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.spacedBy(4.dp),
			) {
				Tooltip(text = UiStrings.tooltipFaceTextureClear, modifier = Modifier.weight(1f)) {
					Button(
						label = UiStrings.faceTextureClear,
						onClick = { clearTexture(FieldStepModifiers.None) },
						onModifierClick = { pointerModifiers -> clearTexture(pointerModifiers.toFieldStepModifiers()) },
						modifier = Modifier.fillMaxWidth(),
						primary = false,
						enabled = face != null && face.textureCode.value.isNotEmpty(),
					)
				}

				Tooltip(text = UiStrings.tooltipFaceTextureCopy, modifier = Modifier.weight(1f)) {
					Button(
						label = UiStrings.faceTextureCopy,
						onClick = { copyTexture(FieldStepModifiers.None) },
						onModifierClick = { pointerModifiers -> copyTexture(pointerModifiers.toFieldStepModifiers()) },
						modifier = Modifier.fillMaxWidth(),
						primary = false,
						enabled = face != null,
					)
				}

				Tooltip(text = UiStrings.tooltipFaceTexturePaste, modifier = Modifier.weight(1f)) {
					Button(
						label = UiStrings.faceTexturePaste,
						onClick = { pasteTexture(FieldStepModifiers.None) },
						onModifierClick = { pointerModifiers -> pasteTexture(pointerModifiers.toFieldStepModifiers()) },
						modifier = Modifier.fillMaxWidth(),
						primary = false,
						enabled = face != null && clipboardCode != null,
					)
				}
			}

			if (textureCodes.isEmpty()) {
				Text(
					text = UiStrings.faceTextureEmpty,
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			} else {
				SelectField(
					selected = currentCode ?: TextureCode(""),
					options = textureCodes,
					label = { textureCode -> textureCode.value },
					onSelect = { textureCode ->
						val elementId = element?.name

						if (elementId != null && side != null) {
							session.updateElement(elementId) { current ->
								val currentFace = current.face(side)

								current.copy(faces = current.faces + (side to currentFace.copy(textureCode = textureCode)))
							}
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = face != null,
				)
			}
		}
	}
}

/**
 * The selected face's glow, frost, wind, and reflectivity properties editor.
 *
 * @param EditorSession session The editing session holding the selected face.
 * @param Modifier modifier The modifier applied to the panel.
 * @param AppState? appState The shell state receiving the hovered vertex marker.
 */
@Composable
fun FacePropertiesPanel(session: EditorSession, modifier: Modifier = Modifier, appState: AppState? = null) {
	val editorState by session.state.collectAsState()
	val document = editorState.document
	val element = selectedElementOf(editorState)
	val side = editorState.selection.selectedFace ?: element?.firstEnabledFace()
	val face = if (element != null && side != null) element.faces[side] else null

	LaunchedEffect(element?.name, side) {
		appState?.setHoveredFaceVertex(null)
	}

	if (appState != null) {
		DisposableEffect(appState) {
			onDispose {
				appState.setHoveredFaceVertex(null)
			}
		}
	}

	val reflectiveOptions =
		listOf(
			UiStrings.faceReflectiveNotReflective,
			UiStrings.faceReflectiveWeaklyRandom,
			UiStrings.faceReflectiveWeakly,
			UiStrings.faceReflectiveStrongly,
		)
	val windModeOptions =
		listOf(
			UiStrings.faceWindDefault,
			UiStrings.faceWindNoWind,
			UiStrings.faceWindWeakWind,
			UiStrings.faceWindNormalWind,
			UiStrings.faceWindLeaves,
			UiStrings.faceWindBend,
			UiStrings.faceWindTallBend,
			UiStrings.faceWindWater,
			UiStrings.faceWindExtraWeakWind,
			UiStrings.faceWindFruit,
			UiStrings.faceWindWeakWindNoBend,
			UiStrings.faceWindInverseBend,
			UiStrings.faceWindWaterplant,
			UiStrings.faceWindFollowWaterWaves,
			UiStrings.faceWindWeakReducedAlpha,
		)
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = UiStrings.faceSectionProperties,
		expanded = expanded,
		onToggle = { expanded = !expanded },
		modifier = modifier,
	) {
		key(element?.name, side) {
			ModifierCheckboxRow(
				label = UiStrings.facePropertiesEnabled,
				checked = face?.enabled ?: false,
				enabled = face != null,
				onCheckedChange = { checked, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							if (modifiers.shiftPressed) {
								current.copy(
									faces =
										current.faces.mapValues { entry ->
											entry.value.copy(enabled = checked)
										},
								)
							} else {
								val currentFace = current.face(side)
								val fallbackCode =
									if (checked && currentFace.textureCode.value.isEmpty() && document.entityTextureMode) {
										document.texturesByCode.keys.firstOrNull() ?: currentFace.textureCode
									} else {
										currentFace.textureCode
									}
								val updatedFace = currentFace.copy(enabled = checked, textureCode = fallbackCode)

								current.copy(faces = current.faces + (side to updatedFace))
							}
						}
					}
				},
			)
			ModifierCheckboxRow(
				label = UiStrings.faceUvAutoUV,
				checked = face?.autoUV ?: false,
				enabled = face != null,
				onCheckedChange = { checked, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							if (modifiers.shiftPressed) {
								val updatedFaces =
									current.faces.mapValues { entry ->
										val updatedFace = entry.value.copy(autoUV = checked)

										updatedFace.updateUV(current, session.uvContext())
									}

								current.copy(faces = updatedFaces)
							} else {
								val currentFace = current.face(side)
								val updatedFace = currentFace.copy(autoUV = checked)
								val nextFace = updatedFace.updateUV(current, session.uvContext())

								current.copy(faces = current.faces + (side to nextFace))
							}
						}
					}
				},
			)
			ModifierCheckboxRow(
				label = UiStrings.faceUvSnapUV,
				checked = face?.snapUV ?: false,
				enabled = face != null,
				onCheckedChange = { checked, modifiers ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val updated =
								if (modifiers.shiftPressed) {
									val updatedFaces =
										current.faces.mapValues { entry ->
											entry.value.copy(snapUV = checked)
										}

									current.copy(faces = updatedFaces)
								} else {
									val currentFace = current.face(side)

									current.copy(faces = current.faces + (side to currentFace.copy(snapUV = checked)))
								}

							updated.updateUV(session.uvContext())
						}
					}
				},
			)
			PropertyCheckboxRow(
				checked = face?.cullface ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)

							current.copy(faces = current.faces + (side to currentFace.copy(cullface = checked)))
						}
					}
				},
				label = UiStrings.facePropertiesCullface,
				enabled = face != null,
			)
			PropertyCheckboxRow(
				checked = face?.frostable ?: false,
				onCheckedChange = { checked ->
					val elementId = element?.name

					if (elementId != null && side != null) {
						session.updateElement(elementId) { current ->
							val currentFace = current.face(side)

							current.copy(faces = current.faces + (side to currentFace.copy(frostable = checked)))
						}
					}
				},
				label = UiStrings.facePropertiesFrostable,
				enabled = face != null,
			)

			PropertyFieldRow(label = UiStrings.facePropertiesGlow) {
				NumberField(
					value = face?.glow ?: 0,
					onValueChange = { newGlow ->
						val elementId = element?.name

						if (elementId != null && side != null) {
							session.updateElement(elementId) { current ->
								val currentFace = current.face(side)

								current.copy(faces = current.faces + (side to currentFace.copy(glow = newGlow)))
							}
						}
					},
					range = Int.MIN_VALUE..Int.MAX_VALUE,
					modifier = Modifier.fillMaxWidth(),
					step = 1,
					fineStep = 1,
					showFill = false,
					enabled = face != null,
				)
			}

			PropertyFieldRow(label = UiStrings.facePropertiesReflectiveMode) {
				SelectField(
					selected = face?.reflectiveMode ?: 0,
					options = (0..3).toList(),
					label = { optionIndex -> reflectiveOptions.getOrElse(optionIndex) { UiStrings.faceReflectiveNotReflective } },
					onSelect = { modeIndex ->
						val elementId = element?.name

						if (elementId != null && side != null) {
							session.updateElement(elementId) { current ->
								val currentFace = current.face(side)

								current.copy(faces = current.faces + (side to currentFace.copy(reflectiveMode = modeIndex)))
							}
						}
					},
					modifier = Modifier.fillMaxWidth(),
					enabled = face != null,
				)
			}

			for (vertexIndex in 0 until 4) {
				val vertexMode = face?.windModes?.getOrNull(vertexIndex) ?: -1
				val selectedWindIndex = (vertexMode + 1).coerceIn(0, windModeOptions.lastIndex)

				PropertyFieldRow(label = UiStrings.faceWindModeLabel(vertexIndex)) {
					FaceChoiceDropdown(
						contentDescription = UiStrings.faceWindModeLabel(vertexIndex),
						options = windModeOptions,
						selectedIndex = selectedWindIndex,
						enabled = face != null,
						onSelect = { optionIndex, modifiers ->
							val elementId = element?.name
							val allFaces = modifiers.shiftPressed && modifiers.ctrlPressed

							if (elementId != null && side != null) {
								session.updateElement(elementId) { current ->
									applyWindModeChange(
										rootElements = document.rootElements,
										elementId = elementId,
										element = current,
										side = side,
										vertexIndex = vertexIndex,
										newMode = optionIndex - 1,
										allFaces = allFaces,
									)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						onHoverOption = { hoveredOption ->
							val elementId = element?.name

							if (appState != null && elementId != null && side != null && hoveredOption != null) {
								appState.setHoveredFaceVertex(HoveredFaceVertex(elementId, side, vertexIndex))
							} else {
								appState?.setHoveredFaceVertex(null)
							}
						},
					)
				}
			}

			PropertyFieldRow(label = UiStrings.facePropertiesWindData) {
				TextField(
					value = face?.windData?.joinToString(",") ?: "",
					onValueChange = {},
					modifier = Modifier.fillMaxWidth(),
					enabled = false,
				)
			}
		}
	}
}