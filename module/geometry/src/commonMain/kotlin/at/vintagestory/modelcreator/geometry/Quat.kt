package at.vintagestory.modelcreator.geometry

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tolerance QUtil used when judging degenerate quaternions.
 */
const val EPSILON: Double = 0.000001

/**
 * A quaternion with float components; the component order matches the Java LWJGL type.
 */
@Suppress("ktlint:vsmc:no-single-letter-name")
data class Quat(val x: Float, val y: Float, val z: Float, val w: Float) {
	/**
	 * Returns a normalized copy.
	 *
	 * This matches LWJGL's Vector.normalise: the length is computed from the float components, a zero
	 * length throws, and each component is multiplied by the reciprocal length.
	 *
	 * @return Quat The normalized quaternion.
	 * @throws IllegalStateException When the quaternion has zero length.
	 */
	fun normalized(): Quat {
		val lengthSquared = x * x + y * y + z * z + w * w
		val length = sqrt(lengthSquared.toDouble()).toFloat()

		if (length == 0f) {
			throw IllegalStateException("Zero length vector")
		}

		val inverseLength = 1f / length

		return Quat(x * inverseLength, y * inverseLength, z * inverseLength, w * inverseLength)
	}
}

/**
 * Converts yaw, pitch, and roll to a normalized quaternion.
 *
 * The Java comment names the axes yaw around z, pitch around y, and roll around x.
 *
 * @param Double yaw The yaw angle in radians.
 * @param Double pitch The pitch angle in radians.
 * @param Double roll The roll angle in radians.
 * @return Quat The normalized quaternion.
 */
fun toQuaternion(yaw: Double, pitch: Double, roll: Double): Quat {
	val cosYaw = cos(yaw * 0.5)
	val sinYaw = sin(yaw * 0.5)
	val cosPitch = cos(pitch * 0.5)
	val sinPitch = sin(pitch * 0.5)
	val cosRoll = cos(roll * 0.5)
	val sinRoll = sin(roll * 0.5)

	val quaternionW = cosYaw * cosPitch * cosRoll + sinYaw * sinPitch * sinRoll
	val quaternionX = cosYaw * cosPitch * sinRoll - sinYaw * sinPitch * cosRoll
	val quaternionY = sinYaw * cosPitch * sinRoll + cosYaw * sinPitch * cosRoll
	val quaternionZ = sinYaw * cosPitch * cosRoll - cosYaw * sinPitch * sinRoll
	val quaternion = Quat(quaternionX.toFloat(), quaternionY.toFloat(), quaternionZ.toFloat(), quaternionW.toFloat())

	return quaternion.normalized()
}

/**
 * Converts intrinsic x, y, and z Euler angles to a Hamilton quaternion.
 *
 * The Java implementation did not normalize the result; that is preserved.
 *
 * @param Double alpha The intrinsic x angle in radians.
 * @param Double beta The intrinsic y angle in radians.
 * @param Double gamma The intrinsic z angle in radians.
 * @return Quat The unnormalized quaternion.
 */
fun intrinsicXyzToQuaternion(alpha: Double, beta: Double, gamma: Double): Quat {
	val cosAlpha = cos(alpha * 0.5)
	val sinAlpha = sin(alpha * 0.5)
	val cosBeta = cos(beta * 0.5)
	val sinBeta = sin(beta * 0.5)
	val cosGamma = cos(gamma * 0.5)
	val sinGamma = sin(gamma * 0.5)

	val quaternionW = cosAlpha * cosBeta * cosGamma + sinAlpha * sinBeta * sinGamma
	val quaternionX = sinAlpha * cosBeta * cosGamma - cosAlpha * sinBeta * sinGamma
	val quaternionY = cosAlpha * sinBeta * cosGamma + sinAlpha * cosBeta * sinGamma
	val quaternionZ = cosAlpha * cosBeta * sinGamma - sinAlpha * sinBeta * cosGamma

	return Quat(quaternionX.toFloat(), quaternionY.toFloat(), quaternionZ.toFloat(), quaternionW.toFloat())
}

/**
 * Converts a quaternion to yaw, pitch, and roll Euler angles.
 *
 * @param Quat quaternion The quaternion to convert.
 * @return EulerAngles The yaw, pitch, and roll angles in radians.
 */
