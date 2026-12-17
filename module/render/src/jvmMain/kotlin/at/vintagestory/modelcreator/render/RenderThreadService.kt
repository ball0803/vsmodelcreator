package at.vintagestory.modelcreator.render

/**
 * The outcome of one asynchronous viewport render request.
 */
sealed interface RenderServiceOutcome {
	/**
	 * One successfully rendered frame.
	 *
	 * @property RenderFrame frame The top-left-origin RGBA frame.
	 */
	data class Frame(val frame: RenderFrame) : RenderServiceOutcome

	/**
	 * One failed render request.
	 *
	 * @property Throwable error The failure raised on the render thread.
	 */
	data class Failure(val error: Throwable) : RenderServiceOutcome
}

/**
 * Owns the OpenGL frame producer on a dedicated daemon render thread.
 *
 * The producer is created, rendered through, and closed only on the worker thread, keeping every GLFW and
 * OpenGL call off the Compose/AWT thread where Skia's own context is current.  Normal frame requests
 * coalesce to the latest pending scene so rapid recompositions and playback cannot queue unbounded work,
 * while a synchronous snapshot request gets its own slot and waits on the render thread for a bounded
 * time.  Closing stops the worker and runs the producer's close on that same thread.
 *
 * @param Function createProducer Creates the frame producer on the render thread, or returns null when no GL context is available.
 * @param Function onOutcome Receives every normal render request's frame or failure; callbacks run on the render thread.
 * @param String threadName The worker thread's name.
 */
