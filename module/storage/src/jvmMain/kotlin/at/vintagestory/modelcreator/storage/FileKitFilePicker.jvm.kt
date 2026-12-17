package at.vintagestory.modelcreator.storage

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker

/**
 * Desktop actual: FileKit's JVM directory picker over the native dialog.
 *
 * @return PlatformFile? The chosen directory, or null if cancelled.
 */
internal actual suspend fun fileKitOpenDirectoryPicker(): PlatformFile? = FileKit.openDirectoryPicker()