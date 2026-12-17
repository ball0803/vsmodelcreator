package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.geometry.AxisAngle
import at.vintagestory.modelcreator.geometry.Quat
import at.vintagestory.modelcreator.geometry.axisAngleToQuaternion
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import at.vintagestory.modelcreator.geometry.Vec3 as GeometryVec3

/** The smallest element extent the viewport scale tool produces on any axis. */
const val MINIMUM_ELEMENT_SIZE: Double = 0.01

/**
 * One world- or parent-space axis rotation step applied to an element.
 *
 * The axis is a direction vector in the element's parent coordinate space and does not need to be
 * normalized; the rotation angle is in degrees and follows the right-hand rule.
 *
 * @property Double axisX The axis direction X component.
 * @property Double axisY The axis direction Y component.
 * @property Double axisZ The axis direction Z component.
 * @property Double degrees The right-handed rotation angle in degrees.
 */
data class AxisRotation(
	val axisX: Double,
	val axisY: Double,
	val axisZ: Double,
	val degrees: Double,
)

/**
 * An axis of the element's parent coordinate space that a viewport transform can constrain to.
 *
 * @property String key The stable serialized axis token.
 */
enum class TransformAxis(val key: String) {
	/** The X axis. */
	X("x"),

	/** The Y axis, which is up in the model convention. */
	Y("y"),

	/** The Z axis. */
	Z("z"),
}

/**
 * Translates the element's corners and rotation origin by a parent-space offset.
 *
 * Children are stored as child elements and follow the element through its parent transform, so they do
 * not need their coordinates shifted.
 *
 * @param Vector3 offset The parent-space translation offset.
 * @return Element The translated element.
 */
fun Element.translatedBy(offset: Vector3): Element =
	copy(
		from = from.copy(x = from.x + offset.x, y = from.y + offset.y, z = from.z + offset.z),
		to = to.copy(x = to.x + offset.x, y = to.y + offset.y, z = to.z + offset.z),
		originX = originX + offset.x,
		originY = originY + offset.y,
		originZ = originZ + offset.z,
	)

/**
 * Rotates the element around the named parent-space axis by composing its Euler rotation.
 *
 * @param TransformAxis axis The parent-space axis to rotate about.
 * @param Double degrees The right-handed rotation angle in degrees.
 * @return Element The rotated element.
 */
fun Element.rotatedAroundOrigin(axis: TransformAxis, degrees: Double): Element =
	when (axis) {
		TransformAxis.X -> {
			rotatedByAxes(listOf(AxisRotation(1.0, 0.0, 0.0, degrees)))
		}

		TransformAxis.Y -> {
			rotatedByAxes(listOf(AxisRotation(0.0, 1.0, 0.0, degrees)))
		}

		TransformAxis.Z -> {
			rotatedByAxes(listOf(AxisRotation(0.0, 0.0, 1.0, degrees)))
		}
	}

/**
 * Rotates the element by a sequence of fixed parent-space axis rotations.
 *
 * Each rotation is applied on the left of the accumulated orientation, so the axes stay fixed in the
 * parent space rather than following the element.  The result is converted back to the element's
 * intrinsic XYZ Euler fields so the renderer draws exactly the composed rotation.
 *
 * @param List<AxisRotation> rotations The fixed-axis rotations in application order.
 * @return Element The rotated element.
 */
fun Element.rotatedByAxes(rotations: List<AxisRotation>): Element {
	if (rotations.isEmpty()) {
		return this
	}

	var quaternion = elementEulerToQuaternion(rotationX, rotationY, rotationZ)

	for (rotation in rotations) {
		val axisLength = sqrt(rotation.axisX * rotation.axisX + rotation.axisY * rotation.axisY + rotation.axisZ * rotation.axisZ)

		if (axisLength <= 1e-9 || rotation.degrees == 0.0) {
			continue
		}

		val axis = GeometryVec3((rotation.axisX / axisLength).toFloat(), (rotation.axisY / axisLength).toFloat(), (rotation.axisZ / axisLength).toFloat())
		val delta = axisAngleToQuaternion(AxisAngle(axis, Math.toRadians(rotation.degrees)))
		quaternion = multiplyQuaternions(delta, quaternion)
	}

	val euler = quaternionToElementEuler(quaternion)

	return copy(
		rotationX = normalizeDegrees(euler.first),
		rotationY = normalizeDegrees(euler.second),
		rotationZ = normalizeDegrees(euler.third),
	)
}

