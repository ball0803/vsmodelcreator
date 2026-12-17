package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A world-space ray with an origin and a direction.
 *
 * @property Vec3 origin The ray origin.
 * @property Vec3 direction The ray direction, normally unit length.
 */
data class Ray(val origin: Vec3, val direction: Vec3) {
	/**
	 * Returns the point at a distance along the ray.
	 *
	 * @param Double distance The distance along the direction.
	 * @return Vec3 The point on the ray.
	 */
	fun pointAt(distance: Double): Vec3 = origin + direction * distance
}

/**
 * One picked face.
 *
 * @property ElementId elementId The hit element id.
 * @property BlockFacing side The hit face side.
 * @property Double distance The positive distance from the ray origin.
 * @property Vec3 point The world-space intersection point.
 */
data class PickHit(val elementId: ElementId, val side: BlockFacing, val distance: Double, val point: Vec3)

/**
 * Resolves picking from a ray against the emitted mesh geometry.
 */
object Picking {
	/**
	 * Tests a ray against an axis-aligned box with the slab method.
	 *
	 * @param Ray ray The ray to test.
	 * @param Box3 box The box to test.
	 * @param Double maxDistance The farthest accepted hit distance.
	 * @return Double? The nearest non-negative hit distance, or null when missed.
	 */
	fun rayBoxIntersection(ray: Ray, box: Box3, maxDistance: Double = Double.POSITIVE_INFINITY): Double? {
		var nearDistance = 0.0
		var farDistance = maxDistance
		val origin = doubleArrayOf(ray.origin.x, ray.origin.y, ray.origin.z)
		val direction = doubleArrayOf(ray.direction.x, ray.direction.y, ray.direction.z)
		val minimum = doubleArrayOf(box.minimum.x, box.minimum.y, box.minimum.z)
		val maximum = doubleArrayOf(box.maximum.x, box.maximum.y, box.maximum.z)

		for (axis in 0 until 3) {
			val axisOrigin = origin[axis]
			val axisDirection = direction[axis]
			val axisMinimum = minimum[axis]
			val axisMaximum = maximum[axis]

			if (abs(axisDirection) < 1e-12) {
				if (axisOrigin < axisMinimum || axisOrigin > axisMaximum) {
					return null
				}
			} else {
				var axisNear = (axisMinimum - axisOrigin) / axisDirection
				var axisFar = (axisMaximum - axisOrigin) / axisDirection

				if (axisNear > axisFar) {
					val swap = axisNear
					axisNear = axisFar
					axisFar = swap
				}

				nearDistance = max(nearDistance, axisNear)
				farDistance = min(farDistance, axisFar)

				if (nearDistance > farDistance) {
					return null
				}
			}
		}

		return nearDistance
	}

	/**
	 * Finds the nearest face hit by a ray.
	 *
	 * @param ModelMesh mesh The mesh to test.
	 * @param Ray ray The ray in the mesh's coordinate space.
	 * @param Double maxDistance The farthest accepted hit distance.
	 * @return PickHit? The nearest face hit, or null when no face intersects.
	 */
	fun pick(mesh: ModelMesh, ray: Ray, maxDistance: Double = Double.POSITIVE_INFINITY): PickHit? {
		var bestHit: PickHit? = null
		var bestDistance = maxDistance

		for (face in mesh.faces) {
			val first = face.firstVertexIndex
			val vertex0 = mesh.vertices[first].position
			val vertex1 = mesh.vertices[first + 1].position
			val vertex2 = mesh.vertices[first + 2].position
			val vertex3 = mesh.vertices[first + 3].position
			val triangleHits =
				listOf(
					triangleIntersection(ray, vertex0, vertex1, vertex2),
					triangleIntersection(ray, vertex0, vertex2, vertex3),
				)

			for (distance in triangleHits) {
				if (distance != null && distance >= 0.0 && distance < bestDistance) {
					bestDistance = distance
					bestHit = PickHit(face.elementId, face.side, distance, ray.pointAt(distance))
				}
			}
		}

		return bestHit
	}

	/**
	 * Tests a ray against one triangle without back-face culling.
	 *
	 * @param Ray ray The ray to test.
	 * @param Vec3 vertex0 The first triangle corner.
	 * @param Vec3 vertex1 The second triangle corner.
	 * @param Vec3 vertex2 The third triangle corner.
	 * @return Double? The hit distance, or null when missed.
	 */
	private fun triangleIntersection(ray: Ray, vertex0: Vec3, vertex1: Vec3, vertex2: Vec3): Double? {
		val edge01 = vertex1 - vertex0
		val edge02 = vertex2 - vertex0
		val perpendicular = ray.direction.cross(edge02)
		val determinant = edge01.dot(perpendicular)

		if (abs(determinant) < 1e-12) {
			return null
		}

		val inverseDeterminant = 1.0 / determinant
		val originDelta = ray.origin - vertex0
		val barycentricU = originDelta.dot(perpendicular) * inverseDeterminant

		if (barycentricU < 0.0 || barycentricU > 1.0) {
			return null
		}

		val cross = originDelta.cross(edge01)
		val barycentricV = ray.direction.dot(cross) * inverseDeterminant

		if (barycentricV < 0.0 || barycentricU + barycentricV > 1.0) {
			return null
		}

		val distance = edge02.dot(cross) * inverseDeterminant

		if (distance < 0.0) {
			return null
		}

		return distance
	}
}