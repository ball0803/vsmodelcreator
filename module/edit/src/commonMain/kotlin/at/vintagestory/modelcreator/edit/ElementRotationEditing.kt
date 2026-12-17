package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.geometry.AxisAngle
import at.vintagestory.modelcreator.geometry.Mat4
import at.vintagestory.modelcreator.geometry.MathUtils
import at.vintagestory.modelcreator.geometry.Quat
import at.vintagestory.modelcreator.geometry.Vec3
import at.vintagestory.modelcreator.geometry.axisAngleToIntrinsicXyzEuler
import at.vintagestory.modelcreator.geometry.intrinsicXyzToAxisAngle
import at.vintagestory.modelcreator.geometry.intrinsicXyzToQuaternion
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3

/**
 * The rotated element tree and the rotation matrix used for each of its elements.
 *
 * @property Element element The rotated element tree.
 * @property Map<ElementId, Mat4> rotationMatrices The rotation matrix per element id, used to rotate key frame entries.
 */
internal data class ElementRotationResult(
	val element: Element,
	val rotationMatrices: Map<ElementId, Mat4>,
)

/**
 * Rotates this element tree by quarter turns around the world origin.
 *
 * The recursion, sign fixing, face rotation, and six-decimal rounding match the Java
 * rotate90Deg operation.  Rotating animation key frame entries is a separate document step
 * because the runtime element does not own the animations.
 *
 * @param Int xSteps The number of quarter turns around the X axis.
 * @param Int ySteps The number of quarter turns around the Y axis.
 * @param Int zSteps The number of quarter turns around the Z axis.
 * @return Element The rotated element tree.
 */
fun Element.rotate90Deg(xSteps: Int, ySteps: Int, zSteps: Int): Element =
	rotate90DegWithMatrices(xSteps, ySteps, zSteps, aroundCenter = false).element

/**
 * Rotates this element tree by quarter turns around the model centre at eight, eight, eight.
 *
 * Only the selected root element's corners and origin are shifted around the centre; the Java
 * recursion still applies its parent sign-fixing translation to descendants, so that behaviour
 * is preserved exactly.
 *
 * @param Int xSteps The number of quarter turns around the X axis.
 * @param Int ySteps The number of quarter turns around the Y axis.
 * @param Int zSteps The number of quarter turns around the Z axis.
 * @return Element The rotated element tree.
 */
fun Element.rotate90DegAroundCenter(xSteps: Int, ySteps: Int, zSteps: Int): Element =
	rotate90DegWithMatrices(xSteps, ySteps, zSteps, aroundCenter = true).element

/**
 * Rotates this element tree and collects the matrix applied to every node.
 *
 * @param Int xSteps The number of quarter turns around the X axis.
 * @param Int ySteps The number of quarter turns around the Y axis.
 * @param Int zSteps The number of quarter turns around the Z axis.
 * @param Boolean aroundCenter Whether the root coordinates are offset around the model centre.
 * @return ElementRotationResult The rotated tree and the per-element rotation matrices.
 */
internal fun Element.rotate90DegWithMatrices(
	xSteps: Int,
	ySteps: Int,
	zSteps: Int,
	aroundCenter: Boolean,
): ElementRotationResult {
	val quaternion = rotationQuaternion(xSteps, ySteps, zSteps)
	val rotationMatrices = LinkedHashMap<ElementId, Mat4>()
	val rotated = rotate90DegNode(this, quaternion, Vec3(0f, 0f, 0f), rotationMatrices, aroundCenter)

	return ElementRotationResult(rotated, rotationMatrices)
}

/**
 * Builds the quarter-turn quaternion from the three step counts.
 *
 * The angles are multiplied as floats before widening, matching the Java float multiplication
 * by the half-pi constant.
 *
 * @param Int xSteps The number of quarter turns around the X axis.
 * @param Int ySteps The number of quarter turns around the Y axis.
 * @param Int zSteps The number of quarter turns around the Z axis.
 * @return Quat The rotation quaternion.
 */
private fun rotationQuaternion(xSteps: Int, ySteps: Int, zSteps: Int): Quat =
	intrinsicXyzToQuaternion(
		(xSteps * MathUtils.HALF_PI).toDouble(),
		(ySteps * MathUtils.HALF_PI).toDouble(),
		(zSteps * MathUtils.HALF_PI).toDouble(),
	)

/**
 * Rotates one element node and then recurses into its children with the sign-fixing translation.
 *
 * @param Element element The node to rotate.
 * @param Quat quaternion The rotation quaternion shared by the whole tree.
 * @param Vec3 translation The parent's sign-fixing translation applied by the node matrix.
 * @param MutableMap<ElementId, Mat4> rotationMatrices The sink receiving each node's matrix by element id.
 * @param Boolean aroundCenter Whether this node is the root shifted around the model centre.
 * @return Element The rotated node.
 */
