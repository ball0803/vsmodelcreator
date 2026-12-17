package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.interop.RuntimeModel
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import at.vintagestory.modelcreator.interop.mesh.MeshBuilder as InteropMeshBuilder

class MeshBuilderParityTest {
	/**
	 * Both builders emit the same vertex positions, normals, UVs, and indices for a rotated cube with a child.
	 */
	@Test
	fun bothBuildersAgreeOnVertexAndIndexDataForASampleCube() {
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(2.0, 0.0, 0.0),
				to = Vector3(4.0, 2.0, 2.0),
			)
		val root =
			Element(
				name = ElementId("Sample"),
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(9.0, 10.0, 11.0),
				originX = 4.0,
				originY = 5.0,
				originZ = 6.0,
				rotationX = 20.0,
				rotationY = -30.0,
				rotationZ = 45.0,
				faces =
					BlockFacing.entries.associateWith { side ->
						Face(
							side = side,
							textureU = 1.0,
							textureV = 2.0,
							textureUEnd = 9.0,
							textureVEnd = 12.0,
							rotation = side.index % 4,
						)
					},
				children = listOf(child),
			)
		val editorMesh = ModelMeshBuilder.build(listOf(root))
		val neutralMesh = InteropMeshBuilder.build(RuntimeModel(elements = listOf(root)))
		assertEquals(neutralMesh.vertices.size, editorMesh.vertices.size)
		assertEquals(neutralMesh.indices, editorMesh.indices)
		assertEquals(neutralMesh.faces.size, editorMesh.faces.size)
		assertEquals(48, editorMesh.vertices.size)

		for ((editorVertex, neutralVertex) in editorMesh.vertices.zip(neutralMesh.vertices)) {
			assertEquals(neutralVertex.position.x.toDouble(), editorVertex.position.x, 1e-4)
			assertEquals(neutralVertex.position.y.toDouble(), editorVertex.position.y, 1e-4)
			assertEquals(neutralVertex.position.z.toDouble(), editorVertex.position.z, 1e-4)
			assertEquals(neutralVertex.normal.x.toDouble(), editorVertex.normal.x, 1e-4)
			assertEquals(neutralVertex.normal.y.toDouble(), editorVertex.normal.y, 1e-4)
			assertEquals(neutralVertex.normal.z.toDouble(), editorVertex.normal.z, 1e-4)
			assertEquals(neutralVertex.u.toDouble(), editorVertex.u, 1e-5)
			assertEquals(neutralVertex.v.toDouble(), editorVertex.v, 1e-5)
			assertEquals(neutralVertex.elementId, editorVertex.elementId)
			assertEquals(neutralVertex.side, editorVertex.side)
			assertTrue(abs(neutralVertex.colorR.toDouble() - editorVertex.color.r * editorVertex.brightness) < 1e-4)
			assertTrue(abs(neutralVertex.colorG.toDouble() - editorVertex.color.g * editorVertex.brightness) < 1e-4)
			assertTrue(abs(neutralVertex.colorB.toDouble() - editorVertex.color.b * editorVertex.brightness) < 1e-4)
		}
	}

	/**
	 * Both builders draw an attachment-mounted root only under its host attachment point.
	 */
	@Test
	fun bothBuildersAgreeWhenARootIsMountedOnAnAttachmentPoint() {
		val mounted =
			Element(
				name = ElementId("Mounted"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(1.0, 1.0, 1.0),
			)
		val host =
			Element(
				name = ElementId("Host"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				attachmentPoints =
					listOf(
						AttachmentPoint(
							code = AttachmentPointId("Mount"),
							stepChildIds = listOf(ElementId("Mounted")),
							posX = 8.0,
							posY = 3.0,
							posZ = 8.0,
							rotationX = 90.0,
						),
					),
			)
		val roots = listOf(mounted, host)
		val editorMesh = ModelMeshBuilder.build(roots)
		val neutralMesh = InteropMeshBuilder.build(roots)
		assertEquals(neutralMesh.vertices.size, editorMesh.vertices.size)
		assertEquals(neutralMesh.indices, editorMesh.indices)
		assertEquals(48, editorMesh.vertices.size)

		for ((editorVertex, neutralVertex) in editorMesh.vertices.zip(neutralMesh.vertices)) {
			assertEquals(neutralVertex.position.x.toDouble(), editorVertex.position.x, 1e-4)
			assertEquals(neutralVertex.position.y.toDouble(), editorVertex.position.y, 1e-4)
			assertEquals(neutralVertex.position.z.toDouble(), editorVertex.position.z, 1e-4)
			assertTrue(abs(neutralVertex.colorR.toDouble() - editorVertex.color.r * editorVertex.brightness) < 1e-4)
			assertTrue(abs(neutralVertex.colorG.toDouble() - editorVertex.color.g * editorVertex.brightness) < 1e-4)
			assertTrue(abs(neutralVertex.colorB.toDouble() - editorVertex.color.b * editorVertex.brightness) < 1e-4)
		}

		val mountedVertices = editorMesh.vertices.filter { vertex -> vertex.elementId == ElementId("Mounted") }
		assertEquals(24, mountedVertices.size)
		assertEquals(-1.0, mountedVertices.minOf { vertex -> vertex.position.y }, 1e-4)
	}
}