fun toEulerAngles(quaternion: Quat): EulerAngles {
	val sinRollComponent = quaternion.w * quaternion.x + quaternion.y * quaternion.z
	val sinRoll = 2.0 * sinRollComponent.toDouble()
	val cosRollComponent = quaternion.x * quaternion.x + quaternion.y * quaternion.y
	val cosRoll = 1.0 - 2.0 * cosRollComponent.toDouble()
	val roll = atan2(sinRoll, cosRoll)

	val sinPitchComponent = quaternion.w * quaternion.y - quaternion.z * quaternion.x
	val sinPitch = 2.0 * sinPitchComponent.toDouble()
	val pitch =
		if (abs(sinPitch) >= 1.0) {
			PI / 2.0 * sign(sinPitch)
		} else {
			asin(sinPitch)
		}

	val sinYawComponent = quaternion.w * quaternion.z + quaternion.x * quaternion.y
	val sinYaw = 2.0 * sinYawComponent.toDouble()
	val cosYawComponent = quaternion.y * quaternion.y + quaternion.z * quaternion.z
	val cosYaw = 1.0 - 2.0 * cosYawComponent.toDouble()
	val yaw = atan2(sinYaw, cosYaw)

	return EulerAngles(yaw, pitch, roll)
}

/**
 * Converts a quaternion to intrinsic x, y, and z Euler angles.
 *
 * The Java implementation took the yaw, pitch, and roll array and swapped its first and third entries;
 * the named fields make that result explicit.
 *
 * @param Quat quaternion The quaternion to convert.
 * @return IntrinsicXyzEuler The intrinsic x, y, and z angles in radians.
 */
fun toIntrinsicXyzEuler(quaternion: Quat): IntrinsicXyzEuler {
	val angles = toEulerAngles(quaternion)

	return IntrinsicXyzEuler(x = angles.roll, y = angles.pitch, z = angles.yaw)
}

/**
 * Converts a quaternion to an axis and an angle.
 *
 * This reproduces the Java edge cases: a non-finite squared length returns a NaN angle, and a zero or
 * tiny rotation returns the positive x axis with a zero angle.
 *
 * @param Quat quaternion The quaternion to convert.
 * @return AxisAngle The rotation axis and angle in radians.
 */
fun toAxisAngle(quaternion: Quat): AxisAngle {
	var quaternionX = quaternion.x.toDouble()
	var quaternionY = quaternion.y.toDouble()
	var quaternionZ = quaternion.z.toDouble()
	var quaternionW = quaternion.w.toDouble()
	val squaredLength = quaternionW * quaternionW + quaternionX * quaternionX + quaternionY * quaternionY + quaternionZ * quaternionZ

	if (!squaredLength.isFinite()) {
		return AxisAngle(Vec3(1f, 0f, 0f), Double.NaN)
	}

	if (squaredLength < EPSILON) {
		return AxisAngle(Vec3(1f, 0f, 0f), 0.0)
	}

	if (squaredLength != 1.0) {
		val scaleFactor = sqrt(squaredLength)
		quaternionW /= scaleFactor
		quaternionX /= scaleFactor
		quaternionY /= scaleFactor
		quaternionZ /= scaleFactor
	}

	val axisLengthSquared = quaternionX * quaternionX + quaternionY * quaternionY + quaternionZ * quaternionZ

	if (axisLengthSquared < EPSILON) {
		return AxisAngle(Vec3(1f, 0f, 0f), 0.0)
	}

	val axisLength = sqrt(axisLengthSquared)
	val axis =
		Vec3(
			(quaternionX / axisLength).toFloat(),
			(quaternionY / axisLength).toFloat(),
			(quaternionZ / axisLength).toFloat(),
		)
	quaternionW = max(min(quaternionW, 1.0), -1.0)
	val angle = 2.0 * acos(quaternionW)

	return AxisAngle(axis, angle)
}

/**
 * Converts an axis and angle to a quaternion.
 *
 * @param AxisAngle axisAngle The rotation axis and angle in radians.
 * @return Quat The quaternion describing the rotation.
 */
