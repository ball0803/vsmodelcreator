package at.vintagestory.modelcreator.runtime

import at.vintagestory.modelcreator.runtime.animation.EntityActivityStoppedHandling
import at.vintagestory.modelcreator.runtime.animation.EntityAnimationEndHandling
import at.vintagestory.modelcreator.runtime.facing.Axis
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimationTest {
	/**
	 * Pins a keyframe element's position, rotation, stretch, and origin transform fields.
	 */
	@Test
	fun aKeyframeElementKeepsItsTransformFields() {
		val entry =
			AnimFrameElement(
				animatedElementId = ElementId("Leg"),
				positionSet = true,
				rotationSet = true,
				stretchSet = true,
				rotShortestDistanceX = true,
				rotShortestDistanceY = false,
				rotShortestDistanceZ = true,
				offsetX = 1.0,
				offsetY = 2.0,
				offsetZ = 3.0,
				stretchX = 1.5,
				stretchY = 2.5,
				stretchZ = 3.5,
				rotationX = 10.0,
				rotationY = 20.0,
				rotationZ = 30.0,
				originX = 4.0,
				originY = 5.0,
				originZ = 6.0,
				frameNumber = 7,
				isKeyFrame = true,
			)

		assertEquals(ElementId("Leg"), entry.animatedElementId)
		assertTrue(entry.positionSet)
		assertTrue(entry.rotationSet)
		assertTrue(entry.stretchSet)
		assertTrue(entry.rotShortestDistanceX)
		assertFalse(entry.rotShortestDistanceY)
		assertTrue(entry.rotShortestDistanceZ)
		assertEquals(1.0, entry.offsetX)
		assertEquals(2.0, entry.offsetY)
		assertEquals(3.0, entry.offsetZ)
		assertEquals(1.5, entry.stretchX)
		assertEquals(2.5, entry.stretchY)
		assertEquals(3.5, entry.stretchZ)
		assertEquals(10.0, entry.rotationX)
		assertEquals(20.0, entry.rotationY)
		assertEquals(30.0, entry.rotationZ)
		assertEquals(4.0, entry.originX)
		assertEquals(5.0, entry.originY)
		assertEquals(6.0, entry.originZ)
		assertEquals(7, entry.frameNumber)
		assertTrue(entry.isKeyFrame)
	}

	/**
	 * Pins a default keyframe element to zero offsets, unit stretches, and zero rotations.
	 */
	@Test
	fun aKeyframeElementStartsWithZeroTransformsAndUnitStretch() {
		val entry = AnimFrameElement()

		assertEquals(0.0, entry.offsetX)
		assertEquals(0.0, entry.offsetY)
		assertEquals(0.0, entry.offsetZ)
		assertEquals(1.0, entry.stretchX)
		assertEquals(1.0, entry.stretchY)
		assertEquals(1.0, entry.stretchZ)
		assertEquals(0.0, entry.rotationX)
		assertEquals(0.0, entry.originX)
		assertFalse(entry.positionSet)
		assertTrue(entry.childElementIds.isEmpty())
		assertTrue(entry.attachmentPointIds.isEmpty())
	}

	/**
	 * Pins an animation frame to looking up its flat element entries by typed id.
	 */
	@Test
	fun anAnimationFrameFindsItsFlatElementEntry() {
		val legEntry = AnimFrameElement(animatedElementId = ElementId("Leg"), offsetY = 2.0)
		val frame = AnimationFrame(frameNumber = 3, elements = listOf(legEntry), isKeyFrame = true)

		assertTrue(frame.hasElements())
		assertEquals(3, frame.frameNumber)
		assertTrue(frame.isKeyFrame)
		assertEquals(legEntry, frame.keyFrameElementFor(ElementId("Leg")))
		assertNull(frame.keyFrameElementFor(ElementId("Arm")))
		assertFalse(AnimationFrame().hasElements())
	}

	/**
	 * Pins the default animation policy and the frame lookup and code fallback.
	 */
	@Test
	fun anAnimationDefaultsToThirtyFramesRewindAndRepeat() {
		val keyFrame = AnimationFrame(frameNumber = 5, isKeyFrame = true)
		val animation = Animation(name = AnimationId("Walk"), keyframes = listOf(keyFrame))

		assertEquals(30, animation.quantityFrames)
		assertEquals(EntityActivityStoppedHandling.Rewind, animation.onActivityStopped)
		assertEquals(EntityAnimationEndHandling.Repeat, animation.onAnimationEnd)
		assertEquals(keyFrame, animation.keyFrameAt(5))
		assertNull(animation.keyFrameAt(6))
		assertEquals("walk", animation.effectiveCode())
		assertEquals("walking", animation.copy(code = "walking").effectiveCode())
	}

	/**
	 * Pins the effective code to Java getCode: only null and the literal null string fall back, and other codes keep their exact text.
	 */
	@Test
	fun animationEffectiveCodeFallsBackOnlyForNullAndTheLiteralNullString() {
		val animation = Animation(name = AnimationId("Walk"))
		assertEquals("walk", animation.effectiveCode())
		assertEquals("walk", animation.copy(code = null).effectiveCode())
		assertEquals("walk", animation.copy(code = "null").effectiveCode())
		assertEquals("  ", animation.copy(code = "  ").effectiveCode())
		assertEquals("", animation.copy(code = "").effectiveCode())
		assertEquals("MiXeD", animation.copy(code = "MiXeD").effectiveCode())
	}

	/**
	 * Pins the animation handling enums to their declaration order and document index.
	 */
	@Test
	fun handlingEnumsKeepDocumentOrderAndIndex() {
		assertEquals(
			listOf("PlayTillEnd", "Rewind", "Stop", "EaseOut"),
			EntityActivityStoppedHandling.entries.map { handling -> handling.name },
		)
		assertEquals(
			listOf(0, 1, 2, 3),
			EntityActivityStoppedHandling.entries.map { handling -> handling.index() },
		)
		assertEquals(
			listOf("Repeat", "Hold", "Stop", "EaseOut"),
			EntityAnimationEndHandling.entries.map { handling -> handling.name },
		)
		assertEquals(
			listOf(0, 1, 2, 3),
			EntityAnimationEndHandling.entries.map { handling -> handling.index() },
		)
		assertEquals(listOf(Axis.X, Axis.Y, Axis.Z), Axis.entries)
	}
}