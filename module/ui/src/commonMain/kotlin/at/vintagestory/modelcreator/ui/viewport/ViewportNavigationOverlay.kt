package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Tooltip
import at.vintagestory.modelcreator.ui.kit.button.IconButton
import at.vintagestory.modelcreator.ui.kit.button.IconButtonAppearance
import at.vintagestory.modelcreator.ui.theme.LocalEditorIcons
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.theme.drawCrosshairGuides
import at.vintagestory.modelcreator.ui.theme.drawRubberBand
import at.vintagestory.modelcreator.ui.theme.selectionOverlayStyle
import kotlin.math.roundToInt

/** One axis category of the navigation orientation indicator. */
enum class NavigationAxis {
	/** The X axis. */
	X,

	/** The Y axis. */
	Y,

	/** The Z axis. */
	Z,
}

/**
 * One screen-space handle of the navigation orientation indicator.
 *
 * @property NavigationAxis axis The world axis.
 * @property Boolean positive Whether this is the positive or negative axis end.
 * @property Double offsetX The horizontal offset from the indicator center in pixels.
 * @property Double offsetY The vertical offset from the indicator center in pixels.
 * @property Double depth The view-space depth; larger is nearer the viewer.
 * @property String label The label drawn on the handle.
 */
data class NavigationHandleVisual(
	val axis: NavigationAxis,
	val positive: Boolean,
	val offsetX: Double,
	val offsetY: Double,
	val depth: Double,
	val label: String,
) {
	/** The stable key matching pointer hover and drag hit state. */
	val key: String
		get() = "${axis.name}${if (positive) "+" else "-"}"
}

/** The orientation gizmo radius in density-independent pixels. */
val NAVIGATION_GIZMO_RADIUS = 40.dp

/** The margin between the viewport edge and the navigation cluster. */
val NAVIGATION_CLUSTER_MARGIN = 10.dp

/** The slop around the orientation indicator that still starts a gizmo drag. */
const val NAVIGATION_GIZMO_HIT_SLOP_PX: Double = 8.0

/** The hit radius around an orientation axis handle in pixels. */
const val NAVIGATION_AXIS_HIT_RADIUS_PX: Double = 12.0

/**
 * Draws the top-right 3D orientation indicator, hand tool button, and selection/zoom-region overlays.
 *
 * The orientation indicator projects the six world-axis directions through the camera view rotation,
 * depth-sorts handles so near ones draw above far ones, renders positive axes as colored balls and
 * negative axes as darker outlined rings, and highlights the hovered handle.  Selection marquees,
 * box-select crosshairs, and zoom-region crosshair/rubber band use the theme selection chrome.
 *
 * @param List<NavigationHandleVisual> handles The projected orientation handles.
 * @param ScreenPosition center The indicator center in viewport pixels.
 * @param Double radiusPx The indicator radius in pixels.
 * @param String? hoveredHandleKey The hovered orientation handle key, or null.
 * @param Boolean handActive Whether the Hand tool is active.
 * @param Function onHandClick Called when the hand button is clicked.
 * @param Boolean zoomRegionArmed Whether zoom-region mode is armed.
 * @param ScreenPosition? zoomRegionCursor The pointer for the armed zoom-region crosshair.
 * @param ScreenPosition? zoomRegionStart The zoom-region drag start, or null when not dragging.
 * @param ScreenPosition? zoomRegionCurrent The zoom-region drag current corner, or null when not dragging.
 * @param ScreenPosition? boxSelectStart The box-selection drag start, or null when not dragging.
 * @param ScreenPosition? boxSelectCurrent The box-selection drag current corner, or null when not dragging.
 * @param Modifier modifier The layout modifier; the host passes a fill modifier.
 */
