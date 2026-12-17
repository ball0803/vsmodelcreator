package at.vintagestory.modelcreator.ui.keyframes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.removeKeyFrame
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.ui.animations.AnimationListWidget
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.Tooltip
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.Checkbox
import at.vintagestory.modelcreator.ui.kit.field.NumberField
import at.vintagestory.modelcreator.ui.kit.field.Slider
import at.vintagestory.modelcreator.ui.kit.field.SliderKeyMark
import at.vintagestory.modelcreator.ui.kit.field.SliderKeyShape
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.UiDialog
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.roundToInt

/**
 * Applies a new animation duration and clamps the playhead into the resized timeline.
 *
 * @param EditorSession session The editing session holding the animation.
 * @param AnimationId animationId The animation to resize.
 * @param Int quantityFrames The requested frame count.
 * @param AppState? appState The shell state synchronizing the mount backdrop frame.
 * @return Boolean True when the animation changed.
 */
internal fun applyAnimationDuration(
	session: EditorSession,
	animationId: AnimationId,
	quantityFrames: Int,
	appState: AppState? = null,
): Boolean {
	val changed = session.updateAnimation(animationId) { animation -> animation.withQuantityFrames(quantityFrames) }
	val animation = session.document.findAnimation(animationId)

	if (animation == null) {
		return changed
	}

	val maximumFrame = (animation.quantityFrames - 1).coerceAtLeast(0)

	if (session.selection.currentFrame > maximumFrame) {
		if (appState != null) {
			appState.selectFrame(maximumFrame)
		} else {
			session.setCurrentFrame(maximumFrame)
		}
	}

	return changed
}

/**
 * The left column animation list, transport controls, and keyframe table.
 *
 * @param EditorSession session The editing session holding the animation timeline.
 * @param AppState appState The shell state supplying animation-related actions.
 * @param Modifier modifier The modifier applied to the panel.
 * @param Function onTreadmillChange Called when the treadmill toggle or speed changes.
 */
