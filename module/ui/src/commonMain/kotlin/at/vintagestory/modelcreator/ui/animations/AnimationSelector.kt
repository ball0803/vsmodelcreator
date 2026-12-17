package at.vintagestory.modelcreator.ui.animations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.SelectField
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * The animation list widget embedded by dialogs and the left keyframe panel.
 *
 * @param EditorSession session The editing session holding the animations.
 * @param Modifier modifier The modifier applied to the widget.
 */
@Composable
fun AnimationListWidget(session: EditorSession, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val colors = LocalEditorUiColors.current
	val animations = state.document.animations
	val selectedAnimationId = state.selection.selectedAnimationId

	Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
		if (animations.isEmpty()) {
			Text(
				text = UiStrings.animationsEmpty,
				style = LocalEditorTypography.current.bodySmall,
				color = colors.textMuted,
				modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
			)
		}

		for (animation in animations) {
			AnimationListRow(
				label = animation.name.value,
				selected = animation.name == selectedAnimationId,
				onClick = { session.selectAnimation(animation.name) },
			)
		}
	}
}

/**
 * Draws one selectable animation list row with selection and hover highlights.
 *
 * @param String label The animation name.
 * @param Boolean selected Whether the animation is selected.
 * @param Function onClick Called when the row is clicked.
 */