private fun rotate90DegNode(
	element: Element,
	quaternion: Quat,
	translation: Vec3,
	rotationMatrices: MutableMap<ElementId, Mat4>,
	aroundCenter: Boolean,
): Element {
	val centerShift = if (aroundCenter) 8.0 else 0.0
	val matrix = Mat4.fromRotationTranslation(quaternion, translation)
	val fromVector =
		floatArrayOf(
			(element.from.x - centerShift).toFloat(),
			(element.from.y - centerShift).toFloat(),
			(element.from.z - centerShift).toFloat(),
			1f,
		)
	val sizeVector =
		floatArrayOf(
			element.width.toFloat(),
			element.height.toFloat(),
			element.depth.toFloat(),
			0f,
		)
	val originVector =
		floatArrayOf(
			(element.originX - centerShift).toFloat(),
			(element.originY - centerShift).toFloat(),
			(element.originZ - centerShift).toFloat(),
			1f,
		)
	val rotationAxis =
		intrinsicXyzToAxisAngle(
			MathUtils.DEGREES_TO_RADIANS.toDouble() * element.rotationX,
			MathUtils.DEGREES_TO_RADIANS.toDouble() * element.rotationY,
			MathUtils.DEGREES_TO_RADIANS.toDouble() * element.rotationZ,
		)
	val rotationAxisVector = floatArrayOf(rotationAxis.axis.x, rotationAxis.axis.y, rotationAxis.axis.z, 0f)
	val transformedFrom = matrix.multiplyWithVector(fromVector)
	val transformedSize = matrix.multiplyWithVector(sizeVector)
	val transformedOrigin = matrix.multiplyWithVector(originVector)
	val transformedAxis = matrix.multiplyWithVector(rotationAxisVector)
	val euler =
		axisAngleToIntrinsicXyzEuler(
			AxisAngle(
				Vec3(transformedAxis[0], transformedAxis[1], transformedAxis[2]),
				rotationAxis.angle,
			),
		)

	MathUtils.round(transformedFrom, 6)
	MathUtils.round(transformedSize, 6)
	MathUtils.round(transformedOrigin, 6)

	val childTranslation = fixSign(transformedFrom, transformedSize)
	val newFrom =
		Vector3(
			transformedFrom[0].toDouble() + centerShift,
			transformedFrom[1].toDouble() + centerShift,
			transformedFrom[2].toDouble() + centerShift,
		)
	val newTo =
		Vector3(
			newFrom.x + transformedSize[0].toDouble(),
			newFrom.y + transformedSize[1].toDouble(),
			newFrom.z + transformedSize[2].toDouble(),
		)
	val rotatedFaces = rotateFaces(element.faces, matrix)
	val rotatedChildren =
		element.children.map { child ->
			rotate90DegNode(
				child,
				quaternion,
				Vec3(childTranslation[0], childTranslation[1], childTranslation[2]),
				rotationMatrices,
				aroundCenter = false,
			)
		}

	rotationMatrices[element.name] = matrix

	return element.copy(
		from = newFrom,
		to = newTo,
		originX = transformedOrigin[0].toDouble() + centerShift,
		originY = transformedOrigin[1].toDouble() + centerShift,
		originZ = transformedOrigin[2].toDouble() + centerShift,
		rotationX = roundDegrees(euler.x),
		rotationY = roundDegrees(euler.y),
		rotationZ = roundDegrees(euler.z),
		faces = rotatedFaces,
		children = rotatedChildren,
	)
}

/**
 * Flips a negative rotated size back to positive and reports the translation it added to the corner.
 *
 * @param FloatArray from The rotated minimum corner, updated in place.
 * @param FloatArray size The rotated size, updated in place.
 * @return FloatArray The per-axis translation passed to child matrices.
 */
private fun fixSign(from: FloatArray, size: FloatArray): FloatArray {
	val translation = FloatArray(3)

	for (axisIndex in 0 until 3) {
		if (size[axisIndex] >= 0f) {
			continue
		}

		val difference = -size[axisIndex]
		from[axisIndex] -= difference
		size[axisIndex] = difference
		translation[axisIndex] = difference
	}

	return translation
}

/**
 * Rounds a radian angle converted to degrees to six decimals.
 *
 * @param Double radians The angle in radians.
 * @return Double The rounded angle in degrees.
 */
private fun roundDegrees(radians: Double): Double = MathUtils.round(MathUtils.RADIANS_TO_DEGREES.toDouble() * radians, 6)

