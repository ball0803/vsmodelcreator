package at.vintagestory.modelcreator.ui.kit.field

import kotlin.test.Test
import kotlin.test.assertEquals

class SliderTest {
	/** Maps the thumb travel band onto the value range and clamps pointer positions outside it. */
	@Test
	fun sliderValueAtMapsTravelBandAndClampsOutsidePositions() {
		val range = 0f..10f

		assertEquals(0f, sliderValueAt(0f, 100f, 5f, range))
		assertEquals(5f, sliderValueAt(50f, 100f, 5f, range))
		assertEquals(10f, sliderValueAt(100f, 100f, 5f, range))
		assertEquals(0f, sliderValueAt(-20f, 100f, 5f, range))
		assertEquals(10f, sliderValueAt(120f, 100f, 5f, range))
	}

	/** Returns the range start when the control is too narrow to hold the thumb radius. */
	@Test
	fun sliderValueAtHandlesZeroUsableWidth() {
		assertEquals(2f, sliderValueAt(0f, 8f, 5f, 2f..4f))
	}
}