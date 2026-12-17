package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The project facts that UV snapping and unwrapping read.
 *
 * @property Int textureWidth The project's default texture width in voxels.
 * @property Int textureHeight The project's default texture height in voxels.
 * @property Map<TextureCode, Sized> textureSizes Per-code texture sizes in voxels.
 * @property Map<TextureCode, TextureEntry> texturesByCode The loaded textures by code.
 * @property Double noTextureScale The scale used when a face names no loaded texture.
 * @property Boolean roundUvMode Whether auto-UV rounds the face extent instead of flooring it.
 * @property Boolean entityTextureMode Whether entity-mode automatic unwrapping is active.
 */
data class UvContext(
	val textureWidth: Int = 16,
	val textureHeight: Int = 16,
	val textureSizes: Map<TextureCode, Sized> = emptyMap(),
	val texturesByCode: Map<TextureCode, TextureEntry> = emptyMap(),
	val noTextureScale: Double = 2.0,
	val roundUvMode: Boolean = true,
	val entityTextureMode: Boolean = false,
)

/**
 * The two entity-unwrap position tables from the Java implementation.
 */
object ElementUvTables {
	/** The normal unwrap layout, indexed by the unwrap mode minus one. */
	val allUvPositions: List<List<Int>> =
		listOf(
			listOf(0, 1, 3, 4, 5, 2),
			listOf(1, 2, 0, 4, 5, 3),
			listOf(2, 3, 1, 4, 5, 0),
			listOf(3, 0, 2, 4, 5, 1),
			listOf(4, 3, 1, 0, 2, 5),
			listOf(5, 1, 3, 0, 2, 4),
			listOf(4, 2, 0, 3, 1, 5),
		)

	/** The alternate unwrap layout selected when the unwrap rotation is one. */
	val allUvPositionsAlternate: List<List<Int>> =
		listOf(
			listOf(0, 4, 5, 3, 1, 2),
			listOf(1, 4, 5, 0, 2, 3),
			listOf(2, 4, 5, 1, 3, 0),
			listOf(3, 4, 5, 2, 0, 1),
			listOf(4, 0, 2, 1, 3, 5),
			listOf(5, 0, 2, 3, 1, 4),
			listOf(4, 2, 0, 3, 1, 5),
		)
}

/**
 * Converts this face's texture size into pixels per model voxel.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Sized The pixel scale on both axes.
 */
fun Face.voxelToPixelScale(context: UvContext): Sized {
	val entry = context.texturesByCode[textureCode]

	if (entry != null) {
		val textureSize = context.textureSizes[textureCode]
		val textureVoxelWidth = textureSize?.width ?: context.textureWidth.toDouble()
		val textureVoxelHeight = textureSize?.height ?: context.textureHeight.toDouble()

		return Sized(
			width = entry.width / textureVoxelWidth,
			height = entry.height / textureVoxelHeight,
		)
	}

	return Sized(context.noTextureScale, context.noTextureScale)
}

/**
 * Computes the face's UV rectangle width in texture units.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Double The UV width.
 */
fun Face.uvWidth(context: UvContext): Double {
	if (!snapUV) {
		return abs(textureUEnd - textureU)
	}

	val scale = voxelToPixelScale(context)

	return floor(abs(textureUEnd - textureU) * scale.width) / scale.width
}

/**
 * Computes the face's UV rectangle height in texture units.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Double The UV height.
 */
fun Face.uvHeight(context: UvContext): Double {
	if (!snapUV) {
		return abs(textureVEnd - textureV)
	}

	val scale = voxelToPixelScale(context)

	return floor(abs(textureVEnd - textureV) * scale.height) / scale.height
}

/**
 * Snaps this face's UV rectangle to the element and texture grid.
 *
 * @param Element element The element the face belongs to.
 * @param UvContext context The texture and project facts to read.
 * @return Face The updated face, or this face when automatic UV is off.
 */
