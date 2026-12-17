package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * A selectable editing entity, addressed by typed id.  A closed taxonomy so a `when` over a selection is
 * exhaustive.
 */
sealed interface SelectionTarget {
	/**
	 * An element in the model tree.
	 *
	 * @property ElementId id The element id.
	 */
	data class Element(val id: ElementId) : SelectionTarget

	/**
	 * One face side of an element.
	 *
	 * @property ElementId elementId The owning element id.
	 * @property BlockFacing side The face side.
	 */
	data class Face(val elementId: ElementId, val side: BlockFacing) : SelectionTarget

	/**
	 * An attachment point on an element.
	 *
	 * @property AttachmentPointId id The attachment point code.
	 */
	data class AttachmentPoint(val id: AttachmentPointId) : SelectionTarget

	/**
	 * A document animation.
	 *
	 * @property AnimationId id The animation name.
	 */
	data class Animation(val id: AnimationId) : SelectionTarget
}

/**
 * The kinds of selectable target a by-kind Select All or Invert filters to.
 */
enum class SelectableKind {
	/** An element in the model tree. */
	Element,

	/** One face side of an element. */
	Face,

	/** An attachment point on an element. */
	AttachmentPoint,

	/** A document animation. */
	Animation,
}

/**
 * An immutable selection: the set of selected targets plus the active primary one.  The active target
 * is always a member of [targets], or null when the selection is empty.
 *
 * @property Set<SelectionTarget> targets The selected targets, empty when nothing is selected.
 * @property SelectionTarget? active The primary target, or null when [targets] is empty.
 */
data class Selection(
	val targets: Set<SelectionTarget> = emptySet(),
	val active: SelectionTarget? = null,
) {
	/** True when nothing is selected. */
	val isEmpty: Boolean
		get() = targets.isEmpty()

	/** The number of selected targets. */
	val size: Int
		get() = targets.size

	/**
	 * Reports whether the given target is part of this selection.
	 *
	 * @param SelectionTarget target The target to test.
	 * @return Boolean True when [target] is selected.
	 */
	operator fun contains(target: SelectionTarget): Boolean = target in targets
}

/**
 * Pure transformations over a [Selection], one per selection gesture.  Each returns a new immutable
 * selection and never mutates its input.
 */
object SelectionOps {
	/**
	 * Replaces the whole selection with a single target.
	 *
	 * @param SelectionTarget target The sole target to select.
	 * @return Selection A selection holding only [target], with it active.
	 */
	fun replace(target: SelectionTarget): Selection = Selection(setOf(target), target)

	/**
	 * Toggles a target's membership, removing it when present and adding it otherwise.
	 *
	 * @param Selection selection The selection to modify.
	 * @param SelectionTarget target The target to toggle.
	 * @return Selection The resulting selection.
	 */
	fun toggle(selection: Selection, target: SelectionTarget): Selection =
		if (target in selection.targets) {
			val remaining = selection.targets - target

			Selection(remaining, remaining.lastOrNull())
		} else {
			Selection(selection.targets + target, target)
		}

	/**
	 * Adds a target without removing anything, making it active.
	 *
	 * @param Selection selection The selection to extend.
	 * @param SelectionTarget target The target to add.
	 * @return Selection The extended selection.
	 */
	fun add(selection: Selection, target: SelectionTarget): Selection =
		Selection(selection.targets + target, target)

	/**
	 * Clears the selection.
	 *
	 * @return Selection An empty selection.
	 */
	fun clear(): Selection = Selection()

	/**
	 * Selects every selectable target in [document].
	 *
	 * @param Selection selection The current selection, whose active target is preserved when possible.
	 * @param EditorDocument document The document whose targets to select.
	 * @return Selection The selection holding every selectable target.
	 */
	fun selectAll(selection: Selection, document: EditorDocument): Selection {
		val allTargets = allSelectableTargets(document)
		val active = selection.active?.takeIf { target -> target in allTargets } ?: allTargets.lastOrNull()

		return Selection(allTargets, active)
	}

	/**
	 * Inverts the selection over every selectable target in [document].
	 *
	 * @param Selection selection The selection to invert.
	 * @param EditorDocument document The document whose targets define the domain.
	 * @return Selection The inverted selection.
	 */
	fun invert(selection: Selection, document: EditorDocument): Selection {
		val inverted = allSelectableTargets(document) - selection.targets

		return Selection(inverted, selection.active?.takeIf { target -> target in inverted })
	}

