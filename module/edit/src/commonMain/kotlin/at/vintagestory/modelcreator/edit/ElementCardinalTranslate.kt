package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3

/**
 * Moves an element by a cardinal-direction translation derived from the camera angle.
 *
 * Both the start and the end corner move by the same offset, and the origin moves with them.
 */
class ElementCardinalTranslate(private val element: Element) {
	/**
	 * Translates the element by the row selected for the camera angle.
	 *
	 * The angle comparison keeps the Java boundary behaviour: the exact diagonal angles fall through
	 * to the East row.
	 *
	 * @param Double alpha The camera angle in degrees.
	 * @param List<List<Double>> cardinals The four translation rows in North, East, South, West order.
	 * @return Element The translated element.
	 */
	fun cardinalTranslate(alpha: Double, cardinals: List<List<Double>>): Element {
		val translation =
			when {
				alpha < 45.0 || alpha > 315.0 -> cardinals[2]
				alpha > 45.0 && alpha < 135.0 -> cardinals[3]
				alpha > 135.0 && alpha < 225.0 -> cardinals[0]
				else -> cardinals[1]
			}
		val offsetX = translation[0]
		val offsetY = translation[1]
		val offsetZ = translation[2]

		return element.copy(
			from =
				Vector3(
					element.from.x + offsetX,
					element.from.y + offsetY,
					element.from.z + offsetZ,
				),
			to =
				Vector3(
					element.to.x + offsetX,
					element.to.y + offsetY,
					element.to.z + offsetZ,
				),
			originX = element.originX + offsetX,
			originY = element.originY + offsetY,
			originZ = element.originZ + offsetZ,
		)
	}
}