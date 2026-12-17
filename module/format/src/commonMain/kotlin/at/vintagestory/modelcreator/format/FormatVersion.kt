package at.vintagestory.modelcreator.format

/**
 * A probed format version, the common face over each codec's own version type.
 *
 * Codecs expose version probes through this marker so callers can describe support without knowing
 * the concrete version type of one document format.
 */
interface FormatVersion {
	/** Short human-readable token naming the version, such as `"vsmc-json"`. */
	val label: String

	/**
	 * Returns a human-readable support summary for this version.
	 *
	 * @return String The summary sentence.
	 */
	fun describe(): String
}