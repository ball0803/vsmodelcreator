package at.vintagestory.modelcreator.settings

import kotlinx.serialization.json.jsonObject
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsStoreTest {
	/** Pins every default to the value the Java preference call supplied. */
	@Test
	fun theDefaultSettingsMatchTheJavaPreferenceDefaults() {
		val defaults = Settings()

		assertEquals(true, defaults.showGrid)
		assertEquals(true, defaults.uvRotateRename)
		assertEquals(true, defaults.roundUVMode)
		assertEquals(true, defaults.saveDisabledFaces)
		assertEquals(true, defaults.uvShowNames)
		assertEquals(false, defaults.darkMode)
		assertEquals(2f, defaults.noTexScale)
		assertEquals(true, defaults.autoreloadTexture)
		assertEquals(true, defaults.repositionWhenReparented)
		assertEquals(240, defaults.elementTreeHeight)
		assertEquals(".", defaults.texturePath)
		assertEquals(".", defaults.shapePath)
		assertEquals(".", defaults.filePath)
		assertNull(defaults.colorPath)
		assertEquals(true, defaults.showShade)
		assertEquals(false, defaults.unlockAngles)
		assertEquals(2f, defaults.texScale)
		assertEquals(215, defaults.rightBarWidth)
		assertNull(defaults.imgurClientId)
		assertNull(defaults.workspaceLayout)
	}

	/** Pins that loading with no settings file gives the defaults and creates nothing. */
	@Test
	fun loadingAnAbsentSettingsFileYieldsTheDefaults() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			val loadedSettings = store.load()

			assertEquals(Settings(), loadedSettings)
			assertEquals(Settings(), store.settings.value)
			assertFalse(fileSystem.exists(settingsPath))
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that an empty settings file falls back to the defaults. */
	@Test
	fun loadingAnEmptySettingsFileYieldsTheDefaults() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			fileSystem.createDirectories(settingsPath.parent ?: "/".toPath())
			fileSystem.write(settingsPath) { writeUtf8("") }

			assertEquals(Settings(), store.load())
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that every setting survives a save and reload with its exact value. */
	@Test
	fun savingAndReloadingPreservesEverySetting() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)
		val customizedSettings =
			Settings(
				showGrid = false,
				uvRotateRename = false,
				roundUVMode = false,
				saveDisabledFaces = false,
				uvShowNames = false,
				darkMode = true,
				noTexScale = 4.5f,
				autoreloadTexture = false,
				repositionWhenReparented = false,
				elementTreeHeight = 360,
				texturePath = "/home/model/textures",
				shapePath = "/home/model/shapes",
				filePath = "/home/model/models/entity.json",
				colorPath = "/home/model/colors.jsonc",
				showShade = false,
				unlockAngles = true,
				texScale = 3.5f,
				rightBarWidth = 320,
				imgurClientId = "configured-client-id",
				workspaceLayout = """{"activeWorkspaceId":"modelling","workspaces":[]}""",
			)

		try {
			store.replace(customizedSettings)

			val reloadedSettings = SettingsStore(fileSystem, settingsPath).load()

			assertEquals(customizedSettings, reloadedSettings)
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that the JSON object uses every preference key verbatim, including the Imgur client id. */
	@Test
	fun theSettingsFileUsesTheStablePreferenceKeyNames() {
		val expectedKeys =
			setOf(
				"showGrid",
				"uvRotateRename",
				"roundUVMode",
				"saveDisabledFaces",
				"uvShowNames",
				"darkMode",
				"noTexScale",
				"autoreloadTexture",
				"repositionWhenReparented",
				"elementTreeHeight",
				"texturePath",
				"shapePath",
				"filePath",
				"colorPath",
				"showShade",
				"unlockAngles",
				"texScale",
				"rightBarWidth",
				"imgurClientId",
				"workspaceLayout",
			)

		val encodedSettings = SettingsJson.encode(Settings())
		val actualKeys = SettingsJson.format.parseToJsonElement(encodedSettings).jsonObject.keys

		assertEquals(expectedKeys, actualKeys)
	}

	/** Pins that keys from a newer build are skipped without failing the load. */
	@Test
	fun unknownJsonKeysAreIgnoredOnLoad() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			fileSystem.createDirectories(settingsPath.parent ?: "/".toPath())
			fileSystem.write(settingsPath) {
				writeUtf8(
					"""
					{
						"showGrid": false,
						"futureSetting": "ignored",
						"nestedFutureSetting": {"enabled": true}
					}
					""".trimIndent(),
				)
			}

			val loadedSettings = store.load()

			assertEquals(false, loadedSettings.showGrid)
			assertEquals(true, loadedSettings.uvRotateRename)
			assertEquals(240, loadedSettings.elementTreeHeight)
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that a key missing from an older file falls back to its Java default. */
	@Test
	fun aMissingJsonKeyFallsBackToItsDefault() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			fileSystem.createDirectories(settingsPath.parent ?: "/".toPath())
			fileSystem.write(settingsPath) {
				writeUtf8(
					"""
					{
						"showGrid": false,
						"elementTreeHeight": 512
					}
					""".trimIndent(),
				)
			}

			val loadedSettings = store.load()

			assertEquals(false, loadedSettings.showGrid)
			assertEquals(512, loadedSettings.elementTreeHeight)
			assertEquals(true, loadedSettings.roundUVMode)
			assertEquals(2f, loadedSettings.noTexScale)
			assertEquals(".", loadedSettings.shapePath)
			assertNull(loadedSettings.colorPath)
			assertEquals(215, loadedSettings.rightBarWidth)
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that an update publishes the new settings through the StateFlow. */
	@Test
	fun updatingASettingPublishesTheNewStateOnTheStateFlow() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			val initialSettings = store.settings.value
			val updatedSettings = store.setShowGrid(false)

			assertEquals(false, updatedSettings.showGrid)
			assertEquals(updatedSettings, store.settings.value)
			assertTrue(updatedSettings != initialSettings)
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that a save rewrites the existing file and leaves no temporary file behind. */
	@Test
	fun savingReplacesTheSettingsFileAtomically() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val settingsDirectory = settingsPath.parent ?: error("Expected a parent directory.")
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			store.setShowGrid(false)
			val firstContent = fileSystem.read(settingsPath) { readUtf8() }
			store.setShowGrid(true)
			val secondContent = fileSystem.read(settingsPath) { readUtf8() }

			assertTrue(firstContent.contains("\"showGrid\": false"))
			assertTrue(secondContent.contains("\"showGrid\": true"))
			assertEquals(listOf(settingsPath), fileSystem.list(settingsDirectory))
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that an explicit save persists the current defaults when no file exists yet. */
	@Test
	fun savingWritesTheCurrentSettingsWhenNoFileExists() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			store.save()

			assertTrue(fileSystem.exists(settingsPath))
			assertEquals(Settings(), SettingsStore(fileSystem, settingsPath).load())
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that a null colorPath stays null through save and reload. */
	@Test
	fun aNullColorPathStaysNullAcrossASaveAndLoad() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			assertNull(store.load().colorPath)

			store.setColorPath("/home/model/colors.jsonc")
			assertEquals("/home/model/colors.jsonc", store.settings.value.colorPath)

			store.setColorPath(null)
			assertNull(store.settings.value.colorPath)

			val reloadedSettings = SettingsStore(fileSystem, settingsPath).load()

			assertNull(reloadedSettings.colorPath)
			assertTrue(fileSystem.read(settingsPath) { readUtf8() }.contains("\"colorPath\": null"))
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that the workspace layout sets, clears, and survives a save and reload. */
	@Test
	fun theWorkspaceLayoutSetsClearsAndSurvivesASaveAndReload() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			assertNull(store.load().workspaceLayout)

			store.setWorkspaceLayout("""{"activeWorkspaceId":"modelling","workspaces":[]}""")
			assertEquals("""{"activeWorkspaceId":"modelling","workspaces":[]}""", store.settings.value.workspaceLayout)
			assertEquals(
				"""{"activeWorkspaceId":"modelling","workspaces":[]}""",
				SettingsStore(fileSystem, settingsPath).load().workspaceLayout,
			)

			store.setWorkspaceLayout(null)
			assertNull(store.settings.value.workspaceLayout)

			val reloadedSettings = SettingsStore(fileSystem, settingsPath).load()

			assertNull(reloadedSettings.workspaceLayout)
			assertTrue(fileSystem.read(settingsPath) { readUtf8() }.contains("\"workspaceLayout\": null"))
		} finally {
			fileSystem.close()
		}
	}

	/** Pins that the Imgur client id sets, clears, and survives a save and reload. */
	@Test
	fun theImgurClientIdSetsClearsAndSurvivesASaveAndReload() {
		val fileSystem = FakeFileSystem()
		val settingsPath = "/config/settings.json".toPath()
		val store = SettingsStore(fileSystem, settingsPath)

		try {
			assertNull(store.load().imgurClientId)

			store.setImgurClientId("configured-client-id")
			assertEquals("configured-client-id", store.settings.value.imgurClientId)
			assertEquals("configured-client-id", SettingsStore(fileSystem, settingsPath).load().imgurClientId)

			store.setImgurClientId(null)
			assertNull(store.settings.value.imgurClientId)

			val reloadedSettings = SettingsStore(fileSystem, settingsPath).load()

			assertNull(reloadedSettings.imgurClientId)
			assertTrue(fileSystem.read(settingsPath) { readUtf8() }.contains("\"imgurClientId\": null"))
		} finally {
			fileSystem.close()
		}
	}
}