package at.vintagestory.modelcreator.ui.uv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSelection
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.UvContext
import at.vintagestory.modelcreator.edit.updateUV
import at.vintagestory.modelcreator.edit.voxelToPixelScale
import at.vintagestory.modelcreator.edit.withTexUVStart
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.EditorUiColors
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * A point in the UV canvas in canvas pixels.
 *
 * @property Float x The horizontal canvas coordinate.
 * @property Float y The vertical canvas coordinate.
 */
internal data class UvPoint(val x: Float, val y: Float)

/**
 * A rectangle in the UV canvas in canvas pixels.
 *
 * @property Float left The left edge coordinate.
 * @property Float top The top edge coordinate.
 * @property Float right The right edge coordinate.
 * @property Float bottom The bottom edge coordinate.
 */
internal data class UvRectF(
	val left: Float,
	val top: Float,
	val right: Float,
	val bottom: Float,
) {
	/** The rectangle width in canvas pixels. */
	val width: Float get() = right - left

	/** The rectangle height in canvas pixels. */
	val height: Float get() = bottom - top
}

/**
 * One resize handle of a UV rectangle and the edges it moves.
 *
 * @property Boolean movesStartU Whether the handle moves the U start edge.
 * @property Boolean movesEndU Whether the handle moves the U end edge.
 * @property Boolean movesStartV Whether the handle moves the V start edge.
 * @property Boolean movesEndV Whether the handle moves the V end edge.
 */
internal enum class UvResizeHandle(
	val movesStartU: Boolean,
	val movesEndU: Boolean,
	val movesStartV: Boolean,
	val movesEndV: Boolean,
) {
	TopLeft(true, false, true, false),
	Top(false, false, true, false),
	TopRight(false, true, true, false),
	Right(false, true, false, false),
	BottomRight(false, true, false, true),
	Bottom(false, false, false, true),
	BottomLeft(true, false, false, true),
	Left(true, false, false, false),
}

/**
 * One element face rectangle laid out in the UV canvas.
 *
 * @property ElementId elementId The element owning the face.
 * @property BlockFacing side The face side.
 * @property UvRectF rect The rectangle in canvas pixels.
 * @property TextureCode textureCode The texture code the face uses.
 * @property Boolean autoUV Whether the face lets the editor compute its UVs.
 * @property Boolean selectedElement Whether the face belongs to the selected element.
 * @property Boolean selectedFace Whether the face is the selected face.
 * @property String? label The optional element name label drawn on the rectangle.
 */
internal data class UvFaceLayout(
	val elementId: ElementId,
	val side: BlockFacing,
	val rect: UvRectF,
	val textureCode: TextureCode,
	val autoUV: Boolean,
	val selectedElement: Boolean,
	val selectedFace: Boolean,
	val label: String?,
)

/**
 * One texture panel holding a box and every face rectangle assigned to it.
 *
 * @property TextureCode? textureCode The texture code, or null when no texture is loaded.
 * @property String label The texture code label drawn with the panel.
 * @property UvRectF box The texture box rectangle in canvas pixels.
 * @property List<UvFaceLayout> faces The face rectangles inside the box.
 */
internal data class UvPanelLayout(
	val textureCode: TextureCode?,
	val label: String,
	val box: UvRectF,
	val faces: List<UvFaceLayout>,
)

/**
 * The complete UV sidebar layout in canvas pixels.
 *
 * @property List<UvPanelLayout> panels The texture panels in drawing order.
 */
internal data class UvSidebarLayout(val panels: List<UvPanelLayout>)

/**
 * One hit-tested panel and face under a pointer position.
 *
 * @property UvPanelLayout panel The panel containing the face.
 * @property UvFaceLayout face The face under the pointer.
 */
internal data class UvHit(
	val panel: UvPanelLayout,
	val face: UvFaceLayout,
)

/**
 * One incremental drag step expressed in texture pixels.
 *
 * @property Double pixelDeltaX The horizontal texture pixel step.
 * @property Double pixelDeltaY The vertical texture pixel step.
 * @property Double remainderX The unconsumed horizontal texture pixel remainder.
 * @property Double remainderY The unconsumed vertical texture pixel remainder.
 */
internal data class UvDragStep(
	val pixelDeltaX: Double,
	val pixelDeltaY: Double,
	val remainderX: Double,
	val remainderY: Double,
)

/**
 * Reports whether a rectangle contains a canvas point.
 *
 * @param UvRectF rect The rectangle to test.
 * @param UvPoint point The point to test.
 * @return Boolean True when the point lies inside the rectangle.
 */
internal fun uvRectContains(rect: UvRectF, point: UvPoint): Boolean =
	point.x >= rect.left && point.x <= rect.right && point.y >= rect.top && point.y <= rect.bottom

/**
 * Resolves the localized face caption for a block side.
 *
 * @param BlockFacing side The block side to label.
 * @return String The localized face name.
 */
