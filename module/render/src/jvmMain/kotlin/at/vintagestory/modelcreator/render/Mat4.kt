package at.vintagestory.modelcreator.render

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * A four-by-four matrix in column-major order, matching the Java glMatrix port.
 *
 * Every operation returns a new matrix.  Translation lives in elements twelve through fourteen, matching
 * the convention the Java camera and element transforms use.
 *
 * @property DoubleArray elements The sixteen column-major elements.
 */
class Mat4(private val elements: DoubleArray) {
	/**
	 * Returns the element at a flat column-major index.
	 *
	 * @param Int index The flat index from zero to fifteen.
	 * @return Double The element value.
	 */
	operator fun get(index: Int): Double = elements[index]

	/**
	 * Returns the element at a row and column.
	 *
	 * @param Int row The row from zero to three.
	 * @param Int column The column from zero to three.
	 * @return Double The element value.
	 */
	operator fun get(row: Int, column: Int): Double = elements[column * 4 + row]

	/**
	 * Returns a copy of the sixteen column-major elements.
	 *
	 * @return DoubleArray A fresh array.
	 */
	fun toDoubleArray(): DoubleArray = elements.copyOf()

	/**
	 * Returns the sixteen elements as single precision for shader uniforms.
	 *
	 * @return FloatArray A fresh float array.
	 */
	fun toFloatArray(): FloatArray = FloatArray(16) { elementIndex -> elements[elementIndex].toFloat() }

	/**
	 * Multiplies this matrix by another, applying the other operand first.
	 *
	 * @param Mat4 other The right-hand operand.
	 * @return Mat4 The matrix product.
	 */
	fun multiply(other: Mat4): Mat4 {
		val result = DoubleArray(16)

		for (column in 0 until 4) {
			for (row in 0 until 4) {
				var sum = 0.0

				for (shared in 0 until 4) {
					sum += elements[shared * 4 + row] * other.elements[column * 4 + shared]
				}

				result[column * 4 + row] = sum
			}
		}

		return Mat4(result)
	}

	/**
	 * Post-multiplies this matrix by a translation.
	 *
	 * @param Vec3 translation The translation vector.
	 * @return Mat4 The translated matrix.
	 */
	fun translate(translation: Vec3): Mat4 {
		val result = elements.copyOf()

		for (row in 0 until 4) {
			result[12 + row] =
				elements[row] * translation.x +
				elements[4 + row] * translation.y +
				elements[8 + row] * translation.z +
				elements[12 + row]
		}

		return Mat4(result)
	}

	/**
	 * Post-multiplies this matrix by a translation given as components.
	 *
	 * @param Double x The X translation.
	 * @param Double y The Y translation.
	 * @param Double z The Z translation.
	 * @return Mat4 The translated matrix.
	 */
	fun translate(x: Double, y: Double, z: Double): Mat4 = translate(Vec3(x, y, z))

	/**
	 * Post-multiplies this matrix by a scale.
	 *
	 * @param Double x The X scale.
	 * @param Double y The Y scale.
	 * @param Double z The Z scale.
	 * @return Mat4 The scaled matrix.
	 */
	fun scale(x: Double, y: Double, z: Double): Mat4 {
		val result = elements.copyOf()

		for (row in 0 until 4) {
			result[row] *= x
			result[4 + row] *= y
			result[8 + row] *= z
		}

		return Mat4(result)
	}

