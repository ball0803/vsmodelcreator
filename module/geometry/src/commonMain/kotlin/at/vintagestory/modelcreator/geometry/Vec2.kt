package at.vintagestory.modelcreator.geometry

import kotlin.math.sqrt

/**
 * A two-dimensional vector with float components.
 */
data class Vec2(val x: Float = 0f, val y: Float = 0f) {
	/**
	 * Returns a copy added to another vector.
	 *
	 * @param Vec2 other The vector to add.
	 * @return Vec2 The component-wise sum.
	 */
	fun add(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)

	/**
	 * Returns a copy with another vector subtracted.
	 *
	 * @param Vec2 other The vector to subtract.
	 * @return Vec2 The component-wise difference.
	 */
	fun subtract(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)

	/**
	 * Returns a copy multiplied component-wise by another vector.
	 *
	 * @param Vec2 other The vector to multiply by.
	 * @return Vec2 The component-wise product.
	 */
	fun multiply(other: Vec2): Vec2 = Vec2(x * other.x, y * other.y)

	/**
	 * Returns a copy divided component-wise by another vector.
	 *
	 * @param Vec2 other The vector to divide by.
	 * @return Vec2 The component-wise quotient.
	 */
	fun divide(other: Vec2): Vec2 = Vec2(x / other.x, y / other.y)

	/**
	 * Returns the component-wise minimum with another vector.
	 *
	 * @param Vec2 other The other vector.
	 * @return Vec2 A vector holding the smaller component of each pair.
	 */
	fun min(other: Vec2): Vec2 = Vec2(GlMatrixMath.min(x, other.x), GlMatrixMath.min(y, other.y))

	/**
	 * Returns the component-wise maximum with another vector.
	 *
	 * @param Vec2 other The other vector.
	 * @return Vec2 A vector holding the larger component of each pair.
	 */
	fun max(other: Vec2): Vec2 = Vec2(GlMatrixMath.max(x, other.x), GlMatrixMath.max(y, other.y))

	/**
	 * Returns a copy scaled by a scalar.
	 *
	 * @param Float scalar The scale factor.
	 * @return Vec2 The scaled vector.
	 */
	fun scale(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)

	/**
	 * Returns a copy added to a scaled copy of another vector.
	 *
	 * @param Vec2 other The vector to scale before adding.
	 * @param Float scale The scale factor for the other vector.
	 * @return Vec2 The sum of this vector and the scaled other vector.
	 */
	fun scaleAndAdd(other: Vec2, scale: Float): Vec2 = Vec2(x + other.x * scale, y + other.y * scale)

	/**
	 * Returns the Euclidean distance to another vector.
	 *
	 * @param Vec2 other The vector to measure to.
	 * @return Float The distance.
	 */
	fun distance(other: Vec2): Float {
		val deltaX = other.x - x
		val deltaY = other.y - y

		return sqrt((deltaX * deltaX + deltaY * deltaY).toDouble()).toFloat()
	}

	/**
	 * Returns the squared Euclidean distance to another vector.
	 *
	 * @param Vec2 other The vector to measure to.
	 * @return Float The squared distance.
	 */
	fun squaredDistance(other: Vec2): Float {
		val deltaX = other.x - x
		val deltaY = other.y - y

		return deltaX * deltaX + deltaY * deltaY
	}

	/**
	 * Returns the Euclidean length of this vector.
	 *
	 * @return Float The length.
	 */
	fun length(): Float = sqrt((x * x + y * y).toDouble()).toFloat()

	/**
	 * Returns the squared Euclidean length of this vector.
	 *
	 * @return Float The squared length.
	 */
	fun squaredLength(): Float = x * x + y * y

	/**
	 * Returns a copy with both components negated.
	 *
	 * @return Vec2 The negated vector.
	 */
	fun negate(): Vec2 = Vec2(-x, -y)

