package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimationEditingTest {
	/**
	 * Pins interpolation of all three channels between two key frames.
	 */
	@Test
	fun twoKeyFramesInterpolatePositionRotationAndStretchChannels() {
		val legId = ElementId("Leg")
		val root = Element(name = legId)
		val firstFrame =
			AnimationFrame(
				frameNumber = 0,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(
							animatedElementId = legId,
							positionSet = true,
							rotationSet = true,
							stretchSet = true,
							frameNumber = 0,
							isKeyFrame = true,
						),
					),
			)
		val secondFrame =
			AnimationFrame(
				frameNumber = 5,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(
							animatedElementId = legId,
							positionSet = true,
							rotationSet = true,
							stretchSet = true,
							offsetX = 10.0,
							offsetY = 20.0,
							offsetZ = 30.0,
							stretchX = 2.0,
							stretchY = 3.0,
							stretchZ = 4.0,
							rotationX = 90.0,
							rotationY = 180.0,
							rotationZ = 270.0,
							frameNumber = 5,
							isKeyFrame = true,
						),
					),
			)
		val animation =
			Animation(
				name = AnimationId("Walk"),
				quantityFrames = 10,
				keyframes = listOf(firstFrame, secondFrame),
			)
		val frames = animation.calculateAllFrames(listOf(root)).allFrames

		assertEquals(10, frames.size)
		val frameOne = assertNotNull(frames[1].keyFrameElementFor(legId))

		assertEquals(2.0, frameOne.offsetX, 1e-9)
		assertEquals(4.0, frameOne.offsetY, 1e-9)
		assertEquals(6.0, frameOne.offsetZ, 1e-9)
		assertEquals(18.0, frameOne.rotationX, 1e-9)
		assertEquals(36.0, frameOne.rotationY, 1e-9)
		assertEquals(54.0, frameOne.rotationZ, 1e-9)
		assertEquals(1.2, frameOne.stretchX, 1e-9)
		assertEquals(1.4, frameOne.stretchY, 1e-9)
		assertEquals(1.6, frameOne.stretchZ, 1e-9)
		val frameFive = assertNotNull(frames[5].keyFrameElementFor(legId))

		assertEquals(10.0, frameFive.offsetX, 1e-9)
		assertEquals(20.0, frameFive.offsetY, 1e-9)
		assertEquals(30.0, frameFive.offsetZ, 1e-9)
		assertEquals(90.0, frameFive.rotationX, 1e-9)
		assertEquals(2.0, frameFive.stretchX, 1e-9)
		val frameNine = assertNotNull(frames[9].keyFrameElementFor(legId))

		assertEquals(2.0, frameNine.offsetX, 1e-9)
		assertEquals(4.0, frameNine.offsetY, 1e-9)
		assertEquals(18.0, frameNine.rotationX, 1e-9)
		assertEquals(1.2, frameNine.stretchX, 1e-9)
	}

	/**
	 * Pins interpolation wrapping past the animation length from the last key frame to the first.
	 */
	@Test
	fun keyFramesWrapAroundPastTheAnimationLength() {
		val legId = ElementId("Leg")
		val lateFrame =
			AnimationFrame(
				frameNumber = 9,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(
							animatedElementId = legId,
							positionSet = true,
							offsetX = 6.0,
							frameNumber = 9,
							isKeyFrame = true,
						),
					),
			)
		val earlyFrame =
			AnimationFrame(
				frameNumber = 2,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(
							animatedElementId = legId,
							positionSet = true,
							offsetX = 18.0,
							frameNumber = 2,
							isKeyFrame = true,
						),
					),
			)
		val animation =
			Animation(
				name = AnimationId("Wrap"),
				quantityFrames = 12,
				keyframes = listOf(earlyFrame, lateFrame),
			)
		val frames = animation.calculateAllFrames(listOf(Element(name = legId))).allFrames

		assertEquals(8.4, assertNotNull(frames[10].keyFrameElementFor(legId)).offsetX, 1e-9)
		assertEquals(13.2, assertNotNull(frames[0].keyFrameElementFor(legId)).offsetX, 1e-9)
		assertEquals(15.6, assertNotNull(frames[1].keyFrameElementFor(legId)).offsetX, 1e-9)
		assertEquals(18.0, assertNotNull(frames[2].keyFrameElementFor(legId)).offsetX, 1e-9)
	}

	/**
	 * Pins a lone key frame channel to hold across every computed frame.
	 */
	@Test
	fun singletonChannelHoldsItsValueAcrossTheAnimation() {
		val legId = ElementId("Leg")
		val onlyFrame =
			AnimationFrame(
				frameNumber = 2,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(
							animatedElementId = legId,
							positionSet = true,
							offsetY = 7.0,
							frameNumber = 2,
							isKeyFrame = true,
						),
					),
			)
		val animation =
			Animation(
				name = AnimationId("Hold"),
				quantityFrames = 5,
				keyframes = listOf(onlyFrame),
			)
		val frames = animation.calculateAllFrames(listOf(Element(name = legId))).allFrames

		assertEquals(5, frames.size)

		for (frame in frames) {
			val entry = assertNotNull(frame.keyFrameElementFor(legId))

			assertEquals(7.0, entry.offsetY, 1e-9)
			assertTrue(entry.positionSet)
			assertFalse(entry.rotationSet)
		}
	}

	/**
	 * Pins relation resolution to drop missing element ids and sync frame numbers.
	 */
	@Test
	fun resolveRelationsDropsMissingElementsAndSyncsFrameNumbers() {
		val legId = ElementId("Leg")
		val missingId = ElementId("Missing")
		val keyFrame =
			AnimationFrame(
				frameNumber = 3,
				isKeyFrame = true,
				elements =
					listOf(
						AnimFrameElement(animatedElementId = legId, frameNumber = 0, isKeyFrame = true),
						AnimFrameElement(animatedElementId = missingId, frameNumber = 0, isKeyFrame = true),
					),
			)
		val animation =
			Animation(
				name = AnimationId("Resolve"),
				quantityFrames = 6,
				keyframes = listOf(keyFrame),
			)
		val resolved = animation.resolveRelations(listOf(Element(name = legId)))

		assertEquals(1, resolved.keyframes.first().elements.size)
		assertEquals(legId, resolved.keyframes.first().elements.first().animatedElementId)
		assertEquals(3, resolved.keyframes.first().elements.first().frameNumber)
	}

	/**
	 * Pins key frame and entry creation to sorted insertion and stable lookup.
	 */
	@Test
	fun getOrCreateKeyFrameElementInsertsSortedFramesAndEntries() {
		val legId = ElementId("Leg")
		val armId = ElementId("Arm")
		val animation = Animation(name = AnimationId("Edit"), quantityFrames = 10)
		val late = animation.getOrCreateKeyFrameElement(legId, 4)

		assertEquals(listOf(4), late.animation.frameNumbers())
		assertEquals(4, late.element.frameNumber)
		assertTrue(late.element.isKeyFrame)
		val early = late.animation.getOrCreateKeyFrameElement(legId, 2)

		assertEquals(listOf(2, 4), early.animation.frameNumbers())
		assertEquals(early.animation, early.animation.getOrCreateKeyFrameElement(legId, 4).animation)
		val withArm = early.animation.getOrCreateKeyFrameElement(armId, 2)

		assertEquals(2, withArm.animation.keyFrameAt(2)?.elements?.size)
		assertNotNull(withArm.animation.keyFrameAt(2)?.keyFrameElementFor(armId))
	}

	/**
	 * Pins a new key frame seeded from the computed frame at the playhead.
	 */
	@Test
	fun getOrCreateLerpedKeyFrameElementSeedsFromThePlayheadFrame() {
		val legId = ElementId("Leg")
		val root = Element(name = legId)
		val animation =
			Animation(
				name = AnimationId("Seed"),
				quantityFrames = 5,
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 0,
							isKeyFrame = true,
							elements =
								listOf(
									AnimFrameElement(
										animatedElementId = legId,
										positionSet = true,
										offsetX = 0.0,
										frameNumber = 0,
										isKeyFrame = true,
									),
								),
						),
						AnimationFrame(
							frameNumber = 4,
							isKeyFrame = true,
							elements =
								listOf(
									AnimFrameElement(
										animatedElementId = legId,
										positionSet = true,
										offsetX = 100.0,
										frameNumber = 4,
										isKeyFrame = true,
									),
								),
						),
					),
			)
		val computed = animation.calculateAllFrames(listOf(root)).allFrames
		assertEquals(50.0, assertNotNull(computed[2].keyFrameElementFor(legId)).offsetX, 1e-9)
		val result = animation.getOrCreateLerpedKeyFrameElement(legId, 2, computed, 2)

		assertEquals(listOf(0, 2, 4), result.animation.frameNumbers())
		assertEquals(50.0, result.element.offsetX, 1e-9)
		assertTrue(result.element.positionSet)
		assertTrue(result.element.isKeyFrame)
		assertNotNull(result.animation.keyFrameAt(2))
	}

	/**
	 * Pins removal of an element to clean key frame entries and drop empty frames.
	 */
	@Test
	fun removingKeyFrameElementsDropsEmptyFrames() {
		val legId = ElementId("Leg")
		val animation =
			Animation(
				name = AnimationId("Clear"),
				quantityFrames = 5,
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 1,
							isKeyFrame = true,
							elements = listOf(AnimFrameElement(animatedElementId = legId, isKeyFrame = true)),
						),
					),
			)
		val updated = animation.removeKeyFrameElements(setOf(legId))

		assertTrue(updated.keyframes.isEmpty())
		assertNull(updated.keyFrameAt(1))
	}

	/**
	 * Pins seeded interpolation against the closed-form linear formula over random key frames.
	 */
	@Test
	fun seededInterpolationMatchesTheLinearFormulaOverRandomKeyFrames() {
		val legId = ElementId("Leg")

		for (seed in 1..6) {
			val random = Random(seed)
			val quantityFrames = random.nextInt(5, 13)
			val secondFrameNumber = random.nextInt(1, quantityFrames)
			val startOffsetX = random.nextDouble(-20.0, 20.0)
			val endOffsetX = random.nextDouble(-20.0, 20.0)
			val startRotationY = random.nextDouble(-180.0, 180.0)
			val endRotationY = random.nextDouble(-180.0, 180.0)
			val startStretchZ = random.nextDouble(0.1, 4.0)
			val endStretchZ = random.nextDouble(0.1, 4.0)
			val animation =
				Animation(
					name = AnimationId("Fuzz"),
					quantityFrames = quantityFrames,
					keyframes =
						listOf(
							AnimationFrame(
								frameNumber = 0,
								isKeyFrame = true,
								elements =
									listOf(
										AnimFrameElement(
											animatedElementId = legId,
											positionSet = true,
											rotationSet = true,
											stretchSet = true,
											offsetX = startOffsetX,
											rotationY = startRotationY,
											stretchZ = startStretchZ,
											frameNumber = 0,
											isKeyFrame = true,
										),
									),
							),
							AnimationFrame(
								frameNumber = secondFrameNumber,
								isKeyFrame = true,
								elements =
									listOf(
										AnimFrameElement(
											animatedElementId = legId,
											positionSet = true,
											rotationSet = true,
											stretchSet = true,
											offsetX = endOffsetX,
											rotationY = endRotationY,
											stretchZ = endStretchZ,
											frameNumber = secondFrameNumber,
											isKeyFrame = true,
										),
									),
							),
						),
				)
			val frames = animation.calculateAllFrames(listOf(Element(name = legId))).allFrames

			for (frameNumber in 0 until quantityFrames) {
				val progress =
					if (frameNumber < secondFrameNumber) {
						frameNumber.toDouble() / secondFrameNumber
					} else {
						(frameNumber - secondFrameNumber).toDouble() / (quantityFrames - secondFrameNumber)
					}
				val expectedOffsetX =
					if (frameNumber < secondFrameNumber) {
						startOffsetX + progress * (endOffsetX - startOffsetX)
					} else {
						endOffsetX + progress * (startOffsetX - endOffsetX)
					}
				val expectedRotationY =
					if (frameNumber < secondFrameNumber) {
						startRotationY + progress * (endRotationY - startRotationY)
					} else {
						endRotationY + progress * (startRotationY - endRotationY)
					}
				val expectedStretchZ =
					if (frameNumber < secondFrameNumber) {
						startStretchZ + progress * (endStretchZ - startStretchZ)
					} else {
						endStretchZ + progress * (startStretchZ - endStretchZ)
					}
				val entry = assertNotNull(frames[frameNumber].keyFrameElementFor(legId))

				assertEquals(expectedOffsetX, entry.offsetX, 1e-9)
				assertEquals(expectedRotationY, entry.rotationY, 1e-9)
				assertEquals(expectedStretchZ, entry.stretchZ, 1e-9)
			}
		}
	}
}