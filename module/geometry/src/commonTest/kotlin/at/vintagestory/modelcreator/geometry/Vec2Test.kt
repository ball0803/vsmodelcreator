package at.vintagestory.modelcreator.geometry

import kotlin.test.Test
import kotlin.test.assertEquals

class Vec2Test {
	/**
	 * The two-dimensional arithmetic matches the glMatrix formulas.
	 */
	@Test
	fun vectorArithmeticMatchesGlMatrix() {
		val first = Vec2(3f, 4f)
		val second = Vec2(2f, 1f)

		assertEquals(Vec2(5f, 5f), first.add(second))
		assertEquals(Vec2(1f, 3f), first.subtract(second))
		assertEquals(Vec2(6f, 4f), first.multiply(second))
		assertEquals(Vec2(1.5f, 4f), first.divide(second))
		assertEquals(Vec2(2f, 1f), first.min(second))
		assertEquals(Vec2(3f, 4f), first.max(second))
		assertEquals(Vec2(6f, 8f), first.scale(2f))
		assertEquals(Vec2(7f, 6f), first.scaleAndAdd(second, 2f))
		assertEquals(5f, first.length())
		assertEquals(25f, first.squaredLength())
		assertEquals(10f, first.dot(second))
		assertEquals(Vec3(0f, 0f, -5f), first.cross(second))
		assertEquals(Vec2(-3f, -4f), first.negate())
		assertEquals(Vec2(2.5f, 2.5f), first.lerp(second, 0.5f))
		assertEquals(Vec2(0.6f, 0.8f), first.normalized())
		assertEquals(5f, first.distance(Vec2(6f, 8f)), 1e-6f)
		assertEquals(5f, first.squaredDistance(Vec2(4f, 6f)), 1e-6f)
	}

	/**
	 * A zero-length vector stays unchanged when normalized, matching the Java branch.
	 */
	@Test
	fun zeroVectorStaysUnchangedWhenNormalized() {
		assertEquals(Vec2(0f, 0f), Vec2(0f, 0f).normalized())
	}

	/**
	 * TransformMat4 uses implicit z zero and w one.
	 */
	@Test
	fun transformMat4UsesImplicitZAndW() {
		val matrix = Mat4.identity().translate(Vec3(1f, 2f, 3f))

		assertEquals(Vec2(5f, 7f), Vec2(4f, 5f).transformMat4(matrix))
	}
}