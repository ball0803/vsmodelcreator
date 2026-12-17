package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.AreaNode
import at.vintagestory.modelcreator.ui.workspace.DockEdge
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import at.vintagestory.modelcreator.ui.workspace.areDirectSiblings

/** The drag distance a corner must travel inside its own area before a split is armed and its axis locked. */
internal val SPLIT_ARM_DISTANCE = 24.dp

/** Which corner of a leaf area a drag was started from. */
enum class AreaCorner {
	TopLeft,
	TopRight,
	BottomLeft,
	BottomRight,
}

/**
 * The live state of an in-flight corner drag.  All coordinates are content-local pixels relative to
 * the shell content Box, the one shared space the leaf rects and the overlay use.  Null on the
 * controller means no drag is active.
 *
 * A drag resolves to one outcome at any moment: a valid join (over a different aligned-sibling leaf), a
 * valid dock (over a different non-aligned leaf, relocating the source to a workspace edge), a valid
 * split (back inside the source area, dragged past the arm distance with its axis locked), or none.
 *
 * @property String sourceId The leaf the drag started from.
 * @property AreaCorner startCorner The corner grabbed.
 * @property Offset startPointer Where the drag began, content-local.
 * @property Offset pointer The current pointer position, content-local.
 * @property String? targetId The leaf currently under the pointer, or null if over none.
 * @property Boolean validJoin True when releasing now would perform a valid aligned-sibling join.
 * @property Boolean validDock True when releasing now would dock the source to a workspace edge.
 * @property DockEdge? dockEdge The workspace edge the source would dock to, or null.
 * @property Float dockRatio The docked strip's fraction of the perpendicular axis.
 * @property SplitOrientation? splitOrientation The locked split axis once armed, else null.
 * @property Float splitRatio The divider fraction when splitting, following the cursor.
 * @property Boolean validSplit True when releasing now would split the source area.
 */
data class AreaDragState(
	val sourceId: String,
	val startCorner: AreaCorner,
	val startPointer: Offset,
	val pointer: Offset,
	val targetId: String?,
	val validJoin: Boolean,
	val validDock: Boolean,
	val dockEdge: DockEdge?,
	val dockRatio: Float,
	val splitOrientation: SplitOrientation?,
	val splitRatio: Float,
	val validSplit: Boolean,
)

/**
 * Shared, cross-area state for the corner-drag area gesture, held once per shell and exposed through
 * [LocalAreaDragController].  It owns the leaf rectangles, the current tree root needed to test
 * sibling-ness, and the in-flight [dragState] the overlay renders.
 *
 * The gesture itself lives in the corner hotspot, which calls [beginDrag], [updateDrag], and
 * [endDrag]; the shell applies the returned command.  [cancelDrag] backs the Escape key.
 */
@Stable
class AreaDragController {
	// Content-local rect per leaf id; written by each AreaLeaf's layout callback, read by the overlay.
	private val bounds = mutableStateMapOf<String, Rect>()

	// The leaf coordinates retained so bounds can be recomputed when the content Box attaches after
	// the leaves laid out, or after a window resize.
	private val leafCoordinates = mutableMapOf<String, LayoutCoordinates>()

	/** The shell content Box's coordinates, the shared space every leaf rect and the overlay use. */
	var contentCoords: LayoutCoordinates? = null

	/** The current active workspace root, pushed by the shell for sibling testing on release. */
	var currentRoot: AreaNode? = null

	/** The arm distance in pixels; below it a split is not yet armed. */
	var splitThresholdPx: Float = 0f

	/** The in-flight corner drag state, or null while none is active. */
	var dragState by mutableStateOf<AreaDragState?>(null)
		private set

	/** Whether a corner drag is currently in flight, used to gate Escape-to-cancel. */
	val isDragging: Boolean
		get() = dragState != null

	/**
	 * Records (or replaces) a leaf's content-local rectangle, called from the leaf's layout callback.
	 *
	 * @param String areaId The leaf id.
	 * @param Rect rect The leaf's bounds in content-local space.
	 */
	fun putBounds(areaId: String, rect: Rect) {
		bounds[areaId] = rect
	}

	/**
	 * Stores a leaf's layout coordinates and derives its content-local bounds when the shared content
	 * Box is attached, so the corner gesture works even when the content Box reports its coordinates
	 * after its children have laid out.
	 *
	 * @param String areaId The leaf id.
	 * @param LayoutCoordinates coordinates The leaf's layout coordinates.
	 */
	fun putLeafCoordinates(areaId: String, coordinates: LayoutCoordinates) {
		leafCoordinates[areaId] = coordinates
		refreshLeafBounds(areaId)
	}

	/**
	 * Recomputes every retained leaf's content-local bounds against the current content Box.  Called by
	 * the shell when the content Box's coordinates or size settle.
	 */
	fun refreshBounds() {
		for (areaId in leafCoordinates.keys.toList()) {
			refreshLeafBounds(areaId)
		}
	}

	/**
	 * Drops a leaf's rectangle and retained coordinates when the leaf leaves composition.
	 *
	 * @param String areaId The leaf id to forget.
	 */
	fun removeBounds(areaId: String) {
		bounds.remove(areaId)
		leafCoordinates.remove(areaId)
	}

	/**
	 * Returns a leaf's content-local rectangle, or null when it has not been measured.  A snapshot read,
	 * so the overlay recomposes when the rect changes.
	 *
	 * @param String areaId The leaf id.
	 * @return Rect? The leaf's bounds, or null.
	 */
	fun boundsOf(areaId: String): Rect? = bounds[areaId]

