package at.vintagestory.modelcreator.ui.tree

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.GroupChange
import at.vintagestory.modelcreator.edit.GroupId
import at.vintagestory.modelcreator.edit.UnspecifiedChange
import at.vintagestory.modelcreator.edit.elementGroupPath
import at.vintagestory.modelcreator.edit.findGroup
import at.vintagestory.modelcreator.edit.groupPath
import at.vintagestory.modelcreator.edit.selectionAfterClick
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.kit.Divider
import at.vintagestory.modelcreator.ui.kit.IconSlot
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.Tooltip
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.button.DisclosureChevron
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.field.SEARCH_FIELD_WIDTH
import at.vintagestory.modelcreator.ui.kit.field.SearchField
import at.vintagestory.modelcreator.ui.kit.menu.ContextMenuArea
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.kit.singleOrDoubleClick
import at.vintagestory.modelcreator.ui.kit.textentry.InlineRenameField
import at.vintagestory.modelcreator.ui.rowdrag.RowCoordinatesHolder
import at.vintagestory.modelcreator.ui.rowdrag.RowDragController
import at.vintagestory.modelcreator.ui.rowdrag.RowDragLabel
import at.vintagestory.modelcreator.ui.rowdrag.RowDragRole
import at.vintagestory.modelcreator.ui.rowdrag.parkCancelOnSeam
import at.vintagestory.modelcreator.ui.rowdrag.rememberRowDragRole
import at.vintagestory.modelcreator.ui.rowdrag.rowDropHighlight
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawIcon

/**
 * Draws the dashed ancestry guides behind a tree row, one vertical line per ancestor column.
 *
 * @param Int depth The row's nesting depth, which sets how many ancestor guides are drawn.
 * @param Int rowIndex The row's index in the visible list, setting the continuous dash phase.
 * @param Color color The guide line color.
 * @return Modifier This modifier drawing the guides behind the row.
 */
private fun Modifier.treeAncestryGuides(depth: Int, rowIndex: Int, color: Color): Modifier =
	drawBehind {
		if (depth <= 0) {
			return@drawBehind
		}

		val dashOnPx = 2.dp.toPx()
		val dashOffPx = 3.dp.toPx()
		val dashPeriodPx = dashOnPx + dashOffPx
		val dashPhasePx = (rowIndex * size.height) % dashPeriodPx
		val pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOnPx, dashOffPx), dashPhasePx)
		var ancestorLevel = 0

		while (ancestorLevel < depth) {
			val lineX =
				TREE_ROW_PADDING_HORIZONTAL.toPx() +
					TREE_INDENT_PER_DEPTH.toPx() * ancestorLevel +
					TREE_CHEVRON_WIDTH.toPx() / 2f

			drawLine(
				color = color,
				start = Offset(lineX, 0f),
				end = Offset(lineX, size.height),
				strokeWidth = 1.dp.toPx(),
				pathEffect = pathEffect,
			)
			ancestorLevel += 1
		}
	}

/**
 * Draws the insertion line for a before or after drop on a tree row.
 *
 * @param TreeDropMode? dropMode The row's drop band, or null when it is not a target.
 * @param Color accentColor The insertion line color.
 * @return Modifier This modifier drawing the line behind the row.
 */
private fun Modifier.treeDropLine(dropMode: TreeDropMode?, accentColor: Color): Modifier =
	drawBehind {
		val strokeWidth = 2.dp.toPx()
		val edgeY =
			when (dropMode) {
				TreeDropMode.BEFORE -> {
					strokeWidth / 2f
				}

				TreeDropMode.AFTER -> {
					size.height - strokeWidth / 2f
				}

				else -> {
					return@drawBehind
				}
			}

		drawLine(
			color = accentColor,
			start = Offset(0f, edgeY),
			end = Offset(size.width, edgeY),
			strokeWidth = strokeWidth,
		)
	}

/**
 * Toggles one element path in the document's fold state without marking the document dirty.
 *
 * @param EditorSession session The editing session holding the document.
 * @param String path The element path to collapse or expand.
 */
private fun toggleCollapsedPath(session: EditorSession, path: String) {
	session.beginIgnoringModifications()
	session.updateDocument { document ->
		val collapsedPaths = parseCollapsedTreePaths(document.collapsedPaths).toMutableSet()

		if (path in collapsedPaths) {
			collapsedPaths.remove(path)
		} else {
			collapsedPaths.add(path)
		}

		document.copy(collapsedPaths = serializeCollapsedTreePaths(collapsedPaths))
	}
	session.endIgnoringModifications()
}

