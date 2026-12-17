package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.geometry.Mat4
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.random.Random

/**
 * External effects the editing layer cannot perform itself.
 *
 * @property Function save The save hook invoked by the save command.
 * @property Function reloadTextures The texture-reload hook invoked by the reload command.
 * @property Function requestSnowTexture The hook that asks for the snow layer texture to load.
 */
data class EditorSessionHooks(
	val save: (EditorSession) -> Unit = {},
	val reloadTextures: (EditorSession) -> Unit = {},
	val requestSnowTexture: () -> Unit = {},
)

/**
 * A step-child element bound to a parent element found outside the current document.
 *
 * @property ElementId childId The child element id.
 * @property ElementId stepParentId The step-parent id the child names.
 * @property Element parent The resolved backdrop parent element.
 */
data class StepParentBinding(
	val childId: ElementId,
	val stepParentId: ElementId,
	val parent: Element,
)

/**
 * The result of attaching the current document to a backdrop project.
 *
 * @property List<StepParentBinding> stepParentBindings The external step-parent bindings resolved in the backdrop.
 * @property List<Animation> backdropAnimations The backdrop animations with the document's key frames loaded.
 */
data class BackdropAttachment(
	val stepParentBindings: List<StepParentBinding>,
	val backdropAnimations: List<Animation>,
)

/**
 * The editor session over the immutable document, with selection, view state, and snapshot history.
 */
