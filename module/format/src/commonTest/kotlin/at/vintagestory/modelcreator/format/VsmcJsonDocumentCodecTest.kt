package at.vintagestory.modelcreator.format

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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VsmcJsonDocumentCodecTest {
	private val codec = VsmcJsonDocumentCodec()

	/**
	 * Reads a minimal document into the typed representation with the importer's defaults.
	 */
	@Test
	fun aMinimalDocumentDecodesIntoItsTypedFields() {
		val text =
			"""
			{
				"textureWidth": 32,
				"textureHeight": 16,
				"textureSizes": { "#skin": [64, 32] },
				"textures": { "skin": "entity/player/skin" },
				"elements": [
					{
						"name": "Cube",
						"from": [0, 1, 2],
						"to": [4, 5, 6],
						"faces": {
							"north": { "texture": "skin", "uv": [1, 2, 3, 4] },
							"east": { "texture": "#skin", "uv": [5, 6, 7, 8], "rotation": 90 }
						}
					}
				],
				"animations": [
					{
						"name": "Idle",
						"quantityframes": 10,
						"code": "IDLE",
						"onActivityStopped": "Stop",
						"onAnimationEnd": "Hold",
						"keyframes": [
							{ "frame": 1, "elements": { "Cube": { "offsetX": 1 } } }
						]
					}
				]
			}
			""".trimIndent()
		val result = codec.decodeText(text)
		val decoded = result as DocumentReadResult.Decoded
		val document = decoded.document

		assertEquals(32, document.textureWidth)
		assertEquals(16, document.textureHeight)
		assertEquals(mapOf("skin" to DocumentTextureSize(64, 32)), document.textureSizes)
		assertEquals(mapOf("skin" to "entity/player/skin"), document.textures)
		assertEquals(1, document.elements.size)

		val element = document.elements.single()

		assertEquals("Cube", element.name)
		assertEquals(DocumentVector3(0.0, 1.0, 2.0), element.from)
		assertEquals(DocumentVector3(4.0, 5.0, 6.0), element.to)
		assertEquals(4.0, element.width)
		assertEquals(4.0, element.height)
		assertEquals(4.0, element.depth)
		assertTrue(element.shade)
		assertEquals(-1, element.renderPass)
		assertEquals(2, element.faces.size)
		assertEquals("skin", element.faces.getValue(DocumentFaceSide.NORTH).textureCode)
		assertEquals(DocumentUvRect(1.0, 2.0, 3.0, 4.0), element.faces.getValue(DocumentFaceSide.NORTH).uv)
		assertEquals(1, element.faces.getValue(DocumentFaceSide.EAST).rotation)
		assertTrue(element.faces.getValue(DocumentFaceSide.NORTH).frostable)

		val animation = document.animations.single()

		assertEquals("Idle", animation.name)
		assertEquals(10, animation.quantityFrames)
		assertEquals("IDLE", animation.code)
		assertEquals(ActivityStoppedHandling.Stop, animation.onActivityStopped)
		assertEquals(AnimationEndHandling.Hold, animation.onAnimationEnd)
		assertEquals(1, animation.keyframes.single().frame)
		assertEquals(1.0, animation.keyframes.single().elements.getValue("Cube").offsetX)
		assertTrue(decoded.warnings.isEmpty())
		assertTrue(decoded.ignoredKeys.isEmpty())
	}

	/**
	 * Writes a full synthetic document and reads it back to the same typed values with exact keys.
	 */
	@Test
	fun aFullSyntheticDocumentRoundTripsWithItsDocumentKeys() {
		val document = syntheticDocument()
		val encodedText = codec.encodeText(document)
		val root = Json.parseToJsonElement(encodedText).jsonObject

		assertEquals(
			listOf("editor", "textureWidth", "textureHeight", "textureSizes", "textures", "elements", "animations"),
			root.keys.toList(),
		)

		val editor = root.getValue("editor").jsonObject

		assertEquals(listOf("backDropShape", "collapsedPaths", "allAngles", "entityTextureMode"), editor.keys.toList())
		assertEquals("entity/player/player", editor.getValue("backDropShape").jsonPrimitive.content)
		assertEquals("true", editor.getValue("allAngles").jsonPrimitive.content)

		val textures = root.getValue("textures").jsonObject

		assertEquals(listOf("hat", "skin"), textures.keys.toList())

		val element = root.getValue("elements").jsonObjectAt(0)
		val faces = element.getValue("faces").jsonObject

		assertEquals(listOf("north", "east", "south", "west", "up", "down"), faces.keys.toList())

		val north = faces.getValue("north").jsonObject

		assertEquals("#skin", north.getValue("texture").jsonPrimitive.content)
		assertEquals("90", north.getValue("rotation").jsonPrimitive.content)
		assertEquals("false", north.getValue("frostable").jsonPrimitive.content)
		assertEquals("false", north.getValue("autoUv").jsonPrimitive.content)
		assertEquals("false", north.getValue("snapUv").jsonPrimitive.content)
		assertEquals("false", north.getValue("enabled").jsonPrimitive.content)
		assertEquals("false", element.getValue("shade").jsonPrimitive.content)
		assertEquals("true", element.getValue("gradientShade").jsonPrimitive.content)
		assertEquals("4", element.getValue("renderPass").jsonPrimitive.content)
		assertEquals("true", element.getValue("disableRandomDrawOffset").jsonPrimitive.content)
		assertEquals("false", element.getValue("autoUnwrap").jsonPrimitive.content)
		assertEquals("false", element.getValue("renderInEditor").jsonPrimitive.content)

		val attachment = element.getValue("attachmentpoints").jsonObjectAt(0)

		assertEquals("Rider", attachment.getValue("code").jsonPrimitive.content)
		assertEquals("1.0", attachment.getValue("posX").jsonPrimitive.content)
		assertEquals("20.5", attachment.getValue("rotationY").jsonPrimitive.content)

		val animation = root.getValue("animations").jsonObjectAt(0)

		assertEquals("Walk", animation.getValue("name").jsonPrimitive.content)
		assertEquals("2", animation.getValue("version").jsonPrimitive.content)
		assertEquals("walk", animation.getValue("code").jsonPrimitive.content)
		assertEquals("12", animation.getValue("quantityframes").jsonPrimitive.content)
		assertEquals("EaseOut", animation.getValue("onActivityStopped").jsonPrimitive.content)
		assertEquals("Hold", animation.getValue("onAnimationEnd").jsonPrimitive.content)

		val decoded = codec.decodeText(encodedText) as DocumentReadResult.Decoded

		assertEquals(document, decoded.document)
		assertTrue(decoded.warnings.isEmpty())
		assertTrue(decoded.ignoredKeys.isEmpty())
		assertTrue(decoded.unresolvedAnimationElements.isEmpty())
	}

	/**
	 * Skips unknown keys, reports their paths, and drops them from the next write.
	 */
	@Test
	fun unknownKeysAreSkippedAndReportedButDroppedOnWrite() {
		val text =
			"""
			{
				"extra": 1,
				"editor": { "extraEditor": true, "allAngles": true },
				"elements": [
					{
						"name": "Cube",
						"from": [0, 0, 0],
						"to": [1, 1, 1],
						"extraElement": "ignored",
						"faces": {
							"north": { "texture": "#skin", "uv": [0, 0, 1, 1], "extraFace": 2 }
						}
					}
				]
			}
			""".trimIndent()
		val result = codec.decodeText(text)
		val decoded = result as DocumentReadResult.Decoded

		assertEquals(
			listOf("extra", "editor.extraEditor", "elements[0].extraElement", "elements[0].faces.north.extraFace"),
			decoded.ignoredKeys,
		)
		assertTrue(decoded.document.editor.allAngles)

		val encodedText = codec.encodeText(decoded.document)

		assertFalse(encodedText.contains("extra"))
	}

	/**
	 * Reports unresolved animation element names and drops those keyframe entries.
	 */
	@Test
	fun unresolvedAnimationElementNamesAreReportedAndDropped() {
		val text =
			"""
			{
				"elements": [
					{ "name": "Cube", "from": [0, 0, 0], "to": [1, 1, 1] }
				],
				"animations": [
					{
						"name": "Idle",
						"quantityframes": 10,
						"keyframes": [
							{
								"frame": 2,
								"elements": {
									"Cube": { "offsetY": 1.0 },
									"Ghost": { "rotationX": 5.0 }
								}
							}
						]
					}
				]
			}
			""".trimIndent()
		val decoded = codec.decodeText(text) as DocumentReadResult.Decoded

		assertEquals(setOf("Ghost"), decoded.unresolvedAnimationElements)
		assertTrue(decoded.warnings.single().contains("-Ghost"))
		assertEquals(setOf("Cube"), decoded.document.animations.single().keyframes.single().elements.keys)

		val encodedText = codec.encodeText(decoded.document)

		assertFalse(encodedText.contains("Ghost"))
	}

	/**
	 * Converts face rotation between degrees on disk and quarter turns in the typed representation.
	 */
	@Test
	fun faceRotationStoresQuarterTurnsAndWritesDegrees() {
		val text =
			"""
			{
				"elements": [
					{
						"name": "Cube",
						"from": [0, 0, 0],
						"to": [1, 1, 1],
						"faces": {
							"north": { "texture": "#skin", "uv": [0, 0, 1, 1], "rotation": 270 }
						}
					}
				]
			}
			""".trimIndent()
		val decoded = codec.decodeText(text) as DocumentReadResult.Decoded
		val face = decoded.document.elements.single().faces.getValue(DocumentFaceSide.NORTH)

		assertEquals(3, face.rotation)

		val root = Json.parseToJsonElement(codec.encodeText(decoded.document)).jsonObject
		val writtenFace = root.getValue("elements").jsonObjectAt(0).getValue("faces").jsonObject.getValue("north").jsonObject

		assertEquals("270", writtenFace.getValue("rotation").jsonPrimitive.content)
	}

	/**
	 * Uses the legacy comment as the element name only when stepParentName is absent.
	 */
	@Test
	fun aLegacyCommentNamesAnElementOnlyWithoutAStepParent() {
		val text =
			"""
			{
				"elements": [
					{ "name": "First", "comment": "Renamed", "from": [0, 0, 0], "to": [1, 1, 1] },
					{ "name": "Second", "comment": "Ignored", "stepParentName": "Root", "from": [0, 0, 0], "to": [1, 1, 1] }
				]
			}
			""".trimIndent()
		val document = (codec.decodeText(text) as DocumentReadResult.Decoded).document

		assertEquals("Renamed", document.elements[0].name)
		assertEquals("Second", document.elements[1].name)
		assertEquals("Root", document.elements[1].stepParentName)
	}

	/**
	 * Reports the animation enum values as Java constant names rather than numeric indices.
	 */
	@Test
	fun animationHandlingValuesRoundTripAsJavaEnumNames() {
		val document =
			VsmcDocument(
				animations =
					listOf(
						DocumentAnimation(
							name = "Idle",
							code = "idle",
							quantityFrames = 10,
							onActivityStopped = ActivityStoppedHandling.PlayTillEnd,
							onAnimationEnd = AnimationEndHandling.Repeat,
							keyframes =
								listOf(
									DocumentKeyframe(
										frame = 0,
										elements = mapOf("Cube" to DocumentKeyframeElement(offsetX = 0.0, offsetY = 0.0, offsetZ = 0.0)),
									),
								),
						),
					),
				elements = listOf(DocumentElement(name = "Cube", from = DocumentVector3.ZERO, to = DocumentVector3(1.0, 1.0, 1.0))),
			)
		val text = codec.encodeText(document)
		val root = Json.parseToJsonElement(text).jsonObject
		val animation = root.getValue("animations").jsonObjectAt(0)

		assertEquals("PlayTillEnd", animation.getValue("onActivityStopped").jsonPrimitive.content)
		assertEquals("Repeat", animation.getValue("onAnimationEnd").jsonPrimitive.content)
		assertEquals(document, (codec.decodeText(text) as DocumentReadResult.Decoded).document)
	}

	/**
	 * Writes attachment point positions as quoted strings and accepts them on read.
	 */
	@Test
	fun attachmentPointNumbersAreQuotedStringsOnDisk() {
		val document =
			VsmcDocument(
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3.ZERO,
							to = DocumentVector3(1.0, 1.0, 1.0),
							attachmentPoints =
								listOf(
									DocumentAttachmentPoint(
										code = "Rider",
										posX = 0.0,
										posY = 1.5,
										posZ = 0.0,
										rotationX = 0.0,
										rotationY = 30.123456,
										rotationZ = 0.0,
									),
								),
						),
					),
			)
		val text = codec.encodeText(document)
		val writtenPoint =
			Json.parseToJsonElement(text).jsonObject
				.getValue("elements").jsonObjectAt(0)
				.getValue("attachmentpoints").jsonObjectAt(0)

		assertTrue(writtenPoint.getValue("posY") is JsonPrimitive)
		assertTrue(writtenPoint.getValue("posY").jsonPrimitive.isString)
		assertEquals("1.5", writtenPoint.getValue("posY").jsonPrimitive.content)
		assertEquals("30.1235", writtenPoint.getValue("rotationY").jsonPrimitive.content)

		val decoded = codec.decodeText(text) as DocumentReadResult.Decoded

		assertEquals(30.1235, decoded.document.elements.single().attachmentPoints.single().rotationY)
	}

	/**
	 * Omits an empty animations array and keeps a disabled face when the save option is on.
	 */
	@Test
	fun writeOptionsControlDisabledFacesAndEmptyAnimations() {
		val document =
			VsmcDocument(
				elements =
					listOf(
						DocumentElement(
							name = "Cube",
							from = DocumentVector3.ZERO,
							to = DocumentVector3(1.0, 1.0, 1.0),
							faces =
								mapOf(
									DocumentFaceSide.NORTH to DocumentFace(textureCode = "skin", enabled = false),
								),
						),
					),
				animations = listOf(DocumentAnimation(name = "Empty", quantityFrames = 5)),
			)
		val keptText = codec.encodeText(document, VsmcWriteOptions(saveDisabledFaces = true))
		val keptRoot = Json.parseToJsonElement(keptText).jsonObject
		val keptFaces = keptRoot.getValue("elements").jsonObjectAt(0).getValue("faces").jsonObject

		assertEquals("false", keptFaces.getValue("north").jsonObject.getValue("enabled").jsonPrimitive.content)
		assertTrue(keptRoot.getValue("animations").jsonArray.isEmpty())

		val droppedText = codec.encodeText(document, VsmcWriteOptions(saveDisabledFaces = false))
		val droppedRoot = Json.parseToJsonElement(droppedText).jsonObject
		val droppedFaces = droppedRoot.getValue("elements").jsonObjectAt(0).getValue("faces").jsonObject

		assertTrue(droppedFaces.isEmpty())

		val noAnimations = Json.parseToJsonElement(codec.encodeText(VsmcDocument())).jsonObject

		assertFalse(noAnimations.containsKey("animations"))
	}

	/**
	 * Returns a failure result instead of throwing for malformed JSON.
	 */
	@Test
	fun malformedJsonProducesAFailedReadResult() {
		val result = codec.decodeText("{ not json")

		assertTrue(result is DocumentReadResult.Failed)
	}

	/**
	 * Accepts the comments and trailing commas Gson's lenient parser allowed in old documents.
	 */
	@Test
	fun gsonCommentsAndTrailingCommasAreAccepted() {
		val text =
			"""
			{
				// hand-edited model
				"elements": [
					{
						"name": "Cube",
						"from": [0, 0, 0],
						"to": [1, 1, 1],
						"faces": {
							"north": { "texture": "#skin", "uv": [0, 0, 1, 1], },
						},
					},
				],
			}
			""".trimIndent()
		val decoded = codec.decodeText(text) as DocumentReadResult.Decoded

		assertEquals("Cube", decoded.document.elements.single().name)
		assertEquals("skin", decoded.document.elements.single().faces.getValue(DocumentFaceSide.NORTH).textureCode)
	}

	/**
	 * Round-trips nested group layers, writes the group fields, and skips unknown child entries.
	 */
	@Test
	fun editorGroupsRoundTripWithNestedGroupsAndUnknownChildrenAreIgnored() {
		val text =
			"""
			{
				"editor": {
					"allAngles": false,
					"groups": [
						{
							"id": "group-1",
							"name": "Body",
							"visible": false,
							"collapsed": true,
							"children": [
								{ "element": "Torso" },
								{ "group": "group-2" },
								{ "unknownChild": "skip" }
							]
						},
						{
							"id": "group-2",
							"name": "Nested",
							"children": [
								{ "element": "Arm" }
							]
						}
					]
				},
				"elements": [
					{ "name": "Torso", "from": [0, 0, 0], "to": [1, 1, 1] },
					{ "name": "Arm", "from": [0, 0, 0], "to": [1, 1, 1] }
				]
			}
			""".trimIndent()
		val decoded = codec.decodeText(text) as DocumentReadResult.Decoded
		val expectedGroups =
			listOf(
				DocumentGroup(
					id = "group-1",
					name = "Body",
					visible = false,
					collapsed = true,
					children = listOf(DocumentGroupChild.ElementRef("Torso"), DocumentGroupChild.GroupRef("group-2")),
				),
				DocumentGroup(
					id = "group-2",
					name = "Nested",
					children = listOf(DocumentGroupChild.ElementRef("Arm")),
				),
			)

		assertEquals(expectedGroups, decoded.document.editor.groups)
		assertTrue(decoded.ignoredKeys.contains("editor.groups[0].children[2].unknownChild"))
		val encodedText = codec.encodeText(decoded.document)
		val root = Json.parseToJsonElement(encodedText).jsonObject
		val editor = root.getValue("editor").jsonObject

		assertEquals(listOf("allAngles", "entityTextureMode", "groups"), editor.keys.toList())
		val groups = editor.getValue("groups").jsonArray

		assertEquals(2, groups.size)
		val firstGroup = groups[0].jsonObject

		assertEquals(listOf("id", "name", "visible", "collapsed", "children"), firstGroup.keys.toList())
		assertEquals("group-1", firstGroup.getValue("id").jsonPrimitive.content)
		assertEquals("false", firstGroup.getValue("visible").jsonPrimitive.content)
		assertEquals("true", firstGroup.getValue("collapsed").jsonPrimitive.content)
		val children = firstGroup.getValue("children").jsonArray

		assertEquals(listOf("element", "group"), children.map { child -> child.jsonObject.keys.single() })
		assertEquals("Torso", children[0].jsonObject.getValue("element").jsonPrimitive.content)
		assertEquals("group-2", children[1].jsonObject.getValue("group").jsonPrimitive.content)
		val reDecoded = codec.decodeText(encodedText) as DocumentReadResult.Decoded

		assertEquals(decoded.document, reDecoded.document)
		assertTrue(reDecoded.ignoredKeys.isEmpty())
	}

	/**
	 * Verifies that a document without groups writes no groups key in its editor block.
	 */
	@Test
	fun aDocumentWithoutGroupsOmitsTheGroupsKey() {
		val encodedText = codec.encodeText(VsmcDocument(elements = listOf(DocumentElement(name = "Cube"))))
		val root = Json.parseToJsonElement(encodedText).jsonObject
		val editor = root.getValue("editor").jsonObject

		assertFalse(editor.containsKey("groups"))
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

	/**
	 * Returns the object at one index of an array element in the JSON tree.
	 */
	private fun JsonElement.jsonObjectAt(index: Int): JsonObject = (this as JsonArray)[index].jsonObject
}