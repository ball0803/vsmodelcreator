package at.vintagestory.modelcreator.storage.screenshot

import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScreenshotCaptureTest {
	/** Pins that a capture writes a PNG file and reports it to the callback. */
	@Test
	fun aCaptureWritesAPngFileAndNotifiesTheCallback() {
		val fileSystem = FakeFileSystem()

		try {
			val frame = PixelFrame(1, 1, byteArrayOf(255.toByte(), 255.toByte(), 0, 255.toByte()))
			val target = "/screenshots/model.png".toPath()
			var notifiedPath: Path? = null
			val capture = ScreenshotCapture(fileSystem)

			capture.capture(
				FrameSource { frame },
				target,
				ScreenshotCallback { path -> notifiedPath = path },
			)

			assertTrue(fileSystem.exists(target))
			assertEquals(target, notifiedPath)
			assertEquals(0x89, fileSystem.read(target) { readByteArray() }[0].toInt() and 0xFF)
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that a temporary capture creates its file under the supplied temporary directory. */
	@Test
	fun aTemporaryCaptureCreatesItsFileUnderTheTemporaryDirectory() {
		val fileSystem = FakeFileSystem()

		try {
			val frame = PixelFrame(1, 1, byteArrayOf(0, 255.toByte(), 0, 255.toByte()))
			val temporaryDirectory = "/temp-shots".toPath()
			val capture = ScreenshotCapture(fileSystem)

			val capturedPath = capture.captureTemporary(FrameSource { frame }, temporaryDirectory)

			assertEquals(temporaryDirectory, capturedPath.parent)
			assertTrue(capturedPath.name.endsWith(".png"))
			assertTrue(fileSystem.exists(capturedPath))
		} finally {
			fileSystem.close()
		}
	}
}