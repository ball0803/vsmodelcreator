package at.vintagestory.modelcreator.desktop

import at.vintagestory.modelcreator.storage.VsmcLog
import at.vintagestory.modelcreator.ui.strings.UiStrings
import okio.FileSystem
import okio.Path
import java.awt.BorderLayout
import java.awt.Button
import java.awt.Dialog
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Label
import java.awt.Panel
import java.awt.TextArea
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

/**
 * Logs uncaught failures through [VsmcLog] to the session log and reports them on stderr and in a
 * modal dialog naming that log file.
 *
 * The session log sink is attached at startup by [attachSessionLog], so a failure lands on disk
 * before the dialog appears and keeps its stack trace.
 *
 * @property AppDirectories appDirectories The resolved application directories.
 * @property FileSystem fileSystem The file system kept for constructor compatibility.
 * @property Path sessionLogPath The session log path named by the crash dialog.
 */
class DesktopCrashHandler(
	private val appDirectories: AppDirectories,
	private val fileSystem: FileSystem,
	private val sessionLogPath: Path = appDirectories.sessionLogFile,
) {
	/**
	 * Installs the default uncaught exception handler for every thread in the process.
	 */
	fun install() {
		Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
			report("Uncaught exception on thread ${thread.name}", failure)
		}
	}

	/**
	 * Logs one failure through [VsmcLog] with its stack trace, prints it to stderr, and shows the
	 * crash dialog naming the session log path.
	 *
	 * @param String source Where the failure happened, such as startup or the render loop.
	 * @param Throwable failure The failure to record and show.
	 */
	fun report(source: String, failure: Throwable) {
		val logFile = sessionLogPath

		try {
			VsmcLog.error(source, failure)
		} catch (logFailure: Throwable) {
			System.err.println("Could not write crash log $logFile: $logFailure")
		}

		System.err.println("$source: $failure")
		System.err.println(failure.stackTraceToString())
		System.err.println("Crash report written to $logFile")
		showCrashDialog(source, failure, logFile)
	}

	/**
	 * Shows a modal native dialog naming the crash log file.
	 *
	 * @param String source Where the failure happened.
	 * @param Throwable failure The failure to show.
	 * @param Path logFile The session log path written for this failure.
	 */
	private fun showCrashDialog(source: String, failure: Throwable, logFile: Path) {
		if (GraphicsEnvironment.isHeadless()) {
			return
		}

		val dialogTask =
			Runnable {
				try {
					val dialog = Dialog(null as Frame?, UiStrings.statusCrashTitle, true)
					val message =
						UiStrings.statusCrashBody(failure.toString()) +
							"\nCrash log: $logFile\nSource: $source"
					val details = TextArea("$message\n\n${failure.stackTraceToString()}", 20, 80, TextArea.SCROLLBARS_BOTH)
					val dismissButton = Button("Close")
					val buttonPanel = Panel()

					details.isEditable = false
					dismissButton.addActionListener { dialog.dispose() }
					buttonPanel.add(dismissButton)
					dialog.layout = BorderLayout()
					dialog.add(Label("Crash log: $logFile"), BorderLayout.NORTH)
					dialog.add(details, BorderLayout.CENTER)
					dialog.add(buttonPanel, BorderLayout.SOUTH)
					dialog.addWindowListener(
						object : WindowAdapter() {
							override fun windowClosing(event: WindowEvent) {
								dialog.dispose()
							}
						},
					)
					dialog.pack()
					dialog.setLocationRelativeTo(null)
					dialog.isVisible = true
				} catch (dialogFailure: Throwable) {
					System.err.println("Crash dialog failed: $dialogFailure")
				}
			}

		try {
			if (EventQueue.isDispatchThread()) {
				dialogTask.run()
			} else {
				EventQueue.invokeAndWait(dialogTask)
			}
		} catch (dialogFailure: Throwable) {
			System.err.println("Crash dialog failed: $dialogFailure")
		}
	}
}