package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * Flattens a forest of elements into pre-order, so a parent precedes its children.
 *
 * @return List<Element> Every element in the forest, in pre-order.
 */
fun List<Element>.flattenElements(): List<Element> {
	val result = ArrayList<Element>()
	val stack = ArrayList<Element>()

	for (index in indices.reversed()) {
		stack.add(this[index])
	}

	while (stack.isNotEmpty()) {
		val element = stack.removeAt(stack.size - 1)
		result.add(element)

		for (childIndex in element.children.indices.reversed()) {
			stack.add(element.children[childIndex])
		}
	}

	return result
}

/**
 * Finds an element by its document name.
 *
 * @param ElementId elementId The element id to find.
 * @return Element? The element, or null when no element carries that id.
 */
fun List<Element>.findElementInTree(elementId: ElementId): Element? {
	for (element in this) {
		if (element.name == elementId) {
			return element
		}

		val childMatch = element.children.findElementInTree(elementId)

		if (childMatch != null) {
			return childMatch
		}
	}

	return null
}

/**
 * Replaces the element with the supplied id by applying a transform to it.
 *
 * @param ElementId elementId The element id to replace.
 * @param Function transform The transform applied to the matching element.
 * @return List<Element>? The updated forest, or null when no element carries that id.
 */
fun List<Element>.replaceElementInTree(elementId: ElementId, transform: (Element) -> Element): List<Element>? {
	val updated = ArrayList<Element>(size)
	var found = false

	for (element in this) {
		if (element.name == elementId) {
			found = true
			updated.add(transform(element))

			continue
		}

		val updatedChildren = element.children.replaceElementInTree(elementId, transform)

		if (updatedChildren != null) {
			found = true
			updated.add(element.copy(children = updatedChildren))
		} else {
			updated.add(element)
		}
	}

	return if (found) updated else null
}

/**
 * Removes the element with the supplied id and its whole subtree.
 *
 * @param ElementId elementId The element id to remove.
 * @return List<Element>? The updated forest, or null when no element carries that id.
 */
fun List<Element>.removeElementFromTree(elementId: ElementId): List<Element>? {
	val updated = ArrayList<Element>(size)
	var removed = false

	for (element in this) {
		if (element.name == elementId) {
			removed = true

			continue
		}

		val updatedChildren = element.children.removeElementFromTree(elementId)

		if (updatedChildren != null) {
			removed = true
			updated.add(element.copy(children = updatedChildren))
		} else {
			updated.add(element)
		}
	}

	return if (removed) updated else null
}

/**
 * Appends a child to the element with the supplied parent id.
 *
 * @param ElementId parentId The parent element id.
 * @param Element child The child to append.
 * @return List<Element>? The updated forest, or null when no element carries that parent id.
 */
fun List<Element>.addChildToElement(parentId: ElementId, child: Element): List<Element>? {
	val updated = ArrayList<Element>(size)
	var found = false

	for (element in this) {
		if (element.name == parentId) {
			found = true
			updated.add(element.copy(children = element.children + child))

			continue
		}

		val updatedChildren = element.children.addChildToElement(parentId, child)

		if (updatedChildren != null) {
			found = true
			updated.add(element.copy(children = updatedChildren))
		} else {
			updated.add(element)
		}
	}

	return if (found) updated else null
}

/**
 * Retargets every step-parent and attachment-point reference from one element id to another.
 *
 * @param ElementId oldId The id being renamed.
 * @param ElementId newId The replacement id.
 * @return List<Element> The forest with references rewritten.
 */
fun List<Element>.retargetElementReferences(oldId: ElementId, newId: ElementId): List<Element> =
	map { element ->
		val updatedChildren = element.children.retargetElementReferences(oldId, newId)
		val updatedStepParentId = if (element.stepParentId == oldId) newId else element.stepParentId
		val updatedAttachmentPoints =
			element.attachmentPoints.map { point ->
				if (oldId in point.stepChildIds) {
					point.copy(stepChildIds = point.stepChildIds.map { childId -> if (childId == oldId) newId else childId })
				} else {
					point
				}
			}

		element.copy(
			stepParentId = updatedStepParentId,
			attachmentPoints = updatedAttachmentPoints,
			children = updatedChildren,
		)
	}

