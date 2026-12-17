package at.vintagestory.modelcreator.ui.transform

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** Degrees per radian, matching the Java GameMath.RAD2DEG multiplier. */
internal const val RADIANS_TO_DEGREES: Double = 180.0 / PI

/** Radians per degree, matching the Java GameMath.DEG2RAD multiplier. */
internal const val DEGREES_TO_RADIANS: Double = PI / 180.0

/**
 * The intrinsic x, y, and z Euler rotation angles in radians.
 *
 * @property Double angleX The x-axis angle in radians.
 * @property Double angleY The y-axis angle in radians.
 * @property Double angleZ The z-axis angle in radians.
 */
internal data class UiEulerAngles(
	val angleX: Double,
	val angleY: Double,
	val angleZ: Double,
)

/**
 * Creates an identity matrix in the Java glMatrix column-major order.
 *
 * @return FloatArray The identity matrix.
 */
internal fun identityMatrix(): FloatArray =
	floatArrayOf(
		1f,
		0f,
		0f,
		0f,
		0f,
		1f,
		0f,
		0f,
		0f,
		0f,
		1f,
		0f,
		0f,
		0f,
		0f,
		1f,
	)

/**
 * Multiplies two column-major matrices in the Java Mat4f.Multiply order.
 *
 * @param FloatArray left The left matrix.
 * @param FloatArray right The right matrix.
 * @return FloatArray The product left times right.
 */
internal fun multiplyMatrices(left: FloatArray, right: FloatArray): FloatArray {
	val left00 = left[0]
	val left01 = left[1]
	val left02 = left[2]
	val left03 = left[3]
	val left10 = left[4]
	val left11 = left[5]
	val left12 = left[6]
	val left13 = left[7]
	val left20 = left[8]
	val left21 = left[9]
	val left22 = left[10]
	val left23 = left[11]
	val left30 = left[12]
	val left31 = left[13]
	val left32 = left[14]
	val left33 = left[15]
	val output = FloatArray(16)

	for (column in 0 until 4) {
		val offset = column * 4
		val right0 = right[offset]
		val right1 = right[offset + 1]
		val right2 = right[offset + 2]
		val right3 = right[offset + 3]

		output[offset] = right0 * left00 + right1 * left10 + right2 * left20 + right3 * left30
		output[offset + 1] = right0 * left01 + right1 * left11 + right2 * left21 + right3 * left31
		output[offset + 2] = right0 * left02 + right1 * left12 + right2 * left22 + right3 * left32
		output[offset + 3] = right0 * left03 + right1 * left13 + right2 * left23 + right3 * left33
	}

	return output
}

/**
 * Post-multiplies a translation onto a column-major matrix.
 *
 * @param FloatArray matrix The matrix to translate.
 * @param Float offsetX The horizontal translation.
 * @param Float offsetY The vertical translation.
 * @param Float offsetZ The depth translation.
 * @return FloatArray The translated copy.
 */
internal fun translateMatrix(matrix: FloatArray, offsetX: Float, offsetY: Float, offsetZ: Float): FloatArray {
	val output = matrix.copyOf()

	output[12] = matrix[0] * offsetX + matrix[4] * offsetY + matrix[8] * offsetZ + matrix[12]
	output[13] = matrix[1] * offsetX + matrix[5] * offsetY + matrix[9] * offsetZ + matrix[13]
	output[14] = matrix[2] * offsetX + matrix[6] * offsetY + matrix[10] * offsetZ + matrix[14]
	output[15] = matrix[3] * offsetX + matrix[7] * offsetY + matrix[11] * offsetZ + matrix[15]

	return output
}

/**
 * Post-multiplies an x-axis rotation onto a column-major matrix.
 *
 * @param FloatArray matrix The matrix to rotate.
 * @param Float radians The angle to rotate by in radians.
 * @return FloatArray The rotated copy.
 */
