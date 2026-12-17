package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.edit.AxisRotation
import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.ModelMeshBuilder
import at.vintagestory.modelcreator.render.Vec3
import at.vintagestory.modelcreator.render.worldFrameOf
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.shell.AppState
import kotlin.math.max
import kotlin.math.sqrt

/** The minimum pointer movement in pixels before a press counts as a drag instead of a click. */
const val VIEWPORT_CLICK_THRESHOLD_PX: Double = 4.0

/**
 * Returns the viewport tool that displays a transform kind's gizmo.
 *
 * @param ModalTransformKind kind The transform operation.
 * @return ViewportTool The matching tool.
 */
fun toolForTransformKind(kind: ModalTransformKind): ViewportTool =
	when (kind) {
		ModalTransformKind.Move -> {
			ViewportTool.Move
		}

		ModalTransformKind.Rotate -> {
			ViewportTool.Rotate
		}

		ModalTransformKind.Scale -> {
			ViewportTool.Scale
		}
	}

/**
 * Resolves the transform kind for an active gizmo tool.
 *
 * @param ViewportTool tool The active tool.
 * @return ModalTransformKind? The transform kind, or null for the Select tool.
 */
fun transformKindForTool(tool: ViewportTool): ModalTransformKind? =
	when (tool) {
		ViewportTool.Select -> {
			null
		}

		ViewportTool.Move -> {
			ModalTransformKind.Move
		}

		ViewportTool.Rotate -> {
			ModalTransformKind.Rotate
		}

		ViewportTool.Scale -> {
			ModalTransformKind.Scale
		}

		ViewportTool.Hand -> {
			null
		}
	}

/**
 * Hit-tests the active gizmo under a pointer position.
 *
 * @param AppState appState The shell state holding the selected element.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param ViewportToolState toolState The active tool state.
 * @param ScreenPosition pointer The pointer position in viewport pixels.
 * @return GizmoHandle? The hit handle, or null when the tool is Select, no element is selected, or nothing is hit.
 */
fun handleAtViewportPointer(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	toolState: ViewportToolState,
	pointer: ScreenPosition,
): GizmoHandle? {
	val tool = toolState.activeTool

	if (transformKindForTool(tool) == null || viewportWidth <= 0 || viewportHeight <= 0) {
		return null
	}

	val projection = selectedElementGizmoProjection(appState, camera, viewportWidth, viewportHeight) ?: return null

	return hitTestGizmo(projection.layout, tool, pointer)
}

/**
 * Begins a transform gesture on the selected element from a keyboard shortcut or a handle press.
 *
 * @param AppState appState The shell state holding the session.
 * @param ViewportToolState toolState The viewport tool state receiving the gesture latch.
 * @param ModalTransformKind kind The transform operation.
 * @param ModalGestureOrigin origin How the gesture started.
 * @param ScreenPosition pointer The gesture-start pointer position in viewport pixels.
 * @return Boolean True when a selected element exists and the gesture opened.
 */
fun beginViewportTransformGesture(
	appState: AppState,
	toolState: ViewportToolState,
	kind: ModalTransformKind,
	origin: ModalGestureOrigin,
	pointer: ScreenPosition,
): Boolean {
	if (toolState.gesture.active != null) {
		return false
	}

	val session = appState.session
	val selectedElementId = session.selection.selectedElementId ?: return false
	val selectedElement = session.document.findElement(selectedElementId) ?: return false
	val frame = ModelMeshBuilder.worldFrameOf(session.document.rootElements, selectedElementId) ?: return false
	val pivotWorld = frame.parentTransform.transformPoint(Vec3(selectedElement.originX, selectedElement.originY, selectedElement.originZ))

	if (!session.beginTransformGesture()) {
		return false
	}

	val gesture =
		ViewportModalGesture(
			kind = kind,
			elementId = selectedElementId,
			origin = origin,
			startElement = selectedElement,
			pivotWorld = Vector3(pivotWorld.x, pivotWorld.y, pivotWorld.z),
			startPointer = pointer,
		)
	val latched = toolState.gesture.begin(gesture)

	if (!latched) {
		session.endTransformGesture(commit = false)

		return false
	}

	toolState.selectTool(toolForTransformKind(kind))

	return true
}