/**
 * Clears every reference to elements that were removed from the forest.
 *
 * @param Set<ElementId> removedIds The ids of the removed elements.
 * @return List<Element> The forest with dangling references removed.
 */
fun List<Element>.clearReferencesToRemovedElements(removedIds: Set<ElementId>): List<Element> =
	map { element ->
		val updatedChildren = element.children.clearReferencesToRemovedElements(removedIds)
		val updatedStepParentId = if (element.stepParentId in removedIds) null else element.stepParentId
		val updatedAttachmentPoints =
			element.attachmentPoints.map { point ->
				if (point.stepChildIds.any { childId -> childId in removedIds }) {
					point.copy(stepChildIds = point.stepChildIds.filter { childId -> childId !in removedIds })
				} else {
					point
				}
			}

		element.copy(
			stepParentId = updatedStepParentId,
			attachmentPoints = updatedAttachmentPoints,
			children = updatedChildren,
		)
	}

/**
 * Lists the subtree rooted at this element, including the element itself.
 *
 * @return Set<ElementId> The ids of the element and its descendants.
 */
fun Element.subtreeIds(): Set<ElementId> = listOf(this).flattenElements().map { element -> element.name }.toSet()

/**
 * Finds an attachment point anywhere in the forest.
 *
 * @param AttachmentPointId code The attachment point code to find.
 * @return AttachmentPoint? The attachment point, or null when no element carries it.
 */
fun List<Element>.findAttachmentPointInTree(code: AttachmentPointId): AttachmentPoint? {
	for (element in flattenElements()) {
		val match = element.attachmentPoints.firstOrNull { point -> point.code == code }

		if (match != null) {
			return match
		}
	}

	return null
}

/**
 * Indexes step children by the id of the parent they name.
 *
 * @return Map<ElementId, List<Element>> The step children per parent id.
 */
fun List<Element>.stepChildrenByParent(): Map<ElementId, List<Element>> {
	val grouped = LinkedHashMap<ElementId, MutableList<Element>>()

	for (element in flattenElements()) {
		val parentId = element.stepParentId ?: continue
		val siblings = grouped.getOrPut(parentId) { ArrayList() }
		siblings.add(element)
	}

	return grouped.mapValues { (_, siblings) -> siblings.toList() }
}

/**
 * Gives an element and its descendants unique names against the names already in use.
 *
 * The Java algorithm always advances to the next number, so a fresh element named Cube1 becomes Cube2.
 *
 * @param Element element The element to rename.
 * @param MutableSet<ElementId> usedNames The names already taken, updated with the new names.
 * @return Element The element with unique names throughout its subtree.
 */
fun ensureUniqueElementNames(element: Element, usedNames: MutableSet<ElementId>): Element {
	val oldId = element.name
	val newId = nextUniqueElementName(oldId, usedNames)
	usedNames.add(newId)
	val renamedChildren =
		element.children.map { child ->
			val renamedChild = ensureUniqueElementNames(child, usedNames)

			if (renamedChild.stepParentId == oldId) {
				renamedChild.copy(stepParentId = newId)
			} else {
				renamedChild
			}
		}
	val renamedAttachmentPoints =
		element.attachmentPoints.map { point ->
			point.copy(stepChildIds = point.stepChildIds.map { childId -> if (childId == oldId) newId else childId })
		}

	return element.copy(
		name = newId,
		children = renamedChildren,
		attachmentPoints = renamedAttachmentPoints,
	)
}

/**
 * Picks the next unused name by appending the next integer after any trailing digits.
 *
 * @param ElementId baseName The current element name.
 * @param Set<ElementId> usedNames The names already taken.
 * @return ElementId A name that is not in the used set.
 */
private fun nextUniqueElementName(baseName: ElementId, usedNames: Set<ElementId>): ElementId {
	val name = baseName.value
	var digitStart = name.length

	while (digitStart > 1 && name[digitStart - 1].isDigit()) {
		digitStart--
	}

	val digits = name.substring(digitStart)
	val prefix = name.substring(0, digitStart)
	var nextNumber = digits.toIntOrNull()?.plus(1) ?: 2
	var candidate = ElementId(prefix + nextNumber)

	while (candidate in usedNames) {
		nextNumber++
		candidate = ElementId(prefix + nextNumber)
	}

	return candidate
}