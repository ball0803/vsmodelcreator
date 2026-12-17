package at.vintagestory.modelcreator.storage

import io.github.vinceglb.filekit.PlatformFile

/**
 * Rebuilds a [PlatformFile] from a path string previously stored from `PlatformFile.absolutePath()`.
 * FileKit's `PlatformFile(path)` constructors are platform-specific and not visible from shared code,
 * so this seam lives in the platform source set.
 *
 * @param String path The stored path.
 * @return PlatformFile The reconstructed file handle.
 */
expect fun platformFileFromSavedPath(path: String): PlatformFile

/**
 * Writes [bytes] as this file's complete contents, never leaving a half-written file where that can be
 * avoided.
 *
 * A real path takes the temporary-then-atomic-move route through [writeReplacing], so the file on disk
 * is either the old one or the new one.  A platform with virtual content URIs that cannot be renamed
 * over may write in place instead once the bytes are complete.
 *
 * @param ByteArray bytes The complete contents.
 * @throws IOException When the write fails; the caller reports it and marks nothing saved.
 */
expect suspend fun PlatformFile.writeReplacing(bytes: ByteArray)