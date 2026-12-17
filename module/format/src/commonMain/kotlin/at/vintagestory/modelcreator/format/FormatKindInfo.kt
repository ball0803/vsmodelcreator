package at.vintagestory.modelcreator.format

/**
 * Registration metadata for a known file kind that has no [DocumentCodec].
 *
 * Document codecs already carry their kind; this entry lets the [FormatRegistry] know about
 * non-document kinds such as PNG artwork and the color configuration sidecar, so pickers and
 * filters read every supported kind from one place.
 *
 * @property FileKind kind The registered file kind.
 */
data class FormatKindInfo(
	val kind: FileKind,
)