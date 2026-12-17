package at.vintagestory.modelcreator.ui.tree

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.ElementGroup
import at.vintagestory.modelcreator.edit.ElementTreeItem
import at.vintagestory.modelcreator.edit.GroupChild
import at.vintagestory.modelcreator.edit.GroupId
import at.vintagestory.modelcreator.edit.SelectionClickModifier
import at.vintagestory.modelcreator.edit.elementGroupId
import at.vintagestory.modelcreator.edit.elementGroupPath
import at.vintagestory.modelcreator.edit.findElementInTree
import at.vintagestory.modelcreator.edit.findGroup
import at.vintagestory.modelcreator.edit.groupParent
import at.vintagestory.modelcreator.edit.groupSubtreeIds
import at.vintagestory.modelcreator.edit.isElementHiddenByGroup
import at.vintagestory.modelcreator.edit.removeElementFromTree
import at.vintagestory.modelcreator.edit.replaceElementInTree
import at.vintagestory.modelcreator.edit.rootGroups
import at.vintagestory.modelcreator.edit.subtreeIds
import at.vintagestory.modelcreator.edit.treeProjection
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.ui.transform.findElementPath
import at.vintagestory.modelcreator.ui.transform.findParentElementPath
import at.vintagestory.modelcreator.ui.transform.repositionElementAfterReparent

/** The fixed height of one element tree row. */
internal val TREE_ROW_HEIGHT = 22.dp

/** The row key of the root drop zone beneath the visible tree rows. */
internal const val TREE_ROOT_DROP_KEY = "tree-root-drop"

/** How far one tree depth indents its row. */
internal val TREE_INDENT_PER_DEPTH = 12.dp

/** The horizontal padding at each side of a tree row. */
internal val TREE_ROW_PADDING_HORIZONTAL = 4.dp

/** The width reserved for a row's fold chevron. */
internal val TREE_CHEVRON_WIDTH = 14.dp

/**
 * One visible row of the combined group and element tree.
 *
 * Element rows keep the original positional constructor order so existing tests and helpers continue to
 * compose row data directly.  Group rows carry [group] and leave [element] null.
 *
 * @property Element? element The element this row draws, or null for a group row.
 * @property Int depth The nesting depth used for indentation.
 * @property String path The document path used by the element fold state.
 * @property ElementId? parentId The parent element id, or null for a root row.
 * @property Int indexInParent The row's index among its element siblings, or the root group index.
 * @property List<ElementId> ancestorNames The ancestor element names from root to direct parent.
 * @property ElementGroup? group The group this row draws, or null for an element row.
 * @property GroupId? parentGroupId The group containing this row, or null at the forest root.
 * @property List<GroupId> groupPath The ancestor group ids for an element row or the path including self for a group.
 * @property Int? groupChildIndex The element's index among its containing group's children, or null when ungrouped.
 * @property Boolean hidden Whether an ancestor, group, or the row itself makes this row hidden.
 * @property Boolean collapsed Whether this row's children are collapsed.
 * @property Boolean hasChildren Whether this row has children to expand.
 */
internal data class TreeRow(
	val element: Element?,
	val depth: Int,
	val path: String,
	val parentId: ElementId?,
	val indexInParent: Int,
	val ancestorNames: List<ElementId> = emptyList(),
	val group: ElementGroup? = null,
	val parentGroupId: GroupId? = null,
	val groupPath: List<GroupId> = emptyList(),
	val groupChildIndex: Int? = null,
	val hidden: Boolean = false,
	val collapsed: Boolean = false,
	val hasChildren: Boolean = false,
) {
	/** Whether this row represents a group layer rather than an element. */
	val isGroup: Boolean get() = group != null

	/** The stable drag-and-drop key unique across elements and groups. */
	val key: String
		get() =
			group?.let { current -> "group:${current.id.value}" }
				?: "element:${element?.name?.value.orEmpty()}"

	/** The user-visible name of this row. */
	val displayName: String get() = group?.name ?: element?.name?.value.orEmpty()

	/** The element id for an element row, or null for a group row. */
	val elementId: ElementId? get() = element?.name

	/** The group id for a group row, or null for an element row. */
	val groupId: GroupId? get() = group?.id
}

/**
 * How a dragged tree row would be placed relative to the row under the pointer.
 */
internal enum class TreeDropMode {
	/** Insert before the target row among its siblings. */
	BEFORE,

	/** Make the dragged row the child of the target row. */
	ON,

	/** Insert after the target row among its siblings. */
	AFTER,
}

/**
 * One resolved drag-and-drop destination in the element tree.
 *
 * @property ElementId targetId The row under the pointer.
 * @property TreeDropMode mode How the dragged element is placed relative to that row.
 */
internal data class TreeDropTarget(
	val targetId: ElementId,
	val mode: TreeDropMode,
)

/**
 * The drag payload for one tree row, either an element or a group layer.
 */
internal sealed interface TreeDragPayload {
	/** The stable row key of the dragged payload. */
	val rowKey: String

	/** The label shown in the floating drag chip. */
	val label: String

	/**
	 * A dragged element row.
	 *
	 * @property ElementId elementId The dragged element id.
	 */
	data class ElementDragPayload(val elementId: ElementId) : TreeDragPayload {
		override val rowKey: String get() = "element:${elementId.value}"

		override val label: String get() = elementId.value
	}

