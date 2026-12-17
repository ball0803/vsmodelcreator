package at.vintagestory.modelcreator.storage.screenshot

import okio.FileSystem
import okio.Path

/**
 * Captures an animation as one looping GIF image.
 *
 * @param Path filePath The GIF file path.
 * @param Int frameCount The number of frames in the animation.
 * @param Function framePreparer Selects the animation frame before it is captured.
 * @param Int timeBetweenFramesMillis The delay between frames in milliseconds.
 * @param Boolean loopContinuously Whether the GIF loops without end.
 * @param FileSystem fileSystem The file system receiving the GIF.
 */
class AnimatedGifCapture(
	filePath: Path,
	frameCount: Int,
	framePreparer: (Int) -> Unit,
	timeBetweenFramesMillis: Int = DEFAULT_FRAME_DELAY_MILLIS,
	loopContinuously: Boolean = true,
	fileSystem: FileSystem = FileSystem.SYSTEM,
) : AnimationCapture(frameCount, framePreparer) {
	private val gifWriter: GifSequenceWriter

	init {
		val parent = filePath.parent

		if (parent != null) {
			fileSystem.createDirectories(parent)
		}

		gifWriter = GifSequenceWriter(fileSystem.sink(filePath), timeBetweenFramesMillis, loopContinuously)
	}

	override fun captureFrame(frameSource: FrameSource) {
		val frame = frameSource.readFrame()
		gifWriter.writeFrame(frame)
		currentFrameIndex += 1

		if (isComplete()) {
			gifWriter.close()
		}
	}

	private companion object {
		const val DEFAULT_FRAME_DELAY_MILLIS = 33
	}
}