	/**
	 * Replaces the selection with every selectable target of one kind.
	 *
	 * @param Selection selection The current selection, whose active target is preserved when possible.
	 * @param EditorDocument document The document whose targets to select.
	 * @param SelectableKind kind The kind to select.
	 * @return Selection The selection holding every selectable target of [kind].
	 */
	fun selectAllOfKind(
		selection: Selection,
		document: EditorDocument,
		kind: SelectableKind,
	): Selection {
		val ofKind = allSelectableTargets(document, kind)
		val active = selection.active?.takeIf { target -> target in ofKind } ?: ofKind.lastOrNull()

		return Selection(ofKind, active)
	}

	/**
	 * Inverts the selection within one kind, leaving other kinds untouched.
	 *
	 * @param Selection selection The selection to invert.
	 * @param EditorDocument document The document whose targets define the domain.
	 * @param SelectableKind kind The kind to invert.
	 * @return Selection The selection with [kind]'s targets inverted.
	 */
	fun invertKind(
		selection: Selection,
		document: EditorDocument,
		kind: SelectableKind,
	): Selection {
		val ofKind = allSelectableTargets(document, kind)
		val otherKinds = selection.targets.filterTo(LinkedHashSet()) { target -> kindOf(target) != kind }
		val inverted = otherKinds + (ofKind - selection.targets)

		return Selection(inverted, selection.active?.takeIf { target -> target in inverted })
	}

	/**
	 * Expands every selected target to its document subtree.
	 *
	 * @param Selection selection The selection whose targets to expand.
	 * @param EditorDocument document The document the subtrees are read from.
	 * @return Selection The selection with every subtree included.
	 */
	fun selectHierarchy(selection: Selection, document: EditorDocument): Selection {
		if (selection.isEmpty) {
			return selection
		}

		val expanded = LinkedHashSet<SelectionTarget>()

		for (target in selection.targets) {
			expanded.addAll(document.subtreeTargets(target))
		}

		return Selection(expanded, selection.active ?: expanded.lastOrNull())
	}

	/**
	 * Enumerates every selectable target in [document], optionally narrowed to one kind.
	 *
	 * @param EditorDocument document The document to enumerate.
	 * @param SelectableKind? kind The one kind to enumerate, or null for every kind.
	 * @return Set<SelectionTarget> Every selectable target of [kind].
	 */
	private fun allSelectableTargets(
		document: EditorDocument,
		kind: SelectableKind? = null,
	): Set<SelectionTarget> {
		val targets = LinkedHashSet<SelectionTarget>()
		val elements = document.flattenElements()

		if (kind == null || kind == SelectableKind.Element) {
			for (element in elements) {
				targets.add(SelectionTarget.Element(element.name))
			}
		}

		if (kind == null || kind == SelectableKind.Face) {
			for (element in elements) {
				for (side in BlockFacing.entries) {
					if (element.faces.getValue(side).enabled) {
						targets.add(SelectionTarget.Face(element.name, side))
					}
				}
			}
		}

		if (kind == null || kind == SelectableKind.AttachmentPoint) {
			for (element in elements) {
				for (attachmentPoint in element.attachmentPoints) {
					targets.add(SelectionTarget.AttachmentPoint(attachmentPoint.code))
				}
			}
		}

		if (kind == null || kind == SelectableKind.Animation) {
			for (animation in document.animations) {
				targets.add(SelectionTarget.Animation(animation.name))
			}
		}

		return targets
	}

	/**
	 * Classifies [target] into its selectable kind.
	 *
	 * @param SelectionTarget target The target to classify.
	 * @return SelectableKind The target's kind.
	 */
	private fun kindOf(target: SelectionTarget): SelectableKind =
		when (target) {
			is SelectionTarget.Element -> SelectableKind.Element
			is SelectionTarget.Face -> SelectableKind.Face
			is SelectionTarget.AttachmentPoint -> SelectableKind.AttachmentPoint
			is SelectionTarget.Animation -> SelectableKind.Animation
		}
}

/**
 * Reports whether [target] names an entity this document currently has.
 *
 * @param SelectionTarget target The target to look up.
 * @return Boolean True when the document has the element, face, attachment point, or animation.
 */
fun EditorDocument.hasTarget(target: SelectionTarget): Boolean =
	when (target) {
		is SelectionTarget.Element -> findElement(target.id) != null
		is SelectionTarget.Face -> findElement(target.elementId)?.faces?.containsKey(target.side) == true
		is SelectionTarget.AttachmentPoint -> findAttachmentPoint(target.id) != null
		is SelectionTarget.Animation -> findAnimation(target.id) != null
	}

