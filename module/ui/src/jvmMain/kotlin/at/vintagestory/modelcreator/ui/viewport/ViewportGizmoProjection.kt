package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.edit.TransformAxis
import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.Mat4
import at.vintagestory.modelcreator.render.ModelMeshBuilder
import at.vintagestory.modelcreator.render.Vec3
import at.vintagestory.modelcreator.render.project
import at.vintagestory.modelcreator.render.worldFrameOf
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.shell.AppState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The minimum projected length used as an axis drag denominator when an axis points at the camera. */
private const val MINIMUM_AXIS_DRAG_PIXELS = 8.0

/** The minimum projected pixels per world unit accepted before falling back to a fixed scale. */
private const val MINIMUM_PIXELS_PER_WORLD_UNIT = 1.0

/** The angle in degrees used to probe the screen direction of a positive axis rotation. */
private const val ROTATION_SIGN_PROBE_DEGREES = 10.0

/**
 * The projected gizmo layout plus the world-space bases the drag math needs.
 *
 * @property GizmoLayout layout The screen-space handles and rings.
 * @property Mat4 parentTransform The element parent transform used to convert world deltas to parent space.
 * @property Vec3 cameraRightWorld The camera right direction in world space.
 * @property Vec3 cameraUpWorld The camera up direction in world space.
 * @property ScreenPosition cameraRightProjection The screen vector for one world unit along camera right.
 * @property ScreenPosition cameraUpProjection The screen vector for one world unit along camera up.
 * @property Map<GizmoAxis, Double> rotationSigns The sign converting screen angle deltas to positive world-axis rotations.
 */
data class ViewportGizmoProjection(
	val layout: GizmoLayout,
	val parentTransform: Mat4,
	val cameraRightWorld: Vec3,
	val cameraUpWorld: Vec3,
	val cameraRightProjection: ScreenPosition,
	val cameraUpProjection: ScreenPosition,
	val rotationSigns: Map<GizmoAxis, Double>,
)

/**
 * Builds the projected transform gizmo for one element pivot.
 *
 * The ring radius is chosen in world units from the camera scale at the pivot so the rings stay near a
 * constant screen radius while perspective handles still foreshorten their handles naturally.  Each
 * axis's rotation sign is probed by projecting a small positive rotation around that axis, so drags
 * rotate in the visible direction regardless of the camera's orbit angle.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param Vec3 pivotWorld The element rotation origin in world space.
 * @param Mat4 parentTransform The element's accumulated parent transform.
 * @return ViewportGizmoProjection? The projection, or null when the pivot is behind the camera or the viewport is invalid.
 */