	/**
	 * A dragged group row.
	 *
	 * @property GroupId groupId The dragged group id.
	 * @property String groupName The group name shown on the drag chip.
	 */
	data class GroupDragPayload(val groupId: GroupId, val groupName: String) : TreeDragPayload {
		override val rowKey: String get() = "group:${groupId.value}"

		override val label: String get() = groupName
	}
}

/**
 * One resolved drag-and-drop destination keyed by the unified row key.
 *
 * @property String targetRowKey The target row key.
 * @property TreeDropMode mode How the dragged payload is placed relative to that row.
 */
internal data class TreeDragDropTarget(
	val targetRowKey: String,
	val mode: TreeDropMode,
)

/**
 * Parses the document's persisted tree fold state into the set of collapsed paths.
 *
 * @param String? serialized The stored collapsed-path string, or null when unset.
 * @return Set<String> The collapsed paths in stored order.
 */
internal fun parseCollapsedTreePaths(serialized: String?): Set<String> {
	if (serialized == null || serialized.isEmpty()) {
		return emptySet()
	}

	val paths = LinkedHashSet<String>()

	for (part in serialized.split(',', ';')) {
		val trimmed = part.trim()

		if (trimmed.isNotEmpty()) {
			paths.add(trimmed)
		}
	}

	return paths
}

/**
 * Serializes the collapsed paths in the Java tree's comma-separated format.
 *
 * @param Set<String> paths The collapsed paths to store.
 * @return String? The serialized value, or null when no path is collapsed.
 */
internal fun serializeCollapsedTreePaths(paths: Set<String>): String? =
	if (paths.isEmpty()) {
		null
	} else {
		paths.joinToString(",")
	}

/**
 * Collects the paths of every element that has children, in pre-order.
 *
 * @param List<Element> rootElements The document's root elements.
 * @return Set<String> The collapsible element paths.
 */
internal fun collectCollapsibleElementPaths(rootElements: List<Element>): Set<String> {
	val paths = LinkedHashSet<String>()

	collectCollapsiblePathsInto(rootElements, "", paths)

	return paths
}

/**
 * Appends one element subtree's collapsible paths.
 *
 * @param List<Element> elements The sibling elements to walk.
 * @param String parentPath The parent path prefix, or empty at the root.
 * @param MutableSet<String> paths The collected path sink.
 */
private fun collectCollapsiblePathsInto(elements: List<Element>, parentPath: String, paths: MutableSet<String>) {
	for (element in elements) {
		val path = if (parentPath.isEmpty()) "Root/${element.name.value}" else "$parentPath/${element.name.value}"

		if (element.children.isNotEmpty()) {
			paths.add(path)
			collectCollapsiblePathsInto(element.children, path, paths)
		}
	}
}

/**
 * Flattens the visible group and element rows in pre-order.
 *
 * Root groups appear first, followed by ungrouped root elements.  Nested groups and elements follow their
 * parent in document order.  Group collapse is read from [ElementGroup.collapsed] and element collapse from
 * [collapsedPaths].  A non-blank [filterQuery] keeps matching rows and their ancestors only and forces
 * branches open so a match inside a collapsed group remains visible.
 *
 * @param EditorDocument document The document whose projection is drawn.
 * @param Set<String> collapsedPaths The set of element paths whose children are hidden.
 * @param String filterQuery The case-insensitive name filter, or blank for no filter.
 * @return List<TreeRow> The visible rows from top to bottom.
 */
internal fun buildVisibleTreeRows(
	document: EditorDocument,
	collapsedPaths: Set<String>,
	filterQuery: String = "",
): List<TreeRow> {
	val rows = ArrayList<TreeRow>()
	val query = filterQuery.trim().lowercase()
	val filterActive = query.isNotEmpty()
	val rootGroups = document.rootGroups()

	for (item in document.treeProjection()) {
		when (item) {
			is ElementTreeItem.GroupItem -> {
				if (filterActive && !groupItemMatches(item, query)) {
					continue
				}

				val rootIndex = rootGroups.indexOfFirst { group -> group.id == item.group.id }

				appendGroupTreeRows(
					document = document,
					rows = rows,
					item = item,
					depth = 0,
					parentGroupId = null,
					indexInParent = rootIndex,
					ancestorGroupIds = emptyList(),
					ancestorHidden = false,
					collapsedPaths = collapsedPaths,
					query = query,
					filterActive = filterActive,
				)
			}

			is ElementTreeItem.ElementItem -> {
				if (filterActive && !elementTreeMatches(item.element, query)) {
					continue
				}

				val rootIndex = document.rootElements.indexOfFirst { element -> element.name == item.element.name }

				appendElementTreeRows(
					document = document,
					rows = rows,
					element = item.element,
					depth = 0,
					path = "Root/${item.element.name.value}",
					parentId = null,
					indexInParent = rootIndex,
					ancestorNames = emptyList(),
					parentGroupId = null,
					groupChildIndex = null,
					groupPath = emptyList(),
					ancestorHidden = false,
					collapsedPaths = collapsedPaths,
					query = query,
					filterActive = filterActive,
				)
			}
		}
	}

	return rows
}

