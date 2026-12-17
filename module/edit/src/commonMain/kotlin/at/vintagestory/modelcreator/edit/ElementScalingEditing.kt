package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3

/**
 * Scales this element's bounds, origin, and faces by a multiplier.
 *
 * The Java method named its second parameter scaleUV and scaled the face rectangle when it was
 * true, while false only disabled auto-UV.  This Kotlin parameter is named for that second
 * branch instead: skipUv true disables auto-UV without changing the rectangle, and false scales
 * the rectangle by the factor.  ResizeDialog passed the complement of its Scale UV checkbox,
 * which inverted the checkbox's apparent meaning; that inversion is documented on the session
 * method.
 *
 * @param Float factor The size multiplier.
 * @param Boolean skipUv Whether the face rectangles stay unchanged and auto-UV is disabled.
 * @return Element The scaled element.
 */
fun Element.scaleAll(factor: Float, skipUv: Boolean): Element {
	val numericFactor = factor.toDouble()
	val scaledFrom =
		Vector3(
			from.x * numericFactor,
			from.y * numericFactor,
			from.z * numericFactor,
		)
	val scaledTo =
		Vector3(
			scaledFrom.x + width * numericFactor,
			scaledFrom.y + height * numericFactor,
			scaledFrom.z + depth * numericFactor,
		)
	val scaledFaces =
		faces.entries.associate { entry ->
			entry.key to entry.value.scaleAll(factor, skipUv)
		}

	return copy(
		from = scaledFrom,
		to = scaledTo,
		originX = originX * numericFactor,
		originY = originY * numericFactor,
		originZ = originZ * numericFactor,
		faces = scaledFaces,
	)
}

/**
 * Scales this key frame entry's offset, stretch, and origin by a multiplier.
 *
 * The Java implementation also multiplies stretch by the size, which is preserved even though
 * stretch is normally a factor around one.
 *
 * @param Float factor The size multiplier.
 * @return AnimFrameElement The scaled key frame entry.
 */
fun AnimFrameElement.scaleAll(factor: Float): AnimFrameElement {
	val numericFactor = factor.toDouble()

	return copy(
		offsetX = offsetX * numericFactor,
		offsetY = offsetY * numericFactor,
		offsetZ = offsetZ * numericFactor,
		stretchX = stretchX * numericFactor,
		stretchY = stretchY * numericFactor,
		stretchZ = stretchZ * numericFactor,
		originX = originX * numericFactor,
		originY = originY * numericFactor,
		originZ = originZ * numericFactor,
	)
}

/**
 * Scales one face's rectangle or disables auto-UV according to the skip flag.
 *
 * @param Float factor The size multiplier.
 * @param Boolean skipUv Whether the face rectangle stays unchanged and auto-UV is disabled.
 * @return Face The updated face.
 */
private fun Face.scaleAll(factor: Float, skipUv: Boolean): Face {
	if (skipUv) {
		return copy(autoUV = false)
	}

	val numericFactor = factor.toDouble()
	val faceWidth = textureUEnd - textureU
	val faceHeight = textureVEnd - textureV

	return copy(
		textureUEnd = textureU + numericFactor * faceWidth,
		textureVEnd = textureV + numericFactor * faceHeight,
	)
}

/**
 * Scales this element and every child in its subtree.
 *
 * @param Float factor The size multiplier.
 * @param Boolean skipUv Whether face rectangles stay unchanged and auto-UV is disabled.
 * @return Element The scaled element tree.
 */
internal fun Element.scaleTreeAll(factor: Float, skipUv: Boolean): Element {
	val scaled = scaleAll(factor, skipUv)
	val scaledChildren = children.map { child -> child.scaleTreeAll(factor, skipUv) }

	return scaled.copy(children = scaledChildren)
}

/**
 * Scales key frame entries for every element id in the selected subtree.
 *
 * @param Set<ElementId> elementIds The scaled element ids.
 * @param Float factor The size multiplier.
 * @return List<Animation> The animations with matching key frame entries scaled.
 */
internal fun List<Animation>.scaleElementKeyFrames(elementIds: Set<ElementId>, factor: Float): List<Animation> {
	if (elementIds.isEmpty()) {
		return this
	}

	return map { animation ->
		animation.copy(
			keyframes =
				animation.keyframes.map { keyFrame ->
					keyFrame.copy(
						elements =
							keyFrame.elements.map { entry ->
								if (entry.animatedElementId in elementIds) {
									entry.scaleAll(factor)
								} else {
									entry
								}
							},
					)
				},
		)
	}
}