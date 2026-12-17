package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * How a [Change] participates in undo.  Reconciles the change-event bus with the undo stack: every
 * mutation emits a change, while only a subset become history steps.
 */
sealed interface Undoability {
	/** Pushes its own history step. */
	data object Undoable : Undoability

	/**
	 * Pushes a step, but consecutive changes sharing the same key merge into one gesture.
	 *
	 * @property String key The coalescing identity; consecutive changes sharing it merge.
	 */
	data class Coalescing(val key: String) : Undoability

	/** Emits on the change bus but is never a history step. */
	data object Transient : Undoability
}

/**
 * A described edit.  The description carries what changed, not how to undo it, because undo restores
 * immutable snapshots.  [labelKey] is a stable string the UI layer resolves to a localized label.
 */
sealed interface Change {
	/** Whether this change is a history step, and how it coalesces. */
	val undoability: Undoability

	/** A stable key the UI maps to a localized label, or null for an unnamed step. */
	val labelKey: String?
}

/** The fallback descriptor for an edit that has no dedicated label yet. */
data object UnspecifiedChange : Change {
	override val undoability: Undoability = Undoability.Undoable

	override val labelKey: String? = null
}

/** Changes to an element in the model tree. */
sealed interface ElementChange : Change {
	/**
	 * Adds an element to the tree.
	 *
	 * @property ElementId id The added element id.
	 * @property ElementId? parentId The parent id, or null for a root element.
	 */
	data class Add(val id: ElementId, val parentId: ElementId?) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.add"
	}

	/**
	 * Removes an element and its subtree.
	 *
	 * @property ElementId id The removed element id.
	 */
	data class Remove(val id: ElementId) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.remove"
	}

	/**
	 * Duplicates an element beside the original.
	 *
	 * @property ElementId sourceId The source element id.
	 * @property ElementId duplicateId The created duplicate id.
	 */
	data class Duplicate(val sourceId: ElementId, val duplicateId: ElementId) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.duplicate"
	}

	/**
	 * Renames an element and retargets references to it.
	 *
	 * @property ElementId id The previous element id.
	 * @property ElementId newName The new element id.
	 */
	data class Rename(val id: ElementId, val newName: ElementId) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.rename"
	}

	/**
	 * Updates one element through a pure transform.
	 *
	 * @property ElementId id The updated element id.
	 */
	data class Update(val id: ElementId) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.update"
	}

	/**
	 * Sets or clears an element's step-parent id.
	 *
	 * @property ElementId id The child element id.
	 * @property ElementId? stepParentId The step-parent id, or null when detached.
	 */
	data class StepParent(val id: ElementId, val stepParentId: ElementId?) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.stepParent"
	}

	/**
	 * Rotates the selected element tree by quarter turns.
	 *
	 * @property ElementId id The selected element id.
	 * @property Int xSteps The quarter turns around the X axis.
	 * @property Int ySteps The quarter turns around the Y axis.
	 * @property Int zSteps The quarter turns around the Z axis.
	 */
	data class Rotate90(
		val id: ElementId,
		val xSteps: Int,
		val ySteps: Int,
		val zSteps: Int,
	) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.rotate"
	}

	/**
	 * Resizes the selected element tree.
	 *
	 * @property ElementId id The selected element id.
	 * @property Float size The size multiplier.
	 * @property Boolean scaleUv The Java Scale UV checkbox state.
	 */
	data class Resize(val id: ElementId, val size: Float, val scaleUv: Boolean) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.resize"
	}

	/**
	 * Applies an auto-guessed wind mode to the selected tree or whole forest.
	 *
	 * @property Int mode The wind mode to assign.
	 */
	data class WindMode(val mode: Int) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.windMode"
	}

	/**
	 * Assigns a project type to every face in the forest.
	 *
	 * @property String projectType The project type to assign.
	 */
	data class SetProjectType(val projectType: String) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.projectType"
	}

	/** Rounds every element transform to one decimal place. */
	data object ReduceDecimals : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.reduceDecimals"
	}

	/** Adds generated snow layer children across the forest. */
	data object GenerateSnowLayers : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.generateSnowLayers"
	}

	/**
	 * Removes several elements and their subtrees in one step.
	 *
	 * @property Set<ElementId> ids The removed element ids.
	 */
	data class RemoveMany(val ids: Set<ElementId>) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.remove"
	}

	/**
	 * Duplicates several elements beside their originals in one step.
	 *
	 * @property Set<ElementId> sourceIds The source element ids.
	 * @property Set<ElementId> duplicateIds The created duplicate ids.
	 */
	data class DuplicateMany(val sourceIds: Set<ElementId>, val duplicateIds: Set<ElementId>) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.duplicate"
	}

	/**
	 * Sets the editor visibility flag on one or more elements.
	 *
	 * @property Set<ElementId> ids The updated element ids.
	 * @property Boolean visible The new render-in-editor flag.
	 */
	data class SetVisible(val ids: Set<ElementId>, val visible: Boolean) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.visibility"
	}

	/**
	 * Translates one or more elements in one step.
	 *
	 * @property Set<ElementId> ids The moved element ids.
	 */
	data class Move(val ids: Set<ElementId>) : ElementChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.element.move"
	}
}

