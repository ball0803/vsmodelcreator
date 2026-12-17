package at.vintagestory.modelcreator.geometry

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * A four-by-four matrix in column-major order.
 *
 * The arithmetic follows the Java glMatrix port exactly; the type is immutable so every operation
 * returns a new matrix instead of writing into an output array.
 */
class Mat4 private constructor(private val elements: FloatArray) {
	/**
	 * Returns the element at a flat column-major index.
	 *
	 * @param Int index The flat index from zero to fifteen.
	 * @return Float The element at that index.
	 */
	operator fun get(index: Int): Float = elements[index]

	/**
	 * Returns the element at a row and column.
	 *
	 * @param Int row The row index from zero to three.
	 * @param Int column The column index from zero to three.
	 * @return Float The element at that row and column.
	 */
	operator fun get(row: Int, column: Int): Float = elements[column * 4 + row]

	/**
	 * Returns a copy of the sixteen values in column-major order.
	 *
	 * @return FloatArray A new array holding the matrix elements.
	 */
	fun toFloatArray(): FloatArray = elements.copyOf()

	/**
	 * Returns a copy of this matrix.
	 *
	 * @return Mat4 A new matrix with identical elements.
	 */
	fun copy(): Mat4 = Mat4(elements.copyOf())

	/**
	 * Returns the transpose of this matrix.
	 *
	 * @return Mat4 The transposed matrix.
	 */
	fun transpose(): Mat4 =
		Mat4(
			floatArrayOf(
				elements[0],
				elements[4],
				elements[8],
				elements[12],
				elements[1],
				elements[5],
				elements[9],
				elements[13],
				elements[2],
				elements[6],
				elements[10],
				elements[14],
				elements[3],
				elements[7],
				elements[11],
				elements[15],
			),
		)

	/**
	 * Returns the inverse of this matrix.
	 *
	 * @return Mat4? The inverse, or null when the determinant is zero.
	 */
	fun invert(): Mat4? {
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		val a30 = elements[12]
		val a31 = elements[13]
		val a32 = elements[14]
		val a33 = elements[15]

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

		return Mat4(
			floatArrayOf(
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
			),
		)
	}

	/**
	 * Returns the adjugate of this matrix.
	 *
	 * @return Mat4 The adjugate matrix.
	 */
	fun adjoint(): Mat4 {
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		val a30 = elements[12]
		val a31 = elements[13]
		val a32 = elements[14]
		val a33 = elements[15]

		return Mat4(
			floatArrayOf(
				a11 * (a22 * a33 - a23 * a32) - a21 * (a12 * a33 - a13 * a32) + a31 * (a12 * a23 - a13 * a22),
				-(a01 * (a22 * a33 - a23 * a32) - a21 * (a02 * a33 - a03 * a32) + a31 * (a02 * a23 - a03 * a22)),
				a01 * (a12 * a33 - a13 * a32) - a11 * (a02 * a33 - a03 * a32) + a31 * (a02 * a13 - a03 * a12),
				-(a01 * (a12 * a23 - a13 * a22) - a11 * (a02 * a23 - a03 * a22) + a21 * (a02 * a13 - a03 * a12)),
				-(a10 * (a22 * a33 - a23 * a32) - a20 * (a12 * a33 - a13 * a32) + a30 * (a12 * a23 - a13 * a22)),
				a00 * (a22 * a33 - a23 * a32) - a20 * (a02 * a33 - a03 * a32) + a30 * (a02 * a23 - a03 * a22),
				-(a00 * (a12 * a33 - a13 * a32) - a10 * (a02 * a33 - a03 * a32) + a30 * (a02 * a13 - a03 * a12)),
				a00 * (a12 * a23 - a13 * a22) - a10 * (a02 * a23 - a03 * a22) + a20 * (a02 * a13 - a03 * a12),
				a10 * (a21 * a33 - a23 * a31) - a20 * (a11 * a33 - a13 * a31) + a30 * (a11 * a23 - a13 * a21),
				-(a00 * (a21 * a33 - a23 * a31) - a20 * (a01 * a33 - a03 * a31) + a30 * (a01 * a23 - a03 * a21)),
				a00 * (a11 * a33 - a13 * a31) - a10 * (a01 * a33 - a03 * a31) + a30 * (a01 * a13 - a03 * a11),
				-(a00 * (a11 * a23 - a13 * a21) - a10 * (a01 * a23 - a03 * a21) + a20 * (a01 * a13 - a03 * a11)),
				-(a10 * (a21 * a32 - a22 * a31) - a20 * (a11 * a32 - a12 * a31) + a30 * (a11 * a22 - a12 * a21)),
				a00 * (a21 * a32 - a22 * a31) - a20 * (a01 * a32 - a02 * a31) + a30 * (a01 * a22 - a02 * a21),
				-(a00 * (a11 * a32 - a12 * a31) - a10 * (a01 * a32 - a02 * a31) + a30 * (a01 * a12 - a02 * a11)),
				a00 * (a11 * a22 - a12 * a21) - a10 * (a01 * a22 - a02 * a21) + a20 * (a01 * a12 - a02 * a11),
			),
		)
	}

