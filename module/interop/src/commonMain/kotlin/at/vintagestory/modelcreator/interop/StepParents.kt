package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * Which element lookup supplied a resolved step parent.
 */
enum class StepParentSource {
	/** The parent lives in the primary element tree. */
	PRIMARY,

	/** The parent lives in the supplied backdrop element map. */
	BACKDROP,
}

/**
 * One resolved step-parent link.
 *
 * @property ElementId childId The step child's element id.
 * @property ElementId parentId The step parent's element id.
 * @property StepParentSource source Where the parent element was found.
 * @property Element parentElement The resolved parent element instance.
 */
data class StepParentLink(
	val childId: ElementId,
	val parentId: ElementId,
	val source: StepParentSource,
	val parentElement: Element,
)

/**
 * The resolved step-parent graph for a model tree.
 *
 * @property List<StepParentLink> links The resolved links in element traversal order.
 * @property Map<ElementId, ElementId> parentByChild The child id to parent id map.
 * @property Map<ElementId, List<ElementId>> stepChildrenByParent The parent id to step child id list map.
 * @property Map<ElementId, Element> resolvedParents The child id to parent element map.
 * @property Map<ElementId, ElementId> unresolved The child id to missing step-parent id map.
 */
data class StepParentRelationships(
	val links: List<StepParentLink> = emptyList(),
	val parentByChild: Map<ElementId, ElementId> = emptyMap(),
	val stepChildrenByParent: Map<ElementId, List<ElementId>> = emptyMap(),
	val resolvedParents: Map<ElementId, Element> = emptyMap(),
	val unresolved: Map<ElementId, ElementId> = emptyMap(),
) {
	/**
	 * Reports whether any step-parent link resolved.
	 *
	 * @return Boolean True when at least one link resolved.
	 */
	fun hasLinks(): Boolean = links.isNotEmpty()

	/**
	 * Returns the resolved step-parent element for a child id.
	 *
	 * @param ElementId childId The child element id.
	 * @return Element? The resolved parent element, or null when the child has no resolved parent.
	 */
	fun parentOf(childId: ElementId): Element? = resolvedParents[childId]
}

/**
 * Resolves step-parent ids against the main tree and an optional backdrop element map.
 *
 * This is the pure counterpart of the Java Element.reloadStepparentRelationShip and
 * Project.reloadStepparentRelationShips methods, plus the backdrop attachment pass from
 * Project.attachToBackdropProject.
 */
object StepParentResolver {
	/**
	 * Indexes every element in the tree by name, keeping the first depth-first match like Java findElement.
	 *
	 * @param List<Element> roots The root elements.
	 * @return Map<ElementId, Element> The element index.
	 */
	fun indexElements(roots: List<Element>): Map<ElementId, Element> {
		val index = LinkedHashMap<ElementId, Element>()

		collectIndexed(roots, index)

		return index
	}

	/**
	 * Resolves every element's step-parent id against the main tree first and the backdrop map second.
	 *
	 * An element cannot be its own step parent, matching the Java guard, and a child whose parent is
	 * missing from both lookups is reported in the unresolved map.
	 *
	 * @param List<Element> roots The primary root elements.
	 * @param Map<ElementId, Element> backdrop The backdrop elements keyed by id.
	 * @return StepParentRelationships The resolved relationship map.
	 */
	fun resolve(roots: List<Element>, backdrop: Map<ElementId, Element> = emptyMap()): StepParentRelationships {
		val primaryIndex = indexElements(roots)
		val links = ArrayList<StepParentLink>()
		val unresolved = LinkedHashMap<ElementId, ElementId>()

		for (element in collectElements(roots)) {
			val stepParentId = element.stepParentId ?: continue
			val primaryTarget = primaryIndex[stepParentId]
			val backdropTarget = backdrop[stepParentId]

			if (primaryTarget != null && primaryTarget !== element) {
				links += StepParentLink(element.name, stepParentId, StepParentSource.PRIMARY, primaryTarget)

				continue
			}

			if (backdropTarget != null && backdropTarget !== element) {
				links += StepParentLink(element.name, stepParentId, StepParentSource.BACKDROP, backdropTarget)

				continue
			}

			unresolved[element.name] = stepParentId
		}

		return buildRelationships(links, unresolved)
	}

