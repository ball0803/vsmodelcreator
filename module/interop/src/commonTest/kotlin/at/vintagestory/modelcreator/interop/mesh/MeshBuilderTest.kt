package at.vintagestory.modelcreator.interop.mesh

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MeshBuilderTest {
	/**
	 * Builds a full cube as twenty-four vertices, thirty-six indices, and six face references.
	 */
	@Test
	fun aSingleCubeBuildsTwentyFourVerticesAndThirtySixIndices() {
		val mesh = MeshBuilder.build(listOf(cube("Cube", 0.0, 0.0, 0.0, 16.0, 16.0, 16.0)))

		assertEquals(24, mesh.vertices.size)
		assertEquals(36, mesh.indices.size)
		assertEquals(6, mesh.faces.size)
		assertEquals(BlockFacing.entries.toSet(), mesh.vertices.map { vertex -> vertex.side }.toSet())
		assertTrue(mesh.faces.all { face -> face.elementId == ElementId("Cube") && face.indexCount == 6 })
		assertTrue(mesh.indices.all { index -> index in 0 until mesh.vertices.size })
		assertTrue(
			mesh.vertices.all { vertex ->
				vertex.position.x in 0f..16f &&
					vertex.position.y in 0f..16f &&
					vertex.position.z in 0f..16f &&
					vertex.colorA == 1f
			},
		)
		val northVertices = mesh.vertices.filter { vertex -> vertex.side == BlockFacing.NORTH }

		assertEquals(4, northVertices.size)
		assertTrue(northVertices.all { vertex -> vertex.normal.x == 0f && vertex.normal.y == 0f && vertex.normal.z == -1f })
		assertTrue(northVertices.all { vertex -> vertex.u in 0f..1f && vertex.v in 0f..1f })
	}

	/**
	 * Draws a step-parented child only from its step-parent's path, never from its own parent.
	 */
	@Test
	fun aStepParentedChildIsDrawnOnlyFromItsStepParentPath() {
		val child = cube("Child", 0.0, 0.0, 0.0, 1.0, 1.0, 1.0, stepParentId = ElementId("Anchor"))
		val sibling = cube("Sibling", 10.0, 0.0, 0.0, 11.0, 1.0, 1.0, children = listOf(child))
		val anchor = cube("Anchor", 0.0, 0.0, 0.0, 1.0, 1.0, 1.0)
		val mesh = MeshBuilder.build(listOf(anchor, sibling))

		assertEquals(72, mesh.vertices.size)
		assertEquals(18, mesh.faces.size)
		val childVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("Child") }

		assertEquals(24, childVertices.size)
		assertTrue(childVertices.all { vertex -> vertex.position.x in 0f..1f })
		val siblingVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("Sibling") }

		assertTrue(siblingVertices.all { vertex -> vertex.position.x >= 10f })
	}

	/**
	 * Translates an attachment point's step children by minus eight on the X and Z axes before drawing them.
	 */
	@Test
	fun anAttachmentPointAppliesTheMinusEightOffsetToItsStepChildren() {
		val rider =
			cube(
				"Rider",
				0.0,
				0.0,
				0.0,
				1.0,
				1.0,
				1.0,
				stepParentId = ElementId("Hidden"),
			)
		val hidden = cube("Hidden", 0.0, 0.0, 0.0, 1.0, 1.0, 1.0, renderInEditor = false)
		val holder =
			cube(
				"Holder",
				0.0,
				0.0,
				0.0,
				16.0,
				16.0,
				16.0,
				attachmentPoints =
					listOf(
						AttachmentPoint(
							code = AttachmentPointId("Rider"),
							stepChildIds = listOf(ElementId("Rider")),
							posX = 0.0,
							posY = 0.0,
							posZ = 0.0,
						),
					),
			)
		val mesh = MeshBuilder.build(listOf(holder, hidden, rider))
		val riderVertices = mesh.vertices.filter { vertex -> vertex.elementId == ElementId("Rider") }

		assertEquals(24, riderVertices.size)
		assertEquals(6, mesh.faces.count { face -> face.elementId == ElementId("Rider") })
		assertTrue(riderVertices.all { vertex -> vertex.position.x in -8f..-7f })
		assertTrue(riderVertices.all { vertex -> vertex.position.y in 0f..1f })
		assertTrue(riderVertices.all { vertex -> vertex.position.z in -8f..-7f })
	}

	/**
	 * Creates a cube element with the supplied bounds and optional children and attachment points.
	 *
	 * @param String name The element name.
	 * @param Double fromX The minimum X corner.
	 * @param Double fromY The minimum Y corner.
	 * @param Double fromZ The minimum Z corner.
	 * @param Double toX The maximum X corner.
	 * @param Double toY The maximum Y corner.
	 * @param Double toZ The maximum Z corner.
	 * @param ElementId? stepParentId The optional step-parent id.
	 * @param Boolean renderInEditor Whether the element is visible in the editor.
	 * @param List<Element> children The nested children.
	 * @param List<AttachmentPoint> attachmentPoints The attachment points.
	 * @return Element The created element.
	 */
	private fun cube(
		name: String,
		fromX: Double,
		fromY: Double,
		fromZ: Double,
		toX: Double,
		toY: Double,
		toZ: Double,
		stepParentId: ElementId? = null,
		renderInEditor: Boolean = true,
		children: List<Element> = emptyList(),
		attachmentPoints: List<AttachmentPoint> = emptyList(),
	): Element =
		Element(
			name = ElementId(name),
			stepParentId = stepParentId,
			from = Vector3(fromX, fromY, fromZ),
			to = Vector3(toX, toY, toZ),
			renderInEditor = renderInEditor,
			children = children,
			attachmentPoints = attachmentPoints,
		)
}