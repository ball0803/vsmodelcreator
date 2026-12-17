package at.vintagestory.modelcreator.geometry

import kotlin.test.Test
import kotlin.test.assertEquals

class MathUtilsTest {
	/**
	 * Half-even rounding chooses the even neighbour at exact ties.
	 */
	@Test
	fun roundUsesHalfEvenAtExactTies() {
		assertEquals(2.0, MathUtils.round(2.5, 0), 0.0)
		assertEquals(4.0, MathUtils.round(3.5, 0), 0.0)
		assertEquals(-2.0, MathUtils.round(-2.5, 0), 0.0)
		assertEquals(-4.0, MathUtils.round(-3.5, 0), 0.0)
		assertEquals(2.0f, MathUtils.round(2.5f, 0), 0.0f)
		assertEquals(4.0f, MathUtils.round(3.5f, 0), 0.0f)
	}

	/**
	 * Rounding follows the exact binary value of the input as the Java BigDecimal call did.
	 */
	@Test
	fun roundFollowsTheExactBinaryValueOfTheInput() {
		assertEquals(2.67, MathUtils.round(2.675, 2), 0.0)
		assertEquals(1.0f, MathUtils.round(1.005f, 2), 0.0f)
		assertEquals(120.0, MathUtils.round(123.45, -1), 0.0)
		assertEquals(140.0, MathUtils.round(135.0, -1), 0.0)
		assertEquals(0.0, MathUtils.round(-0.001, 2), 0.0)
	}

	/**
	 * Array rounding updates every element in place.
	 */
	@Test
	fun arrayRoundingUpdatesEveryElementInPlace() {
		val floatValues = floatArrayOf(1.234567f, -2.345678f)
		val doubleValues = doubleArrayOf(1.234567, -2.345678)

		MathUtils.round(floatValues, 2)
		MathUtils.round(doubleValues, 2)

		assertFloatArrayEquals(floatArrayOf(1.23f, -2.35f), floatValues)
		assertEquals(1.23, doubleValues[0])
		assertEquals(-2.35, doubleValues[1])
	}

	/**
	 * The angle constants hold the Java float values.
	 */
	@Test
	fun angleConstantsHoldTheJavaFloatValues() {
		assertEquals(6.2831855f, MathUtils.TWO_PI)
		assertEquals(3.1415927f, MathUtils.PI)
		assertEquals(1.5707964f, MathUtils.HALF_PI)
		assertEquals(0.017453292f, MathUtils.DEGREES_TO_RADIANS)
		assertEquals(57.295776f, MathUtils.RADIANS_TO_DEGREES)
	}
}