fun buildViewportGizmoProjection(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	pivotWorld: Vec3,
	parentTransform: Mat4,
): ViewportGizmoProjection? {
	val pivotProjected = camera.project(pivotWorld, viewportWidth, viewportHeight) ?: return null
	val pivotScreen = ScreenPosition(pivotProjected.x, pivotProjected.y)
	val viewInverse = camera.viewMatrix().invert()
	val cameraRightWorld = viewInverse?.transformDirection(Vec3(1.0, 0.0, 0.0))?.normalizedOrNull() ?: Vec3(1.0, 0.0, 0.0)
	val cameraUpWorld = viewInverse?.transformDirection(Vec3(0.0, 1.0, 0.0))?.normalizedOrNull() ?: Vec3(0.0, 1.0, 0.0)
	val cameraRightProjection = projectDirection(camera, viewportWidth, viewportHeight, pivotWorld, pivotScreen, cameraRightWorld)
	val cameraUpProjection = projectDirection(camera, viewportWidth, viewportHeight, pivotWorld, pivotScreen, cameraUpWorld)
	val rightLength = lengthOf(cameraRightProjection)
	val upLength = lengthOf(cameraUpProjection)
	val pixelsPerWorldUnit =
		when {
			rightLength >= MINIMUM_PIXELS_PER_WORLD_UNIT -> {
				rightLength
			}

			upLength >= MINIMUM_PIXELS_PER_WORLD_UNIT -> {
				upLength
			}

			else -> {
				1.0
			}
		}
	val ringWorldRadius = GIZMO_RING_RADIUS_PX / pixelsPerWorldUnit
	val axes = LinkedHashMap<GizmoAxis, GizmoAxisScreen>()
	val rings = LinkedHashMap<GizmoAxis, List<ScreenPosition>>()
	val rotationSigns = LinkedHashMap<GizmoAxis, Double>()

	for (axis in GizmoAxis.entries) {
		val worldAxis = axisWorldVector(axis)
		val projection = camera.project(pivotWorld + worldAxis, viewportWidth, viewportHeight)
		val rawVector =
			if (projection != null) {
				ScreenPosition(projection.x - pivotScreen.x, projection.y - pivotScreen.y)
			} else {
				ScreenPosition(0.0, 0.0)
			}
		val rawLength = lengthOf(rawVector)
		val fallbackDirection = axisFallbackDirection(axis)
		val direction =
			if (rawLength > 1e-4) {
				ScreenPosition(rawVector.x / rawLength, rawVector.y / rawLength)
			} else {
				fallbackDirection
			}
		val dragVector =
			if (rawLength >= MINIMUM_AXIS_DRAG_PIXELS) {
				rawVector
			} else {
				ScreenPosition(direction.x * MINIMUM_AXIS_DRAG_PIXELS, direction.y * MINIMUM_AXIS_DRAG_PIXELS)
			}
		val tip =
			ScreenPosition(
				pivotScreen.x + direction.x * GIZMO_AXIS_HANDLE_LENGTH_PX,
				pivotScreen.y + direction.y * GIZMO_AXIS_HANDLE_LENGTH_PX,
			)

		axes[axis] = GizmoAxisScreen(axis, tip, dragVector, direction)
		rings[axis] = projectRing(camera, viewportWidth, viewportHeight, pivotWorld, axis, ringWorldRadius)
		rotationSigns[axis] =
			probeRotationSign(
				camera = camera,
				viewportWidth = viewportWidth,
				viewportHeight = viewportHeight,
				pivotWorld = pivotWorld,
				pivotScreen = pivotScreen,
				axis = axis,
				ringWorldRadius = ringWorldRadius,
				cameraRightWorld = cameraRightWorld,
				cameraUpWorld = cameraUpWorld,
			)
	}

	return ViewportGizmoProjection(
		layout = GizmoLayout(pivotScreen, axes, rings),
		parentTransform = parentTransform,
		cameraRightWorld = cameraRightWorld,
		cameraUpWorld = cameraUpWorld,
		cameraRightProjection = cameraRightProjection,
		cameraUpProjection = cameraUpProjection,
		rotationSigns = rotationSigns,
	)
}

/**
 * Builds the projection for the currently selected element in the session.
 *
 * @param AppState appState The shell state holding the session.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @return ViewportGizmoProjection? The projection, or null when no element is selected, absent, or behind the camera.
 */
fun selectedElementGizmoProjection(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
): ViewportGizmoProjection? {
	val session = appState.session
	val selectedElementId = session.selection.selectedElementId ?: return null
	val element = session.document.findElement(selectedElementId) ?: return null
	val frame = ModelMeshBuilder.worldFrameOf(session.document.rootElements, selectedElementId) ?: return null
	val pivotWorld = frame.parentTransform.transformPoint(Vec3(element.originX, element.originY, element.originZ))

	return buildViewportGizmoProjection(camera, viewportWidth, viewportHeight, pivotWorld, frame.parentTransform)
}

/**
 * Builds the projection from the baseline pivot and parent transform frozen by an active gesture.
 *
 * @param AppState appState The shell state holding the session document for the parent tree walk.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param ViewportModalGesture gesture The active gesture whose baseline pivot stays fixed.
 * @return ViewportGizmoProjection? The projection, or null when the pivot is behind the camera or the element is absent.
 */
fun gestureGizmoProjection(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	gesture: ViewportModalGesture,
): ViewportGizmoProjection? {
	val document = appState.session.document
	val frame = ModelMeshBuilder.worldFrameOf(document.rootElements, gesture.elementId) ?: return null
	val pivotWorld = Vec3(gesture.pivotWorld.x, gesture.pivotWorld.y, gesture.pivotWorld.z)

	return buildViewportGizmoProjection(camera, viewportWidth, viewportHeight, pivotWorld, frame.parentTransform)
}

/**
 * Converts a world direction into the element's parent space using the parent transform's rotation inverse.
 *
 * @param Mat4 parentTransform The element's accumulated parent transform.
 * @param Vec3 worldDirection The world-space vector to convert.
 * @return Vec3 The vector in parent space.
 */
fun worldDirectionToParentSpace(parentTransform: Mat4, worldDirection: Vec3): Vec3 =
	parentTransform.invert()?.transformDirection(worldDirection) ?: worldDirection

