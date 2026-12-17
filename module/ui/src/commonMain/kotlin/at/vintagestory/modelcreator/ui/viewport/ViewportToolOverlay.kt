package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.button.IconButtonAppearance
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.hypot

/** The X axis gizmo color, shared by the move, rotate, and scale handles. */
val GIZMO_AXIS_X_COLOR: Color = Color(0xFFE05252)

/** The Y axis gizmo color, shared by the move, rotate, and scale handles. */
val GIZMO_AXIS_Y_COLOR: Color = Color(0xFF58B65C)

/** The Z axis gizmo color, shared by the move, rotate, and scale handles. */
val GIZMO_AXIS_Z_COLOR: Color = Color(0xFF4A90E2)

/** The maximum width of the transform HUD chip before its text ellipsizes. */
private val TRANSFORM_HUD_MAX_WIDTH = 320.dp

/** The shared corner radius of the viewport tool rail and its HUD chip. */
private val TOOL_CHIP_SHAPE = RoundedCornerShape(4.dp)

/** The viewport toolbar rail corner radius. */
private val TOOL_RAIL_SHAPE = RoundedCornerShape(6.dp)

/** The dash pattern of the modal pivot-to-pointer guide line. */
private val MODAL_DASH_INTERVALS = floatArrayOf(8f, 6f)

/**
 * The immutable screen-space state the gizmo canvas draws for one recomposition.
 *
 * @property GizmoLayout layout The projected handles and pivot.
 * @property ViewportTool tool The active transform tool.
 * @property GizmoHandle? hoveredHandle The handle under the pointer.
 * @property GizmoHandle? activeHandle The handle grabbed by an in-flight drag.
 * @property GizmoAxis? constraintAxis The active modal axis lock or handle axis.
 * @property ScreenPosition? dragPointer The current pointer for the dashed modal guide line.
 */
data class GizmoOverlayModel(
	val layout: GizmoLayout,
	val tool: ViewportTool,
	val hoveredHandle: GizmoHandle?,
	val activeHandle: GizmoHandle?,
	val constraintAxis: GizmoAxis?,
	val dragPointer: ScreenPosition?,
)

/**
 * Draws the transform gizmo and modal constraint guides over the viewport frame.
 *
 * @param GizmoOverlayModel? model The projected debug model, or null when no element is selected or the tool is Select.
 * @param Modifier modifier The layout modifier; the host passes a fill modifier.
 */
@Composable
fun ViewportGizmoCanvas(model: GizmoOverlayModel?, modifier: Modifier = Modifier) {
	if (model == null) {
		return
	}

	val colors = LocalEditorUiColors.current
	val marqueeColor = colors.viewportMarquee

	Canvas(modifier = modifier.fillMaxSize()) {
		drawGizmoOverlay(model, marqueeColor)
	}
}

/**
 * Draws the Blender-style move, rotate, or scale handles and their active constraint guides in pixels.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 * @param Color marqueeColor The theme marquee color used for the modal pointer guide line.
 */
private fun DrawScope.drawGizmoOverlay(model: GizmoOverlayModel, marqueeColor: Color) {
	val layout = model.layout
	val constraintAxis = model.constraintAxis

	if (constraintAxis != null) {
		val axisScreen = layout.axes[constraintAxis]

		if (axisScreen != null) {
			val direction = axisScreen.guideDirection
			val pivot = layout.pivot
			val extent = size.width + size.height
			val start = Offset((pivot.x - direction.x * extent).toFloat(), (pivot.y - direction.y * extent).toFloat())
			val end = Offset((pivot.x + direction.x * extent).toFloat(), (pivot.y + direction.y * extent).toFloat())

			drawLine(
				color = axisColor(constraintAxis).copy(alpha = 0.85f),
				start = start,
				end = end,
				strokeWidth = 1.5f,
				pathEffect = PathEffect.dashPathEffect(MODAL_DASH_INTERVALS, 0f),
			)
		}
	}

	val dragPointer = model.dragPointer

	if (dragPointer != null) {
		drawLine(
			color = marqueeColor,
			start = Offset(layout.pivot.x.toFloat(), layout.pivot.y.toFloat()),
			end = Offset(dragPointer.x.toFloat(), dragPointer.y.toFloat()),
			strokeWidth = 1.2f,
			pathEffect = PathEffect.dashPathEffect(MODAL_DASH_INTERVALS, 0f),
		)
	}

	when (model.tool) {
		ViewportTool.Select -> {}

		ViewportTool.Move -> {
			drawMoveGizmo(model)
		}

		ViewportTool.Rotate -> {
			drawRotateGizmo(model)
		}

		ViewportTool.Scale -> {
			drawScaleGizmo(model)
		}

		ViewportTool.Hand -> {}
	}
}

