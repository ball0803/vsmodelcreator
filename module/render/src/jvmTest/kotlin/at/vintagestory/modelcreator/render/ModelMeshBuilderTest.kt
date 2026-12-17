package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelMeshBuilderTest {
	/**
	 * A full cube emits twenty-four corners, thirty-six indices, and six faces with the Java north corner order.
	 */
	@Test
	fun aSixteenUnitCubeEmitsTwentyFourVerticesInFaceOrder() {
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))
		val mesh = ModelMeshBuilder.build(listOf(element))

		assertEquals(24, mesh.vertices.size)
		assertEquals(36, mesh.indices.size)
		assertEquals(6, mesh.faces.size)
		val northCorners = mesh.vertices.take(4).map { vertex -> vertex.position }
		assertEquals(
			listOf(
				Vec3(0.0, 0.0, 0.0),
				Vec3(0.0, 16.0, 0.0),
				Vec3(16.0, 16.0, 0.0),
				Vec3(16.0, 0.0, 0.0),
			),
			northCorners,
		)
		val distinctCorners = mesh.vertices.map { vertex -> vertex.position }.toSet()
		assertEquals(8, distinctCorners.size)
		assertTrue(distinctCorners.contains(Vec3(16.0, 16.0, 16.0)))
	}

	/**
	 * Face UV coordinates are taken from the face rectangle and divided by the texture voxel grid.
	 */
	@Test
	fun faceUvCoordinatesFollowTheFaceRectangleAndVoxelGrid() {
		val northFace =
			Face(
				side = BlockFacing.NORTH,
				textureCode = TextureCode("skin"),
				textureU = 4.0,
				textureV = 2.0,
				textureUEnd = 12.0,
				textureVEnd = 10.0,
			)
		val faces = BlockFacing.entries.associateWith { side -> if (side == BlockFacing.NORTH) northFace else Face(side = side, enabled = false) }
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0), faces = faces)
		val options =
			ModelMeshBuildOptions(
				textureVoxelSizes = mapOf(TextureCode("skin") to TextureVoxelSize(width = 32.0, height = 16.0)),
			)
		val mesh = ModelMeshBuilder.build(listOf(element), options)
		val northVertices = mesh.vertices.take(4)

		assertEquals(4, northVertices.size)
		assertEquals(0.375, northVertices[0].u, 1e-9)
		assertEquals(0.625, northVertices[0].v, 1e-9)
		assertEquals(0.375, northVertices[1].u, 1e-9)
		assertEquals(0.125, northVertices[1].v, 1e-9)
		assertEquals(0.125, northVertices[2].u, 1e-9)
		assertEquals(0.125, northVertices[2].v, 1e-9)
		assertEquals(0.125, northVertices[3].u, 1e-9)
		assertEquals(0.625, northVertices[3].v, 1e-9)
	}

	/**
	 * A step-parented child is skipped under its tree parent and drawn once under its step parent.
	 */
	@Test
	fun aStepParentedElementIsDrawnOnlyFromItsStepParent() {
		val stepChild =
			Element(
				name = ElementId("C"),
				stepParentId = ElementId("A"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
			)
		val treeParent =
			Element(
				name = ElementId("B"),
				from = Vector3(4.0, 0.0, 0.0),
				to = Vector3(6.0, 2.0, 2.0),
				children = listOf(stepChild),
			)
		val stepParent =
			Element(
				name = ElementId("A"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				children = listOf(treeParent),
			)
		val mesh = ModelMeshBuilder.build(listOf(stepParent))
		val stepChildVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("C") }
		val treeParentVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("B") }

		assertEquals(24, stepChildVertices.size)
		val stepChildBounds = boundsOf(stepChildVertices)
		assertEquals(Vec3(0.0, 0.0, 0.0), stepChildBounds.first)
		assertEquals(Vec3(1.0, 1.0, 1.0), stepChildBounds.second)
		val parentBounds = boundsOf(treeParentVertices)
		assertEquals(Vec3(4.0, 0.0, 0.0), parentBounds.first)
		assertEquals(Vec3(6.0, 2.0, 2.0), parentBounds.second)
	}

	/**
	 * An attachment point rotates its step children and applies the block-corner offset.
	 */
	@Test
	fun attachmentPointAppliesRotationAndBlockCornerOffset() {
		val mounted =
			Element(
				name = ElementId("Mounted"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
			)
		val point =
			AttachmentPoint(
				code = AttachmentPointId("Grip"),
				stepChildIds = listOf(ElementId("Mounted")),
				posX = 8.0,
				posY = 4.0,
				posZ = 8.0,
				rotationX = 90.0,
			)
		val host =
			Element(
				name = ElementId("Host"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
				attachmentPoints = listOf(point),
			)
		val mesh = ModelMeshBuilder.build(listOf(host, mounted))
		val mountedVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("Mounted") }
		val hostVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("Host") }

		assertEquals(24, mountedVertices.size)
		val bounds = boundsOf(mountedVertices)
		assertEquals(0.0, bounds.first.x, 1e-9)
		assertEquals(-1.0, bounds.first.y, 1e-9)
		assertEquals(4.0, bounds.first.z, 1e-9)
		assertEquals(1.0, bounds.second.x, 1e-9)
		assertEquals(0.0, bounds.second.y, 1e-9)
		assertEquals(5.0, bounds.second.z, 1e-9)
		assertEquals(24, hostVertices.size)
	}

	/**
	 * An animation frame offsets an element and uses the version-selected transform order.
	 */
	@Test
	fun animationFrameAppliesOffsetStretchAndVersionOrder() {
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0))
		val frameElement =
			AnimFrameElement(
				animatedElementId = element.name,
				offsetX = 5.0,
				stretchY = 2.0,
			)
		val options = ModelMeshBuildOptions(frameElements = mapOf(element.name to frameElement), animVersion = 1)
		val mesh = ModelMeshBuilder.build(listOf(element), options)
		val bounds = boundsOf(mesh.vertices)

		assertEquals(5.0, bounds.first.x, 1e-9)
		assertEquals(0.0, bounds.first.y, 1e-9)
		assertEquals(2.0, bounds.second.y, 1e-9)
	}

	/**
	 * A textured face keeps its texture code and records the element shade metadata.
	 */
	@Test
	fun aTexturedFaceCarriesItsTextureCodeAndShadeMetadata() {
		val faces =
			BlockFacing.entries.associateWith { side ->
				Face(
					side = side,
					enabled = side == BlockFacing.UP,
					textureCode = TextureCode("bark"),
					glow = 3,
				)
			}
		val element =
			Element(
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				faces = faces,
				shade = false,
				gradientShade = true,
				climateColorMap = "climatePlantColor",
				seasonColorMap = "seasonSpring",
			)
		val mesh = ModelMeshBuilder.build(listOf(element))
		val face = mesh.faces.single()

		assertEquals(TextureCode("bark"), face.textureCode)
		assertEquals(3, face.glow)
		assertEquals(1f, face.brightness)
		assertTrue(face.gradientShade)
		assertEquals("climatePlantColor", face.climateColorMap)
		assertEquals("seasonSpring", face.seasonColorMap)
	}

	/**
	 * Combining a main and backdrop mesh appends both vertex sets and remaps the backdrop indices.
	 */
	@Test
	fun combiningMainAndBackdropMeshesAppendsVerticesAndRemapsIndices() {
		val main = ModelMeshBuilder.build(listOf(Element(name = ElementId("Main"), from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))))
		val backdrop =
			ModelMeshBuilder.build(
				listOf(Element(name = ElementId("Backdrop"), from = Vector3(0.0, 0.0, 0.0), to = Vector3(8.0, 8.0, 8.0))),
			)
		val combined = main.combine(backdrop)

		assertEquals(48, combined.vertices.size)
		assertEquals(72, combined.indices.size)
		assertEquals(12, combined.faces.size)
		assertEquals(ElementId("Backdrop"), combined.vertices[24].elementId)
		assertEquals(24, combined.faces[6].firstVertexIndex)
		assertTrue(combined.indices.drop(36).all { index -> index in 24 until 48 })
		assertEquals(48, ModelMesh.combine(listOf(main, backdrop)).vertices.size)
	}

	/**
	 * Computes the bounding corners of a vertex list.
	 */
	private fun boundsOf(vertices: List<MeshVertex>): Pair<Vec3, Vec3> {
		val minimumX = vertices.minOf { vertex -> vertex.position.x }
		val minimumY = vertices.minOf { vertex -> vertex.position.y }
		val minimumZ = vertices.minOf { vertex -> vertex.position.z }
		val maximumX = vertices.maxOf { vertex -> vertex.position.x }
		val maximumY = vertices.maxOf { vertex -> vertex.position.y }
		val maximumZ = vertices.maxOf { vertex -> vertex.position.z }

		return Vec3(minimumX, minimumY, minimumZ) to Vec3(maximumX, maximumY, maximumZ)
	}
}