/**
 * Resolves the parent-space vector for a modal axis constraint converted from its world axis.
 *
 * @param GizmoAxis axis The world axis constraint.
 * @param Mat4 parentTransform The element's accumulated parent transform.
 * @return Vector3 The parent-space axis direction.
 */
fun parentSpaceAxisVector(axis: GizmoAxis, parentTransform: Mat4): Vector3 {
	val local = worldDirectionToParentSpace(parentTransform, axisWorldVector(axis))

	return Vector3(local.x, local.y, local.z)
}

/**
 * Returns the unit world vector for one gizmo axis.
 *
 * @param GizmoAxis axis The axis to resolve.
 * @return Vec3 The unit world axis vector.
 */
fun axisWorldVector(axis: GizmoAxis): Vec3 =
	when (axis) {
		GizmoAxis.X -> {
			Vec3(1.0, 0.0, 0.0)
		}

		GizmoAxis.Y -> {
			Vec3(0.0, 1.0, 0.0)
		}

		GizmoAxis.Z -> {
			Vec3(0.0, 0.0, 1.0)
		}
	}

/**
 * Selects the element-local axis whose parent-space direction best matches a world axis.
 *
 * @param GizmoAxis axis The world axis constraint.
 * @param Mat4 parentTransform The element's accumulated parent transform.
 * @return TransformAxis The dominant parent-space axis.
 */
fun parentScaleAxis(axis: GizmoAxis, parentTransform: Mat4): TransformAxis {
	val local = worldDirectionToParentSpace(parentTransform, axisWorldVector(axis))
	val absoluteX = abs(local.x)
	val absoluteY = abs(local.y)
	val absoluteZ = abs(local.z)

	return when {
		absoluteX >= absoluteY && absoluteX >= absoluteZ -> {
			TransformAxis.X
		}

		absoluteY >= absoluteZ -> {
			TransformAxis.Y
		}

		else -> {
			TransformAxis.Z
		}
	}
}

/**
 * Returns the element's starting extent along one parent-space axis.
 *
 * @param Element element The element snapshot.
 * @param TransformAxis axis The parent-space axis.
 * @return Double The positive extent along that axis.
 */
fun elementExtentAlong(element: Element, axis: TransformAxis): Double =
	when (axis) {
		TransformAxis.X -> {
			element.width
		}

		TransformAxis.Y -> {
			element.height
		}

		TransformAxis.Z -> {
			element.depth
		}
	}

/**
 * Projects a unit world direction from the pivot into a screen-pixel vector.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param Vec3 pivotWorld The pivot in world space.
 * @param ScreenPosition pivotScreen The projected pivot.
 * @param Vec3 directionWorld The unit world direction.
 * @return ScreenPosition The screen vector for one world unit along the direction.
 */
private fun projectDirection(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	pivotWorld: Vec3,
	pivotScreen: ScreenPosition,
	directionWorld: Vec3,
): ScreenPosition {
	val projected = camera.project(pivotWorld + directionWorld, viewportWidth, viewportHeight) ?: return ScreenPosition(1.0, 0.0)

	return ScreenPosition(projected.x - pivotScreen.x, projected.y - pivotScreen.y)
}

/**
 * Projects the sampled world-space circle for one rotation axis into a screen polyline.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param Vec3 pivotWorld The circle center in world space.
 * @param GizmoAxis axis The circle's rotation axis.
 * @param Double worldRadius The circle radius in world units.
 * @return List<ScreenPosition> The projected ring points.
 */
private fun projectRing(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	pivotWorld: Vec3,
	axis: GizmoAxis,
	worldRadius: Double,
): List<ScreenPosition> {
	val basis = perpendicularBasis(axis)
	val points = mutableListOf<ScreenPosition>()

	for (segmentIndex in 0..GIZMO_RING_SEGMENTS) {
		val angle = 2.0 * PI * segmentIndex.toDouble() / GIZMO_RING_SEGMENTS.toDouble()
		val worldPoint =
			pivotWorld +
				basis.first * (cos(angle) * worldRadius) +
				basis.second * (sin(angle) * worldRadius)
		val projected = camera.project(worldPoint, viewportWidth, viewportHeight)

		if (projected != null) {
			points.add(ScreenPosition(projected.x, projected.y))
		}
	}

	return points
}

