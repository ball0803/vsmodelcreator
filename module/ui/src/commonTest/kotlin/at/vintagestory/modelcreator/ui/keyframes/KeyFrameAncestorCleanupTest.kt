package at.vintagestory.modelcreator.ui.keyframes

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class KeyFrameAncestorCleanupTest {
	/** Removes a useless parent entry after its only authored child loses its last channel. */
	@Test
	fun turningOffTheLastChannelAlsoRemovesAUselessParentEntry() {
		val parentId = ElementId("Parent")
		val childId = ElementId("Child")
		val animation =
			Animation(
				name = AnimationId("Walk"),
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 0,
							elementList(parentId, childId, parentRotationSet = false),
							isKeyFrame = true,
						),
					),
			)
		val updated =
			animation.withChannelEnabled(
				elementId = childId,
				frameNumber = 0,
				channel = KeyFrameChannel.Position,
				enabled = false,
				seed = null,
				ancestorIds = listOf(parentId),
			)

		assertEquals(emptyList(), updated.keyframes)
	}

	/** Keeps a parent entry that still has its own authored channel after the child is removed. */
	@Test
	fun anAncestorWithItsOwnChannelIsKept() {
		val parentId = ElementId("Parent")
		val childId = ElementId("Child")
		val animation =
			Animation(
				name = AnimationId("Walk"),
				keyframes =
					listOf(
						AnimationFrame(
							frameNumber = 0,
							elementList(parentId, childId, parentRotationSet = true),
							isKeyFrame = true,
						),
					),
			)
		val updated =
			animation.withChannelEnabled(
				elementId = childId,
				frameNumber = 0,
				channel = KeyFrameChannel.Position,
				enabled = false,
				seed = null,
				ancestorIds = listOf(parentId),
			)
		val frame = assertNotNull(updated.keyFrameAt(0))
		val parentEntry = frame.keyFrameElementFor(parentId)

		assertNull(frame.keyFrameElementFor(childId))
		assertEquals(true, parentEntry?.rotationSet)
	}

	/**
	 * Builds the two-entry frame used by the cleanup tests.
	 *
	 * @param ElementId parentId The parent element id.
	 * @param ElementId childId The child element id.
	 * @param Boolean parentRotationSet Whether the parent keeps an authored rotation channel.
	 * @return List<AnimFrameElement> The frame entries.
	 */
	private fun elementList(
		parentId: ElementId,
		childId: ElementId,
		parentRotationSet: Boolean,
	): List<AnimFrameElement> =
		listOf(
			AnimFrameElement(
				animatedElementId = parentId,
				rotationSet = parentRotationSet,
				childElementIds = listOf(childId),
			),
			AnimFrameElement(
				animatedElementId = childId,
				positionSet = true,
			),
		)
}