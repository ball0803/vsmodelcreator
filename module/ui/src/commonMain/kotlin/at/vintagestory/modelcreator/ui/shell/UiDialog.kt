package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * One modal or modeless dialog the shell can show.
 */
sealed interface UiDialog {
	/** The Quick Controls reference dialog. */
	data object Controls : UiDialog

	/**
	 * The unsaved-changes exit confirmation dialog.
	 *
	 * @property Function pendingExit The platform exit action invoked when the user discards changes.
	 */
	data class ConfirmExit(val pendingExit: () -> Unit) : UiDialog

	/** The Credits dialog. */
	data object Credits : UiDialog

	/** The element tree height editor. */
	data object ElementTreeHeight : UiDialog

	/** The duplicate-keyframe target frame chooser. */
	data object FrameSelection : UiDialog

	/** The Imgur client-id editor. */
	data object ImgurClientId : UiDialog

	/** The element tree resize dialog. */
	data object Resize : UiDialog

	/** The step-parent chooser for one element. */
	data class StepParent(val elementId: ElementId) : UiDialog

	/** The settings window. */
	data object Settings : UiDialog

	/** The texture size editor. */
	data object TextureSize : UiDialog

	/** The texture chooser. */
	data object TextureChooser : UiDialog

	/** The animation selector. */
	data object AnimationSelector : UiDialog
}

/**
 * A transient status line message.
 *
 * @property String text The resolved message text from the string catalog.
 * @property Boolean isError Whether the message reports a failure.
 */
data class UiStatus(
	val text: String,
	val isError: Boolean = false,
)