fun Face.updateUV(element: Element, context: UvContext): Face {
	if (!autoUV) {
		return this
	}

	val dimension = element.faceDimension(side)

	if (snapUV) {
		val scale = voxelToPixelScale(context)
		val snappedU = roundHalfUp(textureU * scale.width) / scale.width
		val snappedV = roundHalfUp(textureV * scale.height) / scale.height
		val rw: Double
		val rh: Double

		if (context.roundUvMode) {
			rw = roundHalfUp(dimension.width * scale.width + 0.000001)
			rh = roundHalfUp(dimension.height * scale.height + 0.000001)
		} else {
			rw = floor(dimension.width * scale.width + 0.000001)
			rh = floor(dimension.height * scale.height + 0.000001)
		}

		val endU: Double
		val endV: Double

		if (rotation == 0 || rotation == 2) {
			endU = snappedU + maxOf(1.0 / scale.width, rw / scale.width)
			endV = snappedV + maxOf(1.0 / scale.height, rh / scale.height)
		} else {
			endU = snappedU + maxOf(1.0 / scale.height, rh / scale.height)
			endV = snappedV + maxOf(1.0 / scale.width, rw / scale.width)
		}

		return copy(
			textureU = snappedU,
			textureV = snappedV,
			textureUEnd = endU,
			textureVEnd = endV,
		)
	}

	val endU: Double
	val endV: Double

	if (rotation == 0 || rotation == 2) {
		endU = textureU + dimension.width
		endV = textureV + dimension.height
	} else {
		endU = textureU + dimension.height
		endV = textureV + dimension.width
	}

	return copy(textureUEnd = endU, textureVEnd = endV)
}

/**
 * Changes the face rotation and snaps the face's UV rectangle again.
 *
 * @param Int rotation The new quarter-turn rotation index.
 * @param Element element The element the face belongs to.
 * @param UvContext context The texture and project facts to read.
 * @return Face The updated face.
 */
fun Face.withRotation(rotation: Int, element: Element, context: UvContext): Face {
	if (this.rotation == rotation) {
		return this
	}

	return copy(rotation = rotation).updateUV(element, context)
}

/**
 * Updates every face's UV rectangle, or unwraps the cube in entity texture mode.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Element The updated element.
 */
fun Element.updateUV(context: UvContext): Element {
	if (context.entityTextureMode && autoUnwrap) {
		return setUnwrappedCubeUV(context)
	}

	val updatedFaces =
		faces.entries.associate { entry ->
			entry.key to entry.value.updateUV(this, context)
		}

	return copy(faces = updatedFaces)
}

/**
 * Derives the element's own UV start from the minimum enabled face UV origin.
 *
 * @return Element The updated element.
 */
fun Element.setTexFromFace(): Element {
	var minimumU = 999.0
	var minimumV = 999.0

	for (side in BlockFacing.entries) {
		val face = faces.getValue(side)

		if (!face.enabled) {
			continue
		}

		minimumU = minOf(minimumU, face.textureU)
		minimumV = minOf(minimumV, face.textureV)
	}

	return copy(texUStart = minimumU, texVStart = minimumV)
}

/**
 * Shifts the UV rectangle of every enabled face by the supplied deltas.
 *
 * @param Double deltaU The horizontal offset to add.
 * @param Double deltaV The vertical offset to add.
 * @return Element The updated element.
 */
fun Element.moveTexUV(deltaU: Double, deltaV: Double): Element {
	val updatedFaces =
		faces.entries.associate { entry ->
			val face = entry.value

			if (!face.enabled) {
				entry.key to face
			} else {
				entry.key to
					face.copy(
						textureU = face.textureU + deltaU,
						textureV = face.textureV + deltaV,
						textureUEnd = face.textureUEnd + deltaU,
						textureVEnd = face.textureVEnd + deltaV,
					)
			}
		}

	return copy(faces = updatedFaces)
}

/**
 * Moves the element's own UV start and refreshes the resulting UV layout.
 *
 * @param Double texUStart The new UV start on the U axis.
 * @param Double texVStart The new UV start on the V axis.
 * @param UvContext context The texture and project facts to read.
 * @return Element The updated element.
 */
fun Element.withTexUVStart(texUStart: Double, texVStart: Double, context: UvContext): Element =
	copy(texUStart = texUStart, texVStart = texVStart).updateUV(context)

/**
 * Lays the six faces out as an entity-unwrap cross, choosing the configured mode.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Element The updated element.
 */