	/**
	 * Resolves one element's step parent against a backdrop map only, matching Java insertStepChild.
	 *
	 * @param Element element The element whose step-parent id is resolved.
	 * @param Map<ElementId, Element> backdrop The backdrop elements keyed by id.
	 * @return StepParentLink? The resolved backdrop link, or null when no backdrop element carries the id.
	 */
	fun insertStepChild(element: Element, backdrop: Map<ElementId, Element>): StepParentLink? {
		val stepParentId = element.stepParentId ?: return null
		val parent = backdrop[stepParentId] ?: return null

		return StepParentLink(element.name, stepParentId, StepParentSource.BACKDROP, parent)
	}

	/**
	 * Resolves every nested element's step parent against a backdrop map in traversal order.
	 *
	 * @param List<Element> elements The elements to walk, including nested children.
	 * @param Map<ElementId, Element> backdrop The backdrop elements keyed by id.
	 * @return List<StepParentLink> The resolved backdrop links.
	 */
	fun insertStepChildren(elements: List<Element>, backdrop: Map<ElementId, Element>): List<StepParentLink> {
		val links = ArrayList<StepParentLink>()

		for (element in collectElements(elements)) {
			val link = insertStepChild(element, backdrop)

			if (link != null) {
				links += link
			}
		}

		return links
	}

	/**
	 * Attaches every resolved backdrop step child, matching Project.attachToBackdropProject.
	 *
	 * @param List<Element> roots The primary root elements.
	 * @param Map<ElementId, Element> backdrop The backdrop elements keyed by id.
	 * @return StepParentRelationships The backdrop-only relationship map.
	 */
	fun attachToBackdrop(roots: List<Element>, backdrop: Map<ElementId, Element>): StepParentRelationships =
		buildRelationships(insertStepChildren(roots, backdrop), emptyMap())

	/**
	 * Collects every element in pre-order, including nested children.
	 *
	 * @param List<Element> roots The root elements.
	 * @return List<Element> The flattened elements in traversal order.
	 */
	private fun collectElements(roots: List<Element>): List<Element> {
		val output = ArrayList<Element>()

		for (root in roots) {
			output += root

			output += collectElements(root.children)
		}

		return output
	}

	/**
	 * Fills an element index with the first depth-first match per name.
	 *
	 * @param List<Element> elements The elements to visit.
	 * @param MutableMap<ElementId, Element> index The index being filled.
	 */
	private fun collectIndexed(elements: List<Element>, index: MutableMap<ElementId, Element>) {
		for (element in elements) {
			if (!index.containsKey(element.name)) {
				index[element.name] = element
			}

			collectIndexed(element.children, index)
		}
	}

	/**
	 * Builds the relationship maps from resolved links.
	 *
	 * @param List<StepParentLink> links The resolved links.
	 * @param Map<ElementId, ElementId> unresolved The unresolved child to parent map.
	 * @return StepParentRelationships The relationship map.
	 */
	private fun buildRelationships(
		links: List<StepParentLink>,
		unresolved: Map<ElementId, ElementId>,
	): StepParentRelationships {
		val parentByChild = LinkedHashMap<ElementId, ElementId>()
		val resolvedParents = LinkedHashMap<ElementId, Element>()
		val stepChildrenByParent = LinkedHashMap<ElementId, MutableList<ElementId>>()

		for (link in links) {
			parentByChild[link.childId] = link.parentId
			resolvedParents[link.childId] = link.parentElement
			val children = stepChildrenByParent.getOrPut(link.parentId) { ArrayList() }

			if (link.childId !in children) {
				children += link.childId
			}
		}

		val stepChildrenView =
			stepChildrenByParent.entries.associate { entry -> entry.key to entry.value.toList() }

		return StepParentRelationships(
			links = links,
			parentByChild = parentByChild,
			stepChildrenByParent = stepChildrenView,
			resolvedParents = resolvedParents,
			unresolved = unresolved,
		)
	}
}