class RenderThreadService(
	private val createProducer: () -> FrameProducer?,
	private val onOutcome: (RenderServiceOutcome) -> Unit = {},
	threadName: String = "vsmc-viewport-render",
) : AutoCloseable {
	private val lock = Object()
	private var pendingNormal: NormalRequest? = null
	private var pendingGrab: GrabRequest? = null
	private var closed = false
	private var producer: FrameProducer? = null
	private var startupFailure: Throwable? = null
	private val workerThread: Thread =
		Thread({ runWorker() }, threadName).apply {
			isDaemon = true
			start()
		}

	/**
	 * Submits the latest scene to render, replacing any earlier pending normal request.
	 *
	 * @param ViewportScene scene The immutable scene built on the caller thread.
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 */
	fun submit(scene: ViewportScene, width: Int, height: Int) {
		if (width <= 0 || height <= 0) {
			return
		}

		synchronized(lock) {
			if (closed) {
				return
			}

			pendingNormal = NormalRequest(scene, width, height)
			lock.notifyAll()
		}
	}

	/**
	 * Renders a snapshot request on the render thread and waits for its frame up to a timeout.
	 *
	 * Used by screenshot and animation export commands that need pixels synchronously; no GL call touches
	 * the calling thread.  Returns null when the request times out, the service is closed, or no GL
	 * producer exists.
	 *
	 * @param ViewportScene scene The immutable scene to render.
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @param Long timeoutMillis The maximum time to wait for the frame.
	 * @return RenderFrame? The rendered snapshot frame, or null when unavailable.
	 */
	fun submitAndWait(
		scene: ViewportScene,
		width: Int,
		height: Int,
		timeoutMillis: Long = DEFAULT_GRAB_TIMEOUT_MILLIS,
	): RenderFrame? {
		if (width <= 0 || height <= 0 || timeoutMillis <= 0L) {
			return null
		}

		synchronized(lock) {
			if (closed) {
				return null
			}

			val request = GrabRequest(scene, width, height)

			pendingGrab?.let { previous ->
				previous.result = null
				previous.completed = true
			}
			pendingGrab = request
			lock.notifyAll()

			val deadlineNanos = System.nanoTime() + timeoutMillis * 1_000_000L

			while (!request.completed && !closed) {
				val remainingNanos = deadlineNanos - System.nanoTime()

				if (remainingNanos <= 0L) {
					break
				}

				val waitMillis = remainingNanos / 1_000_000L
				val waitNanos = (remainingNanos % 1_000_000L).toInt()

				try {
					lock.wait(waitMillis, waitNanos)
				} catch (_: InterruptedException) {
					Thread.currentThread().interrupt()

					break
				}
			}

			if (pendingGrab === request) {
				pendingGrab = null
			}

			return if (request.completed) request.result else null
		}
	}

	/**
	 * Stops the render thread, drops pending requests, and closes the producer on the render thread.
	 */
	override fun close() {
		val threadToJoin: Thread

		synchronized(lock) {
			if (closed) {
				return
			}

			closed = true
			pendingNormal = null
			pendingGrab?.let { request ->
				request.result = null
				request.completed = true
			}
			pendingGrab = null
			lock.notifyAll()
			threadToJoin = workerThread
		}

		if (Thread.currentThread() !== threadToJoin) {
			try {
				threadToJoin.join(CLOSE_JOIN_TIMEOUT_MILLIS)
			} catch (_: InterruptedException) {
				Thread.currentThread().interrupt()
			}
		}
	}

	/**
	 * The render thread's main loop: creates the producer, renders the next pending request, and closes
	 * the producer when shutting down.
	 */
	private fun runWorker() {
		var localProducer: FrameProducer? = null

		try {
			localProducer =
				try {
					createProducer()
				} catch (error: Throwable) {
					synchronized(lock) {
						startupFailure = error
					}

					null
				}

			synchronized(lock) {
				producer = localProducer

				if (localProducer == null && startupFailure == null) {
					startupFailure = IllegalStateException("No OpenGL context is available")
				}

				lock.notifyAll()
			}

			while (true) {
				val work: Any? =
					synchronized(lock) {
						while (!closed && pendingGrab == null && pendingNormal == null) {
							try {
								lock.wait()
							} catch (_: InterruptedException) {
								Thread.currentThread().interrupt()
							}
						}

						if (closed) {
							null
						} else {
							val grab = pendingGrab

							if (grab != null) {
								pendingGrab = null

								grab
							} else {
								val normal = pendingNormal

								pendingNormal = null

								normal
							}
						}
					}

				if (work == null) {
					break
				}

				when (work) {
					is GrabRequest -> {
						performGrab(work)
					}

					is NormalRequest -> {
						performNormal(work)
					}
				}
			}
		} finally {
			val producerToClose: FrameProducer?

			synchronized(lock) {
				producerToClose = producer ?: localProducer
				producer = null
				pendingNormal = null
				pendingGrab?.let { request ->
					request.result = null
					request.completed = true
				}
				pendingGrab = null
				lock.notifyAll()
			}

			try {
				producerToClose?.close()
			} catch (_: Throwable) {
				// Shutdown must still finish even when driver teardown reports an error.
			}
		}
	}

	/**
	 * Renders one normal request and publishes its outcome when the service is still open.
	 *
	 * @param NormalRequest request The request to render.
	 */
	private fun performNormal(request: NormalRequest) {
		val activeProducer: FrameProducer?
		val failure: Throwable?

		synchronized(lock) {
			activeProducer = producer
			failure = startupFailure
		}

		val outcome =
			if (activeProducer == null) {
				RenderServiceOutcome.Failure(failure ?: IllegalStateException("No OpenGL context is available"))
			} else {
				try {
					RenderServiceOutcome.Frame(activeProducer.render(request.scene, request.width, request.height))
				} catch (error: Throwable) {
					RenderServiceOutcome.Failure(error)
				}
			}
		val stillOpen =
			synchronized(lock) {
				!closed
			}

		if (stillOpen) {
			onOutcome(outcome)
		}
	}

	/**
	 * Renders one snapshot request and hands its frame to the waiting caller.
	 *
	 * @param GrabRequest request The snapshot request to render.
	 */
	private fun performGrab(request: GrabRequest) {
		val activeProducer: FrameProducer?

		synchronized(lock) {
			activeProducer = producer
		}

		val frame =
			if (activeProducer == null) {
				null
			} else {
				try {
					activeProducer.render(request.scene, request.width, request.height)
				} catch (_: Throwable) {
					null
				}
			}

		synchronized(lock) {
			request.result = frame
			request.completed = true
			lock.notifyAll()
		}
	}

	/**
	 * One queued normal render request, of which only the latest is kept.
	 *
	 * @property ViewportScene scene The immutable scene to render.
	 * @property Int width The viewport width in pixels.
	 * @property Int height The viewport height in pixels.
	 */
	private class NormalRequest(val scene: ViewportScene, val width: Int, val height: Int)

	/**
	 * One synchronous snapshot request whose caller waits under the service lock.
	 *
	 * @property ViewportScene scene The immutable scene to render.
	 * @property Int width The viewport width in pixels.
	 * @property Int height The viewport height in pixels.
	 * @property RenderFrame? result The rendered frame, or null on failure.
	 * @property Boolean completed Whether the render thread finished the request.
	 */
	private class GrabRequest(val scene: ViewportScene, val width: Int, val height: Int) {
		var result: RenderFrame? = null
		var completed: Boolean = false
	}

	companion object {
		/** The bounded wait for a synchronous snapshot render. */
		const val DEFAULT_GRAB_TIMEOUT_MILLIS: Long = 5000L

		/** The bounded join wait when the owner disposes the service. */
		private const val CLOSE_JOIN_TIMEOUT_MILLIS: Long = 2000L
	}
}