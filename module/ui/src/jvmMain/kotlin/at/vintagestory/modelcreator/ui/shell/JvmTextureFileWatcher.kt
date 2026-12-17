package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.storage.watchservice.FileChangeKind
import at.vintagestory.modelcreator.storage.watchservice.SimpleDirectoryWatchService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okio.Path
import okio.Path.Companion.toPath
import java.awt.EventQueue

/**
 * The JVM texture file watcher over the storage directory watch service.
 *
 * Every watched file's parent directory is registered once, and matching modification events are
 * dispatched to the callback on the AWT event queue so shell state mutations stay on one thread.
 */
class JvmTextureFileWatcher : TextureFileWatcher {
	private var service: SimpleDirectoryWatchService? = null
	private var scope: CoroutineScope? = null
	private val jobs = mutableListOf<Job>()

	override fun start(filePaths: List<String>, onChanged: (String) -> Unit) {
		stop()

		val grouped =
			filePaths
				.mapNotNull { pathString ->
					val path = pathString.toPath()
					val parent = path.parent ?: return@mapNotNull null

					parent to path.name
				}.groupBy({ entry -> entry.first }, { entry -> entry.second })

		if (grouped.isEmpty()) {
			return
		}

		val watchService =
			try {
				SimpleDirectoryWatchService()
			} catch (exception: Exception) {
				System.err.println("Unable to create texture watcher: $exception")

				return
			}
		val watchScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
		var activeWatches = 0

		try {
			watchService.start()

			for ((directory, fileNames) in grouped) {
				val fileNameSet = fileNames.toSet()

				try {
					val flow = watchService.watch(directory, listOf("*"))

					jobs +=
						watchScope.launch {
							flow.collect { event ->
								if (event.kind != FileChangeKind.MODIFIED || event.fileName !in fileNameSet) {
									return@collect
								}

								val changedPath: Path = directory / event.fileName
								val changedString = changedPath.toString()

								try {
									EventQueue.invokeLater { onChanged(changedString) }
								} catch (exception: Exception) {
									onChanged(changedString)
								}
							}
						}
					activeWatches++
				} catch (exception: Exception) {
					System.err.println("Unable to watch texture directory $directory: $exception")
				}
			}
		} catch (exception: Exception) {
			System.err.println("Unable to start texture watcher: $exception")
		}

		if (activeWatches == 0) {
			watchScope.cancel()
			watchService.stop()

			return
		}

		service = watchService
		scope = watchScope
	}

	override fun stop() {
		val activeJobs = jobs.toList()

		jobs.clear()
		activeJobs.forEach { job -> job.cancel() }
		scope?.cancel()
		scope = null
		service?.stop()
		service = null
	}
}