internal fun rotateMatrixX(matrix: FloatArray, radians: Float): FloatArray {
	val sinAngle = sin(radians.toDouble()).toFloat()
	val cosAngle = cos(radians.toDouble()).toFloat()
	val output = matrix.copyOf()
	val column1 = matrix[4]
	val column1Row1 = matrix[5]
	val column1Row2 = matrix[6]
	val column1Row3 = matrix[7]
	val column2 = matrix[8]
	val column2Row1 = matrix[9]
	val column2Row2 = matrix[10]
	val column2Row3 = matrix[11]

	output[4] = column1 * cosAngle + column2 * sinAngle
	output[5] = column1Row1 * cosAngle + column2Row1 * sinAngle
	output[6] = column1Row2 * cosAngle + column2Row2 * sinAngle
	output[7] = column1Row3 * cosAngle + column2Row3 * sinAngle
	output[8] = column2 * cosAngle - column1 * sinAngle
	output[9] = column2Row1 * cosAngle - column1Row1 * sinAngle
	output[10] = column2Row2 * cosAngle - column1Row2 * sinAngle
	output[11] = column2Row3 * cosAngle - column1Row3 * sinAngle

	return output
}

/**
 * Post-multiplies a y-axis rotation onto a column-major matrix.
 *
 * @param FloatArray matrix The matrix to rotate.
 * @param Float radians The angle to rotate by in radians.
 * @return FloatArray The rotated copy.
 */
internal fun rotateMatrixY(matrix: FloatArray, radians: Float): FloatArray {
	val sinAngle = sin(radians.toDouble()).toFloat()
	val cosAngle = cos(radians.toDouble()).toFloat()
	val output = matrix.copyOf()
	val column0 = matrix[0]
	val column0Row1 = matrix[1]
	val column0Row2 = matrix[2]
	val column0Row3 = matrix[3]
	val column2 = matrix[8]
	val column2Row1 = matrix[9]
	val column2Row2 = matrix[10]
	val column2Row3 = matrix[11]

	output[0] = column0 * cosAngle - column2 * sinAngle
	output[1] = column0Row1 * cosAngle - column2Row1 * sinAngle
	output[2] = column0Row2 * cosAngle - column2Row2 * sinAngle
	output[3] = column0Row3 * cosAngle - column2Row3 * sinAngle
	output[8] = column0 * sinAngle + column2 * cosAngle
	output[9] = column0Row1 * sinAngle + column2Row1 * cosAngle
	output[10] = column0Row2 * sinAngle + column2Row2 * cosAngle
	output[11] = column0Row3 * sinAngle + column2Row3 * cosAngle

	return output
}

/**
 * Post-multiplies a z-axis rotation onto a column-major matrix.
 *
 * @param FloatArray matrix The matrix to rotate.
 * @param Float radians The angle to rotate by in radians.
 * @return FloatArray The rotated copy.
 */
internal fun rotateMatrixZ(matrix: FloatArray, radians: Float): FloatArray {
	val sinAngle = sin(radians.toDouble()).toFloat()
	val cosAngle = cos(radians.toDouble()).toFloat()
	val output = matrix.copyOf()
	val column0 = matrix[0]
	val column0Row1 = matrix[1]
	val column0Row2 = matrix[2]
	val column0Row3 = matrix[3]
	val column1 = matrix[4]
	val column1Row1 = matrix[5]
	val column1Row2 = matrix[6]
	val column1Row3 = matrix[7]

	output[0] = column0 * cosAngle + column1 * sinAngle
	output[1] = column0Row1 * cosAngle + column1Row1 * sinAngle
	output[2] = column0Row2 * cosAngle + column1Row2 * sinAngle
	output[3] = column0Row3 * cosAngle + column1Row3 * sinAngle
	output[4] = column1 * cosAngle - column0 * sinAngle
	output[5] = column1Row1 * cosAngle - column0Row1 * sinAngle
	output[6] = column1Row2 * cosAngle - column0Row2 * sinAngle
	output[7] = column1Row3 * cosAngle - column0Row3 * sinAngle

	return output
}

/**
 * Inverts a column-major matrix using the Java Mat4f.Invert formula.
 *
 * @param FloatArray matrix The matrix to invert.
 * @return FloatArray? The inverse, or null when the determinant is zero.
 */