class EditorSession(
	initialDocument: EditorDocument = EditorDocument(),
	val hooks: EditorSessionHooks = EditorSessionHooks(),
	historyLimit: Int = DEFAULT_HISTORY_LIMIT,
	initialViewState: SessionViewState? = null,
) {
	private val openingViewState = initialViewState?.fittedTo(initialDocument)
	private val mutableState =
		MutableStateFlow(
			EditorState(
				document = initialDocument,
				selection = openingViewState?.selection ?: EditorSelection(),
				view = openingViewState?.view ?: EditorViewState(),
			),
		)
	private val historyCore =
		HistoryCore(
			EditorSnapshot(
				document = initialDocument,
				selection = mutableState.value.selection,
				view = mutableState.value.view,
			),
			historyLimit,
		)
	private val collaborators =
		SessionCollaborators(
			initialView = mutableState.value.view,
			onViewChange = { updatedView -> applyToolSettingsView(updatedView) },
		)
	private val requestBus = collaborators.requestBus
	private val mutableChanges = MutableSharedFlow<Change>(extraBufferCapacity = 64)
	private var ignoreModificationDepth = 0
	private var multiChangeActive = false
	private var multiChangeTouched = false
	private var multiChangeChange: Change = UnspecifiedChange
	private var multiChangeStartDocument: EditorDocument? = null
	private var transformGestureActive = false
	private var transformGestureElementId: ElementId? = null
	private var transformGestureStartElement: Element? = null
	private var transformGestureChange: Change = UnspecifiedChange

	/** The observable value of the session. */
	val state: StateFlow<EditorState> = mutableState.asStateFlow()

	/** The current immutable document. */
	val document: EditorDocument
		get() = mutableState.value.document

	/** The current selection. */
	val selection: EditorSelection
		get() = mutableState.value.selection

	/** The current view state. */
	val view: EditorViewState
		get() = mutableState.value.view

	/** The change-event bus: every recorded step emits here. */
	val changes: SharedFlow<Change> = mutableChanges.asSharedFlow()

	/** True when the live document differs from the last-saved document. */
	val dirty: StateFlow<Boolean>
		get() = historyCore.dirty

	/** The undo stack projected for the history panel. */
	val historyView: StateFlow<HistoryView>
		get() = historyCore.historyView

	/** The current transient user notice, or null when none is showing. */
	val notice: StateFlow<Notice?>
		get() = collaborators.notices.notice

	/** The external-effect request buses. */
	val requests: SessionRequests
		get() = requestBus

	/** The session's view tool settings. */
	val toolSettings: ToolSettings
		get() = collaborators.settings

	/**
	 * The retained-undo-step cap.  Lowering it trims the stack immediately and republishes the derived
	 * flags.
	 */
	var historyLimit: Int
		get() = historyCore.limit
		set(value) {
			historyCore.limit = value
			refreshFlags()
		}

	/**
	 * Reports whether the history can move to an older snapshot.
	 *
	 * @return Boolean True when undo is available.
	 */
	fun canUndo(): Boolean = historyCore.canUndo.value

	/**
	 * Reports whether the history can move to a newer snapshot.
	 *
	 * @return Boolean True when redo is available.
	 */
	fun canRedo(): Boolean = historyCore.canRedo.value

	/**
	 * Emits a transient user notice; it stays current until dismissed or replaced by a newer one.
	 *
	 * @param String messageKey The stable notice key the UI layer resolves to a localized message.
	 * @param NoticePlacement placement Where the shell surfaces the notice.
	 * @param List<String> arguments The values the message formats in, in its placeholder order.
	 */
	fun emitNotice(
		messageKey: String,
		placement: NoticePlacement = NoticePlacement.StatusBar,
		arguments: List<String> = emptyList(),
	) {
		collaborators.notices.emit(messageKey, placement, arguments)
	}

	/**
	 * Dismisses the notice with the given [serial], but only if it is still the current one.
	 *
	 * @param Long serial The serial of the notice to dismiss.
	 */
	fun clearNotice(serial: Long) {
		collaborators.notices.clear(serial)
	}

	/**
	 * Clears the history and makes the current state the only snapshot.
	 */
	fun clearHistory() {
		historyCore.clear(EditorSnapshot(document, selection, view))
		refreshFlags()
	}

	/**
	 * Moves the history back one snapshot and restores its document, selection, and view.
	 *
	 * @return Boolean True when an older snapshot was restored.
	 */
	fun undo(): Boolean {
		val restored = historyCore.undo() ?: return false
		applyRestoredSnapshot(restored)
		refreshFlags()

		return true
	}

	/**
	 * Moves the history forward one snapshot and restores its document, selection, and view.
	 *
	 * @return Boolean True when a newer snapshot was restored.
	 */
	fun redo(): Boolean {
		val restored = historyCore.redo() ?: return false
		applyRestoredSnapshot(restored)
		refreshFlags()

		return true
	}

	/**
	 * Jumps the history cursor directly to [index] and restores that step.
	 *
	 * @param Int index The target step index within [historyView].
	 * @return Boolean True when the cursor moved.
	 */
	fun jumpTo(index: Int): Boolean {
		val restored = historyCore.jumpTo(index) ?: return false
		applyRestoredSnapshot(restored)
		refreshFlags()

		return true
	}

	/**
	 * Opens a multi-change history block so multiple edits become one snapshot.
	 */
	fun beginMultichangeHistoryState() {
		if (!multiChangeActive) {
			multiChangeActive = true
			multiChangeTouched = false
			multiChangeChange = UnspecifiedChange
			multiChangeStartDocument = document
		}
	}

	/**
	 * Closes a multi-change history block and records one snapshot when an edit occurred inside it.
	 */
	fun endMultichangeHistoryState() {
		if (!multiChangeActive) {
			return
		}

		multiChangeActive = false
		val touched = multiChangeTouched
		val change = multiChangeChange
		multiChangeTouched = false
		multiChangeChange = UnspecifiedChange
		multiChangeStartDocument = null

		if (touched) {
			historyCore.push(EditorSnapshot(document, selection, view), change)
			refreshFlags()
			mutableChanges.tryEmit(change)
		}
	}

	/**
	 * Aborts a multi-change history block, restoring the document it began with and recording no history step.
	 *
	 * Used by an interactive gesture cancelled mid-flight (Escape or right-click) so the cancelled edits
	 * leave neither a document change nor an undo entry behind.
	 */
	fun abortMultichangeHistoryState() {
		if (!multiChangeActive) {
			return
		}

		multiChangeActive = false
		multiChangeTouched = false
		multiChangeChange = UnspecifiedChange
		val startDocument = multiChangeStartDocument
		multiChangeStartDocument = null

		if (startDocument != null && startDocument !== document) {
			mutableState.update { current -> current.copy(document = startDocument) }
		}

		refreshFlags()
	}

	/**
	 * Starts one interactive viewport transform gesture over the selected element.
	 *
	 * The gesture brackets its live updates in a multi-change history block, so confirming records at
	 * most one undo step and cancelling restores the exact pre-gesture document.  Each live update is
	 * computed from the element snapshot captured here, keeping drags free of accumulated rounding error.
	 *
	 * @return Boolean True when an element is selected and the gesture opened.
	 */
	fun beginTransformGesture(): Boolean {
		if (transformGestureActive || multiChangeActive) {
			return false
		}

		val selectedElementId = selection.selectedElementId ?: return false
		val selectedElement = document.findElement(selectedElementId) ?: return false

		beginMultichangeHistoryState()
		transformGestureActive = true
		transformGestureElementId = selectedElementId
		transformGestureStartElement = selectedElement
		transformGestureChange = ElementChange.Update(selectedElementId)

		return true
	}

	/**
	 * Translates the gesture's start element snapshot by a parent-space offset.
	 *
	 * @param Vector3 offset The parent-space translation offset.
	 * @return Boolean True when the live document changed.
	 */
	fun translateTransformGesture(offset: Vector3): Boolean {
		val startElement = transformGestureStartElement ?: return false

		if (offset.x == 0.0 && offset.y == 0.0 && offset.z == 0.0) {
			return applyTransformGesture(startElement)
		}

		val context = uvContext()
		val transformed = startElement.translatedBy(offset).updateUV(context)

		return applyTransformGesture(transformed)
	}

	/**
	 * Rotates the gesture's start element snapshot by fixed parent-space axis rotations.
	 *
	 * @param List<AxisRotation> rotations The fixed-axis rotations in application order.
	 * @return Boolean True when the live document changed.
	 */
	fun rotateTransformGesture(rotations: List<AxisRotation>): Boolean {
		val startElement = transformGestureStartElement ?: return false
		val transformed = startElement.rotatedByAxes(rotations)

		return applyTransformGesture(transformed)
	}

	/**
	 * Scales the gesture's start element snapshot uniformly around its rotation origin.
	 *
	 * @param Double factor The requested uniform scale multiplier.
	 * @return Boolean True when the live document changed.
	 */
	fun scaleTransformGesture(factor: Double): Boolean {
		val startElement = transformGestureStartElement ?: return false

		if (factor == 1.0) {
			return applyTransformGesture(startElement)
		}

		val context = uvContext()
		val transformed = startElement.scaledAroundRotationOrigin(factor).updateUV(context)

		return applyTransformGesture(transformed)
	}

	/**
	 * Scales the gesture's start element snapshot along one parent-space axis around its rotation origin.
	 *
	 * @param TransformAxis axis The parent-space axis to scale along.
	 * @param Double factor The requested scale multiplier.
	 * @return Boolean True when the live document changed.
	 */
	fun scaleTransformGesture(axis: TransformAxis, factor: Double): Boolean {
		val startElement = transformGestureStartElement ?: return false

		if (factor == 1.0) {
			return applyTransformGesture(startElement)
		}

		val context = uvContext()
		val transformed = startElement.scaledAroundRotationOrigin(axis, factor).updateUV(context)

		return applyTransformGesture(transformed)
	}

	/**
	 * Ends the active viewport transform gesture, either committing one step or cancelling exactly.
	 *
	 * @param Boolean commit True to keep the live element and record one undo step; false to restore the original document.
	 */
	fun endTransformGesture(commit: Boolean) {
		if (!transformGestureActive) {
			return
		}

		val gestureStartDocument = multiChangeStartDocument
		transformGestureActive = false
		transformGestureElementId = null
		transformGestureStartElement = null
		transformGestureChange = UnspecifiedChange

		val sameAsStart =
			gestureStartDocument != null &&
				document.copy(needsSaving = gestureStartDocument.needsSaving) == gestureStartDocument

		if (!commit || sameAsStart) {
			abortMultichangeHistoryState()
		} else {
			endMultichangeHistoryState()
		}
	}

	/**
	 * Applies one element snapshot produced from the gesture baseline through the bracketed edit path.
	 *
	 * @param Element nextElement The element state computed from the gesture start snapshot.
	 * @return Boolean True when the live document changed.
	 */
	private fun applyTransformGesture(nextElement: Element): Boolean {
		if (!transformGestureActive) {
			return false
		}

		val elementId = transformGestureElementId ?: return false
		val change = transformGestureChange

		return updateElementWithChange(change, elementId) { nextElement }
	}

	/**
	 * Raises the guard that suppresses history recording for nested edits.
	 */
	fun beginIgnoringModifications() {
		ignoreModificationDepth++
	}

	/**
	 * Lowers the guard that suppresses history recording for nested edits.
	 */
	fun endIgnoringModifications() {
		if (ignoreModificationDepth > 0) {
			ignoreModificationDepth--
		}
	}

	/**
	 * Replaces the document and resets the selection and history, as loading a file does.
	 *
	 * @param EditorDocument newDocument The document to load.
	 * @param SessionViewState? viewState The saved session state to reopen with, or null for a plain load.
	 */
	fun loadDocument(newDocument: EditorDocument, viewState: SessionViewState? = null) {
		val loaded = newDocument.copy(needsSaving = false)
		val fittedState = viewState?.fittedTo(loaded)
		val loadedSelection =
			fittedState?.selection
				?: EditorSelection(
					selectedAnimationId = loaded.animations.firstOrNull()?.name,
				)
		val loadedView = fittedState?.view ?: view.copy(rotatedFacesByElement = emptyMap())
		collaborators.settings.restoreSilently(loadedView)
		mutableState.update { current ->
			current.copy(
				document = loaded,
				selection = loadedSelection,
				view = loadedView,
			)
		}
		historyCore.load(EditorSnapshot(loaded, loadedSelection, loadedView))
		refreshFlags()
	}

	/**
	 * Finds an element by its document id.
	 *
	 * @param ElementId elementId The element id to find.
	 * @return Element? The element, or null when absent.
	 */
	fun findElement(elementId: ElementId): Element? = document.findElement(elementId)

	/**
	 * Finds an attachment point by its code.
	 *
	 * @param AttachmentPointId code The attachment point code to find.
	 * @return AttachmentPoint? The attachment point, or null when absent.
	 */
	fun findAttachmentPoint(code: AttachmentPointId): AttachmentPoint? =
		document.findAttachmentPoint(code)

	/**
	 * Finds an animation by its document name.
	 *
	 * @param AnimationId name The animation name to find.
	 * @return Animation? The animation, or null when absent.
	 */
	fun findAnimation(name: AnimationId): Animation? = document.findAnimation(name)

	/**
	 * Replaces the document with the transform's result and records history when it changed.
	 *
	 * @param Function transform The pure document transition.
	 * @return Boolean True when the document changed.
	 */
	fun updateDocument(transform: (EditorDocument) -> EditorDocument): Boolean =
		mutate(UnspecifiedChange, transform)

	/**
	 * Replaces the document with a labelled mutate-style transition.
	 *
	 * @param Change change The descriptor of this edit.
	 * @param Function transform The pure document transition.
	 * @return Boolean True when the document changed.
	 */
	fun mutate(change: Change, transform: (EditorDocument) -> EditorDocument): Boolean =
		commitDocument(transform(document), change)

	/**
	 * Applies a transform to one element and commits the result.
	 *
	 * @param ElementId elementId The element id to transform.
	 * @param Function transform The pure element transition.
	 * @return Boolean True when the element was found and the document changed.
	 */
	fun updateElement(elementId: ElementId, transform: (Element) -> Element): Boolean =
		updateElementWithChange(ElementChange.Update(elementId), elementId, transform)

	/**
	 * Applies a labelled transform to one element and commits the result.
	 *
	 * @param Change change The descriptor of this edit.
	 * @param ElementId elementId The element id to transform.
	 * @param Function transform The pure element transition.
	 * @return Boolean True when the element was found and the document changed.
	 */
	private fun updateElementWithChange(
		change: Change,
		elementId: ElementId,
		transform: (Element) -> Element,
	): Boolean {
		val currentDocument = document
		val existing = currentDocument.findElement(elementId) ?: return false
		val transformed = transform(existing)

		if (transformed == existing) {
			return false
		}

		val updatedRoots =
			currentDocument.rootElements.replaceElementInTree(elementId) { transformed } ?: return false
		val oldId = elementId
		val newId = transformed.name
		val retargetedRoots =
			if (newId != oldId) {
				updatedRoots.retargetElementReferences(oldId, newId)
			} else {
				updatedRoots
			}
		val retargetedGroups =
			if (newId != oldId) {
				currentDocument.groups.retargetElementRefs(oldId, newId)
			} else {
				currentDocument.groups
			}
		val changed =
			commitDocument(
				currentDocument.copy(rootElements = retargetedRoots, groups = retargetedGroups),
				change,
			)

		if (changed && newId != oldId) {
			cleanupSelectionAfterDocumentChange(renamedIds = mapOf(oldId to newId))
			retargetRotatedFaces(oldId, newId)
		}

		return changed
	}

	/**
	 * Selects an element, or clears the element selection when given null.
	 *
	 * @param ElementId? elementId The element id to select, or null to clear.
	 * @return Boolean True when the selection changed.
	 */
	fun selectElement(elementId: ElementId?): Boolean {
		if (elementId == null) {
			val currentSelection = selection

			if (
				currentSelection.selectedElementId == null &&
				currentSelection.selectedElementIds.isEmpty() &&
				currentSelection.selectedFace == null &&
				currentSelection.selectedAttachmentPointId == null
			) {
				return false
			}

			return publishSelection(
				currentSelection.copy(
					selectedElementId = null,
					selectedElementIds = emptySet(),
					selectedFace = null,
					selectedAttachmentPointId = null,
				),
			)
		}

		val element = document.findElement(elementId) ?: return false
		val currentSelection = selection
		val preservedFace =
			if (currentSelection.selectedElementId == elementId) {
				currentSelection.selectedFace?.takeIf { side -> element.faces.getValue(side).enabled }
			} else {
				null
			}
		val face = preservedFace ?: element.firstEnabledFace()
		val singleSelection = setOf(elementId)

		if (
			currentSelection.selectedElementId == elementId &&
			currentSelection.selectedFace == face &&
			currentSelection.selectedElementIds == singleSelection
		) {
			return false
		}

		return publishSelection(
			currentSelection.copy(
				selectedElementId = elementId,
				selectedElementIds = singleSelection,
				selectedFace = face,
			),
		)
	}

	/**
	 * Replaces the element selection with a validated set and active primary row.
	 *
	 * @param Set<ElementId> elementIds The element ids to select; every id must exist in the document.
	 * @param ElementId? active The active element, which must belong to [elementIds] or be null.
	 * @return Boolean True when the selection changed.
	 */
	fun selectElements(elementIds: Set<ElementId>, active: ElementId? = elementIds.firstOrNull()): Boolean {
		val validIds = elementIds.filterTo(LinkedHashSet()) { elementId -> document.findElement(elementId) != null }

		if (validIds.size != elementIds.size) {
			return false
		}

		if (active != null && active !in validIds) {
			return false
		}

		return publishElementSelection(selection, validIds, active)
	}

	/**
	 * Toggles one element in the current selection with Ctrl/Cmd-click semantics.
	 *
	 * Removing the active element promotes another remaining member, or clears the active row when
	 * the selection becomes empty.
	 *
	 * @param ElementId elementId The element to toggle.
	 * @return Boolean True when the element exists and the selection changed.
	 */
	fun toggleElementSelection(elementId: ElementId): Boolean {
		if (document.findElement(elementId) == null) {
			return false
		}

		val candidate = selectionAfterClick(selection, elementId, emptyList(), SelectionClickModifier.Toggle)

		return publishClickSelection(candidate)
	}

	/**
	 * Extends the selection with a Shift-click contiguous run over the visible rows.
	 *
	 * @param ElementId elementId The clicked element id.
	 * @param List<ElementId> visibleOrder The visible row element ids, top to bottom.
	 * @return Boolean True when the element exists and the selection changed.
	 */
	fun extendElementSelection(elementId: ElementId, visibleOrder: List<ElementId>): Boolean {
		if (document.findElement(elementId) == null) {
			return false
		}

		val candidate = selectionAfterClick(selection, elementId, visibleOrder, SelectionClickModifier.Range)

		return publishClickSelection(candidate)
	}

	/**
	 * Removes one element from the multi-selection without changing selection when it was absent.
	 *
	 * @param ElementId elementId The element to deselect.
	 * @return Boolean True when the selection changed.
	 */
	fun deselectElement(elementId: ElementId): Boolean {
		val candidate = selection.deselectElement(elementId)

		if (candidate == selection) {
			return false
		}

		return publishClickSelection(candidate)
	}

	/**
	 * Applies a pure click-selection result, filling the active row's default face and filtering to the document.
	 *
	 * @param EditorSelection candidate The selection gesture result.
	 * @return Boolean True when the selection changed.
	 */
	private fun publishClickSelection(candidate: EditorSelection): Boolean {
		val validIds =
			candidate.selectedElementIds.filterTo(LinkedHashSet()) { elementId ->
				document.findElement(elementId) != null
			}
		val active = candidate.selectedElementId?.takeIf { elementId -> elementId in validIds }

		return publishElementSelection(candidate, validIds, active)
	}

	/**
	 * Publishes a multi-element selection, validating the active face and clearing active-only selections on change.
	 *
	 * @param EditorSelection current The selection before the update.
	 * @param Set<ElementId> selectedIds The new selected element set.
	 * @param ElementId? active The new active element, or null when none is active.
	 * @return Boolean True when the selection changed.
	 */
	private fun publishElementSelection(
		current: EditorSelection,
		selectedIds: Set<ElementId>,
		active: ElementId?,
	): Boolean {
		val normalizedIds = LinkedHashSet(selectedIds)

		if (active != null) {
			normalizedIds.add(active)
		}

		val activeChanged = current.selectedElementId != active
		val activeElement = active?.let { elementId -> document.findElement(elementId) }
		val preferredFace = if (activeChanged) null else current.selectedFace
		val face =
			if (activeElement == null) {
				null
			} else {
				preferredFace?.takeIf { side -> activeElement.faces.getValue(side).enabled }
					?: activeElement.firstEnabledFace()
			}
		val updatedSelection =
			current.copy(
				selectedElementId = active,
				selectedElementIds = normalizedIds,
				selectedFace = face,
				selectedAttachmentPointId = if (activeChanged) null else current.selectedAttachmentPointId,
			)

		return publishSelection(updatedSelection)
	}

	/**
	 * Selects a face of the currently selected element.
	 *
	 * @param BlockFacing? side The face side to select, or null to clear the face selection.
	 * @return Boolean True when the face selection changed.
	 */
	fun selectFace(side: BlockFacing?): Boolean {
		val currentSelection = selection

		if (side == null) {
			if (currentSelection.selectedFace == null) {
				return false
			}

			return publishSelection(currentSelection.copy(selectedFace = null))
		}

		val selectedElementId = currentSelection.selectedElementId ?: return false

		if (document.findElement(selectedElementId) == null) {
			return false
		}

		if (currentSelection.selectedFace == side) {
			return false
		}

		return publishSelection(currentSelection.copy(selectedFace = side))
	}

	/**
	 * Selects an animation, or clears the animation selection when given null.
	 *
	 * @param AnimationId? animationId The animation name to select, or null to clear.
	 * @return Boolean True when the selection changed.
	 */
	fun selectAnimation(animationId: AnimationId?): Boolean {
		val currentSelection = selection

		if (animationId == null) {
			if (currentSelection.selectedAnimationId == null) {
				return false
			}

			return publishSelection(currentSelection.copy(selectedAnimationId = null))
		}

		if (document.findAnimation(animationId) == null) {
			return false
		}

		if (currentSelection.selectedAnimationId == animationId) {
			return false
		}

		return publishSelection(
			currentSelection.copy(
				selectedAnimationId = animationId,
				currentFrame = 0,
			),
		)
	}

	/**
	 * Selects an attachment point by code, or clears the selection when given null.
	 *
	 * @param AttachmentPointId? code The attachment point code, or null to clear.
	 * @return Boolean True when the selection changed.
	 */
	fun selectAttachmentPoint(code: AttachmentPointId?): Boolean {
		val currentSelection = selection

		if (code == null) {
			if (currentSelection.selectedAttachmentPointId == null) {
				return false
			}

			return publishSelection(currentSelection.copy(selectedAttachmentPointId = null))
		}

		if (document.findAttachmentPoint(code) == null) {
			return false
		}

		if (currentSelection.selectedAttachmentPointId == code) {
			return false
		}

		return publishSelection(currentSelection.copy(selectedAttachmentPointId = code))
	}

	/**
	 * Sets the animation playhead to an exact frame number.
	 *
	 * @param Int frameNumber The new playhead frame.
	 * @return Boolean True when the playhead changed.
	 */
	fun setCurrentFrame(frameNumber: Int): Boolean {
		val currentSelection = selection

		if (currentSelection.currentFrame == frameNumber) {
			return false
		}

		return publishSelection(currentSelection.copy(currentFrame = frameNumber))
	}

	/**
	 * Advances the playhead one frame, wrapping at the animation length.
	 *
	 * @return Boolean True when the playhead changed.
	 */
	fun nextFrame(): Boolean {
		val animation = selectedAnimation() ?: return false
		val length = animation.quantityFrames

		if (length == 0) {
			return false
		}

		return setCurrentFrame((selection.currentFrame + 1) % length)
	}

	/**
	 * Moves the playhead back one frame, wrapping at the animation length.
	 *
	 * @return Boolean True when the playhead changed.
	 */
	fun previousFrame(): Boolean {
		val animation = selectedAnimation() ?: return false
		val length = animation.quantityFrames

		if (length == 0) {
			return false
		}

		val next = ((selection.currentFrame - 1) % length + length) % length

		return setCurrentFrame(next)
	}

	/**
	 * Sets whether the selected animation plays.
	 *
	 * @param Boolean playing The new play state.
	 * @return Boolean True when the state changed.
	 */
	fun setPlayAnimation(playing: Boolean): Boolean {
		val currentSelection = selection

		if (currentSelection.playAnimation == playing) {
			return false
		}

		return publishSelection(currentSelection.copy(playAnimation = playing))
	}

	/**
	 * Stores the rotated face order an element was last drawn with.
	 *
	 * @param ElementId elementId The element id.
	 * @param List<BlockFacing> rotatedFaces The rotated face order, in original side order.
	 * @return Boolean True when the view state changed.
	 */
	fun updateRotatedFaces(elementId: ElementId, rotatedFaces: List<BlockFacing>): Boolean =
		updateRotatedFaces(mapOf(elementId to rotatedFaces))

	/**
	 * Stores rotated face orders for several elements, one entry per element.
	 *
	 * @param Map<ElementId, List<BlockFacing>> rotatedFacesByElement The rotated face orders keyed by element id.
	 * @return Boolean True when the view state changed.
	 */
	fun updateRotatedFaces(rotatedFacesByElement: Map<ElementId, List<BlockFacing>>): Boolean =
		updateViewState { current ->
			current.copy(rotatedFacesByElement = current.rotatedFacesByElement + rotatedFacesByElement)
		}

	/**
	 * Renames a rotated-face cache entry when an element id changes.
	 *
	 * @param ElementId oldId The previous element id.
	 * @param ElementId newId The replacement element id.
	 */
	private fun retargetRotatedFaces(oldId: ElementId, newId: ElementId) {
		val rotatedFaces = view.rotatedFacesByElement[oldId] ?: return

		updateViewState { current ->
			current.copy(
				rotatedFacesByElement =
					current.rotatedFacesByElement - oldId + (newId to rotatedFaces),
			)
		}
	}

	/**
	 * Drops rotated-face cache entries for elements removed from the document.
	 *
	 * @param Set<ElementId> removedIds The removed element ids.
	 */
	private fun pruneRotatedFaces(removedIds: Set<ElementId>) {
		if (removedIds.isEmpty()) {
			return
		}

		val remaining = view.rotatedFacesByElement.filterKeys { elementId -> elementId !in removedIds }

		if (remaining.size == view.rotatedFacesByElement.size) {
			return
		}

		updateViewState { current ->
			current.copy(rotatedFacesByElement = remaining)
		}
	}

	/**
	 * Gathers the session's current selection and view state for saving or reopening.
	 *
	 * @return SessionViewState The current session view state.
	 */
	fun viewState(): SessionViewState = SessionViewState(selection, view)

	/**
	 * Applies a transform to the view state without recording history.
	 *
	 * @param Function transform The pure view-state transition.
	 * @return Boolean True when the view state changed.
	 */
	fun updateViewState(transform: (EditorViewState) -> EditorViewState): Boolean {
		val currentView = view
		val updatedView = transform(currentView)

		if (updatedView == currentView) {
			return false
		}

		collaborators.settings.replace(updatedView)

		return true
	}

	/**
	 * Sets whether the renderer draws textures.
	 *
	 * @param Boolean enabled The new texture-rendering flag.
	 * @return Boolean True when the flag changed.
	 */
	fun setTextureRenderingEnabled(enabled: Boolean): Boolean =
		updateViewState { current -> current.copy(textureRenderingEnabled = enabled) }

	/**
	 * Flips whether the renderer draws textures.
	 *
	 * @return Boolean True when the flag changed.
	 */
	fun toggleTextureRendering(): Boolean =
		setTextureRenderingEnabled(!view.textureRenderingEnabled)

	/**
	 * Sets whether auto-UV rounds the face extent.
	 *
	 * @param Boolean enabled The new rounding flag.
	 * @return Boolean True when the flag changed.
	 */
	fun setRoundUvMode(enabled: Boolean): Boolean =
		updateViewState { current -> current.copy(roundUvMode = enabled) }

	/**
	 * Sets the pixel scale used when a face names no loaded texture.
	 *
	 * @param Double scale The new scale.
	 * @return Boolean True when the scale changed.
	 */
	fun setNoTextureScale(scale: Double): Boolean =
		updateViewState { current -> current.copy(noTextureScale = scale) }

	/**
	 * Builds the UV context from the current document and view state.
	 *
	 * @return UvContext The UV context for the session.
	 */
	fun uvContext(): UvContext = document.uvContext(view.roundUvMode, view.noTextureScale)

	/**
	 * Adds an element as a new root, with a unique name, and optionally selects it.
	 *
	 * @param Element element The element to add.
	 * @param Boolean select Whether the new element becomes selected.
	 * @return ElementId? The added element's unique id, or null when the commit failed.
	 */
	fun addRootElement(element: Element, select: Boolean = true): ElementId? =
		addElement(element, null, select)

	/**
	 * Adds an element under a parent, or as a root when the parent id is null.
	 *
	 * @param Element element The element to add.
	 * @param ElementId? parentId The parent element id, or null for a new root.
	 * @param Boolean select Whether the new element becomes selected.
	 * @return ElementId? The added element's unique id, or null when the parent is missing.
	 */
	fun addElement(element: Element, parentId: ElementId? = null, select: Boolean = true): ElementId? {
		val currentDocument = document
		val usedNames = currentDocument.flattenElements().map { existing -> existing.name }.toMutableSet()
		val uniqueElement = ensureUniqueElementNames(element, usedNames)
		val updatedRoots =
			if (parentId == null) {
				currentDocument.rootElements + uniqueElement
			} else {
				currentDocument.rootElements.addChildToElement(parentId, uniqueElement) ?: return null
			}
		val changed =
			commitDocument(
				currentDocument.copy(rootElements = updatedRoots),
				ElementChange.Add(uniqueElement.name, parentId),
			)

		if (!changed) {
			return null
		}

		if (select) {
			selectElement(uniqueElement.name)
		}

		return uniqueElement.name
	}

	/**
	 * Loads an element into the tree, using the same unique-name insertion as adding one.
	 *
	 * @param Element element The element to load.
	 * @param ElementId? parentId The parent element id, or null for a new root.
	 * @param Boolean select Whether the new element becomes selected.
	 * @return ElementId? The loaded element's unique id, or null when the parent is missing.
	 */
	fun loadElement(element: Element, parentId: ElementId? = null, select: Boolean = true): ElementId? =
		addElement(element, parentId, select)

	/**
	 * Adds an element as a child of the currently selected element, or as a root when none is selected.
	 *
	 * @param Element element The element to add.
	 * @param Boolean select Whether the new element becomes selected.
	 * @return ElementId? The added element's unique id, or null when the parent is missing.
	 */
	fun addElementAsChild(element: Element, select: Boolean = true): ElementId? =
		addElement(element, selection.selectedElementId, select)

	/**
	 * Adds an element as a child of the supplied parent.
	 *
	 * @param Element element The element to add.
	 * @param ElementId? parentId The parent element id, or null for a new root.
	 * @param Boolean select Whether the new element becomes selected.
	 * @return ElementId? The added element's unique id, or null when the parent is missing.
	 */
	fun addElementAsChild(element: Element, parentId: ElementId?, select: Boolean = true): ElementId? =
		addElement(element, parentId, select)

	/**
	 * Removes an element and its subtree, clearing references and animation entries for it.
	 *
	 * @param ElementId elementId The element id to remove.
	 * @return Boolean True when the element was found and removed.
	 */
	fun removeElement(elementId: ElementId): Boolean {
		val currentDocument = document
		val element = currentDocument.findElement(elementId) ?: return false
		val removedIds = element.subtreeIds()
		val updatedRoots = currentDocument.rootElements.removeElementFromTree(elementId) ?: return false
		val cleanedRoots = updatedRoots.clearReferencesToRemovedElements(removedIds)
		val updatedAnimations =
			currentDocument.animations.map { animation ->
				animation.removeKeyFrameElements(removedIds)
			}
		val updatedGroups = currentDocument.groups.removeElementRefs(removedIds)
		val updatedDocument =
			currentDocument.copy(
				rootElements = cleanedRoots,
				animations = updatedAnimations,
				groups = updatedGroups,
			)

		if (!commitDocument(updatedDocument, ElementChange.Remove(elementId))) {
			return false
		}

		cleanupSelectionAfterDocumentChange(removedIds = removedIds)
		pruneRotatedFaces(removedIds)

		return true
	}

	/**
	 * Removes the currently selected element, if any.
	 *
	 * @return Boolean True when an element was removed.
	 */
	fun removeSelectedElement(): Boolean {
		val selectedElementId = selection.selectedElementId ?: return false

		return removeElement(selectedElementId)
	}

	/**
	 * Removes every effectively selected element and its subtree in one history step.
	 *
	 * @return Boolean True when at least one selected element was removed.
	 */
	fun removeSelectedElements(): Boolean {
		val selectedIds = effectiveSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		val removedIds = LinkedHashSet<ElementId>()
		var updatedRoots = currentDocument.rootElements

		for (elementId in selectedIds) {
			val element = updatedRoots.findElementInTree(elementId) ?: continue

			removedIds.addAll(element.subtreeIds())
			updatedRoots = updatedRoots.removeElementFromTree(elementId) ?: updatedRoots
		}

		if (removedIds.isEmpty()) {
			return false
		}

		val cleanedRoots = updatedRoots.clearReferencesToRemovedElements(removedIds)
		val updatedAnimations = currentDocument.animations.map { animation -> animation.removeKeyFrameElements(removedIds) }
		val updatedGroups = currentDocument.groups.removeElementRefs(removedIds)
		val updatedDocument =
			currentDocument.copy(
				rootElements = cleanedRoots,
				animations = updatedAnimations,
				groups = updatedGroups,
			)

		if (!commitDocument(updatedDocument, ElementChange.RemoveMany(selectedIds))) {
			return false
		}

		cleanupSelectionAfterDocumentChange(removedIds = removedIds)
		pruneRotatedFaces(removedIds)

		return true
	}

	/**
	 * Duplicates an element under a fresh unique name beside the original, selecting the copy.
	 *
	 * @param ElementId elementId The element id to duplicate.
	 * @return ElementId? The duplicate's unique id, or null when the source is missing.
	 */
	fun duplicateElement(elementId: ElementId): ElementId? {
		val currentDocument = document
		val source = currentDocument.findElement(elementId) ?: return null
		val usedNames = currentDocument.flattenElements().map { existing -> existing.name }.toMutableSet()
		val duplicate = ensureUniqueElementNames(source, usedNames)
		val parentId = findParentId(currentDocument.rootElements, elementId)
		val updatedRoots =
			if (parentId == null) {
				currentDocument.rootElements + duplicate
			} else {
				currentDocument.rootElements.addChildToElement(parentId, duplicate) ?: return null
			}
		val sourceGroupId = if (parentId == null) currentDocument.elementGroupId(elementId) else null
		val updatedGroups =
			if (sourceGroupId == null) {
				currentDocument.groups
			} else {
				currentDocument.groups.insertDuplicateAfterSource(sourceGroupId, elementId, duplicate.name)
			}

		if (
			!commitDocument(
				currentDocument.copy(rootElements = updatedRoots, groups = updatedGroups),
				ElementChange.Duplicate(elementId, duplicate.name),
			)
		) {
			return null
		}

		selectElement(duplicate.name)

		return duplicate.name
	}

	/**
	 * Duplicates the currently selected element, if any.
	 *
	 * @return ElementId? The duplicate's unique id, or null when nothing is selected.
	 */
	fun duplicateSelectedElement(): ElementId? {
		val selectedElementId = selection.selectedElementId ?: return null

		return duplicateElement(selectedElementId)
	}

	/**
	 * Duplicates every effectively selected element with unique names in one history step.
	 *
	 * Root duplicates join the same group immediately after their source; nested duplicates stay
	 * beside their source under the same parent.  The duplicates become the new multi-selection.
	 *
	 * @return List<ElementId> The created duplicate ids in source selection order, empty when nothing was duplicated.
	 */
	fun duplicateSelectedElements(): List<ElementId> {
		val selectedIds = effectiveSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return emptyList()
		}

		val currentDocument = document
		val usedNames = currentDocument.flattenElements().map { existing -> existing.name }.toMutableSet()
		var updatedRoots = currentDocument.rootElements
		var updatedGroups = currentDocument.groups
		val duplicateIds = ArrayList<ElementId>()

		for (sourceId in selectedIds) {
			val source = currentDocument.findElement(sourceId) ?: continue
			val duplicate = ensureUniqueElementNames(source, usedNames)
			val parentId = findParentId(currentDocument.rootElements, sourceId)

			if (parentId == null) {
				updatedRoots = updatedRoots + duplicate
				val sourceGroupId = currentDocument.elementGroupId(sourceId)

				if (sourceGroupId != null) {
					updatedGroups = updatedGroups.insertDuplicateAfterSource(sourceGroupId, sourceId, duplicate.name)
				}
			} else {
				updatedRoots = updatedRoots.addChildToElement(parentId, duplicate) ?: continue
			}

			duplicateIds.add(duplicate.name)
		}

		if (duplicateIds.isEmpty()) {
			return emptyList()
		}

		val changed =
			commitDocument(
				currentDocument.copy(rootElements = updatedRoots, groups = updatedGroups),
				ElementChange.DuplicateMany(selectedIds, duplicateIds.toSet()),
			)

		if (!changed) {
			return emptyList()
		}

		selectElements(duplicateIds.toSet(), duplicateIds.last())

		return duplicateIds
	}

	/**
	 * Renames an element when the new id is unused, retargeting references to the old id.
	 *
	 * @param ElementId elementId The element to rename.
	 * @param ElementId newName The new unique element id.
	 * @return Boolean True when the element was renamed.
	 */
	fun renameElement(elementId: ElementId, newName: ElementId): Boolean {
		val currentDocument = document
		val existing = currentDocument.findElement(elementId) ?: return false

		if (existing.name == newName || currentDocument.isElementNameUsed(newName, elementId)) {
			return false
		}

		val replacedRoots =
			currentDocument.rootElements.replaceElementInTree(elementId) { element ->
				element.copy(name = newName)
			} ?: return false
		val retargetedRoots = replacedRoots.retargetElementReferences(elementId, newName)
		val retargetedGroups = currentDocument.groups.retargetElementRefs(elementId, newName)
		val changed =
			commitDocument(
				currentDocument.copy(rootElements = retargetedRoots, groups = retargetedGroups),
				ElementChange.Rename(elementId, newName),
			)

		if (changed) {
			cleanupSelectionAfterDocumentChange(renamedIds = mapOf(elementId to newName))
			retargetRotatedFaces(elementId, newName)
		}

		return changed
	}

	/**
	 * Sets whether entity-mode automatic unwrapping is active.
	 *
	 * @param Boolean enabled The new flag.
	 * @return Boolean True when the document changed.
	 */
	fun setEntityTextureMode(enabled: Boolean): Boolean =
		mutate(DocumentChange.SetEntityTextureMode(enabled)) { current ->
			current.copy(entityTextureMode = enabled)
		}

	/**
	 * Sets whether ambient occlusion is enabled.
	 *
	 * @param Boolean enabled The new flag.
	 * @return Boolean True when the document changed.
	 */
	fun setAmbientOcclusion(enabled: Boolean): Boolean =
		mutate(DocumentChange.SetAmbientOcclusion(enabled)) { current ->
			current.copy(ambientOcclusion = enabled)
		}

	/**
	 * Sets whether rotation unlocks all angles.
	 *
	 * @param Boolean enabled The new flag.
	 * @return Boolean True when the document changed.
	 */
	fun setAllAngles(enabled: Boolean): Boolean =
		mutate(DocumentChange.SetAllAngles(enabled)) { current ->
			current.copy(allAngles = enabled)
		}

	/**
	 * Sets the main backdrop shape name.
	 *
	 * @param String? shapeName The backdrop shape name, or null to clear it.
	 * @return Boolean True when the document changed.
	 */
	fun setBackDropShape(shapeName: String?): Boolean =
		mutate(DocumentChange.SetBackDropShape(shapeName)) { current ->
			current.copy(backDropShape = shapeName)
		}

	/**
	 * Sets the mount backdrop shape name.
	 *
	 * @param String? shapeName The mount backdrop shape name, or null to clear it.
	 * @return Boolean True when the document changed.
	 */
	fun setMountBackDropShape(shapeName: String?): Boolean =
		mutate(DocumentChange.SetMountBackDropShape(shapeName)) { current ->
			current.copy(mountBackDropShape = shapeName)
		}

	/**
	 * Sets the default texture dimensions in voxels.
	 *
	 * @param Int width The texture width in voxels.
	 * @param Int height The texture height in voxels.
	 * @return Boolean True when the document changed.
	 */
	fun setTextureDimensions(width: Int, height: Int): Boolean =
		mutate(TextureChange.SetDimensions(width, height)) { current ->
			current.copy(textureWidth = width, textureHeight = height)
		}

	/**
	 * Sets one texture's voxel size.
	 *
	 * @param TextureCode code The texture code.
	 * @param Sized size The texture width and height in voxels.
	 * @return Boolean True when the document changed.
	 */
	fun setTextureSize(code: TextureCode, size: Sized): Boolean =
		mutate(TextureChange.SetSize(code)) { current ->
			current.copy(textureSizes = current.textureSizes + (code to size))
		}

	/**
	 * Adds or replaces a loaded texture entry and clears any missing-texture record for its code.
	 *
	 * @param TextureEntry entry The texture entry to store.
	 * @return Boolean True when the document changed.
	 */
	fun putTexture(entry: TextureEntry): Boolean =
		mutate(TextureChange.Put(entry.code)) { current ->
			current.copy(
				texturesByCode = current.texturesByCode + (entry.code to entry),
				missingTexturesByCode = current.missingTexturesByCode - entry.code,
			)
		}

	/**
	 * Renames a texture code in the map and on every face in the forest.
	 *
	 * @param TextureCode oldCode The existing texture code.
	 * @param TextureCode newCode The replacement code.
	 * @return Boolean True when the texture was found and renamed.
	 */
	fun updateTextureCode(oldCode: TextureCode, newCode: TextureCode): Boolean {
		val currentDocument = document

		if (oldCode == newCode) {
			return false
		}

		val entry = currentDocument.texturesByCode[oldCode] ?: return false
		val updatedTextures = currentDocument.texturesByCode.toMutableMap()
		updatedTextures.remove(oldCode)
		updatedTextures[newCode] = entry.copy(code = newCode)
		val updatedRoots =
			currentDocument.rootElements.map { rootElement ->
				replaceFaceTextureCode(rootElement, oldCode, newCode)
			}
		val updatedDocument =
			currentDocument.copy(
				rootElements = updatedRoots,
				texturesByCode = updatedTextures,
			)

		return commitDocument(updatedDocument, TextureChange.UpdateCode(oldCode, newCode))
	}

	/**
	 * Removes texture entries and size records that no face references.
	 *
	 * @return Boolean True when anything was removed.
	 */
	fun clearUnusedTextures(): Boolean {
		val currentDocument = document
		val usedCodes = currentDocument.collectTextureCodes()
		val updatedTextures =
			currentDocument.texturesByCode.filterKeys { code -> code in usedCodes }
		val updatedSizes =
			currentDocument.textureSizes.filterKeys { code -> code in usedCodes }

		if (updatedTextures == currentDocument.texturesByCode && updatedSizes == currentDocument.textureSizes) {
			return false
		}

		return commitDocument(
			currentDocument.copy(
				texturesByCode = updatedTextures,
				textureSizes = updatedSizes,
			),
			TextureChange.ClearUnused,
		)
	}

	/**
	 * Assigns a project type to every face in the forest.
	 *
	 * @param String projectType The project type, such as normal or backdrop.
	 * @return Boolean True when the document changed.
	 */
	fun setProjectType(projectType: String): Boolean {
		val currentDocument = document
		val updatedRoots =
			currentDocument.rootElements.map { rootElement ->
				applyProjectType(rootElement, projectType)
			}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			ElementChange.SetProjectType(projectType),
		)
	}

	/**
	 * Rounds every element transform to one decimal place.
	 *
	 * @return Boolean True when the document changed.
	 */
	fun reduceDecimals(): Boolean {
		val currentDocument = document
		val updatedRoots =
			currentDocument.rootElements.map { rootElement -> rootElement.reduceDecimals() }

		return commitDocument(currentDocument.copy(rootElements = updatedRoots), ElementChange.ReduceDecimals)
	}

	/**
	 * Adds generated snow layer children to eligible elements across the forest.
	 *
	 * @return Boolean True when at least one snow layer was added.
	 */
	fun generateSnowLayers(): Boolean {
		val currentDocument = document
		val context = uvContext()
		val updatedRoots =
			currentDocument.rootElements.map { rootElement ->
				generateSnowLayerForElement(rootElement, context)
			}
		val changed =
			commitDocument(
				currentDocument.copy(rootElements = updatedRoots),
				ElementChange.GenerateSnowLayers,
			)

		if (TextureCode("snowcover") !in document.texturesByCode) {
			requestBus.requestSnowTexture()
			hooks.requestSnowTexture()
		}

		return changed
	}

	/**
	 * Updates the face UV rectangles of one element with the current UV context.
	 *
	 * @param ElementId elementId The element id.
	 * @return Boolean True when the document changed.
	 */
	fun updateElementUV(elementId: ElementId): Boolean =
		updateElementWithChange(UvChange.UpdateUV(elementId), elementId) { element ->
			element.updateUV(uvContext())
		}

	/**
	 * Applies the default entity-unwrap layout to one element with the current UV context.
	 *
	 * @param ElementId elementId The element id.
	 * @return Boolean True when the document changed.
	 */
	fun applyDefaultUnwrap(elementId: ElementId): Boolean =
		updateElementWithChange(UvChange.DefaultUnwrap(elementId), elementId) { element ->
			element.performDefaultUVUnwrapping(uvContext())
		}

	/**
	 * Replaces one animation using a pure transform.
	 *
	 * @param AnimationId animationId The animation name to update.
	 * @param Function transform The pure animation transition.
	 * @return Boolean True when the animation was found and the document changed.
	 */
	fun updateAnimation(animationId: AnimationId, transform: (Animation) -> Animation): Boolean {
		val currentDocument = document
		val index = currentDocument.animations.indexOfFirst { animation -> animation.name == animationId }

		if (index < 0) {
			return false
		}

		val existing = currentDocument.animations[index]
		val updated = transform(existing)

		if (updated == existing) {
			return false
		}

		val updatedAnimations = currentDocument.animations.toMutableList()
		updatedAnimations[index] = updated

		return commitDocument(
			currentDocument.copy(animations = updatedAnimations),
			AnimationChange.Update(animationId),
		)
	}

	/**
	 * Computes every frame of one animation against the current model tree.
	 *
	 * @param AnimationId animationId The animation name to expand.
	 * @param Map<ElementId, List<Element>> externalStepChildren Additional step children by parent id.
	 * @return AnimationFrames? The computed frames, or null when the animation is absent.
	 */
	fun computeAnimationFrames(
		animationId: AnimationId,
		externalStepChildren: Map<ElementId, List<Element>> = emptyMap(),
	): AnimationFrames? {
		val animation = document.findAnimation(animationId) ?: return null
		val stepChildren = LinkedHashMap<ElementId, List<Element>>(document.stepChildrenByParent())

		for ((parentId, children) in externalStepChildren) {
			stepChildren[parentId] = stepChildren[parentId].orEmpty() + children
		}

		return animation.calculateAllFrames(document.rootElements, stepChildren)
	}

	/**
	 * Selects an existing animation template or adds a shallow copy of it and selects that.
	 *
	 * @param Animation? template The template animation, or null to clear the selection.
	 * @return Boolean True when a new animation was added to the document.
	 */
	fun ensureAnimationSelected(template: Animation?): Boolean {
		if (template == null) {
			publishSelection(selection.copy(selectedAnimationId = null))

			return false
		}

		val existing = document.findAnimation(template.name)

		if (existing != null) {
			selectAnimation(existing.name)

			return false
		}

		val shallow =
			Animation(
				name = template.name,
				code = template.code,
				quantityFrames = template.quantityFrames,
				version = template.version,
			)
		val currentDocument = document
		val changed =
			commitDocument(
				currentDocument.copy(animations = currentDocument.animations + shallow),
				AnimationChange.Add(shallow.name),
			)

		if (changed) {
			selectAnimation(shallow.name)
		}

		return changed
	}

	/**
	 * Sets an element's step-parent id, or clears it when given null.
	 *
	 * @param ElementId elementId The child element id.
	 * @param ElementId? stepParentId The step-parent id, or null to detach.
	 * @return Boolean True when the document changed.
	 */
	fun setStepParent(elementId: ElementId, stepParentId: ElementId?): Boolean {
		if (stepParentId == elementId) {
			return false
		}

		return updateElementWithChange(ElementChange.StepParent(elementId, stepParentId), elementId) { element ->
			element.copy(stepParentId = stepParentId)
		}
	}

	/**
	 * Clears an element's step-parent id.
	 *
	 * @param ElementId elementId The child element id.
	 * @return Boolean True when the document changed.
	 */
	fun clearStepParent(elementId: ElementId): Boolean = setStepParent(elementId, null)

	/**
	 * Resolves an element's step parent locally first, then through the supplied external hook.
	 *
	 * @param ElementId elementId The child element whose step parent is resolved.
	 * @param Function externalStepParentResolver Resolves a step-parent id not present in this document.
	 * @return Element? The resolved parent element, or null when it cannot be found.
	 */
	fun resolveStepParent(elementId: ElementId, externalStepParentResolver: (ElementId) -> Element? = { null }): Element? {
		val child = document.findElement(elementId) ?: return null
		val stepParentId = child.stepParentId ?: return null

		return document.findElement(stepParentId) ?: externalStepParentResolver(stepParentId)
	}

	/**
	 * Resolves every element's step parent against the document and an optional external hook.
	 *
	 * @param Function externalStepParentResolver Resolves a step-parent id not present in this document.
	 * @return Map<ElementId, Element> The resolved parent elements by child id.
	 */
	fun resolvedStepParents(
		externalStepParentResolver: (ElementId) -> Element? = { null },
	): Map<ElementId, Element> {
		val resolved = LinkedHashMap<ElementId, Element>()

		for (element in document.flattenElements()) {
			val stepParentId = element.stepParentId ?: continue
			val parent = document.findElement(stepParentId) ?: externalStepParentResolver(stepParentId)

			if (parent != null) {
				resolved[element.name] = parent
			}
		}

		return resolved
	}

	/**
	 * Lists the document's step children whose named parent exists among the backdrop elements.
	 *
	 * @param List<Element> backdropElements The backdrop project's root elements.
	 * @return List<StepParentBinding> The resolved external bindings.
	 */
	fun stepParentBindings(backdropElements: List<Element>): List<StepParentBinding> {
		val backdropById =
			backdropElements.flattenElements().associateBy { element -> element.name }
		val bindings = ArrayList<StepParentBinding>()

		for (element in document.flattenElements()) {
			val stepParentId = element.stepParentId ?: continue
			val parent = backdropById[stepParentId] ?: continue
			bindings.add(StepParentBinding(element.name, stepParentId, parent))
		}

		return bindings
	}

	/**
	 * Resolves backdrop step parents and loads the document's key frames into matching backdrop animations.
	 *
	 * @param List<Element> backdropElements The backdrop project's root elements.
	 * @param List<Animation> backdropAnimations The backdrop project's animations.
	 * @return BackdropAttachment The resolved bindings and updated backdrop animations.
	 */
	fun attachToBackdropProject(
		backdropElements: List<Element>,
		backdropAnimations: List<Animation> = emptyList(),
	): BackdropAttachment {
		val bindings = stepParentBindings(backdropElements)
		val updatedAnimations = backdropAnimations.toMutableList()

		for (animation in document.animations) {
			val targetIndex =
				updatedAnimations.indexOfFirst { target -> target.name == animation.name }

			if (targetIndex >= 0) {
				val target = updatedAnimations[targetIndex]
				updatedAnimations[targetIndex] = animation.loadKeyFramesIntoProject(target)
			}
		}

		return BackdropAttachment(bindings, updatedAnimations)
	}

	/**
	 * Moves every effectively selected element using the camera's cardinal translation row.
	 *
	 * @param Double cameraAngle The camera yaw in degrees.
	 * @param List<List<Double>> cardinalMatrix The four translation rows in North, East, South, West order.
	 * @param Boolean slow Whether the control modifier scales the translation to one tenth.
	 * @return Boolean True when a selected element was moved.
	 */
	fun moveSelectedElement(
		cameraAngle: Double,
		cardinalMatrix: List<List<Double>>,
		slow: Boolean = false,
	): Boolean {
		val selectedIds = topLevelSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		val alpha = if (cameraAngle < 0.0) 360.0 + cameraAngle else cameraAngle
		val effectiveMatrix =
			if (slow) {
				cardinalMatrix.map { row -> row.map { value -> value * 0.1 } }
			} else {
				cardinalMatrix
			}
		var updatedRoots = currentDocument.rootElements

		for (elementId in selectedIds) {
			val element = currentDocument.findElement(elementId) ?: continue
			val translated = ElementCardinalTranslate(element).cardinalTranslate(alpha, effectiveMatrix)

			updatedRoots = updatedRoots.replaceElementInTree(elementId) { translated } ?: continue
		}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			ElementChange.Move(selectedIds),
		)
	}

	/**
	 * Translates every effectively selected element by an explicit delta in parent space.
	 *
	 * @param Double deltaX The X offset.
	 * @param Double deltaY The Y offset.
	 * @param Double deltaZ The Z offset.
	 * @return Boolean True when a selected element moved.
	 */
	fun moveSelectedElementsBy(deltaX: Double, deltaY: Double, deltaZ: Double): Boolean {
		val selectedIds = topLevelSelectedElementIds()

		if (selectedIds.isEmpty() || (deltaX == 0.0 && deltaY == 0.0 && deltaZ == 0.0)) {
			return false
		}

		val currentDocument = document
		val offset = Vector3(deltaX, deltaY, deltaZ)
		var updatedRoots = currentDocument.rootElements

		for (elementId in selectedIds) {
			if (currentDocument.findElement(elementId) == null) {
				continue
			}

			updatedRoots =
				updatedRoots.replaceElementInTree(elementId) { element ->
					element.translatedBy(offset)
				} ?: continue
		}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			ElementChange.Move(selectedIds),
		)
	}

	/**
	 * Translates every effectively selected element by a vector delta.
	 *
	 * @param Vector3 delta The parent-space translation vector.
	 * @return Boolean True when a selected element moved.
	 */
	fun moveSelectedElementsBy(delta: Vector3): Boolean = moveSelectedElementsBy(delta.x, delta.y, delta.z)

	/**
	 * Rotates every effectively selected element tree by quarter turns around the model centre at eight, eight, eight.
	 *
	 * @param Int xSteps The number of quarter turns around the X axis.
	 * @param Int ySteps The number of quarter turns around the Y axis.
	 * @param Int zSteps The number of quarter turns around the Z axis.
	 * @return Boolean True when a selected element was rotated and the document changed.
	 */
	fun rotateSelectedElement90(xSteps: Int, ySteps: Int, zSteps: Int): Boolean {
		val selectedIds = topLevelSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		var updatedRoots = currentDocument.rootElements
		val rotationMatrices = LinkedHashMap<ElementId, Mat4>()

		for (elementId in selectedIds) {
			val selectedElement = currentDocument.findElement(elementId) ?: continue
			val rotation =
				selectedElement.rotate90DegWithMatrices(xSteps, ySteps, zSteps, aroundCenter = true)

			updatedRoots = updatedRoots.replaceElementInTree(elementId) { rotation.element } ?: continue
			rotationMatrices.putAll(rotation.rotationMatrices)
		}

		val updatedAnimations =
			currentDocument.animations.rotateElementKeyFrames(rotationMatrices)

		return commitDocument(
			currentDocument.copy(
				rootElements = updatedRoots,
				animations = updatedAnimations,
			),
			ElementChange.Rotate90(selectedIds.first(), xSteps, ySteps, zSteps),
		)
	}

	/**
	 * Applies an auto-guessed wind mode to every selected element tree, or to every root when none is selected.
	 *
	 * @param Int mode The wind mode to assign, including the special negative and named modes.
	 * @return Boolean True when the document changed.
	 */
	fun autoGuessWindModes(mode: Int): Boolean {
		val currentDocument = document
		val selectedIds = topLevelSelectedElementIds()
		val updatedRoots =
			if (selectedIds.isNotEmpty()) {
				var roots = currentDocument.rootElements

				for (elementId in selectedIds) {
					roots =
						roots.replaceElementInTree(elementId) { element ->
							element.autoGuessWindMode(mode, Mat4.identity())
						} ?: return false
				}

				roots
			} else {
				currentDocument.rootElements.map { rootElement ->
					rootElement.autoGuessWindMode(mode, Mat4.identity())
				}
			}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			ElementChange.WindMode(mode),
		)
	}

	/**
	 * Resizes every selected element tree and its animation key frame entries by a multiplier.
	 *
	 * The Java Resize dialog passed the complement of its Scale UV checkbox to Resize, which then
	 * passed that value to Element.scaleAll where true scaled the rectangle and false disabled
	 * auto-UV.  The checkbox value therefore reaches the skip branch here unchanged: scaleUv true
	 * disables auto-UV without changing the rectangle, and false scales the rectangle.
	 *
	 * @param Float size The size multiplier.
	 * @param Boolean scaleUv The Java Scale UV checkbox state, whose effect is inverted by the Java dialog.
	 * @return Boolean True when a selected element was resized and the document changed.
	 */
	fun resizeSelectedElement(size: Float, scaleUv: Boolean): Boolean {
		val selectedIds = topLevelSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		var updatedRoots = currentDocument.rootElements
		val scaledSubtreeIds = LinkedHashSet<ElementId>()

		for (elementId in selectedIds) {
			val selectedElement = currentDocument.findElement(elementId) ?: continue

			scaledSubtreeIds.addAll(selectedElement.subtreeIds())
			updatedRoots =
				updatedRoots.replaceElementInTree(elementId) { element ->
					element.scaleTreeAll(size, skipUv = scaleUv)
				} ?: continue
		}

		val updatedAnimations =
			currentDocument.animations.scaleElementKeyFrames(scaledSubtreeIds, size)

		return commitDocument(
			currentDocument.copy(
				rootElements = updatedRoots,
				animations = updatedAnimations,
			),
			ElementChange.Resize(selectedIds.first(), size, scaleUv),
		)
	}

	/**
	 * Randomizes the texture placement of every effectively selected element.
	 *
	 * @param Boolean randomizeChildren Whether children are randomized too.
	 * @param Random random The random source.
	 * @return Boolean True when a selected element was randomized and changed.
	 */
	fun randomizeSelectedElementTexture(
		randomizeChildren: Boolean = true,
		random: Random = Random.Default,
	): Boolean {
		val selectedIds = topLevelSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		val context = uvContext()
		var updatedRoots = currentDocument.rootElements

		for (elementId in selectedIds) {
			val element = currentDocument.findElement(elementId) ?: continue
			val randomized = element.randomizeTexture(context, random, randomizeChildren)

			if (randomized != element) {
				updatedRoots = updatedRoots.replaceElementInTree(elementId) { randomized } ?: updatedRoots
			}
		}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			UvChange.RandomizeTexture(selectedIds.first(), randomizeChildren),
		)
	}

	/**
	 * Sets the render-in-editor visibility flag on one element.
	 *
	 * @param ElementId elementId The element to update.
	 * @param Boolean visible The new render-in-editor flag.
	 * @return Boolean True when the element was found and its flag changed.
	 */
	fun setElementVisible(elementId: ElementId, visible: Boolean): Boolean =
		updateElementWithChange(ElementChange.SetVisible(setOf(elementId), visible), elementId) { element ->
			element.copy(renderInEditor = visible)
		}

	/**
	 * Sets the render-in-editor visibility flag on every effectively selected element in one history step.
	 *
	 * @param Boolean visible The new render-in-editor flag.
	 * @return Boolean True when at least one selected element changed.
	 */
	fun setSelectedElementsVisible(visible: Boolean): Boolean {
		val selectedIds = effectiveSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return false
		}

		val currentDocument = document
		var updatedRoots = currentDocument.rootElements

		for (elementId in selectedIds) {
			val element = currentDocument.findElement(elementId) ?: continue

			if (element.renderInEditor == visible) {
				continue
			}

			updatedRoots = updatedRoots.replaceElementInTree(elementId) { current -> current.copy(renderInEditor = visible) } ?: continue
		}

		return commitDocument(
			currentDocument.copy(rootElements = updatedRoots),
			ElementChange.SetVisible(selectedIds, visible),
		)
	}

	/**
	 * Finds a group layer by id.
	 *
	 * @param GroupId groupId The group id to find.
	 * @return ElementGroup? The group, or null when absent.
	 */
	fun findGroup(groupId: GroupId): ElementGroup? = document.findGroup(groupId)

	/**
	 * Adds an empty group layer at the root or inside a parent group.
	 *
	 * A blank or null name defaults to Group and duplicates receive a numeric suffix.  A missing
	 * parent falls back to adding the group at the root.
	 *
	 * @param String? name The requested group name, or null for the default.
	 * @param GroupId? parentGroupId The parent group, or null for a root group.
	 * @return GroupId The new group's id.
	 */
	fun addGroup(name: String? = null, parentGroupId: GroupId? = null): GroupId {
		val currentDocument = document
		val newId = nextGroupId(currentDocument.groups)
		val groupName = uniqueGroupName(name, currentDocument.groups)
		val newGroup = ElementGroup(id = newId, name = groupName)
		val parent = parentGroupId?.let { groupId -> currentDocument.findGroup(groupId) }
		val updatedGroups =
			if (parent != null) {
				currentDocument.groups.replaceGroup(parent.id) { group ->
					group.copy(children = group.children + GroupChild.GroupRef(newId))
				} + newGroup
			} else {
				currentDocument.groups + newGroup
			}

		commitDocument(currentDocument.copy(groups = updatedGroups), GroupChange.Add(newId))

		return newId
	}

	/**
	 * Renames a group layer, applying a unique suffix when the requested name is already taken.
	 *
	 * @param GroupId groupId The group to rename.
	 * @param String newName The requested new name; blank names are rejected.
	 * @return Boolean True when the group name changed.
	 */
	fun renameGroup(groupId: GroupId, newName: String): Boolean {
		val currentDocument = document
		val group = currentDocument.findGroup(groupId) ?: return false

		if (newName.isBlank()) {
			return false
		}

		val uniqueName = uniqueGroupName(newName, currentDocument.groups, groupId)

		if (uniqueName == group.name) {
			return false
		}

		return commitDocument(
			currentDocument.copy(
				groups = currentDocument.groups.replaceGroup(groupId) { existing -> existing.copy(name = uniqueName) },
			),
			GroupChange.Rename(groupId, uniqueName),
		)
	}

	/**
	 * Deletes a group layer together with its nested groups and every element they contain.
	 *
	 * @param GroupId groupId The group to delete.
	 * @return Boolean True when the group was found and deleted.
	 */
	fun deleteGroup(groupId: GroupId): Boolean {
		val currentDocument = document

		if (currentDocument.findGroup(groupId) == null) {
			return false
		}

		val groupIds = currentDocument.groupSubtreeIds(groupId)
		val referencedElementIds = LinkedHashSet<ElementId>()

		for (id in groupIds) {
			val group = currentDocument.findGroup(id) ?: continue

			for (child in group.children) {
				if (child is GroupChild.ElementRef) {
					referencedElementIds.add(child.elementId)
				}
			}
		}

		var updatedRoots = currentDocument.rootElements
		val removedIds = LinkedHashSet<ElementId>()

		for (elementId in referencedElementIds) {
			val element = updatedRoots.findElementInTree(elementId) ?: continue

			removedIds.addAll(element.subtreeIds())
			updatedRoots = updatedRoots.removeElementFromTree(elementId) ?: updatedRoots
		}

		val cleanedRoots = updatedRoots.clearReferencesToRemovedElements(removedIds)
		val updatedAnimations =
			if (removedIds.isEmpty()) {
				currentDocument.animations
			} else {
				currentDocument.animations.map { animation -> animation.removeKeyFrameElements(removedIds) }
			}
		val updatedGroups =
			currentDocument.groups
				.removeGroupDefinitions(groupIds)
				.removeGroupRefs(groupIds)
				.removeElementRefs(removedIds)
		val updatedDocument =
			currentDocument.copy(
				rootElements = cleanedRoots,
				animations = updatedAnimations,
				groups = updatedGroups,
			)

		if (!commitDocument(updatedDocument, GroupChange.Remove(groupId))) {
			return false
		}

		if (removedIds.isNotEmpty()) {
			cleanupSelectionAfterDocumentChange(removedIds = removedIds)
			pruneRotatedFaces(removedIds)
		}

		return true
	}

	/**
	 * Dissolves a group layer, moving its element and nested-group children to its parent position.
	 *
	 * @param GroupId groupId The group to dissolve.
	 * @return Boolean True when the group was found and dissolved.
	 */
	fun ungroupGroup(groupId: GroupId): Boolean {
		val currentDocument = document
		val target = currentDocument.findGroup(groupId) ?: return false
		val parentId = currentDocument.groupParent(groupId)
		var updatedGroups = currentDocument.groups.removeGroupDefinitions(setOf(groupId))

		if (parentId != null) {
			updatedGroups =
				updatedGroups.replaceGroup(parentId) { parent ->
					val expandedChildren = ArrayList<GroupChild>()

					for (child in parent.children) {
						if (child is GroupChild.GroupRef && child.groupId == groupId) {
							expandedChildren.addAll(target.children)
						} else {
							expandedChildren.add(child)
						}
					}

					parent.copy(children = expandedChildren)
				}
		}

		return commitDocument(
			currentDocument.copy(groups = updatedGroups),
			GroupChange.Ungroup(groupId),
		)
	}

	/**
	 * Sets a group layer's editor visibility flag.
	 *
	 * @param GroupId groupId The group to update.
	 * @param Boolean visible The new visibility flag.
	 * @return Boolean True when the document changed.
	 */
	fun setGroupVisible(groupId: GroupId, visible: Boolean): Boolean {
		val currentDocument = document
		val group = currentDocument.findGroup(groupId) ?: return false

		if (group.visible == visible) {
			return false
		}

		return commitDocument(
			currentDocument.copy(
				groups = currentDocument.groups.replaceGroup(groupId) { existing -> existing.copy(visible = visible) },
			),
			GroupChange.SetVisible(groupId, visible),
		)
	}

	/**
	 * Sets a group layer's collapsed flag.
	 *
	 * @param GroupId groupId The group to update.
	 * @param Boolean collapsed The new collapsed flag.
	 * @return Boolean True when the document changed.
	 */
	fun setGroupCollapsed(groupId: GroupId, collapsed: Boolean): Boolean {
		val currentDocument = document
		val group = currentDocument.findGroup(groupId) ?: return false

		if (group.collapsed == collapsed) {
			return false
		}

		return commitDocument(
			currentDocument.copy(
				groups = currentDocument.groups.replaceGroup(groupId) { existing -> existing.copy(collapsed = collapsed) },
			),
			GroupChange.SetCollapsed(groupId, collapsed),
		)
	}

	/**
	 * Moves or reorders a group layer under a parent group or at the root.
	 *
	 * @param GroupId groupId The group to move.
	 * @param GroupId? parentGroupId The destination parent group, or null for the root.
	 * @param Int? index The target child index, or null for the end.
	 * @return Boolean True when the group moved; cycles and missing parents are rejected.
	 */
	fun moveGroup(groupId: GroupId, parentGroupId: GroupId? = null, index: Int? = null): Boolean {
		val currentDocument = document

		if (currentDocument.findGroup(groupId) == null) {
			return false
		}

		if (parentGroupId != null) {
			if (parentGroupId == groupId || currentDocument.findGroup(parentGroupId) == null) {
				return false
			}

			if (parentGroupId in currentDocument.groupSubtreeIds(groupId)) {
				return false
			}
		}

		var updatedGroups = currentDocument.groups.detachGroupRef(groupId)

		if (parentGroupId != null) {
			updatedGroups =
				updatedGroups.replaceGroup(parentGroupId) { parent ->
					parent.copy(children = parent.children.insertGroupChild(GroupChild.GroupRef(groupId), index))
				}
		} else {
			val orderedRootIds = updatedGroups.rootGroupIds().filter { id -> id != groupId }.toMutableList()
			val targetIndex = (index ?: orderedRootIds.size).coerceIn(0, orderedRootIds.size)

			orderedRootIds.add(targetIndex, groupId)
			val rootSet = orderedRootIds.toSet()
			val orderedRoots = orderedRootIds.mapNotNull { id -> updatedGroups.firstOrNull { group -> group.id == id } }
			val nonRoots = updatedGroups.filter { group -> group.id !in rootSet }

			updatedGroups = orderedRoots + nonRoots
		}

		return commitDocument(
			currentDocument.copy(groups = updatedGroups),
			GroupChange.MoveGroup(groupId, parentGroupId, index),
		)
	}

	/**
	 * Moves an element into a group, out to the ungrouped root, or to a new root order index.
	 *
	 * A nested element is detached from its parent element and promoted to a root element without
	 * changing its coordinates.  Moving a root element into or between groups only records group
	 * membership; moving to the root removes its group membership.
	 *
	 * @param ElementId elementId The element to move.
	 * @param GroupId? groupId The destination group, or null for the ungrouped root.
	 * @param Int? index The target child index inside the group, or root element index when ungrouped.
	 * @return Boolean True when the document changed.
	 */
	fun moveElementIntoGroup(elementId: ElementId, groupId: GroupId? = null, index: Int? = null): Boolean {
		val currentDocument = document
		val existing = currentDocument.findElement(elementId) ?: return false

		if (groupId != null && currentDocument.findGroup(groupId) == null) {
			return false
		}

		var updatedRoots = currentDocument.rootElements
		val isRoot = updatedRoots.any { element -> element.name == elementId }

		if (!isRoot) {
			updatedRoots = updatedRoots.removeElementFromTree(elementId) ?: return false
			updatedRoots = updatedRoots + existing
		}

		var updatedGroups = currentDocument.groups.removeElementRefs(setOf(elementId))

		if (groupId != null) {
			updatedGroups =
				updatedGroups.replaceGroup(groupId) { group ->
					group.copy(children = group.children.insertGroupChild(GroupChild.ElementRef(elementId), index))
				}
		} else if (index != null) {
			updatedRoots = updatedRoots.moveRootElement(existing, index)
		}

		val updatedDocument = currentDocument.copy(rootElements = updatedRoots, groups = updatedGroups)

		return commitDocument(
			updatedDocument,
			GroupChange.MoveElement(elementId, groupId, index),
		)
	}

	/**
	 * Creates a new top-level group containing the effectively selected elements in document order.
	 *
	 * Nested selected elements are detached from their parent elements and promoted to root elements
	 * without changing coordinates so they can join the group.
	 *
	 * @param String? name The requested group name, or null for the default.
	 * @return GroupId? The created group id, or null when nothing is selected.
	 */
	fun groupSelectedElements(name: String? = null): GroupId? {
		val selectedIds = effectiveSelectedElementIds()

		if (selectedIds.isEmpty()) {
			return null
		}

		val currentDocument = document
		val orderedIds =
			currentDocument.flattenElements().map { element -> element.name }.filter { elementId -> elementId in selectedIds }

		if (orderedIds.isEmpty()) {
			return null
		}

		val newId = nextGroupId(currentDocument.groups)
		val groupName = uniqueGroupName(name, currentDocument.groups)
		val newGroup =
			ElementGroup(
				id = newId,
				name = groupName,
				children = orderedIds.map { elementId -> GroupChild.ElementRef(elementId) },
			)
		var updatedRoots = currentDocument.rootElements
		val rootIds = currentDocument.rootElements.map { element -> element.name }.toSet()

		for (elementId in orderedIds) {
			if (elementId in rootIds) {
				continue
			}

			val nestedElement = currentDocument.findElement(elementId) ?: continue

			updatedRoots = updatedRoots.removeElementFromTree(elementId) ?: updatedRoots
			updatedRoots = updatedRoots + nestedElement
		}

		val updatedGroups =
			currentDocument.groups.removeElementRefs(selectedIds) + newGroup

		val changed =
			commitDocument(
				currentDocument.copy(rootElements = updatedRoots, groups = updatedGroups),
				GroupChange.GroupElements(newId),
			)

		if (!changed) {
			return null
		}

		return newId
	}

	/**
	 * Counts the triangles the current forest contributes.
	 *
	 * @return Int The triangle count.
	 */
	fun countTriangles(): Int = document.countTriangles()

	/**
	 * Clears the model, animations, and textures, restoring ambient occlusion on.
	 *
	 * @return Boolean True when the document changed.
	 */
	fun clear(): Boolean {
		val cleared =
			document.copy(
				rootElements = emptyList(),
				animations = emptyList(),
				texturesByCode = emptyMap(),
				ambientOcclusion = true,
				groups = emptyList(),
			)
		val changed = commitDocument(cleared, DocumentChange.Clear)

		if (selection != EditorSelection()) {
			publishSelection(EditorSelection())
		}

		val clearedView = view.copy(rotatedFacesByElement = emptyMap())

		if (clearedView != view) {
			collaborators.settings.replace(clearedView)
		}

		return changed
	}

	/**
	 * Requests a save on the request bus and invokes the session's save hook.
	 */
	fun requestSave() {
		requestBus.requestSave()
		hooks.save(this)
	}

	/**
	 * Requests a texture reload on the request bus and invokes the session's texture-reload hook.
	 */
	fun requestReloadTextures() {
		requestBus.requestReloadTextures()
		hooks.reloadTextures(this)
	}

	/**
	 * Marks the document saved at the supplied path and updates the history's dirty flags.
	 *
	 * @param String? filePath The saved path, or null to keep the current path.
	 * @return Boolean True when the document's saved state changed.
	 */
	fun markSaved(filePath: String? = null): Boolean {
		val targetPath = filePath ?: document.filePath
		val currentDocument = document
		val updated =
			if (currentDocument.filePath == targetPath && !currentDocument.needsSaving) {
				currentDocument
			} else {
				currentDocument.copy(
					filePath = targetPath,
					needsSaving = false,
				)
			}
		val changed = updated != currentDocument

		if (changed) {
			mutableState.update { current -> current.copy(document = updated) }
		}

		historyCore.markSaved(EditorSnapshot(updated, selection, view))
		refreshFlags()

		return changed
	}

	/**
	 * Returns the effectively selected element ids that still exist in the document.
	 *
	 * @return Set<ElementId> The valid selected element ids.
	 */
	private fun effectiveSelectedElementIds(): Set<ElementId> =
		selection.effectiveElementIds().filterTo(LinkedHashSet()) { elementId ->
			document.findElement(elementId) != null
		}

	/**
	 * Returns selected element ids after dropping descendants of another selected element.
	 *
	 * Tree transforms apply to a selected element's whole subtree, so transforming both an ancestor
	 * and its selected child would apply the transform twice to the child.
	 *
	 * @return Set<ElementId> The topmost selected element ids.
	 */
	private fun topLevelSelectedElementIds(): Set<ElementId> {
		val selectedIds = effectiveSelectedElementIds()
		val nestedIds = LinkedHashSet<ElementId>()

		for (elementId in selectedIds) {
			val element = document.findElement(elementId) ?: continue

			for (subtreeId in element.subtreeIds()) {
				if (subtreeId != elementId && subtreeId in selectedIds) {
					nestedIds.add(subtreeId)
				}
			}
		}

		return selectedIds.filterTo(LinkedHashSet()) { elementId -> elementId !in nestedIds }
	}

	/**
	 * Fits the selection to the current document after removals or renames and republishes when changed.
	 *
	 * @param Set<ElementId> removedIds The removed element ids.
	 * @param Map<ElementId, ElementId> renamedIds The old-to-new element id mapping.
	 */
	private fun cleanupSelectionAfterDocumentChange(
		removedIds: Set<ElementId> = emptySet(),
		renamedIds: Map<ElementId, ElementId> = emptyMap(),
	) {
		if (removedIds.isEmpty() && renamedIds.isEmpty()) {
			return
		}

		val currentSelection = selection
		val oldSelectedIds = currentSelection.effectiveElementIds()
		val newSelectedIds = LinkedHashSet<ElementId>()

		for (elementId in oldSelectedIds) {
			if (elementId in removedIds) {
				continue
			}

			val mappedId = renamedIds[elementId] ?: elementId

			if (document.findElement(mappedId) != null) {
				newSelectedIds.add(mappedId)
			}
		}

		val oldActive = currentSelection.selectedElementId
		val mappedActive =
			oldActive?.let { elementId ->
				if (elementId in removedIds) {
					null
				} else {
					renamedIds[elementId] ?: elementId
				}
			}
		val newActive =
			when {
				mappedActive == null -> if (oldActive == null) null else newSelectedIds.lastOrNull()
				mappedActive in newSelectedIds -> mappedActive
				else -> newSelectedIds.lastOrNull()
			}
		val activeChanged = newActive != oldActive
		val activeElement = newActive?.let { elementId -> document.findElement(elementId) }
		val preferredFace = if (activeChanged) null else currentSelection.selectedFace
		val face =
			if (activeElement == null) {
				null
			} else {
				preferredFace?.takeIf { side -> activeElement.faces.getValue(side).enabled }
					?: activeElement.firstEnabledFace()
			}
		val attachmentPointId =
			currentSelection.selectedAttachmentPointId?.takeIf { code -> document.findAttachmentPoint(code) != null }
		val updatedSelection =
			currentSelection.copy(
				selectedElementId = newActive,
				selectedElementIds = newSelectedIds,
				selectedFace = face,
				selectedAttachmentPointId = attachmentPointId,
			)

		if (updatedSelection != currentSelection) {
			publishSelection(updatedSelection)
		}
	}

	/**
	 * Finds the selected animation in the current document.
	 *
	 * @return Animation? The selected animation, or null when none is selected.
	 */
	private fun selectedAnimation(): Animation? =
		selection.selectedAnimationId?.let { animationId -> document.findAnimation(animationId) }

	/**
	 * Commits a document transition, marking it dirty and recording history unless guarded.
	 *
	 * @param EditorDocument newDocument The candidate document.
	 * @param Change change The descriptor of this edit.
	 * @return Boolean True when the document changed.
	 */
	internal fun commitDocument(
		newDocument: EditorDocument,
		change: Change = UnspecifiedChange,
	): Boolean {
		val currentDocument = document

		if (newDocument == currentDocument) {
			return false
		}

		if (ignoreModificationDepth > 0) {
			mutableState.update { current -> current.copy(document = newDocument) }
			historyCore.applyIgnoredSnapshot(EditorSnapshot(newDocument, selection, view))
			refreshFlags()

			return true
		}

		val marked = newDocument.copy(needsSaving = true)

		if (multiChangeActive) {
			mutableState.update { current -> current.copy(document = marked) }
			multiChangeTouched = true
			multiChangeChange = change
			refreshFlags()

			return true
		}

		if (change.undoability is Undoability.Transient) {
			mutableState.update { current -> current.copy(document = marked) }
			refreshFlags()
			mutableChanges.tryEmit(change)

			return true
		}

		historyCore.push(EditorSnapshot(marked, selection, view), change)
		mutableState.update { current -> current.copy(document = marked) }
		refreshFlags()
		mutableChanges.tryEmit(change)

		return true
	}

	/**
	 * Restores a snapshot, including its document, selection, and view state.
	 *
	 * @param EditorSnapshot snapshot The history snapshot to restore.
	 */
	private fun applyRestoredSnapshot(snapshot: EditorSnapshot) {
		val resolved = historyCore.snapshotForRestore(snapshot)
		collaborators.settings.restoreSilently(resolved.view)
		mutableState.update { current ->
			current.copy(
				document = resolved.document,
				selection = resolved.selection,
				view = resolved.view,
			)
		}
	}

	/**
	 * Publishes a selection change and records it in the live history snapshot without adding a step.
	 *
	 * @param EditorSelection updatedSelection The new selection.
	 * @return Boolean True when the selection changed.
	 */
	private fun publishSelection(updatedSelection: EditorSelection): Boolean {
		if (updatedSelection == selection) {
			return false
		}

		mutableState.update { current -> current.copy(selection = updatedSelection) }
		recordLiveSnapshot()

		return true
	}

	/**
	 * Publishes a view change coming from the tool-settings collaborator and records it in the live snapshot.
	 *
	 * @param EditorViewState updatedView The new view state.
	 */
	private fun applyToolSettingsView(updatedView: EditorViewState) {
		if (updatedView == view) {
			return
		}

		mutableState.update { current -> current.copy(view = updatedView) }
		recordLiveSnapshot()
	}

	/**
	 * Records the live selection and view into the history cursor's step when no block or guard is active.
	 */
	private fun recordLiveSnapshot() {
		if (ignoreModificationDepth > 0 || multiChangeActive) {
			return
		}

		historyCore.updateLiveSnapshot(selection, view)
	}

	/**
	 * Republishes the flags derived from the document and history stack.
	 */
	private fun refreshFlags() {
		historyCore.refreshFlags(document)
	}
}