/**
 * Appends one group item and its visible descendants to the row list.
 *
 * @param EditorDocument document The document supplying root element indices and hidden state.
 * @param MutableList<TreeRow> rows The row sink.
 * @param ElementTreeItem.GroupItem item The group item to append.
 * @param Int depth The current nesting depth.
 * @param GroupId? parentGroupId The containing group id, or null at the root.
 * @param Int indexInParent The group's index among its siblings.
 * @param List<GroupId> ancestorGroupIds The ancestor group ids from root to direct parent.
 * @param Boolean ancestorHidden Whether an ancestor group is hidden.
 * @param Set<String> collapsedPaths The collapsed element paths.
 * @param String query The lowercase filter query.
 * @param Boolean filterActive Whether a filter query is active.
 */
private fun appendGroupTreeRows(
	document: EditorDocument,
	rows: MutableList<TreeRow>,
	item: ElementTreeItem.GroupItem,
	depth: Int,
	parentGroupId: GroupId?,
	indexInParent: Int,
	ancestorGroupIds: List<GroupId>,
	ancestorHidden: Boolean,
	collapsedPaths: Set<String>,
	query: String,
	filterActive: Boolean,
) {
	val group = item.group
	val hidden = ancestorHidden || !group.visible
	val groupPath = ancestorGroupIds + group.id
	val path = "Group/" + groupPath.joinToString("/") { groupId -> groupId.value }
	val visibleChildren =
		if (filterActive) {
			item.children.filter { child -> treeItemMatches(child, query) }
		} else {
			item.children
		}
	val collapsed = !filterActive && group.collapsed

	rows.add(
		TreeRow(
			element = null,
			depth = depth,
			path = path,
			parentId = null,
			indexInParent = indexInParent,
			group = group,
			parentGroupId = parentGroupId,
			groupPath = groupPath,
			hidden = hidden,
			collapsed = collapsed,
			hasChildren = visibleChildren.isNotEmpty(),
		),
	)

	if (visibleChildren.isEmpty() || collapsed) {
		return
	}

	for ((childIndex, child) in visibleChildren.withIndex()) {
		when (child) {
			is ElementTreeItem.GroupItem -> {
				appendGroupTreeRows(
					document = document,
					rows = rows,
					item = child,
					depth = depth + 1,
					parentGroupId = group.id,
					indexInParent = item.children.indexOf(child),
					ancestorGroupIds = groupPath,
					ancestorHidden = hidden,
					collapsedPaths = collapsedPaths,
					query = query,
					filterActive = filterActive,
				)
			}

			is ElementTreeItem.ElementItem -> {
				val rootIndex = document.rootElements.indexOfFirst { element -> element.name == child.element.name }
				val groupChildIndex =
					group.children.indexOfFirst { groupChild ->
						groupChild is GroupChild.ElementRef && groupChild.elementId == child.element.name
					}

				appendElementTreeRows(
					document = document,
					rows = rows,
					element = child.element,
					depth = depth + 1,
					path = "Root/${child.element.name.value}",
					parentId = null,
					indexInParent = rootIndex,
					ancestorNames = emptyList(),
					parentGroupId = group.id,
					groupChildIndex = groupChildIndex.takeIf { index -> index >= 0 },
					groupPath = groupPath,
					ancestorHidden = hidden,
					collapsedPaths = collapsedPaths,
					query = query,
					filterActive = filterActive,
				)
			}
		}
	}
}

/**
 * Appends one element and its visible element children to the row list.
 *
 * @param EditorDocument document The document supplying group-hidden state.
 * @param MutableList<TreeRow> rows The row sink.
 * @param Element element The element to append.
 * @param Int depth The current nesting depth.
 * @param String path The element's fold-state path.
 * @param ElementId? parentId The parent element id, or null for a root element.
 * @param Int indexInParent The element's index among its element siblings.
 * @param List<ElementId> ancestorNames The ancestor element names.
 * @param GroupId? parentGroupId The group containing this root element, or null.
 * @param Int? groupChildIndex The index inside the parent group's children.
 * @param List<GroupId> groupPath The group ancestry when the element is grouped.
 * @param Boolean ancestorHidden Whether an ancestor element or group is hidden.
 * @param Set<String> collapsedPaths The collapsed element paths.
 * @param String query The lowercase filter query.
 * @param Boolean filterActive Whether a filter query is active.
 */
private fun appendElementTreeRows(
	document: EditorDocument,
	rows: MutableList<TreeRow>,
	element: Element,
	depth: Int,
	path: String,
	parentId: ElementId?,
	indexInParent: Int,
	ancestorNames: List<ElementId>,
	parentGroupId: GroupId?,
	groupChildIndex: Int?,
	groupPath: List<GroupId>,
	ancestorHidden: Boolean,
	collapsedPaths: Set<String>,
	query: String,
	filterActive: Boolean,
) {
	val hidden = ancestorHidden || !element.renderInEditor || document.isElementHiddenByGroup(element.name)
	val visibleChildren =
		if (filterActive) {
			element.children.filter { child -> elementTreeMatches(child, query) }
		} else {
			element.children
		}
	val collapsed = !filterActive && path in collapsedPaths

	rows.add(
		TreeRow(
			element = element,
			depth = depth,
			path = path,
			parentId = parentId,
			indexInParent = indexInParent,
			ancestorNames = ancestorNames,
			parentGroupId = parentGroupId,
			groupPath = groupPath,
			groupChildIndex = groupChildIndex,
			hidden = hidden,
			collapsed = collapsed,
			hasChildren = visibleChildren.isNotEmpty(),
		),
	)

	if (visibleChildren.isEmpty() || collapsed) {
		return
	}

	for ((childIndex, child) in visibleChildren.withIndex()) {
		appendElementTreeRows(
			document = document,
			rows = rows,
			element = child,
			depth = depth + 1,
			path = "$path/${child.name.value}",
			parentId = element.name,
			indexInParent = element.children.indexOf(child),
			ancestorNames = ancestorNames + element.name,
			parentGroupId = null,
			groupChildIndex = null,
			groupPath = emptyList(),
			ancestorHidden = hidden,
			collapsedPaths = collapsedPaths,
			query = query,
			filterActive = filterActive,
		)
	}
}