	/**
	 * Returns the determinant of this matrix.
	 *
	 * @return Float The determinant.
	 */
	fun determinant(): Float {
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		val a30 = elements[12]
		val a31 = elements[13]
		val a32 = elements[14]
		val a33 = elements[15]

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

		return b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06
	}

	/**
	 * Returns this matrix multiplied by another matrix on the right.
	 *
	 * @param Mat4 other The right-hand matrix.
	 * @return Mat4 The product of this matrix and the other matrix.
	 */
	fun multiply(other: Mat4): Mat4 {
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		val a30 = elements[12]
		val a31 = elements[13]
		val a32 = elements[14]
		val a33 = elements[15]

		val b0 = other.elements[0]
		val b1 = other.elements[1]
		val b2 = other.elements[2]
		val b3 = other.elements[3]
		val output = FloatArray(16)

		output[0] = b0 * a00 + b1 * a10 + b2 * a20 + b3 * a30
		output[1] = b0 * a01 + b1 * a11 + b2 * a21 + b3 * a31
		output[2] = b0 * a02 + b1 * a12 + b2 * a22 + b3 * a32
		output[3] = b0 * a03 + b1 * a13 + b2 * a23 + b3 * a33

		val b4 = other.elements[4]
		val b5 = other.elements[5]
		val b6 = other.elements[6]
		val b7 = other.elements[7]
		output[4] = b4 * a00 + b5 * a10 + b6 * a20 + b7 * a30
		output[5] = b4 * a01 + b5 * a11 + b6 * a21 + b7 * a31
		output[6] = b4 * a02 + b5 * a12 + b6 * a22 + b7 * a32
		output[7] = b4 * a03 + b5 * a13 + b6 * a23 + b7 * a33

		val b8 = other.elements[8]
		val b9 = other.elements[9]
		val b10 = other.elements[10]
		val b11 = other.elements[11]
		output[8] = b8 * a00 + b9 * a10 + b10 * a20 + b11 * a30
		output[9] = b8 * a01 + b9 * a11 + b10 * a21 + b11 * a31
		output[10] = b8 * a02 + b9 * a12 + b10 * a22 + b11 * a32
		output[11] = b8 * a03 + b9 * a13 + b10 * a23 + b11 * a33

		val b12 = other.elements[12]
		val b13 = other.elements[13]
		val b14 = other.elements[14]
		val b15 = other.elements[15]
		output[12] = b12 * a00 + b13 * a10 + b14 * a20 + b15 * a30
		output[13] = b12 * a01 + b13 * a11 + b14 * a21 + b15 * a31
		output[14] = b12 * a02 + b13 * a12 + b14 * a22 + b15 * a32
		output[15] = b12 * a03 + b13 * a13 + b14 * a23 + b15 * a33

		return Mat4(output)
	}

	/**
	 * Returns a copy translated by the given vector.
	 *
	 * @param Vec3 translation The translation to apply.
	 * @return Mat4 The translated matrix.
	 */
	fun translate(translation: Vec3): Mat4 {
		val x = translation.x
		val y = translation.y
		val z = translation.z
		val output = elements.copyOf()

		output[12] = elements[0] * x + elements[4] * y + elements[8] * z + elements[12]
		output[13] = elements[1] * x + elements[5] * y + elements[9] * z + elements[13]
		output[14] = elements[2] * x + elements[6] * y + elements[10] * z + elements[14]
		output[15] = elements[3] * x + elements[7] * y + elements[11] * z + elements[15]

		return Mat4(output)
	}

