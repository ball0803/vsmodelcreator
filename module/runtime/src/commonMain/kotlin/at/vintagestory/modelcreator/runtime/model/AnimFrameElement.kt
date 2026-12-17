package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * One element's motion in one animation frame.
 *
 * The Java type referenced the animated element directly and stored child frame elements as
 * list entries typed as drawables.  The immutable model references model elements by typed id
 * instead, which also resolves the attachment point type wart.
 *
 * @property ElementId animatedElementId The animated element, by element id.
 * @property Boolean positionSet Whether the position channel is authored.
 * @property Boolean rotationSet Whether the rotation channel is authored.
 * @property Boolean stretchSet Whether the stretch channel is authored.
 * @property Boolean rotShortestDistanceX Whether X rotation takes the shortest way round.
 * @property Boolean rotShortestDistanceY Whether Y rotation takes the shortest way round.
 * @property Boolean rotShortestDistanceZ Whether Z rotation takes the shortest way round.
 * @property Double offsetX The X position delta.
 * @property Double offsetY The Y position delta.
 * @property Double offsetZ The Z position delta.
 * @property Double stretchX The X stretch factor.
 * @property Double stretchY The Y stretch factor.
 * @property Double stretchZ The Z stretch factor.
 * @property Double rotationX The X rotation delta in degrees.
 * @property Double rotationY The Y rotation delta in degrees.
 * @property Double rotationZ The Z rotation delta in degrees.
 * @property Double originX The rotation origin X coordinate.
 * @property Double originY The rotation origin Y coordinate.
 * @property Double originZ The rotation origin Z coordinate.
 * @property List<ElementId> childElementIds The child frame elements, by element id.
 * @property List<ElementId> stepChildElementIds The step-child frame elements, by element id.
 * @property List<AttachmentPointId> attachmentPointIds The attachment point frame entries.
 * @property Int frameNumber The frame this entry belongs to.
 * @property Boolean isKeyFrame Whether this entry belongs to an authored key frame.
 */
data class AnimFrameElement(
	val animatedElementId: ElementId = ElementId(""),
	val positionSet: Boolean = false,
	val rotationSet: Boolean = false,
	val stretchSet: Boolean = false,
	val rotShortestDistanceX: Boolean = false,
	val rotShortestDistanceY: Boolean = false,
	val rotShortestDistanceZ: Boolean = false,
	val offsetX: Double = 0.0,
	val offsetY: Double = 0.0,
	val offsetZ: Double = 0.0,
	val stretchX: Double = 1.0,
	val stretchY: Double = 1.0,
	val stretchZ: Double = 1.0,
	val rotationX: Double = 0.0,
	val rotationY: Double = 0.0,
	val rotationZ: Double = 0.0,
	val originX: Double = 0.0,
	val originY: Double = 0.0,
	val originZ: Double = 0.0,
	val childElementIds: List<ElementId> = emptyList(),
	val stepChildElementIds: List<ElementId> = emptyList(),
	val attachmentPointIds: List<AttachmentPointId> = emptyList(),
	val frameNumber: Int = 0,
	val isKeyFrame: Boolean = false,
)