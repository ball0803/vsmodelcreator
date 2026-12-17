package at.vintagestory.modelcreator.render

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** The multiplicative zoom factor applied per wheel notch; positive scroll steps zoom in. */
const val WHEEL_ZOOM_FACTOR_PER_STEP: Double = 0.80

/** The multiplicative distance change per keyboard zoom-in press. */
const val KEYBOARD_ZOOM_FACTOR_IN: Double = 0.85

/** The multiplicative distance change per keyboard zoom-out press. */
const val KEYBOARD_ZOOM_FACTOR_OUT: Double = 1.15

/** The roll angle in degrees applied per Shift+Numpad4 or Shift+Numpad6 press. */
const val KEYBOARD_ROLL_STEP_DEGREES: Double = 15.0

/** The vertical pointer travel in pixels that equals one wheel zoom notch during a zoom drag. */
const val ZOOM_DRAG_PIXELS_PER_STEP: Double = 40.0

/** The near-plane multiplier for dolly zoom, which extends past the normal zoom clamp. */
const val DOLLY_NEAR_MULTIPLIER: Double = 0.01

/** The far-plane multiplier for dolly zoom, which extends past the normal zoom clamp. */
const val DOLLY_FAR_MULTIPLIER: Double = 10.0

/**
 * A complete snapshot of the camera placement and lens fields.
 *
 * @property Double x The camera eye X coordinate.
 * @property Double y The camera eye Y coordinate.
 * @property Double z The camera eye Z coordinate.
 * @property Double rx The pitch rotation around X in degrees.
 * @property Double ry The yaw rotation around Y in degrees.
 * @property Double rz The roll rotation around Z in degrees.
 * @property Double fov The vertical field of view in degrees.
 * @property Double aspect The viewport width divided by height.
 * @property Double near The near clip distance.
 * @property Double far The far clip distance.
 */
data class CameraSnapshot(
	val x: Double,
	val y: Double,
	val z: Double,
	val rx: Double,
	val ry: Double,
	val rz: Double,
	val fov: Double,
	val aspect: Double,
	val near: Double,
	val far: Double,
)

/**
 * Converts a vertical drag travel into wheel zoom steps; dragging up zooms in.
 *
 * @param Double verticalPixels The vertical pointer travel from the drag start, positive downward.
 * @param Double pixelsPerStep The travel in pixels that equals one notch.
 * @return Double The signed zoom steps.
 */
fun dragZoomSteps(
	verticalPixels: Double,
	pixelsPerStep: Double = ZOOM_DRAG_PIXELS_PER_STEP,
): Double =
	if (pixelsPerStep <= 0.0) {
		0.0
	} else {
		-verticalPixels / pixelsPerStep
	}

/**
 * Computes the camera Z after multiplicative dolly zoom steps within the extended dolly clamp.
 *
 * @param Double currentZ The current camera Z coordinate.
 * @param Double steps The dolly steps; positive zooms in.
 * @param Double factorPerStep The multiplicative factor per step.
 * @return Double The multiplied camera Z before clamping.
 */
fun dollyZoomedCameraZ(
	currentZ: Double,
	steps: Double,
	factorPerStep: Double = WHEEL_ZOOM_FACTOR_PER_STEP,
): Double = currentZ * factorPerStep.pow(steps)

/**
 * Computes the camera Z after a multiplicative wheel zoom.
 *
 * Positive [steps] zoom toward the model by multiplying a negative camera Z by a factor below one, as the
 * Java scroll direction did; fractional trackpad steps apply the fractional power.
 *
 * @param Double currentZ The current camera Z coordinate.
 * @param Double steps The scroll delta in wheel notches; positive zooms in.
 * @param Double factorPerStep The multiplicative factor per notch.
 * @return Double The unclamped zoomed camera Z.
 */
fun wheelZoomedCameraZ(
	currentZ: Double,
	steps: Double,
	factorPerStep: Double = WHEEL_ZOOM_FACTOR_PER_STEP,
): Double = currentZ * factorPerStep.pow(steps)

