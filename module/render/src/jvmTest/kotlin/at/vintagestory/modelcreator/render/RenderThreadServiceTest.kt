package at.vintagestory.modelcreator.render

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RenderThreadServiceTest {
	/**
	 * A fake producer records the threads it is created, rendered, and closed on so the test can prove
	 * every GL-facing call ran off the caller thread.
	 */
	private class RecordingProducer : FrameProducer {
		var creationThread: String? = null
		var renderThread: String? = null
		var closeThread: String? = null
		val renderCount = AtomicInteger(0)
		val recordedFovs = CopyOnWriteArrayList<Double>()
		var renderGate: CountDownLatch? = null
		var renderStarted: CountDownLatch? = null

		override fun render(scene: ViewportScene, width: Int, height: Int): RenderFrame {
			renderThread = Thread.currentThread().name
			renderCount.incrementAndGet()
			recordedFovs.add(scene.camera.fov)
			renderStarted?.countDown()
			renderGate?.await(3, TimeUnit.SECONDS)

			return RenderFrame(width, height, ByteArray(width * height * 4) { 7 })
		}

		override fun close() {
			closeThread = Thread.currentThread().name
		}
	}

	/**
	 * Builds a minimal scene tagged with a field of view so tests can identify which request rendered.
	 *
	 * @param Double tag The camera field of view used as a request tag.
	 * @return ViewportScene The test scene.
	 */
	private fun scene(tag: Double): ViewportScene =
		ViewportScene(
			mesh = ModelMeshBuilder.empty(),
			camera = Camera(fov = tag, aspect = 1.0),
			display = ViewportDisplayOptions(showGrid = false, showCompass = false),
		)

	/**
	 * The producer is created, rendered, and closed on the dedicated render thread and publishes a frame.
	 */
	@Test
	fun producerCreationRenderingAndClosingRunOnTheRenderThread() {
		val producer = RecordingProducer()
		val callerThread = Thread.currentThread().name
		val outcomeLatch = CountDownLatch(1)
		val outcomes = CopyOnWriteArrayList<RenderServiceOutcome>()
		val service =
			RenderThreadService(
				createProducer = {
					producer.creationThread = Thread.currentThread().name

					producer
				},
				onOutcome = { outcome ->
					outcomes.add(outcome)
					outcomeLatch.countDown()
				},
			)

		service.submit(scene(60.0), 4, 4)
		assertTrue(outcomeLatch.await(5, TimeUnit.SECONDS))
		val outcome = outcomes.single()
		assertTrue(outcome is RenderServiceOutcome.Frame)
		assertEquals(4, outcome.frame.width)
		assertNotEquals(callerThread, producer.creationThread)
		assertNotEquals(callerThread, producer.renderThread)
		assertEquals(producer.creationThread, producer.renderThread)
		service.close()
		assertEquals(producer.creationThread, producer.closeThread)
	}

	/**
	 * Rapid normal requests coalesce to the latest pending scene instead of queueing every recomposition.
	 */
	@Test
	fun rapidSubmissionsCoalesceToTheLatestPendingScene() {
		val producer = RecordingProducer()
		val firstRenderStarted = CountDownLatch(1)
		val releaseFirstRender = CountDownLatch(1)
		val frameLatch = CountDownLatch(2)
		val service =
			RenderThreadService(
				createProducer = { producer },
				onOutcome = { outcome ->
					if (outcome is RenderServiceOutcome.Frame) {
						frameLatch.countDown()
					}
				},
			)
		producer.renderStarted = firstRenderStarted
		producer.renderGate = releaseFirstRender
		service.submit(scene(10.0), 2, 2)
		assertTrue(firstRenderStarted.await(5, TimeUnit.SECONDS))
		service.submit(scene(20.0), 2, 2)
		service.submit(scene(30.0), 2, 2)
		service.submit(scene(40.0), 2, 2)
		releaseFirstRender.countDown()
		assertTrue(frameLatch.await(5, TimeUnit.SECONDS))
		service.close()
		assertEquals(listOf(10.0, 40.0), producer.recordedFovs.toList())
		assertEquals(2, producer.renderCount.get())
	}

	/**
	 * A snapshot wait renders on the render thread and returns its frame on the caller thread.
	 */
	@Test
	fun submitAndWaitReturnsTheFrameRenderedOnTheRenderThread() {
		val producer = RecordingProducer()
		val callerThread = Thread.currentThread().name
		val service = RenderThreadService(createProducer = { producer })

		val frame = assertNotNull(service.submitAndWait(scene(75.0), 3, 3, 3000))
		assertEquals(3, frame.width)
		assertEquals(3, frame.height)
		assertNotEquals(callerThread, producer.renderThread)
		service.close()
	}

	/**
	 * A snapshot wait times out gracefully while the render thread is busy, and no GL runs on the caller thread.
	 */
	@Test
	fun submitAndWaitTimesOutGracefullyWhenTheRenderThreadIsBlocked() {
		val producer = RecordingProducer()
		val started = CountDownLatch(1)
		val release = CountDownLatch(1)
		val service = RenderThreadService(createProducer = { producer })
		producer.renderStarted = started
		producer.renderGate = release
		service.submit(scene(50.0), 2, 2)
		assertTrue(started.await(5, TimeUnit.SECONDS))
		val timedOut = service.submitAndWait(scene(51.0), 2, 2, 100)

		assertNull(timedOut)
		release.countDown()
		service.close()
	}

	/**
	 * A missing GL producer reports a failure outcome instead of throwing on any thread.
	 */
	@Test
	fun aMissingProducerReportsFailure() {
		val latch = CountDownLatch(1)
		val outcomes = CopyOnWriteArrayList<RenderServiceOutcome>()
		val service =
			RenderThreadService(
				createProducer = { null },
				onOutcome = { outcome ->
					outcomes.add(outcome)
					latch.countDown()
				},
			)

		service.submit(scene(60.0), 2, 2)
		assertTrue(latch.await(5, TimeUnit.SECONDS))
		assertTrue(outcomes.single() is RenderServiceOutcome.Failure)
		assertNull(service.submitAndWait(scene(61.0), 2, 2, 500))
		service.close()
	}
}