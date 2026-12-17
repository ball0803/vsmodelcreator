package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/**
 * Rounds every transform value in the element tree to one decimal place.
 *
 * @return Element The element with rounded corners, origin, and rotation.
 */
fun Element.reduceDecimals(): Element {
	val roundedFrom =
		Vector3(
			roundToOneDecimal(from.x),
			roundToOneDecimal(from.y),
			roundToOneDecimal(from.z),
		)
	val roundedWidth = roundToOneDecimal(to.x - from.x)
	val roundedHeight = roundToOneDecimal(to.y - from.y)
	val roundedDepth = roundToOneDecimal(to.z - from.z)
	val roundedTo =
		Vector3(
			roundedFrom.x + roundedWidth,
			roundedFrom.y + roundedHeight,
			roundedFrom.z + roundedDepth,
		)

	return copy(
		from = roundedFrom,
		to = roundedTo,
		originX = roundToOneDecimal(originX),
		originY = roundToOneDecimal(originY),
		originZ = roundToOneDecimal(originZ),
		rotationX = roundToOneDecimal(rotationX),
		rotationY = roundToOneDecimal(rotationY),
		rotationZ = roundToOneDecimal(rotationZ),
		children = children.map { child -> child.reduceDecimals() },
	)
}

/**
 * Counts the triangles this element and its descendants contribute, two per enabled face.
 *
 * @return Int The triangle count.
 */
fun Element.countTriangles(): Int {
	var triangles = 0

	for (side in BlockFacing.entries) {
		if (faces.getValue(side).enabled) {
			triangles += 2
		}
	}

	for (child in children) {
		triangles += child.countTriangles()
	}

	return triangles
}

/**
 * Collects every texture code named by this element and its descendants.
 *
 * @return Set<TextureCode> The texture codes in use.
 */
fun Element.collectTextureCodes(): Set<TextureCode> {
	val codes = LinkedHashSet<TextureCode>()

	for (child in children) {
		codes.addAll(child.collectTextureCodes())
	}

	for (side in BlockFacing.entries) {
		codes.add(faces.getValue(side).textureCode)
	}

	return codes
}

/**
 * Assigns a texture code to every face, optionally recursively to children.
 *
 * @param TextureCode textureCode The texture code to assign.
 * @param Boolean recursive Whether children receive the same code.
 * @return Element The updated element.
 */
fun Element.withTextureCode(textureCode: TextureCode, recursive: Boolean = false): Element {
	val updatedFaces =
		faces.entries.associate { entry ->
			entry.key to entry.value.copy(textureCode = textureCode)
		}
	val updatedChildren =
		if (recursive) {
			children.map { child -> child.withTextureCode(textureCode, true) }
		} else {
			children
		}

	return copy(faces = updatedFaces, children = updatedChildren)
}

/**
 * Enables or disables entity-mode automatic unwrapping, turning face auto-UV on when enabled.
 *
 * @param Boolean enabled The new automatic-unwrap flag.
 * @return Element The updated element, or this element when the flag is unchanged.
 */
fun Element.withAutoUnwrap(enabled: Boolean): Element {
	if (autoUnwrap == enabled) {
		return this
	}

	if (!enabled) {
		return copy(autoUnwrap = false)
	}

	val updatedFaces =
		faces.entries.associate { entry ->
			entry.key to entry.value.copy(autoUV = true)
		}

	return copy(autoUnwrap = true, faces = updatedFaces)
}

/**
 * Returns the first enabled face in side order, defaulting to north when none is enabled.
 *
 * @return BlockFacing The face that should be selected when no face is chosen.
 */
fun Element.firstEnabledFace(): BlockFacing {
	for (side in BlockFacing.entries) {
		if (faces.getValue(side).enabled) {
			return side
		}
	}

	return BlockFacing.NORTH
}

/**
 * Assigns a random in-bounds UV origin while preserving the face rectangle size.
 *
 * @param UvContext context The texture and project facts to read.
 * @param Random random The random source.
 * @return Face The randomized face.
 */
fun Face.randomizeTexture(context: UvContext, random: Random): Face {
	var textureWidth = context.textureWidth.toDouble()
	var textureHeight = context.textureHeight.toDouble()
	val scale = voxelToPixelScale(context)
	val entry = context.texturesByCode[textureCode]

	if (entry != null) {
		textureWidth = entry.width / scale.width
		textureHeight = entry.height / scale.height
	}

	val faceWidth = abs(textureUEnd - textureU)
	val faceHeight = abs(textureVEnd - textureV)
	val startU = floor(random.nextFloat() * (textureWidth - faceWidth) * scale.width) / scale.width
	val startV = floor(random.nextFloat() * (textureHeight - faceHeight) * scale.height) / scale.height

	return copy(
		textureU = startU,
		textureV = startV,
		textureUEnd = startU + faceWidth,
		textureVEnd = startV + faceHeight,
	)
}

/**
 * Randomizes the element's texture placement, in entity mode by moving its unwrap origin.
 *
 * @param UvContext context The texture and project facts to read.
 * @param Random random The random source.
 * @param Boolean randomizeChildren Whether children are randomized too.
 * @return Element The randomized element.
 */
fun Element.randomizeTexture(context: UvContext, random: Random, randomizeChildren: Boolean = false): Element {
	val updated =
		if (context.entityTextureMode && autoUnwrap) {
			var minimumU = 9999.0
			var minimumV = 9999.0
			var maximumU = -9999.0
			var maximumV = -9999.0
			var scale: Sized? = null
			var textureWidth = context.textureWidth.toDouble()
			var textureHeight = context.textureHeight.toDouble()

			for (side in BlockFacing.entries) {
				val face = faces.getValue(side)

				if (!face.enabled) {
					continue
				}

				minimumU = minOf(face.textureU, minimumU)
				minimumV = minOf(face.textureV, minimumV)
				maximumU = maxOf(face.textureUEnd, maximumU)
				maximumV = maxOf(face.textureVEnd, maximumV)
				val faceScale = face.voxelToPixelScale(context)
				scale = faceScale
				val entry = context.texturesByCode[face.textureCode]

				if (entry != null) {
					textureWidth = entry.width / faceScale.width
					textureHeight = entry.height / faceScale.height
				}
			}

			if (scale != null) {
				val wiggleRoomU = textureWidth - (maximumU - minimumU)
				val wiggleRoomV = textureHeight - (maximumV - minimumV)
				val startU = floor(random.nextFloat() * wiggleRoomU * scale.width) / scale.width
				val startV = floor(random.nextFloat() * wiggleRoomV * scale.height) / scale.height

				copy(texUStart = startU, texVStart = startV).updateUV(context)
			} else {
				this
			}
		} else {
			val updatedFaces =
				faces.entries.associate { entry ->
					entry.key to entry.value.randomizeTexture(context, random)
				}

			copy(faces = updatedFaces)
		}

	if (randomizeChildren) {
		return updated.copy(children = updated.children.map { child -> child.randomizeTexture(context, random, true) })
	}

	return updated
}

/**
 * Rounds a value to one decimal place using the Java Math.round tie rule.
 *
 * @param Double value The value to round.
 * @return Double The rounded value.
 */
private fun roundToOneDecimal(value: Double): Double = floor(value * 10.0 + 0.5).toInt() / 10.0