package at.vintagestory.modelcreator.render

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraTest {
	/**
	 * The camera starts at the origin, twenty units back, pitched thirty degrees down.
	 */
	@Test
	fun aCameraStartsAtTheJavaInitialPlacement() {
		val camera = Camera()

		assertEquals(0.0, camera.x)
		assertEquals(0.0, camera.y)
		assertEquals(-20.0, camera.z)
		assertEquals(30.0, camera.rx)
		assertEquals(0.0, camera.ry)
		assertEquals(0.0, camera.rz)
	}

	/**
	 * Rotation wraps with Java remainder sign and yaw folds to a cardinal angle.
	 */
	@Test
	fun cameraRotationWrapsWithJavaSignAndCardinalAngle() {
		val camera = Camera()
		camera.rotateX(-30.0)
		camera.rotateY(-30.0)

		assertEquals(0.0, camera.rx)
		assertEquals(-30.0, camera.ry)
		assertEquals(330.0, camera.cardinalAngle())

		camera.rotateY(60.0)

		assertEquals(30.0, camera.ry)
		assertEquals(30.0, camera.cardinalAngle())
	}

	/**
	 * Moving the camera slides it along the sine and cosine of its yaw direction.
	 */
	@Test
	fun cameraMoveFollowsTheYawDirection() {
		val camera = Camera()
		camera.ry = 0.0
		camera.move(5.0, 1.0)

		assertEquals(0.0, camera.x, 1e-9)
		assertEquals(-15.0, camera.z, 1e-9)

		camera.ry = 180.0
		camera.move(5.0, 0.0)

		assertEquals(-5.0, camera.x, 1e-9)
		assertEquals(-15.0, camera.z, 1e-9)
	}

	/**
	 * The view matrix translates and then rotates about X, Y, and Z in Java order.
	 */
	@Test
	fun cameraViewMatrixMatchesTheJavaTransformOrder() {
		val camera = Camera()
		camera.x = 1.0
		camera.y = 2.0
		camera.z = -20.0
		camera.rx = 30.0
		camera.ry = 20.0
		camera.rz = 10.0
		val expected =
			Mat4
				.identity()
				.translate(1.0, 2.0, -20.0)
				.rotateXDegrees(30.0)
				.rotateYDegrees(20.0)
				.rotateZDegrees(10.0)
		val actual = camera.viewMatrix()

		for (elementIndex in 0 until 16) {
			assertEquals(expected[elementIndex], actual[elementIndex], 1e-9)
		}
	}

	/**
	 * The projection matrix matches the GLU perspective formula.
	 */
	@Test
	fun cameraProjectionMatrixMatchesGluPerspective() {
		val camera = Camera(fov = 60.0, aspect = 1.5, near = 0.3, far = 1000.0)
		val projection = camera.projectionMatrix()
		val focalLength = 1.0 / tan(Math.toRadians(60.0) / 2.0)
		val rangeInverse = 1.0 / (0.3 - 1000.0)

		assertEquals(focalLength / 1.5, projection[0], 1e-9)
		assertEquals(focalLength, projection[5], 1e-9)
		assertEquals((1000.0 + 0.3) * rangeInverse, projection[10], 1e-9)
		assertEquals(-1.0, projection[11], 1e-9)
		assertEquals(2.0 * 1000.0 * 0.3 * rangeInverse, projection[14], 1e-9)
		assertEquals(0.0, projection[15], 1e-9)
	}

	/**
	 * A screen point ray passes through the matching viewport corner at a ninety-degree field of view.
	 */
	@Test
	fun cameraScreenPointRayMatchesTheNinetyDegreeFrustum() {
		val camera = Camera(fov = 90.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = 0.0
		val centerRay = camera.screenPointRay(32.0, 32.0, 64, 64)
		val rightRay = camera.screenPointRay(64.0, 32.0, 64, 64)
		val topRay = camera.screenPointRay(32.0, 0.0, 64, 64)
		val diagonal = 1.0 / sqrt(2.0)

		assertEquals(0.0, centerRay.direction.x, 1e-6)
		assertEquals(0.0, centerRay.direction.y, 1e-6)
		assertEquals(-1.0, centerRay.direction.z, 1e-6)
		assertEquals(diagonal, rightRay.direction.x, 1e-6)
		assertEquals(0.0, rightRay.direction.y, 1e-6)
		assertEquals(-diagonal, rightRay.direction.z, 1e-6)
		assertEquals(0.0, topRay.direction.x, 1e-6)
		assertEquals(diagonal, topRay.direction.y, 1e-6)
		assertEquals(-diagonal, topRay.direction.z, 1e-6)
		assertTrue(abs(centerRay.origin.z - -0.3) < 1e-6)
	}

	/**
	 * Wheel zoom is multiplicative at 0.80 per notch, handles fractional trackpad steps, and keeps positive
	 * scroll steps zooming toward the model.
	 */
	@Test
	fun cameraWheelZoomIsMultiplicativeWithFractionalSteps() {
		assertEquals(-16.0, wheelZoomedCameraZ(-20.0, 1.0), 1e-9)
		assertEquals(-25.0, wheelZoomedCameraZ(-20.0, -1.0), 1e-9)
		assertEquals(-20.0 * sqrt(0.8), wheelZoomedCameraZ(-20.0, 0.5), 1e-9)
		val camera = Camera()
		camera.zoomByWheelSteps(1.0)

		assertEquals(-16.0, camera.z, 1e-9)
		camera.zoomByWheelSteps(1.0)

		assertEquals(-12.8, camera.z, 1e-9)
		camera.zoomByWheelSteps(-2.0)

		assertEquals(-20.0, camera.z, 1e-9)
		camera.zoomByWheelSteps(100.0)

		assertEquals(-0.3, camera.z, 1e-9)
		camera.zoomByWheelSteps(-100.0)

		assertEquals(-1000.0, camera.z, 1e-9)
	}

	/**
	 * Keyboard zoom applies a fifteen-percent distance step per press, replacing the old Java magnitude.
	 */
	@Test
	fun cameraKeyboardZoomUsesTheFifteenPercentStepMagnitude() {
		val camera = Camera()
		val initial = camera.z
		camera.zoomByKeyStep(1)

		assertEquals(initial * KEYBOARD_ZOOM_FACTOR_IN, camera.z, 1e-9)
		val afterZoomIn = camera.z
		camera.zoomByKeyStep(-1)

		assertEquals(afterZoomIn * KEYBOARD_ZOOM_FACTOR_OUT, camera.z, 1e-9)
		assertEquals(initial, keyboardZoomedCameraZ(-20.0, 0), 1e-9)
	}

	/**
	 * Reset restores the initial camera placement while keeping the lens and clip fields.
	 */
	@Test
	fun cameraResetRestoresTheInitialPlacement() {
		val camera = Camera(fov = 75.0, aspect = 1.5, near = 0.25, far = 800.0)
		camera.x = 4.0
		camera.y = -3.0
		camera.z = -9.0
		camera.rx = 80.0
		camera.ry = 45.0
		camera.rz = 12.0
		camera.reset()

		assertEquals(0.0, camera.x, 1e-9)
		assertEquals(0.0, camera.y, 1e-9)
		assertEquals(-20.0, camera.z, 1e-9)
		assertEquals(30.0, camera.rx, 1e-9)
		assertEquals(0.0, camera.ry, 1e-9)
		assertEquals(0.0, camera.rz, 1e-9)
		assertEquals(75.0, camera.fov, 1e-9)
		assertEquals(1.5, camera.aspect, 1e-9)
		assertEquals(0.25, camera.near, 1e-9)
		assertEquals(800.0, camera.far, 1e-9)
	}

	/**
	 * Camera zoom clamps between the far plane behind the origin and the near plane in front of it.
	 */
	@Test
	fun cameraZoomClampsBetweenTheFarAndNearPlanes() {
		val camera = Camera(near = 0.3, far = 1000.0)
		camera.zoom(1000.0)

		assertEquals(-0.3, camera.z, 1e-9)

		camera.zoom(-10000.0)

		assertEquals(-1000.0, camera.z, 1e-9)
	}
}