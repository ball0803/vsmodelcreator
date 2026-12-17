package at.vintagestory.modelcreator.format.tools

import at.vintagestory.modelcreator.format.DocumentReadResult
import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.format.document.ActivityStoppedHandling
import at.vintagestory.modelcreator.format.document.AnimationEndHandling
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentAttachmentPoint
import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentTextureSize
import at.vintagestory.modelcreator.format.document.DocumentUvPoint
import at.vintagestory.modelcreator.format.document.DocumentUvRect
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.format.image.JvmPngCodec
import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.testkit.skipTest
import java.io.File
import kotlin.test.Test

/**
 * Generates the synthetic corpus document and its PNG textures on request.
 *
 * Run with `-Dvsmc.generateCorpus=true`; without the flag the test skips, so an ordinary run never
 * writes into the gitignored corpus.  The generator is additive and deterministic: an existing
 * reference document is decoded first and every previously written element, animation, and texture
 * mapping stays in the output, while new generated entries are appended.  Textures already on disk are
 * left untouched, so a regeneration never deletes another sample's files.
 */
class CorpusGeneratorTest {
	/**
	 * Writes the merged reference document and any missing generated textures.
	 */
	@Test
	fun generateCorpus() {
		if (System.getProperty("vsmc.generateCorpus") != "true") {
			skipTest("-Dvsmc.generateCorpus=true not given, so nothing is generated")
		}

		val repositoryRoot = repositoryRoot()
		val corpusDirectory = File(repositoryRoot, "test/corpus")
		val modelsDirectory = File(corpusDirectory, "models")
		val texturesDirectory = File(corpusDirectory, "textures")

		modelsDirectory.mkdirs()
		texturesDirectory.mkdirs()

		val referenceFile = File(modelsDirectory, "reference.json")
		val registry = FormatRegistry.default
		val generatedDocument = syntheticDocument()
		val document = mergeWithExisting(referenceFile, generatedDocument, registry)
		val encoded = registry.encode(referenceFile.name, document)
		val roundTripped = registry.decode(referenceFile.name, encoded)

		if (roundTripped !is DocumentReadResult.Decoded) {
			error("the generated corpus document does not decode: $roundTripped")
		}

		require(roundTripped.document == document) {
			"the generated corpus document changed through a decode and encode"
		}

		referenceFile.writeBytes(encoded)
		writeTextures(texturesDirectory, document)
	}

	/**
	 * Merges the synthetic document over an existing reference document when one is already present.
	 */
	private fun mergeWithExisting(
		referenceFile: File,
		generated: VsmcDocument,
		registry: FormatRegistry,
	): VsmcDocument {
		if (!referenceFile.isFile) {
			return generated
		}

		val existingResult = registry.decode(referenceFile.name, referenceFile.readBytes())

		if (existingResult !is DocumentReadResult.Decoded) {
			error("the existing corpus document ${referenceFile.path} does not decode: $existingResult")
		}

		return mergeDocuments(existingResult.document, generated)
	}

	/**
	 * Keeps every existing document field and adds generated entries whose names are new.
	 */
	private fun mergeDocuments(existing: VsmcDocument, generated: VsmcDocument): VsmcDocument =
		existing.copy(
			textureSizes = generated.textureSizes + existing.textureSizes,
			textures = generated.textures + existing.textures,
			elements = mergeElements(existing.elements, generated.elements),
			animations = mergeAnimations(existing.animations, generated.animations),
		)

	/**
	 * Merges element trees by name, recursively preserving existing fields and adding missing entries.
	 */
	private fun mergeElements(
		existingElements: List<DocumentElement>,
		generatedElements: List<DocumentElement>,
	): List<DocumentElement> {
		val generatedByName = generatedElements.associateBy { element -> element.name }
		val existingNames = existingElements.map { element -> element.name }.toSet()
		val mergedExisting =
			existingElements.map { existingElement ->
				val generatedElement = generatedByName[existingElement.name]

				if (generatedElement == null) {
					existingElement
				} else {
					existingElement.copy(
						faces = generatedElement.faces + existingElement.faces,
						children = mergeElements(existingElement.children, generatedElement.children),
						attachmentPoints = mergeAttachmentPoints(existingElement.attachmentPoints, generatedElement.attachmentPoints),
					)
				}
			}

		return mergedExisting + generatedElements.filter { element -> element.name !in existingNames }
	}

	/**
	 * Keeps existing attachment points and appends generated codes that are not already present.
	 */
	private fun mergeAttachmentPoints(
		existingPoints: List<DocumentAttachmentPoint>,
		generatedPoints: List<DocumentAttachmentPoint>,
	): List<DocumentAttachmentPoint> {
		val existingCodes = existingPoints.map { point -> point.code }.toSet()

		return existingPoints + generatedPoints.filter { point -> point.code !in existingCodes }
	}

	/**
	 * Keeps existing animations and appends generated animations with new names.
	 */
	private fun mergeAnimations(
		existingAnimations: List<DocumentAnimation>,
		generatedAnimations: List<DocumentAnimation>,
	): List<DocumentAnimation> {
		val existingNames = existingAnimations.map { animation -> animation.name }.toSet()

		return existingAnimations + generatedAnimations.filter { animation -> animation.name !in existingNames }
	}

	/**
	 * Writes one deterministic PNG for every texture code whose file is not already on disk.
	 */
	private fun writeTextures(texturesDirectory: File, document: VsmcDocument) {
		val pngCodec = JvmPngCodec()

		for ((textureIndex, textureCode) in document.textures.keys.sorted().withIndex()) {
			val textureFile = File(texturesDirectory, "$textureCode.png")

			if (textureFile.exists()) {
				continue
			}

			val textureSize =
				document.textureSizes[textureCode]
					?: DocumentTextureSize(document.textureWidth, document.textureHeight)
			val image = textureImage(maxOf(textureSize.width, 1), maxOf(textureSize.height, 1), textureIndex)

			textureFile.writeBytes(pngCodec.encode(image))
		}
	}