/**
 * Reports whether a group tree item or any descendant matches the filter query.
 *
 * @param ElementTreeItem.GroupItem item The group item to test.
 * @param String query The lowercase filter query.
 * @return Boolean True when the group name or a descendant matches.
 */
private fun groupItemMatches(item: ElementTreeItem.GroupItem, query: String): Boolean =
	item.group.name.contains(query, ignoreCase = true) ||
		item.children.any { child -> treeItemMatches(child, query) }

/**
 * Reports whether a group or element tree item matches the filter query.
 *
 * @param ElementTreeItem item The tree item to test.
 * @param String query The lowercase filter query.
 * @return Boolean True when the item or a descendant matches.
 */
private fun treeItemMatches(item: ElementTreeItem, query: String): Boolean =
	when (item) {
		is ElementTreeItem.GroupItem -> {
			groupItemMatches(item, query)
		}

		is ElementTreeItem.ElementItem -> {
			elementTreeMatches(item.element, query)
		}
	}

/**
 * Reports whether an element or any element descendant matches the filter query.
 *
 * @param Element element The element to test.
 * @param String query The lowercase filter query.
 * @return Boolean True when the element name or a descendant matches.
 */
private fun elementTreeMatches(element: Element, query: String): Boolean =
	element.name.value.contains(query, ignoreCase = true) ||
		element.children.any { child -> elementTreeMatches(child, query) }

/**
 * Lists the visible element rows in top-to-bottom order for Shift range selection.
 *
 * @param List<TreeRow> rows The visible mixed rows.
 * @return List<ElementId> The visible element ids, excluding group rows.
 */
internal fun visibleElementOrder(rows: List<TreeRow>): List<ElementId> =
	rows.mapNotNull { row -> row.element?.name }

/**
 * Maps pointer keyboard modifiers onto the three outliner click-selection gestures.
 *
 * Shift wins over Ctrl/Cmd so a Shift click always extends the visible range; Ctrl or Cmd toggles.
 *
 * @param PointerKeyboardModifiers modifiers The pointer event's keyboard modifiers.
 * @return SelectionClickModifier The click-selection gesture.
 */
internal fun treeSelectionClickModifier(modifiers: PointerKeyboardModifiers): SelectionClickModifier =
	when {
		modifiers.isShiftPressed -> {
			SelectionClickModifier.Range
		}

		modifiers.isCtrlPressed || modifiers.isMetaPressed -> {
			SelectionClickModifier.Toggle
		}

		else -> {
			SelectionClickModifier.Replace
		}
	}

/**
 * Finds the direct parent id of an element in a forest.
 *
 * @param List<Element> elements The forest to search.
 * @param ElementId childId The child element id.
 * @return ElementId? The parent's id, or null when the child is a root or absent.
 */
private fun findParentElementId(elements: List<Element>, childId: ElementId): ElementId? {
	for (element in elements) {
		if (element.children.any { child -> child.name == childId }) {
			return element.name
		}

		val nested = findParentElementId(element.children, childId)

		if (nested != null) {
			return nested
		}
	}

	return null
}

/**
 * Moves an element to a new parent and index, clearing its step parent when it becomes a child.
 *
 * @param List<Element> rootElements The document's root elements.
 * @param ElementId sourceId The element to move.
 * @param ElementId? targetParentId The destination parent id, or null for the forest root.
 * @param Int targetIndex The insertion index in the destination list before the source is removed.
 * @param Boolean repositionWhenReparented Whether the element transform is compensated for the new parent.
 * @return List<Element>? The updated forest, or null when the move is invalid.
 */
