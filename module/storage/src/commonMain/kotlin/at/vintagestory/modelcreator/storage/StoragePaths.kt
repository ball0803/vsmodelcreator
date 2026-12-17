package at.vintagestory.modelcreator.storage

import okio.Path
import okio.Path.Companion.toPath

/**
 * Resolves and relativizes paths stored against a storage base directory.
 *
 * Persisted paths are always relative to the base directory; absolute paths and paths escaping the
 * base are rejected rather than silently resolved outside it.
 */
object StoragePaths {
	/**
	 * Resolves a persisted relative path under a base directory.
	 *
	 * @param Path baseDirectory The storage base directory.
	 * @param String relativePath The persisted path, which must stay under the base directory.
	 * @return Path The resolved path under the base directory.
	 */
	fun resolve(baseDirectory: Path, relativePath: String): Path {
		val parsedPath = relativePath.toPath(normalize = true)

		require(!parsedPath.isAbsolute) {
			"Persisted path '$relativePath' must be relative to '$baseDirectory'."
		}

		val normalizedBase = baseDirectory.normalized()
		val resolvedPath = normalizedBase.resolve(parsedPath).normalized()
		val baseSegments = normalizedBase.segments
		val resolvedSegments = resolvedPath.segments

		require(
			normalizedBase.isAbsolute == resolvedPath.isAbsolute &&
				resolvedSegments.size >= baseSegments.size &&
				resolvedSegments.take(baseSegments.size) == baseSegments,
		) {
			"Persisted path '$relativePath' escapes base directory '$baseDirectory'."
		}

		return resolvedPath
	}

	/**
	 * Produces the persisted relative path for a target under a base directory.
	 *
	 * @param Path baseDirectory The storage base directory.
	 * @param Path target The target path under the base directory.
	 * @return String The relative path using forward slashes.
	 */
	fun relativize(baseDirectory: Path, target: Path): String {
		val normalizedBase = baseDirectory.normalized()
		val normalizedTarget = target.normalized()
		val baseSegments = normalizedBase.segments
		val targetSegments = normalizedTarget.segments

		require(
			normalizedBase.isAbsolute == normalizedTarget.isAbsolute &&
				targetSegments.size >= baseSegments.size &&
				targetSegments.take(baseSegments.size) == baseSegments,
		) {
			"Path '$target' is not under base directory '$baseDirectory'."
		}

		val relativeSegments = targetSegments.drop(baseSegments.size)

		if (relativeSegments.isEmpty()) {
			return "."
		}

		return relativeSegments.joinToString("/")
	}
}