	/**
	 * Post-multiplies this matrix by an X rotation in degrees.
	 *
	 * @param Double degrees The rotation angle in degrees.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateXDegrees(degrees: Double): Mat4 {
		val radians = Math.toRadians(degrees)
		val sine = sin(radians)
		val cosine = cos(radians)
		val result = elements.copyOf()
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		result[4] = a10 * cosine + a20 * sine
		result[5] = a11 * cosine + a21 * sine
		result[6] = a12 * cosine + a22 * sine
		result[7] = a13 * cosine + a23 * sine
		result[8] = a20 * cosine - a10 * sine
		result[9] = a21 * cosine - a11 * sine
		result[10] = a22 * cosine - a12 * sine
		result[11] = a23 * cosine - a13 * sine

		return Mat4(result)
	}

	/**
	 * Post-multiplies this matrix by a Y rotation in degrees.
	 *
	 * @param Double degrees The rotation angle in degrees.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateYDegrees(degrees: Double): Mat4 {
		val radians = Math.toRadians(degrees)
		val sine = sin(radians)
		val cosine = cos(radians)
		val result = elements.copyOf()
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a20 = elements[8]
		val a21 = elements[9]
		val a22 = elements[10]
		val a23 = elements[11]
		result[0] = a00 * cosine - a20 * sine
		result[1] = a01 * cosine - a21 * sine
		result[2] = a02 * cosine - a22 * sine
		result[3] = a03 * cosine - a23 * sine
		result[8] = a00 * sine + a20 * cosine
		result[9] = a01 * sine + a21 * cosine
		result[10] = a02 * sine + a22 * cosine
		result[11] = a03 * sine + a23 * cosine

		return Mat4(result)
	}

	/**
	 * Post-multiplies this matrix by a Z rotation in degrees.
	 *
	 * @param Double degrees The rotation angle in degrees.
	 * @return Mat4 The rotated matrix.
	 */
	fun rotateZDegrees(degrees: Double): Mat4 {
		val radians = Math.toRadians(degrees)
		val sine = sin(radians)
		val cosine = cos(radians)
		val result = elements.copyOf()
		val a00 = elements[0]
		val a01 = elements[1]
		val a02 = elements[2]
		val a03 = elements[3]
		val a10 = elements[4]
		val a11 = elements[5]
		val a12 = elements[6]
		val a13 = elements[7]
		result[0] = a00 * cosine + a10 * sine
		result[1] = a01 * cosine + a11 * sine
		result[2] = a02 * cosine + a12 * sine
		result[3] = a03 * cosine + a13 * sine
		result[4] = a10 * cosine - a00 * sine
		result[5] = a11 * cosine - a01 * sine
		result[6] = a12 * cosine - a02 * sine
		result[7] = a13 * cosine - a03 * sine

		return Mat4(result)
	}

	/**
	 * Transforms a point, applying translation and perspective division.
	 *
	 * @param Vec3 point The point to transform.
	 * @return Vec3 The transformed point.
	 */
	fun transformPoint(point: Vec3): Vec3 {
		val x = elements[0] * point.x + elements[4] * point.y + elements[8] * point.z + elements[12]
		val y = elements[1] * point.x + elements[5] * point.y + elements[9] * point.z + elements[13]
		val z = elements[2] * point.x + elements[6] * point.y + elements[10] * point.z + elements[14]
		val homogeneous = elements[3] * point.x + elements[7] * point.y + elements[11] * point.z + elements[15]

		if (homogeneous == 0.0 || homogeneous == 1.0) {
			return Vec3(x, y, z)
		}

		return Vec3(x / homogeneous, y / homogeneous, z / homogeneous)
	}

	/**
	 * Transforms a direction vector without translation.
	 *
	 * @param Vec3 vector The direction to transform.
	 * @return Vec3 The transformed direction.
	 */
	fun transformDirection(vector: Vec3): Vec3 {
		val x = elements[0] * vector.x + elements[4] * vector.y + elements[8] * vector.z
		val y = elements[1] * vector.x + elements[5] * vector.y + elements[9] * vector.z
		val z = elements[2] * vector.x + elements[6] * vector.y + elements[10] * vector.z

		return Vec3(x, y, z)
	}

