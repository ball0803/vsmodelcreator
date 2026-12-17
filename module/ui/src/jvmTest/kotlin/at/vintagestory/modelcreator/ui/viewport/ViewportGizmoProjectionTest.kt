package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.edit.TransformAxis
import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.Mat4
import at.vintagestory.modelcreator.render.Vec3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportGizmoProjectionTest {
	/**
	 * A pivot in front of the camera builds axis handles, rings, and screen-space hit targets.
	 */
	@Test
	fun aPivotInFrontOfTheCameraBuildsAxesRingsAndHitTargets() {
		val camera = Camera(fov = 60.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = -20.0
		val projection = assertNotNull(buildViewportGizmoProjection(camera, 200, 200, Vec3(0.0, 0.0, 0.0), Mat4.identity()))
		val layout = projection.layout
		val xAxis = assertNotNull(layout.axes[GizmoAxis.X])
		val xMidpoint =
			ScreenPosition(
				(layout.pivot.x + xAxis.tip.x) / 2.0,
				(layout.pivot.y + xAxis.tip.y) / 2.0,
			)

		assertEquals(100.0, layout.pivot.x, 1e-6)
		assertEquals(100.0, layout.pivot.y, 1e-6)
		assertTrue(xAxis.tip.x > layout.pivot.x)
		assertEquals(layout.pivot.y, xAxis.tip.y, 1e-6)
		assertEquals(GizmoHandle.Axis(GizmoAxis.X), hitTestGizmo(layout, ViewportTool.Move, xMidpoint, hitRadiusPx = 3.0))

		for (axis in GizmoAxis.entries) {
			assertTrue(layout.axes.containsKey(axis))
			assertTrue(layout.rings[axis].orEmpty().size >= GIZMO_RING_SEGMENTS)
		}
	}

	/**
	 * A pivot behind the camera returns no projection.
	 */
	@Test
	fun aPivotBehindTheCameraReturnsNoProjection() {
		val camera = Camera(fov = 60.0, aspect = 1.0, near = 0.3, far = 1000.0)
		camera.rx = 0.0
		camera.z = 0.0

		assertNull(buildViewportGizmoProjection(camera, 200, 200, Vec3(0.0, 0.0, 5.0), Mat4.identity()))
	}

	/**
	 * Converting a world axis into parent space maps back to the same world direction through the parent transform.
	 */
	@Test
	fun parentSpaceAxisVectorConvertsBackToTheWorldAxisThroughTheParentTransform() {
		val parentTransform = Mat4.identity().rotateYDegrees(90.0).rotateXDegrees(30.0)
		val localAxis = parentSpaceAxisVector(GizmoAxis.Z, parentTransform)
		val worldAxis = parentTransform.transformDirection(Vec3(localAxis.x, localAxis.y, localAxis.z))

		assertEquals(0.0, worldAxis.x, 1e-6)
		assertEquals(0.0, worldAxis.y, 1e-6)
		assertEquals(1.0, worldAxis.z, 1e-6)
	}

	/**
	 * The parent scale axis picks the dominant local axis for a rotated parent transform.
	 */
	@Test
	fun parentScaleAxisPicksTheDominantLocalAxis() {
		val parentTransform = Mat4.identity().rotateZDegrees(90.0)

		assertEquals(
			TransformAxis.Y,
			parentScaleAxis(GizmoAxis.X, parentTransform),
		)
	}
}