package at.vintagestory.modelcreator.runtime

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.FaceDimension
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ElementTest {
	/**
	 * Pins width, height, and depth as the difference between the two document corners.
	 */
	@Test
	fun anElementDerivesItsSizeFromItsTwoCorners() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 9.0, 11.0),
			)

		assertEquals(4.0, element.width)
		assertEquals(7.0, element.height)
		assertEquals(8.0, element.depth)
		assertEquals(FaceDimension(4.0, 7.0), element.faceDimension(BlockFacing.NORTH))
		assertEquals(FaceDimension(8.0, 7.0), element.faceDimension(BlockFacing.EAST))
		assertEquals(FaceDimension(4.0, 8.0), element.faceDimension(BlockFacing.UP))
	}

	/**
	 * Pins children as nesting and the step-parent as one nullable id on the child.
	 */
	@Test
	fun anElementNestsChildrenAndStoresOneStepParentId() {
		val rider = Element(name = ElementId("Rider"))
		val leg =
			Element(
				name = ElementId("Leg"),
				stepParentId = ElementId("Rider"),
			)
		val body =
			Element(
				name = ElementId("Body"),
				children = listOf(leg),
			)

		assertEquals(ElementId("Body"), body.name)
		assertEquals(listOf(ElementId("Leg")), body.children.map { child -> child.name })
		assertEquals(ElementId("Rider"), body.children.first().stepParentId)
		assertNull(body.stepParentId)
		assertEquals(ElementId("Rider"), rider.name)
	}

	/**
	 * Pins attachment points and their typed step-child references on the owning element.
	 */
	@Test
	fun anElementCarriesAttachmentPointsWithTypedCodeAndChildren() {
		val point =
			AttachmentPoint(
				code = AttachmentPointId("Rider"),
				stepChildIds = listOf(ElementId("Body")),
				posX = 0.5,
				posY = 1.5,
				posZ = 2.5,
				rotationX = 10.0,
				rotationY = 20.0,
				rotationZ = 30.0,
			)
		val element = Element(attachmentPoints = listOf(point))

		assertEquals(1, element.attachmentPoints.size)
		assertEquals(AttachmentPointId("Rider"), element.attachmentPoints.first().code)
		assertEquals(listOf(ElementId("Body")), element.attachmentPoints.first().stepChildIds)
		assertEquals(1.5, element.attachmentPoints.first().posY)
		assertEquals(30.0, element.attachmentPoints.first().rotationZ)
	}

	/**
	 * Pins the rotation origin fields and their vector form.
	 */
	@Test
	fun anElementKeepsItsRotationOriginAsComponentsAndVector() {
		val element = Element(originX = 1.0, originY = 2.0, originZ = 3.0)

		assertEquals(1.0, element.originX)
		assertEquals(2.0, element.originY)
		assertEquals(3.0, element.originZ)
		assertEquals(Vector3(1.0, 2.0, 3.0), element.rotationOrigin)
	}
}