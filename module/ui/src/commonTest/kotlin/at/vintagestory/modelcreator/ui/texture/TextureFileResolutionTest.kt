package at.vintagestory.modelcreator.ui.texture

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextureFileResolutionTest {
	/** Resolves a relative texture path against the configured base directory. */
	@Test
	fun aRelativeTexturePathResolvesUnderTheBaseDirectory() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base".toPath())
			fileSystem.write("/base/bark.png".toPath()) { writeUtf8("png") }

			assertEquals("/base/bark.png", resolveTextureImagePath("bark", "/base", fileSystem))
		} finally {
			fileSystem.close()
		}
	}

	/** Prefers an existing absolute texture path over the base directory. */
	@Test
	fun anExistingAbsoluteTexturePathWins() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/absolute".toPath())
			fileSystem.write("/absolute/texture.png".toPath()) { writeUtf8("png") }

			assertEquals(
				"/absolute/texture.png",
				resolveTextureImagePath("/absolute/texture.png", "/base", fileSystem),
			)
		} finally {
			fileSystem.close()
		}
	}

	/** Tries the `.png` suffix when the stored path omits the extension. */
	@Test
	fun aMissingExtensionFallsBackToPng() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base/folder".toPath())
			fileSystem.write("/base/folder/tree.png".toPath()) { writeUtf8("png") }

			assertEquals("/base/folder/tree.png", resolveTextureImagePath("folder/tree", "/base", fileSystem))
		} finally {
			fileSystem.close()
		}
	}

	/** Returns null when no candidate file exists. */
	@Test
	fun aMissingTextureResolvesToNull() {
		val fileSystem = FakeFileSystem()

		try {
			assertNull(resolveTextureImagePath("missing", "/base", fileSystem))
		} finally {
			fileSystem.close()
		}
	}
}