@Composable
fun ViewportNavigationOverlay(
	handles: List<NavigationHandleVisual>,
	center: ScreenPosition,
	radiusPx: Double,
	hoveredHandleKey: String?,
	handActive: Boolean,
	onHandClick: () -> Unit,
	zoomRegionArmed: Boolean,
	zoomRegionCursor: ScreenPosition?,
	zoomRegionStart: ScreenPosition?,
	zoomRegionCurrent: ScreenPosition?,
	boxSelectStart: ScreenPosition?,
	boxSelectCurrent: ScreenPosition?,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val icons = LocalEditorIcons.current
	val density = LocalDensity.current
	val style = selectionOverlayStyle(colors)
	val labelBoxPx = with(density) { 22.dp.toPx() }
	val handButtonSize = DpSize(28.dp, 28.dp)
	val handButtonPx = with(density) { 28.dp.toPx() }
	val handGapPx = with(density) { 8.dp.toPx() }
	val handButtonLeft = (center.x - handButtonPx * 0.5).roundToInt()
	val handButtonTop = (center.y + radiusPx + handGapPx).roundToInt()
	val sortedHandles = handles.sortedBy { handle -> handle.depth }

	Box(modifier = modifier.fillMaxSize()) {
		Canvas(modifier = Modifier.fillMaxSize()) {
			if (zoomRegionStart != null && zoomRegionCurrent != null) {
				drawRubberBand(
					start = Offset(zoomRegionStart.x.toFloat(), zoomRegionStart.y.toFloat()),
					end = Offset(zoomRegionCurrent.x.toFloat(), zoomRegionCurrent.y.toFloat()),
					style = style,
				)
			} else if (zoomRegionArmed && zoomRegionCursor != null) {
				drawCrosshairGuides(
					cursor = Offset(zoomRegionCursor.x.toFloat(), zoomRegionCursor.y.toFloat()),
					size = size,
					style = style,
				)
			}

			if (boxSelectStart != null && boxSelectCurrent != null) {
				drawCrosshairGuides(
					cursor = Offset(boxSelectCurrent.x.toFloat(), boxSelectCurrent.y.toFloat()),
					size = size,
					style = style,
				)
				drawRubberBand(
					start = Offset(boxSelectStart.x.toFloat(), boxSelectStart.y.toFloat()),
					end = Offset(boxSelectCurrent.x.toFloat(), boxSelectCurrent.y.toFloat()),
					style = style,
				)
			}
		}

		Box(
			modifier =
				Modifier
					.offset {
						IntOffset(
							(center.x - radiusPx).roundToInt(),
							(center.y - radiusPx).roundToInt(),
						)
					}.size(with(density) { (radiusPx * 2.0).toFloat().toDp() }),
		) {
			Tooltip(text = ViewportToolStrings.navOrbitTooltip) {
				Canvas(modifier = Modifier.fillMaxSize()) {
					val localCenter = Offset(radiusPx.toFloat(), radiusPx.toFloat())
					val backingRadius = radiusPx.toFloat() * 0.72f

					drawCircle(
						color = colors.viewportBadgeBackground.copy(alpha = 0.36f),
						radius = backingRadius,
						center = localCenter,
					)
					drawCircle(
						color = colors.panelBorder.copy(alpha = 0.55f),
						radius = backingRadius,
						center = localCenter,
						style = Stroke(width = 1f),
					)
					drawOrientationAxes(
						handles = sortedHandles,
						center = localCenter,
						hoveredHandleKey = hoveredHandleKey,
					)
				}
			}

			for (handle in sortedHandles) {
				val labelLeft = (radiusPx + handle.offsetX - labelBoxPx * 0.5).roundToInt()
				val labelTop = (radiusPx + handle.offsetY - labelBoxPx * 0.5).roundToInt()
				val highlighted = hoveredHandleKey == handle.key
				val labelColor =
					when {
						!handle.positive -> {
							Color(0xFFCFCFCF)
						}

						highlighted -> {
							Color.White
						}

						else -> {
							Color.White
						}
					}

				BasicText(
					text = handle.label,
					style =
						typography.labelSmall.copy(
							color = labelColor,
							textAlign = TextAlign.Center,
						),
					maxLines = 1,
					modifier =
						Modifier
							.offset { IntOffset(labelLeft, labelTop) }
							.size(with(density) { labelBoxPx.toDp() }),
				)
			}
		}

		IconButton(
			icon = icons.hand,
			onClick = onHandClick,
			contentDescription = ViewportToolStrings.toolTooltip(ViewportTool.Hand),
			appearance = IconButtonAppearance.Filled(RoundedCornerShape(4.dp)),
			size = handButtonSize,
			glyphSize = 16.dp,
			active = handActive,
			modifier = Modifier.offset { IntOffset(handButtonLeft, handButtonTop) },
		)
	}
}

/**
 * Draws the depth-sorted orientation indicator axes and handles.
 *
 * @param List<NavigationHandleVisual> handles The handles sorted farthest to nearest.
 * @param Offset center The indicator center in local pixels.
 * @param String? hoveredHandleKey The hovered handle key, or null.
 */
private fun DrawScope.drawOrientationAxes(
	handles: List<NavigationHandleVisual>,
	center: Offset,
	hoveredHandleKey: String?,
) {
	for (handle in handles) {
		val axisColor = navigationAxisColor(handle.axis)

		drawLine(
			color = axisColor.copy(alpha = if (handle.positive) 0.95f else 0.5f),
			start = center,
			end = Offset((center.x + handle.offsetX).toFloat(), (center.y + handle.offsetY).toFloat()),
			strokeWidth = if (handle.positive) 2.2f else 1.6f,
		)
	}

	for (handle in handles) {
		val axisColor = navigationAxisColor(handle.axis)
		val highlighted = hoveredHandleKey == handle.key
		val position = Offset((center.x + handle.offsetX).toFloat(), (center.y + handle.offsetY).toFloat())
		val ballRadius = if (highlighted) 9.5f else 8f

		if (handle.positive) {
			if (highlighted) {
				drawCircle(
					color = Color.White.copy(alpha = 0.85f),
					radius = ballRadius + 2.5f,
					center = position,
					style = Stroke(width = 2f),
				)
			}

			drawCircle(color = axisColor, radius = ballRadius, center = position)
			drawCircle(
				color = Color.Black.copy(alpha = 0.55f),
				radius = ballRadius,
				center = position,
				style = Stroke(width = 1f),
			)
		} else {
			drawCircle(
				color = Color(0xCC1A1A1A),
				radius = ballRadius - 0.5f,
				center = position,
			)
			drawCircle(
				color =
					if (highlighted) {
						axisColor
					} else {
						axisColor.copy(alpha = 0.72f)
					},
				radius = ballRadius - 0.5f,
				center = position,
				style = Stroke(width = if (highlighted) 3f else 2f),
			)
		}
	}
}

/**
 * Maps a navigation axis to the shared gizmo axis color.
 *
 * @param NavigationAxis axis The axis to color.
 * @return Color The axis color.
 */
private fun navigationAxisColor(axis: NavigationAxis): Color =
	when (axis) {
		NavigationAxis.X -> {
			GIZMO_AXIS_X_COLOR
		}

		NavigationAxis.Y -> {
			GIZMO_AXIS_Y_COLOR
		}

		NavigationAxis.Z -> {
			GIZMO_AXIS_Z_COLOR
		}
	}