/**
 * Draws the three move arrows and the center free-move square.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 */
private fun DrawScope.drawMoveGizmo(model: GizmoOverlayModel) {
	val layout = model.layout
	val pivot = Offset(layout.pivot.x.toFloat(), layout.pivot.y.toFloat())

	for (axis in GizmoAxis.entries) {
		val axisScreen = layout.axes[axis] ?: continue
		val highlighted = isAxisHighlighted(model, axis)
		val color = if (highlighted) axisColor(axis).lighten() else axisColor(axis)
		val tip = Offset(axisScreen.tip.x.toFloat(), axisScreen.tip.y.toFloat())
		val directionX = tip.x - pivot.x
		val directionY = tip.y - pivot.y
		val length = hypot(directionX.toDouble(), directionY.toDouble())

		drawLine(
			color = color,
			start = pivot,
			end = tip,
			strokeWidth = if (highlighted) 3.2f else 2.2f,
		)

		if (length > 1e-3) {
			val unitX = (directionX / length).toFloat()
			val unitY = (directionY / length).toFloat()
			val perpendicularX = -unitY
			val perpendicularY = unitX
			val baseX = tip.x - unitX * 12f
			val baseY = tip.y - unitY * 12f
			val headPath =
				Path().apply {
					moveTo(tip.x, tip.y)
					lineTo(baseX + perpendicularX * 5f, baseY + perpendicularY * 5f)
					lineTo(baseX - perpendicularX * 5f, baseY - perpendicularY * 5f)
					close()
				}

			drawPath(path = headPath, color = color)
		}
	}

	drawCenterHandle(model, pivot)
}

/**
 * Draws the three rotate rings around the projected pivot.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 */
private fun DrawScope.drawRotateGizmo(model: GizmoOverlayModel) {
	val layout = model.layout

	for (axis in GizmoAxis.entries) {
		val ringPoints = layout.rings[axis].orEmpty()

		if (ringPoints.size < 2) {
			continue
		}

		val highlighted = isAxisHighlighted(model, axis)
		val color = if (highlighted) axisColor(axis).lighten() else axisColor(axis)
		val path = Path()

		path.moveTo(ringPoints.first().x.toFloat(), ringPoints.first().y.toFloat())

		for (ringPoint in ringPoints.drop(1)) {
			path.lineTo(ringPoint.x.toFloat(), ringPoint.y.toFloat())
		}

		drawPath(
			path = path,
			color = color,
			style = Stroke(width = if (highlighted) 3.2f else 2.0f),
		)
	}
}

/**
 * Draws the three scale axis stems with cube ends and the center uniform-scale cube.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 */
private fun DrawScope.drawScaleGizmo(model: GizmoOverlayModel) {
	val layout = model.layout
	val pivot = Offset(layout.pivot.x.toFloat(), layout.pivot.y.toFloat())

	for (axis in GizmoAxis.entries) {
		val axisScreen = layout.axes[axis] ?: continue
		val highlighted = isAxisHighlighted(model, axis)
		val color = if (highlighted) axisColor(axis).lighten() else axisColor(axis)
		val tip = Offset(axisScreen.tip.x.toFloat(), axisScreen.tip.y.toFloat())

		drawLine(
			color = color,
			start = pivot,
			end = tip,
			strokeWidth = if (highlighted) 3.2f else 2.2f,
		)

		val halfSize = 4.5f

		drawRect(
			color = color,
			topLeft = Offset(tip.x - halfSize, tip.y - halfSize),
			size = Size(halfSize * 2f, halfSize * 2f),
		)
	}

	drawCenterHandle(model, pivot)
}

/**
 * Draws the center square or cube handle highlighted when hovered or active.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 * @param Offset pivot The projected pivot in pixels.
 */