fun Element.setUnwrappedCubeUV(context: UvContext): Element {
	if (unwrapMode <= 0) {
		return performDefaultUVUnwrapping(context)
	}

	val workingFaces = faces.toMutableMap()

	for (side in BlockFacing.entries) {
		workingFaces[side] = workingFaces.getValue(side).copy(rotation = unwrapRotation)
	}

	val modeIndex = unwrapMode - 1

	when (modeIndex) {
		0 -> {
			workingFaces[BlockFacing.UP] =
				workingFaces.getValue(BlockFacing.UP).copy(rotation = (unwrapRotation + 2) % 4)

			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.SOUTH] =
					workingFaces.getValue(BlockFacing.SOUTH).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		1 -> {
			workingFaces[BlockFacing.UP] =
				workingFaces.getValue(BlockFacing.UP).copy(rotation = (unwrapRotation + 3) % 4)
			workingFaces[BlockFacing.DOWN] =
				workingFaces.getValue(BlockFacing.DOWN).copy(rotation = (unwrapRotation + 3) % 4)

			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.WEST] =
					workingFaces.getValue(BlockFacing.WEST).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		2 -> {
			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.NORTH] =
					workingFaces.getValue(BlockFacing.NORTH).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		3 -> {
			workingFaces[BlockFacing.UP] =
				workingFaces.getValue(BlockFacing.UP).copy(rotation = (unwrapRotation + 1) % 4)
			workingFaces[BlockFacing.DOWN] =
				workingFaces.getValue(BlockFacing.DOWN).copy(rotation = (unwrapRotation + 1) % 4)

			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.EAST] =
					workingFaces.getValue(BlockFacing.EAST).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		4 -> {
			workingFaces[BlockFacing.NORTH] =
				workingFaces.getValue(BlockFacing.NORTH).copy(rotation = (unwrapRotation + 2) % 4)
			workingFaces[BlockFacing.EAST] =
				workingFaces.getValue(BlockFacing.EAST).copy(rotation = (unwrapRotation + 1) % 4)
			workingFaces[BlockFacing.WEST] =
				workingFaces.getValue(BlockFacing.WEST).copy(rotation = (unwrapRotation + 3) % 4)

			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.DOWN] =
					workingFaces.getValue(BlockFacing.DOWN).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		5 -> {
			workingFaces[BlockFacing.SOUTH] =
				workingFaces.getValue(BlockFacing.SOUTH).copy(rotation = (unwrapRotation + 2) % 4)
			workingFaces[BlockFacing.EAST] =
				workingFaces.getValue(BlockFacing.EAST).copy(rotation = (unwrapRotation + 1) % 4)
			workingFaces[BlockFacing.WEST] =
				workingFaces.getValue(BlockFacing.WEST).copy(rotation = (unwrapRotation + 3) % 4)

			if (unwrapRotation == 1) {
				workingFaces[BlockFacing.UP] =
					workingFaces.getValue(BlockFacing.UP).copy(rotation = (unwrapRotation + 2) % 4)
			}
		}

		6 -> {
			workingFaces[BlockFacing.NORTH] =
				workingFaces.getValue(BlockFacing.NORTH).copy(rotation = unwrapRotation % 4)
			workingFaces[BlockFacing.EAST] =
				workingFaces.getValue(BlockFacing.EAST).copy(rotation = (unwrapRotation + 3) % 4)
			workingFaces[BlockFacing.SOUTH] =
				workingFaces.getValue(BlockFacing.SOUTH).copy(rotation = (unwrapRotation + 2) % 4)
			workingFaces[BlockFacing.WEST] =
				workingFaces.getValue(BlockFacing.WEST).copy(rotation = (unwrapRotation + 1) % 4)
			workingFaces[BlockFacing.UP] =
				workingFaces.getValue(BlockFacing.UP).copy(rotation = (unwrapRotation + 2) % 4)
			workingFaces[BlockFacing.DOWN] =
				workingFaces.getValue(BlockFacing.DOWN).copy(rotation = unwrapRotation % 4)
		}

		else -> {}
	}

	val uvPositions =
		if (unwrapRotation == 1) {
			ElementUvTables.allUvPositionsAlternate[modeIndex]
		} else {
			ElementUvTables.allUvPositions[modeIndex]
		}
	val scale = workingFaces.getValue(BlockFacing.NORTH).voxelToPixelScale(context)
	val aboveSide = BlockFacing.entries[uvPositions[3]]
	val veryRightSide = BlockFacing.entries[uvPositions[5]]
	val leftSide = BlockFacing.entries[uvPositions[1]]
	val centerSide = BlockFacing.entries[uvPositions[0]]
	val rightSide = BlockFacing.entries[uvPositions[2]]
	val belowSide = BlockFacing.entries[uvPositions[4]]
	var x = texUStart
	var y = texVStart

	if (workingFaces.getValue(leftSide).enabled) {
		x += workingFaces.getValue(leftSide).uvWidth(context)
		x = roundHalfUp(x * 1000.0) / 1000.0
		x = ceil(x * scale.width) / scale.width
	}

	workingFaces[aboveSide] =
		workingFaces.getValue(aboveSide).copy(textureU = x, textureV = y).updateUV(this, context)

	if (workingFaces.getValue(aboveSide).enabled) {
		y += workingFaces.getValue(aboveSide).uvHeight(context)
	}

	y = roundHalfUp(y * 1000.0) / 1000.0
	y = ceil(y * scale.height) / scale.height
	x = texUStart
	workingFaces[leftSide] =
		workingFaces.getValue(leftSide).copy(textureU = x, textureV = y).updateUV(this, context)

	if (workingFaces.getValue(leftSide).enabled) {
		x += workingFaces.getValue(leftSide).uvWidth(context)
		x = roundHalfUp(x * 1000.0) / 1000.0
		x = ceil(x * scale.width) / scale.width
	}

	workingFaces[centerSide] =
		workingFaces.getValue(centerSide).copy(textureU = x, textureV = y).updateUV(this, context)

	if (workingFaces.getValue(centerSide).enabled) {
		x += workingFaces.getValue(centerSide).uvWidth(context)
		x = roundHalfUp(x * 1000.0) / 1000.0
		x = ceil(x * scale.width) / scale.width
	}

	workingFaces[rightSide] =
		workingFaces.getValue(rightSide).copy(textureU = x, textureV = y).updateUV(this, context)

	if (workingFaces.getValue(rightSide).enabled) {
		x += workingFaces.getValue(rightSide).uvWidth(context)
		x = roundHalfUp(x * 1000.0) / 1000.0
		x = ceil(x * scale.width) / scale.width
	}

	workingFaces[veryRightSide] =
		workingFaces.getValue(veryRightSide).copy(textureU = x, textureV = y).updateUV(this, context)
	x = texUStart

	if (workingFaces.getValue(leftSide).enabled) {
		x += workingFaces.getValue(leftSide).uvWidth(context)
		x = roundHalfUp(x * 1000.0) / 1000.0
		x = ceil(x * scale.width) / scale.width
	}

	y +=
		maxOf(
			workingFaces.getValue(leftSide).uvHeight(context),
			workingFaces.getValue(centerSide).uvHeight(context),
			workingFaces.getValue(rightSide).uvHeight(context),
			workingFaces.getValue(veryRightSide).uvHeight(context),
		)
	y = roundHalfUp(y * 1000.0) / 1000.0
	y = ceil(y * scale.height) / scale.height
	workingFaces[belowSide] =
		workingFaces.getValue(belowSide).copy(textureU = x, textureV = y).updateUV(this, context)

	return copy(faces = workingFaces.toMap())
}

