package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.DocumentReadResult
import at.vintagestory.modelcreator.format.document.ActivityStoppedHandling
import at.vintagestory.modelcreator.format.document.AnimationEndHandling
import at.vintagestory.modelcreator.format.document.DocumentAnimation
import at.vintagestory.modelcreator.format.document.DocumentAttachmentPoint
import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.format.document.DocumentElement
import at.vintagestory.modelcreator.format.document.DocumentFace
import at.vintagestory.modelcreator.format.document.DocumentFaceSide
import at.vintagestory.modelcreator.format.document.DocumentGroup
import at.vintagestory.modelcreator.format.document.DocumentGroupChild
import at.vintagestory.modelcreator.format.document.DocumentKeyframe
import at.vintagestory.modelcreator.format.document.DocumentKeyframeElement
import at.vintagestory.modelcreator.format.document.DocumentTextureSize
import at.vintagestory.modelcreator.format.document.DocumentUvPoint
import at.vintagestory.modelcreator.format.document.DocumentUvRect
import at.vintagestory.modelcreator.format.document.DocumentVector3
import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.format.vsmc.VsmcJsonDocumentCodec
import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentToModelTest {
	/**
	 * Maps a nested document with faces, attachment points, textures, and animations onto runtime types.
	 */
	@Test
	fun aNestedDocumentConvertsIntoRuntimeElementsFacesAttachmentPointsAndAnimations() {
		val document =
			VsmcDocument(
				editor = DocumentEditor(backDropShape = "backdrop/body", allAngles = true, entityTextureMode = true),
				textureWidth = 32,
				textureHeight = 64,
				textureSizes = mapOf("skin" to DocumentTextureSize(16, 24)),
				textures = mapOf("skin" to "entity/player/skin"),
				elements =
					listOf(
						DocumentElement(
							name = "Body",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(8.0, 12.0, 4.0),
							rotationOrigin = DocumentVector3(1.0, 2.0, 3.0),
							rotationX = 15.0,
							rotationY = 30.0,
							rotationZ = 45.0,
							shade = false,
							gradientShade = true,
							climateColorMap = "climate",
							seasonColorMap = "season",
							zOffset = 2,
							renderPass = 1,
							disableRandomDrawOffset = true,
							unwrapMode = 3,
							unwrapRotation = 2,
							autoUnwrap = false,
							uv = DocumentUvPoint(2.0, 3.0),
							renderInEditor = false,
							faces =
								mapOf(
									DocumentFaceSide.NORTH to
										DocumentFace(
											textureCode = "skin",
											uv = DocumentUvRect(0.0, 0.0, 8.0, 12.0),
											frostable = false,
											rotation = 1,
											glow = 2,
											autoUv = false,
											snapUv = false,
											windMode = listOf(1, 2, 3, 4),
											windData = listOf(5, 6, 7, 8),
											reflectiveMode = 3,
											enabled = true,
										),
									DocumentFaceSide.EAST to DocumentFace(enabled = false),
								),
							children =
								listOf(
									DocumentElement(
										name = "Arm",
										stepParentName = "Body",
										from = DocumentVector3(1.0, 4.0, 0.0),
										to = DocumentVector3(3.0, 10.0, 2.0),
									),
								),
							attachmentPoints =
								listOf(
									DocumentAttachmentPoint(
										code = "Rider",
										posX = 1.5,
										posY = 2.5,
										posZ = 3.5,
										rotationX = 4.5,
										rotationY = 5.5,
										rotationZ = 6.5,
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
														stretchX = 2.0,
														stretchY = 1.5,
														stretchZ = 1.0,
														rotShortestDistanceX = true,
													),
											),
									),
								),
						),
					),
			)

		val model = DocumentToModel.convert(document)
		val body = model.elements.single()

		assertEquals(ElementId("Body"), body.name)
		assertEquals(Vector3(0.0, 0.0, 0.0), body.from)
		assertEquals(Vector3(8.0, 12.0, 4.0), body.to)
		assertEquals(1.0, body.originX)
		assertEquals(2.0, body.originY)
		assertEquals(3.0, body.originZ)
		assertEquals(15.0, body.rotationX)
		assertEquals(30.0, body.rotationY)
		assertEquals(45.0, body.rotationZ)
		assertFalse(body.shade)
		assertTrue(body.gradientShade)
		assertEquals("climate", body.climateColorMap)
		assertEquals("season", body.seasonColorMap)
		assertEquals(2, body.zOffset)
		assertEquals(1, body.renderPass)
		assertTrue(body.disableRandomDrawOffset)
		assertEquals(3, body.unwrapMode)
		assertEquals(2, body.unwrapRotation)
		assertFalse(body.autoUnwrap)
		assertEquals(2.0, body.texUStart)
		assertEquals(3.0, body.texVStart)
		assertFalse(body.renderInEditor)
		assertEquals(6, body.faces.size)

		val north = body.faces.getValue(BlockFacing.NORTH)

		assertEquals(TextureCode("skin"), north.textureCode)
		assertEquals(0.0, north.textureU)
		assertEquals(0.0, north.textureV)
		assertEquals(8.0, north.textureUEnd)
		assertEquals(12.0, north.textureVEnd)
		assertFalse(north.frostable)
		assertEquals(1, north.rotation)
		assertEquals(2, north.glow)
		assertFalse(north.autoUV)
		assertFalse(north.snapUV)
		assertEquals(listOf(1, 2, 3, 4), north.windModes)
		assertEquals(listOf(5, 6, 7, 8), north.windData)
		assertEquals(3, north.reflectiveMode)
		assertTrue(north.enabled)
		assertFalse(body.faces.getValue(BlockFacing.EAST).enabled)
		assertFalse(body.faces.getValue(BlockFacing.SOUTH).enabled)
		assertEquals(TextureCode(""), body.faces.getValue(BlockFacing.SOUTH).textureCode)

		val arm = body.children.single()

		assertEquals(ElementId("Arm"), arm.name)
		assertEquals(ElementId("Body"), arm.stepParentId)

		val rider = body.attachmentPoints.single()

		assertEquals(AttachmentPointId("Rider"), rider.code)
		assertEquals(1.5, rider.posX)
		assertEquals(2.5, rider.posY)
		assertEquals(3.5, rider.posZ)
		assertEquals(4.5, rider.rotationX)
		assertEquals(5.5, rider.rotationY)
		assertEquals(6.5, rider.rotationZ)

		val animation = model.animations.single()

		assertEquals(AnimationId("Walk"), animation.name)
		assertEquals("walk", animation.code)
		assertEquals(40, animation.quantityFrames)
		assertEquals(2, animation.version)
		assertEquals(EntityActivityStoppedHandling.EaseOut, animation.onActivityStopped)
		assertEquals(EntityAnimationEndHandling.Hold, animation.onAnimationEnd)

		val keyframe = animation.keyframes.single()
		val keyframeElement = keyframe.elements.single()

		assertEquals(5, keyframe.frameNumber)
		assertTrue(keyframe.isKeyFrame)
		assertEquals(ElementId("Arm"), keyframeElement.animatedElementId)
		assertTrue(keyframeElement.positionSet)
		assertTrue(keyframeElement.rotationSet)
		assertTrue(keyframeElement.stretchSet)
		assertEquals(1.0, keyframeElement.offsetX)
		assertEquals(2.0, keyframeElement.offsetY)
		assertEquals(3.0, keyframeElement.offsetZ)
		assertEquals(30.0, keyframeElement.rotationZ)
		assertEquals(2.0, keyframeElement.stretchX)
		assertEquals(1.5, keyframeElement.stretchY)
		assertTrue(keyframeElement.rotShortestDistanceX)
		assertEquals(5, keyframeElement.frameNumber)

		assertEquals("entity/player/skin.png", model.textures.getValue(TextureCode("skin")).filePath)
		assertEquals(TextureSize(16, 24), model.textureSizes.getValue(TextureCode("skin")))
		assertEquals(32, model.textureWidth)
		assertEquals(64, model.textureHeight)
		assertEquals(document.editor, model.editor)
	}

	/**
	 * Treats null and the literal string null face texture codes as no texture.
	 */
	@Test
	fun faceTextureCodesTreatNullAndTheLiteralNullAsNoTexture() {
		val document =
			VsmcDocument(
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3(0.0, 0.0, 0.0),
							to = DocumentVector3(1.0, 1.0, 1.0),
							faces =
								mapOf(
									DocumentFaceSide.NORTH to DocumentFace(textureCode = null),
									DocumentFaceSide.EAST to DocumentFace(textureCode = "null"),
									DocumentFaceSide.SOUTH to DocumentFace(textureCode = "#skin"),
								),
						),
					),
			)
		val faces = DocumentToModel.convert(document).elements.single().faces

		assertEquals(TextureCode(""), faces.getValue(BlockFacing.NORTH).textureCode)
		assertEquals(TextureCode(""), faces.getValue(BlockFacing.EAST).textureCode)
		assertEquals(TextureCode("skin"), faces.getValue(BlockFacing.SOUTH).textureCode)
	}

	/**
	 * Preserves a missing animation code as null and exports both missing and authored codes with the Java fallback and lowercasing.
	 */
	@Test
	fun animationCodesPreserveNullThroughConversionAndExportWithJavaFallbackSemantics() {
		val document =
			VsmcDocument(
				animations =
					listOf(
						DocumentAnimation(name = "NoCode", code = null, quantityFrames = 5, keyframes = listOf(DocumentKeyframe(frame = 0))),
						DocumentAnimation(name = "WithCode", code = "IdLe", quantityFrames = 5, keyframes = listOf(DocumentKeyframe(frame = 0))),
					),
			)
		val model = DocumentToModel.convert(document)

		assertNull(model.animations[0].code)
		assertEquals("nocode", model.animations[0].effectiveCode())
		assertEquals("IdLe", model.animations[1].code)
		assertEquals("IdLe", model.animations[1].effectiveCode())
		val roundTripped = ModelToDocument.convert(model)

		assertNull(roundTripped.animations[0].code)
		assertEquals("IdLe", roundTripped.animations[1].code)
		val encoded = VsmcJsonDocumentCodec().encodeText(roundTripped)

		assertTrue(encoded.contains("\"code\": \"nocode\""))
		assertTrue(encoded.contains("\"code\": \"idle\""))
	}

	/**
	 * Carries the editor group layers through DocumentToModel and ModelToDocument and the codec.
	 */
	@Test
	fun editorGroupsSurviveConversionAndCodecRoundTrip() {
		val groups =
			listOf(
				DocumentGroup(
					id = "group-1",
					name = "Body",
					visible = false,
					collapsed = true,
					children =
						listOf(
							DocumentGroupChild.ElementRef("Torso"),
							DocumentGroupChild.GroupRef("group-2"),
						),
				),
				DocumentGroup(
					id = "group-2",
					name = "Nested",
					children = listOf(DocumentGroupChild.ElementRef("Arm")),
				),
			)
		val document =
			VsmcDocument(
				editor = DocumentEditor(groups = groups),
				elements =
					listOf(
						DocumentElement(
							name = "Torso",
							children = listOf(DocumentElement(name = "Arm")),
						),
					),
			)
		val model = DocumentToModel.convert(document)

		assertEquals(groups, model.editor.groups)
		val roundTripped = ModelToDocument.convert(model)

		assertEquals(groups, roundTripped.editor.groups)
		val encoded = VsmcJsonDocumentCodec().encodeText(roundTripped)
		val decoded = VsmcJsonDocumentCodec().decodeText(encoded) as DocumentReadResult.Decoded

		assertEquals(groups, decoded.document.editor.groups)
	}
}