package at.vintagestory.modelcreator.render

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** One world axis of the orientation indicator and axis-snap views. */
enum class CameraAxis(val key: String) {
	/** The world X axis. */
	X("x"),

	/** The world Y axis, which is up in the model convention. */
	Y("y"),

	/** The world Z axis, which points toward the viewer. */
	Z("z"),
}

/**
 * One projected handle of the 3D orientation indicator.
 *
 * The offsets are relative to the indicator center in pixels.  The axis is projected through the camera's
 * view rotation so the handles rotate in 3D as the camera orbits; positive and negative ends are separate
 * handles, with [depth] used to sort far handles behind near ones (larger depth is nearer the viewer).
 *
 * @property CameraAxis axis The world axis this handle represents.
 * @property Boolean positive Whether this is the positive or negative axis end.
 * @property Double offsetX The horizontal pixel offset from the indicator center.
 * @property Double offsetY The vertical pixel offset from the indicator center, positive downward.
 * @property Double depth The view-space Z component of the world axis direction; larger is nearer.
 * @property String label The display letter for the handle.
 */
data class OrientationGizmoHandle(
	val axis: CameraAxis,
	val positive: Boolean,
	val offsetX: Double,
	val offsetY: Double,
	val depth: Double,
	val label: String,
)

/**
 * Projects the six world-axis handles of the orientation indicator through the camera view rotation.
 *
 * @param Double radius The indicator radius in pixels.
 * @return List<OrientationGizmoHandle> The six handles, in X positive/negative, Y positive/negative, Z positive/negative order.
 */
fun Camera.orientationGizmoHandles(radius: Double): List<OrientationGizmoHandle> {
	val viewMatrix = viewMatrix()
	val handles = mutableListOf<OrientationGizmoHandle>()

	for (axis in CameraAxis.entries) {
		for (positive in listOf(true, false)) {
			val worldAxis = axisWorldDirection(axis) * (if (positive) 1.0 else -1.0)
			val viewDirection = viewMatrix.transformDirection(worldAxis)
			handles.add(
				OrientationGizmoHandle(
					axis = axis,
					positive = positive,
					offsetX = viewDirection.x * radius,
					offsetY = -viewDirection.y * radius,
					depth = viewDirection.z,
					label = if (positive) axis.name else "-${axis.name}",
				),
			)
		}
	}

	return handles
}

/**
 * Reports whether a point relative to the indicator center lies inside the indicator region.
 *
 * @param Double offsetX The horizontal offset from the center.
 * @param Double offsetY The vertical offset from the center.
 * @param Double radius The indicator radius in pixels.
 * @param Double hitSlop Extra pixels around the radius accepted for initiating a drag.
 * @return Boolean True when the point is inside the indicator region.
 */
fun orientationGizmoContains(
	offsetX: Double,
	offsetY: Double,
	radius: Double,
	hitSlop: Double = 0.0,
): Boolean = hypot(offsetX, offsetY) <= radius + hitSlop

/**
 * Hit-tests the projected orientation handles, preferring the nearest-to-viewer handle among overlaps.
 *
 * @param List<OrientationGizmoHandle> handles The projected handles.
 * @param Double offsetX The pointer horizontal offset from the indicator center.
 * @param Double offsetY The pointer vertical offset from the indicator center.
 * @param Double hitRadius The handle hit radius in pixels.
 * @return OrientationGizmoHandle? The hit handle, or null when none is within the radius.
 */
fun orientationGizmoHit(
	handles: List<OrientationGizmoHandle>,
	offsetX: Double,
	offsetY: Double,
	hitRadius: Double,
): OrientationGizmoHandle? {
	var bestHandle: OrientationGizmoHandle? = null

	for (handle in handles) {
		val distance = hypot(handle.offsetX - offsetX, handle.offsetY - offsetY)

		if (distance > hitRadius) {
			continue
		}

		val best = bestHandle

		if (best == null || handle.depth > best.depth || (handle.depth == best.depth && distance < hypot(best.offsetX - offsetX, best.offsetY - offsetY))) {
			bestHandle = handle
		}
	}

	return bestHandle
}

/**
 * Returns the order handles should be drawn in so far handles sit behind near handles.
 *
 * @param List<OrientationGizmoHandle> handles The projected handles.
 * @return List<OrientationGizmoHandle> The handles sorted from farthest to nearest.
 */
fun orientationGizmoDrawOrder(handles: List<OrientationGizmoHandle>): List<OrientationGizmoHandle> = handles.sortedBy { handle -> handle.depth }

/**
 * Snaps the camera orientation to an axis-aligned view along the chosen world axis end.
 *
 * Clicking the positive X handle places the camera on the positive X side looking toward the origin along
 * negative X; negative handles use the opposite side.  Position and lens fields are untouched.
 *
 * @param CameraAxis axis The world axis to align the view along.
 * @param Boolean positive Whether to view from the positive or negative end of the axis.
 */