internal fun moveElementInForest(
	rootElements: List<Element>,
	sourceId: ElementId,
	targetParentId: ElementId?,
	targetIndex: Int,
	repositionWhenReparented: Boolean = false,
): List<Element>? {
	val sourceElement = rootElements.findElementInTree(sourceId) ?: return null

	if (targetParentId != null && (targetParentId == sourceId || targetParentId in sourceElement.subtreeIds())) {
		return null
	}

	val oldParentPath = findParentElementPath(rootElements, sourceId)
	val newParentPath =
		if (targetParentId == null) {
			emptyList()
		} else {
			findElementPath(rootElements, targetParentId) ?: return null
		}

	val sourceParentId = findParentElementId(rootElements, sourceId)
	val destinationSize =
		if (targetParentId == null) {
			rootElements.size
		} else {
			rootElements.findElementInTree(targetParentId)?.children?.size ?: return null
		}
	val sourceIndex =
		if (sourceParentId == null) {
			rootElements.indexOfFirst { element -> element.name == sourceId }
		} else {
			rootElements.findElementInTree(sourceParentId)?.children?.indexOfFirst { child -> child.name == sourceId } ?: -1
		}

	if (sourceIndex < 0) {
		return null
	}

	var insertionIndex = targetIndex.coerceIn(0, destinationSize)

	if (sourceParentId == targetParentId && sourceIndex < insertionIndex) {
		insertionIndex -= 1
	}

	val removedRoots = rootElements.removeElementFromTree(sourceId) ?: return null
	val positionedElement =
		if (repositionWhenReparented) {
			repositionElementAfterReparent(sourceElement, oldParentPath, newParentPath)
		} else {
			sourceElement
		}
	val movedElement =
		if (targetParentId == null) {
			positionedElement
		} else {
			positionedElement.copy(stepParentId = null)
		}

	if (targetParentId == null) {
		val result = removedRoots.toMutableList()

		result.add(insertionIndex.coerceIn(0, result.size), movedElement)

		return result
	}

	return removedRoots.replaceElementInTree(targetParentId) { parent ->
		val children = parent.children.toMutableList()

		children.add(insertionIndex.coerceIn(0, children.size), movedElement)

		parent.copy(children = children)
	}
}

/**
 * Maps a pointer's fraction down a tree row to the drop band it falls in.
 *
 * @param Float fraction The pointer's place within the row, 0 at its top edge and 1 at its bottom.
 * @return TreeDropMode The drop mode for that part of the row.
 */
internal fun treeDropModeForFraction(fraction: Float): TreeDropMode =
	when {
		fraction < 0.25f -> {
			TreeDropMode.BEFORE
		}

		fraction > 0.75f -> {
			TreeDropMode.AFTER
		}

		else -> {
			TreeDropMode.ON
		}
	}

/**
 * Resolves a row drag controller's hovered target into a validated legacy element drop.
 *
 * @param List<TreeRow> rows The visible tree rows.
 * @param ElementId sourceId The dragged element id.
 * @param Set<ElementId> sourceSubtreeIds The dragged element and its descendants.
 * @param String? targetRowKey The hovered row key, or null when no row is hovered.
 * @param Float fraction The pointer's fraction down the hovered row.
 * @return TreeDropTarget? The validated drop, or null when the target is invalid or absent.
 */
internal fun resolveTreeDropTarget(
	rows: List<TreeRow>,
	sourceId: ElementId,
	sourceSubtreeIds: Set<ElementId>,
	targetRowKey: String?,
	fraction: Float,
): TreeDropTarget? {
	if (targetRowKey == null) {
		return null
	}

	val targetRow =
		rows.firstOrNull { row -> row.key == targetRowKey || row.element?.name?.value == targetRowKey } ?: return null
	val targetElement = targetRow.element ?: return null

	if (targetElement.name == sourceId || targetElement.name in sourceSubtreeIds) {
		return null
	}

	return TreeDropTarget(targetElement.name, treeDropModeForFraction(fraction))
}

/**
 * Resolves a mixed group and element drop target, rejecting cycles and invalid element targets.
 *
 * Group drags over an element row resolve to a before-or-after placement at the element's position instead
 * of a middle band, because a group cannot be nested inside an element.
 *
 * @param List<TreeRow> rows The visible mixed tree rows.
 * @param EditorDocument document The document owning the dragged and target items.
 * @param TreeDragPayload dragged The dragged element or group.
 * @param String? targetRowKey The hovered row key, the root drop key, or null.
 * @param Float fraction The pointer's fraction down the hovered row.
 * @return TreeDragDropTarget? The validated drop, or null when the target is invalid or absent.
 */
internal fun resolveTreeDragDropTarget(
	rows: List<TreeRow>,
	document: EditorDocument,
	dragged: TreeDragPayload,
	targetRowKey: String?,
	fraction: Float,
): TreeDragDropTarget? {
	if (targetRowKey == null) {
		return null
	}

	if (targetRowKey == TREE_ROOT_DROP_KEY) {
		return TreeDragDropTarget(TREE_ROOT_DROP_KEY, TreeDropMode.ON)
	}

	val targetRow = rows.firstOrNull { row -> row.key == targetRowKey } ?: return null
	val mode = treeRowDropMode(document, dragged, targetRow, fraction) ?: return null

	return TreeDragDropTarget(targetRowKey, mode)
}

/**
 * Resolves the drop band a drag would land in on one row, or null when the row refuses the payload.
 *
 * @param EditorDocument document The document owning the dragged and target items.
 * @param TreeDragPayload dragged The dragged element or group.
 * @param TreeRow row The hovered row.
 * @param Float fraction The pointer's fraction down the hovered row.
 * @return TreeDropMode? The drop band, or null when the target is invalid.
 */
