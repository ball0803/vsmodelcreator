package at.vintagestory.modelcreator.storage.watchservice

import kotlinx.coroutines.flow.Flow
import okio.Path
import java.io.IOException
import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_DELETE
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.nio.file.StandardWatchEventKinds.OVERFLOW
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The JVM directory watcher backed by [WatchService].
 *
 * A dedicated thread blocks in the watch service until a registered directory changes, then routes
 * each event through [DirectoryEventRouter] to the matching flow subscriptions.
 */
class SimpleDirectoryWatchService : DirectoryWatchService {
	private val watchService: WatchService = FileSystems.getDefault().newWatchService()
	private val router = DirectoryEventRouter()
	private val running = AtomicBoolean(false)
	private val watchKeyToDirectory = ConcurrentHashMap<WatchKey, Path>()
	private val directoryToKey = ConcurrentHashMap<Path, WatchKey>()
	private val registrationLock = Any()

	@Volatile
	private var runnerThread: Thread? = null

	override fun start() {
		if (running.compareAndSet(false, true)) {
			val thread = Thread({ watchLoop() }, "DirectoryWatchService")
			thread.isDaemon = true
			runnerThread = thread
			thread.start()
		}
	}

	override fun stop() {
		running.set(false)

		try {
			watchService.close()
		} catch (exception: IOException) {
			// Closing the watch service is best effort while stopping the watcher.
		}

		val thread = runnerThread

		if (thread != null && thread !== Thread.currentThread()) {
			try {
				thread.join()
			} catch (exception: InterruptedException) {
				Thread.currentThread().interrupt()
			}
		}

		runnerThread = null
	}

	override fun watch(directory: Path, globPatterns: List<String>): Flow<FileChangeEvent> {
		val nioDirectory = directory.toNioPath()

		if (!Files.isDirectory(nioDirectory)) {
			throw IllegalArgumentException("$directory is not a directory.")
		}

		synchronized(registrationLock) {
			if (!directoryToKey.containsKey(directory)) {
				val watchKey = nioDirectory.register(watchService, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE)
				watchKeyToDirectory[watchKey] = directory
				directoryToKey[directory] = watchKey
			}
		}

		return router.watch(directory, globPatterns)
	}

	/**
	 * Consumes watch keys until the service stops or every watched directory is gone.
	 */
	private fun watchLoop() {
		while (running.get()) {
			val watchKey =
				try {
					watchService.take()
				} catch (exception: InterruptedException) {
					Thread.currentThread().interrupt()

					break
				} catch (exception: ClosedWatchServiceException) {
					break
				}
			val directory = watchKeyToDirectory[watchKey]

			if (directory == null) {
				continue
			}

			for (event in watchKey.pollEvents()) {
				if (event.kind() == OVERFLOW) {
					break
				}

				val fileName = event.context().toString()

				when (event.kind()) {
					ENTRY_CREATE -> {
						router.dispatch(directory, FileChangeKind.CREATED, fileName)
					}

					ENTRY_MODIFY -> {
						router.dispatch(directory, FileChangeKind.MODIFIED, fileName)
					}

					ENTRY_DELETE -> {
						router.dispatch(directory, FileChangeKind.DELETED, fileName)
					}
				}
			}

			val keyStillValid = watchKey.reset()

			if (!keyStillValid) {
				watchKeyToDirectory.remove(watchKey)
				directoryToKey.remove(directory)

				if (watchKeyToDirectory.isEmpty()) {
					break
				}
			}
		}

		running.set(false)
	}
}