/**
 * Computes the camera Z after one or more keyboard zoom steps.
 *
 * Positive direction zooms in by [KEYBOARD_ZOOM_FACTOR_IN] per step, negative direction zooms out by
 * [KEYBOARD_ZOOM_FACTOR_OUT] per step, replacing the Java fifty-times-distance-fraction step with a
 * fifteen-percent distance step.
 *
 * @param Double currentZ The current camera Z coordinate.
 * @param Int direction Positive to zoom in, negative to zoom out.
 * @return Double The unclamped zoomed camera Z.
 */
fun keyboardZoomedCameraZ(currentZ: Double, direction: Int): Double =
	when {
		direction > 0 -> {
			currentZ * KEYBOARD_ZOOM_FACTOR_IN.pow(direction)
		}

		direction < 0 -> {
			currentZ * KEYBOARD_ZOOM_FACTOR_OUT.pow(-direction)
		}

		else -> {
			currentZ
		}
	}

/**
 * The orbit camera over the model viewport.
 *
 * The initial placement is the origin twenty units back on Z and pitched thirty degrees down, exactly as
 * the Java camera starts.  Movement and rotation keep the Java arithmetic, including the remainder sign
 * of Java's percent operator.
 *
 * @property Double fov The vertical field of view in degrees.
 * @property Double aspect The viewport width divided by height.
 * @property Double near The near clip distance.
 * @property Double far The far clip distance.
 */
