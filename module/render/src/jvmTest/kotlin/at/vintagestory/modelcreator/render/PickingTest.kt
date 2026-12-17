package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PickingTest {
	/**
	 * A ray entering a box returns its nearest entry distance and a miss returns null.
	 */
	@Test
	fun rayBoxIntersectionReturnsTheNearEntryDistanceOrNull() {
		val box = Box3(Vec3(-1.0, -1.0, -1.0), Vec3(1.0, 1.0, 1.0))
		val hitRay = Ray(Vec3(0.0, 0.0, -5.0), Vec3(0.0, 0.0, 1.0))
		val missRay = Ray(Vec3(2.0, 0.0, -5.0), Vec3(0.0, 0.0, 1.0))

		val hitDistance = Picking.rayBoxIntersection(hitRay, box)

		assertNotNull(hitDistance)
		assertEquals(4.0, hitDistance, 1e-9)
		assertNull(Picking.rayBoxIntersection(missRay, box))
	}

	/**
	 * A ray starting inside a box reports zero distance.
	 */
	@Test
	fun rayBoxIntersectionReturnsZeroWhenStartingInside() {
		val box = Box3(Vec3(-2.0, -2.0, -2.0), Vec3(2.0, 2.0, 2.0))
		val insideRay = Ray(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 0.0, 1.0))

		assertEquals(0.0, Picking.rayBoxIntersection(insideRay, box))
	}

	/**
	 * Picking a cube through its north and south faces reports the element and side.
	 */
	@Test
	fun pickingACubeResolvesTheElementAndHitFace() {
		val element = Element(name = ElementId("Cube"), from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))
		val mesh = ModelMeshBuilder.build(listOf(element))
		val northHit = Picking.pick(mesh, Ray(Vec3(8.0, 8.0, -10.0), Vec3(0.0, 0.0, 1.0)))
		val southHit = Picking.pick(mesh, Ray(Vec3(8.0, 8.0, 26.0), Vec3(0.0, 0.0, -1.0)))

		assertNotNull(northHit)
		assertEquals(ElementId("Cube"), northHit.elementId)
		assertEquals(BlockFacing.NORTH, northHit.side)
		assertEquals(10.0, northHit.distance, 1e-9)
		assertEquals(0.0, northHit.point.z, 1e-9)
		assertNotNull(southHit)
		assertEquals(BlockFacing.SOUTH, southHit.side)
		assertEquals(10.0, southHit.distance, 1e-9)
		assertEquals(16.0, southHit.point.z, 1e-9)
	}

	/**
	 * A ray that misses every face returns null.
	 */
	@Test
	fun pickingAMissedCubeReturnsNull() {
		val element = Element(name = ElementId("Cube"), from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0))
		val mesh = ModelMeshBuilder.build(listOf(element))
		val hit = Picking.pick(mesh, Ray(Vec3(30.0, 30.0, -10.0), Vec3(0.0, 0.0, 1.0)))

		assertNull(hit)
	}
}