/**
 * Enumerates the document subtree rooted at [target], the target itself first in tree order.
 *
 * @param SelectionTarget target The subtree root.
 * @return List<SelectionTarget> The subtree's targets, [target] first.
 */
fun EditorDocument.subtreeTargets(target: SelectionTarget): List<SelectionTarget> =
	when (target) {
		is SelectionTarget.Element -> {
			val element = findElement(target.id)

			if (element == null) {
				listOf(target)
			} else {
				listOf(element).flattenElements().map { descendant -> SelectionTarget.Element(descendant.name) }
			}
		}

		is SelectionTarget.Face,
		is SelectionTarget.AttachmentPoint,
		is SelectionTarget.Animation,
		-> {
			listOf(target)
		}
	}

/**
 * Drops every target [document] cannot satisfy, keeping the active target valid.
 *
 * @param EditorDocument document The document the selection is fitted to.
 * @return Selection The fitted selection.
 */
fun Selection.fittedTo(document: EditorDocument): Selection {
	val surviving = targets.filterTo(LinkedHashSet()) { target -> document.hasTarget(target) }
	val active = active?.takeIf { target -> target in surviving } ?: surviving.lastOrNull()

	if (surviving.size == targets.size && active == this.active) {
		return this
	}

	return Selection(surviving, active)
}

/**
 * Converts the flat session selection into the typed target selection.
 *
 * @return Selection The typed targets represented by this selection.
 */
fun EditorSelection.toSelection(): Selection {
	val targets = LinkedHashSet<SelectionTarget>()
	val elementId = selectedElementId
	val face = selectedFace

	for (selectedId in effectiveElementIds()) {
		if (selectedId == elementId && face != null) {
			targets.add(SelectionTarget.Face(selectedId, face))
		}

		targets.add(SelectionTarget.Element(selectedId))
	}

	selectedAttachmentPointId?.let { code -> targets.add(SelectionTarget.AttachmentPoint(code)) }
	selectedAnimationId?.let { animationId -> targets.add(SelectionTarget.Animation(animationId)) }
	val active =
		when {
			elementId != null && face != null -> SelectionTarget.Face(elementId, face)
			elementId != null -> SelectionTarget.Element(elementId)
			selectedAttachmentPointId != null -> SelectionTarget.AttachmentPoint(selectedAttachmentPointId)
			selectedAnimationId != null -> SelectionTarget.Animation(selectedAnimationId)
			else -> null
		}

	return Selection(targets, active)
}

/**
 * Converts a typed target selection into the flat session selection, preserving playback fields from
 * [base].
 *
 * @param EditorSelection base The selection supplying the animation playhead and play flag.
 * @return EditorSelection The flat editing selection.
 */
fun Selection.toEditorSelection(base: EditorSelection = EditorSelection()): EditorSelection {
	val face = active as? SelectionTarget.Face ?: targets.filterIsInstance<SelectionTarget.Face>().firstOrNull()
	val element =
		active as? SelectionTarget.Element ?: targets.filterIsInstance<SelectionTarget.Element>().firstOrNull()
	val selectedElementId = face?.elementId ?: element?.id
	val selectedFace = face?.takeIf { target -> target.elementId == selectedElementId }?.side
	val selectedElementIds = LinkedHashSet<ElementId>()

	for (target in targets) {
		when (target) {
			is SelectionTarget.Element -> {
				selectedElementIds.add(target.id)
			}

			is SelectionTarget.Face -> {
				selectedElementIds.add(target.elementId)
			}

			is SelectionTarget.AttachmentPoint,
			is SelectionTarget.Animation,
			-> {}
		}
	}

	selectedElementId?.let { elementId -> selectedElementIds.add(elementId) }
	val attachmentPointId =
		(active as? SelectionTarget.AttachmentPoint)?.id
			?: targets.filterIsInstance<SelectionTarget.AttachmentPoint>().firstOrNull()?.id
	val animationId =
		(active as? SelectionTarget.Animation)?.id
			?: targets.filterIsInstance<SelectionTarget.Animation>().firstOrNull()?.id

	return base.copy(
		selectedElementId = selectedElementId,
		selectedFace = selectedFace,
		selectedAnimationId = animationId,
		selectedAttachmentPointId = attachmentPointId,
		selectedElementIds = selectedElementIds,
	)
}