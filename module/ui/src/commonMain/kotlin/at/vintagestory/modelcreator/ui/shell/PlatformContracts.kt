package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.format.image.UvMapLayout
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.storage.screenshot.PixelFrame
import okio.Path

/**
 * One top-left-origin RGBA frame produced by the viewport for capture actions.
 *
 * The render layer already flips its read-back to top-left order, while the storage capture path keeps
 * bottom-up pixels, so [toPixelFrame] is the one place the flip back happens.
 *
 * @property Int width The frame width in pixels.
 * @property Int height The frame height in pixels.
 * @property ByteArray rgba Tightly packed RGBA bytes, row zero at the top.
 */
class ViewportFrame(
	val width: Int,
	val height: Int,
	val rgba: ByteArray,
) {
	init {
		require(width > 0) { "Viewport frame width must be positive." }
		require(height > 0) { "Viewport frame height must be positive." }
		require(rgba.size == width * height * 4) { "Viewport frame bytes do not match its dimensions." }
	}
}

/**
 * Converts a top-left-origin viewport frame into the bottom-up frame the screenshot encoders expect.
 *
 * @return PixelFrame The flipped frame.
 */
fun ViewportFrame.toPixelFrame(): PixelFrame {
	val flipped = ByteArray(rgba.size)
	val rowBytes = width * 4

	for (rowIndex in 0 until height) {
		val sourceOffset = rowIndex * rowBytes
		val targetOffset = (height - 1 - rowIndex) * rowBytes
		rgba.copyInto(flipped, targetOffset, sourceOffset, sourceOffset + rowBytes)
	}

	return PixelFrame(width, height, flipped)
}

/**
 * The viewport operations the shell needs without depending on the GPU layer from common code.
 */
interface ViewportController {
	/**
	 * Renders the current session frame synchronously and returns its pixels, or null when no context is available.
	 *
	 * @return ViewportFrame? The current frame, or null.
	 */
	fun grabFrame(): ViewportFrame?

	/**
	 * Returns the camera yaw used by cardinal element movement.
	 *
	 * @return Double The camera yaw in degrees.
	 */
	fun cameraAngle(): Double

	/**
	 * Drops uploaded textures so the next frame reloads them from disk.
	 */
	fun reloadTextures()
}

/**
 * Opens a URL in the platform browser.
 */
fun interface UrlLauncher {
	/**
	 * Opens one URL, ignoring launch failures.
	 *
	 * @param String url The URL to open.
	 */
	fun openUrl(url: String)
}

/**
 * A launcher that does nothing, for tests and headless runs.
 */
object NoOpUrlLauncher : UrlLauncher {
	override fun openUrl(url: String) {}
}

/**
 * Writes text to the platform system clipboard.
 */
fun interface ClipboardWriter {
	/**
	 * Copies one string to the system clipboard.
	 *
	 * @param String text The text to copy.
	 */
	fun writeText(text: String)
}

/**
 * A clipboard writer that discards every write, for tests and headless runs.
 */
object NoOpClipboardWriter : ClipboardWriter {
	override fun writeText(text: String) {}
}

/**
 * Watches loaded texture files and reports modification callbacks.
 */
interface TextureFileWatcher {
	/**
	 * Begins watching the supplied files, replacing any prior watch set.
	 *
	 * @param List<String> filePaths The absolute texture file paths to watch.
	 * @param Function onChanged Called with the changed file path when a watched file is modified.
	 */
	fun start(filePaths: List<String>, onChanged: (String) -> Unit)

	/**
	 * Stops watching and releases every watch subscription.
	 */
	fun stop()
}

/**
 * A file watcher that does nothing, for tests and headless runs.
 */
object NoOpTextureFileWatcher : TextureFileWatcher {
	override fun start(filePaths: List<String>, onChanged: (String) -> Unit) {}

	override fun stop() {}
}

/**
 * Uploads a screenshot and returns its public link.
 */
fun interface ScreenshotUploader {
	/**
	 * Uploads one image file and returns the public link.
	 *
	 * @param String filePath The local image path.
	 * @return String? The uploaded link, or null on failure.
	 */
	fun upload(filePath: String): String?
}

/**
 * An uploader that reports failure, used until the desktop target supplies a configured uploader.
 */
object NoOpScreenshotUploader : ScreenshotUploader {
	override fun upload(filePath: String): String? = null
}

/**
 * Creates the platform default settings store, backed by the user's settings path.
 *
 * @return SettingsStore The unloaded settings store for the current platform.
 */
expect fun createDefaultSettingsStore(): SettingsStore

/**
 * Returns the platform directory used to stage temporary screenshots for upload.
 *
 * @return Path The staging directory for the current platform.
 */
expect fun defaultScreenshotsDirectoryPath(): Path

/**
 * Creates the platform clipboard writer.
 *
 * @return ClipboardWriter The system clipboard writer for the current platform.
 */
expect fun createDefaultClipboardWriter(): ClipboardWriter

/**
 * Creates the platform texture file watcher.
 *
 * @return TextureFileWatcher The watcher for loaded texture files on the current platform.
 */
expect fun createDefaultTextureFileWatcher(): TextureFileWatcher

/**
 * Creates the platform URL launcher.
 *
 * @return UrlLauncher The launcher for the current platform.
 */
expect fun createDefaultUrlLauncher(): UrlLauncher

/**
 * Encodes a UV map layout through the platform PNG codec.
 *
 * @param UvMapLayout layout The layout to render and encode.
 * @return ByteArray The encoded PNG bytes.
 */
expect fun encodeUvMapPng(layout: UvMapLayout): ByteArray