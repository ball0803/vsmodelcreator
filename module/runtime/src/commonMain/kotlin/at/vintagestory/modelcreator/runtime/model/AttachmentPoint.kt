package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * A named pivot on an element that other elements can hang from.
 *
 * The owning element holds the point, so no reverse parent pointer is stored here.
 *
 * @property AttachmentPointId code The attachment point's code.
 * @property List<ElementId> stepChildIds The elements mounted on this point, by element id.
 * @property Double posX The pivot position on the X axis.
 * @property Double posY The pivot position on the Y axis.
 * @property Double posZ The pivot position on the Z axis.
 * @property Double rotationX The pivot rotation around the X axis in degrees.
 * @property Double rotationY The pivot rotation around the Y axis in degrees.
 * @property Double rotationZ The pivot rotation around the Z axis in degrees.
 */
data class AttachmentPoint(
	val code: AttachmentPointId = AttachmentPointId(""),
	val stepChildIds: List<ElementId> = emptyList(),
	val posX: Double = 0.0,
	val posY: Double = 0.0,
	val posZ: Double = 0.0,
	val rotationX: Double = 0.0,
	val rotationY: Double = 0.0,
	val rotationZ: Double = 0.0,
)