internal fun treeRowDropMode(
	document: EditorDocument,
	dragged: TreeDragPayload,
	row: TreeRow,
	fraction: Float,
): TreeDropMode? {
	val targetElement = row.element
	val targetGroup = row.group

	return when (dragged) {
		is TreeDragPayload.ElementDragPayload -> {
			val sourceElement = document.findElement(dragged.elementId)
			val targetIsDescendant =
				targetElement != null &&
					(targetElement.name == dragged.elementId || (sourceElement != null && targetElement.name in sourceElement.subtreeIds()))

			if (targetIsDescendant) {
				null
			} else {
				treeDropModeForFraction(fraction)
			}
		}

		is TreeDragPayload.GroupDragPayload -> {
			val sourceSubtreeIds = document.groupSubtreeIds(dragged.groupId)

			if (targetGroup != null) {
				if (targetGroup.id == dragged.groupId || targetGroup.id in sourceSubtreeIds) {
					null
				} else {
					treeDropModeForFraction(fraction)
				}
			} else if (targetElement != null) {
				if (document.elementGroupPath(targetElement.name).any { groupId -> groupId in sourceSubtreeIds }) {
					null
				} else if (fraction < 0.5f) {
					TreeDropMode.BEFORE
				} else {
					TreeDropMode.AFTER
				}
			} else {
				null
			}
		}
	}
}

/**
 * Applies one resolved tree drag-and-drop edit through the session's group and element APIs.
 *
 * @param EditorSession session The editing session holding the document.
 * @param TreeDragPayload dragged The dragged element or group.
 * @param TreeDragDropTarget target The resolved drop target.
 * @param List<TreeRow> rows The visible rows used to resolve destinations.
 * @param Boolean repositionWhenReparented Whether reparented elements keep their world position.
 * @return Boolean True when the drop changed the document.
 */
internal fun applyTreeDragDrop(
	session: EditorSession,
	dragged: TreeDragPayload,
	target: TreeDragDropTarget,
	rows: List<TreeRow>,
	repositionWhenReparented: Boolean,
): Boolean {
	if (target.targetRowKey == TREE_ROOT_DROP_KEY) {
		return when (dragged) {
			is TreeDragPayload.ElementDragPayload -> {
				moveElementIntoGroupWithReposition(session, dragged.elementId, null, null, repositionWhenReparented)
			}

			is TreeDragPayload.GroupDragPayload -> {
				session.moveGroup(dragged.groupId, null, null)
			}
		}
	}

	val targetRow = rows.firstOrNull { row -> row.key == target.targetRowKey } ?: return false
	val changed =
		when (dragged) {
			is TreeDragPayload.ElementDragPayload -> {
				applyElementDrop(session, dragged.elementId, targetRow, target.mode, repositionWhenReparented)
			}

			is TreeDragPayload.GroupDragPayload -> {
				applyGroupDrop(session, dragged.groupId, targetRow, target.mode)
			}
		}

	if (changed && dragged is TreeDragPayload.ElementDragPayload) {
		session.selectElements(setOf(dragged.elementId), dragged.elementId)
	}

	return changed
}

/**
 * Applies an element drop onto a group row or an element row.
 *
 * @param EditorSession session The editing session.
 * @param ElementId elementId The dragged element id.
 * @param TreeRow targetRow The row under the pointer.
 * @param TreeDropMode mode The drop band.
 * @param Boolean repositionWhenReparented Whether reparented elements keep their world position.
 * @return Boolean True when the drop changed the document.
 */
private fun applyElementDrop(
	session: EditorSession,
	elementId: ElementId,
	targetRow: TreeRow,
	mode: TreeDropMode,
	repositionWhenReparented: Boolean,
): Boolean {
	val document = session.document
	val targetGroup = targetRow.group

	if (targetGroup != null) {
		return when (mode) {
			TreeDropMode.ON -> {
				val moved = moveElementIntoGroupWithReposition(session, elementId, targetGroup.id, null, repositionWhenReparented)

				if (moved) {
					session.setGroupCollapsed(targetGroup.id, false)
				}

				moved
			}

			TreeDropMode.BEFORE, TreeDropMode.AFTER -> {
				val parentGroupId = document.groupParent(targetGroup.id)

				if (parentGroupId != null) {
					val parentGroup = document.findGroup(parentGroupId) ?: return false
					val rawIndex =
						parentGroup.children.indexOfFirst { child ->
							child is GroupChild.GroupRef && child.groupId == targetGroup.id
						}

					if (rawIndex < 0) {
						return false
					}

					val desiredIndex = rawIndex + if (mode == TreeDropMode.AFTER) 1 else 0
					val adjustedIndex = adjustGroupChildIndexForElement(document, elementId, parentGroupId, desiredIndex)

					moveElementIntoGroupWithReposition(session, elementId, parentGroupId, adjustedIndex, repositionWhenReparented)
				} else {
					moveElementIntoGroupWithReposition(session, elementId, null, 0, repositionWhenReparented)
				}
			}
		}
	}

	val targetElement = targetRow.element ?: return false

	return when (mode) {
		TreeDropMode.ON -> {
			moveElementInForestViaSession(
				session = session,
				sourceId = elementId,
				targetParentId = targetElement.name,
				targetIndex = targetElement.children.size,
				repositionWhenReparented = repositionWhenReparented,
				expandPath = targetRow.path,
			)
		}

		TreeDropMode.BEFORE, TreeDropMode.AFTER -> {
			if (targetRow.parentGroupId != null) {
				val groupId = targetRow.parentGroupId
				val rawIndex =
					targetRow.groupChildIndex
						?: document.findGroup(groupId)?.children?.indexOfFirst { child ->
							child is GroupChild.ElementRef && child.elementId == targetElement.name
						} ?: -1

				if (rawIndex < 0) {
					return false
				}

				val desiredIndex = rawIndex + if (mode == TreeDropMode.AFTER) 1 else 0
				val adjustedIndex = adjustGroupChildIndexForElement(document, elementId, groupId, desiredIndex)

				moveElementIntoGroupWithReposition(session, elementId, groupId, adjustedIndex, repositionWhenReparented)
			} else {
				val desiredIndex = targetRow.indexInParent + if (mode == TreeDropMode.AFTER) 1 else 0

				moveElementInForestViaSession(
					session = session,
					sourceId = elementId,
					targetParentId = targetRow.parentId,
					targetIndex = desiredIndex,
					repositionWhenReparented = repositionWhenReparented,
					expandPath = null,
				)
			}
		}
	}
}