/**
 * Starts a keyboard-driven modal transform gesture at the last known pointer or the viewport center.
 *
 * @param AppState appState The shell state holding the session.
 * @param ViewportToolState toolState The viewport tool state.
 * @param ModalTransformKind kind The transform operation.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @return Boolean True when a selected element exists and the gesture opened.
 */
fun beginKeyboardViewportGesture(
	appState: AppState,
	toolState: ViewportToolState,
	kind: ModalTransformKind,
	viewportWidth: Int,
	viewportHeight: Int,
): Boolean {
	val pointer =
		toolState.lastPointer ?: ScreenPosition(
			viewportWidth.toDouble() / 2.0,
			viewportHeight.toDouble() / 2.0,
		)

	return beginViewportTransformGesture(
		appState = appState,
		toolState = toolState,
		kind = kind,
		origin = ModalGestureOrigin.Keyboard,
		pointer = pointer,
	)
}

/**
 * Starts a handle-drag gesture for the active transform tool.
 *
 * @param AppState appState The shell state holding the session.
 * @param ViewportToolState toolState The viewport tool state.
 * @param GizmoHandle handle The grabbed handle.
 * @param ScreenPosition pointer The press pointer position in viewport pixels.
 * @return Boolean True when the gesture opened.
 */
fun beginHandleViewportGesture(
	appState: AppState,
	toolState: ViewportToolState,
	handle: GizmoHandle,
	pointer: ScreenPosition,
): Boolean {
	val kind = transformKindForTool(toolState.activeTool) ?: return false

	return beginViewportTransformGesture(
		appState = appState,
		toolState = toolState,
		kind = kind,
		origin = ModalGestureOrigin.HandleDrag(handle),
		pointer = pointer,
	)
}

/**
 * Applies the active gesture at the supplied pointer, recomputing from the gesture's frozen baseline.
 *
 * @param AppState appState The shell state holding the session.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param ViewportToolState toolState The viewport tool state holding the active gesture.
 * @param ScreenPosition pointer The current pointer position in viewport pixels.
 * @param Boolean fine True while Shift is held for fine precision.
 * @param Boolean snap True while Ctrl is held for snapping.
 */