/** Changes to the persistent outliner group layers. */
sealed interface GroupChange : Change {
	/**
	 * Adds an empty group layer.
	 *
	 * @property GroupId id The added group id.
	 */
	data class Add(val id: GroupId) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.add"
	}

	/**
	 * Renames a group layer.
	 *
	 * @property GroupId id The renamed group id.
	 * @property String newName The resulting unique name.
	 */
	data class Rename(val id: GroupId, val newName: String) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.rename"
	}

	/**
	 * Deletes a group layer and its contents.
	 *
	 * @property GroupId id The removed group id.
	 */
	data class Remove(val id: GroupId) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.remove"
	}

	/**
	 * Dissolves a group layer while keeping its elements and nested groups.
	 *
	 * @property GroupId id The dissolved group id.
	 */
	data class Ungroup(val id: GroupId) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.ungroup"
	}

	/**
	 * Sets a group layer's editor visibility.
	 *
	 * @property GroupId id The updated group id.
	 * @property Boolean visible The new visibility flag.
	 */
	data class SetVisible(val id: GroupId, val visible: Boolean) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.visibility"
	}

	/**
	 * Sets a group layer's collapsed state.
	 *
	 * @property GroupId id The updated group id.
	 * @property Boolean collapsed The new collapsed flag.
	 */
	data class SetCollapsed(val id: GroupId, val collapsed: Boolean) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.collapse"
	}

	/**
	 * Moves or reorders a group layer among the root and nested groups.
	 *
	 * @property GroupId id The moved group id.
	 * @property GroupId? parentGroupId The destination parent group, or null for the root.
	 * @property Int? index The target child index, or null for the end.
	 */
	data class MoveGroup(val id: GroupId, val parentGroupId: GroupId?, val index: Int?) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.move"
	}

	/**
	 * Moves an element into, out of, or within a group layer.
	 *
	 * @property ElementId elementId The moved element id.
	 * @property GroupId? groupId The destination group, or null for the ungrouped root.
	 * @property Int? index The target child or root index, or null for the end.
	 */
	data class MoveElement(val elementId: ElementId, val groupId: GroupId?, val index: Int?) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.moveElement"
	}

	/**
	 * Creates a group layer containing the current element selection.
	 *
	 * @property GroupId groupId The created group id.
	 */
	data class GroupElements(val groupId: GroupId) : GroupChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.group.groupElements"
	}
}

/** Changes to element UV placement. */
sealed interface UvChange : Change {
	/**
	 * Recomputes the face UVs of one element.
	 *
	 * @property ElementId id The updated element id.
	 */
	data class UpdateUV(val id: ElementId) : UvChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.uv.update"
	}

	/**
	 * Applies the default entity-unwrap layout to one element.
	 *
	 * @property ElementId id The updated element id.
	 */
	data class DefaultUnwrap(val id: ElementId) : UvChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.uv.unwrap"
	}

	/**
	 * Randomizes one element's texture placement.
	 *
	 * @property ElementId id The updated element id.
	 * @property Boolean randomizeChildren Whether children are randomized too.
	 */
	data class RandomizeTexture(val id: ElementId, val randomizeChildren: Boolean) : UvChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.uv.randomize"
	}
}

/** Changes to document animations. */
sealed interface AnimationChange : Change {
	/**
	 * Adds a shallow animation copy to the document.
	 *
	 * @property AnimationId id The added animation id.
	 */
	data class Add(val id: AnimationId) : AnimationChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.animation.add"
	}

	/**
	 * Updates one animation through a pure transform.
	 *
	 * @property AnimationId id The updated animation id.
	 */
	data class Update(val id: AnimationId) : AnimationChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.animation.update"
	}
}

/** Changes to document texture bookkeeping. */
sealed interface TextureChange : Change {
	/**
	 * Adds or replaces a loaded texture entry.
	 *
	 * @property TextureCode code The stored texture code.
	 */
	data class Put(val code: TextureCode) : TextureChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.texture.put"
	}

	/**
	 * Renames a texture code in the map and on every face.
	 *
	 * @property TextureCode oldCode The existing texture code.
	 * @property TextureCode newCode The replacement code.
	 */
	data class UpdateCode(val oldCode: TextureCode, val newCode: TextureCode) : TextureChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.texture.rename"
	}

	/**
	 * Sets one texture's voxel size.
	 *
	 * @property TextureCode code The texture code.
	 */
	data class SetSize(val code: TextureCode) : TextureChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.texture.size"
	}

	/**
	 * Sets the default texture dimensions.
	 *
	 * @property Int width The texture width in voxels.
	 * @property Int height The texture height in voxels.
	 */
	data class SetDimensions(val width: Int, val height: Int) : TextureChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.texture.dimensions"
	}

	/** Removes unused texture entries and size records. */
	data object ClearUnused : TextureChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.texture.clearUnused"
	}
}

/** Changes to document-wide settings. */
sealed interface DocumentChange : Change {
	/** Clears the model, animations, and textures. */
	data object Clear : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.clear"
	}

	/**
	 * Sets entity-mode automatic unwrapping.
	 *
	 * @property Boolean enabled The new flag.
	 */
	data class SetEntityTextureMode(val enabled: Boolean) : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.entityTextureMode"
	}

	/**
	 * Sets ambient occlusion.
	 *
	 * @property Boolean enabled The new flag.
	 */
	data class SetAmbientOcclusion(val enabled: Boolean) : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.ambientOcclusion"
	}

	/**
	 * Sets whether rotation unlocks all angles.
	 *
	 * @property Boolean enabled The new flag.
	 */
	data class SetAllAngles(val enabled: Boolean) : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.allAngles"
	}

	/**
	 * Sets the main backdrop shape name.
	 *
	 * @property String? shapeName The backdrop shape name, or null to clear it.
	 */
	data class SetBackDropShape(val shapeName: String?) : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.backDropShape"
	}

	/**
	 * Sets the mount backdrop shape name.
	 *
	 * @property String? shapeName The mount backdrop shape name, or null to clear it.
	 */
	data class SetMountBackDropShape(val shapeName: String?) : DocumentChange {
		override val undoability: Undoability = Undoability.Undoable

		override val labelKey: String = "change.document.mountBackDropShape"
	}
}