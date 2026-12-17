package at.vintagestory.modelcreator.ui.viewport

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round

/** The world axis a gizmo handle or modal constraint acts on. */
enum class GizmoAxis(val key: String) {
	/** The X axis, drawn red. */
	X("x"),

	/** The Y axis, drawn green. */
	Y("y"),

	/** The Z axis, drawn blue. */
	Z("z"),
}

/**
 * A position in viewport pixels with a top-left origin.
 *
 * @property Double x The pixel X coordinate.
 * @property Double y The pixel Y coordinate from the top.
 */
data class ScreenPosition(val x: Double, val y: Double)

/**
 * One grabbable gizmo handle.
 */
sealed interface GizmoHandle {
	/**
	 * One axis arrow, ring, or scale handle.
	 *
	 * @property GizmoAxis axis The constrained world axis.
	 */
	data class Axis(val axis: GizmoAxis) : GizmoHandle

	/** The center square or cube: free camera-plane move, uniform scale, or free rotation. */
	data object Center : GizmoHandle
}

/**
 * The screen-space projection of one world axis on the gizmo.
 *
 * @property GizmoAxis axis The world axis.
 * @property ScreenPosition tip The drawn handle tip at the fixed screen handle length.
 * @property ScreenPosition dragVector The screen pixels per one world unit along the axis, used for drag projection.
 * @property ScreenPosition guideDirection The unit screen direction used for the dashed constraint guide line.
 */
data class GizmoAxisScreen(
	val axis: GizmoAxis,
	val tip: ScreenPosition,
	val dragVector: ScreenPosition,
	val guideDirection: ScreenPosition,
)

/**
 * The projected handles of the transform gizmo for one selected element.
 *
 * @property ScreenPosition pivot The projected element rotation origin.
 * @property Map<GizmoAxis, GizmoAxisScreen> axes The three projected world axes.
 * @property Map<GizmoAxis, List<ScreenPosition>> rings The projected world-axis rotation rings.
 */
data class GizmoLayout(
	val pivot: ScreenPosition,
	val axes: Map<GizmoAxis, GizmoAxisScreen>,
	val rings: Map<GizmoAxis, List<ScreenPosition>>,
)

/** The screen length of the move and scale axis handles in pixels. */
const val GIZMO_AXIS_HANDLE_LENGTH_PX: Double = 78.0

/** The screen radius of the rotate rings in pixels. */
const val GIZMO_RING_RADIUS_PX: Double = 64.0

/** The hit radius around gizmo handles in pixels. */
const val GIZMO_HIT_RADIUS_PX: Double = 10.0

/** The half-size of the center square or cube handle in pixels. */
const val GIZMO_CENTER_HANDLE_HALF_SIZE_PX: Double = 5.0

/** The hit radius around the center handle in pixels. */
const val GIZMO_CENTER_HIT_RADIUS_PX: Double = 10.0

/** The number of line segments sampled around one rotate ring. */
const val GIZMO_RING_SEGMENTS: Int = 48

/** The fine-adjustment multiplier applied while Shift is held. */
const val FINE_TRANSFORM_FACTOR: Double = 0.1

/** The world-unit snap step for constrained moves and axis scale deltas. */
const val MOVE_SNAP_STEP: Double = 0.5

/** The degree snap step for rotations. */
const val ROTATION_SNAP_STEP_DEGREES: Double = 15.0

/** The world-unit snap step for scale size changes. */
const val SCALE_SNAP_STEP: Double = 0.5

/** The rotation degrees per screen pixel for free modal rotation. */
const val FREE_ROTATION_DEGREES_PER_PIXEL: Double = 0.5

/** The fallback pointer travel before scale starts when the initial pointer is too close to the pivot. */
const val UNIFORM_SCALE_FALLBACK_TRAVEL_PX: Double = 100.0

/**
 * Computes the Euclidean distance between two screen positions.
 *
 * @param ScreenPosition first The first position.
 * @param ScreenPosition second The second position.
 * @return Double The pixel distance.
 */
fun screenDistance(first: ScreenPosition, second: ScreenPosition): Double = hypot(first.x - second.x, first.y - second.y)

/**
 * Computes the shortest distance from a point to a line segment in screen space.
 *
 * @param ScreenPosition point The point to measure.
 * @param ScreenPosition start The segment start.
 * @param ScreenPosition end The segment end.
 * @return Double The pixel distance to the segment.
 */
fun distanceToSegment(point: ScreenPosition, start: ScreenPosition, end: ScreenPosition): Double {
	val segmentX = end.x - start.x
	val segmentY = end.y - start.y
	val lengthSquared = segmentX * segmentX + segmentY * segmentY

	if (lengthSquared <= 1e-9) {
		return screenDistance(point, start)
	}

	val projection = ((point.x - start.x) * segmentX + (point.y - start.y) * segmentY) / lengthSquared
	val clamped = projection.coerceIn(0.0, 1.0)
	val closest = ScreenPosition(start.x + segmentX * clamped, start.y + segmentY * clamped)

	return screenDistance(point, closest)
}

