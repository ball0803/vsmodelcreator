package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ElementWorldTransformTest {
	/**
	 * A root element's frame has an identity parent and a world transform that places its from corner.
	 */
	@Test
	fun aRootElementHasAnIdentityParentAndTranslatesItsFromCorner() {
		val element =
			Element(
				name = ElementId("Root"),
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 6.0, 7.0),
			)
		val frame = assertNotNull(ModelMeshBuilder.worldFrameOf(listOf(element), ElementId("Root")))
		val parentPoint = frame.parentTransform.transformPoint(Vec3(1.0, 2.0, 3.0))
		val worldOrigin = frame.worldTransform.transformPoint(Vec3(0.0, 0.0, 0.0))

		assertEquals(1.0, parentPoint.x, 1e-9)
		assertEquals(2.0, parentPoint.y, 1e-9)
		assertEquals(3.0, parentPoint.z, 1e-9)
		assertEquals(1.0, worldOrigin.x, 1e-9)
		assertEquals(2.0, worldOrigin.y, 1e-9)
		assertEquals(3.0, worldOrigin.z, 1e-9)
	}

	/**
	 * A child element's parent transform includes its parent's translation and rotation.
	 */
	@Test
	fun aChildElementParentTransformIncludesTheParentPlacement() {
		val child =
			Element(
				name = ElementId("Child"),
				from = Vector3(1.0, 0.0, 0.0),
				to = Vector3(2.0, 1.0, 1.0),
				originX = 1.0,
				rotationY = 90.0,
			)
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(10.0, 0.0, 0.0),
				to = Vector3(12.0, 2.0, 2.0),
				children = listOf(child),
			)
		val parentFrame = assertNotNull(ModelMeshBuilder.worldFrameOf(listOf(parent), ElementId("Parent")))
		val childFrame = assertNotNull(ModelMeshBuilder.worldFrameOf(listOf(parent), ElementId("Child")))
		val childOriginInWorld = childFrame.parentTransform.transformPoint(Vec3(1.0, 0.0, 0.0))
		val expected = parentFrame.worldTransform.transformPoint(Vec3(1.0, 0.0, 0.0))

		assertEquals(expected.x, childOriginInWorld.x, 1e-9)
		assertEquals(expected.y, childOriginInWorld.y, 1e-9)
		assertEquals(expected.z, childOriginInWorld.z, 1e-9)
	}

	/**
	 * The parent transform maps the element's stored rotation origin into world space.
	 */
	@Test
	fun theParentTransformMapsTheStoredRotationOriginIntoWorldSpace() {
		val parent =
			Element(
				name = ElementId("Parent"),
				from = Vector3(0.0, 0.0, 0.0),
				to = Vector3(2.0, 2.0, 2.0),
				children =
					listOf(
						Element(
							name = ElementId("Child"),
							originX = 3.0,
							originY = 4.0,
							originZ = 5.0,
						),
					),
			)
		val childFrame = assertNotNull(ModelMeshBuilder.worldFrameOf(listOf(parent), ElementId("Child")))
		val pivot = childFrame.parentTransform.transformPoint(Vec3(3.0, 4.0, 5.0))

		assertEquals(3.0, pivot.x, 1e-9)
		assertEquals(4.0, pivot.y, 1e-9)
		assertEquals(5.0, pivot.z, 1e-9)
	}

	/**
	 * An absent element id resolves to null.
	 */
	@Test
	fun anAbsentElementResolvesToNull() {
		val element = Element(name = ElementId("Only"))

		assertEquals(null, ModelMeshBuilder.worldFrameOf(listOf(element), ElementId("Missing")))
	}
}