fun Camera.snapToAxisView(axis: CameraAxis, positive: Boolean) {
	rz = 0.0

	when (axis) {
		CameraAxis.X -> {
			rx = 0.0
			ry = if (positive) -90.0 else 90.0
		}

		CameraAxis.Y -> {
			ry = 0.0
			rx = if (positive) 90.0 else -90.0
		}

		CameraAxis.Z -> {
			rx = 0.0
			ry = if (positive) 0.0 else 180.0
		}
	}
}

/**
 * The multiplicative distance and pan adjustment for a zoom-region rectangle.
 *
 * @property Double magnification The box-to-viewport fit ratio (above one magnifies the boxed region).
 * @property Double distanceFactor The camera distance multiplier; below one zooms in.
 * @property Double panDeltaX The screen-space content shift X in pixels that centers the box.
 * @property Double panDeltaY The screen-space content shift Y in pixels that centers the box, positive downward.
 */
data class ZoomRegionAdjustment(
	val magnification: Double,
	val distanceFactor: Double,
	val panDeltaX: Double,
	val panDeltaY: Double,
)

/**
 * Computes the pure zoom-region factor and center-pan adjustment for a drag rectangle.
 *
 * The magnification is the smaller of the horizontal and vertical viewport-to-box ratios so the whole box
 * fits the viewport.  The normal drag zooms in by its reciprocal distance factor; the inverse drag (MMB)
 * multiplies distance by the magnification to zoom out.  The pan delta shifts the box center to the
 * viewport center using the same screen-following sign convention as pan dragging.
 *
 * @param Double viewportWidth The viewport width in pixels.
 * @param Double viewportHeight The viewport height in pixels.
 * @param Double startX The drag-start X coordinate.
 * @param Double startY The drag-start Y coordinate.
 * @param Double endX The drag-end X coordinate.
 * @param Double endY The drag-end Y coordinate.
 * @param Boolean inverse True for the MMB inverse (zoom out) drag.
 * @return ZoomRegionAdjustment? The adjustment, or null when the viewport or rectangle has no area.
 */
fun zoomRegionAdjustment(
	viewportWidth: Double,
	viewportHeight: Double,
	startX: Double,
	startY: Double,
	endX: Double,
	endY: Double,
	inverse: Boolean = false,
): ZoomRegionAdjustment? {
	if (viewportWidth <= 0.0 || viewportHeight <= 0.0) {
		return null
	}

	val minimumX = min(startX, endX)
	val maximumX = max(startX, endX)
	val minimumY = min(startY, endY)
	val maximumY = max(startY, endY)
	val boxWidth = maximumX - minimumX
	val boxHeight = maximumY - minimumY

	if (boxWidth <= 1e-6 || boxHeight <= 1e-6) {
		return null
	}

	val magnification = min(viewportWidth / boxWidth, viewportHeight / boxHeight).coerceAtLeast(1e-6)
	val distanceFactor = if (inverse) magnification else 1.0 / magnification
	val centerX = (minimumX + maximumX) * 0.5
	val centerY = (minimumY + maximumY) * 0.5
	val panDeltaX = -(centerX - viewportWidth * 0.5)
	val panDeltaY = -(centerY - viewportHeight * 0.5)

	return ZoomRegionAdjustment(
		magnification = magnification,
		distanceFactor = distanceFactor,
		panDeltaX = panDeltaX,
		panDeltaY = panDeltaY,
	)
}

/**
 * Applies a zoom-region drag rectangle to the camera by centering its box and scaling the distance.
 *
 * @param Double viewportWidth The viewport width in pixels.
 * @param Double viewportHeight The viewport height in pixels.
 * @param Double startX The drag-start X coordinate.
 * @param Double startY The drag-start Y coordinate.
 * @param Double endX The drag-end X coordinate.
 * @param Double endY The drag-end Y coordinate.
 * @param Boolean inverse True for the MMB inverse (zoom out) drag.
 * @return Boolean True when the rectangle had area and the camera changed.
 */
fun Camera.applyZoomRegion(
	viewportWidth: Double,
	viewportHeight: Double,
	startX: Double,
	startY: Double,
	endX: Double,
	endY: Double,
	inverse: Boolean = false,
): Boolean {
	val adjustment = zoomRegionAdjustment(viewportWidth, viewportHeight, startX, startY, endX, endY, inverse) ?: return false

	panByDrag(adjustment.panDeltaX, adjustment.panDeltaY)
	zoomByDistanceFactor(adjustment.distanceFactor)

	return true
}

/**
 * Returns the unit world direction of one camera axis.
 *
 * @param CameraAxis axis The axis to resolve.
 * @return Vec3 The unit axis direction.
 */
private fun axisWorldDirection(axis: CameraAxis): Vec3 =
	when (axis) {
		CameraAxis.X -> {
			Vec3(1.0, 0.0, 0.0)
		}

		CameraAxis.Y -> {
			Vec3(0.0, 1.0, 0.0)
		}

		CameraAxis.Z -> {
			Vec3(0.0, 0.0, 1.0)
		}
	}