/**
 * Finds the parent id of an element in the forest.
 *
 * @param List<Element> elements The forest to search.
 * @param ElementId childId The child element id.
 * @return ElementId? The parent id, or null when the child is a root or absent.
 */
private fun findParentId(elements: List<Element>, childId: ElementId): ElementId? {
	for (element in elements) {
		if (element.children.any { child -> child.name == childId }) {
			return element.name
		}

		val nested = findParentId(element.children, childId)

		if (nested != null) {
			return nested
		}
	}

	return null
}

/**
 * Rewrites one texture code on every face of an element and its descendants.
 *
 * @param Element element The subtree root.
 * @param TextureCode oldCode The code to replace.
 * @param TextureCode newCode The replacement code.
 * @return Element The updated element.
 */
private fun replaceFaceTextureCode(element: Element, oldCode: TextureCode, newCode: TextureCode): Element {
	val updatedFaces =
		element.faces.entries.associate { entry ->
			val face = entry.value

			if (face.textureCode == oldCode) {
				entry.key to face.copy(textureCode = newCode)
			} else {
				entry.key to face
			}
		}

	return element.copy(
		faces = updatedFaces,
		children =
			element.children.map { child ->
				replaceFaceTextureCode(child, oldCode, newCode)
			},
	)
}

/**
 * Assigns a project type to every face of an element and its descendants.
 *
 * @param Element element The subtree root.
 * @param String projectType The project type to assign.
 * @return Element The updated element.
 */