fun axisAngleToQuaternion(axisAngle: AxisAngle): Quat {
	val halfAngle = axisAngle.angle / 2.0
	val sinHalfAngle = sin(halfAngle)
	val quaternionX = (axisAngle.axis.x.toDouble() * sinHalfAngle).toFloat()
	val quaternionY = (axisAngle.axis.y.toDouble() * sinHalfAngle).toFloat()
	val quaternionZ = (axisAngle.axis.z.toDouble() * sinHalfAngle).toFloat()
	val quaternionW = cos(halfAngle).toFloat()

	return Quat(quaternionX, quaternionY, quaternionZ, quaternionW)
}

/**
 * Converts an axis and angle to intrinsic x, y, and z Euler angles.
 *
 * @param AxisAngle axisAngle The rotation axis and angle in radians.
 * @return IntrinsicXyzEuler The intrinsic x, y, and z angles in radians.
 */
fun axisAngleToIntrinsicXyzEuler(axisAngle: AxisAngle): IntrinsicXyzEuler =
	toIntrinsicXyzEuler(axisAngleToQuaternion(axisAngle))

/**
 * Converts intrinsic x, y, and z Euler angles to an axis and angle.
 *
 * @param Double alpha The intrinsic x angle in radians.
 * @param Double beta The intrinsic y angle in radians.
 * @param Double gamma The intrinsic z angle in radians.
 * @return AxisAngle The rotation axis and angle in radians.
 */
fun intrinsicXyzToAxisAngle(alpha: Double, beta: Double, gamma: Double): AxisAngle =
	toAxisAngle(intrinsicXyzToQuaternion(alpha, beta, gamma))

/**
 * Converts a matrix to intrinsic x, y, and z Euler angles.
 *
 * This reproduces a Java oddity: QUtil copied the column-major glMatrix array into LWJGL's row-major
 * matrix fields, which transposed the rotation, so the result is the inverse rotation's Euler angles.
 *
 * @param Mat4 matrix The matrix to convert.
 * @return IntrinsicXyzEuler The intrinsic x, y, and z angles in radians.
 */
fun matrixToEuler(matrix: Mat4): IntrinsicXyzEuler {
	val m00 = matrix[0]
	val m01 = matrix[1]
	val m02 = matrix[2]
	val m10 = matrix[4]
	val m11 = matrix[5]
	val m12 = matrix[6]
	val m20 = matrix[8]
	val m21 = matrix[9]
	val m22 = matrix[10]
	val trace = m00 + m11 + m22
	val quaternionX: Float
	val quaternionY: Float
	val quaternionZ: Float
	val quaternionW: Float

	if (trace >= 0f) {
		val length = sqrt(trace.toDouble() + 1.0).toFloat()
		val inverseLength = 0.5f / length
		quaternionW = length * 0.5f
		quaternionX = (m21 - m12) * inverseLength
		quaternionY = (m02 - m20) * inverseLength
		quaternionZ = (m10 - m01) * inverseLength
	} else {
		val maximum = max(max(m00, m11), m22)

		if (maximum == m00) {
			val length = sqrt((m00 - (m11 + m22)).toDouble() + 1.0).toFloat()
			val inverseLength = 0.5f / length
			quaternionX = length * 0.5f
			quaternionY = (m01 + m10) * inverseLength
			quaternionZ = (m20 + m02) * inverseLength
			quaternionW = (m21 - m12) * inverseLength
		} else if (maximum == m11) {
			val length = sqrt((m11 - (m22 + m00)).toDouble() + 1.0).toFloat()
			val inverseLength = 0.5f / length
			quaternionY = length * 0.5f
			quaternionZ = (m12 + m21) * inverseLength
			quaternionX = (m01 + m10) * inverseLength
			quaternionW = (m02 - m20) * inverseLength
		} else {
			val length = sqrt((m22 - (m00 + m11)).toDouble() + 1.0).toFloat()
			val inverseLength = 0.5f / length
			quaternionZ = length * 0.5f
			quaternionX = (m20 + m02) * inverseLength
			quaternionY = (m12 + m21) * inverseLength
			quaternionW = (m10 - m01) * inverseLength
		}
	}

	return toIntrinsicXyzEuler(Quat(quaternionX, quaternionY, quaternionZ, quaternionW))
}