package at.vintagestory.modelcreator.storage.screenshot

import okio.Path

/**
 * Receives the notification after a screenshot is written.
 */
fun interface ScreenshotCallback {
	/**
	 * Reports the written screenshot file.
	 *
	 * @param Path file The screenshot file that was written.
	 */
	fun onScreenshotReady(file: Path)
}