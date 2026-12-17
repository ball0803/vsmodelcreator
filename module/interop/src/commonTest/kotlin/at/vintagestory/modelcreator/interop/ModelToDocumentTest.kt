package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.VsmcWriteOptions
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
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelToDocumentTest {
	/**
	 * Round-trips a rich document through the runtime model without losing any authored field.
	 */
	@Test
	fun aRichDocumentRoundTripsThroughTheRuntimeModel() {
		val faces =
			DocumentFaceSide.entries.associateWith { side ->
				DocumentFace(
					textureCode = "skin",
					uv = DocumentUvRect(side.ordinal.toDouble(), side.ordinal.toDouble() + 1.0, side.ordinal.toDouble() + 4.0, side.ordinal.toDouble() + 5.0),
					frostable = side != DocumentFaceSide.DOWN,
					rotation = side.ordinal % 4,
					glow = side.ordinal,
					autoUv = side != DocumentFaceSide.UP,
					snapUv = side != DocumentFaceSide.UP,
					windMode = listOf(1, 2, 3, 4),
					windData = listOf(5, 6, 7, 8),
					reflectiveMode = side.ordinal,
					enabled = true,
				)
			}
		val document =
			VsmcDocument(
				editor =
					DocumentEditor(
						backDropShape = "backdrop/body",
						collapsedPaths = "[{\"path\":\"Body\"}]",
						allAngles = true,
						entityTextureMode = true,
						mountBackDropShape = "mount/backdrop",
					),
				textureWidth = 32,
				textureHeight = 48,
				textureSizes =
					mapOf(
						"skin" to DocumentTextureSize(16, 24),
						"hat" to DocumentTextureSize(8, 8),
					),
				textures =
					mapOf(
						"skin" to "entity/player/skin",
						"hat" to "item/hat",
					),
				elements =
					listOf(
						DocumentElement(
							name = "Body",
							from = DocumentVector3(1.0, 2.0, 3.0),
							to = DocumentVector3(9.0, 14.0, 7.0),
							rotationOrigin = DocumentVector3(2.0, 3.0, 4.0),
							rotationX = 10.0,
							rotationY = 20.0,
							rotationZ = 30.0,
							shade = false,
							gradientShade = true,
							climateColorMap = "climate",
							seasonColorMap = "season",
							zOffset = 4,
							renderPass = 2,
							disableRandomDrawOffset = true,
							unwrapMode = 3,
							unwrapRotation = 1,
							autoUnwrap = false,
							uv = DocumentUvPoint(3.0, 4.0),
							renderInEditor = false,
							faces = faces,
							children =
								listOf(
									DocumentElement(
										name = "Arm",
										stepParentName = "Body",
										from = DocumentVector3(2.0, 4.0, 2.0),
										to = DocumentVector3(4.0, 9.0, 4.0),
										faces =
											DocumentFaceSide.entries.associateWith { side ->
												DocumentFace(
													textureCode = if (side == DocumentFaceSide.NORTH) "hat" else null,
													uv = DocumentUvRect(2.0, 3.0, 6.0, 7.0),
													rotation = side.ordinal % 4,
													glow = side.ordinal,
													enabled = side == DocumentFaceSide.NORTH,
												)
											},
									),
								),
							attachmentPoints =
								listOf(
									DocumentAttachmentPoint(
										code = "Rider",
										posX = 1.25,
										posY = 2.5,
										posZ = 3.75,
										rotationX = 11.0,
										rotationY = 22.0,
										rotationZ = 33.0,
									),
								),
						),
					),
				animations =
					listOf(
						DocumentAnimation(
							name = "Walk",
							version = 3,
							code = "walk",
							quantityFrames = 40,
							onActivityStopped = ActivityStoppedHandling.EaseOut,
							onAnimationEnd = AnimationEndHandling.Hold,
							keyframes =
								listOf(
									DocumentKeyframe(
										frame = 5,
										elements =
											mapOf(
												"Arm" to
													DocumentKeyframeElement(
														offsetX = 1.0,
														offsetY = 2.0,
														offsetZ = 3.0,
														rotationX = 10.0,
														rotationY = 20.0,
														rotationZ = 30.0,
														stretchX = 1.25,
														stretchY = 1.5,
														stretchZ = 1.75,
														rotShortestDistanceX = true,
														rotShortestDistanceY = true,
														rotShortestDistanceZ = true,
													),
											),
									),
								),
						),
					),
			)

		val model = DocumentToModel.convert(document)
		val roundTripped = ModelToDocument.convert(model)

		assertEquals(document, roundTripped)
	}

	/**
	 * Omits disabled faces from the converted document when the write options ask for it.
	 */
	@Test
	fun writeOptionsControlWhetherDisabledFacesReachTheDocument() {
		val element =
			Element(
				faces =
					mapOf(
						BlockFacing.NORTH to Face(side = BlockFacing.NORTH, enabled = true),
						BlockFacing.EAST to Face(side = BlockFacing.EAST, enabled = false),
						BlockFacing.SOUTH to Face(side = BlockFacing.SOUTH, enabled = false),
						BlockFacing.WEST to Face(side = BlockFacing.WEST, enabled = false),
						BlockFacing.UP to Face(side = BlockFacing.UP, enabled = false),
						BlockFacing.DOWN to Face(side = BlockFacing.DOWN, enabled = false),
					),
			)
		val model = RuntimeModel(elements = listOf(element))

		val kept = ModelToDocument.convert(model, VsmcWriteOptions(saveDisabledFaces = true))
		val dropped = ModelToDocument.convert(model, VsmcWriteOptions(saveDisabledFaces = false))

		assertEquals(6, kept.elements.single().faces.size)
		assertEquals(setOf(DocumentFaceSide.NORTH), dropped.elements.single().faces.keys)
		assertTrue(kept.elements.single().faces.getValue(DocumentFaceSide.EAST).enabled.not())
		assertFalse(dropped.elements.single().faces.containsKey(DocumentFaceSide.EAST))
	}
}