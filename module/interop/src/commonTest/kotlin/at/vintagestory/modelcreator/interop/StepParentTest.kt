package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StepParentTest {
	/**
	 * Resolves step parents against the main tree first, falls back to the backdrop, and reports missing or self links.
	 */
	@Test
	fun resolveFindsParentsInTheMainTreeThenTheBackdropAndReportsUnresolvedLinks() {
		val rider = Element(name = ElementId("Rider"))
		val arm = Element(name = ElementId("Arm"), stepParentId = ElementId("Rider"))
		val body = Element(name = ElementId("Body"), children = listOf(arm))
		val panel = Element(name = ElementId("Panel"), stepParentId = ElementId("Backpack"))
		val selfish = Element(name = ElementId("Selfish"), stepParentId = ElementId("Selfish"))
		val orphan = Element(name = ElementId("Orphan"), stepParentId = ElementId("Ghost"))
		val backpack = Element(name = ElementId("Backpack"))
		val relationships =
			StepParentResolver.resolve(
				roots = listOf(rider, body, panel, selfish, orphan),
				backdrop = mapOf(ElementId("Backpack") to backpack),
			)

		assertEquals(2, relationships.links.size)
		assertEquals(StepParentSource.PRIMARY, relationships.links[0].source)
		assertEquals(StepParentSource.BACKDROP, relationships.links[1].source)
		assertEquals(ElementId("Rider"), relationships.parentByChild.getValue(ElementId("Arm")))
		assertEquals(ElementId("Backpack"), relationships.parentByChild.getValue(ElementId("Panel")))
		assertEquals(listOf(ElementId("Arm")), relationships.stepChildrenByParent.getValue(ElementId("Rider")))
		assertSame(rider, relationships.parentOf(ElementId("Arm")))
		assertSame(backpack, relationships.parentOf(ElementId("Panel")))
		assertEquals(setOf(ElementId("Selfish"), ElementId("Orphan")), relationships.unresolved.keys)
		assertTrue(relationships.hasLinks())
	}

	/**
	 * Attaches only elements whose step parent exists in the backdrop map, including nested children.
	 */
	@Test
	fun attachToBackdropResolvesOnlyBackdropParentsInTraversalOrder() {
		val backpack = Element(name = ElementId("Backpack"))
		val backdrop = mapOf(ElementId("Backpack") to backpack)
		val bone = Element(name = ElementId("Bone"), stepParentId = ElementId("Backpack"))
		val rib = Element(name = ElementId("Rib"), stepParentId = ElementId("Backpack"))
		val limb = Element(name = ElementId("Limb"), stepParentId = ElementId("Bone"), children = listOf(rib))
		val roots = listOf(bone, limb)
		val attached = StepParentResolver.attachToBackdrop(roots, backdrop)

		assertEquals(listOf(ElementId("Bone"), ElementId("Rib")), attached.links.map { link -> link.childId })
		assertTrue(attached.links.all { link -> link.source == StepParentSource.BACKDROP })
		assertSame(backpack, attached.parentOf(ElementId("Bone")))
		assertFalse(attached.parentByChild.containsKey(ElementId("Limb")))
		assertNull(StepParentResolver.insertStepChild(limb, backdrop))
	}
}