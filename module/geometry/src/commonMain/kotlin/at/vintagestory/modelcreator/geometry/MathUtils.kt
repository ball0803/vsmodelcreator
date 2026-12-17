package at.vintagestory.modelcreator.geometry

/**
 * Rounding helpers and angle constants ported from GameMath and VecUtil.
 */
object MathUtils {
	/** One full turn in radians. */
	const val TWO_PI: Float = 6.2831855f

	/** Pi in radians. */
	const val PI: Float = 3.1415927f

	/** Half a turn in radians. */
	const val HALF_PI: Float = 1.5707964f

	/** Degrees-to-radians conversion factor. */
	const val DEGREES_TO_RADIANS: Float = 0.017453292f

	/** Radians-to-degrees conversion factor. */
	const val RADIANS_TO_DEGREES: Float = 57.295776f

	/**
	 * Rounds a float to the given number of decimal places using half-even rounding.
	 *
	 * The Java implementation delegated to BigDecimal.setScale with RoundingMode.HALF_EVEN; this uses the
	 * exact binary value's decimal expansion so ties round the same way without platform decimal types.
	 *
	 * @param Float value The value to round.
	 * @param Int digits The number of decimal places to keep; negative values round left of the decimal point.
	 * @return Float The rounded value.
	 */
	fun round(value: Float, digits: Int): Float = roundToDecimalText(value.toDouble(), digits).toFloat()

	/**
	 * Rounds a double to the given number of decimal places using half-even rounding.
	 *
	 * @param Double value The value to round.
	 * @param Int digits The number of decimal places to keep; negative values round left of the decimal point.
	 * @return Double The rounded value.
	 */
	fun round(value: Double, digits: Int): Double = roundToDecimalText(value, digits).toDouble()

	/**
	 * Rounds every value in a float array in place.
	 *
	 * The array is mutated because the Java helper did and the caller owns the work buffer.
	 *
	 * @param FloatArray values The array to round in place.
	 * @param Int digits The number of decimal places to keep.
	 */
	fun round(values: FloatArray, digits: Int) {
		for (index in values.indices) {
			values[index] = round(values[index], digits)
		}
	}

	/**
	 * Rounds every value in a double array in place.
	 *
	 * The array is mutated because the Java helper did and the caller owns the work buffer.
	 *
	 * @param DoubleArray values The array to round in place.
	 * @param Int digits The number of decimal places to keep.
	 */
	fun round(values: DoubleArray, digits: Int) {
		for (index in values.indices) {
			values[index] = round(values[index], digits)
		}
	}

	/**
	 * Rounds a finite value to the given decimal places and returns the rounded decimal text.
	 *
	 * The binary double is decomposed into its exact mantissa and power of two, converted to its exact
	 * decimal expansion, and rounded there, matching BigDecimal's rounding of the exact binary value.
	 *
	 * @param Double value The finite value to round.
	 * @param Int digits The number of decimal places to keep.
	 * @return String The rounded value written as decimal text.
	 */
	private fun roundToDecimalText(value: Double, digits: Int): String {
		if (!value.isFinite()) {
			throw IllegalArgumentException("Cannot round a non-finite value.")
		}

		if (value == 0.0) {
			return "0"
		}

		val negative = value < 0.0
		val magnitude = if (negative) -value else value
		var normalized = magnitude
		var exponent = 0

		while (normalized >= 2.0) {
			normalized /= 2.0
			exponent += 1
		}

		while (normalized < 1.0) {
			normalized *= 2.0
			exponent -= 1
		}

		var mantissa = 1L
		var fraction = normalized - 1.0

		for (bitIndex in 0 until 52) {
			fraction *= 2.0
			mantissa *= 2L

			if (fraction >= 1.0) {
				mantissa += 1L
				fraction -= 1.0
			}
		}

		val powerOfTwo = exponent - 52
		var decimalDigits = mantissa.toString()

		if (powerOfTwo >= 0) {
			repeat(powerOfTwo) {
				decimalDigits = multiplyDecimalBy(decimalDigits, 2)
			}

			return roundDecimal(negative, decimalDigits, "", digits)
		}

		val fractionalDigitsCount = -powerOfTwo
		repeat(fractionalDigitsCount) {
			decimalDigits = multiplyDecimalBy(decimalDigits, 5)
		}

		val padded = decimalDigits.padStart(fractionalDigitsCount + 1, '0')
		val integerDigits = padded.substring(0, padded.length - fractionalDigitsCount)
		val fractionalDigits = padded.substring(padded.length - fractionalDigitsCount)

		return roundDecimal(negative, integerDigits, fractionalDigits, digits)
	}

