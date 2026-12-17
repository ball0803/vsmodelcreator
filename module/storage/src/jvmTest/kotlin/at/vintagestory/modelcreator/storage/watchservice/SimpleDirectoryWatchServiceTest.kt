package at.vintagestory.modelcreator.storage.watchservice

import at.vintagestory.modelcreator.testkit.skipTest
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFailsWith

class SimpleDirectoryWatchServiceTest {
	/** Pins that registering a non-directory path is rejected. */
	@Test
	fun aNonDirectoryRegistrationIsRejected() {
		val service = SimpleDirectoryWatchService()

		try {
			assertFailsWith<IllegalArgumentException> {
				service.watch("/definitely-not-a-directory-vsmc-storage".toPath())
			}
		} finally {
			service.stop()
		}
	}

	/** The real WatchService needs disk events outside the fake filesystem. */
	@Test
	fun aRealDirectoryWatchServiceEmitsFileChanges() {
		skipTest("the real directory watch service needs disk events outside the fake filesystem")
	}
}