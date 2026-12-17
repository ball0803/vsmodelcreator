package at.vintagestory.modelcreator.ui.workspace

/**
 * Paces layout persistence around splitter drags: while a drag is held nothing is written, and the
 * drag's release commits the latest layout immediately, giving one write per drag.  Structural edits
 * still arrive through the debounced path and write through [saveDebounced].
 *
 * Duplicate writes are suppressed by remembering the last-saved layout instance: the controller
 * publishes a fresh immutable layout per edit, so reference equality means nothing has changed since
 * the last write.  A commit followed by the still-pending debounce of the same instance writes once,
 * and a zero-movement drag writes nothing.
 *
 * @property InterfaceLayout initialSavedLayout The layout already persisted at startup, loaded or seeded.
 * @property Function save Performs the actual write, typically the settings-backed save.
 */
class LayoutSavePacer(
	initialSavedLayout: InterfaceLayout,
	private val save: (InterfaceLayout) -> Unit,
) {
	// A depth counter rather than a boolean because two fingers can hold two splitters at once; a
	// boolean would resume writes when the first drag released.  Clamped at zero so an unmatched
	// release can never wedge the counter negative.
	private var activeDragCount: Int = 0
	private var lastSavedLayout: InterfaceLayout = initialSavedLayout

	/**
	 * The debounced-path write: persists [layout] unless a drag is holding writes or this exact
	 * instance is already on disk.
	 *
	 * @param InterfaceLayout layout The layout the debounce settled on.
	 */
	fun saveDebounced(layout: InterfaceLayout) {
		if (activeDragCount > 0 || layout === lastSavedLayout) {
			return
		}

		save(layout)
		lastSavedLayout = layout
	}

	/**
	 * Tracks splitter-drag gestures: while any is active, debounced writes are held; the release of
	 * the last one commits the latest layout immediately, skipped when nothing changed since the
	 * last write.
	 *
	 * @param Boolean active True at a drag start, false at a drag end.
	 * @param InterfaceLayout latestLayout The most recently published layout.
	 */
	fun setDragActive(active: Boolean, latestLayout: InterfaceLayout) {
		activeDragCount =
			if (active) {
				activeDragCount + 1
			} else {
				maxOf(0, activeDragCount - 1)
			}

		if (activeDragCount == 0 && latestLayout !== lastSavedLayout) {
			save(latestLayout)
			lastSavedLayout = latestLayout
		}
	}
}