/**
 * Applies a group drop onto a group row or an element row.
 *
 * @param EditorSession session The editing session.
 * @param GroupId groupId The dragged group id.
 * @param TreeRow targetRow The row under the pointer.
 * @param TreeDropMode mode The drop band.
 * @return Boolean True when the drop changed the document.
 */
private fun applyGroupDrop(
	session: EditorSession,
	groupId: GroupId,
	targetRow: TreeRow,
	mode: TreeDropMode,
): Boolean {
	val document = session.document
	val targetGroup = targetRow.group

	if (targetGroup != null) {
		if (targetGroup.id == groupId || targetGroup.id in document.groupSubtreeIds(groupId)) {
			return false
		}

		return when (mode) {
			TreeDropMode.ON -> {
				val moved = session.moveGroup(groupId, targetGroup.id, null)

				if (moved) {
					session.setGroupCollapsed(targetGroup.id, false)
				}

				moved
			}

			TreeDropMode.BEFORE, TreeDropMode.AFTER -> {
				val parentGroupId = document.groupParent(targetGroup.id)
				val rawIndex =
					if (parentGroupId != null) {
						document.findGroup(parentGroupId)?.children?.indexOfFirst { child ->
							child is GroupChild.GroupRef && child.groupId == targetGroup.id
						} ?: -1
					} else {
						document.rootGroups().indexOfFirst { group -> group.id == targetGroup.id }
					}

				if (rawIndex < 0) {
					return false
				}

				val desiredIndex = rawIndex + if (mode == TreeDropMode.AFTER) 1 else 0
				val adjustedIndex = adjustGroupIndex(document, groupId, parentGroupId, desiredIndex)

				session.moveGroup(groupId, parentGroupId, adjustedIndex)
			}
		}
	}

	val targetElement = targetRow.element ?: return false
	val elementParentGroupId = document.elementGroupId(targetElement.name)

	if (elementParentGroupId != null) {
		val parentGroup = document.findGroup(elementParentGroupId) ?: return false
		val rawIndex =
			parentGroup.children.indexOfFirst { child ->
				child is GroupChild.ElementRef && child.elementId == targetElement.name
			}

		if (rawIndex < 0) {
			return false
		}

		val desiredIndex = rawIndex + if (mode == TreeDropMode.AFTER) 1 else 0
		val adjustedIndex = adjustGroupIndex(document, groupId, elementParentGroupId, desiredIndex)

		return session.moveGroup(groupId, elementParentGroupId, adjustedIndex)
	}

	return session.moveGroup(groupId, null, null)
}

/**
 * Adjusts a destination child index when the element is already a child of the destination group.
 *
 * @param EditorDocument document The current document.
 * @param ElementId elementId The moved element id.
 * @param GroupId destinationGroupId The destination group id.
 * @param Int desiredIndex The index computed before removing the source reference.
 * @return Int The index to pass after source removal.
 */
private fun adjustGroupChildIndexForElement(
	document: EditorDocument,
	elementId: ElementId,
	destinationGroupId: GroupId,
	desiredIndex: Int,
): Int {
	if (document.elementGroupId(elementId) != destinationGroupId) {
		return desiredIndex
	}

	val group = document.findGroup(destinationGroupId) ?: return desiredIndex
	val sourceIndex =
		group.children.indexOfFirst { child ->
			child is GroupChild.ElementRef && child.elementId == elementId
		}

	return if (sourceIndex >= 0 && sourceIndex < desiredIndex) desiredIndex - 1 else desiredIndex
}

/**
 * Adjusts a destination child index when the group is already a child of the destination parent.
 *
 * @param EditorDocument document The current document.
 * @param GroupId groupId The moved group id.
 * @param GroupId? destinationParentGroupId The destination parent group id, or null for the root.
 * @param Int desiredIndex The index computed before removing the source reference.
 * @return Int The index to pass after source removal.
 */
private fun adjustGroupIndex(
	document: EditorDocument,
	groupId: GroupId,
	destinationParentGroupId: GroupId?,
	desiredIndex: Int,
): Int {
	val sourceParentId = document.groupParent(groupId)

	if (sourceParentId != destinationParentGroupId) {
		return desiredIndex
	}

	val sourceIndex =
		if (sourceParentId != null) {
			document.findGroup(sourceParentId)?.children?.indexOfFirst { child ->
				child is GroupChild.GroupRef && child.groupId == groupId
			} ?: -1
		} else {
			document.rootGroups().indexOfFirst { group -> group.id == groupId }
		}

	return if (sourceIndex >= 0 && sourceIndex < desiredIndex) desiredIndex - 1 else desiredIndex
}

