package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.ui.unit.IntSize
import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.CameraAxis
import at.vintagestory.modelcreator.render.CameraSnapshot
import at.vintagestory.modelcreator.render.OrientationGizmoHandle
import at.vintagestory.modelcreator.render.orientationGizmoHit
import kotlin.math.hypot

/** The active camera navigation drag mode owned by the pointer loop. */
internal enum class NavigationDragMode {
	/** MMB orbit drag. */
	Orbit,

	/** Shift+MMB pan drag. */
	Pan,

	/** Ctrl+MMB multiplicative zoom drag. */
	Zoom,

	/** Shift+Ctrl+MMB extended dolly drag. */
	Dolly,

	/** LMB drag or click on the orientation indicator. */
	Orientation,
}

/**
 * Shared pointer/keyboard state for camera navigation drags, zoom-region drags, and box-selection drags.
 */
internal class ViewportNavigationDragState {
	/** The active navigation drag mode, or null when no camera navigation drag runs. */
	var dragMode: NavigationDragMode? = null

	/** The camera snapshot captured at the start of the active navigation drag. */
	var snapshot: CameraSnapshot? = null

	/** The pointer position at the start of the active navigation drag. */
	var startPointer: ScreenPosition? = null

	/** The orientation handle clicked when a navigation drag began, or null. */
	var candidateAxis: OrientationGizmoHandle? = null

	/** Whether the active orientation drag moved past the click threshold. */
	var moved: Boolean = false

	/** Whether a zoom-region drag rectangle is in flight. */
	var zoomDragActive: Boolean = false

	/** Whether the zoom-region drag applies the inverse (MMB zoom-out) zoom. */
	var zoomDragInverse: Boolean = false

	/** The start pointer of the active zoom-region drag. */
	var zoomDragStartPointer: ScreenPosition? = null

	/** Whether a Select-tool marquee drag is in flight. */
	var boxDragActive: Boolean = false

	/** How the active marquee combines with the selection. */
	var boxDragMode: BoxSelectionMode = BoxSelectionMode.Replace

	/** The start pointer of the active marquee drag. */
	var boxDragStartPointer: ScreenPosition? = null

	/**
	 * Clears the active navigation drag fields without touching camera state.
	 */
	fun clearNavigationDrag() {
		dragMode = null
		snapshot = null
		startPointer = null
		candidateAxis = null
		moved = false
	}

	/**
	 * Cancels the active navigation drag and restores the camera snapshot captured at drag start.
	 *
	 * @param Camera camera The camera to restore.
	 * @return Boolean True when a navigation drag was active.
	 */
	fun cancelNavigationDrag(camera: Camera): Boolean {
		val hadDrag = dragMode != null
		val startSnapshot = snapshot

		if (startSnapshot != null) {
			camera.restore(startSnapshot)
		}

		clearNavigationDrag()

		return hadDrag
	}

	/**
	 * Clears the active zoom-region drag fields without changing the armed flag.
	 */
	fun clearZoomDrag() {
		zoomDragActive = false
		zoomDragInverse = false
		zoomDragStartPointer = null
	}

	/**
	 * Clears the active box-selection drag fields.
	 */
	fun clearBoxDrag() {
		boxDragActive = false
		boxDragMode = BoxSelectionMode.Replace
		boxDragStartPointer = null
	}
}

/**
 * Computes the orientation indicator center in viewport pixels.
 *
 * @param IntSize viewportSize The viewport size in pixels.
 * @param Double radiusPx The indicator radius in pixels.
 * @param Double marginPx The cluster margin from the viewport edges in pixels.
 * @return ScreenPosition The indicator center.
 */
internal fun navigationGizmoCenter(viewportSize: IntSize, radiusPx: Double, marginPx: Double): ScreenPosition =
	ScreenPosition(
		x = viewportSize.width - marginPx - radiusPx,
		y = marginPx + radiusPx,
	)

/**
 * Computes the pointer offset from the orientation indicator center.
 *
 * @param ScreenPosition pointer The pointer position in viewport pixels.
 * @param ScreenPosition center The indicator center in viewport pixels.
 * @return ScreenPosition The offset from the center.
 */
internal fun navigationGizmoOffset(pointer: ScreenPosition, center: ScreenPosition): ScreenPosition =
	ScreenPosition(pointer.x - center.x, pointer.y - center.y)

/**
 * Reports whether a pointer offset lies inside the orientation indicator drag region.
 *
 * @param ScreenPosition offset The pointer offset from the indicator center.
 * @param Double radiusPx The indicator radius in pixels.
 * @param Double hitSlop Extra pixels around the radius accepted for starting a drag.
 * @return Boolean True when the pointer is inside the indicator region.
 */
internal fun navigationGizmoContainsOffset(offset: ScreenPosition, radiusPx: Double, hitSlop: Double = NAVIGATION_GIZMO_HIT_SLOP_PX): Boolean =
	hypot(offset.x, offset.y) <= radiusPx + hitSlop

/**
 * Hit-tests the projected orientation handles at a pointer position.
 *
 * @param List<OrientationGizmoHandle> handles The projected handles.
 * @param ScreenPosition offset The pointer offset from the indicator center.
 * @param Double hitRadius The handle hit radius in pixels.
 * @return OrientationGizmoHandle? The hit handle, or null.
 */
internal fun navigationGizmoHit(
	handles: List<OrientationGizmoHandle>,
	offset: ScreenPosition,
	hitRadius: Double = NAVIGATION_AXIS_HIT_RADIUS_PX,
): OrientationGizmoHandle? = orientationGizmoHit(handles, offset.x, offset.y, hitRadius)

/**
 * Returns the stable hover/drag key of an orientation handle.
 *
 * @param OrientationGizmoHandle handle The handle.
 * @return String The stable key such as `X+`.
 */
internal fun navigationHandleKey(handle: OrientationGizmoHandle): String =
	"${handle.axis.key}${if (handle.positive) "+" else "-"}"

/**
 * Converts render orientation handles into the common visual overlay model.
 *
 * @param List<OrientationGizmoHandle> handles The projected render handles.
 * @return List<NavigationHandleVisual> The visual handles for the overlay.
 */
internal fun navigationHandleVisuals(handles: List<OrientationGizmoHandle>): List<NavigationHandleVisual> =
	handles.map { handle ->
		NavigationHandleVisual(
			axis =
				when (handle.axis) {
					CameraAxis.X -> {
						NavigationAxis.X
					}

					CameraAxis.Y -> {
						NavigationAxis.Y
					}

					CameraAxis.Z -> {
						NavigationAxis.Z
					}
				},
			positive = handle.positive,
			offsetX = handle.offsetX,
			offsetY = handle.offsetY,
			depth = handle.depth,
			label = handle.axis.name,
		)
	}