package at.vintagestory.modelcreator.ui.workspace.area

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import at.vintagestory.modelcreator.ui.workspace.DockEdge
import at.vintagestory.modelcreator.ui.workspace.MIN_RATIO
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import kotlin.math.abs

/** The docked strip's fraction of the axis when the source's own size cannot be measured. */
internal const val DEFAULT_DOCK_FRACTION = 0.4f

/**
 * The workspace edge a dock targets, from where [pointer] sits within the target [rect]: the rect is
 * cut into four triangles by its diagonals, and the pointer's triangle names the nearest edge.
 *
 * @param Rect rect The target leaf's rectangle, content-local.
 * @param Offset pointer The pointer position, content-local.
 * @return DockEdge The nearest edge of the target.
 */
internal fun dockEdgeAt(rect: Rect, pointer: Offset): DockEdge {
	val fractionX = if (rect.width > 0f) (pointer.x - rect.left) / rect.width else 0.5f
	val fractionY = if (rect.height > 0f) (pointer.y - rect.top) / rect.height else 0.5f
	val offsetX = fractionX - 0.5f
	val offsetY = fractionY - 0.5f

	return if (abs(offsetX) >= abs(offsetY)) {
		if (offsetX < 0f) DockEdge.Left else DockEdge.Right
	} else {
		if (offsetY < 0f) DockEdge.Top else DockEdge.Bottom
	}
}

/**
 * The divider fraction (original side) for a split at [pointer] within [rect] along [orientation],
 * clamped so neither side falls below [MIN_RATIO].
 *
 * @param Rect rect The source area rectangle, content-local.
 * @param Offset pointer The pointer position, content-local.
 * @param SplitOrientation orientation The split axis.
 * @return Float The clamped divider fraction.
 */
internal fun splitRatioWithin(rect: Rect, pointer: Offset, orientation: SplitOrientation): Float {
	val fraction =
		when (orientation) {
			SplitOrientation.Horizontal -> {
				if (rect.width > 0f) (pointer.x - rect.left) / rect.width else 0.5f
			}

			SplitOrientation.Vertical -> {
				if (rect.height > 0f) (pointer.y - rect.top) / rect.height else 0.5f
			}
		}

	return fraction.coerceIn(MIN_RATIO, 1f - MIN_RATIO)
}

/**
 * The split axis a corner drag arms once the pointer travels at least [thresholdPx] from
 * [startPointer], chosen from the dominant drag direction, or null while still below the threshold.
 *
 * @param Offset startPointer Where the drag began, content-local.
 * @param Offset pointer The current pointer position, content-local.
 * @param Float thresholdPx The arm distance in pixels.
 * @return SplitOrientation? The armed split axis, or null while unarmed.
 */
internal fun lockedSplitAxis(startPointer: Offset, pointer: Offset, thresholdPx: Float): SplitOrientation? {
	val delta = pointer - startPointer

	if (delta.getDistance() < thresholdPx) {
		return null
	}

	return if (abs(delta.x) >= abs(delta.y)) {
		SplitOrientation.Horizontal
	} else {
		SplitOrientation.Vertical
	}
}

/**
 * The docked strip's fraction of the perpendicular axis, taken from the source leaf's current size so
 * the docked area keeps roughly its dimensions.  Falls back to [DEFAULT_DOCK_FRACTION] when the
 * source rect or content size is unmeasured or degenerate.
 *
 * @param Rect? sourceRect The source leaf's rectangle, content-local, or null when unmeasured.
 * @param IntSize? contentSize The measured content area size, or null.
 * @param DockEdge edge The edge the source docks against, selecting which axis the strip spans.
 * @return Float The clamped strip fraction.
 */
internal fun dockStripFraction(sourceRect: Rect?, contentSize: IntSize?, edge: DockEdge): Float {
	if (sourceRect == null || contentSize == null) {
		return DEFAULT_DOCK_FRACTION
	}

	val fraction =
		when (edge) {
			DockEdge.Top, DockEdge.Bottom -> {
				if (contentSize.height > 0) sourceRect.height / contentSize.height.toFloat() else DEFAULT_DOCK_FRACTION
			}

			DockEdge.Left, DockEdge.Right -> {
				if (contentSize.width > 0) sourceRect.width / contentSize.width.toFloat() else DEFAULT_DOCK_FRACTION
			}
		}

	return fraction.coerceIn(MIN_RATIO, 1f - MIN_RATIO)
}