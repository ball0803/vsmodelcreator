package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.AreaNode
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.MIN_RATIO
import at.vintagestory.modelcreator.ui.workspace.SplitNode
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation

/*
 * The area tree on screen: the recursive renderer (this file), one leaf with its header and corner
 * handles (AreaLeaf.kt, AreaHeader.kt), the draggable divider and its drag session (Splitter.kt,
 * SplitterDragSession.kt, SplitterDragCancel.kt), and the corner drag that joins, docks, and splits
 * areas (AreaDragController.kt, AreaDragOverlay.kt).  Everything here renders or gestures over the model
 * in the workspace package and hands its edits up: a structural edit as an AreaCommand, a ratio drag as
 * a rewritten subtree.
 */

/**
 * Renders an area tree recursively: a [LeafArea] becomes an [AreaLeaf]; a [SplitNode] becomes a split
 * container.  A leaf is wrapped in key(id) so its composition identity follows the stable area id rather
 * than its position, preserving its state across splits and reorders.
 *
 * @param AreaNode node The node to render.
 * @param AppState appState The shell state handed to the leaf's space content.
 * @param Function onNodeChange Receives a rewritten replacement for this node (ratio edits).
 * @param Function onCommand Sink for structural edits from the areas.
 * @param Modifier modifier The layout modifier.
 * @param Function onSplitterDragChange Receives true when a splitter drag begins anywhere in this subtree
 *   and false when it ends; the persistence layer paces layout saves on it.
 */
@Composable
fun AreaTree(
	node: AreaNode,
	appState: AppState,
	onNodeChange: (AreaNode) -> Unit,
	onCommand: (AreaCommand) -> Unit,
	modifier: Modifier = Modifier,
	onSplitterDragChange: (Boolean) -> Unit = {},
) {
	when (node) {
		is LeafArea -> {
			key(node.id) {
				AreaLeaf(
					area = node,
					appState = appState,
					onCommand = onCommand,
					modifier = modifier,
				)
			}
		}

		is SplitNode -> {
			SplitContainer(
				node = node,
				appState = appState,
				onNodeChange = onNodeChange,
				onCommand = onCommand,
				modifier = modifier,
				onSplitterDragChange = onSplitterDragChange,
			)
		}
	}
}

/**
 * Lays out a split's two children with a divider between them, weighted by the node's ratio.  Each
 * child recurses through [AreaTree], threading its own rewrite back into the parent via [onNodeChange]
 * so an edit deep in the tree rebuilds only the path to the root.  A divider drag rewrites this node's
 * whole subtree through a [SplitterDragSession].
 *
 * @param SplitNode node The split to lay out.
 * @param AppState appState The shell state handed to the child leaves.
 * @param Function onNodeChange Receives the rewritten split.
 * @param Function onCommand Sink for structural edits.
 * @param Modifier modifier The layout modifier.
 * @param Function onSplitterDragChange Receives this split's and its children's drag start and end.
 */
