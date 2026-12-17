package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.menu.ContextMenuArea
import at.vintagestory.modelcreator.ui.kit.menu.MenuItem
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import at.vintagestory.modelcreator.ui.workspace.WorkspaceSpaceContent
import at.vintagestory.modelcreator.ui.workspace.spaceTitle

/** The square hit size of each corner drag handle. */
private val CORNER_HANDLE_SIZE_WIDTH = 15.dp

/** The hit height of each corner drag handle. */
private val CORNER_HANDLE_SIZE_HEIGHT = 20.dp

/**
 * One leaf area: its header above the current space's content, with four corner drag handles for the
 * join, dock, and split gesture.  The space body is resolved through [WorkspaceSpaceContent].
 *
 * The leaf reports its layout coordinates to the shared [AreaDragController] and evicts them on dispose,
 * so a leaf consumed by a join cleans up after itself.  Its right-click context menu carries the same
 * structural edits plus a Change Space submenu of every space kind.
 *
 * @param LeafArea area The area to render.
 * @param AppState appState The shell state handed to the space content.
 * @param Function onCommand Sink for the header's and the corner gesture's structural edits.
 * @param Modifier modifier The layout modifier.
 */
@Composable
fun AreaLeaf(area: LeafArea, appState: AppState, onCommand: (AreaCommand) -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val borderColor =
		when {
			hovered -> {
				colors.panelBorderHover
			}

			else -> {
				colors.panelBorder
			}
		}
	val dragController = LocalAreaDragController.current

	// The right-click context menu carries the area's structural actions plus a Change Space submenu of
	// every space kind.  Built in composition so each label is localized.
	val contextItems =
		listOf(
			MenuItem.Action(
				label = UiStrings.localized("workspace.area.splitHorizontal"),
				onSelect = { onCommand(AreaCommand.SplitArea(area.id, SplitOrientation.Horizontal)) },
			),
			MenuItem.Action(
				label = UiStrings.localized("workspace.area.splitVertical"),
				onSelect = { onCommand(AreaCommand.SplitArea(area.id, SplitOrientation.Vertical)) },
			),
			MenuItem.Separator,
			MenuItem.Submenu(
				label = UiStrings.localized("workspace.area.changeSpace"),
				items =
					SpaceKind.entries.map { kind ->
						MenuItem.Action(
							label = spaceTitle(kind),
							onSelect = { onCommand(AreaCommand.SwitchSpace(area.id, kind)) },
							checked = kind == area.space,
						)
					},
			),
			MenuItem.Separator,
			MenuItem.Action(
				label = UiStrings.localized("workspace.area.close"),
				onSelect = { onCommand(AreaCommand.CloseArea(area.id)) },
			),
		)

	// Drop this leaf's captured bounds and coordinates when it leaves composition (e.g. it was consumed
	// by a join), and abandon any corner drag it was the source of.
	DisposableEffect(area.id) {
		onDispose {
			dragController?.removeBounds(area.id)

			if (dragController?.dragState?.sourceId == area.id) {
				dragController.cancelDrag()
			}
		}
	}

	Box(
		modifier =
			modifier
				.fillMaxSize()
				.onGloballyPositioned { leafCoords -> dragController?.putLeafCoordinates(area.id, leafCoords) },
	) {
		ContextMenuArea(items = contextItems, modifier = Modifier.fillMaxSize()) {
			Surface(
				modifier = Modifier.fillMaxSize().hoverable(interaction),
				border = BorderStroke(1.dp, borderColor),
				shape = shapes.large,
			) {
				Column(modifier = Modifier.fillMaxSize()) {
					AreaHeader(area = area, onCommand = onCommand)
					Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
						WorkspaceSpaceContent(area = area, appState = appState, modifier = Modifier.fillMaxSize())
					}
				}
			}
		}

		// Corner handles last so they sit above the content for hit-testing.  They only capture a real drag
		// (touch slop), so a plain tap still falls through to header controls underneath the top corners.
		if (dragController != null) {
			for (corner in AreaCorner.entries) {
				AreaCornerHandle(
					controller = dragController,
					areaId = area.id,
					corner = corner,
					onCommand = onCommand,
				)
			}
		}
	}
}

/**
 * One corner drag handle: a small hit target driving the shared [controller] through a corner drag.
 * Pointer positions are converted from this handle's local space into the controller's content-local
 * space via the captured coordinates, so the drag is tracked correctly even after the pointer leaves
 * the handle.
 *
 * @param AreaDragController controller The shared corner-drag state.
 * @param String areaId The owning leaf's id (the drag's source).
 * @param AreaCorner corner Which corner this handle is.
 * @param Function onCommand Sink for the resulting command on release.
 */
@Composable
private fun BoxScope.AreaCornerHandle(
	controller: AreaDragController,
	areaId: String,
	corner: AreaCorner,
	onCommand: (AreaCommand) -> Unit,
) {
	var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
	Box(
		modifier =
			Modifier
				.align(corner.toAlignment())
				.size(width = CORNER_HANDLE_SIZE_WIDTH, height = CORNER_HANDLE_SIZE_HEIGHT)
				.onGloballyPositioned { handleCoords = it }
				.pointerInput(areaId) {
					detectDragGestures(
						onDragStart = { startOffset ->
							contentLocalOf(controller, handleCoords, startOffset)?.let { pointer ->
								controller.beginDrag(areaId, corner, pointer)
							}
						},
						onDrag = { change, _ ->
							change.consume()
							contentLocalOf(controller, handleCoords, change.position)?.let { pointer ->
								controller.updateDrag(pointer)
							}
						},
						onDragEnd = {
							controller.endDrag()?.let { command -> onCommand(command) }
						},
						onDragCancel = { controller.cancelDrag() },
					)
				},
	)
}

/**
 * Converts a handle-local pointer [offset] into the controller's content-local space, or null when
 * the coordinates are not both attached (a transient layout state).
 *
 * @param AreaDragController controller Holds the content-space coordinates.
 * @param LayoutCoordinates? handleCoords The corner handle's coordinates.
 * @param Offset offset The pointer position in handle-local space.
 * @return Offset? The pointer in content-local space, or null.
 */
private fun contentLocalOf(
	controller: AreaDragController,
	handleCoords: LayoutCoordinates?,
	offset: Offset,
): Offset? {
	val content = controller.contentCoords

	if (content == null || handleCoords == null || !content.isAttached || !handleCoords.isAttached) {
		return null
	}

	return content.localPositionOf(handleCoords, offset)
}

/**
 * Maps a corner to the box alignment that pins a handle there.
 *
 * @return Alignment The matching corner alignment.
 */
private fun AreaCorner.toAlignment(): Alignment =
	when (this) {
		AreaCorner.TopLeft -> {
			Alignment.TopStart
		}

		AreaCorner.TopRight -> {
			Alignment.TopEnd
		}

		AreaCorner.BottomLeft -> {
			Alignment.BottomStart
		}

		AreaCorner.BottomRight -> {
			Alignment.BottomEnd
		}
	}