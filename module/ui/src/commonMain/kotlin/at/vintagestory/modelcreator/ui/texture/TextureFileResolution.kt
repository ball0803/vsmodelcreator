package at.vintagestory.modelcreator.ui.texture

import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Resolves a document texture sub-path against the configured texture base directory.
 *
 * The probe order matches the viewport loader: an existing absolute path wins, then the path under
 * the base directory, then the same path with a `.png` suffix appended.
 *
 * @param String filePath The texture path stored on the document entry.
 * @param String basePath The texture base directory setting.
 * @param FileSystem fileSystem The file system used for existence checks.
 * @return String? The readable texture file path, or null when none of the candidates exists.
 */
internal fun resolveTextureImagePath(
	filePath: String,
	basePath: String,
	fileSystem: FileSystem,
): String? {
	if (filePath.isBlank()) {
		return null
	}

	val candidate = filePath.toPath()

	if (candidate.isAbsolute && fileSystem.exists(candidate)) {
		return candidate.toString()
	}

	val base = if (basePath.isBlank()) null else basePath.toPath()
	val fromBase =
		if (candidate.isAbsolute) {
			candidate
		} else if (base != null) {
			base / filePath
		} else {
			candidate
		}

	if (fileSystem.exists(fromBase)) {
		return fromBase.toString()
	}

	if (filePath.endsWith(".png", ignoreCase = true)) {
		return null
	}

	val parent = fromBase.parent
	val withPng =
		if (parent != null) {
			parent / (fromBase.name + ".png")
		} else {
			(fromBase.name + ".png").toPath()
		}

	if (fileSystem.exists(withPng)) {
		return withPng.toString()
	}

	return null
}