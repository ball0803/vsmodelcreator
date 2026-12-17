package at.vintagestory.modelcreator.ui.kit.field

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberFieldMathTest {
	/** Parses a trimmed finite number and rejects non-finite or blank entries. */
	@Test
	fun parseTypedFloatAcceptsFiniteTextAndRejectsNonNumbers() {
		assertEquals(2.5f, parseTypedFloat(" 2.5 "))
		assertEquals(-4f, parseTypedFloat("-4"))
		assertNull(parseTypedFloat(""))
		assertNull(parseTypedFloat("NaN"))
		assertNull(parseTypedFloat("Infinity"))
		assertNull(parseTypedFloat("abc"))
	}

	/** Clamps the bounded fill fraction and returns null for unusable bounds. */
	@Test
	fun numberFieldFillFractionClampsToUnitRangeAndRejectsUnboundedRanges() {
		assertEquals(0f, numberFieldFillFraction(-2f, 0f, 10f))
		assertEquals(0.25f, numberFieldFillFraction(2.5f, 0f, 10f))
		assertEquals(1f, numberFieldFillFraction(12f, 0f, 10f))
		assertNull(numberFieldFillFraction(1f, 0f, Float.POSITIVE_INFINITY))
		assertNull(numberFieldFillFraction(1f, 5f, 5f))
		assertNull(numberFieldFillFraction(1f, 10f, 0f))
	}

	/** Rounds to the requested decimal places, caps storage precision, and rounds whole numbers below one place. */
	@Test
	fun roundToDecimalsRoundsAndCapsStoragePrecision() {
		assertEquals(1.235f, roundToDecimals(1.23456f, 3))
		assertEquals(3f, roundToDecimals(2.6f, 0))
		assertEquals(3f, roundToDecimals(2.6f, -2))
		assertEquals(1.234568f, roundToDecimals(1.23456789f, 12))
	}

	/** Formats a value with fixed fractional width, padding zeroes and preserving the negative sign. */
	@Test
	fun formatDecimalsPadsFixedFractionalWidth() {
		assertEquals("0.500", formatDecimals(0.5f, 3))
		assertEquals("-1.20", formatDecimals(-1.2f, 2))
		assertEquals("4", formatDecimals(3.6f, 0))
		assertEquals("1.234568", formatDecimals(1.2345678f, 12))
	}

	/** Maps drag distance onto step increments and clamps the result to the range. */
	@Test
	fun scrubValueMapsPixelsToStepsAndClampsToRange() {
		val range = -10f..10f

		assertEquals(1f, scrubValue(0f, 6f, 1f, range))
		assertEquals(-1f, scrubValue(0f, -6f, 1f, range))
		assertEquals(3.5f, scrubValue(2f, 9f, 1f, range))
		assertEquals(10f, scrubValue(9f, 60f, 1f, range))
		assertEquals(-10f, scrubValue(-9f, -60f, 1f, range))
	}

	/** Uses the fine step while Shift is held and the ordinary step otherwise. */
	@Test
	fun numberFieldStepMagnitudeUsesFineStepUnderShift() {
		val shift = FieldStepModifiers(shiftPressed = true, ctrlPressed = false, altPressed = false)
		val ctrl = FieldStepModifiers(shiftPressed = false, ctrlPressed = true, altPressed = false)

		assertEquals(0.1f, numberFieldStepMagnitude(shift, step = 1f, fineStep = 0.1f))
		assertEquals(1f, numberFieldStepMagnitude(ctrl, step = 1f, fineStep = 0.1f))
		assertEquals(0.25f, numberFieldStepMagnitude(FieldStepModifiers.None, step = 0.25f, fineStep = 0.1f))
	}

	/** Applies a signed step and clamps the stepped value to the range. */
	@Test
	fun steppedNumberFieldValueAppliesDirectionWithFineStepAndClamps() {
		val range = 0f..10f
		val shift = FieldStepModifiers(shiftPressed = true, ctrlPressed = false, altPressed = false)

		assertEquals(1f, steppedNumberFieldValue(0f, 1, FieldStepModifiers.None, step = 1f, fineStep = 0.1f, range = range))
		assertEquals(0.9f, steppedNumberFieldValue(1f, -1, shift, step = 1f, fineStep = 0.1f, range = range))
		assertEquals(0f, steppedNumberFieldValue(0.05f, -1, shift, step = 1f, fineStep = 0.1f, range = range))
		assertEquals(10f, steppedNumberFieldValue(9.95f, 1, shift, step = 1f, fineStep = 0.1f, range = range))
	}

	/** Clamps values below and above the range to its endpoints. */
	@Test
	fun clampNumberFieldValueClampsToRangeEndpoints() {
		val range = -1f..5f

		assertEquals(-1f, clampNumberFieldValue(-8f, range))
		assertEquals(5f, clampNumberFieldValue(8f, range))
		assertEquals(2f, clampNumberFieldValue(2f, range))
	}
}