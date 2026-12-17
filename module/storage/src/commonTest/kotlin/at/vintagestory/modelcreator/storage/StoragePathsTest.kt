package at.vintagestory.modelcreator.storage

import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StoragePathsTest {
	/** Pins relative path resolution and relativization under a base directory. */
	@Test
	fun aRelativePathResolvesUnderTheBaseDirectory() {
		val baseDirectory = "/storage/models".toPath()
		val resolvedPath = StoragePaths.resolve(baseDirectory, "textures/stone.png")

		assertEquals("/storage/models/textures/stone.png".toPath(), resolvedPath)
		assertEquals("textures/stone.png", StoragePaths.relativize(baseDirectory, resolvedPath))
	}

	/** Pins that a persisted absolute path is rejected. */
	@Test
	fun anAbsolutePersistedPathIsRejected() {
		val baseDirectory = "/storage/models".toPath()

		assertFailsWith<IllegalArgumentException> {
			StoragePaths.resolve(baseDirectory, "/etc/passwd")
		}
	}

	/** Pins that a persisted path escaping the base directory is rejected. */
	@Test
	fun aPersistedPathEscapingTheBaseDirectoryIsRejected() {
		val baseDirectory = "/storage/models".toPath()

		assertFailsWith<IllegalArgumentException> {
			StoragePaths.resolve(baseDirectory, "../outside.png")
		}
	}

	/** Pins that the base directory relativizes to the dot path. */
	@Test
	fun theBaseDirectoryRelativizesToTheDotPath() {
		val baseDirectory = "/storage/models".toPath()

		assertEquals(".", StoragePaths.relativize(baseDirectory, baseDirectory))
	}
}