/**
 * Builds the default cube a tree Add click inserts.
 *
 * @param EditorDocument document The document whose first texture code seeds the new element.
 * @return Element The new cube element.
 */
private fun defaultNewElement(document: EditorDocument): Element {
	val baseElement = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0))
	val firstTextureCode = document.texturesByCode.keys.firstOrNull()

	if (firstTextureCode == null) {
		return baseElement
	}

	return baseElement.copy(
		faces = baseElement.faces.mapValues { entry -> entry.value.copy(textureCode = firstTextureCode) },
	)
}

/**
 * Draws one combined group or element tree row with fold, visibility, selection, rename, menu, and drag gestures.
 *
 * @param TreeRow row The row data.
 * @param Int rowIndex The row's index in the visible list.
 * @param Boolean selected Whether this row is directly selected.
 * @param Boolean active Whether this row is the active selection row.
 * @param Boolean containsSelection Whether this group row contains a selection in its subtree.
 * @param Color textColor The resolved row text color.
 * @param Boolean renaming Whether this row is showing its inline rename editor.
 * @param RowDragController<TreeDragPayload> dragController The tree panel's shared row drag state.
 * @param EditorDocument document The document used for name validation and drag bands.
 * @param Function onSelect Applies a click-selection gesture with the pointer modifiers.
 * @param Function onStartRename Selects this row and opens its inline rename editor.
 * @param Function onCommitRename Commits this row's inline rename.
 * @param Function onCancelRename Abandons this row's inline rename.
 * @param Function onToggleExpand Toggles this row's fold state.
 * @param Function onToggleVisible Toggles this row's editor visibility.
 * @param Function onDrop Applies the active row drag on release.
 * @param Function isInvalidRename Reports whether a candidate rename is invalid.
 * @param Function menuItems Builds this row's context menu entries.
 */
