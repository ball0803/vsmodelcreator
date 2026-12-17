package at.vintagestory.modelcreator.storage.screenshot

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * Captures an animation as a numbered sequence of PNG files.
 *
 * @param Path filePath The base file path; the frame number is inserted before the `.png` suffix.
 * @param Int frameCount The number of frames in the animation.
 * @param Function framePreparer Selects the animation frame before it is captured.
 * @param FileSystem fileSystem The file system receiving the images.
 */
class AnimationPngCapture(
	filePath: Path,
	frameCount: Int,
	framePreparer: (Int) -> Unit,
	private val fileSystem: FileSystem = FileSystem.SYSTEM,
) : AnimationCapture(frameCount, framePreparer) {
	private val basePath: Path =
		if (filePath.name.endsWith(".png")) {
			filePath
		} else {
			val parent = filePath.parent
			val fileName = "${filePath.name}.png"

			if (parent != null) {
				parent.resolve(fileName)
			} else {
				fileName.toPath()
			}
		}

	override fun captureFrame(frameSource: FrameSource) {
		val frame = frameSource.readFrame()
		val fileName = basePath.name.removeSuffix(".png")
		val frameName = "$fileName-$currentFrameIndex.png"
		val parent = basePath.parent
		val framePath =
			if (parent != null) {
				parent.resolve(frameName)
			} else {
				frameName.toPath()
			}
		val frameParent = framePath.parent

		if (frameParent != null) {
			fileSystem.createDirectories(frameParent)
		}

		val pngBytes = PngEncoder.encode(frame)
		fileSystem.write(framePath) { write(pngBytes) }
		currentFrameIndex += 1
	}
}