internal fun invertMatrix(matrix: FloatArray): FloatArray? {
	val a00 = matrix[0]
	val a01 = matrix[1]
	val a02 = matrix[2]
	val a03 = matrix[3]
	val a10 = matrix[4]
	val a11 = matrix[5]
	val a12 = matrix[6]
	val a13 = matrix[7]
	val a20 = matrix[8]
	val a21 = matrix[9]
	val a22 = matrix[10]
	val a23 = matrix[11]
	val a30 = matrix[12]
	val a31 = matrix[13]
	val a32 = matrix[14]
	val a33 = matrix[15]
	val b00 = a00 * a11 - a01 * a10
	val b01 = a00 * a12 - a02 * a10
	val b02 = a00 * a13 - a03 * a10
	val b03 = a01 * a12 - a02 * a11
	val b04 = a01 * a13 - a03 * a11
	val b05 = a02 * a13 - a03 * a12
	val b06 = a20 * a31 - a21 * a30
	val b07 = a20 * a32 - a22 * a30
	val b08 = a20 * a33 - a23 * a30
	val b09 = a21 * a32 - a22 * a31
	val b10 = a21 * a33 - a23 * a31
	val b11 = a22 * a33 - a23 * a32
	val determinant = b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06

	if (determinant == 0f) {
		return null
	}

	val inverseDeterminant = 1f / determinant

	return floatArrayOf(
		(a11 * b11 - a12 * b10 + a13 * b09) * inverseDeterminant,
		(a02 * b10 - a01 * b11 - a03 * b09) * inverseDeterminant,
		(a31 * b05 - a32 * b04 + a33 * b03) * inverseDeterminant,
		(a22 * b04 - a21 * b05 - a23 * b03) * inverseDeterminant,
		(a12 * b08 - a10 * b11 - a13 * b07) * inverseDeterminant,
		(a00 * b11 - a02 * b08 + a03 * b07) * inverseDeterminant,
		(a32 * b02 - a30 * b05 - a33 * b01) * inverseDeterminant,
		(a20 * b05 - a22 * b02 + a23 * b01) * inverseDeterminant,
		(a10 * b10 - a11 * b08 + a13 * b06) * inverseDeterminant,
		(a01 * b08 - a00 * b10 - a03 * b06) * inverseDeterminant,
		(a30 * b04 - a31 * b02 + a33 * b00) * inverseDeterminant,
		(a21 * b02 - a20 * b04 - a23 * b00) * inverseDeterminant,
		(a11 * b07 - a10 * b09 - a12 * b06) * inverseDeterminant,
		(a00 * b09 - a01 * b07 + a02 * b06) * inverseDeterminant,
		(a31 * b01 - a30 * b03 - a32 * b00) * inverseDeterminant,
		(a20 * b03 - a21 * b01 + a22 * b00) * inverseDeterminant,
	)
}

/**
 * Transforms a four-component vector by a column-major matrix.
 *
 * @param FloatArray matrix The transform matrix.
 * @param FloatArray vector The four components to transform.
 * @return FloatArray The transformed components.
 */
internal fun multiplyMatrixVector(matrix: FloatArray, vector: FloatArray): FloatArray {
	val output = floatArrayOf(0f, 0f, 0f, 0f)

	for (row in 0 until 4) {
		for (column in 0 until 4) {
			output[row] += matrix[4 * column + row] * vector[column]
		}
	}

	return output
}

/**
 * Applies one element's Java ApplyTransform to the parent matrix.
 *
 * @param FloatArray matrix The parent model matrix.
 * @param Element element The element whose origin, rotation, and start are appended.
 * @return FloatArray The element's model matrix.
 */
