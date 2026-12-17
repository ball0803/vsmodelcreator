package at.vintagestory.modelcreator.ui.viewport

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

/**
 * Externalized labels for the viewport transform tools, toolbar tooltips, and modal transform status
 * chip.
 *
 * This catalog is deliberately self-contained while the viewport tool work is integrated; the shell
 * string catalog can merge the same keys later without touching this file.  The keys use the
 * `viewport.tool.*`, `viewport.axis.*`, and `viewport.status.*` prefixes.
 */
object ViewportToolStrings {
	private val catalog: Map<String, String> =
		mapOf(
			"viewport.tool.select" to "Select",
			"viewport.tool.select.tooltip" to "Select (V)",
			"viewport.tool.move" to "Move",
			"viewport.tool.move.tooltip" to "Move (G)",
			"viewport.tool.rotate" to "Rotate",
			"viewport.tool.rotate.tooltip" to "Rotate (R)",
			"viewport.tool.scale" to "Scale",
			"viewport.tool.scale.tooltip" to "Scale (S)",
			"viewport.tool.hand" to "Hand",
			"viewport.tool.hand.tooltip" to "Hand (H)",
			"viewport.hint.zoomRegion" to "Zoom Region",
			"viewport.nav.orbit" to "Drag to orbit view, click an axis to snap",
			"viewport.nav.hand" to "Hand tool: drag to pan view",
			"viewport.nav.zoom" to "Ctrl+MMB drag to zoom view",
			"viewport.nav.dolly" to "Ctrl+Shift+MMB drag for dolly zoom",
			"viewport.nav.roll" to "Shift+Numpad4/Numpad6 to roll view",
			"viewport.axis.x" to "X",
			"viewport.axis.y" to "Y",
			"viewport.axis.z" to "Z",
			"viewport.axis.free" to "Free",
			"viewport.status.move" to "Move",
			"viewport.status.rotate" to "Rotate",
			"viewport.status.scale" to "Scale",
			"viewport.status.rotate.view" to "View",
			"viewport.status.rotate.horizontal" to "Yaw",
			"viewport.status.rotate.vertical" to "Pitch",
			"viewport.status.axis.lock" to "Axis",
			"viewport.status.cancel" to "Cancel",
			"viewport.status.confirm" to "Confirm",
			"viewport.menu.addCube" to "Add Cube",
			"viewport.menu.duplicateElement" to "Duplicate Element",
			"viewport.menu.deleteElement" to "Delete Element",
			"viewport.menu.toggleGrid" to "Toggle Grid",
			"viewport.menu.showTextures" to "Show Textures",
			"viewport.menu.resetView" to "Reset View",
		)

	/** The viewport context-menu label for adding a cube. */
	val menuAddCube: String = catalog.getValue("viewport.menu.addCube")

	/** The viewport context-menu label for duplicating the selected element. */
	val menuDuplicateElement: String = catalog.getValue("viewport.menu.duplicateElement")

	/** The viewport context-menu label for deleting the selected element. */
	val menuDeleteElement: String = catalog.getValue("viewport.menu.deleteElement")

	/** The viewport context-menu label for toggling the grid and compass. */
	val menuToggleGrid: String = catalog.getValue("viewport.menu.toggleGrid")

	/** The viewport context-menu label for toggling textured rendering. */
	val menuShowTextures: String = catalog.getValue("viewport.menu.showTextures")

	/** The viewport context-menu label for resetting the camera view. */
	val menuResetView: String = catalog.getValue("viewport.menu.resetView")

	/** The HUD hint shown while zoom-region mode is armed. */
	val hintZoomRegion: String = catalog.getValue("viewport.hint.zoomRegion")

	/** The orientation gizmo tooltip. */
	val navOrbitTooltip: String = catalog.getValue("viewport.nav.orbit")

	/** The hand tool tooltip. */
	val navHandTooltip: String = catalog.getValue("viewport.nav.hand")

	/** The Ctrl+MMB zoom control tooltip. */
	val navZoomTooltip: String = catalog.getValue("viewport.nav.zoom")

	/** The Ctrl+Shift+MMB dolly control tooltip. */
	val navDollyTooltip: String = catalog.getValue("viewport.nav.dolly")

	/** The roll control tooltip. */
	val navRollTooltip: String = catalog.getValue("viewport.nav.roll")

	/**
	 * Returns the human-readable name of one viewport tool.
	 *
	 * @param ViewportTool tool The tool to name.
	 * @return String The localized tool name.
	 */
	fun toolTitle(tool: ViewportTool): String =
		when (tool) {
			ViewportTool.Select -> {
				catalog.getValue("viewport.tool.select")
			}

			ViewportTool.Move -> {
				catalog.getValue("viewport.tool.move")
			}

			ViewportTool.Rotate -> {
				catalog.getValue("viewport.tool.rotate")
			}

			ViewportTool.Scale -> {
				catalog.getValue("viewport.tool.scale")
			}

			ViewportTool.Hand -> {
				catalog.getValue("viewport.tool.hand")
			}
		}

