package at.vintagestory.modelcreator.storage.screenshot

import okio.Path

/**
 * One queued screenshot request.
 *
 * @property Path file The destination screenshot file.
 * @property ScreenshotCallback? callback The callback notified after the file is written.
 */
data class PendingScreenshot(
	val file: Path,
	val callback: ScreenshotCallback? = null,
)