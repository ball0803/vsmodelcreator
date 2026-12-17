package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.settings.SettingsStore
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStateShellTest {
	/** Loads the configured color config file at startup with lowercased element keys. */
	@Test
	fun startupLoadsTheConfiguredColorConfig() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.write("/colors.json".toPath()) { writeUtf8("{\"Cube\": \"#ff0000\"}") }
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())
			settingsStore.setColorPath("/colors.json")
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
				)

			assertEquals(mapOf("cube" to 0xFFFF0000.toInt()), appState.colorConfig.value)
		} finally {
			fileSystem.close()
		}
	}

	/** Clears stale colors and reports an error when the color config file is missing. */
	@Test
	fun aMissingColorConfigClearsTheLoadedColorsAndReportsAnError() {
		val fileSystem = FakeFileSystem()

		try {
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())
			settingsStore.setColorPath("/colors.json")
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
				)
			fileSystem.write("/colors.json".toPath()) { writeUtf8("{\"Cube\": \"#00ff00\"}") }
			assertTrue(appState.reloadColorConfig())
			assertEquals(mapOf("cube" to 0xFF00FF00.toInt()), appState.colorConfig.value)
			fileSystem.delete("/colors.json".toPath())

			assertFalse(appState.reloadColorConfig())
			assertTrue(appState.colorConfig.value.isEmpty())
			assertTrue(appState.status.value?.isError == true)
		} finally {
			fileSystem.close()
		}
	}

	/** Updates both treadmill flows through setTreadmill. */
	@Test
	fun settingTheTreadmillUpdatesItsFlows() {
		val fileSystem = FakeFileSystem()

		try {
			val appState =
				AppState(
					settingsStore = SettingsStore(fileSystem, "/settings.json".toPath()),
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
				)

			assertFalse(appState.treadmillEnabled.value)
			assertEquals(1f, appState.treadmillSpeed.value)
			appState.setTreadmill(true, 2.5f)
			assertTrue(appState.treadmillEnabled.value)
			assertEquals(2.5f, appState.treadmillSpeed.value)
		} finally {
			fileSystem.close()
		}
	}

	/** Exits immediately when the document is clean and confirms first when it is dirty. */
	@Test
	fun requestCloseExitsWhenCleanAndConfirmsWhenDirty() {
		val fileSystem = FakeFileSystem()

		try {
			val appState =
				AppState(
					settingsStore = SettingsStore(fileSystem, "/settings.json".toPath()),
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
				)
			var exitCount = 0

			appState.requestClose { exitCount++ }
			assertEquals(1, exitCount)
			assertNull(appState.dialog.value)
			appState.addCubeElement()
			appState.requestClose { exitCount++ }
			assertEquals(1, exitCount)
			val confirmExit = assertIs<UiDialog.ConfirmExit>(appState.dialog.value)
			confirmExit.pendingExit()
			assertEquals(2, exitCount)
		} finally {
			fileSystem.close()
		}
	}

	/** Stages an upload screenshot in the configured screenshots directory and copies the link. */
	@Test
	fun uploadScreenshotStagesTheImageInTheConfiguredDirectory() {
		val fileSystem = FakeFileSystem()

		try {
			var uploadedPath: String? = null
			var copiedText: String? = null
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())

			settingsStore.setImgurClientId("client-id")
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					screenshotUploader =
						ScreenshotUploader { path ->
							uploadedPath = path

							"http://imgur.com/abc"
						},
					screenshotsDirectory = "/shots".toPath(),
					clipboardWriter = ClipboardWriter { text -> copiedText = text },
					textureWatcher = NoOpTextureFileWatcher,
				)
			appState.viewportController =
				object : ViewportController {
					override fun grabFrame(): ViewportFrame =
						ViewportFrame(width = 1, height = 1, rgba = byteArrayOf(255.toByte(), 0, 0, 255.toByte()))

					override fun cameraAngle(): Double = 0.0

					override fun reloadTextures() {}
				}
			appState.uploadScreenshot()
			val stagedPath = assertNotNull(uploadedPath)

			assertTrue(stagedPath.startsWith("/shots/screenshot-"))
			assertTrue(fileSystem.exists(stagedPath.toPath()))
			assertEquals("http://imgur.com/abc", copiedText)
		} finally {
			fileSystem.close()
		}
	}

	/** Prompts for the Imgur client id before uploading and then continues the upload after saving it. */
	@Test
	fun uploadScreenshotPromptsForTheImgurClientId() {
		val fileSystem = FakeFileSystem()

		try {
			var uploaded = false
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					screenshotUploader =
						ScreenshotUploader {
							uploaded = true

							"http://imgur.com/abc"
						},
					screenshotsDirectory = "/shots".toPath(),
					clipboardWriter = NoOpClipboardWriter,
					textureWatcher = NoOpTextureFileWatcher,
				)
			appState.viewportController =
				object : ViewportController {
					override fun grabFrame(): ViewportFrame =
						ViewportFrame(width = 1, height = 1, rgba = byteArrayOf(255.toByte(), 0, 0, 255.toByte()))

					override fun cameraAngle(): Double = 0.0

					override fun reloadTextures() {}
				}
			appState.uploadScreenshot()
			assertEquals(UiDialog.ImgurClientId, appState.dialog.value)
			assertFalse(uploaded)
			appState.applyImgurClientId("client-id")
			assertTrue(uploaded)
			assertEquals("client-id", appState.settings.value.imgurClientId)
		} finally {
			fileSystem.close()
		}
	}

	/** Exports only the frames before the last animation frame, and none for a one-frame animation. */
	@Test
	fun animationExportMirrorsTheJavaFrameLimit() {
		val fileSystem = FakeFileSystem()

		try {
			val document =
				EditorDocument(
					animations =
						listOf(
							Animation(name = AnimationId("Walk"), code = "walk", quantityFrames = 2),
						),
				)
			var grabbedFrames = 0
			val appState =
				AppState(
					settingsStore = SettingsStore(fileSystem, "/settings.json".toPath()),
					initialDocument = document,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					textureWatcher = NoOpTextureFileWatcher,
				)

			appState.session.selectAnimation(AnimationId("Walk"))
			appState.viewportController =
				object : ViewportController {
					override fun grabFrame(): ViewportFrame {
						grabbedFrames++

						return ViewportFrame(width = 1, height = 1, rgba = byteArrayOf(255.toByte(), 0, 0, 255.toByte()))
					}

					override fun cameraAngle(): Double = 0.0

					override fun reloadTextures() {}
				}
			assertTrue(appState.exportAnimationCapture("/out.png", gif = false))
			assertEquals(1, grabbedFrames)
			assertTrue(fileSystem.exists("/out-0.png".toPath()))
			assertFalse(fileSystem.exists("/out-1.png".toPath()))

			grabbedFrames = 0
			appState.session.updateDocument { current ->
				current.copy(
					animations =
						current.animations.map { animation ->
							animation.copy(quantityFrames = 1)
						},
				)
			}
			assertTrue(appState.exportAnimationCapture("/single.png", gif = false))
			assertEquals(0, grabbedFrames)
		} finally {
			fileSystem.close()
		}
	}

	/** Loads the snow texture from the configured base path and records snowcover dimensions. */
	@Test
	fun requestSnowTextureLoadsSnowcoverFromTheTextureBasePath() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base/block/snow".toPath())
			fileSystem.write("/base/block/snow/normal1.png".toPath()) {
				write(
					byteArrayOf(
						0x89.toByte(),
						0x50,
						0x4E,
						0x47,
						0x0D,
						0x0A,
						0x1A,
						0x0A,
						0,
						0,
						0,
						13,
						'I'.code.toByte(),
						'H'.code.toByte(),
						'D'.code.toByte(),
						'R'.code.toByte(),
						0,
						0,
						0,
						8,
						0,
						0,
						0,
						8,
					),
				)
			}
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())

			settingsStore.setTexturePath("/base")
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					textureWatcher = NoOpTextureFileWatcher,
				)
			appState.requestSnowTexture()
			val snowcover = assertNotNull(appState.session.document.texturesByCode[TextureCode("snowcover")])
			val size = assertNotNull(appState.session.document.textureSizes[TextureCode("snowcover")])

			assertEquals(8, snowcover.width)
			assertEquals(8, snowcover.height)
			assertEquals(4.0, size.width, 0.0001)
			assertEquals(4.0, size.height, 0.0001)
			assertTrue(appState.textureRevision.value > 0)
		} finally {
			fileSystem.close()
		}
	}

	/** Leaves the last document path untouched when exporting a UV map PNG. */
	@Test
	fun uvMapExportDoesNotOverwriteTheDocumentFilePath() {
		val fileSystem = FakeFileSystem()

		try {
			val settingsStore = SettingsStore(fileSystem, "/settings.json".toPath())

			settingsStore.setFilePath("/documents/model.json")
			val appState =
				AppState(
					settingsStore = settingsStore,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					textureWatcher = NoOpTextureFileWatcher,
				)
			assertTrue(appState.exportUvMapToPath("/exports/uv.png"))
			assertEquals("/documents/model.json", appState.settings.value.filePath)
		} finally {
			fileSystem.close()
		}
	}

	/** Selects the mount backdrop animation independently and syncs its frame with the main timeline. */
	@Test
	fun mountBackdropPlaybackSelectsAnAnimationAndSyncsFrames() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.write("/main.json".toPath()) {
				writeUtf8(
					"""
					{
						"elements": [
							{ "name": "Cube", "from": [0, 0, 0], "to": [1, 1, 1] }
						],
						"animations": [
							{ "name": "Walk", "code": "walk", "quantityframes": 8 }
						]
					}
					""".trimIndent(),
				)
			}
			fileSystem.write("/mount.json".toPath()) {
				writeUtf8(
					"""
					{
						"elements": [
							{ "name": "Rider", "from": [0, 0, 0], "to": [1, 1, 1] }
						],
						"animations": [
							{ "name": "Walk", "code": "walk", "quantityframes": 10 }
						]
					}
					""".trimIndent(),
				)
			}
			val appState =
				AppState(
					settingsStore = SettingsStore(fileSystem, "/settings.json".toPath()),
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
				)

			assertTrue(appState.openDocumentFromPath("/main.json"))
			assertTrue(appState.loadBackdropFromPath("/mount.json", mount = true))
			assertEquals(AnimationId("Walk"), appState.mountBackdropPlayback.value.animationId)
			assertTrue(appState.selectFrame(3))
			assertEquals(3, appState.mountBackdropPlayback.value.currentFrame)
			assertTrue(appState.nextFrame())
			assertEquals(4, appState.mountBackdropPlayback.value.currentFrame)
			assertTrue(appState.previousFrame())
			assertEquals(3, appState.mountBackdropPlayback.value.currentFrame)
			assertTrue(appState.selectFrame(0))
			assertEquals(0, appState.mountBackdropPlayback.value.currentFrame)
		} finally {
			fileSystem.close()
		}
	}
}