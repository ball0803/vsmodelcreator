package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.ModelMeshBuilder
import at.vintagestory.modelcreator.render.Vec3
import at.vintagestory.modelcreator.render.project
import at.vintagestory.modelcreator.render.worldFrameOf
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.math.max
import kotlin.math.min

/** How a box selection combines its hits with the existing selection. */
enum class BoxSelectionMode {
	/** Replace the selection with the box hits. */
	Replace,

	/** Add the box hits to the existing selection. */
	Add,

	/** Remove the box hits from the existing selection. */
	Remove,
}

/**
 * A normalized viewport marquee rectangle in pixels.
 *
 * @property Double minimumX The left edge.
 * @property Double minimumY The top edge.
 * @property Double maximumX The right edge.
 * @property Double maximumY The bottom edge.
 */
data class BoxSelectionRect(
	val minimumX: Double,
	val minimumY: Double,
	val maximumX: Double,
	val maximumY: Double,
) {
	/** The rectangle width in pixels. */
	val width: Double
		get() = maximumX - minimumX

	/** The rectangle height in pixels. */
	val height: Double
		get() = maximumY - minimumY

	/**
	 * Reports whether a point lies inside the rectangle inclusive of its edges.
	 *
	 * @param Double pointX The point X coordinate.
	 * @param Double pointY The point Y coordinate.
	 * @return Boolean True when inside.
	 */
	fun contains(pointX: Double, pointY: Double): Boolean =
		pointX >= minimumX && pointX <= maximumX && pointY >= minimumY && pointY <= maximumY

	/**
	 * Reports whether this rectangle intersects another inclusive of touching edges.
	 *
	 * @param BoxSelectionRect other The other rectangle.
	 * @return Boolean True when the rectangles overlap or touch.
	 */
	fun intersects(other: BoxSelectionRect): Boolean =
		minimumX <= other.maximumX &&
			maximumX >= other.minimumX &&
			minimumY <= other.maximumY &&
			maximumY >= other.minimumY
}

/**
 * Normalizes two drag corners into a top-left/bottom-right marquee rectangle.
 *
 * @param ScreenPosition start The drag-start pointer.
 * @param ScreenPosition current The current pointer.
 * @return BoxSelectionRect The normalized rectangle.
 */
fun boxSelectionRect(start: ScreenPosition, current: ScreenPosition): BoxSelectionRect =
	BoxSelectionRect(
		minimumX = min(start.x, current.x),
		minimumY = min(start.y, current.y),
		maximumX = max(start.x, current.x),
		maximumY = max(start.y, current.y),
	)

/**
 * The projected screen bounds and center of one element.
 *
 * @property ElementId elementId The element id.
 * @property Double minimumX The leftmost projected corner.
 * @property Double minimumY The topmost projected corner.
 * @property Double maximumX The rightmost projected corner.
 * @property Double maximumY The bottommost projected corner.
 * @property Double centerX The projected bounding-box center X.
 * @property Double centerY The projected bounding-box center Y.
 * @property Double depth The projected center depth, smaller being closer to the viewer.
 */
data class ProjectedElementBounds(
	val elementId: ElementId,
	val minimumX: Double,
	val minimumY: Double,
	val maximumX: Double,
	val maximumY: Double,
	val centerX: Double,
	val centerY: Double,
	val depth: Double,
) {
	/** The screen bounds as a rectangle. */
	val rect: BoxSelectionRect
		get() = BoxSelectionRect(minimumX, minimumY, maximumX, maximumY)
}

/**
 * Projects one element's eight world-space corners into viewport pixels.
 *
 * Elements with no projected corner (for example everything behind the camera) return null.  Visible
 * corners that fall behind the camera are omitted, leaving the bounds of the projected front corners.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param List<Element> rootElements The document forest for the world transform walk.
 * @param Element element The element to project.
 * @return ProjectedElementBounds? The projected bounds, or null when nothing projects.
 */
fun projectElementBounds(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	rootElements: List<Element>,
	element: Element,
): ProjectedElementBounds? {
	val frame = ModelMeshBuilder.worldFrameOf(rootElements, element.name) ?: return null
	val width = element.width
	val height = element.height
	val depth = element.depth
	val cornerCoordinatesX = listOf(0.0, width)
	val cornerCoordinatesY = listOf(0.0, height)
	val cornerCoordinatesZ = listOf(0.0, depth)
	var minimumX = Double.POSITIVE_INFINITY
	var minimumY = Double.POSITIVE_INFINITY
	var maximumX = Double.NEGATIVE_INFINITY
	var maximumY = Double.NEGATIVE_INFINITY
	var projectedCornerCount = 0

	for (cornerX in cornerCoordinatesX) {
		for (cornerY in cornerCoordinatesY) {
			for (cornerZ in cornerCoordinatesZ) {
				val worldPoint = frame.worldTransform.transformPoint(Vec3(cornerX, cornerY, cornerZ))
				val projected = camera.project(worldPoint, viewportWidth, viewportHeight) ?: continue

				projectedCornerCount += 1
				minimumX = min(minimumX, projected.x)
				minimumY = min(minimumY, projected.y)
				maximumX = max(maximumX, projected.x)
				maximumY = max(maximumY, projected.y)
			}
		}
	}

	if (projectedCornerCount == 0) {
		return null
	}

	val centerWorld = frame.worldTransform.transformPoint(Vec3(width * 0.5, height * 0.5, depth * 0.5))
	val centerProjected = camera.project(centerWorld, viewportWidth, viewportHeight)

	return ProjectedElementBounds(
		elementId = element.name,
		minimumX = minimumX,
		minimumY = minimumY,
		maximumX = maximumX,
		maximumY = maximumY,
		centerX = (minimumX + maximumX) * 0.5,
		centerY = (minimumY + maximumY) * 0.5,
		depth = centerProjected?.depth ?: Double.POSITIVE_INFINITY,
	)
}

