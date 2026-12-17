package at.vintagestory.modelcreator.ui.workspace.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.DoubleClickTracker
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.container.Tab
import at.vintagestory.modelcreator.ui.kit.menu.ContextMenuArea
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.kit.textentry.InlineRenameField
import at.vintagestory.modelcreator.ui.rowdrag.LocalRowDragCancel
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.workspace.Workspace
import at.vintagestory.modelcreator.ui.workspace.WorkspaceLayoutController
import at.vintagestory.modelcreator.ui.workspace.WorkspaceNames
import kotlinx.coroutines.withTimeoutOrNull

/** How long the pointer must rest on a tab before a drag reorders it. */
private const val REORDER_HOLD_MILLIS = 100L

/** How long a tab takes to slide aside when a drag's predicted destination crosses it. */
private const val TAB_SLIDE_MILLIS = 120

/**
 * Where an in-flight tab drag would land: what the neighbors slide aside for, and what the release
 * applies.
 *
 * @property Int fromIndex The dragged tab's index.
 * @property Int targetIndex The predicted destination index, from [reorderTargetIndex].
 * @property Float draggedWidth The dragged tab's slot width in pixels.
 * @property ClosedFloatingPointRange travel The offsets the dragged tab may be drawn at.
 */
private data class TabReorderPreview(
	val fromIndex: Int,
	val targetIndex: Int,
	val draggedWidth: Float,
	val travel: ClosedFloatingPointRange<Float>,
)

/**
 * Resolves the localized workspace naming strings and built-in titles for the tab strip.
 *
 * @return WorkspaceNames The resolved names.
 */
@Composable
fun rememberWorkspaceNames(): WorkspaceNames =
	WorkspaceNames(
		newBaseName = UiStrings.localized("workspace.newName"),
		copySuffix = UiStrings.localized("workspace.copySuffix"),
		builtinTitles =
			mapOf(
				"modelling" to UiStrings.localized("workspace.modelling"),
				"texturing" to UiStrings.localized("workspace.texturing"),
				"animation" to UiStrings.localized("workspace.animation"),
			),
	)

/**
 * The browser-style workspace tab strip bound to [controller]: one tab per workspace, inline rename,
 * a per-tab context menu for duplicate, rename, delete, and reset, drag-to-reorder, and a trailing
 * plus button for a new workspace.  The controller owns every mutation; this strip is a thin view.
 *
 * @param WorkspaceLayoutController controller The layout controller owning workspace state.
 * @param Modifier modifier The layout modifier.
 */
@Composable
fun WorkspaceTabs(controller: WorkspaceLayoutController, modifier: Modifier = Modifier) {
	val names = rememberWorkspaceNames()
	val layout = controller.layout

	WorkspaceTabStrip(
		workspaces = layout.workspaces,
		activeId = layout.activeWorkspaceId,
		renamingId = controller.renamingWorkspaceId,
		names = names,
		canDelete = controller.canDelete,
		onSelect = { workspaceId -> controller.setActiveWorkspace(workspaceId) },
		onReorder = { fromIndex, toIndex -> controller.reorder(fromIndex, toIndex) },
		onBeginRename = { workspaceId -> controller.beginRename(workspaceId) },
		onRename = { workspaceId, newName -> controller.rename(workspaceId, newName) },
		onRenameCancel = { controller.cancelRename() },
		onNew = { controller.create(names.newBaseName) },
		onDuplicate = { workspaceId ->
			controller.layout.workspaces.firstOrNull { workspace -> workspace.id == workspaceId }?.let { workspace ->
				controller.duplicate(workspaceId, names.copyNameOf(workspace))
			}
		},
		onDelete = { workspaceId -> controller.delete(workspaceId) },
		onReset = { workspaceId ->
			if (controller.layout.activeWorkspaceId != workspaceId) {
				controller.setActiveWorkspace(workspaceId)
			}

			controller.resetActive()
		},
		modifier = modifier,
	)
}

