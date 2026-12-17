package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pins the change bus, notice channel, and request bus wiring on the editing session.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionChangesTest {
	/**
	 * Verifies that labelled operations emit their descriptors and no-ops or undo stay silent.
	 */
	@Test
	fun labelledOperationsEmitChangesAndNoOpsStaySilent() =
		runTest {
			val session = EditorSession()
			val received = mutableListOf<Change>()
			backgroundScope.launch { session.changes.collect { change -> received += change } }
			runCurrent()
			val cubeId = assertNotNull(session.addRootElement(Element(name = ElementId("Cube"))))
			assertTrue(session.updateElement(cubeId) { element -> element.copy(rotationY = 15.0) })
			assertTrue(session.rotateSelectedElement90(0, 1, 0))
			assertTrue(session.setStepParent(cubeId, ElementId("Other")))
			assertTrue(session.renameElement(cubeId, ElementId("Renamed")))
			assertTrue(session.setTextureDimensions(32, 64))
			assertTrue(session.ensureAnimationSelected(Animation(name = AnimationId("Walk"))))
			assertFalse(session.updateDocument { document -> document })
			assertTrue(session.undo())
			runCurrent()

			assertTrue(received.first() is ElementChange.Add)
			assertTrue(received.any { change -> change is ElementChange.Update })
			assertTrue(received.any { change -> change is ElementChange.Rotate90 })
			assertTrue(received.any { change -> change is ElementChange.StepParent })
			assertTrue(received.any { change -> change is ElementChange.Rename })
			assertTrue(received.any { change -> change is TextureChange.SetDimensions })
			assertTrue(received.any { change -> change is AnimationChange.Add })
			assertEquals(7, received.size)
		}

	/**
	 * Verifies that a multi-change block emits one change when the block closes.
	 */
	@Test
	fun multiChangeBlockEmitsOneChangeWhenClosed() =
		runTest {
			val session = EditorSession()
			val received = mutableListOf<Change>()
			backgroundScope.launch { session.changes.collect { change -> received += change } }
			runCurrent()
			session.beginMultichangeHistoryState()
			session.addRootElement(Element(name = ElementId("First")))
			session.addRootElement(Element(name = ElementId("Second")))
			runCurrent()

			assertTrue(received.isEmpty())
			session.endMultichangeHistoryState()
			runCurrent()

			assertEquals(1, received.size)
			assertTrue(received.first() is ElementChange.Add)
		}

	/**
	 * Verifies that notices stamp increasing serials and stale dismissals clear nothing.
	 */
	@Test
	fun noticeChannelStampsSerialAndIgnoresStaleDismissal() {
		val notices = SessionNotices()
		notices.emit("notice.first")
		val first = assertNotNull(notices.notice.value)

		assertEquals(1L, first.serial)
		assertEquals(NoticePlacement.StatusBar, first.placement)
		notices.emit("notice.second", NoticePlacement.NearCursor, listOf("value"))
		val second = assertNotNull(notices.notice.value)

		assertEquals(2L, second.serial)
		assertEquals(listOf("value"), second.arguments)
		assertEquals(NoticePlacement.NearCursor, second.placement)
		notices.clear(1L)
		assertEquals(second, notices.notice.value)
		notices.clear(2L)
		assertNull(notices.notice.value)
	}

	/**
	 * Verifies that session notice helpers forward to the notice channel.
	 */
	@Test
	fun sessionNoticeHelpersForwardToTheNoticeChannel() {
		val session = EditorSession()
		assertNull(session.notice.value)
		session.emitNotice("notice.saved", arguments = listOf("model.json"))
		val notice = assertNotNull(session.notice.value)

		assertEquals("notice.saved", notice.messageKey)
		assertEquals(listOf("model.json"), notice.arguments)
		session.clearNotice(notice.serial)
		assertNull(session.notice.value)
	}

	/**
	 * Verifies that request methods fire their buses while still invoking the existing hooks.
	 */
	@Test
	fun requestBusesFireAndExistingHooksStillRun() =
		runTest {
			var saveCount = 0
			var reloadCount = 0
			var snowCount = 0
			val session =
				EditorSession(
					hooks =
						EditorSessionHooks(
							save = { saveCount++ },
							reloadTextures = { reloadCount++ },
							requestSnowTexture = { snowCount++ },
						),
				)
			val saveRequests = mutableListOf<Unit>()
			val reloadRequests = mutableListOf<Unit>()
			val snowRequests = mutableListOf<Unit>()
			backgroundScope.launch { session.requests.saveRequests.collect { request -> saveRequests += request } }
			backgroundScope.launch { session.requests.reloadTextureRequests.collect { request -> reloadRequests += request } }
			backgroundScope.launch { session.requests.snowTextureRequests.collect { request -> snowRequests += request } }
			runCurrent()
			session.requestSave()
			session.requestReloadTextures()
			session.requests.requestSnowTexture()
			session.addRootElement(Element(name = ElementId("Cube")))
			assertTrue(session.generateSnowLayers())
			runCurrent()

			assertEquals(1, saveCount)
			assertEquals(1, reloadCount)
			assertEquals(1, snowCount)
			assertEquals(1, saveRequests.size)
			assertEquals(1, reloadRequests.size)
			assertEquals(2, snowRequests.size)
		}
}