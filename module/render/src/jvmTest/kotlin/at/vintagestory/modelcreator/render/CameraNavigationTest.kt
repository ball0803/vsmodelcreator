package at.vintagestory.modelcreator.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CameraNavigationTest {
	/**
	 * Snapshot and restore copy and restore every camera placement and lens field.
	 */
	@Test
	fun snapshotAndRestoreCopyTheCompleteCameraState() {
		val camera = Camera(fov = 55.0, aspect = 1.5, near = 0.2, far = 900.0)
		camera.x = 1.0
		camera.y = 2.0
		camera.z = -15.0
		camera.rx = 20.0
		camera.ry = 30.0
		camera.rz = 40.0
		val snapshot = camera.snapshot()
		camera.x = -7.0
		camera.y = 8.0
		camera.z = -4.0
		camera.rx = 1.0
		camera.ry = 2.0
		camera.rz = 3.0
		camera.fov = 80.0
		camera.aspect = 2.0
		camera.near = 1.0
		camera.far = 100.0
		camera.restore(snapshot)

		assertEquals(1.0, camera.x, 1e-9)
		assertEquals(2.0, camera.y, 1e-9)
		assertEquals(-15.0, camera.z, 1e-9)
		assertEquals(20.0, camera.rx, 1e-9)
		assertEquals(30.0, camera.ry, 1e-9)
		assertEquals(40.0, camera.rz, 1e-9)
		assertEquals(55.0, camera.fov, 1e-9)
		assertEquals(1.5, camera.aspect, 1e-9)
		assertEquals(0.2, camera.near, 1e-9)
		assertEquals(900.0, camera.far, 1e-9)
	}

	/**
	 * Orbit drag applies the Java right-drag sensitivity and wraps the angles.
	 */
	@Test
	fun orbitDragMatchesTheLegacySensitivityAndWraps() {
		val camera = Camera()
		camera.rx = 30.0
		camera.ry = 0.0
		val initialRx = camera.rx
		camera.orbitByDrag(20.0, 10.0)
		val expectedModifier = (20.0 * 0.1).coerceIn(0.15, 0.4)

		assertEquals(initialRx + 10.0 * 0.5 * expectedModifier, camera.rx, 1e-9)
		assertEquals(20.0 * 0.5 * expectedModifier, camera.ry, 1e-9)
	}

	/**
	 * Pan drag follows the old left-drag pixel scale and keeps the camera's vertical sign.
	 */
	@Test
	fun panDragMovesTheCameraAndPreservesHeight() {
		val camera = Camera()
		camera.x = 1.0
		camera.y = 2.0
		camera.z = -20.0
		camera.panByDrag(10.0, -20.0)
		val scale = 20.0 * 0.05 * 0.01

		assertEquals(1.0 + 10.0 * scale, camera.x, 1e-9)
		assertEquals(2.0 + 20.0 * scale, camera.y, 1e-9)
		assertEquals(-20.0, camera.z, 1e-9)
	}

	/**
	 * Vertical zoom drag is multiplicative using the sensitive wheel step.
	 */
	@Test
	fun zoomDragUsesTheMultiplicativeSensitiveStep() {
		assertEquals(2.0, dragZoomSteps(-80.0, 40.0), 1e-9)
		assertEquals(-2.0, dragZoomSteps(80.0, 40.0), 1e-9)
		val camera = Camera()
		camera.zoomByDrag(-80.0)

		assertEquals(-20.0 * 0.8 * 0.8, camera.z, 1e-9)
	}

	/**
	 * Dolly zoom extends past the normal near and far bounds and stays multiplicative.
	 */
	@Test
	fun dollyZoomExtendsPastNormalClampsAndStaysMultiplicative() {
		val camera = Camera(near = 0.3, far = 1000.0)
		camera.dollyByWheelSteps(1000.0)

		assertEquals(-0.3 * 0.01, camera.z, 1e-9)
		camera.dollyByWheelSteps(-1000.0)

		assertEquals(-1000.0 * 10.0, camera.z, 1e-9)
		val normalCamera = Camera(near = 0.3, far = 1000.0)
		normalCamera.zoomByWheelSteps(1000.0)

		assertEquals(-0.3, normalCamera.z, 1e-9)
		assertEquals(-20.0 * 0.8 * 0.8, dollyZoomedCameraZ(-20.0, 2.0), 1e-9)
	}

	/**
	 * Roll steps by fifteen degrees and wraps modulo 360.
	 */
	@Test
	fun rollStepsByFifteenDegreesAndWraps() {
		val camera = Camera()
		camera.rollBySteps(1)

		assertEquals(15.0, camera.rz, 1e-9)
		camera.rollBySteps(23)

		assertEquals(15.0 + 23.0 * 15.0 - 360.0, camera.rz, 1e-9)
		camera.rollBySteps(-26)

		assertEquals(-30.0, camera.rz, 1e-9)
		camera.rollByDegrees(360.0)

		assertEquals(330.0, camera.rz, 1e-9)
		camera.rollByDegrees(30.0)

		assertEquals(0.0, camera.rz, 1e-9)
	}

	/**
	 * Zoom-region math derives magnification, distance factor, and center pan for both directions.
	 */
	@Test
	fun zoomRegionAdjustmentComputesFactorAndPanOffset() {
		val centered = assertNotNull(zoomRegionAdjustment(200.0, 100.0, 50.0, 25.0, 150.0, 75.0))

		assertEquals(2.0, centered.magnification, 1e-9)
		assertEquals(0.5, centered.distanceFactor, 1e-9)
		assertEquals(0.0, centered.panDeltaX, 1e-9)
		assertEquals(0.0, centered.panDeltaY, 1e-9)

		val offset = assertNotNull(zoomRegionAdjustment(200.0, 100.0, 100.0, 25.0, 200.0, 75.0))

		assertEquals(2.0, offset.magnification, 1e-9)
		assertEquals(-50.0, offset.panDeltaX, 1e-9)
		assertEquals(0.0, offset.panDeltaY, 1e-9)

		val inverse = assertNotNull(zoomRegionAdjustment(200.0, 100.0, 50.0, 25.0, 150.0, 75.0, inverse = true))

		assertEquals(2.0, inverse.distanceFactor, 1e-9)
		assertNull(zoomRegionAdjustment(200.0, 100.0, 10.0, 10.0, 10.0, 50.0))
	}

	/**
	 * Applying a region zoom scales the distance to fit the box and pans its center toward the viewport center.
	 */
	@Test
	fun applyZoomRegionChangesDistanceAndPan() {
		val camera = Camera()
		val changed = camera.applyZoomRegion(200.0, 100.0, 100.0, 50.0, 200.0, 100.0)

		assertTrue(changed)
		assertEquals(-20.0 * 0.5, camera.z, 1e-9)
		assertTrue(camera.x < 0.0)
		assertTrue(camera.y > 0.0)
		val unchanged = Camera()

		assertNull(zoomRegionAdjustment(200.0, 100.0, 10.0, 10.0, 10.0, 10.0))
		assertEquals(false, unchanged.applyZoomRegion(200.0, 100.0, 10.0, 10.0, 10.0, 10.0))
	}

	/**
	 * Orientation gizmo handles project the camera-rotated axes with depth and draw order.
	 */
	@Test
	fun orientationGizmoHandlesProjectAxesWithDepthAndDrawOrder() {
		val camera = Camera()
		camera.rx = 0.0
		val handles = camera.orientationGizmoHandles(40.0)
		val positiveX = assertNotNull(handles.firstOrNull { handle -> handle.axis == CameraAxis.X && handle.positive })
		val negativeX = assertNotNull(handles.firstOrNull { handle -> handle.axis == CameraAxis.X && !handle.positive })
		val positiveY = assertNotNull(handles.firstOrNull { handle -> handle.axis == CameraAxis.Y && handle.positive })
		val positiveZ = assertNotNull(handles.firstOrNull { handle -> handle.axis == CameraAxis.Z && handle.positive })
		val negativeZ = assertNotNull(handles.firstOrNull { handle -> handle.axis == CameraAxis.Z && !handle.positive })

		assertEquals(40.0, positiveX.offsetX, 1e-9)
		assertEquals(0.0, positiveX.offsetY, 1e-9)
		assertEquals(-40.0, negativeX.offsetX, 1e-9)
		assertEquals(-40.0, positiveY.offsetY, 1e-9)
		assertEquals(1.0, positiveZ.depth, 1e-9)
		assertEquals(-1.0, negativeZ.depth, 1e-9)
		val order = orientationGizmoDrawOrder(handles)

		assertTrue(order.first().depth <= order.last().depth)
		assertEquals(CameraAxis.Z, order.last().axis)
		assertEquals(true, order.last().positive)
		assertTrue(orientationGizmoContains(5.0, 5.0, 40.0))
		assertTrue(!orientationGizmoContains(41.0, 0.0, 40.0))
	}

	/**
	 * Orientation hit testing prefers the nearer handle when opposite axes overlap at the center.
	 */
	@Test
	fun orientationGizmoHitPrefersTheNearHandle() {
		val camera = Camera()
		camera.rx = 0.0
		val handles = camera.orientationGizmoHandles(40.0)
		val hitX = assertNotNull(orientationGizmoHit(handles, 40.0, 0.0, 10.0))
		val hitZ = assertNotNull(orientationGizmoHit(handles, 0.0, 0.0, 10.0))

		assertEquals(CameraAxis.X, hitX.axis)
		assertEquals(true, hitX.positive)
		assertEquals(CameraAxis.Z, hitZ.axis)
		assertEquals(true, hitZ.positive)
		assertNull(orientationGizmoHit(handles, 25.0, 25.0, 5.0))
	}

	/**
	 * Axis snapping sets every Euler triple to look from the chosen axis end.
	 */
	@Test
	fun snapToAxisViewAlignsTheWorldAxisTowardTheViewer() {
		val expectations =
			listOf(
				Triple(CameraAxis.X, true, Vec3(0.0, 0.0, 1.0)),
				Triple(CameraAxis.X, false, Vec3(0.0, 0.0, 1.0)),
				Triple(CameraAxis.Y, true, Vec3(0.0, 0.0, 1.0)),
				Triple(CameraAxis.Y, false, Vec3(0.0, 0.0, 1.0)),
				Triple(CameraAxis.Z, true, Vec3(0.0, 0.0, 1.0)),
				Triple(CameraAxis.Z, false, Vec3(0.0, 0.0, 1.0)),
			)

		for ((axis, positive, expectedViewDirection) in expectations) {
			val camera = Camera()
			camera.rx = 37.0
			camera.ry = 21.0
			camera.rz = 11.0
			camera.snapToAxisView(axis, positive)
			val axisVector =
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
				} * (if (positive) 1.0 else -1.0)
			val viewDirection = camera.viewMatrix().transformDirection(axisVector)

			assertEquals(expectedViewDirection.x, viewDirection.x, 1e-9)
			assertEquals(expectedViewDirection.y, viewDirection.y, 1e-9)
			assertEquals(expectedViewDirection.z, viewDirection.z, 1e-9)
			assertEquals(0.0, camera.rz, 1e-9)
		}
	}
}