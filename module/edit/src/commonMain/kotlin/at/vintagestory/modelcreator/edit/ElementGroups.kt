package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.jvm.JvmInline

/**
 * Identifies a group layer in the document's presentation tree.
 *
 * @property String value The stable group identifier.
 */
@JvmInline
value class GroupId(val value: String)

/**
 * One child reference in a group layer: either an element or a nested group.
 */
sealed interface GroupChild {
	/**
	 * A reference to an element by its document id.
	 *
	 * @property ElementId elementId The referenced element id.
	 */
	data class ElementRef(val elementId: ElementId) : GroupChild

	/**
	 * A reference to a nested group by its group id.
	 *
	 * @property GroupId groupId The referenced group id.
	 */
	data class GroupRef(val groupId: GroupId) : GroupChild
}

/**
 * A persistent presentation folder over the element tree.
 *
 * Groups are stored flat on the document; nesting is encoded by [GroupRef] children referencing other
 * groups in the same list.  Root groups are the groups no other group references.
 *
 * @property GroupId id The stable group id.
 * @property String name The user-visible group name.
 * @property Boolean visible Whether the group and its contents are visible in the editor viewport.
 * @property Boolean collapsed Whether the outliner shows the group collapsed.
 * @property List<GroupChild> children The ordered element and nested-group references.
 */
data class ElementGroup(
	val id: GroupId,
	val name: String,
	val visible: Boolean = true,
	val collapsed: Boolean = false,
	val children: List<GroupChild> = emptyList(),
)

/**
 * One resolved node in the combined outliner tree: a group with its children or a root element.
 */
sealed interface ElementTreeItem {
	/**
	 * An element node, whose children stay on the element itself.
	 *
	 * @property Element element The element node.
	 */
	data class ElementItem(val element: Element) : ElementTreeItem

	/**
	 * A group node with its resolved children in order.
	 *
	 * @property ElementGroup group The group definition.
	 * @property List<ElementTreeItem> children The resolved element and nested-group children.
	 */
	data class GroupItem(val group: ElementGroup, val children: List<ElementTreeItem>) : ElementTreeItem
}

/**
 * Finds a group by id anywhere in the flat group list.
 *
 * @param GroupId groupId The group id to find.
 * @return ElementGroup? The group, or null when absent.
 */
fun EditorDocument.findGroup(groupId: GroupId): ElementGroup? = groups.firstOrNull { group -> group.id == groupId }

/**
 * Collects every group id referenced by a [GroupChild.GroupRef] anywhere in the group list.
 *
 * @return Set<GroupId> The referenced group ids.
 */
fun EditorDocument.referencedGroupIds(): Set<GroupId> {
	val referenced = LinkedHashSet<GroupId>()

	for (group in groups) {
		for (child in group.children) {
			if (child is GroupChild.GroupRef) {
				referenced.add(child.groupId)
			}
		}
	}

	return referenced
}

/**
 * Lists the root groups in document order.
 *
 * @return List<ElementGroup> The groups no other group references.
 */
fun EditorDocument.rootGroups(): List<ElementGroup> {
	val referenced = referencedGroupIds()

	return groups.filter { group -> group.id !in referenced }
}

/**
 * Flattens the group forest in pre-order, falling back to document order for any cycle leftovers.
 *
 * @return List<ElementGroup> Every group definition, roots and descendants.
 */
fun EditorDocument.allGroups(): List<ElementGroup> {
	val visited = LinkedHashSet<GroupId>()
	val ordered = ArrayList<ElementGroup>()

	for (rootGroup in rootGroups()) {
		appendGroupTree(rootGroup.id, visited, ordered)
	}

	for (group in groups) {
		if (group.id !in visited) {
			appendGroupTree(group.id, visited, ordered)
		}
	}

	return ordered
}

/**
 * Appends one group subtree to a pre-order list, skipping already visited groups to break cycles.
 *
 * @param GroupId groupId The group to append.
 * @param MutableSet<GroupId> visited The ids already emitted.
 * @param MutableList<ElementGroup> output The pre-order sink.
 */
