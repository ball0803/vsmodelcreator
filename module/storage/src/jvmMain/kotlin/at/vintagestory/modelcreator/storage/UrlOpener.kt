package at.vintagestory.modelcreator.storage

import java.awt.Desktop
import java.net.URI

/**
 * Opens a URL in the desktop browser.
 *
 * The Java Url helper used AWT Desktop directly.  This version keeps that path and falls back to
 * the platform's URL handler when AWT reports no desktop browse support.
 */
object UrlOpener {
	/**
	 * Opens a URL in the user's browser, ignoring failures to launch one.
	 *
	 * @param String url The URL to open.
	 */
	fun openUrl(url: String) {
		if (browseWithDesktop(url)) {
			return
		}

		launchSystemBrowser(url)
	}

	/**
	 * Tries to open a URL through AWT Desktop.
	 *
	 * @param String url The URL to open.
	 * @return Boolean True when Desktop accepted the browse request.
	 */
	private fun browseWithDesktop(url: String): Boolean =
		try {
			val desktop = if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null

			if (desktop != null && desktop.isSupported(Desktop.Action.BROWSE)) {
				desktop.browse(URI(url))
				true
			} else {
				false
			}
		} catch (exception: Exception) {
			false
		}

	/**
	 * Launches the platform's URL handler process for a URL.
	 *
	 * @param String url The URL to open.
	 * @return Boolean True when the handler process started.
	 */
	private fun launchSystemBrowser(url: String): Boolean {
		val osName = System.getProperty("os.name").lowercase()
		val command =
			when {
				osName.contains("mac") -> {
					listOf("open", url)
				}

				osName.contains("win") -> {
					listOf("rundll32", "url.dll,FileProtocolHandler", url)
				}

				else -> {
					listOf("xdg-open", url)
				}
			}

		return try {
			ProcessBuilder(command).start()
			true
		} catch (exception: Exception) {
			false
		}
	}
}