fun driveViewportTransformGesture(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	toolState: ViewportToolState,
	pointer: ScreenPosition,
	fine: Boolean,
	snap: Boolean,
) {
	val gesture = toolState.gesture.active ?: return

	if (viewportWidth <= 0 || viewportHeight <= 0) {
		return
	}

	val projection = gestureGizmoProjection(appState, camera, viewportWidth, viewportHeight, gesture) ?: return
	val effectiveAxis = ViewportToolStrings.effectiveGestureAxis(gesture)
	val startPointer = gesture.startPointer
	val startElement = gesture.startElement
	val session = appState.session
	var primaryValue = 0.0
	var secondaryValue = 0.0

	when (gesture.kind) {
		ModalTransformKind.Move -> {
			val worldDelta = Vec3(0.0, 0.0, 0.0)
			val moved =
				if (effectiveAxis != null) {
					val axisScreen = projection.layout.axes[effectiveAxis]
					val rawUnits =
						if (axisScreen != null) {
							axisDragUnits(startPointer, pointer, axisScreen.dragVector)
						} else {
							0.0
						}
					val adjustedUnits = applyMoveModifiers(rawUnits, fine, snap)

					axisWorldVector(effectiveAxis) * adjustedUnits
				} else {
					val rightUnits = applyMoveModifiers(axisDragUnits(startPointer, pointer, projection.cameraRightProjection), fine, snap)
					val upUnits = applyMoveModifiers(axisDragUnits(startPointer, pointer, projection.cameraUpProjection), fine, snap)

					projection.cameraRightWorld * rightUnits + projection.cameraUpWorld * upUnits
				}
			val parentDelta = worldDirectionToParentSpace(projection.parentTransform, moved)
			val localDelta = Vector3(parentDelta.x, parentDelta.y, parentDelta.z)

			session.translateTransformGesture(localDelta)
			primaryValue =
				if (effectiveAxis != null) {
					adjustedScalarAlongAxis(startPointer, pointer, projection, effectiveAxis, fine, snap)
				} else {
					sqrt(moved.x * moved.x + moved.y * moved.y + moved.z * moved.z)
				}
		}

		ModalTransformKind.Rotate -> {
			if (effectiveAxis != null) {
				val screenDelta = screenAngleDeltaDegrees(projection.layout.pivot, startPointer, pointer)
				val sign = projection.rotationSigns[effectiveAxis] ?: 1.0
				val adjustedDegrees = applyRotationModifiers(screenDelta * sign, fine, snap)
				val parentAxis = parentSpaceAxisVector(effectiveAxis, projection.parentTransform)

				session.rotateTransformGesture(
					listOf(AxisRotation(parentAxis.x, parentAxis.y, parentAxis.z, adjustedDegrees)),
				)
				primaryValue = adjustedDegrees
			} else {
				val dragX = pointer.x - startPointer.x
				val dragY = pointer.y - startPointer.y
				val rotation = viewDragRotation(dragX, dragY)
				val yawDegrees = applyRotationModifiers(rotation.yawDegrees, fine, snap)
				val pitchDegrees = applyRotationModifiers(rotation.pitchDegrees, fine, snap)
				val yawAxis = parentSpaceAxisVector(GizmoAxis.Y, projection.parentTransform)
				val pitchAxis = parentSpaceAxisVector(GizmoAxis.X, projection.parentTransform)

				session.rotateTransformGesture(
					listOf(
						AxisRotation(pitchAxis.x, pitchAxis.y, pitchAxis.z, pitchDegrees),
						AxisRotation(yawAxis.x, yawAxis.y, yawAxis.z, yawDegrees),
					),
				)
				primaryValue = yawDegrees
				secondaryValue = pitchDegrees
			}
		}

		ModalTransformKind.Scale -> {
			if (effectiveAxis != null) {
				val axisScreen = projection.layout.axes[effectiveAxis]
				val rawUnits =
					if (axisScreen != null) {
						axisDragUnits(startPointer, pointer, axisScreen.dragVector)
					} else {
						0.0
					}
				val scaleAxis = parentScaleAxis(effectiveAxis, projection.parentTransform)
				val referenceSize = elementExtentAlong(startElement, scaleAxis).coerceAtLeast(0.01)
				val rawFactor = 1.0 + rawUnits / referenceSize
				val adjustedFactor = applyScaleModifiers(rawFactor, referenceSize, fine, snap)

				session.scaleTransformGesture(scaleAxis, adjustedFactor)
				primaryValue = adjustedFactor
			} else {
				val rawFactor = uniformScaleFactor(projection.layout.pivot, startPointer, pointer)
				val referenceSize = max(max(startElement.width, startElement.height), startElement.depth).coerceAtLeast(0.01)
				val adjustedFactor = applyScaleModifiers(rawFactor, referenceSize, fine, snap)

				session.scaleTransformGesture(adjustedFactor)
				primaryValue = adjustedFactor
			}
		}
	}

	toolState.gesture.update { current ->
		current.copy(
			currentPointer = pointer,
			value = primaryValue,
			secondaryValue = secondaryValue,
		)
	}
}

/**
 * Reads the modifier-adjusted world scalar along one axis for the HUD readout.
 *
 * @param ScreenPosition startPointer The drag-start pointer.
 * @param ScreenPosition pointer The current pointer.
 * @param ViewportGizmoProjection projection The gesture projection.
 * @param GizmoAxis axis The constrained axis.
 * @param Boolean fine True while Shift is held.
 * @param Boolean snap True while Ctrl is held.
 * @return Double The adjusted world-unit move or scale readout.
 */
private fun adjustedScalarAlongAxis(
	startPointer: ScreenPosition,
	pointer: ScreenPosition,
	projection: ViewportGizmoProjection,
	axis: GizmoAxis,
	fine: Boolean,
	snap: Boolean,
): Double {
	val axisScreen = projection.layout.axes[axis] ?: return 0.0

	return applyMoveModifiers(axisDragUnits(startPointer, pointer, axisScreen.dragVector), fine, snap)
}