/**
 * Lays out entity-mode faces in the default cross: top and bottom above the four sides.
 *
 * @param UvContext context The texture and project facts to read.
 * @return Element The updated element.
 */
fun Element.performDefaultUVUnwrapping(context: UvContext): Element {
	val workingFaces = faces.toMutableMap()
	val scale = workingFaces.getValue(BlockFacing.NORTH).voxelToPixelScale(context)
	var x = texUStart
	var y = texVStart
	var maxTexHeight = 0.0
	val upFace = workingFaces.getValue(BlockFacing.UP)

	if (upFace.enabled && upFace.autoUV) {
		workingFaces[BlockFacing.UP] = upFace.copy(textureU = x, textureV = y).updateUV(this, context)
		val updatedUp = workingFaces.getValue(BlockFacing.UP)
		maxTexHeight = updatedUp.uvHeight(context)
		x += updatedUp.uvWidth(context)
	}

	x = ceil(x * scale.width) / scale.width
	val downFace = workingFaces.getValue(BlockFacing.DOWN)

	if (downFace.enabled && downFace.autoUV) {
		workingFaces[BlockFacing.DOWN] = downFace.copy(textureU = x, textureV = y).updateUV(this, context)
		maxTexHeight = maxOf(maxTexHeight, workingFaces.getValue(BlockFacing.DOWN).uvHeight(context))
	}

	x = texUStart
	y += maxTexHeight
	y = ceil(y * scale.height) / scale.height

	for (side in BlockFacing.horizontals) {
		val face = workingFaces.getValue(side)

		if (!face.enabled || !face.autoUV) {
			continue
		}

		workingFaces[side] = face.copy(textureU = x, textureV = y).updateUV(this, context)
		x += workingFaces.getValue(side).uvWidth(context)
		x = ceil(x * scale.width) / scale.width
	}

	return copy(faces = workingFaces.toMap())
}

/**
 * Rounds a value to the nearest integer using the Java Math.round tie rule.
 *
 * @param Double value The value to round.
 * @return Double The rounded value as a double.
 */
private fun roundHalfUp(value: Double): Double = floor(value + 0.5)