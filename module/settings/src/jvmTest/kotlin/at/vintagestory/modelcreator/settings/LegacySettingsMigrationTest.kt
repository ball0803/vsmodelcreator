package at.vintagestory.modelcreator.settings

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pins the one-time migration from the old home-directory settings file. */
class LegacySettingsMigrationTest {
	private val legacyPath = "/home/user/.vsmodelcreator/settings.json".toPath()
	private val targetPath = "/home/user/.config/vsmodelcreator/settings.json".toPath()

	@Test
	fun aLegacyFileIsMovedOnceWhenTheTargetIsAbsent() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories(legacyPath.parent!!)
			fileSystem.write(legacyPath) { writeUtf8("""{"showGrid": false}""") }

			migrateLegacyJvmSettingsFile(targetPath, legacyPath, fileSystem)

			assertTrue(fileSystem.exists(targetPath))
			assertFalse(fileSystem.exists(legacyPath))
			assertEquals("""{"showGrid": false}""", fileSystem.read(targetPath) { readUtf8() })
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun anExistingTargetIsNeverOverwrittenByTheLegacyFile() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories(targetPath.parent!!)
			fileSystem.createDirectories(legacyPath.parent!!)
			fileSystem.write(targetPath) { writeUtf8("new") }
			fileSystem.write(legacyPath) { writeUtf8("old") }

			migrateLegacyJvmSettingsFile(targetPath, legacyPath, fileSystem)

			assertEquals("new", fileSystem.read(targetPath) { readUtf8() })
			assertTrue(fileSystem.exists(legacyPath))
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun aMissingLegacyFileCreatesNothing() {
		val fileSystem = FakeFileSystem()

		try {
			migrateLegacyJvmSettingsFile(targetPath, legacyPath, fileSystem)

			assertFalse(fileSystem.exists(targetPath))
		} finally {
			fileSystem.close()
		}
	}
}