class Camera(
	var fov: Double = 60.0,
	var aspect: Double = 1.0,
	var near: Double = 0.3,
	var far: Double = 1000.0,
) {
	/** The camera eye X coordinate. */
	var x: Double = 0.0

	/** The camera eye Y coordinate. */
	var y: Double = 0.0

	/** The camera eye Z coordinate. */
	var z: Double = -20.0

	/** The pitch rotation around X in degrees. */
	var rx: Double = 30.0

	/** The yaw rotation around Y in degrees. */
	var ry: Double = 0.0

	/** The roll rotation around Z in degrees. */
	var rz: Double = 0.0

	/**
	 * Moves the camera along its yaw direction by an amount.
	 *
	 * @param Double amount The distance to move.
	 * @param Double direction The quarter-turn direction selector, zero or one.
	 */
	fun move(amount: Double, direction: Double) {
		val angle = Math.toRadians(ry + 90.0 * direction)
		z += amount * sin(angle)
		x += amount * cos(angle)
	}

	/**
	 * Adds to the camera eye X coordinate.
	 *
	 * @param Double amount The delta to add.
	 */
	fun addX(amount: Double) {
		x += amount
	}

	/**
	 * Adds to the camera eye Y coordinate.
	 *
	 * @param Double amount The delta to add.
	 */
	fun addY(amount: Double) {
		y += amount
	}

	/**
	 * Adds to the camera eye Z coordinate.
	 *
	 * @param Double amount The delta to add.
	 */
	fun addZ(amount: Double) {
		z += amount
	}

	/**
	 * Zooms the camera along Z while keeping it between the near and far planes.
	 *
	 * The Java camera had no zoom clamp, so zooming past the origin inverted the view and lost the
	 * model.  The port bounds the eye Z coordinate between the far plane behind the model and the
	 * near plane in front of it.
	 *
	 * @param Double amount The requested Z delta.
	 */
	fun zoom(amount: Double) {
		val minimumZ = -far
		val maximumZ = -near
		z = (z + amount).coerceIn(minimumZ, maximumZ)
	}

	/**
	 * Applies a multiplicative wheel zoom for a scroll delta in wheel notches.
	 *
	 * Positive [steps] zoom in by a factor of 0.80 per notch, fractional trackpad deltas apply the
	 * fractional power, and the result stays clamped between the camera's far and near bounds.
	 *
	 * @param Double steps The scroll delta in wheel notches; positive zooms in.
	 */
	fun zoomByWheelSteps(steps: Double) {
		z = wheelZoomedCameraZ(z, steps).coerceIn(-far, -near)
	}

	/**
	 * Applies keyboard zoom steps at roughly fifteen percent of the current camera distance per press.
	 *
	 * This deliberately departs from the Java step of fifty times the distance fraction, which was barely
	 * noticeable; the sign convention stays the same, with positive direction zooming in.
	 *
	 * @param Int direction Positive to zoom in, negative to zoom out.
	 */
	fun zoomByKeyStep(direction: Int) {
		z = keyboardZoomedCameraZ(z, direction).coerceIn(-far, -near)
	}

	/**
	 * Restores the Java initial camera placement while keeping the lens and clip fields intact.
	 */
	fun reset() {
		x = 0.0
		y = 0.0
		z = -20.0
		rx = 30.0
		ry = 0.0
		rz = 0.0
	}

	/**
	 * Captures the complete camera state for drag cancellation.
	 *
	 * @return CameraSnapshot The copied placement and lens fields.
	 */
	fun snapshot(): CameraSnapshot =
		CameraSnapshot(
			x = x,
			y = y,
			z = z,
			rx = rx,
			ry = ry,
			rz = rz,
			fov = fov,
			aspect = aspect,
			near = near,
			far = far,
		)

	/**
	 * Restores the complete camera state from a snapshot.
	 *
	 * @param CameraSnapshot snapshot The snapshot to restore.
	 */
	fun restore(snapshot: CameraSnapshot) {
		x = snapshot.x
		y = snapshot.y
		z = snapshot.z
		rx = snapshot.rx
		ry = snapshot.ry
		rz = snapshot.rz
		fov = snapshot.fov
		aspect = snapshot.aspect
		near = snapshot.near
		far = snapshot.far
	}

	/**
	 * Orbits the camera by a pointer drag with the same pitch and yaw sensitivity Java right-drag used.
	 *
	 * @param Double deltaX The horizontal pointer delta in pixels.
	 * @param Double deltaY The vertical pointer delta in pixels.
	 */
	fun orbitByDrag(deltaX: Double, deltaY: Double) {
		val modifier = (abs(z) * 0.1).coerceIn(0.15, 0.4)
		rotateX(deltaY * 0.5 * modifier)
		val rxAbs = abs(rx)
		rotateY((if (rxAbs >= 90.0 && rxAbs < 270.0) -1.0 else 1.0) * deltaX * 0.5 * modifier)
	}

	/**
	 * Pans the camera by a pointer drag where positive screen deltas follow the drag direction.
	 *
	 * @param Double deltaX The horizontal content shift in pixels.
	 * @param Double deltaY The vertical content shift in pixels, positive downward.
	 */
	fun panByDrag(deltaX: Double, deltaY: Double) {
		val modifier = abs(z) * 0.05
		addX(deltaX * 0.01 * modifier)
		addY(-deltaY * 0.01 * modifier)
	}

	/**
	 * Multiplicatively zooms by a vertical drag; dragging up zooms in and down zooms out.
	 *
	 * @param Double verticalPixels The vertical pointer travel from the drag start, positive downward.
	 */
	fun zoomByDrag(verticalPixels: Double) {
		zoomByWheelSteps(dragZoomSteps(verticalPixels))
	}

	/**
	 * Multiplicatively dollies past the normal near and far clamps; dragging up zooms in and down zooms out.
	 *
	 * @param Double verticalPixels The vertical pointer travel from the drag start, positive downward.
	 */
	fun dollyByDrag(verticalPixels: Double) {
		dollyByWheelSteps(dragZoomSteps(verticalPixels))
	}

	/**
	 * Applies dolly zoom steps using the extended near*0.01 to far*10 clamp range.
	 *
	 * There is no orthographic mode in this application, so the projection-switch part of Blender's dolly
	 * behavior is not applicable.
	 *
	 * @param Double steps The dolly steps; positive zooms in.
	 */
	fun dollyByWheelSteps(steps: Double) {
		val minimumZ = -far * DOLLY_FAR_MULTIPLIER
		val maximumZ = -near * DOLLY_NEAR_MULTIPLIER
		z = dollyZoomedCameraZ(z, steps).coerceIn(minimumZ, maximumZ)
	}

	/**
	 * Multiplies the camera distance by a factor, optionally using the extended dolly clamp range.
	 *
	 * @param Double factor The distance multiplier; below one zooms in.
	 * @param Boolean extendedClamp Whether the wider dolly clamp applies instead of the normal near/far clamp.
	 */
	fun zoomByDistanceFactor(factor: Double, extendedClamp: Boolean = false) {
		val minimumZ = -far * if (extendedClamp) DOLLY_FAR_MULTIPLIER else 1.0
		val maximumZ = -near * if (extendedClamp) DOLLY_NEAR_MULTIPLIER else 1.0
		z = (z * factor).coerceIn(minimumZ, maximumZ)
	}

	/**
	 * Rolls the view around the viewing axis by an angle delta, wrapping modulo 360.
	 *
	 * @param Double degrees The roll delta in degrees.
	 */
	fun rollByDegrees(degrees: Double) {
		rz = (rz + degrees) % 360.0
	}

	/**
	 * Rolls the view by keyboard steps of fifteen degrees each.
	 *
	 * @param Int steps The number of roll steps; positive tilts one way and negative the other.
	 */
	fun rollBySteps(steps: Int) {
		rollByDegrees(steps * KEYBOARD_ROLL_STEP_DEGREES)
	}

	/**
	 * Adds to the camera pitch, wrapping modulo 360.
	 *
	 * @param Double amount The angle delta in degrees.
	 */
	fun rotateX(amount: Double) {
		rx = (rx + amount) % 360.0
	}

	/**
	 * Adds to the camera yaw, wrapping modulo 360.
	 *
	 * @param Double amount The angle delta in degrees.
	 */
	fun rotateY(amount: Double) {
		ry = (ry + amount) % 360.0
	}

	/**
	 * Returns the yaw as a zero-to-360 angle for cardinal translation.
	 *
	 * The Java element-cardinal command folded negative yaw with `ry < 0 ? 360 + ry : ry`.
	 *
	 * @return Double The yaw in the zero-to-360 range.
	 */
	fun cardinalAngle(): Double = if (ry < 0.0) 360.0 + ry else ry

	/**
	 * Builds the view matrix used by the Java camera's useView call.
	 *
	 * @return Mat4 The translation followed by X, Y, and Z rotations.
	 */
	fun viewMatrix(): Mat4 =
		Mat4
			.identity()
			.translate(x, y, z)
			.rotateXDegrees(rx)
			.rotateYDegrees(ry)
			.rotateZDegrees(rz)

	/**
	 * Builds the perspective projection using this camera's aspect ratio.
	 *
	 * @return Mat4 The projection matrix.
	 */
	fun projectionMatrix(): Mat4 = projectionMatrix(aspect)

	/**
	 * Builds the perspective projection for an explicit aspect ratio.
	 *
	 * @param Double aspect The viewport width divided by height.
	 * @return Mat4 The projection matrix.
	 */
	fun projectionMatrix(aspect: Double): Mat4 = Mat4.perspective(fov, aspect, near, far)

	/**
	 * Builds the combined projection and view matrix.
	 *
	 * @param Double aspect The viewport width divided by height.
	 * @return Mat4 The view-projection matrix.
	 */
	fun viewProjectionMatrix(aspect: Double): Mat4 = projectionMatrix(aspect).multiply(viewMatrix())

	/**
	 * Builds a world-space ray through a pixel in a top-left-origin viewport.
	 *
	 * @param Double screenX The pixel X coordinate.
	 * @param Double screenY The pixel Y coordinate from the top.
	 * @param Int viewportWidth The viewport width in pixels.
	 * @param Int viewportHeight The viewport height in pixels.
	 * @return Ray The ray from the near plane to the far plane.
	 */
	fun screenPointRay(screenX: Double, screenY: Double, viewportWidth: Int, viewportHeight: Int): Ray {
		val aspectRatio = viewportWidth.toDouble() / viewportHeight.toDouble()
		val inverse = viewProjectionMatrix(aspectRatio).invert() ?: Mat4.identity()
		val normalizedX = screenX / viewportWidth.toDouble() * 2.0 - 1.0
		val normalizedY = 1.0 - screenY / viewportHeight.toDouble() * 2.0
		val nearClip = inverse.transformVector4(normalizedX, normalizedY, -1.0, 1.0)
		val farClip = inverse.transformVector4(normalizedX, normalizedY, 1.0, 1.0)
		val nearW = if (nearClip[3] == 0.0) 1.0 else nearClip[3]
		val farW = if (farClip[3] == 0.0) 1.0 else farClip[3]
		val nearPoint = Vec3(nearClip[0] / nearW, nearClip[1] / nearW, nearClip[2] / nearW)
		val farPoint = Vec3(farClip[0] / farW, farClip[1] / farW, farClip[2] / farW)
		val direction = (farPoint - nearPoint).normalizedOrNull() ?: Vec3(0.0, 0.0, -1.0)

		return Ray(nearPoint, direction)
	}
}