package at.vintagestory.modelcreator.edit

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The session's undo machinery: the snapshot [History] stack, the saved baseline, and the flags and
 * history view derived from them.  Dirty is measured by document reference identity, so selection-only
 * and view-only changes never trip it.
 *
 * @param EditorSnapshot initialSnapshot The seed snapshot the session opens on.
 * @param Int initialHistoryLimit The starting retained-step cap.
 */
internal class HistoryCore(
	initialSnapshot: EditorSnapshot,
	initialHistoryLimit: Int,
) {
	private val history = History(initialSnapshot, initialHistoryLimit)

	/** The retained-step cap, which trims immediately when lowered. */
	var limit: Int
		get() = history.limit
		set(value) {
			history.limit = value
		}

	/** The live history step, distinct from preview state not yet recorded. */
	val current: EditorSnapshot
		get() = history.current

	/** The change that produced the live step, or null at the seed entry. */
	val currentChange: Change?
		get() = history.currentChange

	private var savedSnapshot: EditorSnapshot = history.current
	private var savedDocument: EditorDocument = initialSnapshot.document

	private val mutableDirty = MutableStateFlow(false)

	/** True when the live document differs from the last-saved document by reference. */
	val dirty: StateFlow<Boolean> = mutableDirty.asStateFlow()

	private val mutableCanUndo = MutableStateFlow(false)

	/** True when there is a step to undo. */
	val canUndo: StateFlow<Boolean> = mutableCanUndo.asStateFlow()

	private val mutableCanRedo = MutableStateFlow(false)

	/** True when there is a step to redo. */
	val canRedo: StateFlow<Boolean> = mutableCanRedo.asStateFlow()

	private val mutableHistoryView = MutableStateFlow(buildHistoryView())

	/** The undo stack projected for the history panel. */
	val historyView: StateFlow<HistoryView> = mutableHistoryView.asStateFlow()

	/**
	 * Records one undo step, coalescing consecutive changes that share a coalescing key.
	 *
	 * @param EditorSnapshot snapshot The complete post-edit state.
	 * @param Change change The descriptor for the bus and the history-panel label.
	 */
	fun push(snapshot: EditorSnapshot, change: Change) {
		val coalescingKey = (change.undoability as? Undoability.Coalescing)?.key
		val previousKey = (history.currentChange?.undoability as? Undoability.Coalescing)?.key

		if (coalescingKey != null && coalescingKey == previousKey && !history.canRedo) {
			history.amendTop(snapshot, change)

			return
		}

		history.push(snapshot, change)
	}

	/**
	 * Replaces the live step in place.
	 *
	 * @param EditorSnapshot snapshot The recomputed live state.
	 * @param Change? change The change that produced it.
	 * @return Boolean True when replaced, false when a redo branch made the stack refuse.
	 */
	fun amendTop(snapshot: EditorSnapshot, change: Change?): Boolean = history.amendTop(snapshot, change)

	/**
	 * Updates only the live step's selection and view state, refusing when a redo branch exists.
	 *
	 * @param EditorSelection selection The live selection.
	 * @param EditorViewState view The live view state.
	 * @return Boolean True when the live step was amended.
	 */
	fun updateLiveSnapshot(selection: EditorSelection, view: EditorViewState): Boolean {
		val live = history.current

		if (live.selection == selection && live.view == view) {
			return false
		}

		val amended = live.copy(selection = selection, view = view)

		if (!history.amendTop(amended, history.currentChange)) {
			return false
		}

		if (savedSnapshot === live) {
			savedSnapshot = amended
		}

		return true
	}

	/**
	 * Replaces the live snapshot for an ignored modification without creating a history step.  When the
	 * live document was the saved baseline, the new document becomes the baseline too so the dirty flag
	 * stays clear.
	 *
	 * @param EditorSnapshot snapshot The new live snapshot.
	 */
	fun applyIgnoredSnapshot(snapshot: EditorSnapshot) {
		val previous = history.current
		history.replaceSnapshotAtCursor(snapshot)

		if (savedSnapshot === previous) {
			savedSnapshot = snapshot
		}

		if (savedDocument === previous.document) {
			savedDocument = snapshot.document
		}
	}

	/**
	 * Moves the saved baseline to [snapshot] and replaces the live entry with it.
	 *
	 * @param EditorSnapshot snapshot The saved live state.
	 */
	fun markSaved(snapshot: EditorSnapshot) {
		history.replaceSnapshotAtCursor(snapshot)
		savedDocument = snapshot.document
		savedSnapshot = snapshot
	}

	/**
	 * Resets the stack to a newly loaded seed snapshot and makes it the saved baseline.
	 *
	 * @param EditorSnapshot snapshot The loaded seed state.
	 */
	fun load(snapshot: EditorSnapshot) {
		savedDocument = snapshot.document
		savedSnapshot = snapshot
		history.reset(snapshot)
	}

	/**
	 * Clears the stack to the current snapshot while keeping the saved baseline identity.
	 *
	 * @param EditorSnapshot snapshot The current live state.
	 */
	fun clear(snapshot: EditorSnapshot) {
		history.reset(snapshot)

		if (savedDocument === snapshot.document) {
			savedSnapshot = snapshot
		}
	}

	/**
	 * Steps the cursor back one level.
	 *
	 * @return EditorSnapshot? The snapshot to restore, or null with nothing to undo.
	 */
	fun undo(): EditorSnapshot? = history.undo()

	/**
	 * Steps the cursor forward one level.
	 *
	 * @return EditorSnapshot? The snapshot to restore, or null with nothing to redo.
	 */
	fun redo(): EditorSnapshot? = history.redo()

	/**
	 * Jumps the cursor directly to [index].
	 *
	 * @param Int index The target step index.
	 * @return EditorSnapshot? The snapshot to restore, or null when [index] is already live.
	 */
	fun jumpTo(index: Int): EditorSnapshot? = history.jumpTo(index)

	/**
	 * Resolves the document snapshot to publish on restore, syncing its stored saving flag to whether it
	 * is the saved baseline.
	 *
	 * @param EditorSnapshot snapshot The history snapshot being restored.
	 * @return EditorSnapshot The snapshot with an accurate document saving flag.
	 */
	fun snapshotForRestore(snapshot: EditorSnapshot): EditorSnapshot {
		val isDirty = snapshot.document !== savedDocument

		if (snapshot.document === savedDocument || snapshot.document.needsSaving == isDirty) {
			return snapshot
		}

		return snapshot.copy(document = snapshot.document.copy(needsSaving = isDirty))
	}

	/**
	 * Republishes the derived flags after every mutation, restore, and saved-baseline move.
	 *
	 * @param EditorDocument currentDocument The live document dirty is measured against.
	 */
	fun refreshFlags(currentDocument: EditorDocument) {
		mutableDirty.value = currentDocument !== savedDocument
		mutableCanUndo.value = history.canUndo
		mutableCanRedo.value = history.canRedo
		mutableHistoryView.value = buildHistoryView()
	}

	/**
	 * Builds the current history view from the stack.
	 *
	 * @return HistoryView The projected stack for the panel.
	 */
	private fun buildHistoryView(): HistoryView =
		HistoryView(
			steps =
				history.steps.map { entry ->
					HistoryStep(labelKey = entry.change?.labelKey, saved = entry.snapshot === savedSnapshot)
				},
			cursor = history.cursorIndex,
		)
}