/**
 * Computes the shortest distance from a point to a polyline in screen space.
 *
 * @param ScreenPosition point The point to measure.
 * @param List<ScreenPosition> points The polyline vertices in order.
 * @return Double The smallest distance to any segment, or positive infinity when the polyline is empty.
 */
fun distanceToPolyline(point: ScreenPosition, points: List<ScreenPosition>): Double {
	if (points.isEmpty()) {
		return Double.POSITIVE_INFINITY
	}

	if (points.size == 1) {
		return screenDistance(point, points.first())
	}

	var bestDistance = Double.POSITIVE_INFINITY

	for (pointIndex in 0 until points.lastIndex) {
		val segmentDistance = distanceToSegment(point, points[pointIndex], points[pointIndex + 1])

		if (segmentDistance < bestDistance) {
			bestDistance = segmentDistance
		}
	}

	return bestDistance
}

/**
 * Hit-tests the pointer against the projected gizmo handles for the active tool.
 *
 * The center handle wins while the pointer is inside its small box and the tool uses one.  Otherwise the
 * nearest axis segment (move and scale) or ring polyline (rotate) within the hit radius is returned.
 *
 * @param GizmoLayout layout The projected gizmo layout.
 * @param ViewportTool tool The active tool deciding which handles exist.
 * @param ScreenPosition pointer The pointer position in viewport pixels.
 * @param Double hitRadiusPx The maximum handle hit distance in pixels.
 * @return GizmoHandle? The hit handle, or null when no handle is under the pointer.
 */
fun hitTestGizmo(
	layout: GizmoLayout,
	tool: ViewportTool,
	pointer: ScreenPosition,
	hitRadiusPx: Double = GIZMO_HIT_RADIUS_PX,
): GizmoHandle? {
	if (tool == ViewportTool.Select || tool == ViewportTool.Hand) {
		return null
	}

	if (tool != ViewportTool.Rotate && screenDistance(pointer, layout.pivot) <= GIZMO_CENTER_HIT_RADIUS_PX) {
		return GizmoHandle.Center
	}

	var bestHandle: GizmoHandle? = null
	var bestDistance = hitRadiusPx

	for (axis in GizmoAxis.entries) {
		val distance =
			if (tool == ViewportTool.Rotate) {
				distanceToPolyline(pointer, layout.rings[axis].orEmpty())
			} else {
				val axisScreen = layout.axes[axis] ?: continue

				distanceToSegment(pointer, layout.pivot, axisScreen.tip)
			}

		if (distance <= bestDistance) {
			bestDistance = distance
			bestHandle = GizmoHandle.Axis(axis)
		}
	}

	return bestHandle
}

/**
 * Converts a pointer drag into world-axis units using the axis screen projection.
 *
 * The projection vector is the screen offset between the pivot and a point one world unit along the axis,
 * so the dot-product ratio yields how many world units the pointer moved along the projected axis.
 *
 * @param ScreenPosition startPointer The drag-start pointer position.
 * @param ScreenPosition currentPointer The current pointer position.
 * @param ScreenPosition axisProjection The projected screen vector for one world unit along the axis.
 * @return Double The dragged distance in world units along the axis.
 */
fun axisDragUnits(startPointer: ScreenPosition, currentPointer: ScreenPosition, axisProjection: ScreenPosition): Double {
	val denominator = axisProjection.x * axisProjection.x + axisProjection.y * axisProjection.y

	if (denominator <= 1e-6) {
		return 0.0
	}

	val dragX = currentPointer.x - startPointer.x
	val dragY = currentPointer.y - startPointer.y

	return (dragX * axisProjection.x + dragY * axisProjection.y) / denominator
}

/**
 * Computes the signed pointer rotation around the projected pivot between two screen positions.
 *
 * @param ScreenPosition pivot The projected pivot.
 * @param ScreenPosition startPointer The drag-start pointer position.
 * @param ScreenPosition currentPointer The current pointer position.
 * @return Double The signed screen angle delta in degrees in the -180 to 180 range.
 */
fun screenAngleDeltaDegrees(pivot: ScreenPosition, startPointer: ScreenPosition, currentPointer: ScreenPosition): Double {
	val startAngle = atan2(startPointer.y - pivot.y, startPointer.x - pivot.x)
	val currentAngle = atan2(currentPointer.y - pivot.y, currentPointer.x - pivot.x)
	val radians = currentAngle - startAngle
	val degrees = radians * 180.0 / Math.PI

	return normalizeAngleDegrees(degrees)
}

/**
 * Normalizes an angle into the -180 to 180 degree range.
 *
 * @param Double degrees The angle in degrees.
 * @return Double The normalized angle.
 */
fun normalizeAngleDegrees(degrees: Double): Double {
	var wrapped = degrees % 360.0

	if (wrapped > 180.0) {
		wrapped -= 360.0
	}

	if (wrapped <= -180.0) {
		wrapped += 360.0
	}

	return wrapped
}