private fun faceLabel(side: BlockFacing): String =
	when (side) {
		BlockFacing.NORTH -> {
			UiStrings.faceSideNorth
		}

		BlockFacing.EAST -> {
			UiStrings.faceSideEast
		}

		BlockFacing.SOUTH -> {
			UiStrings.faceSideSouth
		}

		BlockFacing.WEST -> {
			UiStrings.faceSideWest
		}

		BlockFacing.UP -> {
			UiStrings.faceSideUp
		}

		BlockFacing.DOWN -> {
			UiStrings.faceSideDown
		}
	}

/**
 * Reads the texture's voxel grid size, falling back to the document dimensions.
 *
 * @param EditorDocument document The document supplying texture sizes.
 * @param TextureCode? textureCode The texture code to size, or null for the default.
 * @return Sized The texture voxel width and height.
 */
internal fun textureVoxelSize(document: EditorDocument, textureCode: TextureCode?): Sized {
	val entrySize = if (textureCode != null) document.textureSizes[textureCode] else null

	return entrySize ?: Sized(document.textureWidth.toDouble(), document.textureHeight.toDouble())
}

/**
 * Computes the texture box aspect ratio for the UV canvas.
 *
 * @param EditorDocument document The document supplying texture entries and sizes.
 * @param TextureCode? textureCode The texture code to measure.
 * @param Boolean useTexturePixels Whether loaded texture pixel dimensions take priority.
 * @return Double The width divided by height ratio.
 */
internal fun textureAspectRatio(
	document: EditorDocument,
	textureCode: TextureCode?,
	useTexturePixels: Boolean,
): Double {
	if (useTexturePixels && textureCode != null) {
		val entry = document.texturesByCode[textureCode]

		if (entry != null && entry.width > 0 && entry.height > 0) {
			return entry.width.toDouble() / entry.height.toDouble()
		}
	}

	val voxelSize = textureVoxelSize(document, textureCode)

	return (voxelSize.width / voxelSize.height).coerceAtLeast(0.0001)
}

/**
 * Reports whether the UV canvas should draw a face's element name.
 *
 * @param Element element The element owning the face.
 * @param BlockFacing side The face side.
 * @return Boolean True when the Java name rule shows the label.
 */
internal fun shouldShowElementName(element: Element, side: BlockFacing): Boolean =
	!element.autoUnwrap ||
		(element.unwrapMode <= 0 && side == BlockFacing.NORTH) ||
		side.index == element.unwrapMode - 1

/**
 * Builds one face layout inside a texture panel box.
 *
 * @param EditorDocument document The document supplying texture sizes.
 * @param Element element The element owning the face.
 * @param Face face The face to lay out.
 * @param UvRectF box The texture box rectangle.
 * @param Boolean selectedElement Whether the element is selected.
 * @param Boolean selectedFace Whether this face is the selected face.
 * @param Boolean showNames Whether element name labels are enabled.
 * @return UvFaceLayout The laid out face rectangle.
 */
internal fun buildUvFaceLayout(
	document: EditorDocument,
	element: Element,
	face: Face,
	box: UvRectF,
	selectedElement: Boolean,
	selectedFace: Boolean,
	showNames: Boolean,
): UvFaceLayout {
	val voxelSize = textureVoxelSize(document, face.textureCode)
	val voxelWidth = voxelSize.width.coerceAtLeast(0.0001)
	val voxelHeight = voxelSize.height.coerceAtLeast(0.0001)
	val startU = face.textureU / voxelWidth
	val startV = face.textureV / voxelHeight
	val endU = face.textureUEnd / voxelWidth
	val endV = face.textureVEnd / voxelHeight
	val left = box.left + min(startU, endU).toFloat() * box.width
	val top = box.top + min(startV, endV).toFloat() * box.height
	val right = box.left + maxOf(startU, endU).toFloat() * box.width
	val bottom = box.top + maxOf(startV, endV).toFloat() * box.height
	val label = if (showNames && shouldShowElementName(element, face.side)) element.name.value else null

	return UvFaceLayout(
		elementId = element.name,
		side = face.side,
		rect = UvRectF(left, top, right, bottom),
		textureCode = face.textureCode,
		autoUV = face.autoUV,
		selectedElement = selectedElement,
		selectedFace = selectedFace,
		label = label,
	)
}

/**
 * Builds the ordered texture codes shown in entity texture mode.
 *
 * @param EditorDocument document The document supplying the texture table.
 * @param Element? selectedElement The selected element, whose face code is shown first.
 * @param BlockFacing? selectedFace The selected face side.
 * @return List<TextureCode?> The panel texture codes, with null when no textures exist.
 */
