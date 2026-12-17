package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * The accumulated parent and world transforms of one element in a static element forest.
 *
 * @property Mat4 parentTransform The transform accumulated from the element's ancestors and placement parent.
 * @property Mat4 worldTransform The parent transform multiplied by the element's own local transform.
 */
data class ElementWorldFrame(val parentTransform: Mat4, val worldTransform: Mat4)

/**
 * Resolves one element's parent and world transforms in the static element forest.
 *
 * The walk mirrors the mesh builder's placement rules: tree children inherit their parent's geometry,
 * step children are visited from their step parent, and attachment-point children receive the attachment
 * point's rotation and position offset.  Returned transforms carry no animation frame offsets, so the
 * frame matches the static document pose the viewport gizmo edits.
 *
 * @param List<Element> rootElements The document root elements.
 * @param ElementId elementId The element to resolve.
 * @param Mat4 rootTransform The transform applied before the roots.
 * @return ElementWorldFrame? The resolved frame, or null when the element is absent.
 */
fun ModelMeshBuilder.worldFrameOf(
	rootElements: List<Element>,
	elementId: ElementId,
	rootTransform: Mat4 = Mat4.identity(),
): ElementWorldFrame? {
	val elementsById = LinkedHashMap<ElementId, Element>()

	for (rootElement in rootElements) {
		collectElement(rootElement, elementsById)
	}

	val target = elementsById[elementId] ?: return null
	val stepChildrenByParent = LinkedHashMap<ElementId, MutableList<Element>>()

	for (element in elementsById.values) {
		val stepParentId = resolvedStepParentId(element, elementsById)

		if (stepParentId != null) {
			stepChildrenByParent.getOrPut(stepParentId) { mutableListOf() }.add(element)
		}
	}

	val attachmentChildIds = LinkedHashSet<ElementId>()

	for (element in elementsById.values) {
		for (point in element.attachmentPoints) {
			attachmentChildIds.addAll(point.stepChildIds)
		}
	}

	for (rootElement in rootElements) {
		if (rootElement.name in attachmentChildIds) {
			continue
		}

		val found =
			visitElementFrame(
				element = rootElement,
				parentTransform = rootTransform,
				targetId = target.name,
				elementsById = elementsById,
				stepChildrenByParent = stepChildrenByParent,
				ancestors = emptySet(),
			)

		if (found != null) {
			return found
		}
	}

	return null
}

/**
 * Collects an element and its tree children into the id lookup.
 *
 * @param Element element The element to collect.
 * @param MutableMap<ElementId, Element> elementsById The lookup receiving each element.
 */
private fun collectElement(element: Element, elementsById: MutableMap<ElementId, Element>) {
	elementsById.putIfAbsent(element.name, element)

	for (child in element.children) {
		collectElement(child, elementsById)
	}
}

/**
 * Resolves a step-parent id only when it names a different element in the forest.
 *
 * @param Element element The element whose step parent is checked.
 * @param Map<ElementId, Element> elementsById The forest lookup.
 * @return ElementId? The resolvable step-parent id, or null.
 */
private fun resolvedStepParentId(element: Element, elementsById: Map<ElementId, Element>): ElementId? {
	val stepParentId = element.stepParentId ?: return null

	if (stepParentId == element.name || !elementsById.containsKey(stepParentId)) {
		return null
	}

	return stepParentId
}

/**
 * Builds one element's static local transform, matching the mesh walk's object pose.
 *
 * @param Element element The element to transform.
 * @return Mat4 The element-local transform into its parent's coordinate space.
 */
private fun staticLocalTransform(element: Element): Mat4 =
	Mat4
		.identity()
		.translate(element.originX, element.originY, element.originZ)
		.rotateXDegrees(element.rotationX)
		.rotateYDegrees(element.rotationY)
		.rotateZDegrees(element.rotationZ)
		.translate(-element.originX, -element.originY, -element.originZ)
		.translate(element.from.x, element.from.y, element.from.z)

/**
 * Walks the element placements until the target element is found.
 *
 * @param Element element The element being visited.
 * @param Mat4 parentTransform The accumulated transform of the element's parent placement.
 * @param ElementId targetId The element id being resolved.
 * @param Map<ElementId, Element> elementsById The forest lookup.
 * @param Map<ElementId, List<Element>> stepChildrenByParent The step children grouped by parent id.
 * @param Set<ElementId> ancestors The active recursion path for cycle protection.
 * @return ElementWorldFrame? The target's frame, or null when this branch does not contain it.
 */
private fun visitElementFrame(
	element: Element,
	parentTransform: Mat4,
	targetId: ElementId,
	elementsById: Map<ElementId, Element>,
	stepChildrenByParent: Map<ElementId, List<Element>>,
	ancestors: Set<ElementId>,
): ElementWorldFrame? {
	if (element.name in ancestors) {
		return null
	}

	val worldTransform = parentTransform.multiply(staticLocalTransform(element))

	if (element.name == targetId) {
		return ElementWorldFrame(parentTransform, worldTransform)
	}

	val nextAncestors = ancestors + element.name

	for (child in element.children) {
		if (resolvedStepParentId(child, elementsById) != null) {
			continue
		}

		val found = visitElementFrame(child, worldTransform, targetId, elementsById, stepChildrenByParent, nextAncestors)

		if (found != null) {
			return found
		}
	}

	for (stepChild in stepChildrenByParent[element.name].orEmpty()) {
		if (stepChild.name == element.name) {
			continue
		}

		val found = visitElementFrame(stepChild, worldTransform, targetId, elementsById, stepChildrenByParent, nextAncestors)

		if (found != null) {
			return found
		}
	}

	for (point in element.attachmentPoints) {
		val attachmentTransform =
			Mat4
				.identity()
				.rotateXDegrees(point.rotationX)
				.rotateYDegrees(point.rotationY)
				.rotateZDegrees(point.rotationZ)
				.translate(point.posX - 8.0, point.posY, point.posZ - 8.0)
		val childTransform = worldTransform.multiply(attachmentTransform)

		for (childId in point.stepChildIds) {
			val child = elementsById[childId]

			if (child == null || child.name == element.name) {
				continue
			}

			val found = visitElementFrame(child, childTransform, targetId, elementsById, stepChildrenByParent, nextAncestors)

			if (found != null) {
				return found
			}
		}
	}

	return null
}