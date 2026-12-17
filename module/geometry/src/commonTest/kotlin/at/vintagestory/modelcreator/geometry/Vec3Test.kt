package at.vintagestory.modelcreator.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Vec3Test {
	/**
	 * The length and dot product follow the Java formulas.
	 */
	@Test
	fun lengthAndDotProductMatchTheJavaFormulas() {
		val vector = Vec3(1f, 2f, 2f)
		val other = Vec3(2f, 3f, 4f)

		assertEquals(3f, vector.length())
		assertEquals(16f, vector.dot(other))
		assertEquals(16f, vector.dot(floatArrayOf(2f, 3f, 4f)))
	}

	/**
	 * Addition and scaling return new vectors without mutating the original.
	 */
	@Test
	fun additionAndScalingReturnNewVectors() {
		val original = Vec3(1f, 2f, 3f)

		assertEquals(Vec3(3f, 5f, 7f), original.add(2f, 3f, 4f))
		assertEquals(Vec3(2f, 4f, 6f), original.multiply(2f))
		assertEquals(Vec3(1f, 2f, 3f), original)
	}

	/**
	 * Normalizing produces a unit vector and leaves the original untouched.
	 */
	@Test
	fun normalizedVectorHasUnitLengthAndDoesNotMutateOriginal() {
		val original = Vec3(3f, 4f, 0f)
		val normalized = original.normalized()

		assertEquals(1f, normalized.length(), 1e-6f)
		assertEquals(0.6f, normalized.x, 1e-6f)
		assertEquals(0.8f, normalized.y, 1e-6f)
		assertEquals(0f, normalized.z, 1e-6f)
		assertEquals(Vec3(3f, 4f, 0f), original)
	}

	/**
	 * Distance reproduces the Java projection bug that reads the x component for the y and z subtrahends.
	 */
	@Test
	fun distanceReproducesTheJavaProjectionBug() {
		val first = Vec3(1f, 2f, 3f)
		val second = Vec3(4f, 5f, 6f)

		assertEquals(4.2426405f, first.distance(second), 1e-6f)
	}

	/**
	 * Reducing by an amount moves each coordinate toward zero without crossing it.
	 */
	@Test
	fun reduceByMovesCoordinatesTowardZeroWithoutCrossingIt() {
		val vector = Vec3(2f, -3f, 0.5f)

		assertEquals(Vec3(1f, -2f, 0f), vector.reduceBy(1f))
	}

	/**
	 * Array conversion writes and reads the first three components.
	 */
	@Test
	fun arrayConversionRoundTripsTheThreeComponents() {
		val vector = Vec3(1.5f, -2.5f, 3.5f)
		val output = FloatArray(5)

		vector.toArray(output)

		assertEquals(1.5f, output[0])
		assertEquals(-2.5f, output[1])
		assertEquals(3.5f, output[2])
		assertEquals(0f, output[3])
		assertTrue(vector.toArray().contentEquals(floatArrayOf(1.5f, -2.5f, 3.5f)))
		assertEquals(vector, Vec3.fromArray(floatArrayOf(1.5f, -2.5f, 3.5f, 99f)))
	}
}