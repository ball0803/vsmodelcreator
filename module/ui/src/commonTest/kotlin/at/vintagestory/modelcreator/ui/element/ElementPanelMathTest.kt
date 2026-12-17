package at.vintagestory.modelcreator.ui.element

import kotlin.test.Test
import kotlin.test.assertEquals

class ElementPanelMathTest {
	/** Uses the coarse 22.5 degree step until angles are unlocked, then one degree. */
	@Test
	fun rotationStepFollowsTheAllAnglesSetting() {
		assertEquals(22.5, elementRotationStep(allAngles = false))
		assertEquals(1.0, elementRotationStep(allAngles = true))
	}

	/** Applies the Shift fine step to a signed position delta. */
	@Test
	fun positionStepDeltaPreservesTheFineStep() {
		assertEquals(1.0, elementPositionStepDelta(direction = 1, shiftPressed = false))
		assertEquals(-1.0, elementPositionStepDelta(direction = -1, shiftPressed = false))
		assertEquals(0.1, elementPositionStepDelta(direction = 1, shiftPressed = true), 0.0001)
		assertEquals(-0.1, elementPositionStepDelta(direction = -1, shiftPressed = true), 0.0001)
	}
}