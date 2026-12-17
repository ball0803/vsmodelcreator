package at.vintagestory.modelcreator.storage.watchservice

import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DirectoryEventRouterTest {
	/** Pins that a routed change reaches only matching subscriptions. */
	@Test
	fun aMatchingEventReachesOnlyMatchingSubscriptions() {
		val directory = "/watch".toPath()
		val router = DirectoryEventRouter()
		router.watch(directory, listOf("*.png"))
		router.watch(directory, listOf("*.json"))

		val pngEvents = router.dispatch(directory, FileChangeKind.MODIFIED, "stone.png")

		assertEquals(1, pngEvents.size)
		assertEquals(FileChangeKind.MODIFIED, pngEvents.single().kind)
		assertEquals("stone.png", pngEvents.single().fileName)
		assertEquals(directory, pngEvents.single().directory)
		assertTrue(router.dispatch(directory, FileChangeKind.CREATED, "notes.txt").isEmpty())

		val jsonEvents = router.dispatch(directory, FileChangeKind.DELETED, "meta.json")

		assertEquals(listOf(FileChangeKind.DELETED), jsonEvents.map { event -> event.kind })
	}

	/** Pins that an empty pattern list matches every file name. */
	@Test
	fun anEmptyPatternListMatchesEveryFileName() {
		val directory = "/watch".toPath()
		val router = DirectoryEventRouter()
		router.watch(directory)

		val events = router.dispatch(directory, FileChangeKind.CREATED, "anything.txt")

		assertEquals(1, events.size)
		assertEquals(FileChangeKind.CREATED, events.single().kind)
	}

	/** Pins question-mark, character-class, and brace parsing in the glob matcher. */
	@Test
	fun aGlobPatternMatchesTheJavaGlobForms() {
		assertTrue(GlobPattern("tex?.png").matches("tex1.png"))
		assertFalse(GlobPattern("tex?.png").matches("tex12.png"))
		assertTrue(GlobPattern("tex[0-9].png").matches("tex4.png"))
		assertTrue(GlobPattern("*.{png,jpg}").matches("model.jpg"))
		assertFalse(GlobPattern("*.{png,jpg}").matches("model.gif"))
	}

	/** Pins negated character classes and wildcards inside brace alternatives. */
	@Test
	fun aGlobPatternHandlesNegatedClassesAndNestedBraceGlobs() {
		assertTrue(GlobPattern("tex[!0-9].png").matches("texa.png"))
		assertFalse(GlobPattern("tex[!0-9].png").matches("tex1.png"))
		assertTrue(GlobPattern("model{_*,}.png").matches("model_skin.png"))
		assertTrue(GlobPattern("model{_*,}.png").matches("model.png"))
		assertFalse(GlobPattern("model{_*,}.png").matches("model_skin.jpg"))
	}
}