private fun applyProjectType(element: Element, projectType: String): Element {
	val updatedFaces =
		element.faces.entries.associate { entry ->
			entry.key to entry.value.copy(projectType = projectType)
		}

	return element.copy(
		faces = updatedFaces,
		children =
			element.children.map { child ->
				applyProjectType(child, projectType)
			},
	)
}

/**
 * Adds a generated snow layer child to an eligible element, recursing through its children first.
 *
 * @param Element element The element to inspect.
 * @param UvContext context The UV context used to unwrap the created snow layer.
 * @return Element The updated element.
 */
private fun generateSnowLayerForElement(element: Element, context: UvContext): Element {
	if (element.children.any { child -> child.name.value.contains("-snow") }) {
		return element
	}

	val updatedChildren =
		element.children.map { child ->
			generateSnowLayerForElement(child, context)
		}

	if (abs(element.rotationX) >= 15.0 || abs(element.rotationZ) >= 15.0) {
		return element.copy(children = updatedChildren)
	}

	if (!element.faces.getValue(BlockFacing.UP).enabled) {
		return element.copy(children = updatedChildren)
	}

	if (element.name.value.contains("-snow")) {
		return element.copy(children = updatedChildren)
	}

	val snowFromY = element.height + 0.01
	val baseSnow =
		element.copy(
			name = ElementId(element.name.value + "-snow"),
			children = emptyList(),
			from = Vector3(0.0, snowFromY, 0.0),
			to = Vector3(element.width, snowFromY + 2.0, element.depth),
			rotationX = 0.0,
			rotationY = 0.0,
			rotationZ = 0.0,
			autoUnwrap = true,
		)
	val unwrappedSnow = baseSnow.updateUV(context)
	val snowFaces =
		unwrappedSnow.faces.entries.associate { entry ->
			entry.key to entry.value.copy(textureCode = TextureCode("snowcover"))
		}
	val snowElement = unwrappedSnow.copy(faces = snowFaces)

	return element.copy(children = updatedChildren + snowElement)
}