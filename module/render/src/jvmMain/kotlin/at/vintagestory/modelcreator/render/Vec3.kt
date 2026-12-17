package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.sqrt

/**
 * An immutable three-dimensional vector in double precision.
 *
 * The renderer works in the model's X right, Y up, Z toward the viewer convention.
 *
 * @property Double x The component along the X axis.
 * @property Double y The component along the Y axis.
 * @property Double z The component along the Z axis.
 */
data class Vec3(val x: Double = 0.0, val y: Double = 0.0, val z: Double = 0.0) {
	/**
	 * Adds another vector to this one.
	 *
	 * @param Vec3 other The vector to add.
	 * @return Vec3 The component-wise sum.
	 */
	operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

	/**
	 * Subtracts another vector from this one.
	 *
	 * @param Vec3 other The vector to subtract.
	 * @return Vec3 The component-wise difference.
	 */
	operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

	/**
	 * Multiplies every component by a scalar.
	 *
	 * @param Double factor The scalar factor.
	 * @return Vec3 The scaled vector.
	 */
	operator fun times(factor: Double): Vec3 = Vec3(x * factor, y * factor, z * factor)

	/**
	 * Negates every component.
	 *
	 * @return Vec3 The negated vector.
	 */
	operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)

	/**
	 * Computes the dot product with another vector.
	 *
	 * @param Vec3 other The vector to dot with.
	 * @return Double The scalar dot product.
	 */
	fun dot(other: Vec3): Double = x * other.x + y * other.y + z * other.z

	/**
	 * Computes the cross product with another vector.
	 *
	 * @param Vec3 other The vector on the right-hand side.
	 * @return Vec3 The cross product.
	 */
	fun cross(other: Vec3): Vec3 =
		Vec3(
			y * other.z - z * other.y,
			z * other.x - x * other.z,
			x * other.y - y * other.x,
		)

	/**
	 * Returns the Euclidean length.
	 *
	 * @return Double The vector length.
	 */
	fun length(): Double = sqrt(x * x + y * y + z * z)

	/**
	 * Returns a normalized copy when the vector has non-zero length.
	 *
	 * @return Vec3? The unit vector, or null for the zero vector.
	 */
	fun normalizedOrNull(): Vec3? {
		val length = length()

		if (length == 0.0) {
			return null
		}

		return Vec3(x / length, y / length, z / length)
	}

	/**
	 * Converts the vector to single precision for GPU upload.
	 *
	 * @return FloatArray The x, y, z components.
	 */
	fun toFloatArray(): FloatArray = floatArrayOf(x.toFloat(), y.toFloat(), z.toFloat())

	companion object {
		/**
		 * Creates a render vector from a runtime model vector.
		 *
		 * @param Vector3 vector The runtime model vector.
		 * @return Vec3 The equivalent render vector.
		 */
		fun fromRuntime(vector: Vector3): Vec3 = Vec3(vector.x, vector.y, vector.z)
	}
}