internal fun orderedEntityTextureCodes(
	document: EditorDocument,
	selectedElement: Element?,
	selectedFace: BlockFacing?,
): List<TextureCode?> {
	val codes = ArrayList<TextureCode?>()
	val priorityCode = selectedFace?.let { side -> selectedElement?.face(side)?.textureCode }

	if (priorityCode != null && document.texturesByCode.containsKey(priorityCode)) {
		codes.add(priorityCode)
	}

	for (code in document.texturesByCode.keys) {
		if (code != priorityCode) {
			codes.add(code)
		}
	}

	if (codes.isEmpty()) {
		codes.add(null)
	}

	return codes
}

/**
 * Builds the canvas layout for entity texture mode.
 *
 * @param EditorDocument document The document supplying elements and textures.
 * @param ElementId? selectedElementId The selected element id.
 * @param BlockFacing? selectedFace The selected face side.
 * @param Boolean showNames Whether element name labels are enabled.
 * @param Float canvasWidth The canvas width in pixels.
 * @param Float canvasHeight The canvas height in pixels.
 * @return UvSidebarLayout The entity-mode layout.
 */
private fun buildEntityUvLayout(
	document: EditorDocument,
	selectedElementId: ElementId?,
	selectedFace: BlockFacing?,
	showNames: Boolean,
	canvasWidth: Float,
	canvasHeight: Float,
): UvSidebarLayout {
	val padding = 10f
	val gap = 20f
	val boxWidth = (canvasWidth - 2f * padding).coerceAtLeast(1f)
	var top = padding
	val panels = ArrayList<UvPanelLayout>()
	val elements = document.flattenElements()
	val selectedElement = selectedElementId?.let { elementId -> document.findElement(elementId) }
	val codes = orderedEntityTextureCodes(document, selectedElement, selectedFace)

	for (code in codes) {
		val aspect = textureAspectRatio(document, code, useTexturePixels = true).toFloat().coerceAtLeast(0.0001f)
		val boxHeight = (boxWidth / aspect).coerceAtLeast(1f)
		val box = UvRectF(padding, top, padding + boxWidth, top + boxHeight)
		val faces = ArrayList<UvFaceLayout>()

		for (element in elements) {
			if (!element.renderInEditor) {
				continue
			}

			for (side in BlockFacing.entries) {
				val face = element.face(side)

				if (!face.enabled) {
					continue
				}

				if (code != null && face.textureCode != code) {
					continue
				}

				val selectedElementFlag = element.name == selectedElementId
				faces.add(
					buildUvFaceLayout(
						document = document,
						element = element,
						face = face,
						box = box,
						selectedElement = selectedElementFlag,
						selectedFace = selectedElementFlag && selectedFace == side,
						showNames = showNames,
					),
				)
			}
		}

		val orderedFaces =
			faces.sortedBy { face ->
				when {
					face.selectedFace -> {
						2
					}

					face.selectedElement -> {
						1
					}

					else -> {
						0
					}
				}
			}
		panels.add(
			UvPanelLayout(
				textureCode = code,
				label = code?.value ?: UiStrings.uvNoTexture,
				box = box,
				faces = orderedFaces,
			),
		)
		top += boxHeight + gap
	}

	return UvSidebarLayout(panels)
}

/**
 * Builds the canvas layout for block texture mode around the selected element.
 *
 * @param EditorDocument document The document supplying the selected element.
 * @param ElementId? selectedElementId The selected element id.
 * @param BlockFacing? selectedFace The selected face side.
 * @param Boolean showNames Whether element name labels are enabled.
 * @param Float canvasWidth The canvas width in pixels.
 * @param Float canvasHeight The canvas height in pixels.
 * @return UvSidebarLayout The block-mode layout.
 */
private fun buildBlockUvLayout(
	document: EditorDocument,
	selectedElementId: ElementId?,
	selectedFace: BlockFacing?,
	showNames: Boolean,
	canvasWidth: Float,
	canvasHeight: Float,
): UvSidebarLayout {
	val element = selectedElementId?.let { elementId -> document.findElement(elementId) } ?: return UvSidebarLayout(emptyList())
	val enabledFaces = BlockFacing.entries.map { side -> element.face(side) }.filter { face -> face.enabled }

	if (enabledFaces.isEmpty()) {
		return UvSidebarLayout(emptyList())
	}

	val padding = 8f
	val columns = if (enabledFaces.size > 3 && canvasWidth > canvasHeight) 2 else 1
	val rows = (enabledFaces.size + columns - 1) / columns
	val availableWidth = (canvasWidth - padding * (columns + 1)).coerceAtLeast(1f)
	val availableHeight = (canvasHeight - padding * (rows + 1)).coerceAtLeast(1f)
	val cellWidth = (availableWidth / columns).coerceAtLeast(1f)
	val cellHeight = (availableHeight / rows).coerceAtLeast(1f)
	val panels = ArrayList<UvPanelLayout>()

	for ((faceIndex, face) in enabledFaces.withIndex()) {
		val aspect = textureAspectRatio(document, face.textureCode, useTexturePixels = false).toFloat().coerceAtLeast(0.0001f)
		var boxWidth = cellWidth
		var boxHeight = boxWidth / aspect

		if (boxHeight > cellHeight) {
			boxHeight = cellHeight
			boxWidth = boxHeight * aspect
		}

		val columnIndex = faceIndex % columns
		val rowIndex = faceIndex / columns
		val left = padding + columnIndex * (cellWidth + padding) + (cellWidth - boxWidth) / 2f
		val top = padding + rowIndex * (cellHeight + padding)
		val box = UvRectF(left, top, left + boxWidth, top + boxHeight)
		val faceLayout =
			buildUvFaceLayout(
				document = document,
				element = element,
				face = face,
				box = box,
				selectedElement = true,
				selectedFace = selectedFace == face.side,
				showNames = showNames,
			)

		panels.add(
			UvPanelLayout(
				textureCode = face.textureCode,
				label = faceLabel(face.side),
				box = box,
				faces = listOf(faceLayout),
			),
		)
	}

	return UvSidebarLayout(panels)
}