/**
 * Computes the sign that converts a screen angle delta into a positive right-hand rotation about an axis.
 *
 * A positive world rotation moves a radial vector along the projected ring in one screen-angle direction;
 * probing ten degrees finds that direction without depending on the camera's orientation conventions.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param Vec3 pivotWorld The circle center in world space.
 * @param ScreenPosition pivotScreen The projected pivot.
 * @param GizmoAxis axis The rotation axis.
 * @param Double ringWorldRadius The ring radius in world units.
 * @param Vec3 cameraRightWorld The camera right direction.
 * @param Vec3 cameraUpWorld The camera up direction.
 * @return Double Plus one or minus one.
 */
private fun probeRotationSign(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	pivotWorld: Vec3,
	pivotScreen: ScreenPosition,
	axis: GizmoAxis,
	ringWorldRadius: Double,
	cameraRightWorld: Vec3,
	cameraUpWorld: Vec3,
): Double {
	val axisVector = axisWorldVector(axis)
	var radial = cameraRightWorld - axisVector * cameraRightWorld.dot(axisVector)

	if (radial.length() < 1e-4) {
		radial = cameraUpWorld - axisVector * cameraUpWorld.dot(axisVector)
	}

	val normalizedRadial = radial.normalizedOrNull() ?: return 1.0
	val probeRadians = ROTATION_SIGN_PROBE_DEGREES * PI / 180.0
	val rotated = rotateAroundAxis(normalizedRadial, axisVector, probeRadians)
	val startPoint = camera.project(pivotWorld + normalizedRadial * ringWorldRadius, viewportWidth, viewportHeight)
	val endPoint = camera.project(pivotWorld + rotated * ringWorldRadius, viewportWidth, viewportHeight)

	if (startPoint == null || endPoint == null) {
		return 1.0
	}

	val startAngle = atan2(startPoint.y - pivotScreen.y, startPoint.x - pivotScreen.x)
	val endAngle = atan2(endPoint.y - pivotScreen.y, endPoint.x - pivotScreen.x)
	val angleDelta = normalizeAngleDegrees((endAngle - startAngle) * 180.0 / PI)

	return if (angleDelta >= 0.0) 1.0 else -1.0
}

/**
 * Rotates a vector around an axis with Rodrigues' formula.
 *
 * @param Vec3 vector The vector to rotate.
 * @param Vec3 axis The unit rotation axis.
 * @param Double radians The right-handed rotation angle in radians.
 * @return Vec3 The rotated vector.
 */
private fun rotateAroundAxis(vector: Vec3, axis: Vec3, radians: Double): Vec3 {
	val cosine = cos(radians)
	val sine = sin(radians)
	val cross = axis.cross(vector)
	val dot = axis.dot(vector)

	return vector * cosine + cross * sine + axis * (dot * (1.0 - cosine))
}

/**
 * Returns two unit vectors perpendicular to a world axis.
 *
 * @param GizmoAxis axis The world axis.
 * @return Pair<Vec3, Vec3> The two basis vectors.
 */
private fun perpendicularBasis(axis: GizmoAxis): Pair<Vec3, Vec3> =
	when (axis) {
		GizmoAxis.X -> {
			Vec3(0.0, 1.0, 0.0) to Vec3(0.0, 0.0, 1.0)
		}

		GizmoAxis.Y -> {
			Vec3(1.0, 0.0, 0.0) to Vec3(0.0, 0.0, 1.0)
		}

		GizmoAxis.Z -> {
			Vec3(1.0, 0.0, 0.0) to Vec3(0.0, 1.0, 0.0)
		}
	}

/**
 * Returns a deterministic screen fallback direction for an axis pointing directly along the view.
 *
 * @param GizmoAxis axis The world axis.
 * @return ScreenPosition The unit screen direction.
 */
private fun axisFallbackDirection(axis: GizmoAxis): ScreenPosition =
	when (axis) {
		GizmoAxis.X -> {
			ScreenPosition(1.0, 0.0)
		}

		GizmoAxis.Y -> {
			ScreenPosition(0.0, -1.0)
		}

		GizmoAxis.Z -> {
			ScreenPosition(-0.70710678, 0.70710678)
		}
	}

/**
 * Returns the Euclidean length of a screen vector.
 *
 * @param ScreenPosition vector The screen vector.
 * @return Double The vector length.
 */
private fun lengthOf(vector: ScreenPosition): Double = hypot(vector.x, vector.y)