package at.vintagestory.modelcreator.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuatTest {
	/**
	 * Yaw, pitch, and roll convert to the Java reference quaternion.
	 */
	@Test
	fun toQuaternionMatchesTheJavaReference() {
		val quaternion = toQuaternion(0.3, 0.5, 0.7)

		assertQuatEquals(Quat(0.29377717f, 0.2794439f, 0.05213241f, 0.91262716f), quaternion)
	}

	/**
	 * Intrinsic x, y, and z angles convert to the Java reference quaternion.
	 */
	@Test
	fun intrinsicXyzToQuaternionMatchesTheJavaReference() {
		val quaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)

		assertQuatEquals(Quat(0.05213241f, 0.2794439f, 0.29377717f, 0.91262716f), quaternion)
	}

	/**
	 * Euler angles and quaternions round-trip in both representations.
	 */
	@Test
	fun eulerAndQuaternionRoundTripInBothDirections() {
		val intrinsicQuaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)
		val intrinsicAngles = toIntrinsicXyzEuler(intrinsicQuaternion)

		assertIntrinsicEulerEquals(IntrinsicXyzEuler(0.3, 0.5, 0.7), intrinsicAngles)
		assertQuatEquals(
			intrinsicQuaternion,
			intrinsicXyzToQuaternion(intrinsicAngles.x, intrinsicAngles.y, intrinsicAngles.z),
		)

		val eulerQuaternion = toQuaternion(0.3, 0.5, 0.7)
		val eulerAngles = toEulerAngles(eulerQuaternion)

		assertEquals(0.3, eulerAngles.yaw, 1e-6)
		assertEquals(0.5, eulerAngles.pitch, 1e-6)
		assertEquals(0.7, eulerAngles.roll, 1e-6)
		assertQuatEquals(eulerQuaternion, toQuaternion(eulerAngles.yaw, eulerAngles.pitch, eulerAngles.roll))
	}

	/**
	 * ToEulerAngles and ToIntrinsicXYZEuler match the Java reference values.
	 */
	@Test
	fun eulerAngleConversionsMatchTheJavaReference() {
		val quaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)
		val euler = toEulerAngles(quaternion)

		assertEquals(0.6999999949528862, euler.yaw, 1e-9)
		assertEquals(0.4999999784642665, euler.pitch, 1e-9)
		assertEquals(0.30000000235265273, euler.roll, 1e-9)
		assertIntrinsicEulerEquals(
			IntrinsicXyzEuler(0.30000000235265273, 0.4999999784642665, 0.6999999949528862),
			toIntrinsicXyzEuler(quaternion),
			1e-9,
		)
	}

	/**
	 * Axis and angle conversions match the Java reference and round-trip through the representations.
	 */
	@Test
	fun axisAngleConversionsMatchTheJavaReferenceAndRoundTrip() {
		val quaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)
		val axisAngle = toAxisAngle(quaternion)

		assertEquals(0.12752765f, axisAngle.axis.x, 1e-6f)
		assertEquals(0.6835829f, axisAngle.axis.y, 1e-6f)
		assertEquals(0.71864533f, axisAngle.axis.z, 1e-6f)
		assertEquals(0.8422621681809509, axisAngle.angle, 1e-9)
		assertQuatEquals(Quat(0.05213241f, 0.2794439f, 0.29377717f, 0.91262716f), axisAngleToQuaternion(axisAngle))
		assertIntrinsicEulerEquals(
			IntrinsicXyzEuler(0.30000000235265273, 0.4999999784642665, 0.6999999949528862),
			axisAngleToIntrinsicXyzEuler(axisAngle),
			1e-9,
		)

		val fromAngles = intrinsicXyzToAxisAngle(0.3, 0.5, 0.7)

		assertEquals(axisAngle.axis.x, fromAngles.axis.x, 1e-6f)
		assertEquals(axisAngle.axis.y, fromAngles.axis.y, 1e-6f)
		assertEquals(axisAngle.axis.z, fromAngles.axis.z, 1e-6f)
		assertEquals(axisAngle.angle, fromAngles.angle, 1e-9)
	}

	/**
	 * Degenerate quaternions return the positive x axis with a zero or NaN angle.
	 */
	@Test
	fun degenerateQuaternionsReturnPositiveXAxisAndZeroOrNaNAngle() {
		val zero = toAxisAngle(Quat(0f, 0f, 0f, 0f))
		val identity = toAxisAngle(Quat(0f, 0f, 0f, 1f))
		val nonFinite = toAxisAngle(Quat(Float.NaN, 0f, 0f, 0f))

		assertEquals(Vec3(1f, 0f, 0f), zero.axis)
		assertEquals(0.0, zero.angle)
		assertEquals(Vec3(1f, 0f, 0f), identity.axis)
		assertEquals(0.0, identity.angle)
		assertEquals(Vec3(1f, 0f, 0f), nonFinite.axis)
		assertTrue(nonFinite.angle.isNaN())
	}

	/**
	 * MatrixToEuler matches the Java reference, including the transposed matrix layout oddity.
	 */
	@Test
	fun matrixToEulerMatchesTheJavaReferenceIncludingTransposeOddity() {
		val rotated = Mat4.identity().rotateZ(0.5f)!!
		val rotationEuler = matrixToEuler(rotated)

		assertIntrinsicEulerEquals(IntrinsicXyzEuler(0.0, 0.0, -0.5000000449713642), rotationEuler)

		val quaternion = toQuaternion(0.3, 0.5, 0.7)
		val quaternionMatrix = Mat4.fromQuaternion(quaternion)
		val quaternionEuler = matrixToEuler(quaternionMatrix)

		assertIntrinsicEulerEquals(
			IntrinsicXyzEuler(-0.646993854063795, -0.5712533083702673, 0.0821555850005644),
			quaternionEuler,
		)
	}
}