/**
 * Scales the element uniformly around its rotation origin and keeps every extent above the minimum size.
 *
 * Face UV rectangles scale with their face dimensions before the caller refreshes auto-UV, and the
 * rotation origin stays fixed because it is the scaling pivot.
 *
 * @param Double factor The requested uniform scale multiplier.
 * @param Double minimumSize The smallest extent each dimension may reach.
 * @return Element The scaled element.
 */
fun Element.scaledAroundRotationOrigin(factor: Double, minimumSize: Double = MINIMUM_ELEMENT_SIZE): Element =
	scaledAroundRotationOrigin(factor, factor, factor, minimumSize)

/**
 * Scales the element along one parent-space axis around its rotation origin.
 *
 * @param TransformAxis axis The parent-space axis whose extent scales.
 * @param Double factor The requested scale multiplier along that axis.
 * @param Double minimumSize The smallest extent each dimension may reach.
 * @return Element The scaled element.
 */
fun Element.scaledAroundRotationOrigin(
	axis: TransformAxis,
	factor: Double,
	minimumSize: Double = MINIMUM_ELEMENT_SIZE,
): Element =
	when (axis) {
		TransformAxis.X -> {
			scaledAroundRotationOrigin(factor, 1.0, 1.0, minimumSize)
		}

		TransformAxis.Y -> {
			scaledAroundRotationOrigin(1.0, factor, 1.0, minimumSize)
		}

		TransformAxis.Z -> {
			scaledAroundRotationOrigin(1.0, 1.0, factor, minimumSize)
		}
	}

/**
 * Scales the element's bounds about its rotation origin with separate per-axis factors.
 *
 * Every axis factor is clamped so the resulting extent is at least [minimumSize] and never inverted by a
 * negative drag factor.  A degenerate zero-size axis is grown to the minimum size at the original start
 * corner instead of dividing by zero.  Face UV rectangles scale by the factors relevant to each face.
 *
 * @param Double scaleX The requested X scale factor.
 * @param Double scaleY The requested Y scale factor.
 * @param Double scaleZ The requested Z scale factor.
 * @param Double minimumSize The smallest extent each dimension may reach.
 * @return Element The scaled element.
 */
fun Element.scaledAroundRotationOrigin(
	scaleX: Double,
	scaleY: Double,
	scaleZ: Double,
	minimumSize: Double = MINIMUM_ELEMENT_SIZE,
): Element {
	val safeMinimumSize = max(minimumSize, 1e-6)
	val widthValue = to.x - from.x
	val heightValue = to.y - from.y
	val depthValue = to.z - from.z
	val effectiveX = clampedScaleFactor(widthValue, scaleX, safeMinimumSize)
	val effectiveY = clampedScaleFactor(heightValue, scaleY, safeMinimumSize)
	val effectiveZ = clampedScaleFactor(depthValue, scaleZ, safeMinimumSize)
	val pivotX = originX
	val pivotY = originY
	val pivotZ = originZ
	val scaledFromX = scaledMinimum(from.x, pivotX, effectiveX, widthValue, safeMinimumSize)
	val scaledFromY = scaledMinimum(from.y, pivotY, effectiveY, heightValue, safeMinimumSize)
	val scaledFromZ = scaledMinimum(from.z, pivotZ, effectiveZ, depthValue, safeMinimumSize)
	val scaledWidth = scaledExtent(widthValue, effectiveX, safeMinimumSize)
	val scaledHeight = scaledExtent(heightValue, effectiveY, safeMinimumSize)
	val scaledDepth = scaledExtent(depthValue, effectiveZ, safeMinimumSize)
	val scaledOriginX = if (widthValue > 0.0) pivotX + (originX - pivotX) * effectiveX else originX
	val scaledOriginY = if (heightValue > 0.0) pivotY + (originY - pivotY) * effectiveY else originY
	val scaledOriginZ = if (depthValue > 0.0) pivotZ + (originZ - pivotZ) * effectiveZ else originZ
	val scaledFaces =
		faces.entries.associate { entry ->
			entry.key to entry.value.scaledFor(entry.key, effectiveX, effectiveY, effectiveZ)
		}

	return copy(
		from = Vector3(scaledFromX, scaledFromY, scaledFromZ),
		to = Vector3(scaledFromX + scaledWidth, scaledFromY + scaledHeight, scaledFromZ + scaledDepth),
		originX = scaledOriginX,
		originY = scaledOriginY,
		originZ = scaledOriginZ,
		faces = scaledFaces,
	)
}