@Composable
private fun TreeRowItem(
	row: TreeRow,
	rowIndex: Int,
	selected: Boolean,
	active: Boolean,
	containsSelection: Boolean,
	textColor: Color,
	renaming: Boolean,
	dragController: RowDragController<TreeDragPayload>,
	document: EditorDocument,
	onSelect: (PointerKeyboardModifiers) -> Unit,
	onStartRename: () -> Unit,
	onCommitRename: (String) -> Unit,
	onCancelRename: () -> Unit,
	onToggleExpand: () -> Unit,
	onToggleVisible: () -> Unit,
	onDrop: () -> Unit,
	isInvalidRename: (String) -> Boolean,
	menuItems: () -> List<MenuItem>,
) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val typography = LocalEditorTypography.current
	val icons = LocalEditorIcons.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val boundsHolder = remember { RowCoordinatesHolder() }
	val currentOnDrop by rememberUpdatedState(onDrop)
	val dragPayload: TreeDragPayload =
		row.group?.let { group -> TreeDragPayload.GroupDragPayload(group.id, group.name) }
			?: TreeDragPayload.ElementDragPayload(row.element?.name ?: ElementId(""))
	val dragRole by dragController.rememberRowDragRole(row.key) { dragged, fraction ->
		treeRowDropMode(document, dragged, row, fraction)
	}
	val isDragged = dragRole == RowDragRole.Dragged
	val dropMode = dragRole.bandOrNull
	val rowBackground =
		when {
			selected -> {
				colors.selection
			}

			containsSelection -> {
				colors.selectionAncestorBackground
			}

			hovered -> {
				colors.rowHover
			}

			rowIndex % 2 == 1 -> {
				colors.rowStripe
			}

			else -> {
				Color.Transparent
			}
		}
	val iconTint =
		when {
			row.hidden -> {
				colors.textMuted.copy(alpha = 0.55f)
			}

			selected -> {
				colors.selectionText
			}

			row.isGroup -> {
				colors.accent
			}

			else -> {
				colors.textMuted
			}
		}
	val eyeTint =
		when {
			row.hidden -> {
				colors.textMuted.copy(alpha = 0.55f)
			}

			selected -> {
				colors.selectionText
			}

			else -> {
				colors.textMuted
			}
		}

	DisposableEffect(row.key) {
		onDispose { dragController.clearBounds(row.key) }
	}

	ContextMenuArea(itemsOnOpen = menuItems, modifier = Modifier.fillMaxWidth()) {
		Tooltip(text = row.displayName, modifier = Modifier.fillMaxWidth()) {
			Row(
				modifier =
					Modifier
						.fillMaxWidth()
						.height(TREE_ROW_HEIGHT)
						.hoverable(interaction)
						.onGloballyPositioned { coordinates ->
							boundsHolder.coordinates = coordinates
							dragController.reportBounds(row.key, coordinates.boundsInWindow())
						}.pointerInput(dragController, row.key, dragPayload) {
							detectDragGestures(
								onDragStart = { localOffset ->
									val bounds = boundsHolder.coordinates?.boundsInWindow()

									if (bounds != null) {
										dragController.start(
											rowKey = row.key,
											payload = dragPayload,
											windowX = bounds.left + localOffset.x,
											windowY = bounds.top + localOffset.y,
										)
									}
								},
								onDrag = { change, _ ->
									change.consume()
									val bounds = boundsHolder.coordinates?.boundsInWindow()

									if (bounds != null) {
										dragController.drag(
											windowX = bounds.left + change.position.x,
											windowY = bounds.top + change.position.y,
										)
									}
								},
								onDragEnd = {
									if (dragController.isDragging) {
										currentOnDrop()
									}
								},
								onDragCancel = { dragController.cancel() },
							)
						}.singleOrDoubleClick(
							enabled = !renaming,
							onSingle = onSelect,
							onDouble = onStartRename,
						).focusProperties { canFocus = false }
						.background(rowBackground, shape = shapes.small)
						.then(if (active) Modifier.border(1.dp, colors.accent, shapes.small) else Modifier)
						.rowDropHighlight(active = dropMode == TreeDropMode.ON, shape = shapes.small, colors = colors)
						.treeAncestryGuides(row.depth, rowIndex, colors.treeGuideLine)
						.treeDropLine(dropMode, colors.accent)
						.padding(
							start = TREE_ROW_PADDING_HORIZONTAL + TREE_INDENT_PER_DEPTH * row.depth,
							end = TREE_ROW_PADDING_HORIZONTAL,
						),
				verticalAlignment = Alignment.CenterVertically,
			) {
				if (row.hasChildren) {
					Box(
						modifier =
							Modifier
								.size(width = TREE_CHEVRON_WIDTH, height = TREE_ROW_HEIGHT)
								.clickable(onClick = onToggleExpand)
								.focusProperties { canFocus = false },
						contentAlignment = Alignment.Center,
					) {
						DisclosureChevron(
							expanded = !row.collapsed,
							tint = iconTint,
							contentDescription = if (row.collapsed) UiStrings.menuSubmenuCollapsed else UiStrings.menuSubmenuExpanded,
						)
					}
				} else {
					Spacer(Modifier.width(TREE_CHEVRON_WIDTH))
				}

				Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
					Canvas(modifier = Modifier.size(12.dp)) {
						drawIcon(if (row.isGroup) icons.folder else icons.cube, iconTint)
					}
				}

				Spacer(Modifier.width(3.dp))

				if (renaming) {
					Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
						InlineRenameField(
							initialName = row.displayName,
							textStyle = typography.labelMedium.copy(color = textColor),
							cursorColor = textColor,
							onCommit = onCommitRename,
							onCancel = onCancelRename,
							modifier = Modifier.fillMaxWidth(),
							isInvalid = isInvalidRename,
							invalidColor = colors.signalBad,
						)
					}
				} else {
					Text(
						text = row.displayName,
						style = typography.labelMedium,
						color = textColor,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f),
					)
				}

				IconSlot(
					icon = if (row.hidden) icons.eyeOff else icons.eye,
					contentDescription = UiStrings.treeToggleVisibility,
					tint = eyeTint,
					modifier =
						Modifier
							.clickable(onClick = onToggleVisible)
							.focusProperties { canFocus = false },
					slotSize = DpSize(18.dp, 18.dp),
					glyphSize = 13.dp,
					hoverLabel = UiStrings.treeToggleVisibility,
				)
			}
		}
	}
}

/**
 * Draws the root drop zone shown while a tree row is being dragged.
 *
 * @param RowDragController<TreeDragPayload> dragController The tree panel's shared row drag state.
 */
@Composable
private fun TreeRootDropRow(dragController: RowDragController<TreeDragPayload>) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val typography = LocalEditorTypography.current
	val dragRole by dragController.rememberRowDragRole(TREE_ROOT_DROP_KEY) { _, _ ->
		TreeDropMode.ON
	}
	val active = dragRole.bandOrNull == TreeDropMode.ON

	DisposableEffect(TREE_ROOT_DROP_KEY) {
		onDispose { dragController.clearBounds(TREE_ROOT_DROP_KEY) }
	}

	Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
		Row(
			modifier =
				Modifier
					.fillMaxWidth()
					.height(TREE_ROW_HEIGHT)
					.onGloballyPositioned { coordinates ->
						dragController.reportBounds(TREE_ROOT_DROP_KEY, coordinates.boundsInWindow())
					}.background(if (active) colors.dropTargetBackground else Color.Transparent, shape = shapes.small)
					.then(if (active) Modifier.rowDropHighlight(active = true, shape = shapes.small, colors = colors) else Modifier)
					.border(1.dp, colors.controlBorder, shapes.small)
					.padding(horizontal = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.Center,
		) {
			Text(
				text = UiStrings.treeRootDrop,
				style = typography.labelSmall,
				color = if (active) colors.accent else colors.textMuted,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		}
	}
}

