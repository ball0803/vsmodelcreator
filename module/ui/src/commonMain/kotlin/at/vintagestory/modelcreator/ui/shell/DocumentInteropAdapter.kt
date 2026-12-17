package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.ElementGroup
import at.vintagestory.modelcreator.edit.GroupChild
import at.vintagestory.modelcreator.edit.GroupId
import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.VsmcWriteOptions
import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.format.document.DocumentGroup
import at.vintagestory.modelcreator.format.document.DocumentGroupChild
import at.vintagestory.modelcreator.interop.DiscoveredTexture
import at.vintagestory.modelcreator.interop.IngestOptions
import at.vintagestory.modelcreator.interop.IngestResult
import at.vintagestory.modelcreator.interop.RuntimeModel
import at.vintagestory.modelcreator.interop.TextureReconcile
import at.vintagestory.modelcreator.interop.exportModel
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.ui.texture.readPngDimensions
import okio.FileSystem
import okio.Path.Companion.toPath
import at.vintagestory.modelcreator.interop.TextureSize as InteropTextureSize
import at.vintagestory.modelcreator.interop.ingest as ingestDocument

/**
 * The outcome of reading document bytes into an editor document.
 */
sealed interface DocumentLoadResult {
	/** A successfully decoded and converted document. */
	data class Loaded(
		val document: EditorDocument,
		val warnings: List<String> = emptyList(),
		val ignoredKeys: List<String> = emptyList(),
	) : DocumentLoadResult

	/** A document that could not be decoded or converted. */
	data class Failed(val reason: String) : DocumentLoadResult
}

/**
 * The small adapter between :interop's runtime model conversion and the editor's document type.
 *
 * Every ingest and export call goes through this one class, so a change in :interop's API is a local
 * edit here rather than in the shell actions.
 *
 * @property FormatRegistry registry The codec registry used for document encoding.
 * @property FileSystem fileSystem The file system used to probe and decode texture files.
 */