	/**
	 * Rounds an exact non-negative decimal expansion to the given number of decimal places.
	 *
	 * @param Boolean negative Whether the value carries a minus sign.
	 * @param String integerDigits The integer part before rounding.
	 * @param String fractionalDigits The fractional part before rounding.
	 * @param Int digits The number of decimal places to keep; negative values round left of the decimal point.
	 * @return String The rounded value written as signed decimal text.
	 */
	private fun roundDecimal(negative: Boolean, integerDigits: String, fractionalDigits: String, digits: Int): String {
		val canonicalInteger = integerDigits.trimStart('0').ifEmpty { "0" }
		val roundedMagnitude: String

		if (digits >= 0) {
			val retainedFraction = fractionalDigits.padEnd(digits, '0').take(digits)
			val nextDigit = fractionalDigits.getOrNull(digits)?.let { character -> character - '0' } ?: 0
			val hasMoreNonZero =
				digits + 1 < fractionalDigits.length &&
					fractionalDigits.substring(digits + 1).any { character -> character != '0' }
			var combined = canonicalInteger + retainedFraction
			val roundUp =
				when {
					nextDigit > 5 -> true
					nextDigit < 5 -> false
					hasMoreNonZero -> true
					else -> (combined.last() - '0') % 2 == 1
				}

			if (roundUp) {
				combined = incrementDecimalDigits(combined)
			}

			if (digits == 0) {
				roundedMagnitude = combined
			} else {
				val splitIndex = combined.length - digits
				roundedMagnitude = combined.substring(0, splitIndex) + "." + combined.substring(splitIndex)
			}
		} else {
			val places = -digits
			val paddedInteger = canonicalInteger.padStart(places + 1, '0')
			val retained = paddedInteger.dropLast(places)
			val removed = paddedInteger.takeLast(places) + fractionalDigits
			val nextDigit = removed[0] - '0'
			val hasMoreNonZero = removed.length > 1 && removed.substring(1).any { character -> character != '0' }
			var combined = retained
			val roundUp =
				when {
					nextDigit > 5 -> true
					nextDigit < 5 -> false
					hasMoreNonZero -> true
					else -> (combined.last() - '0') % 2 == 1
				}

			if (roundUp) {
				combined = incrementDecimalDigits(combined)
			}

			val canonicalCombined = combined.trimStart('0').ifEmpty { "0" }
			roundedMagnitude = if (canonicalCombined == "0") "0" else canonicalCombined + "0".repeat(places)
		}

		val isZero = roundedMagnitude.none { character -> character in '1'..'9' }

		if (negative && !isZero) {
			return "-$roundedMagnitude"
		}

		return roundedMagnitude
	}

	/**
	 * Multiplies a non-negative decimal digit string by a small integer.
	 *
	 * @param String decimal The decimal digits to multiply.
	 * @param Int multiplier The small positive multiplier.
	 * @return String The decimal product.
	 */
	private fun multiplyDecimalBy(decimal: String, multiplier: Int): String {
		val characters = CharArray(decimal.length)
		var carry = 0

		for (index in decimal.indices.reversed()) {
			val product = (decimal[index] - '0') * multiplier + carry
			characters[index] = ('0'.code + product % 10).toChar()
			carry = product / 10
		}

		val prefix = if (carry > 0) carry.toString() else ""

		return prefix + characters.concatToString()
	}

	/**
	 * Adds one to a non-negative decimal digit string.
	 *
	 * @param String decimal The decimal digits to increment.
	 * @return String The incremented decimal digits.
	 */
	private fun incrementDecimalDigits(decimal: String): String {
		val characters = decimal.toCharArray()
		var index = characters.lastIndex

		while (index >= 0) {
			if (characters[index] != '9') {
				characters[index] = (characters[index].code + 1).toChar()

				return characters.concatToString()
			}

			characters[index] = '0'
			index -= 1
		}

		return "1" + characters.concatToString()
	}
}