/**
 * The combined group and layer tree panel with Blender-style selection, visibility, rename, and drag controls.
 *
 * Plain clicks replace the element selection, Ctrl/Cmd toggles, and Shift selects the visible range.  Clicking a
 * group row directly selects the group layer (clearing element selection) so group actions and Delete target the
 * group; group rows also receive an ancestor tint when a selected element lives inside them.
 *
 * @param EditorSession session The editing session whose document tree it shows.
 * @param AppState appState The shell state supplying document actions.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun ElementTreePanel(session: EditorSession, appState: AppState, modifier: Modifier = Modifier) {
	val editorState by session.state.collectAsState()
	val settings by appState.settings.collectAsState()
	val colorConfig by appState.colorConfig.collectAsState()
	val document = editorState.document
	val selection = editorState.selection
	val selectedElementIds = selection.effectiveElementIds()
	val collapsedPaths = remember(document.collapsedPaths) { parseCollapsedTreePaths(document.collapsedPaths) }
	var filterQuery by remember { mutableStateOf("") }
	val visibleRows = remember(document, collapsedPaths, filterQuery) { buildVisibleTreeRows(document, collapsedPaths, filterQuery) }
	val visibleElements = remember(visibleRows) { visibleElementOrder(visibleRows) }
	val scrollState = rememberScrollState()
	val focusRequester = remember { FocusRequester() }
	val colors = LocalEditorUiColors.current
	val icons = LocalEditorIcons.current
	val typography = LocalEditorTypography.current
	val density = LocalDensity.current
	val rowHeightPx = with(density) { TREE_ROW_HEIGHT.roundToPx() }
	val dragController = remember { RowDragController<TreeDragPayload>() }
	var renamingElementId by remember { mutableStateOf<ElementId?>(null) }
	var renamingGroupId by remember { mutableStateOf<GroupId?>(null) }
	var requestedGroupId by remember { mutableStateOf<GroupId?>(null) }
	val selectedGroupId = requestedGroupId?.takeIf { groupId -> document.findGroup(groupId) != null }
	val selectedAncestorGroupIds =
		remember(document, selectedElementIds, selectedGroupId) {
			val groupIds = LinkedHashSet<GroupId>()

			for (elementId in selectedElementIds) {
				groupIds.addAll(document.elementGroupPath(elementId))
			}

			if (selectedGroupId != null) {
				groupIds.addAll(document.groupPath(selectedGroupId).dropLast(1))
			}

			groupIds
		}
	val activeRowKey =
		selectedGroupId?.let { groupId -> "group:${groupId.value}" }
			?: selection.selectedElementId?.let { elementId -> "element:${elementId.value}" }

	dragController.parkCancelOnSeam()

	LaunchedEffect(requestedGroupId, document.groups) {
		val candidateGroupId = requestedGroupId

		if (candidateGroupId != null && document.findGroup(candidateGroupId) == null) {
			requestedGroupId = null
		}
	}

	LaunchedEffect(activeRowKey, visibleRows) {
		val activeKey = activeRowKey ?: return@LaunchedEffect
		val activeIndex = visibleRows.indexOfFirst { row -> row.key == activeKey }

		if (activeIndex < 0) {
			return@LaunchedEffect
		}

		val viewportHeight = scrollState.viewportSize

		if (viewportHeight <= 0) {
			return@LaunchedEffect
		}

		val rowTop = activeIndex * rowHeightPx
		val rowBottom = rowTop + rowHeightPx
		val currentTop = scrollState.value

		if (rowTop < currentTop) {
			scrollState.animateScrollTo(rowTop)
		} else if (rowBottom > currentTop + viewportHeight) {
			scrollState.animateScrollTo(rowBottom - viewportHeight)
		}
	}

	val selectGroupRow: (GroupId) -> Unit = { groupId ->
		focusRequester.requestFocus()
		requestedGroupId = groupId
		renamingElementId = null
		session.selectElement(null)
	}
	val selectElementRow: (ElementId, PointerKeyboardModifiers) -> Unit = { elementId, modifiers ->
		focusRequester.requestFocus()
		requestedGroupId = null
		val clickModifier = treeSelectionClickModifier(modifiers)
		val candidate = selectionAfterClick(session.selection, elementId, visibleElements, clickModifier)

		session.selectElements(candidate.selectedElementIds, candidate.selectedElementId)
	}
	val startElementRename: (ElementId) -> Unit = { elementId ->
		focusRequester.requestFocus()
		requestedGroupId = null
		session.selectElements(setOf(elementId), elementId)
		renamingGroupId = null
		renamingElementId = elementId
	}
	val startGroupRename: (GroupId) -> Unit = { groupId ->
		focusRequester.requestFocus()
		requestedGroupId = groupId
		session.selectElement(null)
		renamingElementId = null
		renamingGroupId = groupId
	}
	val ensureElementContextSelection: (ElementId) -> Unit = { elementId ->
		if (elementId !in session.selection.effectiveElementIds()) {
			requestedGroupId = null
			session.selectElements(setOf(elementId), elementId)
		}
	}
	val addGroup: () -> Unit = {
		focusRequester.requestFocus()
		val parentGroupId = selectedGroupId
		val newGroupId = session.addGroup(parentGroupId = parentGroupId)

		if (parentGroupId != null) {
			session.setGroupCollapsed(parentGroupId, false)
		}

		requestedGroupId = newGroupId
		renamingElementId = null
		session.selectElement(null)
	}
	val addCube: () -> Unit = {
		focusRequester.requestFocus()
		val targetGroupId = selectedGroupId
		val addedId = session.addRootElement(defaultNewElement(document))

		if (addedId != null && targetGroupId != null) {
			session.moveElementIntoGroup(addedId, targetGroupId)
			session.setGroupCollapsed(targetGroupId, false)
		}

		requestedGroupId = null
	}
	val duplicateSelection: () -> Unit = {
		focusRequester.requestFocus()
		requestedGroupId = null
		session.duplicateSelectedElements()
	}
	val deleteSelection: () -> Unit = {
		focusRequester.requestFocus()
		val groupId = selectedGroupId

		if (groupId != null) {
			session.deleteGroup(groupId)
			requestedGroupId = null
		} else {
			session.removeSelectedElements()
		}
	}
	val setAllCollapsed: (Boolean) -> Unit = { collapsed ->
		focusRequester.requestFocus()
		val elementPaths = if (collapsed) collectCollapsibleElementPaths(session.document.rootElements) else emptySet()
		val serializedPaths = serializeCollapsedTreePaths(elementPaths)
		val firstGroupId = session.document.groups.firstOrNull()?.id
		val change =
			if (firstGroupId != null) {
				GroupChange.SetCollapsed(firstGroupId, collapsed)
			} else {
				UnspecifiedChange
			}

		session.mutate(change) { current ->
			current.copy(
				groups = current.groups.map { group -> group.copy(collapsed = collapsed) },
				collapsedPaths = serializedPaths,
			)
		}
	}

	Surface(modifier = modifier.fillMaxWidth(), color = colors.panelBackground) {
		Column(modifier = Modifier.fillMaxSize()) {
			Row(
				modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
				horizontalArrangement = Arrangement.spacedBy(2.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				IconButton(
					icon = icons.folderPlus,
					onClick = addGroup,
					contentDescription = UiStrings.tooltipTreeAddGroup,
				)
				Tooltip(text = UiStrings.tooltipTreeAddCube) {
					Button(
						label = UiStrings.treeAdd,
						onClick = addCube,
						primary = false,
					)
				}
				IconButton(
					icon = icons.copy,
					onClick = duplicateSelection,
					contentDescription = UiStrings.tooltipTreeDuplicate,
					enabled = selectedElementIds.isNotEmpty(),
				)
				IconButton(
					icon = icons.minus,
					onClick = deleteSelection,
					contentDescription = UiStrings.tooltipTreeRemove,
					enabled = selectedGroupId != null || selectedElementIds.isNotEmpty(),
				)
				Spacer(Modifier.weight(1f))
				IconButton(
					icon = icons.expandAll,
					onClick = { setAllCollapsed(false) },
					contentDescription = UiStrings.tooltipTreeExpandAll,
				)
				IconButton(
					icon = icons.collapseAll,
					onClick = { setAllCollapsed(true) },
					contentDescription = UiStrings.tooltipTreeCollapseAll,
				)
			}

			BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 1.dp)) {
				val availableWidth = maxWidth - 4.dp

				SearchField(
					value = filterQuery,
					onValueChange = { newQuery -> filterQuery = newQuery },
					width = minOf(availableWidth.coerceAtLeast(72.dp), SEARCH_FIELD_WIDTH),
					placeholder = UiStrings.treeFilterPlaceholder,
					clearContentDescription = UiStrings.treeClearFilter,
				)
			}

			Divider()

			Box(
				modifier =
					Modifier
						.weight(1f)
						.fillMaxWidth()
						.background(colors.panelBackground)
						.focusRequester(focusRequester)
						.focusable()
						.onPreviewKeyEvent { event ->
							if (event.type != KeyEventType.KeyDown) {
								return@onPreviewKeyEvent false
							}

							if (renamingElementId != null || renamingGroupId != null) {
								return@onPreviewKeyEvent false
							}

							val activeKey = activeRowKey
							val activeIndex = visibleRows.indexOfFirst { row -> row.key == activeKey }
							val activeRow = visibleRows.getOrNull(activeIndex)

							when (event.key) {
								Key.DirectionUp, Key.DirectionDown -> {
									val targetIndex =
										if (event.key == Key.DirectionUp) {
											when {
												activeIndex > 0 -> {
													activeIndex - 1
												}

												activeIndex < 0 && visibleRows.isNotEmpty() -> {
													visibleRows.lastIndex
												}

												else -> {
													-1
												}
											}
										} else {
											when {
												activeIndex >= 0 && activeIndex < visibleRows.lastIndex -> {
													activeIndex + 1
												}

												activeIndex < 0 && visibleRows.isNotEmpty() -> {
													0
												}

												else -> {
													-1
												}
											}
										}

									if (targetIndex < 0) {
										return@onPreviewKeyEvent false
									}

									val targetRow = visibleRows[targetIndex]
									val targetElementId = targetRow.element?.name

									if (event.isShiftPressed && targetElementId != null) {
										requestedGroupId = null
										session.extendElementSelection(targetElementId, visibleElements)

										return@onPreviewKeyEvent true
									}

									val targetGroupId = targetRow.group?.id

									if (targetGroupId != null) {
										selectGroupRow(targetGroupId)
									} else if (targetElementId != null) {
										requestedGroupId = null
										session.selectElements(setOf(targetElementId), targetElementId)
									}

									true
								}

								Key.DirectionLeft -> {
									val group = activeRow?.group

									if (group != null) {
										if (activeRow.hasChildren && !group.collapsed) {
											session.setGroupCollapsed(group.id, true)

											true
										} else {
											val parentGroupId = activeRow.parentGroupId

											if (parentGroupId != null) {
												selectGroupRow(parentGroupId)

												true
											} else {
												false
											}
										}
									} else {
										val element = activeRow?.element

										if (element == null) {
											false
										} else if (element.children.isNotEmpty() && activeRow.path !in collapsedPaths) {
											toggleCollapsedPath(session, activeRow.path)

											true
										} else if (activeRow.parentId != null) {
											requestedGroupId = null
											session.selectElements(setOf(activeRow.parentId), activeRow.parentId)

											true
										} else if (activeRow.parentGroupId != null) {
											selectGroupRow(activeRow.parentGroupId)

											true
										} else {
											false
										}
									}
								}

								Key.DirectionRight -> {
									val group = activeRow?.group

									if (group != null) {
										if (activeRow.hasChildren && group.collapsed) {
											session.setGroupCollapsed(group.id, false)

											true
										} else {
											false
										}
									} else {
										val element = activeRow?.element

										if (element != null && element.children.isNotEmpty() && activeRow.path in collapsedPaths) {
											toggleCollapsedPath(session, activeRow.path)

											true
										} else {
											false
										}
									}
								}

								Key.Enter, Key.NumPadEnter, Key.F2 -> {
									val group = activeRow?.group
									val elementId = activeRow?.element?.name

									if (group != null) {
										startGroupRename(group.id)

										true
									} else if (elementId != null) {
										startElementRename(elementId)

										true
									} else {
										false
									}
								}

								Key.Delete -> {
									if (selectedGroupId != null || selectedElementIds.isNotEmpty()) {
										deleteSelection()

										true
									} else {
										false
									}
								}

								Key.G -> {
									if (event.isCtrlPressed || event.isMetaPressed) {
										if (event.isShiftPressed) {
											val groupId = selectedGroupId

											if (groupId != null) {
												session.ungroupGroup(groupId)
												requestedGroupId = null

												true
											} else {
												false
											}
										} else if (selectedElementIds.isNotEmpty()) {
											val newGroupId = session.groupSelectedElements()

											if (newGroupId != null) {
												session.selectElement(null)
												requestedGroupId = newGroupId

												true
											} else {
												false
											}
										} else {
											false
										}
									} else {
										false
									}
								}

								else -> {
									false
								}
							}
						},
			) {
				Box(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
					Column(modifier = Modifier.fillMaxWidth()) {
						if (visibleRows.isEmpty()) {
							Box(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
								Text(text = UiStrings.treeEmpty, style = typography.bodySmall, color = colors.textMuted)
							}
						} else {
							for ((rowIndex, row) in visibleRows.withIndex()) {
								val group = row.group
								val element = row.element

								key(row.key) {
									if (group != null) {
										val selected = selectedGroupId == group.id
										val containsSelection = !selected && group.id in selectedAncestorGroupIds
										val rowTextColor =
											when {
												row.hidden -> {
													colors.textMuted.copy(alpha = 0.55f)
												}

												selected -> {
													colors.selectionText
												}

												else -> {
													colors.text
												}
											}

										TreeRowItem(
											row = row,
											rowIndex = rowIndex,
											selected = selected,
											active = selected,
											containsSelection = containsSelection,
											textColor = rowTextColor,
											renaming = renamingGroupId == group.id,
											dragController = dragController,
											document = document,
											onSelect = { _ -> selectGroupRow(group.id) },
											onStartRename = { startGroupRename(group.id) },
											onCommitRename = { newName ->
												renamingGroupId = null
												session.renameGroup(group.id, newName)
												focusRequester.requestFocus()
											},
											onCancelRename = {
												renamingGroupId = null
												focusRequester.requestFocus()
											},
											onToggleExpand = {
												focusRequester.requestFocus()
												session.setGroupCollapsed(group.id, !group.collapsed)
											},
											onToggleVisible = {
												focusRequester.requestFocus()
												session.setGroupVisible(group.id, !group.visible)
											},
											onDrop = {
												val dragged = dragController.draggedPayload
												val targetKey = dragController.dropTargetKey
												val targetFraction = dragController.dropTargetFraction ?: 0.5f

												dragController.end()

												if (dragged != null && targetKey != null) {
													val target =
														resolveTreeDragDropTarget(
															rows = visibleRows,
															document = session.document,
															dragged = dragged,
															targetRowKey = targetKey,
															fraction = targetFraction,
														)

													if (target != null) {
														val changed =
															applyTreeDragDrop(
																session = session,
																dragged = dragged,
																target = target,
																rows = visibleRows,
																repositionWhenReparented = settings.repositionWhenReparented,
															)

														if (changed) {
															when (dragged) {
																is TreeDragPayload.ElementDragPayload -> {
																	requestedGroupId = null
																}

																is TreeDragPayload.GroupDragPayload -> {
																	session.selectElement(null)
																	requestedGroupId = dragged.groupId
																}
															}
														}
													}
												}
											},
											isInvalidRename = { false },
											menuItems = {
												listOf(
													MenuItem.Action(
														label = UiStrings.treeNewGroupHere,
														icon = icons.folderPlus,
														onSelect = {
															focusRequester.requestFocus()
															val newGroupId = session.addGroup(parentGroupId = group.id)

															session.setGroupCollapsed(group.id, false)
															session.selectElement(null)
															requestedGroupId = newGroupId
														},
													),
													MenuItem.Action(
														label = UiStrings.treeNewCubeInside,
														icon = icons.cube,
														onSelect = {
															focusRequester.requestFocus()
															val addedId = session.addRootElement(defaultNewElement(document))

															if (addedId != null) {
																session.moveElementIntoGroup(addedId, group.id)
																session.setGroupCollapsed(group.id, false)
															}

															requestedGroupId = null
														},
													),
													MenuItem.Separator,
													MenuItem.Action(
														label = UiStrings.treeRename,
														onSelect = { startGroupRename(group.id) },
													),
													MenuItem.Action(
														label = UiStrings.treeUngroup,
														onSelect = {
															focusRequester.requestFocus()
															session.ungroupGroup(group.id)

															if (selectedGroupId == group.id) {
																requestedGroupId = null
															}
														},
													),
													MenuItem.Action(
														label = UiStrings.treeDeleteGroupContents,
														icon = icons.minus,
														onSelect = {
															focusRequester.requestFocus()
															session.deleteGroup(group.id)

															if (selectedGroupId == group.id) {
																requestedGroupId = null
															}
														},
													),
												)
											},
										)
									} else if (element != null) {
										val elementId = element.name
										val selected = elementId in selectedElementIds
										val active = selection.selectedElementId == elementId
										val configuredColor =
											resolveConfiguredTreeElementColor(
												elementName = elementId.value,
												colorConfig = colorConfig,
												ancestorNames = row.ancestorNames.map { ancestor -> ancestor.value },
											)
										val baseColor =
											configuredColor
												?: if (selected) {
													colors.selectionText
												} else {
													resolveTreeElementColor(
														elementName = elementId.value,
														darkMode = settings.darkMode,
														colorConfig = colorConfig,
														ancestorNames = row.ancestorNames.map { ancestor -> ancestor.value },
													)
												}
										val rowTextColor = if (row.hidden) baseColor.copy(alpha = 0.55f) else baseColor

										TreeRowItem(
											row = row,
											rowIndex = rowIndex,
											selected = selected,
											active = active,
											containsSelection = false,
											textColor = rowTextColor,
											renaming = renamingElementId == elementId,
											dragController = dragController,
											document = document,
											onSelect = { modifiers -> selectElementRow(elementId, modifiers) },
											onStartRename = { startElementRename(elementId) },
											onCommitRename = { newName ->
												renamingElementId = null
												val candidateName = newName.replace(",", "").trim()

												if (candidateName.isNotEmpty() && candidateName != elementId.value) {
													val candidate = ElementId(candidateName)

													if (!document.isElementNameUsed(candidate, elementId)) {
														session.renameElement(elementId, candidate)
													}
												}

												focusRequester.requestFocus()
											},
											onCancelRename = {
												renamingElementId = null
												focusRequester.requestFocus()
											},
											onToggleExpand = {
												focusRequester.requestFocus()
												toggleCollapsedPath(session, row.path)
											},
											onToggleVisible = {
												focusRequester.requestFocus()
												session.setElementVisible(elementId, !element.renderInEditor)
											},
											onDrop = {
												val dragged = dragController.draggedPayload
												val targetKey = dragController.dropTargetKey
												val targetFraction = dragController.dropTargetFraction ?: 0.5f

												dragController.end()

												if (dragged != null && targetKey != null) {
													val target =
														resolveTreeDragDropTarget(
															rows = visibleRows,
															document = session.document,
															dragged = dragged,
															targetRowKey = targetKey,
															fraction = targetFraction,
														)

													if (target != null) {
														val changed =
															applyTreeDragDrop(
																session = session,
																dragged = dragged,
																target = target,
																rows = visibleRows,
																repositionWhenReparented = settings.repositionWhenReparented,
															)

														if (changed) {
															when (dragged) {
																is TreeDragPayload.ElementDragPayload -> {
																	requestedGroupId = null
																}

																is TreeDragPayload.GroupDragPayload -> {
																	session.selectElement(null)
																	requestedGroupId = dragged.groupId
																}
															}
														}
													}
												}
											},
											isInvalidRename = { candidateName ->
												val sanitized = candidateName.replace(",", "")

												sanitized.isNotEmpty() &&
													document.isElementNameUsed(ElementId(sanitized), elementId)
											},
											menuItems = {
												listOf(
													MenuItem.Action(
														label = UiStrings.treeAdd,
														icon = icons.plus,
														onSelect = {
															focusRequester.requestFocus()
															session.addElement(defaultNewElement(document), elementId)
															requestedGroupId = null
														},
													),
													MenuItem.Action(
														label = UiStrings.treeDuplicate,
														icon = icons.copy,
														onSelect = {
															focusRequester.requestFocus()
															ensureElementContextSelection(elementId)
															session.duplicateSelectedElements()
															requestedGroupId = null
														},
													),
													MenuItem.Action(
														label = UiStrings.treeRemove,
														icon = icons.minus,
														onSelect = {
															focusRequester.requestFocus()
															ensureElementContextSelection(elementId)
															session.removeSelectedElements()
															requestedGroupId = null
														},
													),
													MenuItem.Separator,
													MenuItem.Action(
														label = UiStrings.panelElementName,
														onSelect = {
															ensureElementContextSelection(elementId)
															startElementRename(elementId)
														},
													),
													MenuItem.Action(
														label = UiStrings.treeGroupSelected,
														icon = icons.folderPlus,
														enabled = session.selection.effectiveElementIds().isNotEmpty(),
														onSelect = {
															focusRequester.requestFocus()
															ensureElementContextSelection(elementId)
															val newGroupId = session.groupSelectedElements()

															if (newGroupId != null) {
																session.selectElement(null)
																requestedGroupId = newGroupId
															}
														},
													),
												)
											},
										)
									}
								}
							}
						}
					}
				}

				VerticalScrollbarOverlay(scrollState)
			}

			if (dragController.isDragging) {
				TreeRootDropRow(dragController)
				RowDragLabel(
					label = dragController.draggedPayload?.label ?: "",
					pointerInWindow = { dragController.pointerInWindow },
				)
			}
		}
	}
}