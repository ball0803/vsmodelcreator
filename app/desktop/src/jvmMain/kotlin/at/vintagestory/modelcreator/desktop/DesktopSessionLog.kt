package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.AppStorage
import at.vintagestory.modelcreator.storage.SessionLogFile
import at.vintagestory.modelcreator.storage.VsmcLog
import okio.FileSystem
import okio.Path
import java.io.IOException
import kotlin.time.Clock

/** The logs directory name under the data directory. */
private const val LOG_DIRECTORY_NAME = "logs"

/**
 * Starts this session's log file under the data directory and routes every [VsmcLog] line into it
 * for the rest of the process.  The file is locked for the session, so another session's pruning
 * leaves it alone on every OS.
 *
 * @param AppStorage storage The app's directories.
 * @return SessionLogFile? The open session log, or null when it could not be created.
 */
internal fun attachSessionLog(storage: AppStorage): SessionLogFile? =
	try {
		SessionLogFile.open(
			FileSystem.SYSTEM,
			logDirectoryOf(storage),
			Clock.System.now(),
			locks = FileChannelSessionLogLocks,
		).also { sessionLog -> VsmcLog.addSink(sessionLog) }
	} catch (failure: IOException) {
		VsmcLog.warn("no session log this time: ${failure.message}")

		null
	}

/**
 * The folder the session logs are written to, under the app's data directory.
 *
 * @param AppStorage storage The app's directories.
 * @return Path The logs folder.
 */
internal fun logDirectoryOf(storage: AppStorage): Path = storage.dataDirectory / LOG_DIRECTORY_NAME