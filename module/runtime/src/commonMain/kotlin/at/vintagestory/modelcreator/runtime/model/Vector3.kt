package at.vintagestory.modelcreator.runtime.model

/**
 * A three-dimensional point or direction in model space.
 *
 * The world is X right, Y up, and Z toward the viewer, the Minecraft and Vintage Story block
 * convention.
 *
 * @property Double x The horizontal coordinate along the X axis.
 * @property Double y The vertical coordinate along the Y axis.
 * @property Double z The depth coordinate along the Z axis.
 */
data class Vector3(val x: Double, val y: Double, val z: Double) {
	/**
	 * Computes the dot product with another vector.
	 *
	 * @param Vector3 other The vector to dot with.
	 * @return Double The scalar dot product.
	 */
	fun dot(other: Vector3): Double = x * other.x + y * other.y + z * other.z
}