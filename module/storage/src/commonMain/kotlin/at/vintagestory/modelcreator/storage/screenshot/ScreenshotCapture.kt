package at.vintagestory.modelcreator.storage.screenshot

import okio.FileSystem
import okio.Path
import kotlin.random.Random

/**
 * Captures the viewport as a PNG screenshot.
 *
 * The Java implementation read the GL front buffer directly.  This class takes a [FrameSource]
 * instead, so the render layer supplies the pixels while the storage layer writes the file.
 *
 * @property FileSystem fileSystem The file system receiving the screenshots.
 */
class ScreenshotCapture(
	private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
	/**
	 * Captures a screenshot to a chosen file.
	 *
	 * @param FrameSource frameSource The source of the viewport pixels.
	 * @param Path file The destination PNG file.
	 * @param ScreenshotCallback? callback The callback notified after the file is written.
	 */
	fun capture(frameSource: FrameSource, file: Path, callback: ScreenshotCallback? = null) {
		val frame = frameSource.readFrame()
		writePngFile(file, frame)
		callback?.onScreenshotReady(file)
	}

	/**
	 * Captures a screenshot to a new file in a temporary directory.
	 *
	 * @param FrameSource frameSource The source of the viewport pixels.
	 * @param Path temporaryDirectory The directory that receives the new screenshot file.
	 * @param ScreenshotCallback? callback The callback notified after the file is written.
	 * @return Path The temporary screenshot file that was written.
	 * @note Common code has no system temporary directory, so the caller supplies one.
	 */
	fun captureTemporary(
		frameSource: FrameSource,
		temporaryDirectory: Path,
		callback: ScreenshotCallback? = null,
	): Path {
		val frame = frameSource.readFrame()
		val randomSuffix = Random.nextLong().toString(16).replace("-", "n")
		val file = temporaryDirectory.resolve("screenshot-$randomSuffix.png")
		writePngFile(file, frame)
		callback?.onScreenshotReady(file)

		return file
	}

	/**
	 * Writes a frame to a PNG file, creating its parent directory.
	 *
	 * @param Path file The destination file.
	 * @param PixelFrame frame The frame to encode.
	 */
	private fun writePngFile(file: Path, frame: PixelFrame) {
		val parent = file.parent

		if (parent != null) {
			fileSystem.createDirectories(parent)
		}

		val pngBytes = PngEncoder.encode(frame)
		fileSystem.write(file) { write(pngBytes) }
	}
}