/**
 * Finds the visible main elements selected by a marquee rectangle, ordered topmost/nearest first.
 *
 * An element is selected when its projected bounding-box center lies inside the box or its projected
 * bounds intersect the box (inclusive of edges); elements with `renderInEditor` false are skipped.
 *
 * @param Camera camera The orbit camera.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @param List<Element> rootElements The document forest.
 * @param BoxSelectionRect rect The marquee rectangle in viewport pixels.
 * @return List<ElementId> The selected element ids ordered nearest/topmost first, ties in tree order.
 */
fun elementsInBoxSelection(
	camera: Camera,
	viewportWidth: Int,
	viewportHeight: Int,
	rootElements: List<Element>,
	rect: BoxSelectionRect,
): List<ElementId> {
	if (viewportWidth <= 0 || viewportHeight <= 0 || (rect.width <= 0.0 && rect.height <= 0.0)) {
		return emptyList()
	}

	val matched = mutableListOf<ProjectedElementBounds>()

	for (element in flattenElements(rootElements)) {
		if (!element.renderInEditor) {
			continue
		}

		val bounds = projectElementBounds(camera, viewportWidth, viewportHeight, rootElements, element) ?: continue
		val centerInside = rect.contains(bounds.centerX, bounds.centerY)

		if (centerInside || rect.intersects(bounds.rect)) {
			matched.add(bounds)
		}
	}

	return matched
		.sortedBy { bounds -> bounds.depth }
		.map { bounds -> bounds.elementId }
}

/**
 * Combines ordered box hits with the existing selection and chooses the active element.
 *
 * @param Set<ElementId> currentIds The existing selected element ids.
 * @param ElementId? currentActive The existing active element id.
 * @param List<ElementId> orderedHits The box hits in nearest/topmost-first order.
 * @param BoxSelectionMode mode Whether the box replaces, adds, or removes.
 * @return BoxSelectionOutcome The resulting selection set and active element.
 */
fun applyBoxSelection(
	currentIds: Set<ElementId>,
	currentActive: ElementId?,
	orderedHits: List<ElementId>,
	mode: BoxSelectionMode,
): BoxSelectionOutcome {
	val nextIds: Set<ElementId> =
		when (mode) {
			BoxSelectionMode.Replace -> {
				LinkedHashSet(orderedHits)
			}

			BoxSelectionMode.Add -> {
				LinkedHashSet(currentIds).apply { addAll(orderedHits) }
			}

			BoxSelectionMode.Remove -> {
				LinkedHashSet(currentIds).apply { removeAll(orderedHits.toSet()) }
			}
		}
	val activeId =
		when (mode) {
			BoxSelectionMode.Replace -> {
				orderedHits.firstOrNull { hit -> hit in nextIds }
			}

			BoxSelectionMode.Add -> {
				orderedHits.firstOrNull { hit -> hit in nextIds }
					?: currentActive?.takeIf { active -> active in nextIds }
					?: nextIds.firstOrNull()
			}

			BoxSelectionMode.Remove -> {
				currentActive?.takeIf { active -> active in nextIds }
					?: orderedHits.firstOrNull { hit -> hit in nextIds }
					?: nextIds.firstOrNull()
			}
		}

	return BoxSelectionOutcome(nextIds, activeId)
}

/**
 * The resulting multi-selection from one box selection gesture.
 *
 * @property Set<ElementId> selectedIds The selected element ids.
 * @property ElementId? activeId The active element id, or null when nothing is selected.
 */
data class BoxSelectionOutcome(val selectedIds: Set<ElementId>, val activeId: ElementId?)

/**
 * Flattens the element forest depth-first in document order.
 *
 * @param List<Element> roots The root elements.
 * @return List<Element> Every element in tree order.
 */
private fun flattenElements(roots: List<Element>): List<Element> {
	val flattened = mutableListOf<Element>()

	for (root in roots) {
		flattenInto(root, flattened)
	}

	return flattened
}

/**
 * Appends one element subtree to a flattened list.
 *
 * @param Element element The element to append.
 * @param MutableList<Element> target The sink list.
 */
private fun flattenInto(element: Element, target: MutableList<Element>) {
	target.add(element)

	for (child in element.children) {
		flattenInto(child, target)
	}
}