@Composable
fun LeftKeyFramesPanel(
	session: EditorSession,
	appState: AppState,
	modifier: Modifier = Modifier,
	onTreadmillChange: (Boolean, Float) -> Unit = { _, _ -> },
) {
	val state by session.state.collectAsState()
	val backdrop by appState.backdrop.collectAsState()
	val mountBackdrop by appState.mountBackdrop.collectAsState()
	val mountPlayback by appState.mountBackdropPlayback.collectAsState()
	val treadmillEnabled by appState.treadmillEnabled.collectAsState()
	val treadmillSpeed by appState.treadmillSpeed.collectAsState()
	val colors = LocalEditorUiColors.current
	val icons = LocalEditorIcons.current
	val selection = state.selection
	val document = state.document
	val selectedAnimationId = selection.selectedAnimationId
	val selectedAnimation = selectedAnimationId?.let { animationId -> document.findAnimation(animationId) }
	val selectedElementId = selection.selectedElementId
	val frameCount = selectedAnimation?.quantityFrames?.coerceAtLeast(1) ?: 1
	val currentFrame = if (selectedAnimation != null) selection.currentFrame.coerceIn(0, frameCount - 1) else 0
	var pendingDuration by remember { mutableStateOf<Int?>(null) }
	var animationSectionExpanded by remember { mutableStateOf(true) }
	var keyFrameSectionExpanded by remember { mutableStateOf(true) }
	val scrollState = rememberScrollState()

	LaunchedEffect(document.animations, selectedAnimationId) {
		if (selectedAnimationId == null && document.animations.isNotEmpty()) {
			session.selectAnimation(document.animations.first().name)
		}
	}

	LaunchedEffect(selectedAnimationId, selectedAnimation?.quantityFrames) {
		pendingDuration = null
	}

	Box(modifier = modifier) {
		Column(
			modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(4.dp),
			verticalArrangement = Arrangement.spacedBy(6.dp),
		) {
			val mountDocument = mountBackdrop

			if (mountDocument != null && mountDocument.animations.isNotEmpty()) {
				BackdropAnimationList(
					title = UiStrings.keyframesMountAnimationFrame(mountPlayback.currentFrame),
					animations = mountDocument.animations,
					selectedAnimationId = mountPlayback.animationId,
					onSelect = { animation -> appState.selectMountBackdropAnimation(animation) },
				)
			}

			val backdropDocument = backdrop

			if (backdropDocument != null && backdropDocument.animations.isNotEmpty()) {
				BackdropAnimationList(
					title = UiStrings.keyframesBackdropAnimations,
					animations = backdropDocument.animations,
					selectedAnimationId = selectedAnimationId,
					onSelect = { animation -> appState.selectBackdropAnimation(animation) },
				)
			}

			SectionCard(
				title = UiStrings.keyframesAnimation,
				expanded = animationSectionExpanded,
				onToggle = { animationSectionExpanded = !animationSectionExpanded },
			) {
				Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
					Tooltip(text = UiStrings.tooltipKeyframesAddRemove) {
						Button(
							label = UiStrings.keyframesAddRemove,
							onClick = { appState.showDialog(UiDialog.AnimationSelector) },
						)
					}
				}

				AnimationListWidget(session = session, modifier = Modifier.fillMaxWidth())

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(4.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					Text(
						text = UiStrings.keyframesDuration,
						style = LocalEditorTypography.current.bodySmall,
						color = colors.text,
						modifier = Modifier.weight(1f),
					)
					Tooltip(text = UiStrings.tooltipKeyframesDuration, modifier = Modifier.width(96.dp)) {
						NumberField(
							value = pendingDuration ?: selectedAnimation?.quantityFrames ?: 0,
							onValueChange = { updated ->
								val animationId = selectedAnimationId
								val animation = selectedAnimation

								if (animationId == null || animation == null) {
									return@NumberField
								}

								val target = updated.coerceIn(1, MAX_ANIMATION_FRAMES)

								if (target == animation.quantityFrames) {
									pendingDuration = null

									return@NumberField
								}

								val dropsKeyFrames = animation.keyframes.any { keyFrame -> keyFrame.frameNumber > target }

								if (dropsKeyFrames) {
									pendingDuration = target
								} else {
									applyAnimationDuration(session, animationId, target, appState)
									pendingDuration = null
								}
							},
							range = 1..MAX_ANIMATION_FRAMES,
							modifier = Modifier.fillMaxWidth(),
							step = 1,
							fineStep = 1,
							enabled = selectedAnimation != null,
						)
					}
				}

				val pending = pendingDuration

				if (pending != null && selectedAnimation != null) {
					Text(
						text = UiStrings.keyframesShortenWarning(pending),
						style = LocalEditorTypography.current.bodySmall,
						color = colors.signalBad,
					)
					Row(
						modifier = Modifier.fillMaxWidth(),
						horizontalArrangement = Arrangement.spacedBy(4.dp),
					) {
						Button(
							label = UiStrings.keyframesProceed,
							onClick = {
								applyAnimationDuration(session, selectedAnimation.name, pending, appState)
								pendingDuration = null
							},
							modifier = Modifier.weight(1f),
						)
						Button(
							label = UiStrings.dialogCancel,
							onClick = { pendingDuration = null },
							primary = false,
							modifier = Modifier.weight(1f),
						)
					}
				}

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(4.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					FrameSlider(
						frameCount = frameCount,
						currentFrame = currentFrame,
						keyFrameNumbers = selectedAnimation?.keyframes?.map { keyFrame -> keyFrame.frameNumber }.orEmpty(),
						enabled = selectedAnimation != null,
						onFrameSelected = { frameNumber -> appState.selectFrame(frameNumber) },
						modifier = Modifier.weight(1f),
					)
					Text(
						text = formatFrameIndicator(currentFrame, frameCount),
						style = LocalEditorTypography.current.bodySmall,
						color = colors.textMuted,
					)
				}

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(4.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					IconButton(
						icon = if (selection.playAnimation) icons.pause else icons.play,
						onClick = { session.setPlayAnimation(!selection.playAnimation) },
						contentDescription = UiStrings.tooltipKeyframesPlayPause,
						enabled = selectedAnimation != null,
					)
					IconButton(
						icon = icons.previous,
						onClick = { appState.previousFrame() },
						contentDescription = UiStrings.tooltipKeyframesPrevious,
						enabled = selectedAnimation != null,
					)
					IconButton(
						icon = icons.next,
						onClick = { appState.nextFrame() },
						contentDescription = UiStrings.tooltipKeyframesNext,
						enabled = selectedAnimation != null,
					)
				}
			}

			SectionCard(
				title = UiStrings.keyframesKeyFrames,
				expanded = keyFrameSectionExpanded,
				onToggle = { keyFrameSectionExpanded = !keyFrameSectionExpanded },
			) {
				Surface(color = colors.controlBackground, modifier = Modifier.fillMaxWidth()) {
					Row(
						modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
						verticalAlignment = Alignment.CenterVertically,
					) {
						Text(
							text = UiStrings.keyframesFrameNumber,
							style = LocalEditorTypography.current.bodySmall,
							color = colors.textMuted,
							modifier = Modifier.weight(1f),
						)
						Text(
							text = UiStrings.keyframesPositionFlag,
							style = LocalEditorTypography.current.bodySmall,
							color = colors.textMuted,
							modifier = Modifier.width(20.dp),
						)
						Text(
							text = UiStrings.keyframesRotationFlag,
							style = LocalEditorTypography.current.bodySmall,
							color = colors.textMuted,
							modifier = Modifier.width(20.dp),
						)
						Text(
							text = UiStrings.keyframesStretchFlag,
							style = LocalEditorTypography.current.bodySmall,
							color = colors.textMuted,
							modifier = Modifier.width(20.dp),
						)
					}
				}

				val keyFrames = selectedAnimation?.keyframes?.sortedBy { keyFrame -> keyFrame.frameNumber }.orEmpty()

				if (keyFrames.isEmpty()) {
					Text(
						text = UiStrings.keyframesEmpty,
						style = LocalEditorTypography.current.bodySmall,
						color = colors.textMuted,
					)
				}

				for (keyFrame in keyFrames) {
					val keyEntry = selectedElementId?.let { elementId -> keyFrame.keyFrameElementFor(elementId) }

					KeyFrameListRow(
						frameNumber = keyFrame.frameNumber,
						positionSet = keyEntry?.positionSet == true,
						rotationSet = keyEntry?.rotationSet == true,
						stretchSet = keyEntry?.stretchSet == true,
						current = keyFrame.frameNumber == currentFrame,
						enabled = !selection.playAnimation,
						onClick = { appState.selectFrame(keyFrame.frameNumber) },
					)
				}

				val canEditCurrentKeyFrame =
					selectedAnimation != null &&
						!selection.playAnimation &&
						selectedAnimation.keyFrameAt(currentFrame) != null

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(4.dp),
				) {
					Tooltip(text = UiStrings.tooltipKeyframesDelete, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.keyframesDelete,
							onClick = {
								val animationId = selectedAnimationId

								if (animationId != null) {
									session.updateAnimation(animationId) { animation ->
										animation.removeKeyFrame(currentFrame)
									}
								}
							},
							enabled = canEditCurrentKeyFrame,
							primary = false,
							modifier = Modifier.fillMaxWidth(),
						)
					}
					Tooltip(text = UiStrings.tooltipKeyframesDuplicate, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.keyframesDuplicate,
							onClick = { appState.showDialog(UiDialog.FrameSelection) },
							enabled = canEditCurrentKeyFrame,
							primary = false,
							modifier = Modifier.fillMaxWidth(),
						)
					}
					Tooltip(text = UiStrings.tooltipKeyframesMoveLeft, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.keyframesMoveLeft,
							onClick = { moveCurrentKeyFrame(session, appState, selectedAnimation, selectedAnimationId, currentFrame, -1) },
							enabled = canEditCurrentKeyFrame,
							primary = false,
							modifier = Modifier.fillMaxWidth(),
						)
					}
					Tooltip(text = UiStrings.tooltipKeyframesMoveRight, modifier = Modifier.weight(1f)) {
						Button(
							label = UiStrings.keyframesMoveRight,
							onClick = { moveCurrentKeyFrame(session, appState, selectedAnimation, selectedAnimationId, currentFrame, 1) },
							enabled = canEditCurrentKeyFrame,
							primary = false,
							modifier = Modifier.fillMaxWidth(),
						)
					}
				}
			}

			Checkbox(
				checked = treadmillEnabled,
				onCheckedChange = { enabled -> onTreadmillChange(enabled, treadmillSpeed) },
				label = UiStrings.keyframesTreadmill,
			)

			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.spacedBy(4.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					text = UiStrings.keyframesTreadmillSpeed,
					style = LocalEditorTypography.current.bodySmall,
					color = colors.text,
					modifier = Modifier.weight(1f),
				)
				NumberField(
					value = treadmillSpeed,
					onValueChange = { updated ->
						if (updated > 0f) {
							onTreadmillChange(treadmillEnabled, updated)
						}
					},
					range = 0f..Float.MAX_VALUE,
					modifier = Modifier.width(96.dp),
					decimals = 3,
					step = 0.1f,
					fineStep = 0.01f,
					showFill = false,
				)
			}
		}
		VerticalScrollbarOverlay(scrollState)
	}
}