/**
 * The stateless tab strip view: one tab per workspace plus a trailing plus button, with inline rename,
 * context menus, and drag-to-reorder.
 *
 * @param List workspaces The workspaces in tab order.
 * @param String activeId The currently active workspace id.
 * @param String? renamingId The workspace whose tab shows the inline rename editor, or null.
 * @param WorkspaceNames names The resolved workspace titles and naming strings.
 * @param Boolean canDelete Whether more than one workspace exists and delete is allowed.
 * @param Function onSelect Reports the chosen workspace id.
 * @param Function onReorder Requests moving the workspace at fromIndex to toIndex.
 * @param Function onBeginRename Requests opening the inline rename editor on a workspace.
 * @param Function onRename Commits setting a workspace's display name.
 * @param Function onRenameCancel Reports that the inline edit was abandoned.
 * @param Function onNew Requests creating a new workspace.
 * @param Function onDuplicate Requests duplicating a workspace.
 * @param Function onDelete Requests deleting a workspace.
 * @param Function onReset Requests resetting a workspace to its default layout.
 * @param Modifier modifier The layout modifier.
 */
@Composable
private fun WorkspaceTabStrip(
	workspaces: List<Workspace>,
	activeId: String,
	renamingId: String?,
	names: WorkspaceNames,
	canDelete: Boolean,
	onSelect: (String) -> Unit,
	onReorder: (fromIndex: Int, toIndex: Int) -> Unit,
	onBeginRename: (String) -> Unit,
	onRename: (workspaceId: String, newName: String) -> Unit,
	onRenameCancel: () -> Unit,
	onNew: () -> Unit,
	onDuplicate: (String) -> Unit,
	onDelete: (String) -> Unit,
	onReset: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val activeIndex = workspaces.indexOfFirst { workspace -> workspace.id == activeId }.coerceAtLeast(0)

	// Drag-to-reorder state.
	var draggingIndex by remember { mutableStateOf<Int?>(null) }
	var dragDeltaX by remember { mutableStateOf(0f) }
	val tabCenters = remember { mutableStateMapOf<Int, Float>() }
	val tabWidths = remember { mutableStateMapOf<Int, Float>() }
	val workspaceCount = workspaces.size
	// Derived so the strip composes when the predicted destination changes, never on a plain pointer move.
	val reorderPreview by remember(workspaceCount) {
		derivedStateOf {
			val fromIndex = draggingIndex ?: return@derivedStateOf null
			val centers = (0 until workspaceCount).map { tabIndex -> tabCenters[tabIndex] }
			val widths = (0 until workspaceCount).map { tabIndex -> tabWidths[tabIndex] }
			val draggedWidth = widths.getOrNull(fromIndex) ?: return@derivedStateOf null
			val travel = reorderDragRange(fromIndex, centers, widths) ?: return@derivedStateOf null

			TabReorderPreview(fromIndex, reorderTargetIndex(fromIndex, dragDeltaX, centers), draggedWidth, travel)
		}
	}
	// Parked on the shell's drag-cancel seam while a drag is in flight, so Escape puts the held tab back
	// without reordering.
	val dragCancelSeam = LocalRowDragCancel.current
	val dragInFlight = draggingIndex != null

	DisposableEffect(dragCancelSeam, dragInFlight) {
		val cancelDrag: () -> Unit = {
			draggingIndex = null
			dragDeltaX = 0f
		}

		if (dragInFlight) {
			dragCancelSeam.cancel = cancelDrag
		}

		onDispose {
			if (dragCancelSeam.cancel === cancelDrag) {
				dragCancelSeam.cancel = null
			}
		}
	}

	// Bumped when a drag finishes, to force-rebuild each tab's hover interaction source.
	var reorderGeneration by remember { mutableStateOf(0) }

	Surface(modifier = modifier.fillMaxWidth(), color = colors.windowBackground) {
		Column(modifier = Modifier.fillMaxWidth()) {
			Row(
				modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 4.dp, vertical = 2.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				workspaces.forEachIndexed { index, workspace ->
					val title = names.titleOf(workspace)

					if (renamingId == workspace.id) {
						WorkspaceTabEditor(
							initialName = title,
							onCommit = { newName -> onRename(workspace.id, newName) },
							onCancel = onRenameCancel,
						)
					} else {
						val isDragging = draggingIndex == index
						val tabMenu =
							listOf(
								MenuItem.Action(
									label = UiStrings.localized("workspace.duplicate"),
									onSelect = { onDuplicate(workspace.id) },
								),
								MenuItem.Action(
									label = UiStrings.localized("workspace.rename"),
									onSelect = { onBeginRename(workspace.id) },
								),
								MenuItem.Action(
									label = UiStrings.localized("workspace.delete"),
									onSelect = { onDelete(workspace.id) },
									enabled = canDelete,
								),
								MenuItem.Separator,
								MenuItem.Action(
									label = UiStrings.localized("workspace.reset"),
									onSelect = { onReset(workspace.id) },
								),
							)

						Box(
							modifier =
								Modifier
									.onGloballyPositioned { coordinates ->
										val parent = coordinates.parentLayoutCoordinates

										if (parent != null) {
											tabCenters[index] =
												parent.localPositionOf(coordinates, Offset(coordinates.size.width / 2f, 0f)).x
											tabWidths[index] = coordinates.size.width.toFloat()
										}
									}.then(if (isDragging) Modifier.zIndex(1f) else Modifier)
									// Keyed on the workspace as well as the slot: the gesture reads workspace.id, and a
									// reorder can hand a slot a different workspace without changing its index or count.
									.pointerInput(workspace.id, index, workspaces.size) {
										val clickTracker = DoubleClickTracker()

										awaitEachGesture {
											val down = awaitFirstDown(requireUnconsumed = false)

											// A secondary or tertiary press belongs to the context-menu gesture, never
											// to a tab drag or rename tap.
											if (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed) {
												return@awaitEachGesture
											}

											// Double-click is detected on the press, not the release: the tab's clickable
											// consumes the up when it fires its click.
											if (clickTracker.registerPress(down.uptimeMillis)) {
												onBeginRename(workspace.id)

												return@awaitEachGesture
											}

											// Hold gate: a lift within the window is a click, so the clickable selects.
											val liftedWithinWindow =
												withTimeoutOrNull(REORDER_HOLD_MILLIS) {
													var pointerUp = false

													while (!pointerUp) {
														val event = awaitPointerEvent()
														val change = event.changes.firstOrNull { pointer -> pointer.id == down.id }

														if (change == null || !change.pressed) {
															pointerUp = true
														}
													}

													true
												}

											if (liftedWithinWindow != null) {
												return@awaitEachGesture
											}

											// Held past the window: arm the reorder, engaging once the pointer moves.
											var engaged = false

											try {
												while (true) {
													val event = awaitPointerEvent()
													val change = event.changes.firstOrNull { pointer -> pointer.id == down.id } ?: break

													if (!change.pressed) {
														break
													}

													if (!engaged && change.positionChange().getDistanceSquared() > 0f) {
														engaged = true
														draggingIndex = index
														dragDeltaX = 0f
													}

													if (engaged && draggingIndex == index) {
														dragDeltaX += change.positionChange().x
													}

													if (engaged) {
														change.consume()
													}
												}

												val preview = reorderPreview

												if (engaged && preview != null && preview.targetIndex != preview.fromIndex) {
													onReorder(preview.fromIndex, preview.targetIndex)
												}
											} finally {
												// Runs for a release and for a gesture cancelled under the drag, so no tab
												// is left displaced.
												if (engaged) {
													draggingIndex = null
													dragDeltaX = 0f
													clickTracker.reset()
													reorderGeneration++
												}
											}
										}
									},
						) {
							key(reorderGeneration) {
								val slideOffset by animateFloatAsState(
									targetValue =
										reorderPreview?.let { preview ->
											reorderSlideOffset(index, preview.fromIndex, preview.targetIndex, preview.draggedWidth)
										} ?: 0f,
									animationSpec = tween(TAB_SLIDE_MILLIS),
								)

								ContextMenuArea(items = tabMenu) {
									Tab(
										selected = index == activeIndex,
										onClick = { onSelect(workspace.id) },
										modifier =
											Modifier.graphicsLayer {
												translationX =
													if (isDragging) {
														reorderPreview?.let { preview -> dragDeltaX.coerceIn(preview.travel) } ?: dragDeltaX
													} else {
														slideOffset
													}
												alpha = if (isDragging) 0.85f else 1f
											},
									) {
										Text(text = title, style = typography.labelMedium)
									}
								}
							}
						}
					}
				}

				IconButton(
					icon = LocalEditorIcons.current.plus,
					onClick = onNew,
					contentDescription = UiStrings.localized("workspace.new"),
					modifier = Modifier.padding(horizontal = 4.dp),
					size = DpSize(24.dp, 24.dp),
					glyphSize = 16.dp,
				)
			}
			Divider()
		}
	}
}

