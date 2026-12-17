package at.vintagestory.modelcreator.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pins the bundled defaultSettings.json resource to the Java preference defaults and keys. */
class DefaultSettingsResourceTest {
	private fun repositoryRoot(): File {
		var candidate: File? = File(".").absoluteFile

		while (candidate != null) {
			if (File(candidate, "settings.gradle.kts").isFile) {
				return candidate
			}

			candidate = candidate.parentFile
		}

		error("no settings.gradle.kts above ${File(".").absolutePath}")
	}

	@Test
	fun theBundledDefaultsMatchTheTypedSettingsDefaultsAndAllJavaKeys() {
		val resourceFile = File(repositoryRoot(), "module/ui/src/commonMain/composeResources/files/defaultSettings.json")
		val defaultSettingsJson = resourceFile.readText()
		val decoded = SettingsJson.format.decodeFromString(Settings.serializer(), defaultSettingsJson)
		val keys = Json.parseToJsonElement(defaultSettingsJson).jsonObject.keys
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

		assertEquals(Settings(), decoded)
		assertEquals(expectedKeys, keys)
	}
}