	/**
	 * Builds a deterministic packed ARGB image whose pixel values vary with position and seed.
	 */
	private fun textureImage(width: Int, height: Int, seed: Int): RasterImage {
		val pixels =
			IntArray(width * height) { pixelIndex ->
				val column = pixelIndex % width
				val row = pixelIndex / width
				val red = (column * 16 + seed * 7) and 0xFF
				val green = (row * 16 + seed * 11) and 0xFF
				val blue = ((column + row) * 8 + seed * 13) and 0xFF
				val alpha = 0xFF

				(alpha shl 24) or (red shl 16) or (green shl 8) or blue
			}

		return RasterImage(width, height, pixels)
	}

	/**
	 * Locates the repository root by walking up for settings.gradle.kts.
	 */
	private fun repositoryRoot(): File {
		var candidate: File? = File(".").absoluteFile

		while (candidate != null) {
			if (File(candidate, "settings.gradle.kts").isFile) {
				return candidate
			}

			candidate = candidate.parentFile
		}

		error("no settings.gradle.kts above ${File(".").absolutePath}; cannot locate the repository root")
	}

	/**
	 * Builds a synthetic document covering every field the format carries.
	 */
	private fun syntheticDocument(): VsmcDocument =
		VsmcDocument(
			editor =
				DocumentEditor(
					backDropShape = "entity/player/player",
					collapsedPaths = "Body/Head;Body/Arm",
					allAngles = true,
					entityTextureMode = true,
				),
			textureWidth = 32,
			textureHeight = 64,
			textureSizes =
				mapOf(
					"skin" to DocumentTextureSize(64, 32),
					"hat" to DocumentTextureSize(32, 16),
				),
			textures =
				mapOf(
					"skin" to "entity/player/skin",
					"hat" to "entity/player/hat",
				),
			elements =
				listOf(
					DocumentElement(
						name = "Body",
						stepParentName = "Root",
						from = DocumentVector3(1.25, -2.5, 3.75),
						to = DocumentVector3(13.5, 10.125, 7.0),
						rotationOrigin = DocumentVector3(4.5, 5.25, 6.0),
						rotationX = 15.5,
						rotationY = -30.25,
						rotationZ = 45.0,
						shade = false,
						gradientShade = true,
						climateColorMap = "climate",
						seasonColorMap = "season",
						zOffset = 2,
						renderPass = 4,
						disableRandomDrawOffset = true,
						unwrapMode = 2,
						unwrapRotation = 1,
						autoUnwrap = false,
						uv = DocumentUvPoint(1.5, 2.5),
						renderInEditor = false,
						faces =
							mapOf(
								DocumentFaceSide.NORTH to
									DocumentFace(
										textureCode = "skin",
										uv = DocumentUvRect(0.0, 0.0, 8.0, 12.0),
										frostable = false,
										rotation = 1,
										glow = 3,
										autoUv = false,
										snapUv = false,
										windMode = listOf(1, 2, 3, 4),
										windData = listOf(5, 6, 7, 8),
										reflectiveMode = 2,
										enabled = false,
									),
								DocumentFaceSide.EAST to DocumentFace(textureCode = "skin", uv = DocumentUvRect(8.0, 0.0, 12.0, 12.0)),
								DocumentFaceSide.SOUTH to DocumentFace(textureCode = "hat", uv = DocumentUvRect(0.0, 12.0, 8.0, 20.0)),
								DocumentFaceSide.WEST to DocumentFace(textureCode = "hat", uv = DocumentUvRect(8.0, 12.0, 12.0, 20.0)),
								DocumentFaceSide.UP to DocumentFace(textureCode = "skin", uv = DocumentUvRect(12.0, 0.0, 20.0, 4.0)),
								DocumentFaceSide.DOWN to DocumentFace(textureCode = "skin", uv = DocumentUvRect(12.0, 4.0, 20.0, 8.0)),
							),
						children =
							listOf(
								DocumentElement(
									name = "Child",
									from = DocumentVector3(2.0, 3.0, 4.0),
									to = DocumentVector3(5.0, 6.0, 7.0),
									uv = DocumentUvPoint(0.0, 0.0),
									faces = mapOf(DocumentFaceSide.NORTH to DocumentFace(textureCode = "skin")),
								),
							),
						attachmentPoints =
							listOf(
								DocumentAttachmentPoint(
									code = "Rider",
									posX = 1.0,
									posY = 2.25,
									posZ = -3.0,
									rotationX = 10.0,
									rotationY = 20.5,
									rotationZ = -30.0,
								),
							),
					),
				),
			animations =
				listOf(
					DocumentAnimation(
						name = "Walk",
						version = 2,
						code = "walk",
						quantityFrames = 12,
						onActivityStopped = ActivityStoppedHandling.EaseOut,
						onAnimationEnd = AnimationEndHandling.Hold,
						keyframes =
							listOf(
								DocumentKeyframe(
									frame = 3,
									elements =
										mapOf(
											"Body" to
												DocumentKeyframeElement(
													offsetX = 0.0,
													offsetY = 1.0,
													offsetZ = -1.5,
													rotationX = 1.0,
													rotationY = 2.0,
													rotationZ = 3.0,
													stretchX = 1.25,
													stretchY = 0.5,
													stretchZ = 2.0,
													rotShortestDistanceX = true,
													rotShortestDistanceZ = true,
												),
										),
								),
							),
					),
				),
		)
}