/**
 * Draws one selectable keyframe table row with selection and hover highlights.
 *
 * @param Int frameNumber The key frame number shown in the row.
 * @param Boolean positionSet Whether the position channel is authored on the row.
 * @param Boolean rotationSet Whether the rotation channel is authored on the row.
 * @param Boolean stretchSet Whether the stretch channel is authored on the row.
 * @param Boolean current Whether the row is the playhead frame.
 * @param Boolean enabled Whether the row accepts clicks.
 * @param Function onClick Called when the row is clicked.
 */
@Composable
private fun KeyFrameListRow(
	frameNumber: Int,
	positionSet: Boolean,
	rotationSet: Boolean,
	stretchSet: Boolean,
	current: Boolean,
	enabled: Boolean,
	onClick: () -> Unit,
) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val background =
		when {
			current -> {
				colors.selection
			}

			hovered -> {
				colors.rowHover
			}

			else -> {
				Color.Transparent
			}
		}
	val textColor = if (current) colors.selectionText else colors.text
	val textStyle = LocalEditorTypography.current.bodySmall

	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.background(background)
				.hoverable(interaction)
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
				.padding(horizontal = 4.dp, vertical = 2.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(text = frameNumber.toString(), style = textStyle, color = textColor, modifier = Modifier.weight(1f))
		Text(
			text = if (positionSet) UiStrings.keyframesPositionFlag else "",
			style = textStyle,
			color = textColor,
			modifier = Modifier.width(20.dp),
		)
		Text(
			text = if (rotationSet) UiStrings.keyframesRotationFlag else "",
			style = textStyle,
			color = textColor,
			modifier = Modifier.width(20.dp),
		)
		Text(
			text = if (stretchSet) UiStrings.keyframesStretchFlag else "",
			style = textStyle,
			color = textColor,
			modifier = Modifier.width(20.dp),
		)
	}
}

