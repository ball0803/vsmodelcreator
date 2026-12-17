package at.vintagestory.modelcreator.storage.screenshot

/**
 * Base class for capturing an animation one frame at a time.
 *
 * The Java class read the selected animation through the global project state; this version takes
 * the frame count and a preparer callback so the storage module stays independent of the editor.
 *
 * @property Int frameCount The number of frames in the animation.
 * @property Function framePreparer Selects the animation frame before it is captured.
 */
abstract class AnimationCapture(
	private val frameCount: Int,
	private val framePreparer: (Int) -> Unit,
) {
	/**
	 * The index of the next frame to capture.
	 */
	var currentFrameIndex: Int = 0
		protected set

	/**
	 * Tells whether the last animation frame has been captured.
	 *
	 * @return Boolean True when the capture reached the final frame.
	 */
	fun isComplete(): Boolean = currentFrameIndex >= frameCount - 1

	/**
	 * Selects the current animation frame so the viewport can render it.
	 */
	fun prepareFrame() {
		framePreparer(currentFrameIndex)
	}

	/**
	 * Captures the currently prepared animation frame.
	 *
	 * @param FrameSource frameSource The source of the viewport pixels.
	 */
	abstract fun captureFrame(frameSource: FrameSource)
}