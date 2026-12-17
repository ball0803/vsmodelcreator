package at.vintagestory.modelcreator.desktop

import okio.FileSystem
import okio.Path
import okio.buffer

/**
 * Formats one crash report entry for the session log.
 *
 * @param String source Where the failure happened, such as startup or the render loop.
 * @param Throwable failure The failure to record.
 * @return String The crash report text.
 */
fun formatCrashReport(source: String, failure: Throwable): String = "=== $source ===\n${failure.stackTraceToString()}\n"

/**
 * Appends one crash report to the session log, creating the log directory when needed.
 *
 * The report is opened in append mode so a crash never discards the earlier session history.
 *
 * @param FileSystem fileSystem The file system holding the session log.
 * @param Path sessionLogFile The session log path.
 * @param String source Where the failure happened.
 * @param Throwable failure The failure to record.
 */
fun appendCrashReport(fileSystem: FileSystem, sessionLogFile: Path, source: String, failure: Throwable) {
	val parentDirectory = sessionLogFile.parent

	if (parentDirectory != null) {
		fileSystem.createDirectories(parentDirectory)
	}

	val sink = fileSystem.appendingSink(sessionLogFile).buffer()

	try {
		sink.writeUtf8(formatCrashReport(source, failure))
	} finally {
		sink.close()
	}
}