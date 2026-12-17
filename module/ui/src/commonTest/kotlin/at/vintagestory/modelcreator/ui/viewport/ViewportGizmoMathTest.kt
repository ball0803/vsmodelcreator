package at.vintagestory.modelcreator.ui.viewport

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportGizmoMathTest {
	/**
	 * Builds a synthetic gizmo layout centered at 100,100 for pure hit-test and drag tests.
	 *
	 * @return GizmoLayout The test layout.
	 */
	private fun testLayout(): GizmoLayout {
		val pivot = ScreenPosition(100.0, 100.0)
		val axes =
			linkedMapOf(
				GizmoAxis.X to GizmoAxisScreen(GizmoAxis.X, ScreenPosition(180.0, 100.0), ScreenPosition(50.0, 0.0), ScreenPosition(1.0, 0.0)),
				GizmoAxis.Y to GizmoAxisScreen(GizmoAxis.Y, ScreenPosition(100.0, 20.0), ScreenPosition(0.0, -50.0), ScreenPosition(0.0, -1.0)),
				GizmoAxis.Z to GizmoAxisScreen(GizmoAxis.Z, ScreenPosition(42.0, 158.0), ScreenPosition(20.0, 20.0), ScreenPosition(0.707, 0.707)),
			)
		val rings =
			linkedMapOf(
				GizmoAxis.X to ringAt(pivot, 40.0, 0),
				GizmoAxis.Y to ringAt(pivot, 50.0, 1),
				GizmoAxis.Z to ringAt(pivot, 60.0, 2),
			)

		return GizmoLayout(pivot, axes, rings)
	}

	/**
	 * Samples a circular ring whose radius identifies the axis in the synthetic layout.
	 *
	 * @param ScreenPosition pivot The ring center.
	 * @param Double radius The ring radius.
	 * @param Int seed A phase offset so overlapping rings can be told apart.
	 * @return List<ScreenPosition> The sampled ring.
	 */
	private fun ringAt(pivot: ScreenPosition, radius: Double, seed: Int): List<ScreenPosition> =
		(0..GIZMO_RING_SEGMENTS).map { segmentIndex ->
			val angle = 2.0 * PI * segmentIndex / GIZMO_RING_SEGMENTS + seed * 0.1

			ScreenPosition(pivot.x + cos(angle) * radius, pivot.y + sin(angle) * radius)
		}

	/**
	 * Move handles hit their axis segments and the center handle wins inside the center box.
	 */
	@Test
	fun moveHandlesHitAxisSegmentsAndTheCenterHandle() {
		val layout = testLayout()

		assertEquals(GizmoHandle.Axis(GizmoAxis.X), hitTestGizmo(layout, ViewportTool.Move, ScreenPosition(140.0, 103.0)))
		assertEquals(GizmoHandle.Axis(GizmoAxis.Y), hitTestGizmo(layout, ViewportTool.Move, ScreenPosition(98.0, 50.0)))
		assertEquals(GizmoHandle.Center, hitTestGizmo(layout, ViewportTool.Move, ScreenPosition(102.0, 101.0)))
		assertNull(hitTestGizmo(layout, ViewportTool.Move, ScreenPosition(250.0, 250.0)))
		assertNull(hitTestGizmo(layout, ViewportTool.Select, ScreenPosition(140.0, 100.0)))
	}

	/**
	 * Rotate handles hit their projected ring polylines rather than the axis segments.
	 */
	@Test
	fun rotateHandlesHitTheProjectedRings() {
		val layout = testLayout()
		val xRingPoint = layout.rings.getValue(GizmoAxis.X)[0]

		assertEquals(
			GizmoHandle.Axis(GizmoAxis.X),
			hitTestGizmo(layout, ViewportTool.Rotate, ScreenPosition(xRingPoint.x + 1.0, xRingPoint.y - 1.0), hitRadiusPx = 4.0),
		)
		assertNull(hitTestGizmo(layout, ViewportTool.Rotate, layout.pivot))
	}

	/**
	 * Scale handles share the move axis segment hit test and the center uniform handle.
	 */
	@Test
	fun scaleHandlesHitAxisSegmentsAndTheCenterHandle() {
		val layout = testLayout()

		assertEquals(GizmoHandle.Axis(GizmoAxis.X), hitTestGizmo(layout, ViewportTool.Scale, ScreenPosition(175.0, 100.0)))
		assertEquals(GizmoHandle.Center, hitTestGizmo(layout, ViewportTool.Scale, ScreenPosition(100.0, 100.0)))
	}

	/**
	 * Axis drag projection converts a screen drag into world units along the projected axis.
	 */
	@Test
	fun axisDragProjectionConvertsScreenDragIntoWorldUnits() {
		assertEquals(1.0, axisDragUnits(ScreenPosition(0.0, 0.0), ScreenPosition(50.0, 0.0), ScreenPosition(50.0, 0.0)), 1e-9)
		assertEquals(0.5, axisDragUnits(ScreenPosition(10.0, 10.0), ScreenPosition(20.0, 35.0), ScreenPosition(0.0, 50.0)), 1e-9)
		assertEquals(0.0, axisDragUnits(ScreenPosition(0.0, 0.0), ScreenPosition(50.0, 50.0), ScreenPosition(0.0, 0.0)))
	}

	/**
	 * Screen angle deltas wrap into the half-turn range and preserve sign.
	 */
	@Test
	fun screenAngleDeltasWrapAndPreserveSign() {
		val pivot = ScreenPosition(0.0, 0.0)

		assertEquals(90.0, screenAngleDeltaDegrees(pivot, ScreenPosition(10.0, 0.0), ScreenPosition(0.0, 10.0)), 1e-6)
		assertEquals(-90.0, screenAngleDeltaDegrees(pivot, ScreenPosition(10.0, 0.0), ScreenPosition(0.0, -10.0)), 1e-6)
		assertEquals(179.0, normalizeAngleDegrees(539.0), 1e-6)
		assertEquals(-179.0, normalizeAngleDegrees(-539.0), 1e-6)
	}

	/**
	 * Uniform scaling uses the radial distance ratio and falls back near the pivot.
	 */
	@Test
	fun uniformScaleFactorUsesRadialRatioWithNearPivotFallback() {
		val pivot = ScreenPosition(100.0, 100.0)

		assertEquals(2.0, uniformScaleFactor(pivot, ScreenPosition(110.0, 100.0), ScreenPosition(120.0, 100.0)), 1e-9)
		assertEquals(0.5, uniformScaleFactor(pivot, ScreenPosition(120.0, 100.0), ScreenPosition(110.0, 100.0)), 1e-9)
		assertEquals(1.5, uniformScaleFactor(pivot, ScreenPosition(101.0, 100.0), ScreenPosition(151.0, 100.0)), 1e-9)
	}

	/**
	 * Fine and snap modifiers scale and round move, rotate, and scale values.
	 */
	@Test
	fun fineAndSnapModifiersAdjustTransformValues() {
		assertEquals(1.0, applyMoveModifiers(1.24, fine = false, snap = true), 1e-9)
		assertEquals(0.126, applyMoveModifiers(1.26, fine = true, snap = false), 1e-9)
		assertEquals(15.0, applyRotationModifiers(22.0, fine = false, snap = true), 1e-9)
		assertEquals(30.0, applyRotationModifiers(23.0, fine = false, snap = true), 1e-9)
		assertEquals(-15.0, applyRotationModifiers(-20.0, fine = false, snap = true), 1e-9)
		assertEquals(1.25, applyScaleModifiers(1.26, 10.0, fine = false, snap = true), 1e-9)
		assertEquals(1.026, applyScaleModifiers(1.26, 10.0, fine = true, snap = false), 1e-9)
	}

	/**
	 * Free view drag rotation converts pixel travel at the fixed degrees-per-pixel rate.
	 */
	@Test
	fun viewDragRotationScalesPointerTravel() {
		val rotation = viewDragRotation(40.0, -20.0)

		assertEquals(20.0, rotation.yawDegrees, 1e-9)
		assertEquals(-10.0, rotation.pitchDegrees, 1e-9)
	}

	/**
	 * The click threshold reports movement only after the configured pixel travel.
	 */
	@Test
	fun clickThresholdDetectsDraggedPointers() {
		val start = ScreenPosition(10.0, 10.0)

		assertFalse(exceededClickThreshold(start, ScreenPosition(12.0, 12.0)))
		assertTrue(exceededClickThreshold(start, ScreenPosition(20.0, 10.0)))
	}
}