	/**
	 * Returns a normalized copy.
	 *
	 * The Java glMatrix code left the output untouched for a zero-length vector; this returns the same
	 * zero vector unchanged.
	 *
	 * @return Vec2 A unit-length copy, or this zero vector unchanged.
	 */
	fun normalized(): Vec2 {
		if (squaredLength() > 0f) {
			val inverseLength = 1f / sqrt(squaredLength().toDouble()).toFloat()

			return Vec2(x * inverseLength, y * inverseLength)
		}

		return Vec2(x, y)
	}

	/**
	 * Returns the dot product with another vector.
	 *
	 * @param Vec2 other The other vector.
	 * @return Float The dot product.
	 */
	fun dot(other: Vec2): Float = x * other.x + y * other.y

	/**
	 * Returns the two-dimensional cross product embedded in a three-dimensional vector.
	 *
	 * @param Vec2 other The other vector.
	 * @return Vec3 A vector holding the cross product on the z axis.
	 */
	fun cross(other: Vec2): Vec3 {
		val crossZ = x * other.y - y * other.x

		return Vec3(0f, 0f, crossZ)
	}

	/**
	 * Returns a linear interpolation toward another vector.
	 *
	 * @param Vec2 other The vector to interpolate toward.
	 * @param Float amount The interpolation amount, from zero to one.
	 * @return Vec2 The interpolated vector.
	 */
	fun lerp(other: Vec2, amount: Float): Vec2 {
		val startX = x
		val startY = y

		return Vec2(startX + amount * (other.x - startX), startY + amount * (other.y - startY))
	}

	/**
	 * Transforms this vector with a two-by-two matrix array.
	 *
	 * @param FloatArray matrix The four values of the matrix.
	 * @return Vec2 The transformed vector.
	 */
	fun transformMat2(matrix: FloatArray): Vec2 {
		val vectorX = x
		val vectorY = y

		return Vec2(matrix[0] * vectorX + matrix[2] * vectorY, matrix[1] * vectorX + matrix[3] * vectorY)
	}

	/**
	 * Transforms this vector with a two-by-three matrix array.
	 *
	 * @param FloatArray matrix The six values of the matrix.
	 * @return Vec2 The transformed vector.
	 */
	fun transformMat2d(matrix: FloatArray): Vec2 {
		val vectorX = x
		val vectorY = y

		return Vec2(
			matrix[0] * vectorX + matrix[2] * vectorY + matrix[4],
			matrix[1] * vectorX + matrix[3] * vectorY + matrix[5],
		)
	}

	/**
	 * Transforms this vector with a three-by-three matrix array.
	 *
	 * @param FloatArray matrix The nine values of the matrix.
	 * @return Vec2 The transformed vector.
	 */
	fun transformMat3(matrix: FloatArray): Vec2 {
		val vectorX = x
		val vectorY = y

		return Vec2(
			matrix[0] * vectorX + matrix[3] * vectorY + matrix[6],
			matrix[1] * vectorX + matrix[4] * vectorY + matrix[7],
		)
	}

	/**
	 * Transforms this vector with a four-by-four matrix using implicit z zero and w one.
	 *
	 * @param Mat4 matrix The matrix to transform with.
	 * @return Vec2 The transformed vector.
	 */
	fun transformMat4(matrix: Mat4): Vec2 {
		val vectorX = x
		val vectorY = y

		return Vec2(
			matrix[0] * vectorX + matrix[4] * vectorY + matrix[12],
			matrix[1] * vectorX + matrix[5] * vectorY + matrix[13],
		)
	}

	/**
	 * Factories for two-dimensional vectors.
	 */
	companion object {
		/**
		 * Creates a zero vector.
		 *
		 * @return Vec2 A vector with both components zero.
		 */
		fun create(): Vec2 = Vec2(0f, 0f)

		/**
		 * Creates a vector from two explicit components.
		 *
		 * @param Float x The x component.
		 * @param Float y The y component.
		 * @return Vec2 A vector holding the two values.
		 */
		fun fromValues(x: Float, y: Float): Vec2 = Vec2(x, y)
	}
}