/**
 * Clamps one axis factor so the resulting positive extent is never below the minimum size.
 *
 * @param Double currentSize The current extent along the axis.
 * @param Double requestedFactor The requested scale multiplier.
 * @param Double minimumSize The smallest allowed extent.
 * @return Double The effective scale factor.
 */
private fun clampedScaleFactor(currentSize: Double, requestedFactor: Double, minimumSize: Double): Double {
	if (currentSize <= 0.0) {
		return 1.0
	}

	return max(requestedFactor, minimumSize / currentSize)
}

/**
 * Computes the scaled minimum corner around the pivot for one axis.
 *
 * @param Double currentMinimum The current minimum coordinate.
 * @param Double pivot The rotation origin coordinate on this axis.
 * @param Double factor The effective scale factor.
 * @param Double currentSize The current extent along the axis.
 * @param Double minimumSize The smallest allowed extent.
 * @return Double The scaled minimum coordinate.
 */
private fun scaledMinimum(
	currentMinimum: Double,
	pivot: Double,
	factor: Double,
	currentSize: Double,
	minimumSize: Double,
): Double {
	if (currentSize <= 0.0) {
		return currentMinimum
	}

	return pivot + (currentMinimum - pivot) * factor
}

/**
 * Computes the positive scaled extent for one axis.
 *
 * @param Double currentSize The current extent along the axis.
 * @param Double factor The effective scale factor.
 * @param Double minimumSize The smallest allowed extent.
 * @return Double The scaled extent.
 */
private fun scaledExtent(currentSize: Double, factor: Double, minimumSize: Double): Double =
	if (currentSize <= 0.0) {
		minimumSize
	} else {
		max(currentSize * factor, minimumSize)
	}

/**
 * Scales one face's UV rectangle by the factors matching its two surface dimensions.
 *
 * @param BlockFacing side The face whose UV axes are mapped to element dimensions.
 * @param Double scaleX The effective X scale factor.
 * @param Double scaleY The effective Y scale factor.
 * @param Double scaleZ The effective Z scale factor.
 * @return Face The face with its UV rectangle scaled.
 */
private fun Face.scaledFor(side: BlockFacing, scaleX: Double, scaleY: Double, scaleZ: Double): Face {
	val textureScale =
		when (side) {
			BlockFacing.NORTH, BlockFacing.SOUTH -> {
				scaleX to scaleY
			}

			BlockFacing.EAST, BlockFacing.WEST -> {
				scaleZ to scaleY
			}

			BlockFacing.UP, BlockFacing.DOWN -> {
				scaleX to scaleZ
			}
		}
	val scaleU = textureScale.first
	val scaleV = textureScale.second
	val faceWidth = textureUEnd - textureU
	val faceHeight = textureVEnd - textureV

	return copy(
		textureUEnd = textureU + faceWidth * scaleU,
		textureVEnd = textureV + faceHeight * scaleV,
	)
}

/**
 * Builds the quaternion matching the renderer's X then Y then Z Euler rotation order.
 *
 * The renderer composes Rx * Ry * Rz; the geometry module's intrinsic helper uses the opposite product
 * order, so this helper keeps the edit composition aligned with what the viewport draws.
 *
 * @param Double rotationX The X rotation in degrees.
 * @param Double rotationY The Y rotation in degrees.
 * @param Double rotationZ The Z rotation in degrees.
 * @return Quat The matching quaternion.
 */