/**
 * The in-place rename editor shown over a tab's slot, styled to match a selected tab.  The commit and
 * cancel lifecycle is [InlineRenameField]'s, with Escape routed in through the inline-edit controller.
 *
 * @param String initialName The current title, pre-selected for replacement.
 * @param Function onCommit Called with the trimmed new name when the edit is confirmed.
 * @param Function onCancel Called when the edit is abandoned.
 */
@Composable
private fun WorkspaceTabEditor(initialName: String, onCommit: (String) -> Unit, onCancel: () -> Unit) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val typography = LocalEditorTypography.current

	Box(
		modifier =
			Modifier
				.padding(horizontal = 2.dp)
				.background(colors.headerBackground, shape = shapes.medium)
				.padding(horizontal = 10.dp, vertical = 4.dp),
		contentAlignment = Alignment.Center,
	) {
		InlineRenameField(
			initialName = initialName,
			textStyle = typography.labelMedium.copy(color = colors.text),
			cursorColor = colors.text,
			onCommit = onCommit,
			onCancel = onCancel,
			modifier = Modifier.widthIn(min = 48.dp),
		)
	}
}

/**
 * The destination index for a drag-reordered tab: the number of other tabs whose center lies left of
 * the dragged tab's projected center (its measured center plus the accumulated drag).  Because the
 * dragged tab is removed before re-insertion, this count is exactly its final index.
 *
 * @param Int fromIndex The dragged tab's current index.
 * @param Float dragDeltaX The accumulated horizontal drag in pixels.
 * @param List centers The per-index measured tab centers (null where not yet measured).
 * @return Int The destination index (equal to fromIndex when it should not move).
 */
