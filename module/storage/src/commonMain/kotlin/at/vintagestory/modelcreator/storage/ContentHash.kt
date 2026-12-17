package at.vintagestory.modelcreator.storage

import okio.FileSystem
import okio.HashingSource
import okio.Path
import okio.blackholeSink
import okio.buffer

/**
 * The content hash of the file at [path], streamed rather than loaded into memory because a texture
 * or capture can run to hundreds of megabytes and the watcher hashes it on every settled save.
 *
 * @param FileSystem fileSystem The file system to read through.
 * @param Path path The file.
 * @return String? The SHA-256 digest as lowercase hex, or null when the file cannot be read (missing,
 *   being written, or refused).
 */
fun contentHashOfFile(fileSystem: FileSystem, path: Path): String? =
	runCatching {
		HashingSource.sha256(fileSystem.source(path)).use { hashing ->
			hashing.buffer().use { source -> source.readAll(blackholeSink()) }
			hashing.hash.hex()
		}
	}.getOrNull()