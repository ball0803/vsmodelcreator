package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals

class ElementCardinalTranslateTest {
	/**
	 * Pins a cardinal translation to the same offset on both corners and the origin.
	 */
	@Test
	fun cardinalTranslateShiftsBothCornersAndOriginByTheSameOffset() {
		val element =
			Element(
				from = Vector3(1.0, 2.0, 3.0),
				to = Vector3(5.0, 8.0, 11.0),
				originX = 1.5,
				originY = 2.5,
				originZ = 3.5,
			)
		val cardinals =
			listOf(
				listOf(0.0, 1.0, 0.0),
				listOf(1.0, 0.0, 0.0),
				listOf(0.0, 2.0, 3.0),
				listOf(-1.0, 0.0, 4.0),
			)
		val translated = ElementCardinalTranslate(element).cardinalTranslate(0.0, cardinals)

		assertEquals(Vector3(1.0, 4.0, 6.0), translated.from)
		assertEquals(Vector3(5.0, 10.0, 14.0), translated.to)
		assertEquals(1.5, translated.originX)
		assertEquals(4.5, translated.originY)
		assertEquals(6.5, translated.originZ)
		assertEquals(element.width, translated.width)
		assertEquals(element.height, translated.height)
		assertEquals(element.depth, translated.depth)
	}

	/**
	 * Pins the camera-angle quadrants and the exact diagonal fall-through to the East row.
	 */
	@Test
	fun cardinalTranslateFollowsTheJavaAngleQuadrants() {
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(1.0, 1.0, 1.0))
		val cardinals =
			listOf(
				listOf(0.0, 10.0, 0.0),
				listOf(20.0, 0.0, 0.0),
				listOf(0.0, 30.0, 0.0),
				listOf(40.0, 0.0, 0.0),
			)
		val translator = ElementCardinalTranslate(element)

		assertEquals(Vector3(0.0, 30.0, 0.0), translator.cardinalTranslate(30.0, cardinals).from)
		assertEquals(Vector3(40.0, 0.0, 0.0), translator.cardinalTranslate(90.0, cardinals).from)
		assertEquals(Vector3(0.0, 10.0, 0.0), translator.cardinalTranslate(180.0, cardinals).from)
		assertEquals(Vector3(20.0, 0.0, 0.0), translator.cardinalTranslate(270.0, cardinals).from)
		assertEquals(Vector3(20.0, 0.0, 0.0), translator.cardinalTranslate(45.0, cardinals).from)
		assertEquals(Vector3(20.0, 0.0, 0.0), translator.cardinalTranslate(315.0, cardinals).from)
	}
}