/**
 * Computes the uniform scale factor from the pointer's radial distance ratio around the projected pivot.
 *
 * When the gesture starts too close to the pivot for a stable ratio, horizontal pointer travel is used
 * instead.
 *
 * @param ScreenPosition pivot The projected pivot.
 * @param ScreenPosition startPointer The drag-start pointer position.
 * @param ScreenPosition currentPointer The current pointer position.
 * @return Double The raw uniform scale factor.
 */
fun uniformScaleFactor(pivot: ScreenPosition, startPointer: ScreenPosition, currentPointer: ScreenPosition): Double {
	val startDistance = screenDistance(pivot, startPointer)

	if (startDistance < 4.0) {
		return max(0.01, 1.0 + (currentPointer.x - startPointer.x) / UNIFORM_SCALE_FALLBACK_TRAVEL_PX)
	}

	val currentDistance = screenDistance(pivot, currentPointer)
	val ratio = currentDistance / startDistance

	return max(0.01, ratio)
}

/**
 * Applies the Shift fine modifier and Ctrl snapping to a move distance in world units.
 *
 * @param Double rawWorldUnits The unsnapped move distance.
 * @param Boolean fine True while Shift is held for one-tenth precision.
 * @param Boolean snap True while Ctrl is held to snap to half-unit steps.
 * @return Double The adjusted move distance.
 */
fun applyMoveModifiers(rawWorldUnits: Double, fine: Boolean, snap: Boolean): Double {
	val adjusted = if (fine) rawWorldUnits * FINE_TRANSFORM_FACTOR else rawWorldUnits

	if (!snap) {
		return adjusted
	}

	return round(adjusted / MOVE_SNAP_STEP) * MOVE_SNAP_STEP
}

/**
 * Applies the Shift fine modifier and Ctrl snapping to a rotation angle in degrees.
 *
 * @param Double rawDegrees The unsnapped rotation angle.
 * @param Boolean fine True while Shift is held for one-tenth precision.
 * @param Boolean snap True while Ctrl is held to snap to fifteen-degree steps.
 * @return Double The adjusted rotation angle.
 */
fun applyRotationModifiers(rawDegrees: Double, fine: Boolean, snap: Boolean): Double {
	val adjusted = if (fine) rawDegrees * FINE_TRANSFORM_FACTOR else rawDegrees

	if (!snap) {
		return adjusted
	}

	return round(adjusted / ROTATION_SNAP_STEP_DEGREES) * ROTATION_SNAP_STEP_DEGREES
}

/**
 * Applies the Shift fine modifier and Ctrl snapping to a scale factor.
 *
 * Snapping rounds the size change in world units against the reference extent to half-unit steps before
 * converting back to a factor.
 *
 * @param Double rawFactor The unsnapped scale factor.
 * @param Double referenceSize The starting extent the factor scales.
 * @param Boolean fine True while Shift is held for one-tenth precision.
 * @param Boolean snap True while Ctrl is held to snap size changes to half-unit steps.
 * @return Double The adjusted scale factor.
 */
fun applyScaleModifiers(rawFactor: Double, referenceSize: Double, fine: Boolean, snap: Boolean): Double {
	var adjusted = if (fine) 1.0 + (rawFactor - 1.0) * FINE_TRANSFORM_FACTOR else rawFactor

	if (!snap) {
		return adjusted
	}

	val safeReferenceSize = max(referenceSize, 0.01)
	val sizeDelta = (adjusted - 1.0) * safeReferenceSize
	val snappedDelta = round(sizeDelta / SCALE_SNAP_STEP) * SCALE_SNAP_STEP

	adjusted = 1.0 + snappedDelta / safeReferenceSize

	return adjusted
}

/**
 * Converts free modal pointer travel into rotation degrees around the view axes.
 *
 * @property Double yawDegrees The horizontal drag rotation around the world Y axis in degrees.
 * @property Double pitchDegrees The vertical drag rotation around the world X axis in degrees.
 */
data class ViewDragRotation(val yawDegrees: Double, val pitchDegrees: Double)

/**
 * Computes the free modal rotation angles from pointer travel in pixels.
 *
 * @param Double deltaX The horizontal pointer travel from the drag start.
 * @param Double deltaY The vertical pointer travel from the drag start.
 * @return ViewDragRotation The unbounded rotation angles.
 */
fun viewDragRotation(deltaX: Double, deltaY: Double): ViewDragRotation =
	ViewDragRotation(
		yawDegrees = deltaX * FREE_ROTATION_DEGREES_PER_PIXEL,
		pitchDegrees = deltaY * FREE_ROTATION_DEGREES_PER_PIXEL,
	)

/**
 * Reports whether an angle has moved outside the click threshold used to distinguish a click from a drag.
 *
 * @param ScreenPosition startPointer The press pointer position.
 * @param ScreenPosition currentPointer The current pointer position.
 * @param Double thresholdPx The movement threshold in pixels.
 * @return Boolean True when the pointer moved past the threshold.
 */
fun exceededClickThreshold(startPointer: ScreenPosition, currentPointer: ScreenPosition, thresholdPx: Double = 4.0): Boolean =
	abs(currentPointer.x - startPointer.x) > thresholdPx || abs(currentPointer.y - startPointer.y) > thresholdPx