@Composable
private fun SplitContainer(
	node: SplitNode,
	appState: AppState,
	onNodeChange: (AreaNode) -> Unit,
	onCommand: (AreaCommand) -> Unit,
	modifier: Modifier,
	onSplitterDragChange: (Boolean) -> Unit,
) {
	val ratio = node.ratio.coerceIn(MIN_RATIO, 1f - MIN_RATIO)
	var dragSession by remember { mutableStateOf<SplitterDragSession?>(null) }

	// Release the persistence hold if this container leaves composition mid-drag (a workspace switch or
	// area close while the bar is held): whether draggable's onDragStopped fires on detach is not
	// guaranteed, and a stranded drag-active flag would suppress structural layout saves.
	val currentOnSplitterDragChange by rememberUpdatedState(onSplitterDragChange)

	DisposableEffect(Unit) {
		onDispose {
			if (dragSession != null) {
				currentOnSplitterDragChange(false)
			}
		}
	}

	// Park this drag's cancel where the shell's Escape precedence can reach it.  Cleared by identity
	// rather than blindly because nested splits mean sibling containers run this same effect.
	val splitterDragCancel = LocalSplitterDragCancel.current
	val activeDragSession = dragSession

	DisposableEffect(activeDragSession, splitterDragCancel) {
		val cancelDrag: (() -> Unit)? =
			if (activeDragSession == null) {
				null
			} else {
				{
					onNodeChange(activeDragSession.cancel())
					currentOnSplitterDragChange(false)
				}
			}

		if (cancelDrag != null) {
			splitterDragCancel.cancel = cancelDrag
		}

		onDispose {
			if (cancelDrag != null && splitterDragCancel.cancel === cancelDrag) {
				splitterDragCancel.cancel = null
			}
		}
	}

	val first: @Composable () -> Unit = {
		AreaTree(
			node = node.first,
			appState = appState,
			onNodeChange = { rewritten -> onNodeChange(node.copy(first = rewritten)) },
			onCommand = onCommand,
			modifier = Modifier.fillMaxSize(),
			onSplitterDragChange = onSplitterDragChange,
		)
	}
	val second: @Composable () -> Unit = {
		AreaTree(
			node = node.second,
			appState = appState,
			onNodeChange = { rewritten -> onNodeChange(node.copy(second = rewritten)) },
			onCommand = onCommand,
			modifier = Modifier.fillMaxSize(),
			onSplitterDragChange = onSplitterDragChange,
		)
	}

	// BoxWithConstraints measures the parent so the splitter converts a pixel drag into a ratio against
	// the actual on-axis length, recomputed live as the window resizes.
	BoxWithConstraints(modifier = modifier.fillMaxSize()) {
		val density = LocalDensity.current
		val axisPx =
			with(density) {
				when (node.orientation) {
					SplitOrientation.Horizontal -> {
						maxWidth.toPx()
					}

					SplitOrientation.Vertical -> {
						maxHeight.toPx()
					}
				}
			}
		val minPx = with(density) { MIN_AREA_DP.toPx() }
		val splitterPx = with(density) { SPLITTER_THICKNESS.toPx() }
		val onDragStart: () -> Unit = {
			dragSession = SplitterDragSession(node, axisPx, minPx, splitterPx)
			onSplitterDragChange(true)
		}
		val onDrag: (Float) -> Unit = { deltaPx ->
			val activeSession = dragSession

			// Escape already abandoned this drag and restored the starting ratio; swallow every further
			// delta from the still-held pointer rather than rebasing, which would resume the drag.  The
			// check precedes the ownsNode test so a structural edit landing after the cancel cannot
			// resurrect it either.
			if (activeSession == null || !activeSession.isCancelled) {
				val session =
					if (activeSession != null && activeSession.ownsNode(node)) {
						activeSession
					} else {
						// A structural edit rewrote the tree mid-drag, or the start callback was missed:
						// rebase a fresh session on the live node so the drag continues from the tree as it
						// now stands.
						SplitterDragSession(node, axisPx, minPx, splitterPx).also { rebased -> dragSession = rebased }
					}

				onNodeChange(session.accumulate(deltaPx))
			}
		}
		val onDragEnd: () -> Unit = {
			dragSession = null
			onSplitterDragChange(false)
		}

		when (node.orientation) {
			SplitOrientation.Horizontal -> {
				Row(modifier = Modifier.fillMaxSize()) {
					Box(modifier = Modifier.weight(ratio).fillMaxHeight()) { first() }
					Splitter(
						orientation = SplitOrientation.Horizontal,
						onDragByPx = onDrag,
						onDragStarted = onDragStart,
						onDragStopped = onDragEnd,
					)
					Box(modifier = Modifier.weight(1f - ratio).fillMaxHeight()) { second() }
				}
			}

			SplitOrientation.Vertical -> {
				Column(modifier = Modifier.fillMaxSize()) {
					Box(modifier = Modifier.weight(ratio).fillMaxWidth()) { first() }
					Splitter(
						orientation = SplitOrientation.Vertical,
						onDragByPx = onDrag,
						onDragStarted = onDragStart,
						onDragStopped = onDragEnd,
					)
					Box(modifier = Modifier.weight(1f - ratio).fillMaxWidth()) { second() }
				}
			}
		}
	}
}