internal fun applyElementTransform(matrix: FloatArray, element: Element): FloatArray {
	val originX = element.originX.toFloat()
	val originY = element.originY.toFloat()
	val originZ = element.originZ.toFloat()
	var updated = translateMatrix(matrix, originX, originY, originZ)

	updated = rotateMatrixX(updated, (element.rotationX * DEGREES_TO_RADIANS).toFloat())
	updated = rotateMatrixY(updated, (element.rotationY * DEGREES_TO_RADIANS).toFloat())
	updated = rotateMatrixZ(updated, (element.rotationZ * DEGREES_TO_RADIANS).toFloat())
	updated = translateMatrix(updated, -originX, -originY, -originZ)

	return translateMatrix(
		updated,
		element.from.x.toFloat(),
		element.from.y.toFloat(),
		element.from.z.toFloat(),
	)
}

/**
 * Converts a matrix into intrinsic x, y, and z Euler angles.
 *
 * This reproduces the Java QUtil.MatrixToEuler transpose oddity through the same quaternion
 * extraction and Euler formulas as the geometry matrix conversion.
 *
 * @param FloatArray matrix The column-major matrix to convert.
 * @return UiEulerAngles The intrinsic x, y, and z angles in radians.
 */
internal fun matrixToEulerAngles(matrix: FloatArray): UiEulerAngles {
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

	val sinRollComponent = quaternionW * quaternionX + quaternionY * quaternionZ
	val sinRoll = 2.0 * sinRollComponent.toDouble()
	val cosRollComponent = quaternionX * quaternionX + quaternionY * quaternionY
	val cosRoll = 1.0 - 2.0 * cosRollComponent.toDouble()
	val roll = atan2(sinRoll, cosRoll)
	val sinPitchComponent = quaternionW * quaternionY - quaternionZ * quaternionX
	val sinPitch = 2.0 * sinPitchComponent.toDouble()
	val pitch =
		if (abs(sinPitch) >= 1.0) {
			PI / 2.0 * sign(sinPitch)
		} else {
			asin(sinPitch)
		}
	val sinYawComponent = quaternionW * quaternionZ + quaternionX * quaternionY
	val sinYaw = 2.0 * sinYawComponent.toDouble()
	val cosYawComponent = quaternionY * quaternionY + quaternionZ * quaternionZ
	val cosYaw = 1.0 - 2.0 * cosYawComponent.toDouble()
	val yaw = atan2(sinYaw, cosYaw)

	return UiEulerAngles(angleX = roll, angleY = pitch, angleZ = yaw)
}

/**
 * Finds the root-to-element ancestor path for one element id.
 *
 * @param List<Element> rootElements The forest to search.
 * @param ElementId elementId The element id to locate.
 * @return List<Element>? The path from root to the element, or null when absent.
 */
internal fun findElementPath(rootElements: List<Element>, elementId: ElementId): List<Element>? {
	for (element in rootElements) {
		if (element.name == elementId) {
			return listOf(element)
		}

		val childPath = findElementPath(element.children, elementId)

		if (childPath != null) {
			return listOf(element) + childPath
		}
	}

	return null
}

/**
 * Computes the world-space parent path of one element in a forest.
 *
 * @param List<Element> rootElements The forest to search.
 * @param ElementId elementId The child element whose parent path is returned.
 * @return List<Element> The ancestors from root to direct parent, or empty for a root.
 */
internal fun findParentElementPath(rootElements: List<Element>, elementId: ElementId): List<Element> =
	findElementPath(rootElements, elementId)?.dropLast(1).orEmpty()

/**
 * Computes each face's rotated world direction list for an element.
 *
 * @param List<Element> rootElements The document forest supplying the ancestor transforms.
 * @param ElementId elementId The element whose rotated face order is computed.
 * @return List<BlockFacing> The rotated facing per original side, or the identity order when absent.
 */
internal fun rotatedFaceOrder(rootElements: List<Element>, elementId: ElementId): List<BlockFacing> {
	val path = findElementPath(rootElements, elementId) ?: return BlockFacing.entries
	var matrix = identityMatrix()

	for (element in path) {
		matrix = applyElementTransform(matrix, element)
	}

	return BlockFacing.entries.map { side ->
		val transformed =
			multiplyMatrixVector(
				matrix,
				floatArrayOf(
					side.facingVector.x.toFloat(),
					side.facingVector.y.toFloat(),
					side.facingVector.z.toFloat(),
					0f,
				),
			)

		BlockFacing.fromNormal(Vector3(transformed[0].toDouble(), transformed[1].toDouble(), transformed[2].toDouble()))
			?: side
	}
}