private fun EditorDocument.appendGroupTree(
	groupId: GroupId,
	visited: MutableSet<GroupId>,
	output: MutableList<ElementGroup>,
) {
	val group = findGroup(groupId) ?: return

	if (!visited.add(group.id)) {
		return
	}

	output.add(group)

	for (child in group.children) {
		if (child is GroupChild.GroupRef) {
			appendGroupTree(child.groupId, visited, output)
		}
	}
}

/**
 * Finds the parent group that directly references [groupId].
 *
 * @param GroupId groupId The child group id.
 * @return GroupId? The parent group id, or null for a root or absent group.
 */
fun EditorDocument.groupParent(groupId: GroupId): GroupId? {
	for (group in groups) {
		for (child in group.children) {
			if (child is GroupChild.GroupRef && child.groupId == groupId) {
				return group.id
			}
		}
	}

	return null
}

/**
 * Walks from the root group down to [groupId], cycle-safe.
 *
 * @param GroupId groupId The group whose ancestry to collect.
 * @return List<GroupId> The group id chain, root first, or empty when the group is absent.
 */
fun EditorDocument.groupPath(groupId: GroupId): List<GroupId> {
	val reversedPath = ArrayList<GroupId>()
	val visited = LinkedHashSet<GroupId>()
	var current: GroupId? = groupId

	while (current != null && findGroup(current) != null && visited.add(current)) {
		reversedPath.add(current)
		current = groupParent(current)
	}

	return reversedPath.reversed()
}

/**
 * Collects [groupId] and every nested group reachable from it, cycle-safe.
 *
 * @param GroupId groupId The subtree root.
 * @return Set<GroupId> The root and all descendant group ids.
 */
fun EditorDocument.groupSubtreeIds(groupId: GroupId): Set<GroupId> {
	val collected = LinkedHashSet<GroupId>()

	collectGroupSubtreeIds(groupId, collected)

	return collected
}

/**
 * Adds a group subtree to a set, stopping at missing or already visited groups.
 *
 * @param GroupId groupId The current group id.
 * @param MutableSet<GroupId> collected The visited and collected ids.
 */
private fun EditorDocument.collectGroupSubtreeIds(groupId: GroupId, collected: MutableSet<GroupId>) {
	val group = findGroup(groupId) ?: return

	if (!collected.add(group.id)) {
		return
	}

	for (child in group.children) {
		if (child is GroupChild.GroupRef) {
			collectGroupSubtreeIds(child.groupId, collected)
		}
	}
}

/**
 * Finds the group that directly contains [elementId], if any.
 *
 * @param ElementId elementId The element id to locate.
 * @return GroupId? The containing group id, or null when the element is at the root.
 */
fun EditorDocument.elementGroupId(elementId: ElementId): GroupId? {
	for (group in groups) {
		if (group.children.any { child -> child is GroupChild.ElementRef && child.elementId == elementId }) {
			return group.id
		}
	}

	return null
}

/**
 * Lists the group path of the group directly containing [elementId].
 *
 * @param ElementId elementId The element id to locate.
 * @return List<GroupId> The containing group chain, root first, or empty when ungrouped.
 */
fun EditorDocument.elementGroupPath(elementId: ElementId): List<GroupId> {
	val groupId = elementGroupId(elementId) ?: return emptyList()

	return groupPath(groupId)
}

/**
 * Reports whether [elementId] is a direct child of any group.
 *
 * @param ElementId elementId The element id to test.
 * @return Boolean True when the element belongs to a group.
 */
fun EditorDocument.isElementInGroup(elementId: ElementId): Boolean = elementGroupId(elementId) != null

/**
 * Reports whether every ancestor group and [groupId] itself are visible.
 *
 * @param GroupId groupId The group id to test.
 * @return Boolean True when the group exists and no group on its path is hidden.
 */
fun EditorDocument.isGroupEffectivelyVisible(groupId: GroupId): Boolean {
	val path = groupPath(groupId)

	if (path.isEmpty()) {
		return false
	}

	for (pathId in path) {
		val group = findGroup(pathId) ?: return false

		if (!group.visible) {
			return false
		}
	}

	return true
}

