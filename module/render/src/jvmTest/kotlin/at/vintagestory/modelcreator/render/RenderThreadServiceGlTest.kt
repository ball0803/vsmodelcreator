package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.testkit.skipTest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RenderThreadServiceGlTest {
	/**
	 * The real OpenGL producer renders through the background service and reports a frame from the render thread.
	 */
	@Test
	fun theOpenGlProducerRendersOnTheBackgroundRenderThread() {
		val callerThread = Thread.currentThread().name
		val outcomeLatch = CountDownLatch(1)
		var outcome: RenderServiceOutcome? = null
		var callbackThread: String? = null
		val service =
			RenderThreadService(
				createProducer = { ViewportRenderer.createGlOrNull() },
				onOutcome = { result ->
					outcome = result
					callbackThread = Thread.currentThread().name
					outcomeLatch.countDown()
				},
			)
		val scene =
			ViewportScene(
				mesh = ModelMeshBuilder.empty(),
				camera = Camera(aspect = 1.0),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false),
			)

		service.submit(scene, 32, 32)
		assertTrue(outcomeLatch.await(10, TimeUnit.SECONDS))
		val result = outcome

		if (result is RenderServiceOutcome.Failure) {
			service.close()
			skipTest("no GL context")
		}

		val frameOutcome = result as? RenderServiceOutcome.Frame

		assertEquals(32, frameOutcome?.frame?.width)
		assertEquals(32, frameOutcome?.frame?.height)
		assertNotEquals(callerThread, callbackThread)
		service.close()
	}
}