class DocumentInteropAdapter(
	private val registry: FormatRegistry = FormatRegistry.default,
	private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
	/**
	 * Decodes and converts document bytes into the editor's document type.
	 *
	 * @param String fileName The source file name used by the format registry.
	 * @param ByteArray content The encoded document bytes.
	 * @param String? textureBasePath The texture search base path, or null to keep relative paths.
	 * @param String projectType The project kind recorded on imported faces and texture entries.
	 * @param Int noTextureScale The pixel-to-model-unit divisor used for texture size entries.
	 * @param Function? textureFileExists Optional probe for resolved texture files.
	 * @return DocumentLoadResult The loaded document or failure reason.
	 */
	fun ingest(
		fileName: String,
		content: ByteArray,
		textureBasePath: String?,
		projectType: String = "normal",
		noTextureScale: Int = 2,
		textureFileExists: ((String) -> Boolean)? = null,
	): DocumentLoadResult =
		when (
			val result =
				ingestDocument(
					fileName,
					content,
					registry,
					IngestOptions(
						textureBasePath = textureBasePath,
						projectType = projectType,
						textureFileExists = textureFileExists,
					),
				)
		) {
			is IngestResult.Ingested -> {
				val reconciled = reconcileLoadedTextures(result.model, noTextureScale, textureBasePath)

				DocumentLoadResult.Loaded(
					document = toEditorDocument(reconciled, fileName),
					warnings = result.warnings,
					ignoredKeys = result.ignoredKeys,
				)
			}

			is IngestResult.Failed -> {
				DocumentLoadResult.Failed(result.failureReason)
			}
		}

	/**
	 * Encodes an editor document into bytes through the format registry.
	 *
	 * @param String fileName The destination file name used by the codec registry.
	 * @param EditorDocument document The document to encode.
	 * @param Boolean saveDisabledFaces Whether disabled faces are written.
	 * @param String? textureBasePath The texture base directory used to strip unsaved sub-paths.
	 * @return ByteArray The encoded document bytes.
	 */
	fun export(
		fileName: String,
		document: EditorDocument,
		saveDisabledFaces: Boolean,
		textureBasePath: String? = null,
	): ByteArray =
		exportModel(
			fileName = fileName,
			model = toRuntimeModel(document, textureBasePath),
			registry = registry,
			options = VsmcWriteOptions(saveDisabledFaces = saveDisabledFaces),
		)

	/**
	 * Merges an imported document into the current document, matching the Java Import action.
	 *
	 * @param EditorDocument current The document receiving the import.
	 * @param EditorDocument imported The document read from the imported file.
	 * @return EditorDocument The merged document.
	 */
	fun merge(current: EditorDocument, imported: EditorDocument): EditorDocument =
		current.copy(
			rootElements = current.rootElements + imported.rootElements,
			animations = current.animations + imported.animations,
			texturesByCode = current.texturesByCode + imported.texturesByCode,
			textureSizes = current.textureSizes + imported.textureSizes,
			missingTexturesByCode = current.missingTexturesByCode + imported.missingTexturesByCode,
			groups = mergeGroupLayers(current.groups, imported.groups),
		)

	/**
	 * Appends imported group layers, renaming colliding ids and names and rewriting nested references.
	 *
	 * @param List<ElementGroup> current The existing document's group layers.
	 * @param List<ElementGroup> imported The imported document's group layers.
	 * @return List<ElementGroup> The combined group layers.
	 */
	private fun mergeGroupLayers(current: List<ElementGroup>, imported: List<ElementGroup>): List<ElementGroup> {
		if (imported.isEmpty()) {
			return current
		}

		val usedIds = current.map { group -> group.id.value }.toMutableSet()
		val idMapping = LinkedHashMap<GroupId, GroupId>()
		var nextIndex = 1

		for (group in imported) {
			val oldId = group.id

			if (usedIds.add(oldId.value)) {
				idMapping[oldId] = oldId
			} else {
				while ("group-$nextIndex" in usedIds) {
					nextIndex++
				}

				val freshId = GroupId("group-$nextIndex")

				usedIds.add(freshId.value)
				idMapping[oldId] = freshId
			}
		}

		val usedNames = current.map { group -> group.name }.toMutableSet()
		val remapped =
			imported.map { group ->
				val baseName = group.name.trim().ifEmpty { "Group" }
				var uniqueName = baseName
				var suffix = 2

				while (uniqueName in usedNames) {
					uniqueName = "$baseName $suffix"
					suffix++
				}

				usedNames.add(uniqueName)

				group.copy(
					id = idMapping.getValue(group.id),
					name = uniqueName,
					children =
						group.children.map { child ->
							when (child) {
								is GroupChild.ElementRef -> {
									child
								}

								is GroupChild.GroupRef -> {
									GroupChild.GroupRef(idMapping[child.groupId] ?: child.groupId)
								}
							}
						},
				)
			}

		return current + remapped
	}

	/**
	 * Reads PNG headers for resolved texture files and reconciles their pixel dimensions and sizes.
	 *
	 * @param RuntimeModel model The ingested model carrying probed texture entries.
	 * @param Int noTextureScale The pixel-to-model-unit divisor used for size entries.
	 * @param String? textureBasePath The texture base directory used to derive sub-paths.
	 * @return RuntimeModel The model with loaded texture dimensions and size entries.
	 */
	private fun reconcileLoadedTextures(
		model: RuntimeModel,
		noTextureScale: Int,
		textureBasePath: String?,
	): RuntimeModel {
		val discovered = ArrayList<DiscoveredTexture>()

		for ((code, entry) in model.textures) {
			val path = entry.filePath.toPath()

			if (!fileSystem.exists(path)) {
				continue
			}

			val bytes =
				try {
					fileSystem.read(path) { readByteArray() }
				} catch (exception: Exception) {
					null
				}

			if (bytes == null) {
				continue
			}

			val dimensions = readPngDimensions(bytes) ?: continue

			discovered.add(
				DiscoveredTexture(
					code = code.value,
					filePath = entry.filePath,
					pixelWidth = dimensions.width,
					pixelHeight = dimensions.height,
				),
			)
		}

		if (discovered.isEmpty()) {
			return model
		}

		return TextureReconcile.reconcile(model, discovered, noTextureScale, textureBasePath).model
	}

	/**
	 * Derives the current texture sub-paths from the editor document's live texture tables.
	 *
	 * @param EditorDocument document The document whose loaded and missing textures are mapped.
	 * @param String? textureBasePath The texture base directory to strip from loaded file paths.
	 * @return Map<TextureCode, String> The current code to sub-path map.
	 */
	private fun currentTexturePaths(document: EditorDocument, textureBasePath: String?): Map<TextureCode, String> {
		val paths = LinkedHashMap<TextureCode, String>()

		for ((code, entry) in document.texturesByCode) {
			paths[code] = deriveTextureSubPath(entry.filePath, textureBasePath)
		}

		for ((code, missingPath) in document.missingTexturesByCode) {
			paths[code] = missingPath
		}

		return paths
	}

	/**
	 * Derives a document texture sub-path from a file path by stripping a base prefix and suffix.
	 *
	 * @param String filePath The texture file path.
	 * @param String? textureBasePath The texture base directory to strip when present.
	 * @return String The document texture sub-path without the PNG suffix.
	 */
	private fun deriveTextureSubPath(filePath: String, textureBasePath: String?): String {
		val normalized = filePath.replace('\\', '/')
		val normalizedBase = textureBasePath?.replace('\\', '/')?.trimEnd('/')
		val withoutBase =
			if (!normalizedBase.isNullOrEmpty() && normalizedBase != "." && normalized.startsWith("$normalizedBase/")) {
				normalized.removePrefix("$normalizedBase/")
			} else {
				normalized
			}
		val withoutPrefix = withoutBase.removePrefix("./")
		val withoutSuffix = withoutPrefix.removeSuffix(".png")
		val assetMarker = "assets/textures/"

		if (withoutSuffix.contains(assetMarker)) {
			return withoutSuffix.substringAfter(assetMarker)
		}

		return withoutSuffix
	}

	/**
	 * Converts a runtime model into the editor's immutable document representation.
	 *
	 * @param RuntimeModel model The runtime model to convert.
	 * @param String? filePath The source path to record on the document, or null.
	 * @return EditorDocument The editor document.
	 */
	private fun toEditorDocument(model: RuntimeModel, filePath: String?): EditorDocument =
		EditorDocument(
			rootElements = model.elements,
			animations = model.animations,
			texturesByCode = model.textures,
			textureSizes = model.textureSizes.mapValues { entry -> Sized(entry.value.width.toDouble(), entry.value.height.toDouble()) },
			missingTexturesByCode = model.missingTextures,
			textureWidth = model.textureWidth,
			textureHeight = model.textureHeight,
			entityTextureMode = model.editor.entityTextureMode,
			ambientOcclusion = model.ambientOcclusion,
			allAngles = model.editor.allAngles,
			backDropShape = model.editor.backDropShape,
			mountBackDropShape = model.editor.mountBackDropShape,
			filePath = filePath,
			collapsedPaths = model.editor.collapsedPaths,
			needsSaving = false,
			groups = model.editor.groups.toElementGroups(),
		)

	/**
	 * Converts the editor document into the runtime model :interop exports.
	 *
	 * @param EditorDocument document The editor document to convert.
	 * @param String? textureBasePath The texture base directory used for path derivation.
	 * @return RuntimeModel The runtime aggregate.
	 */
	private fun toRuntimeModel(document: EditorDocument, textureBasePath: String?): RuntimeModel =
		RuntimeModel(
			elements = document.rootElements,
			animations = document.animations,
			textures = document.texturesByCode,
			texturePaths = currentTexturePaths(document, textureBasePath),
			missingTextures = document.missingTexturesByCode,
			textureBasePath = textureBasePath,
			textureSizes =
				document.textureSizes.mapValues { entry ->
					InteropTextureSize(
						width = entry.value.width.toInt(),
						height = entry.value.height.toInt(),
					)
				},
			textureWidth = document.textureWidth,
			textureHeight = document.textureHeight,
			editor =
				DocumentEditor(
					backDropShape = document.backDropShape,
					collapsedPaths = document.collapsedPaths,
					allAngles = document.allAngles,
					entityTextureMode = document.entityTextureMode,
					mountBackDropShape = document.mountBackDropShape,
					groups = document.groups.toDocumentGroups(),
				),
			ambientOcclusion = document.ambientOcclusion,
		)

	/**
	 * Converts format group layers into the editor model's group layers.
	 *
	 * @return List<ElementGroup> The editor group layers preserving order, flags, and child references.
	 */
	private fun List<DocumentGroup>.toElementGroups(): List<ElementGroup> =
		map { group ->
			ElementGroup(
				id = GroupId(group.id),
				name = group.name,
				visible = group.visible,
				collapsed = group.collapsed,
				children =
					group.children.map { child ->
						when (child) {
							is DocumentGroupChild.ElementRef -> {
								GroupChild.ElementRef(ElementId(child.elementName))
							}

							is DocumentGroupChild.GroupRef -> {
								GroupChild.GroupRef(GroupId(child.groupId))
							}
						}
					},
			)
		}

	/**
	 * Converts editor group layers into the format document's group layers.
	 *
	 * @return List<DocumentGroup> The document group layers preserving order, flags, and child references.
	 */
	private fun List<ElementGroup>.toDocumentGroups(): List<DocumentGroup> =
		map { group ->
			DocumentGroup(
				id = group.id.value,
				name = group.name,
				visible = group.visible,
				collapsed = group.collapsed,
				children =
					group.children.map { child ->
						when (child) {
							is GroupChild.ElementRef -> {
								DocumentGroupChild.ElementRef(child.elementId.value)
							}

							is GroupChild.GroupRef -> {
								DocumentGroupChild.GroupRef(child.groupId.value)
							}
						}
					},
			)
		}
}