/**
 * Builds the complete UV sidebar layout from the current document state.
 *
 * @param EditorDocument document The document supplying the model and textures.
 * @param EditorSelection selection The active element and face selection.
 * @param UvContext context The UV context selecting block or entity texture mode.
 * @param Float canvasWidth The canvas width in pixels.
 * @param Float canvasHeight The canvas height in pixels.
 * @param Boolean showNames Whether element name labels are enabled.
 * @return UvSidebarLayout The laid out panels and face rectangles.
 */
internal fun buildUvSidebarLayout(
	document: EditorDocument,
	selection: EditorSelection,
	context: UvContext,
	canvasWidth: Float,
	canvasHeight: Float,
	showNames: Boolean,
): UvSidebarLayout {
	if (canvasWidth <= 0f || canvasHeight <= 0f) {
		return UvSidebarLayout(emptyList())
	}

	return if (context.entityTextureMode) {
		buildEntityUvLayout(
			document = document,
			selectedElementId = selection.selectedElementId,
			selectedFace = selection.selectedFace,
			showNames = showNames,
			canvasWidth = canvasWidth,
			canvasHeight = canvasHeight,
		)
	} else {
		buildBlockUvLayout(
			document = document,
			selectedElementId = selection.selectedElementId,
			selectedFace = selection.selectedFace,
			showNames = showNames,
			canvasWidth = canvasWidth,
			canvasHeight = canvasHeight,
		)
	}
}

/**
 * Finds the topmost face under a canvas point, preferring the selected face.
 *
 * @param UvSidebarLayout layout The layout to hit-test.
 * @param UvPoint point The pointer position in canvas pixels.
 * @return UvHit? The hit panel and face, or null when the point hits none.
 */
internal fun hitTestUv(layout: UvSidebarLayout, point: UvPoint): UvHit? {
	for (panel in layout.panels.reversed()) {
		if (!uvRectContains(panel.box, point)) {
			continue
		}

		val selectedHit = panel.faces.lastOrNull { face -> face.selectedFace && uvRectContains(face.rect, point) }

		if (selectedHit != null) {
			return UvHit(panel, selectedHit)
		}

		val faceHit = panel.faces.lastOrNull { face -> uvRectContains(face.rect, point) }

		if (faceHit != null) {
			return UvHit(panel, faceHit)
		}
	}

	return null
}

/**
 * Lists the handle points and their identity for a UV rectangle.
 *
 * @param UvRectF rect The rectangle whose handles are returned.
 * @return List<Pair<UvResizeHandle, UvPoint>> The handle identities with their center points.
 */
internal fun uvHandlePoints(rect: UvRectF): List<Pair<UvResizeHandle, UvPoint>> {
	val middleX = (rect.left + rect.right) / 2f
	val middleY = (rect.top + rect.bottom) / 2f

	return listOf(
		UvResizeHandle.TopLeft to UvPoint(rect.left, rect.top),
		UvResizeHandle.Top to UvPoint(middleX, rect.top),
		UvResizeHandle.TopRight to UvPoint(rect.right, rect.top),
		UvResizeHandle.Right to UvPoint(rect.right, middleY),
		UvResizeHandle.BottomRight to UvPoint(rect.right, rect.bottom),
		UvResizeHandle.Bottom to UvPoint(middleX, rect.bottom),
		UvResizeHandle.BottomLeft to UvPoint(rect.left, rect.bottom),
		UvResizeHandle.Left to UvPoint(rect.left, middleY),
	)
}

/**
 * Finds the resize handle under a pointer position.
 *
 * @param UvRectF rect The rectangle whose handles are tested.
 * @param UvPoint point The pointer position in canvas pixels.
 * @param Float radius The hit radius around each handle in canvas pixels.
 * @return UvResizeHandle? The handle under the pointer, or null when none is close enough.
 */
