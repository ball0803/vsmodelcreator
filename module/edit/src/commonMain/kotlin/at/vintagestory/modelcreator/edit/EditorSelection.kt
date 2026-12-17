package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * The editing selection, which belongs to the session rather than the document.
 *
 * @property ElementId? selectedElementId The active element, or null when nothing is selected.
 * @property BlockFacing? selectedFace The selected face of the active element, or null when none is selected.
 * @property AnimationId? selectedAnimationId The selected animation, or null when none is selected.
 * @property Int currentFrame The animation playhead, in animation frames.
 * @property AttachmentPointId? selectedAttachmentPointId The selected attachment point, or null when none is selected.
 * @property Boolean playAnimation Whether the selected animation is playing.
 * @property Set<ElementId> selectedElementIds The selected elements; empty with a non-null active id means the active id alone is selected.
 */
data class EditorSelection(
	val selectedElementId: ElementId? = null,
	val selectedFace: BlockFacing? = null,
	val selectedAnimationId: AnimationId? = null,
	val currentFrame: Int = 0,
	val selectedAttachmentPointId: AttachmentPointId? = null,
	val playAnimation: Boolean = false,
	val selectedElementIds: Set<ElementId> = emptySet(),
) {
	/**
	 * Returns every selected element, normalizing the legacy single-active form.
	 *
	 * @return Set<ElementId> The active element plus the selected set.
	 */
	fun effectiveElementIds(): Set<ElementId> {
		val normalized = LinkedHashSet<ElementId>()

		normalized.addAll(selectedElementIds)
		selectedElementId?.let { elementId -> normalized.add(elementId) }

		return normalized
	}

	/**
	 * Removes one element from the selection, promoting a remaining member when the active row was removed.
	 *
	 * @param ElementId elementId The element to deselect.
	 * @return EditorSelection The selection without [elementId].
	 */
	fun deselectElement(elementId: ElementId): EditorSelection {
		val remaining = effectiveElementIds().filterTo(LinkedHashSet()) { selected -> selected != elementId }

		if (remaining.size == effectiveElementIds().size) {
			return this
		}

		val active = selectedElementId
		val nextActive =
			when {
				active == elementId -> remaining.lastOrNull()
				active != null && active in remaining -> active
				active == null -> null
				else -> remaining.lastOrNull()
			}
		val activeChanged = nextActive != active

		return copy(
			selectedElementId = nextActive,
			selectedElementIds = remaining,
			selectedFace = if (activeChanged) null else selectedFace,
			selectedAttachmentPointId = if (activeChanged) null else selectedAttachmentPointId,
		)
	}
}

/**
 * View state that the session owns but the document never carries.
 *
 * @property Boolean textureRenderingEnabled Whether the renderer draws textures.
 * @property Boolean roundUvMode Whether auto-UV rounds the face extent instead of flooring it.
 * @property Double noTextureScale The pixel scale used for a face with no loaded texture.
 * @property Map<ElementId, List<BlockFacing>> rotatedFacesByElement The last rotated face order computed per element.
 */
data class EditorViewState(
	val textureRenderingEnabled: Boolean = true,
	val roundUvMode: Boolean = true,
	val noTextureScale: Double = 2.0,
	val rotatedFacesByElement: Map<ElementId, List<BlockFacing>> = emptyMap(),
)

/**
 * One observed value of the editor session.
 *
 * @property EditorDocument document The immutable project document.
 * @property EditorSelection selection The editing selection.
 * @property EditorViewState view The view state beside the document.
 */
data class EditorState(
	val document: EditorDocument = EditorDocument(),
	val selection: EditorSelection = EditorSelection(),
	val view: EditorViewState = EditorViewState(),
)