/**
 * Reports whether an element sits directly in any effectively hidden group.
 *
 * @param ElementId elementId The element id to test.
 * @return Boolean True when a group containing the element is hidden itself or by an ancestor.
 */
fun EditorDocument.isElementHiddenByGroup(elementId: ElementId): Boolean {
	for (group in groups) {
		val containsElement =
			group.children.any { child -> child is GroupChild.ElementRef && child.elementId == elementId }

		if (containsElement && !isGroupEffectivelyVisible(group.id)) {
			return true
		}
	}

	return false
}

/**
 * Collects every element hidden in the editor viewport by its own flag or a hidden group.
 *
 * A hidden element hides its whole element subtree, matching the renderer's skip-subtree behaviour.
 *
 * @return Set<ElementId> The hidden element ids, descendants included.
 */
fun EditorDocument.hiddenElementIds(): Set<ElementId> {
	val hidden = LinkedHashSet<ElementId>()

	for (rootElement in rootElements) {
		collectHiddenElementIds(rootElement, hidden)
	}

	return hidden
}

/**
 * Adds an element subtree's hidden ids when the element is hidden, otherwise descends into children.
 *
 * @param Element element The current element.
 * @param MutableSet<ElementId> hidden The hidden id sink.
 */
private fun EditorDocument.collectHiddenElementIds(element: Element, hidden: MutableSet<ElementId>) {
	if (isElementHiddenByGroup(element.name) || !element.renderInEditor) {
		hidden.addAll(element.subtreeIds())

		return
	}

	for (child in element.children) {
		collectHiddenElementIds(child, hidden)
	}
}

/**
 * Returns a copy of the root forest with hidden subgroups and hidden-element subtrees removed.
 *
 * @return List<Element> The root elements the editor viewport should draw.
 */
fun EditorDocument.renderableRootElements(): List<Element> =
	rootElements.mapNotNull { rootElement -> renderableElement(rootElement) }

/**
 * Filters one element subtree, returning null when the element itself is hidden.
 *
 * @param Element element The element to filter.
 * @return Element? The renderable element copy, or null when hidden.
 */
private fun EditorDocument.renderableElement(element: Element): Element? {
	if (isElementHiddenByGroup(element.name) || !element.renderInEditor) {
		return null
	}

	val visibleChildren = element.children.mapNotNull { child -> renderableElement(child) }

	if (visibleChildren == element.children) {
		return element
	}

	return element.copy(children = visibleChildren)
}

/**
 * Lists the root elements that no group references.
 *
 * @return List<Element> The ungrouped root elements in document order.
 */
fun EditorDocument.ungroupedRootElements(): List<Element> =
	rootElements.filter { element -> elementGroupId(element.name) == null }

/**
 * Builds the combined outliner tree: root groups first in document order, then ungrouped root elements.
 *
 * Grouped elements appear only inside their group, and dangling or cyclic references are skipped.
 *
 * @return List<ElementTreeItem> The resolved tree roots.
 */
fun EditorDocument.treeProjection(): List<ElementTreeItem> {
	val visitedGroups = LinkedHashSet<GroupId>()
	val visitedElements = LinkedHashSet<ElementId>()
	val items = ArrayList<ElementTreeItem>()

	for (rootGroup in rootGroups()) {
		val item = buildGroupItem(rootGroup.id, visitedGroups, visitedElements) ?: continue

		items.add(item)
	}

	for (rootElement in ungroupedRootElements()) {
		if (visitedElements.add(rootElement.name)) {
			items.add(ElementTreeItem.ElementItem(rootElement))
		}
	}

	return items
}

/**
 * Resolves one group and its children into a tree item, skipping cycles and dangling references.
 *
 * @param GroupId groupId The group to resolve.
 * @param MutableSet<GroupId> visitedGroups The group ids already emitted.
 * @param MutableSet<ElementId> visitedElements The element ids already emitted.
 * @return ElementTreeItem.GroupItem? The resolved item, or null when absent or cyclic.
 */