@Composable
private fun AnimationListRow(label: String, selected: Boolean, onClick: () -> Unit) {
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
 * The animation selector dialog listing the document animations and their settings.
 *
 * @param EditorSession session The editing session holding the animations.
 * @param AppState appState The shell state owning the dialog stack.
 * @param Modifier modifier The modifier applied to the selector content.
 */
@Composable
fun AnimationSelector(session: EditorSession, appState: AppState, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val document = state.document
	val animations = document.animations
	val selectedAnimationId = state.selection.selectedAnimationId
	val selected = selectedAnimationId?.let { animationId -> document.findAnimation(animationId) }
	var nameText by remember { mutableStateOf("") }
	var codeText by remember { mutableStateOf("") }
	var pendingDelete by remember { mutableStateOf(false) }
	var suggestCode by remember { mutableStateOf(false) }
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val typography = LocalEditorTypography.current

	LaunchedEffect(selectedAnimationId, selected?.name?.value) {
		if (selected == null) {
			nameText = ""
		} else if (nameText != selected.name.value) {
			nameText = selected.name.value
		}
	}

	LaunchedEffect(selectedAnimationId, selected?.code) {
		if (selected == null) {
			codeText = ""
		} else {
			val effectiveCode = selected.effectiveCode()

			if (codeText != effectiveCode) {
				codeText = effectiveCode
			}
		}
	}

	LaunchedEffect(selectedAnimationId) {
		pendingDelete = false
	}

	val scrollState = rememberScrollState()

	Box(modifier = modifier.fillMaxWidth().heightIn(max = 460.dp)) {
		Column(
			modifier = Modifier.fillMaxWidth().verticalScroll(scrollState).padding(4.dp),
			verticalArrangement = Arrangement.spacedBy(6.dp),
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.spacedBy(12.dp),
			) {
				Column(
					modifier = Modifier.weight(1f),
					verticalArrangement = Arrangement.spacedBy(4.dp),
				) {
					Surface(
						modifier = Modifier.fillMaxWidth(),
						color = colors.panelThirdElevation,
						shape = shapes.medium,
						border = BorderStroke(1.dp, colors.panelThirdElevationBorder),
					) {
						Column(
							modifier = Modifier.fillMaxWidth().padding(6.dp),
							verticalArrangement = Arrangement.spacedBy(4.dp),
						) {
							AnimationListWidget(session = session, modifier = Modifier.fillMaxWidth())

							Row(
								modifier = Modifier.fillMaxWidth(),
								horizontalArrangement = Arrangement.spacedBy(4.dp),
							) {
								Button(
									label = UiStrings.animationsNew,
									onClick = {
										val usedNames = session.document.animations.map { animation -> animation.name }.toSet()
										var candidateNumber = session.document.animations.size + 1
										var candidateId = AnimationId("Animation $candidateNumber")

										while (candidateId in usedNames) {
											candidateNumber += 1
											candidateId = AnimationId("Animation $candidateNumber")
										}

										val animation =
											Animation(
												name = candidateId,
												code = candidateId.value.lowercase().replace(" ", ""),
												quantityFrames = 30,
											)
										session.updateDocument { current ->
											current.copy(animations = current.animations + animation)
										}
										session.selectAnimation(animation.name)
										nameText = animation.name.value
										codeText = animation.effectiveCode()
										suggestCode = true
										pendingDelete = false
									},
									modifier = Modifier.weight(1f),
								)
								Button(
									label = UiStrings.animationsDelete,
									onClick = { pendingDelete = true },
									enabled = selected != null,
									primary = false,
									modifier = Modifier.weight(1f),
								)
							}
						}
					}

					if (pendingDelete && selected != null) {
						Text(
							text = UiStrings.animationsDeleteConfirm,
							style = typography.bodySmall,
							color = colors.signalBad,
						)
						Row(
							modifier = Modifier.fillMaxWidth(),
							horizontalArrangement = Arrangement.spacedBy(4.dp),
						) {
							Button(
								label = UiStrings.animationsConfirmDelete,
								onClick = {
									val animationId = selected.name
									val index = animations.indexOfFirst { animation -> animation.name == animationId }
									val remaining = animations.filterNot { animation -> animation.name == animationId }
									session.updateDocument { current ->
										current.copy(animations = remaining)
									}
									val nextAnimation = remaining.getOrNull(maxOf(0, index - 1))
									session.selectAnimation(nextAnimation?.name)
									pendingDelete = false
								},
								modifier = Modifier.weight(1f),
							)
							Button(
								label = UiStrings.animationsCancel,
								onClick = { pendingDelete = false },
								primary = false,
								modifier = Modifier.weight(1f),
							)
						}
					}

					Text(
						text = UiStrings.animationsName,
						style = typography.bodySmall,
						color = colors.textMuted,
					)
					TextField(
						value = nameText,
						onValueChange = { updated ->
							nameText = updated
							val current = selected ?: return@TextField

							if (updated.isBlank() || updated == current.name.value) {
								return@TextField
							}

							val isDuplicate = document.animations.any { animation -> animation.name.value == updated }

							if (isDuplicate) {
								appState.reportDialogError(UiStrings.animationsDuplicateName)

								return@TextField
							}

							val previousFrame = session.selection.currentFrame
							session.updateAnimation(current.name) { animation ->
								if (suggestCode) {
									animation.copy(name = AnimationId(updated), code = updated.lowercase().replace(" ", ""))
								} else {
									animation.copy(name = AnimationId(updated))
								}
							}
							session.selectAnimation(AnimationId(updated))
							session.setCurrentFrame(previousFrame)

							if (suggestCode) {
								codeText = updated.lowercase().replace(" ", "")
							}
						},
						modifier = Modifier.fillMaxWidth(),
					)
				}

				Column(
					modifier = Modifier.weight(1f),
					verticalArrangement = Arrangement.spacedBy(4.dp),
				) {
					Text(
						text = UiStrings.animationsCode,
						style = typography.bodySmall,
						color = colors.textMuted,
					)
					TextField(
						value = codeText,
						onValueChange = { updated ->
							val lowered = updated.lowercase()
							codeText = lowered
							suggestCode = false
							val current = selected ?: return@TextField

							if (current.code != lowered) {
								session.updateAnimation(current.name) { animation ->
									animation.copy(code = lowered)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						enabled = selected != null,
					)

					Text(
						text = UiStrings.animationsVersion,
						style = typography.bodySmall,
						color = colors.textMuted,
					)
					SelectField(
						selected = selected?.version ?: 0,
						options = listOf(0, 1),
						label = { version ->
							if (version == 0) {
								UiStrings.animationsVersionZero
							} else {
								UiStrings.animationsVersionOne
							}
						},
						onSelect = { version ->
							if (selected != null) {
								session.updateAnimation(selected.name) { animation ->
									animation.copy(version = version)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						enabled = selected != null,
					)

					Text(
						text = UiStrings.animationsOnActivityStopped,
						style = typography.bodySmall,
						color = colors.textMuted,
					)
					SelectField(
						selected = selected?.onActivityStopped ?: EntityActivityStoppedHandling.entries.first(),
						options = EntityActivityStoppedHandling.entries,
						label = { handling -> handling.name },
						onSelect = { handling ->
							if (selected != null) {
								session.updateAnimation(selected.name) { animation ->
									animation.copy(onActivityStopped = handling)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						enabled = selected != null,
					)

					Text(
						text = UiStrings.animationsOnAnimationEnd,
						style = typography.bodySmall,
						color = colors.textMuted,
					)
					SelectField(
						selected = selected?.onAnimationEnd ?: EntityAnimationEndHandling.entries.first(),
						options = EntityAnimationEndHandling.entries,
						label = { handling -> handling.name },
						onSelect = { handling ->
							if (selected != null) {
								session.updateAnimation(selected.name) { animation ->
									animation.copy(onAnimationEnd = handling)
								}
							}
						},
						modifier = Modifier.fillMaxWidth(),
						enabled = selected != null,
					)
				}
			}
		}
		VerticalScrollbarOverlay(scrollState)
	}
}