	/**
	 * Transforms a homogeneous vector and returns all four components.
	 *
	 * @param Double x The X component.
	 * @param Double y The Y component.
	 * @param Double z The Z component.
	 * @param Double homogeneous The homogeneous component.
	 * @return DoubleArray The four transformed components.
	 */
	fun transformVector4(x: Double, y: Double, z: Double, homogeneous: Double): DoubleArray {
		val result = DoubleArray(4)

		for (row in 0 until 4) {
			result[row] =
				elements[row] * x +
				elements[4 + row] * y +
				elements[8 + row] * z +
				elements[12 + row] * homogeneous
		}

		return result
	}

	/**
	 * Returns the inverse matrix when this matrix is invertible.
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

		if (determinant == 0.0) {
			return null
		}

		val inverseDeterminant = 1.0 / determinant

		return Mat4(
			doubleArrayOf(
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

	companion object {
		/**
		 * Returns the identity matrix.
		 *
		 * @return Mat4 The identity.
		 */
		fun identity(): Mat4 =
			Mat4(
				doubleArrayOf(
					1.0,
					0.0,
					0.0,
					0.0,
					0.0,
					1.0,
					0.0,
					0.0,
					0.0,
					0.0,
					1.0,
					0.0,
					0.0,
					0.0,
					0.0,
					1.0,
				),
			)

		/**
		 * Builds a translation matrix.
		 *
		 * @param Double x The X translation.
		 * @param Double y The Y translation.
		 * @param Double z The Z translation.
		 * @return Mat4 The translation matrix.
		 */
		fun translation(x: Double, y: Double, z: Double): Mat4 = identity().translate(x, y, z)

		/**
		 * Builds a matrix by post-multiplying a translation onto another matrix.
		 *
		 * @param Mat4 matrix The source matrix.
		 * @param Vec3 translation The translation vector.
		 * @return Mat4 The translated matrix.
		 */
		fun translated(matrix: Mat4, translation: Vec3): Mat4 = matrix.translate(translation)

		/**
		 * Builds the GLU-compatible perspective projection matrix.
		 *
		 * @param Double fieldOfViewDegrees The vertical field of view in degrees.
		 * @param Double aspect The viewport width divided by height.
		 * @param Double near The near clip distance.
		 * @param Double far The far clip distance.
		 * @return Mat4 The projection matrix.
		 */
		fun perspective(fieldOfViewDegrees: Double, aspect: Double, near: Double, far: Double): Mat4 {
			val focalLength = 1.0 / tan(Math.toRadians(fieldOfViewDegrees) / 2.0)
			val rangeInverse = 1.0 / (near - far)

			return Mat4(
				doubleArrayOf(
					focalLength / aspect,
					0.0,
					0.0,
					0.0,
					0.0,
					focalLength,
					0.0,
					0.0,
					0.0,
					0.0,
					(far + near) * rangeInverse,
					-1.0,
					0.0,
					0.0,
					(2.0 * far * near) * rangeInverse,
					0.0,
				),
			)
		}

		/**
		 * Builds an orthographic projection matching gluOrtho2D with the top at zero.
		 *
		 * @param Double left The left coordinate.
		 * @param Double right The right coordinate.
		 * @param Double bottom The bottom coordinate.
		 * @param Double top The top coordinate.
		 * @param Double near The near depth.
		 * @param Double far The far depth.
		 * @return Mat4 The orthographic projection matrix.
		 */
		fun orthographic(left: Double, right: Double, bottom: Double, top: Double, near: Double, far: Double): Mat4 {
			val widthInverse = 1.0 / (right - left)
			val heightInverse = 1.0 / (top - bottom)
			val depthInverse = 1.0 / (far - near)

			return Mat4(
				doubleArrayOf(
					2.0 * widthInverse,
					0.0,
					0.0,
					0.0,
					0.0,
					2.0 * heightInverse,
					0.0,
					0.0,
					0.0,
					0.0,
					-2.0 * depthInverse,
					0.0,
					-(right + left) * widthInverse,
					-(top + bottom) * heightInverse,
					-(far + near) * depthInverse,
					1.0,
				),
			)
		}
	}
}