	/**
	 * Begins a corner drag from [sourceId]'s [corner] at the content-local [pointer].
	 *
	 * @param String sourceId The leaf the drag starts from.
	 * @param AreaCorner corner The grabbed corner.
	 * @param Offset pointer The starting pointer position, content-local.
	 */
	fun beginDrag(sourceId: String, corner: AreaCorner, pointer: Offset) {
		// startPointer == pointer and no locked axis yet, so a split cannot arm until the pointer travels.
		dragState = resolve(sourceId, corner, pointer, pointer, lockedOrientation = null)
	}

	/**
	 * Updates the in-flight drag to a new pointer position, recomputing the hovered target, join
	 * validity, and split preview.  Carries the locked split axis forward so it does not flip mid-drag.
	 * A no-op if no drag is active.
	 *
	 * @param Offset pointer The current pointer position, content-local.
	 */
	fun updateDrag(pointer: Offset) {
		val active = dragState ?: return
		dragState = resolve(active.sourceId, active.startCorner, active.startPointer, pointer, active.splitOrientation)
	}

	/**
	 * Ends the drag, always clearing the state, and returns the join, dock, or split the drag resolved
	 * to.
	 *
	 * @return AreaCommand? The structural edit to apply, or null.
	 */
	fun endDrag(): AreaCommand? {
		val active = dragState
		dragState = null

		if (active == null) {
			return null
		}

		val target = active.targetId

		if (active.validJoin && target != null) {
			return AreaCommand.JoinAreas(survivorId = active.sourceId, consumedId = target)
		}

		val edge = active.dockEdge

		if (active.validDock && edge != null) {
			return AreaCommand.DockArea(active.sourceId, edge, active.dockRatio)
		}

		val orientation = active.splitOrientation

		if (active.validSplit && orientation != null) {
			return AreaCommand.SplitArea(active.sourceId, orientation, active.splitRatio)
		}

		return null
	}

	/** Cancels any in-flight drag without applying a command, backing the Escape key. */
	fun cancelDrag() {
		dragState = null
	}

	/**
	 * Recomputes one leaf's bounds from its retained coordinates and the current content Box, when both
	 * are attached.
	 *
	 * @param String areaId The leaf id to refresh.
	 */
	private fun refreshLeafBounds(areaId: String) {
		val content = contentCoords
		val leaf = leafCoordinates[areaId]

		if (content != null && leaf != null && content.isAttached && leaf.isAttached) {
			bounds[areaId] = content.localBoundingBoxOf(leaf, clipBounds = false)
		}
	}

	/**
	 * Builds a drag state for a pointer position: hit-tests the leaf rectangles, then decides whether
	 * the drag is a valid join, dock, or split.
	 *
	 * @param String sourceId The drag's source leaf.
	 * @param AreaCorner corner The grabbed corner.
	 * @param Offset startPointer Where the drag began, content-local.
	 * @param Offset pointer The current pointer position, content-local.
	 * @param SplitOrientation? lockedOrientation The split axis already locked this drag, or null.
	 * @return AreaDragState The recomputed state.
	 */
	private fun resolve(
		sourceId: String,
		corner: AreaCorner,
		startPointer: Offset,
		pointer: Offset,
		lockedOrientation: SplitOrientation?,
	): AreaDragState {
		val targetId = bounds.entries.firstOrNull { entry -> entry.value.contains(pointer) }?.key
		val overSource = targetId == sourceId

		// Split: back inside the source area.  Lock the axis once the pointer has travelled the arm
		// distance from the dominant drag direction, then keep it; the divider follows the cursor.
		val splitOrientation = lockedOrientation ?: if (overSource) lockedSplitAxis(startPointer, pointer, splitThresholdPx) else null
		var validSplit = false
		var splitRatio = 0.5f
		val sourceRect = bounds[sourceId]

		if (overSource && sourceRect != null && splitOrientation != null) {
			splitRatio = splitRatioWithin(sourceRect, pointer, splitOrientation)
			validSplit = true
		}

		// Over a different leaf: an aligned direct sibling joins; any other leaf docks the source to a
		// workspace edge, taking the edge from the cursor's zone and keeping the source's own size.
		val root = currentRoot
		val onDifferentLeaf = !overSource && targetId != null && root != null
		val aligned = onDifferentLeaf && areDirectSiblings(root, sourceId, targetId)
		val validJoin = aligned
		var validDock = false
		var dockEdge: DockEdge? = null
		var dockRatio = DEFAULT_DOCK_FRACTION

		if (onDifferentLeaf && !aligned) {
			val targetRect = bounds[targetId]

			if (targetRect != null) {
				dockEdge = dockEdgeAt(targetRect, pointer)
				dockRatio = dockStripFraction(sourceRect, contentCoords?.size, dockEdge)
				validDock = true
			}
		}

		return AreaDragState(
			sourceId = sourceId,
			startCorner = corner,
			startPointer = startPointer,
			pointer = pointer,
			targetId = targetId,
			validJoin = validJoin,
			validDock = validDock,
			dockEdge = dockEdge,
			dockRatio = dockRatio,
			splitOrientation = splitOrientation,
			splitRatio = splitRatio,
			validSplit = validSplit,
		)
	}
}

/**
 * The active [AreaDragController] for the shell, or null where no shell provides one (an isolated
 * preview).  A static local so the recursive area tree need not thread the controller through its
 * parameter list.
 */
val LocalAreaDragController = staticCompositionLocalOf<AreaDragController?> { null }