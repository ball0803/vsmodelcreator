package at.vintagestory.modelcreator.geometry

/**
 * The scalar helpers the glMatrix port relied on.
 */
object GlMatrixMath {
	/**
	 * Returns the smaller of two values.
	 *
	 * @param Float first The first value.
	 * @param Float second The second value.
	 * @return Float The smaller value.
	 */
	fun min(first: Float, second: Float): Float {
		if (first < second) {
			return first
		}

		return second
	}

	/**
	 * Returns the larger of two values.
	 *
	 * @param Float first The first value.
	 * @param Float second The second value.
	 * @return Float The larger value.
	 */
	fun max(first: Float, second: Float): Float {
		if (first > second) {
			return first
		}

		return second
	}

	/**
	 * Returns the absolute value of a float.
	 *
	 * @param Float value The value to compare with zero.
	 * @return Float The absolute value.
	 */
	fun absolute(value: Float): Float {
		if (value < 0f) {
			return -value
		}

		return value
	}

	/**
	 * Returns the epsilon glMatrix uses for degenerate input checks.
	 *
	 * @return Float One millionth.
	 */
	fun epsilon(): Float = 1f / 1000000f
}