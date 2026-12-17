package at.vintagestory.modelcreator.storage.screenshot

/**
 * Supplies the capture code with the current viewport pixels.
 *
 * The storage module cannot see the render device, so the caller bridges its read-back here.
 */
fun interface FrameSource {
	/**
	 * Reads the current viewport framebuffer.
	 *
	 * @return PixelFrame The raw bottom-up RGBA pixels.
	 */
	fun readFrame(): PixelFrame
}