package at.vintagestory.modelcreator.geometry

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A three-dimensional vector with float components.
 */
data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
	/**
	 * Returns the Euclidean length of this vector.
	 *
	 * @return Float The length of the vector.
	 */
	fun length(): Float = sqrt((x * x + y * y + z * z).toDouble()).toFloat()

	/**
	 * Returns the dot product with another vector.
	 *
	 * @param Vec3 other The other vector.
	 * @return Float The dot product.
	 */
	fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

	/**
	 * Returns the dot product with the first three entries of an array.
	 *
	 * @param FloatArray vector The array holding the other vector.
	 * @return Float The dot product.
	 */
	fun dot(vector: FloatArray): Float = x * vector[0] + y * vector[1] + z * vector[2]

	/**
	 * Returns a copy translated by the given offsets.
	 *
	 * @param Float x The x offset.
	 * @param Float y The y offset.
	 * @param Float z The z offset.
	 * @return Vec3 A new translated vector.
	 */
	fun add(x: Float, y: Float, z: Float): Vec3 = Vec3(this.x + x, this.y + y, this.z + z)

	/**
	 * Returns a copy scaled by a scalar.
	 *
	 * @param Float multiplier The scale factor.
	 * @return Vec3 A new scaled vector.
	 */
	fun multiply(multiplier: Float): Vec3 = Vec3(x * multiplier, y * multiplier, z * multiplier)

	/**
	 * Returns a normalized copy.
	 *
	 * The Java Normalize and NormalizedCopy both computed this same vector; the immutable type collapses
	 * them into one function.
	 *
	 * @return Vec3 A new vector with unit length, or a vector of NaNs when this vector has zero length.
	 */
	fun normalized(): Vec3 {
		val vectorLength = length()

		return Vec3(x / vectorLength, y / vectorLength, z / vectorLength)
	}

	/**
	 * Returns the distance to another vector.
	 *
	 * This reproduces the Java implementation's bug, which subtracts the other vector's x component from
	 * the y and z differences instead of subtracting its y and z components.
	 *
	 * @param Vec3 other The vector to measure to.
	 * @return Float The distance, including the Java bug.
	 */
	fun distance(other: Vec3): Float =
		sqrt(
			(
				(x - other.x) * (x - other.x) +
					(y - other.x) * (y - other.y) +
					(z - other.x) * (z - other.z)
			).toDouble(),
		).toFloat()

	/**
	 * Returns a copy with each coordinate reduced toward zero by the given amount.
	 *
	 * The Java method required a positive amount; a non-positive amount would move coordinates away from
	 * zero, which this preserves.
	 *
	 * @param Float amount The amount to subtract from each coordinate's magnitude.
	 * @return Vec3 A new vector with each coordinate reduced toward zero.
	 */
	fun reduceBy(amount: Float): Vec3 =
		Vec3(
			if (x > 0f) max(0f, x - amount) else min(0f, x + amount),
			if (y > 0f) max(0f, y - amount) else min(0f, y + amount),
			if (z > 0f) max(0f, z - amount) else min(0f, z + amount),
		)

	/**
	 * Writes this vector's components into a three-element array.
	 *
	 * @param FloatArray output The array to write into.
	 */
	fun toArray(output: FloatArray) {
		output[0] = x
		output[1] = y
		output[2] = z
	}

	/**
	 * Returns this vector's components in a new three-element array.
	 *
	 * @return FloatArray A new array holding the three components.
	 */
	fun toArray(): FloatArray {
		val data = FloatArray(3)
		toArray(data)

		return data
	}

	/**
	 * Factories for vectors built from other representations.
	 */
	companion object {
		/**
		 * Creates a vector from the first three entries of an array.
		 *
		 * @param FloatArray vector The array holding the components.
		 * @return Vec3 A vector with the first three entries.
		 */
		fun fromArray(vector: FloatArray): Vec3 = Vec3(vector[0], vector[1], vector[2])
	}
}