private fun EditorDocument.buildGroupItem(
	groupId: GroupId,
	visitedGroups: MutableSet<GroupId>,
	visitedElements: MutableSet<ElementId>,
): ElementTreeItem.GroupItem? {
	val group = findGroup(groupId) ?: return null

	if (!visitedGroups.add(groupId)) {
		return null
	}

	val children = ArrayList<ElementTreeItem>()

	for (child in group.children) {
		when (child) {
			is GroupChild.ElementRef -> {
				val element =
					rootElements.firstOrNull { rootElement -> rootElement.name == child.elementId } ?: continue

				if (visitedElements.add(element.name)) {
					children.add(ElementTreeItem.ElementItem(element))
				}
			}

			is GroupChild.GroupRef -> {
				val nested = buildGroupItem(child.groupId, visitedGroups, visitedElements) ?: continue

				children.add(nested)
			}
		}
	}

	return ElementTreeItem.GroupItem(group, children)
}

/**
 * Picks the first unused group id in the group-1, group-2 sequence.
 *
 * @param List<ElementGroup> groups The groups already in the document.
 * @return GroupId The fresh group id.
 */
internal fun nextGroupId(groups: List<ElementGroup>): GroupId {
	val usedIds = groups.map { group -> group.id.value }.toSet()
	var index = 1

	while ("group-$index" in usedIds) {
		index++
	}

	return GroupId("group-$index")
}

/**
 * Returns a non-blank group name made unique against existing groups with a numeric suffix.
 *
 * @param String? requestedName The requested name, or null for the default Group base.
 * @param List<ElementGroup> groups The groups whose names are in use.
 * @param GroupId? exceptGroupId The group being renamed, or null when naming a new group.
 * @return String The unique group name.
 */
internal fun uniqueGroupName(
	requestedName: String?,
	groups: List<ElementGroup>,
	exceptGroupId: GroupId? = null,
): String {
	val baseName = requestedName?.trim()?.takeIf { name -> name.isNotEmpty() } ?: "Group"
	val usedNames = groups.filter { group -> group.id != exceptGroupId }.map { group -> group.name }.toSet()

	if (baseName !in usedNames) {
		return baseName
	}

	var suffix = 2

	while ("$baseName $suffix" in usedNames) {
		suffix++
	}

	return "$baseName $suffix"
}

/**
 * Replaces one group definition by id.
 *
 * @param GroupId groupId The group to replace.
 * @param Function transform The pure group transition.
 * @return List<ElementGroup> The updated flat group list.
 */
internal fun List<ElementGroup>.replaceGroup(groupId: GroupId, transform: (ElementGroup) -> ElementGroup): List<ElementGroup> =
	map { group ->
		if (group.id == groupId) {
			transform(group)
		} else {
			group
		}
	}

/**
 * Replaces every group's child list through a pure transform.
 *
 * @param Function transform The transition applied to each group's children.
 * @return List<ElementGroup> The updated group list.
 */
internal fun List<ElementGroup>.transformGroupChildren(
	transform: (ElementGroup, List<GroupChild>) -> List<GroupChild>,
): List<ElementGroup> =
	map { group -> group.copy(children = transform(group, group.children)) }

/**
 * Removes every element reference whose id is in [elementIds] from all groups.
 *
 * @param Set<ElementId> elementIds The element ids to drop.
 * @return List<ElementGroup> The group list without those references.
 */
internal fun List<ElementGroup>.removeElementRefs(elementIds: Set<ElementId>): List<ElementGroup> =
	transformGroupChildren { _, children ->
		children.filterNot { child -> child is GroupChild.ElementRef && child.elementId in elementIds }
	}

/**
 * Inserts a duplicate element reference immediately after its source in a group.
 *
 * @param GroupId groupId The group holding the source reference.
 * @param ElementId sourceId The source element id.
 * @param ElementId duplicateId The duplicate element id.
 * @return List<ElementGroup> The updated group list.
 */