/**
 * Moves an element into a group or out to the root, compensating its transform when it was nested.
 *
 * @param EditorSession session The editing session.
 * @param ElementId elementId The element to move.
 * @param GroupId? groupId The destination group id, or null for the ungrouped root.
 * @param Int? index The destination child or root index.
 * @param Boolean repositionWhenReparented Whether reparented elements keep their world position.
 * @return Boolean True when the document changed.
 */
private fun moveElementIntoGroupWithReposition(
	session: EditorSession,
	elementId: ElementId,
	groupId: GroupId?,
	index: Int?,
	repositionWhenReparented: Boolean,
): Boolean {
	val document = session.document
	val sourceElement = document.findElement(elementId) ?: return false
	val isRoot = document.rootElements.any { element -> element.name == elementId }

	if (!isRoot && repositionWhenReparented) {
		val oldParentPath = findParentElementPath(document.rootElements, elementId)
		val repositioned = repositionElementAfterReparent(sourceElement, oldParentPath, emptyList())

		if (repositioned != sourceElement) {
			session.updateElement(elementId) { repositioned }
		}
	}

	return session.moveElementIntoGroup(elementId, groupId, index)
}

/**
 * Applies an element-tree move through the session and removes any group reference the moved element held.
 *
 * @param EditorSession session The editing session.
 * @param ElementId sourceId The dragged element id.
 * @param ElementId? targetParentId The destination element parent id, or null for the root.
 * @param Int targetIndex The insertion index in the destination before source removal.
 * @param Boolean repositionWhenReparented Whether reparented elements keep their world position.
 * @param String? expandPath The collapsed path to expand when dropping onto an element, or null.
 * @return Boolean True when the document changed.
 */
private fun moveElementInForestViaSession(
	session: EditorSession,
	sourceId: ElementId,
	targetParentId: ElementId?,
	targetIndex: Int,
	repositionWhenReparented: Boolean,
	expandPath: String?,
): Boolean =
	session.updateDocument { document ->
		val movedRoots =
			moveElementInForest(
				rootElements = document.rootElements,
				sourceId = sourceId,
				targetParentId = targetParentId,
				targetIndex = targetIndex,
				repositionWhenReparented = repositionWhenReparented,
			) ?: return@updateDocument document
		val updatedGroups =
			document.groups.map { group ->
				group.copy(
					children =
						group.children.filterNot { child ->
							child is GroupChild.ElementRef && child.elementId == sourceId
						},
				)
			}
		val collapsedPaths = parseCollapsedTreePaths(document.collapsedPaths)
		val updatedCollapsed = if (expandPath != null) collapsedPaths - expandPath else collapsedPaths

		document.copy(
			rootElements = movedRoots,
			groups = updatedGroups,
			collapsedPaths = serializeCollapsedTreePaths(updatedCollapsed),
		)
	}

/**
 * Derives a deterministic fallback row color for an element without a configured color.
 *
 * The Java implementation fell back to white when the color config had no entry for an element name;
 * hashing the name to a stable palette-readable hue keeps rows distinguishable without a config.
 *
 * @param String elementName The element's document name.
 * @param Boolean darkMode Whether the dark shell palette is active.
 * @return Color The row's text color.
 */
internal fun treeElementColor(elementName: String, darkMode: Boolean): Color {
	val hash = elementName.hashCode().toLong() and 0xFFFFFFFFL
	val hue = (hash % 360L).toFloat()
	val saturation = if (darkMode) 0.55f else 0.7f
	val value = if (darkMode) 0.95f else 0.55f

	return Color.hsv(hue, saturation, value)
}

/**
 * Resolves the configured opaque color for an element, inheriting the nearest configured ancestor when the
 * element itself has no entry.
 *
 * @param String elementName The element's document name.
 * @param Map<String, Int> colorConfig The configured opaque ARGB colors keyed by lowercase element name.
 * @param List<String> ancestorNames The ancestor element names from root to direct parent.
 * @return Color? The configured color, or null when neither the element nor an ancestor is configured.
 */
internal fun resolveConfiguredTreeElementColor(
	elementName: String,
	colorConfig: Map<String, Int>,
	ancestorNames: List<String> = emptyList(),
): Color? {
	var inheritedColor: Int? = null

	for (ancestorName in ancestorNames) {
		val configuredAncestorColor = colorConfig[ancestorName.lowercase()]

		if (configuredAncestorColor != null) {
			inheritedColor = configuredAncestorColor
		}
	}

	val configuredColor = colorConfig[elementName.lowercase()] ?: inheritedColor
	val resolvedColor = configuredColor ?: return null

	return Color(resolvedColor)
}

/**
 * Resolves one element row's text color from the color config by lowercased name, or the deterministic fallback.
 *
 * @param String elementName The element's document name.
 * @param Boolean darkMode Whether the dark shell palette is active.
 * @param Map<String, Int> colorConfig The configured opaque ARGB colors keyed by lowercase element name.
 * @param List<String> ancestorNames The ancestor element names from root to direct parent.
 * @return Color The row's text color.
 */
internal fun resolveTreeElementColor(
	elementName: String,
	darkMode: Boolean,
	colorConfig: Map<String, Int>,
	ancestorNames: List<String> = emptyList(),
): Color {
	val configuredColor = resolveConfiguredTreeElementColor(elementName, colorConfig, ancestorNames)

	if (configuredColor != null) {
		return configuredColor
	}

	return treeElementColor(elementName, darkMode)
}