internal fun uvHandleAt(rect: UvRectF, point: UvPoint, radius: Float): UvResizeHandle? {
	for ((handle, handlePoint) in uvHandlePoints(rect)) {
		if (abs(point.x - handlePoint.x) <= radius && abs(point.y - handlePoint.y) <= radius) {
			return handle
		}
	}

	return null
}

/**
 * Converts one pointer drag movement into whole or fine texture pixel steps.
 *
 * @param Double deltaCanvasX The horizontal pointer movement in canvas pixels.
 * @param Double deltaCanvasY The vertical pointer movement in canvas pixels.
 * @param Double boxWidth The texture box width in canvas pixels.
 * @param Double boxHeight The texture box height in canvas pixels.
 * @param Double pixelsWidth The texture pixel width across the box.
 * @param Double pixelsHeight The texture pixel height down the box.
 * @param Boolean shiftPressed Whether fine tenth-pixel steps are requested.
 * @param Double remainderX The unconsumed horizontal pixel remainder.
 * @param Double remainderY The unconsumed vertical pixel remainder.
 * @return UvDragStep The texture pixel movement and remaining remainder.
 */
internal fun computeUvDragStep(
	deltaCanvasX: Double,
	deltaCanvasY: Double,
	boxWidth: Double,
	boxHeight: Double,
	pixelsWidth: Double,
	pixelsHeight: Double,
	shiftPressed: Boolean,
	remainderX: Double,
	remainderY: Double,
): UvDragStep {
	val rawX = remainderX + if (boxWidth > 0.0) deltaCanvasX / boxWidth * pixelsWidth else 0.0
	val rawY = remainderY + if (boxHeight > 0.0) deltaCanvasY / boxHeight * pixelsHeight else 0.0

	if (shiftPressed) {
		return UvDragStep(rawX * 0.1, rawY * 0.1, 0.0, 0.0)
	}

	val stepX = rawX.toInt().toDouble()
	val stepY = rawY.toInt().toDouble()

	return UvDragStep(stepX, stepY, rawX - stepX, rawY - stepY)
}

/**
 * Snaps one UV coordinate to the nearest texture pixel grid line.
 *
 * @param Double value The UV coordinate in voxel units.
 * @param Double pixelsPerVoxel The texture pixels per voxel scale.
 * @return Double The snapped coordinate.
 */
internal fun snapUvValue(value: Double, pixelsPerVoxel: Double): Double =
	if (pixelsPerVoxel <= 0.0) {
		value
	} else {
		(value * pixelsPerVoxel).roundToLong() / pixelsPerVoxel
	}

/**
 * Shifts a face rectangle by a UV delta while keeping its size.
 *
 * @param Face face The face to move.
 * @param Double deltaU The horizontal UV delta in voxel units.
 * @param Double deltaV The vertical UV delta in voxel units.
 * @return Face The moved face.
 */
internal fun moveFaceUv(face: Face, deltaU: Double, deltaV: Double): Face =
	face.copy(
		textureU = face.textureU + deltaU,
		textureV = face.textureV + deltaV,
		textureUEnd = face.textureUEnd + deltaU,
		textureVEnd = face.textureVEnd + deltaV,
	)

/**
 * Resizes a face rectangle from one handle and turns off automatic UV sizing.
 *
 * @param Face face The face to resize.
 * @param UvResizeHandle handle The handle whose edges move.
 * @param Double deltaU The horizontal UV delta in voxel units.
 * @param Double deltaV The vertical UV delta in voxel units.
 * @param Double pixelsPerVoxelU The horizontal texture pixels per voxel scale.
 * @param Double pixelsPerVoxelV The vertical texture pixels per voxel scale.
 * @return Face The resized face with auto-UV disabled.
 */
internal fun resizeFaceUv(
	face: Face,
	handle: UvResizeHandle,
	deltaU: Double,
	deltaV: Double,
	pixelsPerVoxelU: Double,
	pixelsPerVoxelV: Double,
): Face {
	val minimumU = if (pixelsPerVoxelU > 0.0) 1.0 / pixelsPerVoxelU else 0.0
	val minimumV = if (pixelsPerVoxelV > 0.0) 1.0 / pixelsPerVoxelV else 0.0
	var startU = if (handle.movesStartU) face.textureU + deltaU else face.textureU
	var endU = if (handle.movesEndU) face.textureUEnd + deltaU else face.textureUEnd
	var startV = if (handle.movesStartV) face.textureV + deltaV else face.textureV
	var endV = if (handle.movesEndV) face.textureVEnd + deltaV else face.textureVEnd

	if (endU < startU + minimumU) {
		if (handle.movesStartU) {
			startU = endU - minimumU
		} else {
			endU = startU + minimumU
		}
	}

	if (endV < startV + minimumV) {
		if (handle.movesStartV) {
			startV = endV - minimumV
		} else {
			endV = startV + minimumV
		}
	}

	return face.copy(
		textureU = startU,
		textureV = startV,
		textureUEnd = endU,
		textureVEnd = endV,
		autoUV = false,
	)
}