private fun elementEulerToQuaternion(rotationX: Double, rotationY: Double, rotationZ: Double): Quat {
	val halfX = Math.toRadians(rotationX) / 2.0
	val halfY = Math.toRadians(rotationY) / 2.0
	val halfZ = Math.toRadians(rotationZ) / 2.0
	val quaternionX = Quat(sin(halfX).toFloat(), 0f, 0f, cos(halfX).toFloat())
	val quaternionY = Quat(0f, sin(halfY).toFloat(), 0f, cos(halfY).toFloat())
	val quaternionZ = Quat(0f, 0f, sin(halfZ).toFloat(), cos(halfZ).toFloat())

	return multiplyQuaternions(multiplyQuaternions(quaternionX, quaternionY), quaternionZ)
}

/**
 * Extracts X, Y, and Z Euler degrees in the renderer's Rx * Ry * Rz order.
 *
 * At the Y gimbal lock the Z angle is fixed to zero and X is recovered from the rotation matrix, avoiding
 * the unstable atan2(0, 0) split of the roll and yaw terms.
 *
 * @param Quat quaternion The orientation quaternion.
 * @return Triple<Double, Double, Double> The X, Y, and Z angles in degrees.
 */
private fun quaternionToElementEuler(quaternion: Quat): Triple<Double, Double, Double> {
	val quaternionX = quaternion.x.toDouble()
	val quaternionY = quaternion.y.toDouble()
	val quaternionZ = quaternion.z.toDouble()
	val quaternionW = quaternion.w.toDouble()
	val sinY = (2.0 * (quaternionX * quaternionZ + quaternionW * quaternionY)).coerceIn(-1.0, 1.0)
	val rotationY = asin(sinY)
	val cosineYSquared = 1.0 - sinY * sinY

	if (cosineYSquared < 1e-8) {
		val matrix10 = 2.0 * (quaternionX * quaternionY + quaternionW * quaternionZ)
		val matrix11 = 1.0 - 2.0 * (quaternionX * quaternionX + quaternionZ * quaternionZ)
		val rotationX = atan2(matrix10 * (if (sinY >= 0.0) 1.0 else -1.0), matrix11)
		val rotationZ = 0.0

		return Triple(Math.toDegrees(rotationX), Math.toDegrees(rotationY), Math.toDegrees(rotationZ))
	}

	val rotationX = atan2(2.0 * (quaternionW * quaternionX - quaternionY * quaternionZ), 1.0 - 2.0 * (quaternionX * quaternionX + quaternionY * quaternionY))
	val rotationZ = atan2(2.0 * (quaternionW * quaternionZ - quaternionX * quaternionY), 1.0 - 2.0 * (quaternionY * quaternionY + quaternionZ * quaternionZ))

	return Triple(Math.toDegrees(rotationX), Math.toDegrees(rotationY), Math.toDegrees(rotationZ))
}

/**
 * Multiplies two quaternions in Hamilton order.
 *
 * @param Quat first The left operand, applied after the right operand.
 * @param Quat second The right operand.
 * @return Quat The product.
 */
private fun multiplyQuaternions(first: Quat, second: Quat): Quat =
	Quat(
		x = first.w * second.x + first.x * second.w + first.y * second.z - first.z * second.y,
		y = first.w * second.y - first.x * second.z + first.y * second.w + first.z * second.x,
		z = first.w * second.z + first.x * second.y - first.y * second.x + first.z * second.w,
		w = first.w * second.w - first.x * second.x - first.y * second.y - first.z * second.z,
	)

/**
 * Wraps an angle into the -180 to 180 degree range used by the element rotation fields.
 *
 * @param Double degrees The angle in degrees.
 * @return Double The wrapped angle.
 */
private fun normalizeDegrees(degrees: Double): Double {
	var wrapped = degrees % 360.0

	if (wrapped > 180.0) {
		wrapped -= 360.0
	}

	if (wrapped <= -180.0) {
		wrapped += 360.0
	}

	return if (wrapped == -0.0) 0.0 else wrapped
}