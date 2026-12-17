package at.vintagestory.modelcreator.edit

/**
 * The session state a save can carry and reopen with: the editing selection and view flags.  It is
 * fitted to the document it opens on so stale ids never survive a load.
 *
 * @property EditorSelection selection The editing selection to open with.
 * @property EditorViewState view The view state to open with.
 */
data class SessionViewState(
	val selection: EditorSelection = EditorSelection(),
	val view: EditorViewState = EditorViewState(),
) {
	/**
	 * Drops every selection id and rotated-face cache entry that [document] cannot satisfy.
	 *
	 * @param EditorDocument document The document the session opens on.
	 * @return SessionViewState The fitted state.
	 */
	fun fittedTo(document: EditorDocument): SessionViewState {
		val elementId = selection.selectedElementId?.takeIf { id -> document.findElement(id) != null }
		val element = elementId?.let { id -> document.findElement(id) }
		val face = if (element == null) null else selection.selectedFace?.takeIf { side -> element.faces.containsKey(side) }
		val selectedElementIds =
			selection.effectiveElementIds().filterTo(LinkedHashSet()) { id -> document.findElement(id) != null }
		val attachmentPointId =
			selection.selectedAttachmentPointId?.takeIf { code -> document.findAttachmentPoint(code) != null }
		val animationId = selection.selectedAnimationId?.takeIf { id -> document.findAnimation(id) != null }
		val fittedSelection =
			selection.copy(
				selectedElementId = elementId,
				selectedFace = face,
				selectedAttachmentPointId = attachmentPointId,
				selectedAnimationId = animationId,
				selectedElementIds = selectedElementIds,
			)
		val fittedView =
			view.copy(
				rotatedFacesByElement =
					view.rotatedFacesByElement.filterKeys { id -> document.findElement(id) != null },
			)

		return copy(selection = fittedSelection, view = fittedView)
	}
}