/**
 * Draws the complete UV sidebar layout.
 *
 * @param UvSidebarLayout layout The layout to draw.
 * @param TextMeasurer textMeasurer The text measurer used for labels.
 * @param EditorUiColors colors The active shell palette.
 * @param Map<TextureCode, ImageBitmap> textureBitmaps The decoded texture images keyed by texture code.
 */
private fun DrawScope.drawUvSidebar(
	layout: UvSidebarLayout,
	textMeasurer: TextMeasurer,
	colors: EditorUiColors,
	textureBitmaps: Map<TextureCode, ImageBitmap>,
) {
	val labelStyle = TextStyle(color = colors.textMuted, fontSize = 10.sp)
	val panelLabelStyle = TextStyle(color = colors.text, fontSize = 10.sp)
	val missingPanelLabelStyle = TextStyle(color = colors.signalBad, fontSize = 10.sp)
	val gridSpacing = 16f
	val majorGridEvery = 4

	for (panel in layout.panels) {
		val boxTopLeft = Offset(panel.box.left, panel.box.top)
		val boxSize = Size(panel.box.width.coerceAtLeast(0f), panel.box.height.coerceAtLeast(0f))
		drawRect(color = colors.viewportGridBackground, topLeft = boxTopLeft, size = boxSize)

		clipRect(
			left = panel.box.left,
			top = panel.box.top,
			right = panel.box.right,
			bottom = panel.box.bottom,
		) {
			var columnIndex = 1
			var gridX = panel.box.left + gridSpacing

			while (gridX < panel.box.right) {
				val isMajor = columnIndex % majorGridEvery == 0
				drawLine(
					color = if (isMajor) colors.viewportGridLineMajor else colors.viewportGridLineMinor,
					start = Offset(gridX, panel.box.top),
					end = Offset(gridX, panel.box.bottom),
					strokeWidth = 1f,
				)
				gridX += gridSpacing
				columnIndex += 1
			}

			var rowIndex = 1
			var gridY = panel.box.top + gridSpacing

			while (gridY < panel.box.bottom) {
				val isMajor = rowIndex % majorGridEvery == 0
				drawLine(
					color = if (isMajor) colors.viewportGridLineMajor else colors.viewportGridLineMinor,
					start = Offset(panel.box.left, gridY),
					end = Offset(panel.box.right, gridY),
					strokeWidth = 1f,
				)
				gridY += gridSpacing
				rowIndex += 1
			}

			val textureBitmap = panel.textureCode?.let { code -> textureBitmaps[code] }

			if (textureBitmap != null) {
				drawImage(
					image = textureBitmap,
					srcOffset = IntOffset.Zero,
					srcSize = IntSize(textureBitmap.width, textureBitmap.height),
					dstOffset = IntOffset(panel.box.left.roundToInt(), panel.box.top.roundToInt()),
					dstSize =
						IntSize(
							boxSize.width.roundToInt().coerceAtLeast(1),
							boxSize.height.roundToInt().coerceAtLeast(1),
						),
					filterQuality = FilterQuality.None,
				)
			}

			for (face in panel.faces) {
				val topLeft = Offset(face.rect.left, face.rect.top)
				val size = Size(face.rect.width.coerceAtLeast(0f), face.rect.height.coerceAtLeast(0f))
				val fillColor =
					when {
						face.selectedFace -> {
							colors.accent.copy(alpha = 0.55f)
						}

						face.selectedElement -> {
							colors.selection.copy(alpha = 0.30f)
						}

						else -> {
							colors.selection.copy(alpha = 0.12f)
						}
					}
				drawRect(color = fillColor, topLeft = topLeft, size = size)
				val borderColor =
					when {
						face.selectedFace -> {
							colors.accent
						}

						face.selectedElement -> {
							colors.selectionText
						}

						else -> {
							colors.textMuted
						}
					}
				val strokeWidth = if (face.selectedFace || face.selectedElement) 2f else 1f
				drawRect(color = borderColor, topLeft = topLeft, size = size, style = Stroke(width = strokeWidth))
			}
		}

		drawRect(color = colors.panelBorder, topLeft = boxTopLeft, size = boxSize, style = Stroke(width = 1f))
		drawRect(
			color = colors.guideLine,
			topLeft = Offset(panel.box.left + 1f, panel.box.top + 1f),
			size = Size((panel.box.width - 2f).coerceAtLeast(0f), (panel.box.height - 2f).coerceAtLeast(0f)),
			style = Stroke(width = 1f),
		)

		for (face in panel.faces) {
			val label = face.label

			if (label != null) {
				val measured = textMeasurer.measure(text = label, style = labelStyle)
				val centerX = (face.rect.left + face.rect.right) / 2f
				val centerY = (face.rect.top + face.rect.bottom) / 2f
				drawText(
					textLayoutResult = measured,
					topLeft = Offset(centerX - measured.size.width / 2f, centerY - measured.size.height / 2f),
				)
			}
		}

		val panelLabelStyleForPanel = if (panel.textureCode == null) missingPanelLabelStyle else panelLabelStyle
		val panelLabel = textMeasurer.measure(text = panel.label, style = panelLabelStyleForPanel)
		drawText(
			textLayoutResult = panelLabel,
			topLeft = Offset(panel.box.left + 4f, panel.box.top + 4f),
		)

		val selectedFace = panel.faces.firstOrNull { face -> face.selectedFace }

		if (selectedFace != null) {
			for ((_, handlePoint) in uvHandlePoints(selectedFace.rect)) {
				drawRect(
					color = colors.accent,
					topLeft = Offset(handlePoint.x - 3f, handlePoint.y - 3f),
					size = Size(6f, 6f),
				)
			}
		}
	}
}