/**
 * Moves each face to the side its normal points toward after rotation.
 *
 * The Java implementation moved the face objects between array slots without updating their side
 * field.  The immutable model keys faces by side and carries the side on the face itself, so the
 * side field is updated to keep that invariant.
 *
 * @param Map<BlockFacing, Face> faces The faces to rotate.
 * @param Mat4 matrix The rotation matrix whose translation is ignored by a zero-weight normal.
 * @return Map<BlockFacing, Face> The faces keyed by their rotated sides.
 */
private fun rotateFaces(faces: Map<BlockFacing, Face>, matrix: Mat4): Map<BlockFacing, Face> {
	val rotatedFaces = LinkedHashMap<BlockFacing, Face>()

	for (side in BlockFacing.entries) {
		val facing = side.facingVector
		val normal = floatArrayOf(facing.x.toFloat(), facing.y.toFloat(), facing.z.toFloat(), 0f)
		val rotatedNormal = matrix.multiplyWithVector(normal)
		val targetSide =
			BlockFacing.fromNormal(
				Vector3(rotatedNormal[0].toDouble(), rotatedNormal[1].toDouble(), rotatedNormal[2].toDouble()),
			) ?: side
		rotatedFaces[targetSide] = faces.getValue(side).copy(side = targetSide)
	}

	return rotatedFaces
}

/**
 * Rotates every key frame entry matching a rotated element by that element's matrix.
 *
 * @param Map<ElementId, Mat4> rotationMatrices The rotation matrix per rotated element id.
 * @return List<Animation> The animations with matching key frame entries rotated.
 */
internal fun List<Animation>.rotateElementKeyFrames(rotationMatrices: Map<ElementId, Mat4>): List<Animation> {
	if (rotationMatrices.isEmpty()) {
		return this
	}

	return map { animation ->
		animation.copy(
			keyframes =
				animation.keyframes.map { keyFrame ->
					keyFrame.copy(
						elements =
							keyFrame.elements.map { entry ->
								val matrix = rotationMatrices[entry.animatedElementId]

								if (matrix == null) {
									entry
								} else {
									entry.rotateWithMatrix(matrix)
								}
							},
					)
				},
		)
	}
}

/**
 * Rotates one key frame entry's origin, offset, stretch, and rotation by the element matrix.
 *
 * @param Mat4 matrix The rotation matrix.
 * @return AnimFrameElement The transformed entry.
 */
private fun AnimFrameElement.rotateWithMatrix(matrix: Mat4): AnimFrameElement {
	val rotationAxis =
		intrinsicXyzToAxisAngle(
			MathUtils.DEGREES_TO_RADIANS.toDouble() * rotationX,
			MathUtils.DEGREES_TO_RADIANS.toDouble() * rotationY,
			MathUtils.DEGREES_TO_RADIANS.toDouble() * rotationZ,
		)
	val originVector = floatArrayOf(originX.toFloat(), originY.toFloat(), originZ.toFloat(), 1f)
	val offsetVector = floatArrayOf(offsetX.toFloat(), offsetY.toFloat(), offsetZ.toFloat(), 0f)
	val stretchVector = floatArrayOf(stretchX.toFloat(), stretchY.toFloat(), stretchZ.toFloat(), 0f)
	val axisVector = floatArrayOf(rotationAxis.axis.x, rotationAxis.axis.y, rotationAxis.axis.z, 0f)
	val transformedOrigin = matrix.multiplyWithVector(originVector)
	val transformedOffset = matrix.multiplyWithVector(offsetVector)
	val transformedStretch = matrix.multiplyWithVector(stretchVector)
	val transformedAxis = matrix.multiplyWithVector(axisVector)

	MathUtils.round(transformedOrigin, 6)
	MathUtils.round(transformedOffset, 6)
	MathUtils.round(transformedStretch, 6)

	val euler =
		axisAngleToIntrinsicXyzEuler(
			AxisAngle(
				Vec3(transformedAxis[0], transformedAxis[1], transformedAxis[2]),
				rotationAxis.angle,
			),
		)

	return copy(
		originX = transformedOrigin[0].toDouble(),
		originY = transformedOrigin[1].toDouble(),
		originZ = transformedOrigin[2].toDouble(),
		offsetX = transformedOffset[0].toDouble(),
		offsetY = transformedOffset[1].toDouble(),
		offsetZ = transformedOffset[2].toDouble(),
		stretchX = transformedStretch[0].toDouble(),
		stretchY = transformedStretch[1].toDouble(),
		stretchZ = transformedStretch[2].toDouble(),
		rotationX = roundDegrees(euler.x),
		rotationY = roundDegrees(euler.y),
		rotationZ = roundDegrees(euler.z),
	)
}