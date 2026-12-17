package at.vintagestory.modelcreator.edit

/**
 * The default cap on retained undo steps.  VSMC keeps the Java port's existing cap of 100 rather than
 * umamo's 200, because the session constructor default and existing UI expectations already used 100.
 */
const val DEFAULT_HISTORY_LIMIT: Int = 100

/**
 * One undoable state: the immutable document plus the selection and view state that ride with it.
 *
 * @property EditorDocument document The document at this step.
 * @property EditorSelection selection The editing selection at this step.
 * @property EditorViewState view The view state at this step.
 */
data class EditorSnapshot(
	val document: EditorDocument,
	val selection: EditorSelection,
	val view: EditorViewState,
)

/**
 * One history entry: a [snapshot] and the [change] that produced it.
 *
 * @property EditorSnapshot snapshot The state after [change] was applied.
 * @property Change? change The change that produced [snapshot], or null for the seed entry.
 */
data class HistoryEntry(
	val snapshot: EditorSnapshot,
	val change: Change?,
)

/**
 * A flattened, immutable projection of the undo stack for the history panel.
 *
 * @property List<HistoryStep> steps The stack oldest-first.
 * @property Int cursor The index of the live step within [steps].
 */
data class HistoryView(
	val steps: List<HistoryStep>,
	val cursor: Int,
)

/**
 * One row of a [HistoryView].
 *
 * @property String? labelKey The label key of the change that produced this step, or null for the seed.
 * @property Boolean saved Whether this exact step is the last-saved baseline.
 */
data class HistoryStep(
	val labelKey: String?,
	val saved: Boolean,
)

/**
 * A linear undo/redo stack of immutable snapshots.  The entry at [cursor] is the live state; [push]
 * records a new step and discards any redo branch, while [undo], [redo], and [jumpTo] move the cursor
 * and return the state to restore.
 *
 * @param EditorSnapshot initial The seed entry the document opened on.
 * @param Int initialLimit The starting cap; [limit] carries it and may be reassigned later.
 * @property Int limit The maximum retained entries, clamped to at least one.
 */
class History(
	initial: EditorSnapshot,
	initialLimit: Int = DEFAULT_HISTORY_LIMIT,
) {
	private val entries: MutableList<HistoryEntry> = mutableListOf(HistoryEntry(initial, null))
	private var cursor: Int = 0

	/**
	 * The maximum retained entries, settable at runtime because the cap is a user preference.  Assigning a
	 * lower value trims the stack immediately.
	 */
	var limit: Int = initialLimit.coerceAtLeast(1)
		set(value) {
			field = value.coerceAtLeast(1)
			trimToLimit()
		}

	/** The live state, which is the snapshot at the current cursor. */
	val current: EditorSnapshot
		get() = entries[cursor].snapshot

	/** The change that produced the live state, or null at the seed entry. */
	val currentChange: Change?
		get() = entries[cursor].change

	/** The cursor index into the stack. */
	val cursorIndex: Int
		get() = cursor

	/** A read-only copy of the stack, oldest-first. */
	val steps: List<HistoryEntry>
		get() = entries.toList()

	/** True when there is an older step to undo to. */
	val canUndo: Boolean
		get() = cursor > 0

	/** True when there is a newer step to redo to. */
	val canRedo: Boolean
		get() = cursor < entries.lastIndex

	/**
	 * Records [snapshot] as a new step produced by [change], discarding any redo branch and trimming to
	 * [limit].
	 *
	 * @param EditorSnapshot snapshot The new live state.
	 * @param Change? change The change that produced it.
	 */
	fun push(snapshot: EditorSnapshot, change: Change?) {
		while (entries.lastIndex > cursor) {
			entries.removeAt(entries.lastIndex)
		}

		entries.add(HistoryEntry(snapshot, change))
		cursor = entries.lastIndex

		trimToLimit()
	}

	/**
	 * Replaces the live entry with [snapshot] and [change] without moving the cursor.
	 *
	 * @param EditorSnapshot snapshot The recomputed live state.
	 * @param Change? change The change that produced it.
	 * @return Boolean True when replaced, false when a redo branch made the stack refuse.
	 */
	fun amendTop(snapshot: EditorSnapshot, change: Change?): Boolean {
		if (canRedo) {
			return false
		}

		entries[cursor] = HistoryEntry(snapshot, change)

		return true
	}

	/**
	 * Drops the oldest entries until the stack fits [limit], never trimming past the live step.
	 */
	fun trimToLimit() {
		while (entries.size > limit && cursor > 0) {
			entries.removeAt(0)
			cursor--
		}
	}

	/**
	 * Moves back one step and returns the state to restore, or null when already at the oldest entry.
	 *
	 * @return EditorSnapshot? The prior state, or null when nothing can be undone.
	 */
	fun undo(): EditorSnapshot? {
		if (!canUndo) {
			return null
		}

		cursor--

		return current
	}

	/**
	 * Moves forward one step and returns the state to restore, or null when already at the newest entry.
	 *
	 * @return EditorSnapshot? The next state, or null when nothing can be redone.
	 */
	fun redo(): EditorSnapshot? {
		if (!canRedo) {
			return null
		}

		cursor++

		return current
	}

	/**
	 * Moves the cursor directly to [index], clamped to the valid range, and returns the state to restore.
	 *
	 * @param Int index The target step index within the stack.
	 * @return EditorSnapshot? The state at [index], or null when [index] is already the live step.
	 */
	fun jumpTo(index: Int): EditorSnapshot? {
		val target = index.coerceIn(0, entries.lastIndex)

		if (target == cursor) {
			return null
		}

		cursor = target

		return current
	}

	/**
	 * Replaces the entire stack with one seed entry.
	 *
	 * @param EditorSnapshot initial The new seed state.
	 * @param Change? change The change attached to the seed, normally null.
	 */
	fun reset(initial: EditorSnapshot, change: Change? = null) {
		entries.clear()
		entries.add(HistoryEntry(initial, change))
		cursor = 0
	}

	/**
	 * Replaces the snapshot at the live cursor without changing the change metadata or cursor.
	 *
	 * @param EditorSnapshot snapshot The replacement live state.
	 */
	internal fun replaceSnapshotAtCursor(snapshot: EditorSnapshot) {
		entries[cursor] = entries[cursor].copy(snapshot = snapshot)
	}
}