	/**
	 * Returns a copy scaled by the given factors.
	 *
	 * @param Vec3 factors The x, y, and z scale factors.
	 * @return Mat4 The scaled matrix.
	 */
	fun scale(factors: Vec3): Mat4 {
		val x = factors.x
		val y = factors.y
		val z = factors.z

		return Mat4(
			floatArrayOf(
				elements[0] * x,
				elements[1] * x,
				elements[2] * x,
				elements[3] * x,
				elements[4] * y,
				elements[5] * y,
				elements[6] * y,
				elements[7] * y,
				elements[8] * z,
				elements[9] * z,
				elements[10] * z,
				elements[11] * z,
				elements[12],
				elements[13],
				elements[14],
				elements[15],
			),
		)
	}

	/**
	 * Returns a copy rotated around an arbitrary axis.
	 *
	 * @param Float radians The angle to rotate by in radians.
	 * @param Vec3 axis The axis to rotate around.
	 * @return Mat4? The rotated matrix, or null when the axis has zero length.
	 */
	fun rotate(radians: Float, axis: Vec3): Mat4? {
		val axisX = axis.x
		val axisY = axis.y
		val axisZ = axis.z
		var length = sqrt((axisX * axisX + axisY * axisY + axisZ * axisZ).toDouble()).toFloat()

		if (GlMatrixMath.absolute(length) < GlMatrixMath.epsilon()) {
			return null
		}

		length = 1f / length
		val x = axisX * length
		val y = axisY * length
		val z = axisZ * length
		val sinAngle = sin(radians.toDouble()).toFloat()
		val cosAngle = cos(radians.toDouble()).toFloat()
		val oneMinusCos = 1f - cosAngle

		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]

		val b00 = x * x * oneMinusCos + cosAngle
		val b01 = y * x * oneMinusCos + z * sinAngle
		val b02 = z * x * oneMinusCos - y * sinAngle
		val b10 = x * y * oneMinusCos - z * sinAngle
		val b11 = y * y * oneMinusCos + cosAngle
		val b12 = z * y * oneMinusCos + x * sinAngle
		val b20 = x * z * oneMinusCos + y * sinAngle
		val b21 = y * z * oneMinusCos - x * sinAngle
		val b22 = z * z * oneMinusCos + cosAngle
		val output = FloatArray(16)

		output[0] = a00 * b00 + a10 * b01 + a20 * b02
		output[1] = a01 * b00 + a11 * b01 + a21 * b02
		output[2] = a02 * b00 + a12 * b01 + a22 * b02
		output[3] = a03 * b00 + a13 * b01 + a23 * b02
		output[4] = a00 * b10 + a10 * b11 + a20 * b12
		output[5] = a01 * b10 + a11 * b11 + a21 * b12
		output[6] = a02 * b10 + a12 * b11 + a22 * b12
		output[7] = a03 * b10 + a13 * b11 + a23 * b12
		output[8] = a00 * b20 + a10 * b21 + a20 * b22
		output[9] = a01 * b20 + a11 * b21 + a21 * b22
		output[10] = a02 * b20 + a12 * b21 + a22 * b22
		output[11] = a03 * b20 + a13 * b21 + a23 * b22
		output[12] = elements[12]
		output[13] = elements[13]
		output[14] = elements[14]
		output[15] = elements[15]

