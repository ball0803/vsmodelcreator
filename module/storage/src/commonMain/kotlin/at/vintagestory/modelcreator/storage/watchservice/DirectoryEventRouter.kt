package at.vintagestory.modelcreator.storage.watchservice

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okio.Path

/**
 * Routes observed directory events to the matching coroutine flow subscriptions.
 *
 * The JVM watch service only translates the platform's watch events and calls [dispatch]; pattern
 * matching and fan-out stay platform-neutral so they can be tested with an in-memory channel.
 */
class DirectoryEventRouter {
	private val lock = SynchronizedObject()
	private val registrations = mutableMapOf<Path, MutableList<Registration>>()

	/**
	 * Registers a directory subscription and returns its event flow.
	 *
	 * @param Path directory The watched directory.
	 * @param List<String> globPatterns File name glob patterns; an empty list matches every file.
	 * @return Flow<FileChangeEvent> The events matching this subscription.
	 */
	fun watch(directory: Path, globPatterns: List<String> = emptyList()): Flow<FileChangeEvent> {
		val patterns =
			if (globPatterns.isEmpty()) {
				listOf(GlobPattern("*"))
			} else {
				globPatterns.map { pattern -> GlobPattern(pattern) }
			}
		val channel = Channel<FileChangeEvent>(Channel.UNLIMITED)
		val registration = Registration(patterns, channel)

		synchronized(lock) {
			val directoryRegistrations = registrations.getOrPut(directory) { mutableListOf() }
			directoryRegistrations.add(registration)
		}

		return flow {
			try {
				for (event in channel) {
					emit(event)
				}
			} finally {
				synchronized(lock) {
					val directoryRegistrations = registrations[directory]
					directoryRegistrations?.remove(registration)

					if (directoryRegistrations != null && directoryRegistrations.isEmpty()) {
						registrations.remove(directory)
					}
				}

				channel.cancel()
			}
		}
	}

	/**
	 * Delivers one change to every matching subscription.
	 *
	 * @param Path directory The directory the event belongs to.
	 * @param FileChangeKind kind The kind of change.
	 * @param String fileName The changed file's name.
	 * @return List<FileChangeEvent> The events that matched at least one subscription.
	 */
	fun dispatch(directory: Path, kind: FileChangeKind, fileName: String): List<FileChangeEvent> {
		val matchedEvents = mutableListOf<FileChangeEvent>()

		synchronized(lock) {
			val directoryRegistrations = registrations[directory]?.toList().orEmpty()

			for (registration in directoryRegistrations) {
				val matches = registration.patterns.any { pattern -> pattern.matches(fileName) }

				if (matches) {
					val event = FileChangeEvent(directory, fileName, kind)
					registration.channel.trySend(event)
					matchedEvents.add(event)
				}
			}
		}

		return matchedEvents
	}

	private class Registration(
		val patterns: List<GlobPattern>,
		val channel: Channel<FileChangeEvent>,
	)
}