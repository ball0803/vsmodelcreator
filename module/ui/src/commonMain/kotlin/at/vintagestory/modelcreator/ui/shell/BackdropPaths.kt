package at.vintagestory.modelcreator.ui.shell

/**
 * Derives the document backdrop shape sub-path from an absolute shape file path.
 *
 * This mirrors the Java LoadBackdropFile and LoadMountBackdropFile logic: strip the configured
 * shape base path, otherwise strip an `assets/shapes/` marker, normalize separators, and drop every
 * `.json` suffix.
 *
 * @param String filePath The chosen backdrop JSON file path.
 * @param String shapeBasePath The configured shape base directory setting.
 * @return String The document sub-path recorded on the document.
 */
internal fun deriveBackdropShapePath(filePath: String, shapeBasePath: String): String {
	val normalizedPath = filePath.replace('\\', '/')
	val normalizedBase = shapeBasePath.replace('\\', '/').trimEnd('/')
	val withoutBase =
		if (normalizedBase.isNotEmpty() && normalizedBase != "." && normalizedPath.startsWith("$normalizedBase/")) {
			normalizedPath.removePrefix("$normalizedBase/")
		} else {
			normalizedPath
		}
	val shapeMarker = "assets/shapes/"
	val withoutMarker =
		if (withoutBase.contains(shapeMarker)) {
			withoutBase.substringAfter(shapeMarker)
		} else {
			withoutBase
		}

	return withoutMarker.replace(".json", "")
}