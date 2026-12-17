package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.format.image.JvmPngCodec
import at.vintagestory.modelcreator.format.image.UvMapExporter
import at.vintagestory.modelcreator.format.image.UvMapLayout
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.settings.jvmDefaultSettingsPath
import at.vintagestory.modelcreator.settings.migrateLegacyJvmSettingsFile
import at.vintagestory.modelcreator.storage.UrlOpener
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/**
 * Creates the desktop settings store backed by the default settings JSON path.
 *
 * @return SettingsStore The unloaded desktop settings store.
 */
actual fun createDefaultSettingsStore(): SettingsStore {
	migrateLegacyJvmSettingsFile()

	return SettingsStore(FileSystem.SYSTEM, jvmDefaultSettingsPath())
}

/**
 * Returns the JVM temporary directory subfolder used to stage upload screenshots.
 *
 * @return Path The staging directory path under the system temporary directory.
 */
actual fun defaultScreenshotsDirectoryPath(): Path {
	val temporaryDirectory = System.getProperty("java.io.tmpdir") ?: "."

	return temporaryDirectory.toPath() / "vsmodelcreator"
}

/**
 * Creates the desktop clipboard writer backed by the AWT system clipboard.
 *
 * @return ClipboardWriter The desktop clipboard boundary.
 */
actual fun createDefaultClipboardWriter(): ClipboardWriter =
	ClipboardWriter { text ->
		try {
			Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
		} catch (exception: Exception) {
			System.err.println("Clipboard write failed: $exception")
		}
	}

/**
 * Creates the desktop texture file watcher backed by the storage directory watch service.
 *
 * @return TextureFileWatcher The desktop texture file watcher.
 */
actual fun createDefaultTextureFileWatcher(): TextureFileWatcher = JvmTextureFileWatcher()

/**
 * Creates the desktop URL launcher backed by the storage URL opener.
 *
 * @return UrlLauncher The desktop launcher.
 */
actual fun createDefaultUrlLauncher(): UrlLauncher = UrlLauncher { url -> UrlOpener.openUrl(url) }

/**
 * Encodes a UV map layout through the JVM PNG codec.
 *
 * @param UvMapLayout layout The layout to render and encode.
 * @return ByteArray The encoded PNG bytes.
 */
actual fun encodeUvMapPng(layout: UvMapLayout): ByteArray = UvMapExporter(JvmPngCodec()).encode(layout)