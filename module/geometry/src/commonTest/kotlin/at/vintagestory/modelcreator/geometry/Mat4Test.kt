package at.vintagestory.modelcreator.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Mat4Test {
	/**
	 * The identity matrix has ones on its main diagonal and zeros everywhere else.
	 */
	@Test
	fun identityMatrixHasOnesOnDiagonalAndZerosElsewhere() {
		val expected =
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

		assertMatrixEquals(expected, Mat4.identity())
		assertMatrixEquals(expected, Mat4.create())
	}

	/**
	 * Multiplying by the identity leaves a matrix unchanged on either side.
	 */
	@Test
	fun multiplyingByTheIdentityLeavesTheMatrixUnchanged() {
		val matrix = Mat4.identity().translate(Vec3(1f, 2f, 3f)).rotateZ(0.5f)!!.scale(Vec3(2f, 3f, 4f))
		val expected = matrix.toFloatArray()

		assertMatrixEquals(expected, matrix.multiply(Mat4.identity()))
		assertMatrixEquals(expected, Mat4.identity().multiply(matrix))
	}

	/**
	 * The multiply method computes the product in the Java operand order.
	 */
	@Test
	fun multiplicationAppliesTheRightOperandFirst() {
		val translation = Mat4.identity().translate(Vec3(1f, 2f, 3f))
		val scale = Mat4.identity().scale(Vec3(2f, 3f, 4f))

		assertMatrixEquals(
			floatArrayOf(
				2f,
				0f,
				0f,
				0f,
				0f,
				3f,
				0f,
				0f,
				0f,
				0f,
				4f,
				0f,
				1f,
				2f,
				3f,
				1f,
			),
			translation.multiply(scale),
		)
		assertMatrixEquals(
			floatArrayOf(
				2f,
				0f,
				0f,
				0f,
				0f,
				3f,
				0f,
				0f,
				0f,
				0f,
				4f,
				0f,
				2f,
				6f,
				12f,
				1f,
			),
			scale.multiply(translation),
		)
	}

	/**
	 * Transposing swaps rows and columns and transposing again restores the original matrix.
	 */
	@Test
	fun transposeSwapsRowsAndColumnsAndRoundTrips() {
		val matrix = rotatedTranslatedMatrix()
		val transposed = matrix.transpose()

		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				-0.47942555f,
				0f,
				-0.08126855f,
				0.47942555f,
				0.87758255f,
				0f,
				2.2345905f,
				0f,
				0f,
				1f,
				3f,
				0f,
				0f,
				0f,
				1f,
			),
			transposed,
		)
		assertMatrixEquals(matrix.toFloatArray(), transposed.transpose())
	}

	/**
	 * Inverting a matrix matches the Java reference and yields the identity in both orders.
	 */
	@Test
	fun inversionRoundTripsToIdentity() {
		val matrix = rotatedTranslatedMatrix()
		val inverse = assertNotNull(matrix.invert())

		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				-0.47942555f,
				0f,
				0f,
				0.47942555f,
				0.87758255f,
				0f,
				0f,
				0f,
				0f,
				1f,
				0f,
				-0.99999994f,
				-1.9999999f,
				-3f,
				1f,
			),
			inverse,
		)
		assertMatrixEquals(Mat4.identity().toFloatArray(), matrix.multiply(inverse))
		assertMatrixEquals(Mat4.identity().toFloatArray(), inverse.multiply(matrix))
	}

	/**
	 * A singular matrix has a zero determinant and no inverse.
	 */
	@Test
	fun singularMatrixHasNoInverse() {
		val singular = Mat4.identity().scale(Vec3(1f, 0f, 1f))

		assertEquals(0f, singular.determinant())
		assertNull(singular.invert())
	}

	/**
	 * The adjoint and determinant match the Java reference for a rotation and translation.
	 */
	@Test
	fun adjointAndDeterminantMatchTheJavaReference() {
		val matrix = rotatedTranslatedMatrix()

		assertEquals(1f, matrix.determinant())
		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				-0.47942555f,
				0f,
				0f,
				0.47942555f,
				0.87758255f,
				0f,
				0f,
				0f,
				0f,
				1f,
				0f,
				-0.99999994f,
				-1.9999999f,
				-3f,
				1f,
			),
			matrix.adjoint(),
		)
	}

	/**
	 * Translation writes the vector into the last column of the identity matrix.
	 */
	@Test
	fun translationWritesTheLastColumn() {
		val matrix = Mat4.identity().translate(Vec3(1f, 2f, 3f))

		assertMatrixEquals(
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
				1f,
				2f,
				3f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Scaling multiplies the first three rows of a matrix and leaves the translation column untouched.
	 */
	@Test
	fun scaleMatchesTheJavaReference() {
		val matrix = Mat4.identity().translate(Vec3(1f, 2f, 3f)).scale(Vec3(2f, 3f, 4f))

		assertMatrixEquals(
			floatArrayOf(
				2f,
				0f,
				0f,
				0f,
				0f,
				3f,
				0f,
				0f,
				0f,
				0f,
				4f,
				0f,
				1f,
				2f,
				3f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Rotating around x matches the Java reference matrix.
	 */
	@Test
	fun rotateXMatchesTheJavaReference() {
		val matrix = Mat4.identity().rotateX(0.5f)

		assertMatrixEquals(
			floatArrayOf(
				1f,
				0f,
				0f,
				0f,
				0f,
				0.87758255f,
				0.47942555f,
				0f,
				0f,
				-0.47942555f,
				0.87758255f,
				0f,
				0f,
				0f,
				0f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Rotating around y matches the Java reference matrix.
	 */
	@Test
	fun rotateYMatchesTheJavaReference() {
		val matrix = Mat4.identity().rotateY(0.5f)

		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				0f,
				-0.47942555f,
				0f,
				0f,
				1f,
				0f,
				0f,
				0.47942555f,
				0f,
				0.87758255f,
				0f,
				0f,
				0f,
				0f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Rotating around z matches the Java reference matrix.
	 */
	@Test
	fun rotateZMatchesTheJavaReference() {
		val matrix = Mat4.identity().rotateZ(0.5f)

		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				0.47942555f,
				0f,
				0f,
				-0.47942555f,
				0.87758255f,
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
			matrix,
		)
	}

	/**
	 * Rotating around an arbitrary axis matches the Java reference matrix.
	 */
	@Test
	fun rotateAroundArbitraryAxisMatchesTheJavaReference() {
		val matrix = assertNotNull(Mat4.identity().rotate(0.7f, Vec3(1f, 2f, 3f)))

		assertMatrixEquals(
			floatArrayOf(
				0.7816392f,
				0.5501172f,
				-0.29395786f,
				0f,
				-0.4829293f,
				0.8320302f,
				0.2729563f,
				0f,
				0.39473978f,
				-0.07139251f,
				0.916015f,
				0f,
				0f,
				0f,
				0f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Rotating around a zero axis returns null as the Java method did.
	 */
	@Test
	fun zeroAxisRotationReturnsNull() {
		assertNull(Mat4.identity().rotate(0.5f, Vec3(0f, 0f, 0f)))
	}

	/**
	 * Rotating and then translating matches the Java reference matrix and vector transform.
	 */
	@Test
	fun rotateThenTranslateMatchesTheJavaReference() {
		val matrix = rotatedTranslatedMatrix()

		assertMatrixEquals(
			floatArrayOf(
				0.87758255f,
				0.47942555f,
				0f,
				0f,
				-0.47942555f,
				0.87758255f,
				0f,
				0f,
				0f,
				0f,
				1f,
				0f,
				-0.08126855f,
				2.2345905f,
				3f,
				1f,
			),
			matrix,
		)
		assertFloatArrayEquals(
			floatArrayOf(-0.1625371f, 4.469181f, 6f, 1f),
			matrix.multiplyWithVector(floatArrayOf(1f, 2f, 3f, 1f)),
		)
	}

	/**
	 * The perspective projection matches the Java reference matrix.
	 */
	@Test
	fun perspectiveProjectionMatchesTheJavaReference() {
		val matrix = Mat4.perspective(1f, 1.5f, 0.1f, 100f)

		assertMatrixEquals(
			floatArrayOf(
				1.2203251f,
				0f,
				0f,
				0f,
				0f,
				1.8304877f,
				0f,
				0f,
				0f,
				0f,
				-1.002002f,
				-1f,
				0f,
				0f,
				-0.2002002f,
				0f,
			),
			matrix,
		)
	}

	/**
	 * The orthographic projection matches the Java reference matrix.
	 */
	@Test
	fun orthographicProjectionMatchesTheJavaReference() {
		val matrix = Mat4.ortho(-2f, 2f, -1f, 1f, 0.1f, 100f)

		assertMatrixEquals(
			floatArrayOf(
				0.5f,
				0f,
				0f,
				0f,
				0f,
				1f,
				0f,
				0f,
				0f,
				0f,
				-0.02002002f,
				0f,
				0f,
				0f,
				-1.002002f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * The frustum projection matches the Java reference matrix.
	 */
	@Test
	fun frustumProjectionMatchesTheJavaReference() {
		val matrix = Mat4.frustum(-1f, 1f, -1f, 1f, 1f, 10f)

		assertMatrixEquals(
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
				-1.2222222f,
				-1f,
				0f,
				0f,
				-2.2222223f,
				0f,
			),
			matrix,
		)
	}

	/**
	 * The look-at view matches the Java reference for a trivial and a rotated view.
	 */
	@Test
	fun lookAtMatchesTheJavaReference() {
		val straight = Mat4.lookAt(Vec3(0f, 0f, 5f), Vec3(0f, 0f, 0f), Vec3(0f, 1f, 0f))

		assertMatrixEquals(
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
				-5f,
				1f,
			),
			straight,
		)

		val angled = Mat4.lookAt(Vec3(1f, 2f, 3f), Vec3(0f, 0f, 0f), Vec3(0f, 1f, 0f))

		assertMatrixEquals(
			floatArrayOf(
				0.9486834f,
				-0.16903086f,
				0.26726124f,
				0f,
				0f,
				0.8451543f,
				0.5345225f,
				0f,
				-0.3162278f,
				-0.5070926f,
				0.8017837f,
				0f,
				0f,
				1.1920929E-7f,
				-3.7416573f,
				1f,
			),
			angled,
		)
	}

	/**
	 * A look-at whose eye and center coincide returns the identity matrix.
	 */
	@Test
	fun lookAtWithCoincidentEyeAndCenterReturnsIdentity() {
		val matrix = Mat4.lookAt(Vec3(1f, 2f, 3f), Vec3(1f, 2f, 3f), Vec3(0f, 1f, 0f))

		assertMatrixEquals(Mat4.identity().toFloatArray(), matrix)
	}

	/**
	 * A matrix built from a quaternion matches the Java reference.
	 */
	@Test
	fun fromQuaternionMatchesTheJavaReference() {
		val quaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)
		val matrix = Mat4.fromQuaternion(quaternion)

		assertMatrixEquals(
			floatArrayOf(
				0.6712122f,
				0.5653542f,
				-0.47942552f,
				0f,
				-0.50708187f,
				0.82195437f,
				0.2593434f,
				0f,
				0.5406868f,
				0.06903357f,
				0.83838665f,
				0f,
				0f,
				0f,
				0f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * A matrix built from a quaternion and translation matches the Java reference.
	 */
	@Test
	fun fromRotationTranslationMatchesTheJavaReference() {
		val quaternion = intrinsicXyzToQuaternion(0.3, 0.5, 0.7)
		val matrix = Mat4.fromRotationTranslation(quaternion, Vec3(1f, 2f, 3f))

		assertMatrixEquals(
			floatArrayOf(
				0.6712122f,
				0.5653542f,
				-0.47942552f,
				0f,
				-0.50708187f,
				0.82195437f,
				0.2593434f,
				0f,
				0.5406868f,
				0.06903357f,
				0.83838665f,
				0f,
				1f,
				2f,
				3f,
				1f,
			),
			matrix,
		)
	}

	/**
	 * Copying and array access preserve the column-major layout.
	 */
	@Test
	fun copyAndIndexedAccessPreserveColumnMajorLayout() {
		val matrix = rotatedTranslatedMatrix()
		val copy = matrix.copy()

		assertEquals(matrix.toFloatArray().size, copy.toFloatArray().size)
		assertEquals(matrix[12], matrix[0, 3])
		assertEquals(matrix[4], matrix[0, 1])
		assertEquals(matrix.determinant(), copy.determinant())
		assertTrue(matrix.toFloatArray().contentEquals(copy.toFloatArray()))
	}

	private fun rotatedTranslatedMatrix(): Mat4 =
		Mat4.identity().rotateZ(0.5f)!!.translate(Vec3(1f, 2f, 3f))
}