/**
 * The left UV editor sidebar drawing the texture and per-element UV rectangles.
 *
 * @param EditorSession session The editing session holding the UV state.
 * @param AppState appState The shell state supplying UV-related settings.
 * @param Modifier modifier The modifier applied to the panel.
 */
@Composable
fun LeftUVSidebar(session: EditorSession, appState: AppState, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val settings by appState.settings.collectAsState()
	val textureRevision by appState.textureRevision.collectAsState()
	val colors = LocalEditorUiColors.current
	var canvasSize by remember { mutableStateOf(IntSize.Zero) }
	val textureBitmaps =
		remember(state.document.texturesByCode, settings.texturePath, textureRevision) {
			state.document.texturesByCode.keys
				.mapNotNull { code ->
					val bitmap = appState.textureBitmap(code)

					if (bitmap != null) {
						code to bitmap
					} else {
						null
					}
				}.toMap()
		}
	val layout =
		buildUvSidebarLayout(
			document = state.document,
			selection = state.selection,
			context = session.uvContext(),
			canvasWidth = canvasSize.width.toFloat(),
			canvasHeight = canvasSize.height.toFloat(),
			showNames = settings.uvShowNames,
		)
	val textMeasurer = rememberTextMeasurer()

	Box(
		modifier = modifier.background(colors.panelBackground).onSizeChanged { newSize -> canvasSize = newSize },
	) {
		Canvas(
			modifier =
				Modifier
					.fillMaxSize()
					.pointerInput(session) {
						awaitPointerEventScope {
							var dragging = false
							var historyOpen = false
							var dragElementId: ElementId? = null
							var dragSide: BlockFacing? = null
							var dragHandle: UvResizeHandle? = null
							var dragEntityMode = false
							var dragAutoUnwrap = true
							var dragPanelBox = UvRectF(0f, 0f, 0f, 0f)
							var dragPixelsWidth = 1.0
							var dragPixelsHeight = 1.0
							var dragScaleU = 1.0
							var dragScaleV = 1.0
							var lastPosition = Offset.Zero
							var remainderX = 0.0
							var remainderY = 0.0

							while (true) {
								val event = awaitPointerEvent(PointerEventPass.Main)
								val change = event.changes.firstOrNull() ?: continue
								val primary = event.buttons.isPrimaryPressed
								val secondary = event.buttons.isSecondaryPressed
								val position = change.position

								if (!dragging && (primary || secondary)) {
									val document = session.document
									val context = session.uvContext()
									val currentLayout =
										buildUvSidebarLayout(
											document = document,
											selection = session.selection,
											context = context,
											canvasWidth = size.width.toFloat(),
											canvasHeight = size.height.toFloat(),
											showNames = appState.settings.value.uvShowNames,
										)
									val hit = hitTestUv(currentLayout, UvPoint(position.x, position.y))

									if (hit != null) {
										val element = document.findElement(hit.face.elementId)

										if (element != null) {
											val face = element.face(hit.face.side)

											if (session.selection.selectedElementId != hit.face.elementId) {
												session.selectElement(hit.face.elementId)
											}

											if (session.selection.selectedFace != hit.face.side) {
												session.selectFace(hit.face.side)
											}

											val point = UvPoint(position.x, position.y)
											val handle =
												if (secondary) {
													uvHandleAt(hit.face.rect, point, 7f) ?: UvResizeHandle.BottomRight
												} else {
													uvHandleAt(hit.face.rect, point, 7f)
												}
											val scale = face.voxelToPixelScale(context)
											val voxelSize = textureVoxelSize(document, face.textureCode)
											dragElementId = hit.face.elementId
											dragSide = hit.face.side
											dragHandle = handle
											dragEntityMode = context.entityTextureMode
											dragAutoUnwrap = element.autoUnwrap
											dragPanelBox = hit.panel.box
											dragPixelsWidth = (voxelSize.width * scale.width).coerceAtLeast(1.0)
											dragPixelsHeight = (voxelSize.height * scale.height).coerceAtLeast(1.0)
											dragScaleU = scale.width.coerceAtLeast(0.000001)
											dragScaleV = scale.height.coerceAtLeast(0.000001)
											lastPosition = position
											remainderX = 0.0
											remainderY = 0.0
											session.beginMultichangeHistoryState()
											historyOpen = true
											dragging = true
											change.consume()
										}
									}
								} else if (dragging) {
									if (!primary && !secondary) {
										if (historyOpen) {
											session.endMultichangeHistoryState()
											historyOpen = false
										}

										dragging = false
										dragElementId = null
										dragSide = null
										dragHandle = null
										change.consume()
									} else {
										val deltaCanvasX = (position.x - lastPosition.x).toDouble()
										val deltaCanvasY = (position.y - lastPosition.y).toDouble()
										lastPosition = position

										if (deltaCanvasX != 0.0 || deltaCanvasY != 0.0) {
											val shiftPressed = event.keyboardModifiers.isShiftPressed
											val controlPressed = event.keyboardModifiers.isCtrlPressed
											val step =
												computeUvDragStep(
													deltaCanvasX = deltaCanvasX,
													deltaCanvasY = deltaCanvasY,
													boxWidth = dragPanelBox.width.toDouble(),
													boxHeight = dragPanelBox.height.toDouble(),
													pixelsWidth = dragPixelsWidth,
													pixelsHeight = dragPixelsHeight,
													shiftPressed = shiftPressed,
													remainderX = remainderX,
													remainderY = remainderY,
												)
											remainderX = step.remainderX
											remainderY = step.remainderY
											val deltaU = step.pixelDeltaX / dragScaleU
											val deltaV = step.pixelDeltaY / dragScaleV
											val elementId = dragElementId
											val side = dragSide

											if (elementId != null && side != null && (deltaU != 0.0 || deltaV != 0.0)) {
												val handle = dragHandle

												if (handle != null) {
													session.updateElement(elementId) { current ->
														var updatedFace =
															resizeFaceUv(
																face = current.face(side),
																handle = handle,
																deltaU = deltaU,
																deltaV = deltaV,
																pixelsPerVoxelU = dragScaleU,
																pixelsPerVoxelV = dragScaleV,
															)

														if (controlPressed) {
															updatedFace =
																updatedFace.copy(
																	textureU = snapUvValue(updatedFace.textureU, dragScaleU),
																	textureV = snapUvValue(updatedFace.textureV, dragScaleV),
																	textureUEnd = snapUvValue(updatedFace.textureUEnd, dragScaleU),
																	textureVEnd = snapUvValue(updatedFace.textureVEnd, dragScaleV),
																)
														}

														current.copy(faces = current.faces + (side to updatedFace))
													}
												} else if (dragEntityMode && dragAutoUnwrap) {
													val context = session.uvContext()
													session.updateElement(elementId) { current ->
														val nextStartU =
															if (controlPressed) {
																snapUvValue(current.texUStart + deltaU, dragScaleU)
															} else {
																current.texUStart + deltaU
															}
														val nextStartV =
															if (controlPressed) {
																snapUvValue(current.texVStart + deltaV, dragScaleV)
															} else {
																current.texVStart + deltaV
															}
														current.withTexUVStart(nextStartU, nextStartV, context)
													}
												} else {
													val context = session.uvContext()
													session.updateElement(elementId) { current ->
														var moved = moveFaceUv(current.face(side), deltaU, deltaV)

														if (controlPressed) {
															moved =
																moved.copy(
																	textureU = snapUvValue(moved.textureU, dragScaleU),
																	textureV = snapUvValue(moved.textureV, dragScaleV),
																	textureUEnd = snapUvValue(moved.textureUEnd, dragScaleU),
																	textureVEnd = snapUvValue(moved.textureVEnd, dragScaleV),
																)
														}

														val updatedElement = current.copy(faces = current.faces + (side to moved))

														if (dragEntityMode) {
															updatedElement
														} else {
															updatedElement.updateUV(context)
														}
													}
												}
											}

											change.consume()
										}
									}
								}
							}
						}
					},
		) {
			drawUvSidebar(layout = layout, textMeasurer = textMeasurer, colors = colors, textureBitmaps = textureBitmaps)
		}

		if (layout.panels.isEmpty()) {
			Text(
				text = UiStrings.uvEmpty,
				style = LocalEditorTypography.current.bodySmall,
				color = colors.textMuted,
				modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
			)
		}
	}
}