private fun DrawScope.drawCenterHandle(model: GizmoOverlayModel, pivot: Offset) {
	val highlighted =
		model.hoveredHandle == GizmoHandle.Center ||
			model.activeHandle == GizmoHandle.Center
	val halfSize = GIZMO_CENTER_HANDLE_HALF_SIZE_PX.toFloat()
	val fillColor = if (highlighted) Color.White else Color(0xCC202020)

	drawRect(
		color = fillColor,
		topLeft = Offset(pivot.x - halfSize, pivot.y - halfSize),
		size = Size(halfSize * 2f, halfSize * 2f),
	)
	drawRect(
		color = Color(0xCCE0E0E0),
		topLeft = Offset(pivot.x - halfSize, pivot.y - halfSize),
		size = Size(halfSize * 2f, halfSize * 2f),
		style = Stroke(width = 1.4f),
	)
}

/**
 * Reports whether one axis handle is hovered, grabbed, or locked by the modal constraint.
 *
 * @param GizmoOverlayModel model The projected overlay model.
 * @param GizmoAxis axis The axis to test.
 * @return Boolean True when the axis should be highlighted.
 */
private fun isAxisHighlighted(model: GizmoOverlayModel, axis: GizmoAxis): Boolean =
	model.hoveredHandle == GizmoHandle.Axis(axis) ||
		model.activeHandle == GizmoHandle.Axis(axis) ||
		model.constraintAxis == axis

/**
 * Returns the fixed display color for one world axis.
 *
 * @param GizmoAxis axis The world axis.
 * @return Color The axis color.
 */
private fun axisColor(axis: GizmoAxis): Color =
	when (axis) {
		GizmoAxis.X -> {
			GIZMO_AXIS_X_COLOR
		}

		GizmoAxis.Y -> {
			GIZMO_AXIS_Y_COLOR
		}

		GizmoAxis.Z -> {
			GIZMO_AXIS_Z_COLOR
		}
	}

/**
 * Brightens an axis color for hovered and active highlight feedback.
 *
 * @return Color The lightened color.
 */
private fun Color.lighten(): Color =
	Color(
		red = red + (1f - red) * 0.45f,
		green = green + (1f - green) * 0.45f,
		blue = blue + (1f - blue) * 0.45f,
		alpha = alpha,
	)

/**
 * Draws the small vertical tool rail over the viewport with the four viewport tools.
 *
 * @param ViewportToolState toolState The viewport tool state supplying the active tool.
 * @param Function onSelectTool Called with the tool clicked on the rail.
 * @param Modifier modifier The layout modifier for the rail wrapper.
 */
@Composable
fun ViewportToolRail(
	toolState: ViewportToolState,
	onSelectTool: (ViewportTool) -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val icons = LocalEditorIcons.current

	Box(modifier = modifier, contentAlignment = Alignment.BottomStart) {
		Column(
			modifier =
				Modifier
					.padding(start = 8.dp, bottom = 38.dp)
					.background(colors.viewportBadgeBackground, TOOL_RAIL_SHAPE)
					.border(1.dp, colors.panelBorder, TOOL_RAIL_SHAPE)
					.padding(3.dp),
		) {
			for (tool in ViewportTool.entries) {
				val icon =
					when (tool) {
						ViewportTool.Select -> {
							icons.select
						}

						ViewportTool.Move -> {
							icons.move
						}

						ViewportTool.Rotate -> {
							icons.rotate
						}

						ViewportTool.Scale -> {
							icons.scale
						}

						ViewportTool.Hand -> {
							icons.hand
						}
					}

				IconButton(
					icon = icon,
					onClick = {
						onSelectTool(tool)
					},
					contentDescription = ViewportToolStrings.toolTooltip(tool),
					appearance = IconButtonAppearance.Filled(TOOL_CHIP_SHAPE),
					size = DpSize(28.dp, 28.dp),
					glyphSize = 16.dp,
					active = toolState.activeTool == tool,
				)
			}
		}
	}
}

/**
 * Draws the modal transform HUD chip with the operation, axis constraint, and current value.
 *
 * @param String? label The HUD label, or null to draw nothing.
 * @param Modifier modifier The layout modifier; the host passes a fill modifier.
 */
@Composable
fun ViewportTransformStatusChip(label: String?, modifier: Modifier = Modifier) {
	if (label.isNullOrBlank()) {
		return
	}

	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
		BasicText(
			text = label,
			style = typography.labelMedium.copy(color = colors.viewportBadgeText),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier =
				Modifier
					.padding(top = 38.dp)
					.background(colors.viewportBadgeBackground, TOOL_CHIP_SHAPE)
					.padding(horizontal = 8.dp, vertical = 3.dp)
					.widthIn(max = TRANSFORM_HUD_MAX_WIDTH),
		)
	}
}