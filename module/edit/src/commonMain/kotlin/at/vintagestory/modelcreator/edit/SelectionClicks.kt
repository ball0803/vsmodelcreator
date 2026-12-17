package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * The pointer modifier that selects one of the three click-selection gestures.
 */
enum class SelectionClickModifier {
	/** A plain click replaces the selection with the clicked element. */
	Replace,

	/** A Ctrl/Cmd click toggles the clicked element and makes it active when added. */
	Toggle,

	/** A Shift click selects the contiguous visible range from the anchor to the clicked element. */
	Range,
}

/**
 * Computes the element selection after one outliner click gesture.
 *
 * Plain clicks replace the selection, Ctrl/Cmd toggles membership, and Shift selects the contiguous
 * range between the current anchor and the clicked row over [visibleOrder].  The active element
 * becomes the clicked element for replace and range clicks, and face or attachment selections are
 * cleared when the active element changes.
 *
 * @param EditorSelection current The selection before the click.
 * @param ElementId clicked The clicked element id.
 * @param List<ElementId> visibleOrder The visible row element ids, top to bottom.
 * @param SelectionClickModifier modifier The pointer modifier of the click.
 * @return EditorSelection The resulting selection.
 */
fun selectionAfterClick(
	current: EditorSelection,
	clicked: ElementId,
	visibleOrder: List<ElementId>,
	modifier: SelectionClickModifier,
): EditorSelection {
	when (modifier) {
		SelectionClickModifier.Replace -> {
			return selectionWithActive(current, LinkedHashSet<ElementId>().also { ids -> ids.add(clicked) }, clicked)
		}

		SelectionClickModifier.Toggle -> {
			val currentIds = current.effectiveElementIds()

			if (clicked in currentIds) {
				val remaining = currentIds.filterTo(LinkedHashSet()) { elementId -> elementId != clicked }
				val active =
					if (current.selectedElementId == clicked) {
						remaining.lastOrNull()
					} else {
						current.selectedElementId?.takeIf { elementId -> elementId in remaining } ?: remaining.lastOrNull()
					}

				return selectionWithActive(current, remaining, active)
			}

			val extended = LinkedHashSet<ElementId>(currentIds)

			extended.add(clicked)

			return selectionWithActive(current, extended, clicked)
		}

		SelectionClickModifier.Range -> {
			val ordered = visibleOrder.distinct()
			val clickedIndex = ordered.indexOf(clicked)

			if (clickedIndex < 0) {
				return selectionWithActive(current, LinkedHashSet<ElementId>().also { ids -> ids.add(clicked) }, clicked)
			}

			val currentIds = current.effectiveElementIds()
			val anchor =
				current.selectedElementId?.takeIf { elementId -> elementId in ordered }
					?: currentIds.firstOrNull { elementId -> elementId in ordered }
					?: clicked
			val anchorIndex = ordered.indexOf(anchor).takeIf { index -> index >= 0 } ?: clickedIndex
			val rangeStart = minOf(anchorIndex, clickedIndex)
			val rangeEnd = maxOf(anchorIndex, clickedIndex)
			val rangeIds = LinkedHashSet(ordered.subList(rangeStart, rangeEnd + 1))

			return selectionWithActive(current, rangeIds, clicked)
		}
	}
}

/**
 * Applies a new element set and active row, clearing per-active selections when the active changes.
 *
 * @param EditorSelection current The selection before the click.
 * @param Set<ElementId> selectedIds The new selected element set.
 * @param ElementId? active The new active element id, or null when none is active.
 * @return EditorSelection The updated selection.
 */
private fun selectionWithActive(
	current: EditorSelection,
	selectedIds: Set<ElementId>,
	active: ElementId?,
): EditorSelection {
	val activeChanged = current.selectedElementId != active

	return current.copy(
		selectedElementId = active,
		selectedElementIds = selectedIds,
		selectedFace = if (activeChanged) null else current.selectedFace,
		selectedAttachmentPointId = if (activeChanged) null else current.selectedAttachmentPointId,
	)
}