/**
 * Computes the Java face brightness for a face under an accumulated transform matrix.
 *
 * This follows FaceLighting.faceBrightness: one clamped dot product against the fixed light
 * direction one, one, one with the vintage story block shader's minimum normal shade.
 *
 * @param FloatArray transform The accumulated element transform matrix.
 * @param BlockFacing side The face side whose normal is transformed.
 * @return Float The brightness in the zero-to-one range.
 */
internal fun faceBrightnessForTransform(transform: FloatArray, side: BlockFacing): Float {
	val transformed =
		multiplyMatrixVector(
			transform,
			floatArrayOf(
				side.facingVector.x.toFloat(),
				side.facingVector.y.toFloat(),
				side.facingVector.z.toFloat(),
				0f,
			),
		)
	val dot = transformed[0].toDouble() + transformed[1].toDouble() + transformed[2].toDouble()
	val shade = max(0.55, 0.5 + 0.5 * dot)

	return min(1.0, shade).toFloat()
}

/**
 * Recomputes an element's origin, rotation, and position so it stays in place under a new parent.
 *
 * This follows the Java TreeTransferHandler.applyReparentTransform matrix sequence exactly.
 *
 * @param Element element The dragged element before reparenting.
 * @param List<Element> oldParentPath The old ancestors from root to direct parent.
 * @param List<Element> newParentPath The new ancestors from root to direct parent.
 * @return Element The element with compensated transform fields.
 */
internal fun repositionElementAfterReparent(
	element: Element,
	oldParentPath: List<Element>,
	newParentPath: List<Element>,
): Element {
	var matrix = identityMatrix()

	for (parent in newParentPath) {
		matrix = applyElementTransform(matrix, parent)
	}

	matrix = invertMatrix(matrix) ?: return element

	for (parent in oldParentPath) {
		matrix = applyElementTransform(matrix, parent)
	}

	val originPosition =
		multiplyMatrixVector(
			matrix,
			floatArrayOf(element.originX.toFloat(), element.originY.toFloat(), element.originZ.toFloat(), 1f),
		)
	matrix = applyElementTransform(matrix, element)
	val angles = matrixToEulerAngles(matrix)
	val newOriginX = originPosition[0].toDouble()
	val newOriginY = originPosition[1].toDouble()
	val newOriginZ = originPosition[2].toDouble()
	val newRotationX = -angles.angleX * RADIANS_TO_DEGREES
	val newRotationY = -angles.angleY * RADIANS_TO_DEGREES
	val newRotationZ = -angles.angleZ * RADIANS_TO_DEGREES
	matrix = invertMatrix(matrix) ?: return element
	var rotatedElement =
		element.copy(
			originX = newOriginX,
			originY = newOriginY,
			originZ = newOriginZ,
			rotationX = newRotationX,
			rotationY = newRotationY,
			rotationZ = newRotationZ,
		)
	matrix = applyElementTransform(matrix, rotatedElement)
	matrix = invertMatrix(matrix) ?: return rotatedElement
	val startPosition =
		multiplyMatrixVector(
			matrix,
			floatArrayOf(element.from.x.toFloat(), element.from.y.toFloat(), element.from.z.toFloat(), 1f),
		)
	val deltaX = startPosition[0].toDouble() - element.from.x
	val deltaY = startPosition[1].toDouble() - element.from.y
	val deltaZ = startPosition[2].toDouble() - element.from.z

	rotatedElement =
		rotatedElement.copy(
			from = Vector3(startPosition[0].toDouble(), startPosition[1].toDouble(), startPosition[2].toDouble()),
			to = Vector3(element.to.x + deltaX, element.to.y + deltaY, element.to.z + deltaZ),
		)

	return rotatedElement
}