		return Mat4(output)
	}

	/**
	 * Returns a copy rotated around the x axis.
	 *
	 * @param Float radians The angle to rotate by in radians.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateX(radians: Float): Mat4 {
		val sinAngle = sin(radians.toDouble()).toFloat()
		val cosAngle = cos(radians.toDouble()).toFloat()
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]

		return Mat4(
			floatArrayOf(
				elements[0],
				elements[1],
				elements[2],
				elements[3],
				a10 * cosAngle + a20 * sinAngle,
				a11 * cosAngle + a21 * sinAngle,
				a12 * cosAngle + a22 * sinAngle,
				a13 * cosAngle + a23 * sinAngle,
				a20 * cosAngle - a10 * sinAngle,
				a21 * cosAngle - a11 * sinAngle,
				a22 * cosAngle - a12 * sinAngle,
				a23 * cosAngle - a13 * sinAngle,
				elements[12],
				elements[13],
				elements[14],
				elements[15],
			),
		)
	}

	/**
	 * Returns a copy rotated around the y axis.
	 *
	 * @param Float radians The angle to rotate by in radians.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateY(radians: Float): Mat4 {
		val sinAngle = sin(radians.toDouble()).toFloat()
		val cosAngle = cos(radians.toDouble()).toFloat()
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]

		return Mat4(
			floatArrayOf(
				a00 * cosAngle - a20 * sinAngle,
				a01 * cosAngle - a21 * sinAngle,
				a02 * cosAngle - a22 * sinAngle,
				a03 * cosAngle - a23 * sinAngle,
				elements[4],
				elements[5],
				elements[6],
				elements[7],
				a00 * sinAngle + a20 * cosAngle,
				a01 * sinAngle + a21 * cosAngle,
				a02 * sinAngle + a22 * cosAngle,
				a03 * sinAngle + a23 * cosAngle,
				elements[12],
				elements[13],
				elements[14],
				elements[15],
			),
		)
	}

	/**
	 * Returns a copy rotated around the z axis.
	 *
	 * @param Float radians The angle to rotate by in radians.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateZ(radians: Float): Mat4 {
		val sinAngle = sin(radians.toDouble()).toFloat()
		val cosAngle = cos(radians.toDouble()).toFloat()
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]

		return Mat4(
			floatArrayOf(
				a00 * cosAngle + a10 * sinAngle,
				a01 * cosAngle + a11 * sinAngle,
				a02 * cosAngle + a12 * sinAngle,
				a03 * cosAngle + a13 * sinAngle,
				a10 * cosAngle - a00 * sinAngle,
				a11 * cosAngle - a01 * sinAngle,
				a12 * cosAngle - a02 * sinAngle,
				a13 * cosAngle - a03 * sinAngle,
				elements[8],
				elements[9],
				elements[10],
				elements[11],
				elements[12],
				elements[13],
				elements[14],
				elements[15],
			),
		)
	}

	/**
	 * Transforms a four-element vector by this matrix.
	 *
	 * @param FloatArray vector The four components to transform.
	 * @return FloatArray A new four-element transformed vector.
	 */
	fun multiplyWithVector(vector: FloatArray): FloatArray {
		val output = floatArrayOf(0f, 0f, 0f, 0f)

		for (row in 0 until 4) {
			for (column in 0 until 4) {
				output[row] += elements[4 * column + row] * vector[column]
			}
		}

		return output
	}

	override fun equals(other: Any?): Boolean {
		if (this === other) {
			return true
		}

		if (other !is Mat4) {
			return false
		}

		return elements.contentEquals(other.elements)
	}

	override fun hashCode(): Int = elements.contentHashCode()

	/**
	 * Factories for matrices built from scratch or from other representations.
	 */
	companion object {
		/**
		 * Creates an identity matrix.
		 *
		 * The Java Create and Identity_ both produced an identity matrix; the immutable type collapses
		 * them into one factory.
		 *
		 * @return Mat4 A new identity matrix.
		 */
		fun create(): Mat4 = identity()

		/**
		 * Creates an identity matrix.
		 *
		 * @return Mat4 A new identity matrix.
		 */
		fun identity(): Mat4 =
			Mat4(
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
				),
			)

		/**
		 * Copies the sixteen values of an array into a new matrix.
		 *
		 * The Java CloneIt and Copy both copied the source array into a matrix; this covers both.
		 *
		 * @param FloatArray values The column-major matrix elements.
		 * @return Mat4 A matrix holding a copy of those values.
		 */
		fun fromArray(values: FloatArray): Mat4 = Mat4(values.copyOf())

		/**
		 * Creates a rotation matrix from a quaternion and a translation.
		 *
		 * @param Quat quaternion The rotation quaternion.
		 * @param Vec3 translation The translation vector.
		 * @return Mat4 The combined transform.
		 */
		fun fromRotationTranslation(quaternion: Quat, translation: Vec3): Mat4 {
			val x = quaternion.x
			val y = quaternion.y
			val z = quaternion.z
			val quaternionW = quaternion.w
			val x2 = x + x
			val y2 = y + y
			val z2 = z + z

			val xx = x * x2
			val xy = x * y2
			val xz = x * z2
			val yy = y * y2
			val yz = y * z2
			val zz = z * z2
			val wx = quaternionW * x2
			val wy = quaternionW * y2
			val wz = quaternionW * z2

			return Mat4(
				floatArrayOf(
					1f - (yy + zz),
					xy + wz,
					xz - wy,
					0f,
					xy - wz,
					1f - (xx + zz),
					yz + wx,
					0f,
					xz + wy,
					yz - wx,
					1f - (xx + yy),
					0f,
					translation.x,
					translation.y,
					translation.z,
					1f,
				),
			)
		}

		/**
		 * Creates a rotation matrix from a quaternion.
		 *
		 * @param Quat quaternion The rotation quaternion.
		 * @return Mat4 The rotation matrix.
		 */
		fun fromQuaternion(quaternion: Quat): Mat4 {
			val x = quaternion.x
			val y = quaternion.y
			val z = quaternion.z
			val quaternionW = quaternion.w
			val x2 = x + x
			val y2 = y + y
			val z2 = z + z

			val xx = x * x2
			val xy = x * y2
			val xz = x * z2
			val yy = y * y2
			val yz = y * z2
			val zz = z * z2
			val wx = quaternionW * x2
			val wy = quaternionW * y2
			val wz = quaternionW * z2

			return Mat4(
				floatArrayOf(
					1f - (yy + zz),
					xy + wz,
					xz - wy,
					0f,
					xy - wz,
					1f - (xx + zz),
					yz + wx,
					0f,
					xz + wy,
					yz - wx,
					1f - (xx + yy),
					0f,
					0f,
					0f,
					0f,
					1f,
				),
			)
		}

		/**
		 * Creates a frustum projection matrix from its bounds.
		 *
		 * @param Float left The left bound.
		 * @param Float right The right bound.
		 * @param Float bottom The bottom bound.
		 * @param Float top The top bound.
		 * @param Float near The near bound.
		 * @param Float far The far bound.
		 * @return Mat4 The frustum matrix.
		 */
		fun frustum(left: Float, right: Float, bottom: Float, top: Float, near: Float, far: Float): Mat4 {
			val rightLeftInverse = 1f / (right - left)
			val topBottomInverse = 1f / (top - bottom)
			val nearFarInverse = 1f / (near - far)

			return Mat4(
				floatArrayOf(
					(near * 2f) * rightLeftInverse,
					0f,
					0f,
					0f,
					0f,
					(near * 2f) * topBottomInverse,
					0f,
					0f,
					(right + left) * rightLeftInverse,
					(top + bottom) * topBottomInverse,
					(far + near) * nearFarInverse,
					-1f,
					0f,
					0f,
					(far * near * 2f) * nearFarInverse,
					0f,
				),
			)
		}

		/**
		 * Creates a perspective projection matrix.
		 *
		 * @param Float verticalFieldOfView The vertical field of view in radians.
		 * @param Float aspectRatio The aspect ratio of the viewport.
		 * @param Float nearPlane The near bound of the frustum.
		 * @param Float farPlane The far bound of the frustum.
		 * @return Mat4 The perspective matrix.
		 */
		fun perspective(verticalFieldOfView: Float, aspectRatio: Float, nearPlane: Float, farPlane: Float): Mat4 {
			val tangent = tan((verticalFieldOfView / 2f).toDouble()).toFloat()
			val focalLength = 1f / tangent
			val nearFarInverse = 1f / (nearPlane - farPlane)

			return Mat4(
				floatArrayOf(
					focalLength / aspectRatio,
					0f,
					0f,
					0f,
					0f,
					focalLength,
					0f,
					0f,
					0f,
					0f,
					(farPlane + nearPlane) * nearFarInverse,
					-1f,
					0f,
					0f,
					(2f * farPlane * nearPlane) * nearFarInverse,
					0f,
				),
			)
		}

		/**
		 * Creates an orthographic projection matrix from its bounds.
		 *
		 * @param Float left The left bound.
		 * @param Float right The right bound.
		 * @param Float bottom The bottom bound.
		 * @param Float top The top bound.
		 * @param Float near The near bound.
		 * @param Float far The far bound.
		 * @return Mat4 The orthographic matrix.
		 */
		fun ortho(left: Float, right: Float, bottom: Float, top: Float, near: Float, far: Float): Mat4 {
			val leftRightInverse = 1f / (left - right)
			val bottomTopInverse = 1f / (bottom - top)
			val nearFarInverse = 1f / (near - far)

			return Mat4(
				floatArrayOf(
					-2f * leftRightInverse,
					0f,
					0f,
					0f,
					0f,
					-2f * bottomTopInverse,
					0f,
					0f,
					0f,
					0f,
					2f * nearFarInverse,
					0f,
					(left + right) * leftRightInverse,
					(top + bottom) * bottomTopInverse,
					(far + near) * nearFarInverse,
					1f,
				),
			)
		}

		/**
		 * Creates a look-at view matrix.
		 *
		 * @param Vec3 eye The viewer position.
		 * @param Vec3 center The point the viewer looks at.
		 * @param Vec3 up The vector pointing up.
		 * @return Mat4 The view matrix, or the identity when eye and center coincide.
		 */
		fun lookAt(eye: Vec3, center: Vec3, up: Vec3): Mat4 {
			val eyeX = eye.x
			val eyeY = eye.y
			val eyeZ = eye.z
			val upX = up.x
			val upY = up.y
			val upZ = up.z
			val centerX = center.x
			val centerY = center.y
			val centerZ = center.z

			if (
				GlMatrixMath.absolute(eyeX - centerX) < GlMatrixMath.epsilon() &&
				GlMatrixMath.absolute(eyeY - centerY) < GlMatrixMath.epsilon() &&
				GlMatrixMath.absolute(eyeZ - centerZ) < GlMatrixMath.epsilon()
			) {
				return identity()
			}

			var forwardX = eyeX - centerX
			var forwardY = eyeY - centerY
			var forwardZ = eyeZ - centerZ
			var length = 1f / sqrt((forwardX * forwardX + forwardY * forwardY + forwardZ * forwardZ).toDouble()).toFloat()
			forwardX *= length
			forwardY *= length
			forwardZ *= length

			var rightX = upY * forwardZ - upZ * forwardY
			var rightY = upZ * forwardX - upX * forwardZ
			var rightZ = upX * forwardY - upY * forwardX
			length = sqrt((rightX * rightX + rightY * rightY + rightZ * rightZ).toDouble()).toFloat()

			if (length == 0f) {
				rightX = 0f
				rightY = 0f
				rightZ = 0f
			} else {
				length = 1f / length
				rightX *= length
				rightY *= length
				rightZ *= length
			}

			var upVectorX = forwardY * rightZ - forwardZ * rightY
			var upVectorY = forwardZ * rightX - forwardX * rightZ
			var upVectorZ = forwardX * rightY - forwardY * rightX
			length = sqrt((upVectorX * upVectorX + upVectorY * upVectorY + upVectorZ * upVectorZ).toDouble()).toFloat()

			if (length == 0f) {
				upVectorX = 0f
				upVectorY = 0f
				upVectorZ = 0f
			} else {
				length = 1f / length
				upVectorX *= length
				upVectorY *= length
				upVectorZ *= length
			}

			return Mat4(
				floatArrayOf(
					rightX,
					upVectorX,
					forwardX,
					0f,
					rightY,
					upVectorY,
					forwardY,
					0f,
					rightZ,
					upVectorZ,
					forwardZ,
					0f,
					-(rightX * eyeX + rightY * eyeY + rightZ * eyeZ),
					-(upVectorX * eyeX + upVectorY * eyeY + upVectorZ * eyeZ),
					-(forwardX * eyeX + forwardY * eyeY + forwardZ * eyeZ),
					1f,
				),
			)
		}
	}
}