/**
 * Draws one selectable list of backdrop animations.
 *
 * @param String title The list caption.
 * @param List<Animation> animations The backdrop animations to list.
 * @param AnimationId? selectedAnimationId The currently selected document animation.
 * @param Function onSelect Called with the chosen animation template.
 */
@Composable
private fun BackdropAnimationList(
	title: String,
	animations: List<Animation>,
	selectedAnimationId: AnimationId?,
	onSelect: (Animation) -> Unit,
) {
	var expanded by remember { mutableStateOf(true) }

	SectionCard(
		title = title,
		expanded = expanded,
		onToggle = { expanded = !expanded },
	) {
		for (animation in animations) {
			BackdropAnimationRow(
				label = animation.name.value,
				selected = animation.name == selectedAnimationId,
				onClick = { onSelect(animation) },
			)
		}
	}
}

/**
 * Draws one selectable backdrop animation row with selection and hover highlights.
 *
 * @param String label The animation label.
 * @param Boolean selected Whether the animation is selected.
 * @param Function onClick Called when the row is clicked.
 */
@Composable
private fun BackdropAnimationRow(label: String, selected: Boolean, onClick: () -> Unit) {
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

	Row(
		modifier =
			Modifier
				.fillMaxWidth()
				.background(background)
				.hoverable(interaction)
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, onClick = onClick)
				.padding(horizontal = 4.dp, vertical = 3.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(
			text = label,
			style = LocalEditorTypography.current.labelMedium,
			color = if (selected) colors.selectionText else colors.text,
		)
	}
}

/**
 * Moves the key frame at the playhead and puts the playhead on its new frame.
 *
 * @param EditorSession session The editing session holding the animation.
 * @param AppState appState The shell state synchronizing the mount backdrop frame.
 * @param Animation? animation The animation snapshot to shift.
 * @param AnimationId? animationId The animation id in the document.
 * @param Int currentFrame The key frame number to move.
 * @param Int direction The frame delta to apply.
 */
private fun moveCurrentKeyFrame(
	session: EditorSession,
	appState: AppState,
	animation: Animation?,
	animationId: AnimationId?,
	currentFrame: Int,
	direction: Int,
) {
	if (animation == null || animationId == null) {
		return
	}

	val moved = animation.moveKeyFrame(currentFrame, direction) ?: return
	session.updateAnimation(animationId) { moved.animation }
	appState.selectFrame(moved.currentFrame)
}

/**
 * Draws the frame slider with a draggable handle mapped onto the animation frame range.
 *
 * @param Int frameCount The animation length in frames.
 * @param Int currentFrame The current playhead frame.
 * @param List<Int> keyFrameNumbers The keyframe frames marked on the track.
 * @param Boolean enabled Whether the slider accepts input.
 * @param Function onFrameSelected Called with the chosen frame number.
 * @param Modifier modifier The modifier applied to the slider.
 */
@Composable
private fun FrameSlider(
	frameCount: Int,
	currentFrame: Int,
	keyFrameNumbers: List<Int>,
	enabled: Boolean,
	onFrameSelected: (Int) -> Unit,
	modifier: Modifier = Modifier,
) {
	val maximumFrame = (frameCount - 1).coerceAtLeast(0)
	val keyMarks = keyFrameNumbers.map { frameNumber -> SliderKeyMark(value = frameNumber.toFloat(), shape = SliderKeyShape.Circle) }

	Slider(
		value = currentFrame.coerceIn(0, maximumFrame).toFloat(),
		onValueChange = { rawValue ->
			if (enabled) {
				onFrameSelected(rawValue.roundToInt().coerceIn(0, maximumFrame))
			}
		},
		modifier = modifier,
		valueRange = 0f..maximumFrame.toFloat(),
		keyMarks = keyMarks,
		thumbShape = SliderKeyShape.Circle,
	)
}