package at.vintagestory.modelcreator.interop

/**
 * Options that affect how a document's textures are resolved during ingest.
 *
 * @property String? textureBasePath The texture base directory, or null to keep paths relative.
 * @property String projectType The project kind recorded on imported faces and texture entries, matching the Java normal, backdrop, and mountbackdrop values.
 * @property Function? textureFileExists Probes whether a resolved PNG path exists; when supplied, missing textures move to the missing map instead of loading.
 */
data class IngestOptions(
	val textureBasePath: String? = null,
	val projectType: String = "normal",
	val textureFileExists: ((String) -> Boolean)? = null,
)

/**
 * The result of ingesting a document, carrying the model plus every diagnostic the caller reports.
 *
 * The Java importer showed the collected warnings in one dialog after the load finished, so the
 * diagnostics travel beside the model rather than being printed while the tree is built.
 */
sealed interface IngestResult {
	/** The warnings collected while reading and converting the document. */
	val warnings: List<String>

	/** The unknown JSON keys reported by the codec. */
	val ignoredKeys: List<String>

	/** The animation element names that did not resolve against the element tree. */
	val unresolvedAnimationElements: Set<String>

	/** The converted model, or null when the read or conversion failed. */
	val model: RuntimeModel?

	/** The failure reason, or null when the document was ingested. */
	val failureReason: String?

	/**
	 * A successfully decoded and converted document.
	 *
	 * @property RuntimeModel model The converted runtime model.
	 * @property List<String> warnings The collected warnings.
	 * @property List<String> ignoredKeys The unknown JSON keys.
	 * @property Set<String> unresolvedAnimationElements The unresolved animation element names.
	 */
	data class Ingested(
		override val model: RuntimeModel,
		override val warnings: List<String> = emptyList(),
		override val ignoredKeys: List<String> = emptyList(),
		override val unresolvedAnimationElements: Set<String> = emptySet(),
	) : IngestResult {
		override val failureReason: String? = null
	}

	/**
	 * A document that could not be decoded or converted.
	 *
	 * @property String failureReason The failure reason reported to the caller.
	 * @property List<String> warnings The warnings collected before the failure.
	 * @property List<String> ignoredKeys The unknown JSON keys read before the failure.
	 * @property Set<String> unresolvedAnimationElements The unresolved animation names read before the failure.
	 */
	data class Failed(
		override val failureReason: String,
		override val warnings: List<String> = emptyList(),
		override val ignoredKeys: List<String> = emptyList(),
		override val unresolvedAnimationElements: Set<String> = emptySet(),
	) : IngestResult {
		override val model: RuntimeModel? = null
	}
}