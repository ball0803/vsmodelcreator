package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.geometry.Mat4
import at.vintagestory.modelcreator.geometry.MathUtils
import at.vintagestory.modelcreator.geometry.Vec3
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face

/**
 * Guesses the wind modes and height data of every enabled face in this element tree.
 *
 * Each node's model matrix is the parent matrix with the element's Java ApplyTransform
 * appended, so child vertices are tested in the same space as the Java implementation.
 *
 * @param Int mode The wind mode to assign, including the special negative and named modes.
 * @param Mat4 modelMatrix The model matrix of the parent space.
 * @return Element The element tree with guessed face wind data.
 */
fun Element.autoGuessWindMode(mode: Int, modelMatrix: Mat4 = Mat4.identity()): Element {
	val childModelMatrix = applyModelTransform(this, modelMatrix)
	var facesEnabled = 0

	for (side in BlockFacing.entries) {
		if (faces.getValue(side).enabled) {
			facesEnabled++
		}
	}

	val updatedFaces = LinkedHashMap<BlockFacing, Face>()

	for (side in BlockFacing.entries) {
		val face = faces.getValue(side)
		updatedFaces[side] =
			if (face.enabled) {
				face.autoGuessWindMode(mode, facesEnabled, childModelMatrix, this)
			} else {
				face
			}
	}

	val updatedChildren = children.map { child -> child.autoGuessWindMode(mode, childModelMatrix) }

	return copy(faces = updatedFaces, children = updatedChildren)
}

/**
 * Guesses one face's wind modes and height data from its rotated vertex positions.
 *
 * @param Int mode The wind mode to assign, including the special negative and named modes.
 * @param Int facesEnabled The number of enabled faces on the owning element.
 * @param Mat4 modelMatrix The owning element's model matrix.
 * @param Element element The element whose dimensions and name select the mode.
 * @return Face The face with guessed wind modes and height data.
 */
fun Face.autoGuessWindMode(mode: Int, facesEnabled: Int, modelMatrix: Mat4, element: Element): Face {
	if (mode == 0) {
		return copy(windModes = null)
	}

	val sizeX = element.width.toFloat()
	val sizeY = element.height.toFloat()
	val sizeZ = element.depth.toFloat()
	val centerX = sizeX / 2f
	val centerY = sizeY / 2f
	val centerZ = sizeZ / 2f
	var hereMode = mode

	if (mode == -1) {
		hereMode = if (facesEnabled == 1 || element.name.value.contains("leaves")) 1 else 4
	}

	if (mode == 1 && (element.name.value.contains("trunk") || element.name.value.contains("stem"))) {
		hereMode = 4
	}

	val coordIndex = side.index * 12
	val windModes = IntArray(4)
	val windData = IntArray(4)

	for (vertexIndex in 0 until 4) {
		val cubeVertexIndex = coordIndex + vertexIndex * 3
		val vertexX = centerX + sizeX * Face.cubeVertices[cubeVertexIndex] / 2f
		val vertexY = centerY + sizeY * Face.cubeVertices[cubeVertexIndex + 1] / 2f
		val vertexZ = centerZ + sizeZ * Face.cubeVertices[cubeVertexIndex + 2] / 2f
		val transformed = modelMatrix.multiplyWithVector(floatArrayOf(vertexX, vertexY, vertexZ, 1f))
		val height = transformed[1] / 16f

		windData[vertexIndex] = height.toInt()
		windModes[vertexIndex] = if (transformed[1] > 3f) hereMode else 0
	}

	val finalWindData = if (windData.all { value -> value == 0 }) null else windData.toList()

	return copy(windModes = windModes.toList(), windData = finalWindData)
}

/**
 * Applies the element's Java ApplyTransform to the parent matrix.
 *
 * The float casts and float radian products match the Java matrix code, including the order of
 * the origin translation, the three rotations, the inverse origin translation, and the start
 * translation.
 *
 * @param Element element The element whose transform is applied.
 * @param Mat4 parentMatrix The matrix of the parent space.
 * @return Mat4 The element's model matrix.
 */
private fun applyModelTransform(element: Element, parentMatrix: Mat4): Mat4 {
	val originX = element.originX.toFloat()
	val originY = element.originY.toFloat()
	val originZ = element.originZ.toFloat()
	val negativeOriginX = (-element.originX).toFloat()
	val negativeOriginY = (-element.originY).toFloat()
	val negativeOriginZ = (-element.originZ).toFloat()
	val startX = element.from.x.toFloat()
	val startY = element.from.y.toFloat()
	val startZ = element.from.z.toFloat()
	val rotationX = element.rotationX.toFloat() * MathUtils.DEGREES_TO_RADIANS
	val rotationY = element.rotationY.toFloat() * MathUtils.DEGREES_TO_RADIANS
	val rotationZ = element.rotationZ.toFloat() * MathUtils.DEGREES_TO_RADIANS

	return parentMatrix
		.translate(Vec3(originX, originY, originZ))
		.rotateX(rotationX)
		.rotateY(rotationY)
		.rotateZ(rotationZ)
		.translate(Vec3(negativeOriginX, negativeOriginY, negativeOriginZ))
		.translate(Vec3(startX, startY, startZ))
}