/**
 * Confirms the active viewport gesture and records its single undo step.
 *
 * @param AppState appState The shell state holding the session.
 * @param ViewportToolState toolState The viewport tool state holding the gesture.
 */
fun confirmViewportTransformGesture(appState: AppState, toolState: ViewportToolState) {
	if (toolState.gesture.active == null) {
		return
	}

	appState.session.endTransformGesture(commit = true)
	toolState.gesture.confirm()
}

/**
 * Cancels the active viewport gesture and restores the exact pre-gesture document.
 *
 * @param AppState appState The shell state holding the session.
 * @param ViewportToolState toolState The viewport tool state holding the gesture.
 */
fun cancelViewportTransformGesture(appState: AppState, toolState: ViewportToolState) {
	if (toolState.gesture.active == null) {
		return
	}

	appState.session.endTransformGesture(commit = false)
	toolState.gesture.cancel()
}

/**
 * Toggles the modal axis lock and re-drives the active gesture at its current pointer.
 *
 * Only keyboard-started modal gestures use an axis lock; a handle drag keeps the axis of the handle it
 * grabbed.
 *
 * @param AppState appState The shell state holding the session.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param ViewportToolState toolState The viewport tool state.
 * @param GizmoAxis axis The axis key pressed.
 * @return Boolean True when the gesture consumed the axis lock key.
 */
fun toggleViewportTransformAxis(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	toolState: ViewportToolState,
	axis: GizmoAxis,
): Boolean {
	val gesture = toolState.gesture.active ?: return false

	if (gesture.origin !is ModalGestureOrigin.Keyboard) {
		return false
	}

	toolState.gesture.toggleAxisConstraint(axis)
	driveViewportTransformGesture(
		appState = appState,
		camera = camera,
		viewportWidth = viewportWidth,
		viewportHeight = viewportHeight,
		toolState = toolState,
		pointer = gesture.currentPointer,
		fine = toolState.fineModifier,
		snap = toolState.snapModifier,
	)

	return true
}

/**
 * Builds the immutable overlay model the gizmo canvas draws from the session and tool state.
 *
 * @param AppState appState The shell state holding the selected element.
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param ViewportToolState toolState The current tool and gesture state.
 * @return GizmoOverlayModel? The overlay model, or null when there is nothing to draw.
 */
fun buildViewportGizmoOverlayModel(
	appState: AppState,
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	toolState: ViewportToolState,
): GizmoOverlayModel? {
	if (viewportWidth <= 0 || viewportHeight <= 0) {
		return null
	}

	val activeGesture = toolState.gesture.active

	if (activeGesture != null) {
		val projection = gestureGizmoProjection(appState, camera, viewportWidth, viewportHeight, activeGesture) ?: return null
		val activeHandle =
			when (val origin = activeGesture.origin) {
				is ModalGestureOrigin.HandleDrag -> {
					origin.handle
				}

				ModalGestureOrigin.Keyboard -> {
					null
				}
			}

		return GizmoOverlayModel(
			layout = projection.layout,
			tool = toolForTransformKind(activeGesture.kind),
			hoveredHandle = null,
			activeHandle = activeHandle,
			constraintAxis = ViewportToolStrings.effectiveGestureAxis(activeGesture),
			dragPointer = activeGesture.currentPointer,
		)
	}

	val activeTool = toolState.activeTool

	if (transformKindForTool(activeTool) == null) {
		return null
	}

	val projection = selectedElementGizmoProjection(appState, camera, viewportWidth, viewportHeight) ?: return null

	return GizmoOverlayModel(
		layout = projection.layout,
		tool = activeTool,
		hoveredHandle = toolState.hoveredHandle,
		activeHandle = null,
		constraintAxis = null,
		dragPointer = null,
	)
}

/**
 * Computes the status label for the active gesture, or null when idle.
 *
 * @param ViewportToolState toolState The viewport tool state.
 * @return String? The HUD label, or null when no gesture is active.
 */
fun viewportGestureStatusLabel(toolState: ViewportToolState): String? =
	toolState.gesture.active?.let { gesture -> ViewportToolStrings.gestureStatusLabel(gesture) }