package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3

/** The transform operation performed by an active viewport gesture. */
enum class ModalTransformKind {
	/** Translate the element. */
	Move,

	/** Rotate the element around its rotation origin. */
	Rotate,

	/** Scale the element around its rotation origin. */
	Scale,
}

/**
 * How an active gesture was started.
 */
sealed interface ModalGestureOrigin {
	/** Started from a keyboard shortcut (G, R, or S) in modal transform mode. */
	data object Keyboard : ModalGestureOrigin

	/**
	 * Started by pressing a gizmo handle under the pointer.
	 *
	 * @property GizmoHandle handle The grabbed handle.
	 */
	data class HandleDrag(val handle: GizmoHandle) : ModalGestureOrigin
}

/**
 * The frozen baseline and live pointer readout of one active viewport transform gesture.
 *
 * The baseline element and world pivot are captured once at gesture begin; every live update computes
 * from them so cancel restores the exact starting state and rotations/scales stay stable over long drags.
 *
 * @property ModalTransformKind kind The transform operation.
 * @property ElementId elementId The transformed element id.
 * @property ModalGestureOrigin origin How the gesture started.
 * @property Element startElement The element snapshot at gesture begin.
 * @property Vector3 pivotWorld The element rotation origin in world space at gesture begin.
 * @property ScreenPosition startPointer The pointer position where the gesture began.
 * @property ScreenPosition currentPointer The latest pointer position.
 * @property GizmoAxis? axisConstraint The modal axis lock, or null for free movement or uniform scaling.
 * @property Double value The primary readout value: world units for move, degrees for rotate, or factor for scale.
 * @property Double secondaryValue The secondary rotation readout in degrees for free modal rotation.
 */
data class ViewportModalGesture(
	val kind: ModalTransformKind,
	val elementId: ElementId,
	val origin: ModalGestureOrigin,
	val startElement: Element,
	val pivotWorld: Vector3,
	val startPointer: ScreenPosition,
	val currentPointer: ScreenPosition = startPointer,
	val axisConstraint: GizmoAxis? = null,
	val value: Double = 0.0,
	val secondaryValue: Double = 0.0,
)

/**
 * Observes the one active modal or handle-drag gesture and its axis lock lifecycle.
 */
class ViewportModalGestureState {
	/** The active gesture, or null when the viewport is idle. */
	var active: ViewportModalGesture? by mutableStateOf(null)
		private set

	/**
	 * Begins a gesture when none is active.
	 *
	 * @param ViewportModalGesture gesture The gesture baseline to latch.
	 * @return Boolean True when the gesture was accepted.
	 */
	fun begin(gesture: ViewportModalGesture): Boolean {
		if (active != null) {
			return false
		}

		active = gesture

		return true
	}

	/**
	 * Replaces the active gesture through a pure update while one is latched.
	 *
	 * @param Function transform Produces the updated gesture from the current one.
	 * @return ViewportModalGesture? The updated gesture, or null when idle.
	 */
	fun update(transform: (ViewportModalGesture) -> ViewportModalGesture): ViewportModalGesture? {
		val current = active ?: return null
		val updated = transform(current)

		active = updated

		return updated
	}

	/**
	 * Toggles the modal axis constraint: pressing the same axis again clears the lock, and pressing another
	 * axis switches to it.  A no-op when no gesture is active.
	 *
	 * @param GizmoAxis axis The axis whose lock to toggle.
	 * @return GizmoAxis? The new constraint, or null when released or idle.
	 */
	fun toggleAxisConstraint(axis: GizmoAxis): GizmoAxis? {
		val current = active ?: return null
		val nextConstraint = if (current.axisConstraint == axis) null else axis

		active = current.copy(axisConstraint = nextConstraint)

		return nextConstraint
	}

	/**
	 * Clears the axis lock without ending the gesture.
	 *
	 * @return GizmoAxis? The constraint that was cleared, or null when none was set.
	 */
	fun clearAxisConstraint(): GizmoAxis? {
		val current = active ?: return null
		val cleared = current.axisConstraint

		if (cleared != null) {
			active = current.copy(axisConstraint = null)
		}

		return cleared
	}

	/**
	 * Confirms the active gesture and clears the latch.
	 *
	 * @return ViewportModalGesture? The confirmed gesture, or null when idle.
	 */
	fun confirm(): ViewportModalGesture? {
		val confirmed = active

		active = null

		return confirmed
	}

	/**
	 * Cancels the active gesture and clears the latch.
	 *
	 * @return ViewportModalGesture? The cancelled gesture, or null when idle.
	 */
	fun cancel(): ViewportModalGesture? {
		val cancelled = active

		active = null

		return cancelled
	}
}