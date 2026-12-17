package at.vintagestory.modelcreator.render

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CameraProjectionTest {
	/**
	 * The world origin projects to the viewport center for a forward-facing camera.
	 */
	@Test
	fun theWorldOriginProjectsToTheViewportCenter() {
		val camera = Camera(fov = 90.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = -20.0
		val projected = assertNotNull(camera.project(Vec3(0.0, 0.0, 0.0), 128, 64))

		assertEquals(64.0, projected.x, 1e-6)
		assertEquals(32.0, projected.y, 1e-6)
		assertTrue(projected.depth > -1.0 && projected.depth < 1.0)
	}

	/**
	 * A projected point's ray through the same pixel passes through the original world point.
	 */
	@Test
	fun projectionRoundTripsThroughTheScreenPointRay() {
		val camera = Camera(fov = 60.0, aspect = 4.0 / 3.0, near = 0.3, far = 1000.0)
		camera.x = 2.0
		camera.y = -1.0
		camera.z = -18.0
		camera.rx = 20.0
		camera.ry = -35.0
		camera.rz = 15.0
		val worldPoint = Vec3(3.0, 4.0, -2.0)
		val projected = assertNotNull(camera.project(worldPoint, 320, 240))
		val ray = camera.screenPointRay(projected.x, projected.y, 320, 240)
		val toPoint = (worldPoint - ray.origin).normalizedOrNull()
		val expectedDirection = assertNotNull(toPoint)

		assertTrue(ray.direction.dot(expectedDirection) > 0.999999)
	}

	/**
	 * A point behind the camera plane returns null instead of an inverted projection.
	 */
	@Test
	fun aPointBehindTheCameraProjectionReturnsNull() {
		val camera = Camera(fov = 90.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = 0.0

		assertNotNull(camera.project(Vec3(0.0, 0.0, -5.0), 64, 64))
		assertNull(camera.project(Vec3(0.0, 0.0, 5.0), 64, 64))
	}

	/**
	 * Non-positive viewport sizes and near-plane points return null.
	 */
	@Test
	fun invalidViewportSizesAndNearPlanePointsReturnNull() {
		val camera = Camera()

		assertNull(camera.project(Vec3(0.0, 0.0, 0.0), 0, 64))
		assertNull(camera.project(Vec3(0.0, 0.0, 0.0), 64, 0))
		assertNull(camera.project(Vec3(0.0, 0.0, 0.0), -1, 64))
	}

	/**
	 * Points in front of the camera but outside the viewport still project so callers can clip handles.
	 */
	@Test
	fun anOffscreenPointInFrontStillProjectsWithNegativeSignsOnBothAxesAsAppropriate() {
		val camera = Camera(fov = 90.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = -20.0
		val projected = assertNotNull(camera.project(Vec3(100.0, 0.0, -10.0), 64, 64))

		assertTrue(projected.x > 64.0)
		assertTrue(abs(projected.y - 32.0) < 1e-6)
	}

	/**
	 * Equal world offsets along camera right and up project symmetrically for a square viewport.
	 */
	@Test
	fun equalWorldOffsetsProjectSymmetricallyForASquareViewport() {
		val camera = Camera(fov = 60.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		val center = assertNotNull(camera.project(Vec3(0.0, 0.0, 0.0), 100, 100))
		val right = assertNotNull(camera.project(Vec3(1.0, 0.0, 0.0), 100, 100))
		val up = assertNotNull(camera.project(Vec3(0.0, 1.0, 0.0), 100, 100))

		assertEquals(right.x - center.x, center.y - up.y, 1e-6)
	}
}