internal fun reorderTargetIndex(fromIndex: Int, dragDeltaX: Float, centers: List<Float?>): Int {
	val fromCenter = centers.getOrNull(fromIndex) ?: return fromIndex
	val projectedCenter = fromCenter + dragDeltaX
	var targetIndex = 0

	centers.forEachIndexed { otherIndex, center ->
		if (otherIndex != fromIndex && center != null && center < projectedCenter) {
			targetIndex++
		}
	}

	return targetIndex
}

/**
 * How far a tab slides aside while another is dragged, so the gap opens where a release would land:
 * each tab between the dragged tab's slot and its destination moves one dragged-tab width toward the
 * slot it leaves.
 *
 * @param Int slotIndex The sliding tab's index.
 * @param Int fromIndex The dragged tab's index.
 * @param Int targetIndex The dragged tab's predicted destination index.
 * @param Float draggedWidth The dragged tab's slot width in pixels.
 * @return Float The horizontal offset in pixels; zero for the dragged tab and tabs outside the span.
 */
internal fun reorderSlideOffset(slotIndex: Int, fromIndex: Int, targetIndex: Int, draggedWidth: Float): Float =
	when {
		targetIndex > fromIndex && slotIndex in (fromIndex + 1)..targetIndex -> {
			-draggedWidth
		}

		targetIndex < fromIndex && slotIndex in targetIndex until fromIndex -> {
			draggedWidth
		}

		else -> {
			0f
		}
	}

/**
 * The offsets a dragged tab may be drawn at, so it never leaves the strip: from its left edge meeting
 * the first slot's left edge to its right edge meeting the last slot's right edge.
 *
 * @param Int fromIndex The dragged tab's index.
 * @param List centers The per-index measured slot centers (null where not yet measured).
 * @param List widths The per-index measured slot widths (null where not yet measured).
 * @return ClosedFloatingPointRange? The allowed horizontal offsets in pixels, or null when the dragged,
 *   first, or last slot is not measured yet or the measurements disagree.
 */
internal fun reorderDragRange(fromIndex: Int, centers: List<Float?>, widths: List<Float?>): ClosedFloatingPointRange<Float>? {
	val heldCenter = centers.getOrNull(fromIndex) ?: return null
	val heldWidth = widths.getOrNull(fromIndex) ?: return null
	val firstCenter = centers.firstOrNull() ?: return null
	val firstWidth = widths.firstOrNull() ?: return null
	val lastCenter = centers.lastOrNull() ?: return null
	val lastWidth = widths.lastOrNull() ?: return null
	val heldLeft = heldCenter - heldWidth / 2f
	val leftmost = firstCenter - firstWidth / 2f - heldLeft
	val rightmost = lastCenter + lastWidth / 2f - heldLeft - heldWidth

	// Slots measured in different passes (one mid-relayout) can cross; an empty range would throw in coerceIn.
	return if (leftmost <= rightmost) leftmost..rightmost else null
}