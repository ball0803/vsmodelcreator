package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportModalGestureStateTest {
	/**
	 * Builds a gesture baseline over a default cube.
	 *
	 * @return ViewportModalGesture The gesture baseline.
	 */
	private fun gesture(): ViewportModalGesture =
		ViewportModalGesture(
			kind = ModalTransformKind.Move,
			elementId = ElementId("Cube"),
			origin = ModalGestureOrigin.Keyboard,
			startElement = Element(),
			pivotWorld = Vector3(0.0, 0.0, 0.0),
			startPointer = ScreenPosition(10.0, 20.0),
		)

	/**
	 * Beginning a gesture latches it, a second begin is refused, and confirm clears the latch.
	 */
	@Test
	fun beginLatchConfirmAndSecondBeginRefusal() {
		val state = ViewportModalGestureState()
		val first = gesture()

		assertTrue(state.begin(first))
		assertEquals(first, state.active)
		assertFalse(state.begin(first))
		val confirmed = state.confirm()

		assertEquals(first, confirmed)
		assertNull(state.active)
		assertNull(state.confirm())
	}

	/**
	 * Cancelling clears the latch and returns the cancelled gesture.
	 */
	@Test
	fun cancelClearsTheActiveGesture() {
		val state = ViewportModalGestureState()
		val active = gesture()

		assertTrue(state.begin(active))
		val cancelled = state.cancel()

		assertEquals(active, cancelled)
		assertNull(state.active)
		assertNull(state.cancel())
	}

	/**
	 * Axis lock toggles the same axis off and switches to another axis.
	 */
	@Test
	fun axisLockTogglesSameAxisOffAndSwitchesAcrossAxes() {
		val state = ViewportModalGestureState()

		assertNull(state.toggleAxisConstraint(GizmoAxis.X))
		assertTrue(state.begin(gesture()))
		assertEquals(GizmoAxis.X, state.toggleAxisConstraint(GizmoAxis.X))
		assertEquals(GizmoAxis.X, state.active?.axisConstraint)
		assertNull(state.toggleAxisConstraint(GizmoAxis.X))
		assertEquals(GizmoAxis.Z, state.toggleAxisConstraint(GizmoAxis.Z))
		assertEquals(GizmoAxis.Y, state.toggleAxisConstraint(GizmoAxis.Y))
		assertEquals(GizmoAxis.Y, state.clearAxisConstraint())
		assertNull(state.active?.axisConstraint)
		assertEquals(GizmoAxis.Y, state.toggleAxisConstraint(GizmoAxis.Y))
		val confirmed = assertNotNull(state.confirm())

		assertEquals(GizmoAxis.Y, confirmed.axisConstraint)
	}

	/**
	 * Updating the active gesture preserves the axis lock and readout while moving the pointer.
	 */
	@Test
	fun updatePreservesAxisLockAndTracksPointer() {
		val state = ViewportModalGestureState()

		assertTrue(state.begin(gesture()))
		state.toggleAxisConstraint(GizmoAxis.X)
		val updated =
			state.update { current ->
				current.copy(currentPointer = ScreenPosition(40.0, 20.0), value = 2.5)
			}

		assertNotNull(updated)
		assertEquals(ScreenPosition(40.0, 20.0), updated.currentPointer)
		assertEquals(2.5, updated.value)
		assertEquals(GizmoAxis.X, updated.axisConstraint)
	}

	/**
	 * The tool state defaults to Select and clears the hovered handle when the tool changes.
	 */
	@Test
	fun toolStateDefaultsToSelectAndClearsHoverOnToolChange() {
		val toolState = ViewportToolState()

		assertEquals(ViewportTool.Select, toolState.activeTool)
		toolState.hoveredHandle = GizmoHandle.Center
		toolState.selectTool(ViewportTool.Move)
		assertEquals(ViewportTool.Move, toolState.activeTool)
		assertNull(toolState.hoveredHandle)
	}
}