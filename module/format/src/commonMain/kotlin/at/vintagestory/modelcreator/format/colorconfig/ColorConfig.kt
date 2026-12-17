package at.vintagestory.modelcreator.format.colorconfig

/**
 * The element tree color sidecar decoded from a JSON color configuration file.
 *
 * Each key is the lowercased element name the Java implementation stored in
 * `ElementTreeCellRenderer.colorConfig`, and each value is a packed 0xAARRGGBB color.  The alpha
 * channel is always 0xFF because Java's `Color.decode` has no alpha syntax and constructs opaque
 * colors.
 *
 * @property Map<String, Int> colors The decoded colors keyed by lowercased element name.
 * @property List<String> warnings Syntax problems and invalid entries skipped while decoding.
 */
data class ColorConfig(
	val colors: Map<String, Int> = emptyMap(),
	val warnings: List<String> = emptyList(),
)