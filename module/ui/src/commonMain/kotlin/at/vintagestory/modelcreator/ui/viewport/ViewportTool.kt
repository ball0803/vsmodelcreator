package at.vintagestory.modelcreator.ui.viewport

/**
 * The active viewport manipulation tool.
 *
 * @property String key The stable serialized tool token.
 */
enum class ViewportTool(val key: String) {
	/** Click selection without a transform gizmo. */
	Select("select"),

	/** Translate the selected element with axis arrows and a free-move center handle. */
	Move("move"),

	/** Rotate the selected element with axis rings. */
	Rotate("rotate"),

	/** Scale the selected element with axis handles and a uniform center handle. */
	Scale("scale"),

	/** Pan the camera by dragging with the primary mouse button. */
	Hand("hand"),
}