package at.vintagestory.modelcreator.storage.watchservice

import kotlinx.coroutines.flow.Flow
import okio.Path

/**
 * The kind of change observed on a watched file.
 */
enum class FileChangeKind {
	CREATED,
	MODIFIED,
	DELETED,
}

/**
 * One file system change observed in a watched directory.
 *
 * @property Path directory The watched directory.
 * @property String fileName The changed file's name relative to the directory.
 * @property FileChangeKind kind The kind of change.
 */
data class FileChangeEvent(
	val directory: Path,
	val fileName: String,
	val kind: FileChangeKind,
)

/**
 * Monitors directories and emits file changes as a coroutine flow.
 */
interface DirectoryWatchService {
	/**
	 * Starts processing file system events.
	 */
	fun start()

	/**
	 * Stops processing and releases the watch service.
	 */
	fun stop()

	/**
	 * Watches a directory for files matching glob patterns.
	 *
	 * @param Path directory The directory to watch.
	 * @param List<String> globPatterns File name glob patterns; an empty list matches every file.
	 * @return Flow<FileChangeEvent> The matching changes in arrival order.
	 */
	fun watch(directory: Path, globPatterns: List<String> = emptyList()): Flow<FileChangeEvent>
}