internal fun List<ElementGroup>.insertDuplicateAfterSource(
	groupId: GroupId,
	sourceId: ElementId,
	duplicateId: ElementId,
): List<ElementGroup> =
	map { group ->
		if (group.id != groupId) {
			group
		} else {
			val sourceIndex =
				group.children.indexOfFirst { child -> child is GroupChild.ElementRef && child.elementId == sourceId }
			val insertIndex = if (sourceIndex >= 0) sourceIndex + 1 else null

			group.copy(children = group.children.insertGroupChild(GroupChild.ElementRef(duplicateId), insertIndex))
		}
	}

/**
 * Lists root group ids in document order, excluding ids referenced by any group ref.
 *
 * @return List<GroupId> The root group ids.
 */
internal fun List<ElementGroup>.rootGroupIds(): List<GroupId> {
	val referenced = LinkedHashSet<GroupId>()

	for (group in this) {
		for (child in group.children) {
			if (child is GroupChild.GroupRef) {
				referenced.add(child.groupId)
			}
		}
	}

	return map { group -> group.id }.filter { groupId -> groupId !in referenced }
}

/**
 * Retargets element references from one id to another across all groups.
 *
 * @param ElementId oldId The previous element id.
 * @param ElementId newId The replacement element id.
 * @return List<ElementGroup> The retargeted group list.
 */
internal fun List<ElementGroup>.retargetElementRefs(oldId: ElementId, newId: ElementId): List<ElementGroup> =
	transformGroupChildren { _, children ->
		children.map { child ->
			if (child is GroupChild.ElementRef && child.elementId == oldId) {
				GroupChild.ElementRef(newId)
			} else {
				child
			}
		}
	}

/**
 * Removes references to a set of group ids from every group's children.
 *
 * @param Set<GroupId> groupIds The group ids whose references to drop.
 * @return List<ElementGroup> The group list without those references.
 */
internal fun List<ElementGroup>.removeGroupRefs(groupIds: Set<GroupId>): List<ElementGroup> =
	transformGroupChildren { _, children ->
		children.filterNot { child -> child is GroupChild.GroupRef && child.groupId in groupIds }
	}

/**
 * Removes every group reference to [groupId] from the whole group list.
 *
 * @param GroupId groupId The group reference to detach.
 * @return List<ElementGroup> The group list with the reference removed.
 */
internal fun List<ElementGroup>.detachGroupRef(groupId: GroupId): List<ElementGroup> =
	transformGroupChildren { _, children ->
		children.filterNot { child -> child is GroupChild.GroupRef && child.groupId == groupId }
	}

/**
 * Removes group definitions by id from the flat group list.
 *
 * @param Set<GroupId> removedIds The group ids to remove.
 * @return List<ElementGroup> The remaining groups.
 */
internal fun List<ElementGroup>.removeGroupDefinitions(removedIds: Set<GroupId>): List<ElementGroup> =
	filterNot { group -> group.id in removedIds }

/**
 * Inserts a child reference at an optional index, clamping the index into range.
 *
 * @param GroupChild child The child reference to insert.
 * @param Int? index The target index, or null to append.
 * @return List<GroupChild> The updated children.
 */
internal fun List<GroupChild>.insertGroupChild(child: GroupChild, index: Int?): List<GroupChild> {
	val originalSize = size
	val targetIndex = (index ?: originalSize).coerceIn(0, originalSize)

	return buildList(originalSize + 1) {
		addAll(this@insertGroupChild.subList(0, targetIndex))
		add(child)
		addAll(this@insertGroupChild.subList(targetIndex, originalSize))
	}
}

/**
 * Moves an element id within a root element list to an optional index.
 *
 * @param Element element The element to move; it must be present in the list.
 * @param Int? index The target index after removal, or null to leave in place.
 * @return List<Element> The reordered root list.
 */
internal fun List<Element>.moveRootElement(element: Element, index: Int?): List<Element> {
	if (index == null) {
		return this
	}

	val withoutElement = filterNot { existing -> existing.name == element.name }
	val targetIndex = index.coerceIn(0, withoutElement.size)

	return buildList(size) {
		addAll(withoutElement.subList(0, targetIndex))
		add(element)
		addAll(withoutElement.subList(targetIndex, withoutElement.size))
	}
}