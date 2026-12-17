package at.vintagestory.modelcreator.geometry

import kotlin.test.assertEquals

const val FLOAT_TOLERANCE: Float = 1e-5f

/**
 * Asserts that two float arrays hold the same values within a tolerance.
 */
fun assertFloatArrayEquals(expected: FloatArray, actual: FloatArray, tolerance: Float = FLOAT_TOLERANCE) {
	assertEquals(expected.size, actual.size)

	for (index in expected.indices) {
		assertEquals(expected[index], actual[index], tolerance, "element $index")
	}
}

/**
 * Asserts that a matrix holds the same values as an expected array.
 */
fun assertMatrixEquals(expected: FloatArray, actual: Mat4, tolerance: Float = FLOAT_TOLERANCE) {
	assertFloatArrayEquals(expected, actual.toFloatArray(), tolerance)
}

/**
 * Asserts that two quaternions have the same components within a tolerance.
 */
fun assertQuatEquals(expected: Quat, actual: Quat, tolerance: Float = FLOAT_TOLERANCE) {
	assertEquals(expected.x, actual.x, tolerance, "x")
	assertEquals(expected.y, actual.y, tolerance, "y")
	assertEquals(expected.z, actual.z, tolerance, "z")
	assertEquals(expected.w, actual.w, tolerance, "w")
}

/**
 * Asserts that two intrinsic Euler angle triples match within a tolerance.
 */
fun assertIntrinsicEulerEquals(expected: IntrinsicXyzEuler, actual: IntrinsicXyzEuler, tolerance: Double = 1e-6) {
	assertEquals(expected.x, actual.x, tolerance, "x")
	assertEquals(expected.y, actual.y, tolerance, "y")
	assertEquals(expected.z, actual.z, tolerance, "z")
}