	/**
	 * Returns the toolbar tooltip for one viewport tool, including its shortcut key.
	 *
	 * @param ViewportTool tool The tool whose tooltip is requested.
	 * @return String The tooltip label.
	 */
	fun toolTooltip(tool: ViewportTool): String =
		when (tool) {
			ViewportTool.Select -> {
				catalog.getValue("viewport.tool.select.tooltip")
			}

			ViewportTool.Move -> {
				catalog.getValue("viewport.tool.move.tooltip")
			}

			ViewportTool.Rotate -> {
				catalog.getValue("viewport.tool.rotate.tooltip")
			}

			ViewportTool.Scale -> {
				catalog.getValue("viewport.tool.scale.tooltip")
			}

			ViewportTool.Hand -> {
				catalog.getValue("viewport.tool.hand.tooltip")
			}
		}

	/**
	 * Returns the shortcut label of one viewport tool.
	 *
	 * @param ViewportTool tool The tool whose shortcut is requested.
	 * @return String The shortcut key label.
	 */
	fun toolShortcut(tool: ViewportTool): String =
		when (tool) {
			ViewportTool.Select -> {
				"V"
			}

			ViewportTool.Move -> {
				"G"
			}

			ViewportTool.Rotate -> {
				"R"
			}

			ViewportTool.Scale -> {
				"S"
			}

			ViewportTool.Hand -> {
				"H"
			}
		}

	/**
	 * Returns the display label for a constrained axis, or the free label when unconstrained.
	 *
	 * @param GizmoAxis? axis The constrained axis, or null for free movement or uniform scaling.
	 * @return String The axis label.
	 */
	fun axisLabel(axis: GizmoAxis?): String =
		when (axis) {
			GizmoAxis.X -> {
				catalog.getValue("viewport.axis.x")
			}

			GizmoAxis.Y -> {
				catalog.getValue("viewport.axis.y")
			}

			GizmoAxis.Z -> {
				catalog.getValue("viewport.axis.z")
			}

			null -> {
				catalog.getValue("viewport.axis.free")
			}
		}

	/**
	 * Formats the modal transform HUD text for an active gesture.
	 *
	 * @param ViewportModalGesture gesture The active gesture supplying the operation and readout values.
	 * @return String The HUD chip label.
	 */
	fun gestureStatusLabel(gesture: ViewportModalGesture): String {
		val axis = effectiveGestureAxis(gesture)

		return when (gesture.kind) {
			ModalTransformKind.Move -> {
				val operation = catalog.getValue("viewport.status.move")

				if (axis == null) {
					"$operation ${formatSigned(gesture.value, 2)}"
				} else {
					"$operation ${axisLabel(axis)} ${formatSigned(gesture.value, 2)}"
				}
			}

			ModalTransformKind.Rotate -> {
				val operation = catalog.getValue("viewport.status.rotate")

				if (axis == null) {
					val horizontalLabel = catalog.getValue("viewport.status.rotate.horizontal")
					val verticalLabel = catalog.getValue("viewport.status.rotate.vertical")

					"$operation $horizontalLabel ${formatSigned(gesture.value, 1)}° $verticalLabel ${formatSigned(gesture.secondaryValue, 1)}°"
				} else {
					"$operation ${axisLabel(axis)} ${formatSigned(gesture.value, 1)}°"
				}
			}

			ModalTransformKind.Scale -> {
				val operation = catalog.getValue("viewport.status.scale")

				if (axis == null) {
					"$operation ${formatFactor(gesture.value)}"
				} else {
					"$operation ${axisLabel(axis)} ${formatFactor(gesture.value)}"
				}
			}
		}
	}

	/**
	 * Returns the effective axis of a gesture: the origin handle's fixed axis when dragging an axis handle
	 * or the modal axis lock when one is active.
	 *
	 * @param ViewportModalGesture gesture The gesture whose constraint is resolved.
	 * @return GizmoAxis? The effective axis, or null for free movement, free rotation, or uniform scale.
	 */
	fun effectiveGestureAxis(gesture: ViewportModalGesture): GizmoAxis? {
		val originAxis =
			when (val origin = gesture.origin) {
				is ModalGestureOrigin.HandleDrag -> {
					when (val handle = origin.handle) {
						is GizmoHandle.Axis -> {
							handle.axis
						}

						GizmoHandle.Center -> {
							null
						}
					}
				}

				ModalGestureOrigin.Keyboard -> {
					null
				}
			}

		return originAxis ?: gesture.axisConstraint
	}

	/**
	 * Formats a signed value with a fixed decimal count without relying on platform string formatters.
	 *
	 * @param Double value The value to format.
	 * @param Int decimals The number of fractional digits.
	 * @return String The signed decimal text.
	 */
	private fun formatSigned(value: Double, decimals: Int): String {
		val scale = 10.0.pow(decimals)
		val rounded = round(value * scale) / scale
		val prefix = if (rounded >= 0.0) "+" else ""
		val scaledInteger = round(abs(rounded) * scale).toLong()

		if (decimals <= 0) {
			return "$prefix$rounded"
		}

		val integerPart = scaledInteger / scale.toLong()
		val fractionPart = (scaledInteger % scale.toLong()).toString().padStart(decimals, '0')
		val sign = if (rounded < 0.0) "-" else prefix

		return "$sign$integerPart.$fractionPart"
	}

	/**
	 * Formats a scale multiplier as a compact factor label.
	 *
	 * @param Double factor The scale multiplier.
	 * @return String The factor text such as `1.25x`.
	 */
	private fun formatFactor(factor: Double): String {
		val rounded = round(factor * 100.0) / 100.0

		return "${rounded}x"
	}
}