package at.vintagestory.modelcreator.interop.mesh

import at.vintagestory.modelcreator.geometry.Mat4
import at.vintagestory.modelcreator.geometry.Vec3
import at.vintagestory.modelcreator.interop.RuntimeModel
import at.vintagestory.modelcreator.interop.StepParentRelationships
import at.vintagestory.modelcreator.interop.StepParentResolver
import at.vintagestory.modelcreator.interop.TextureSize
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Options for building neutral mesh data from a runtime element tree.
 *
 * @property Int textureWidth The default texture width in model units.
 * @property Int textureHeight The default texture height in model units.
 * @property Map<TextureCode, TextureSize> textureSizes The per-code model-unit texture sizes.
 * @property Boolean shade Whether per-face brightness shading is applied to the vertex color.
 */
data class MeshBuildOptions(
	val textureWidth: Int = 16,
	val textureHeight: Int = 16,
	val textureSizes: Map<TextureCode, TextureSize> = emptyMap(),
	val shade: Boolean = true,
)

/**
 * One neutral vertex with position, normal, UV, color, and the source element and face.
 *
 * @property Vec3 position The model-space vertex position.
 * @property Vec3 normal The model-space face normal.
 * @property Float u The normalized horizontal texture coordinate.
 * @property Float v The normalized vertical texture coordinate.
 * @property Float colorR The red color channel from zero to one.
 * @property Float colorG The green color channel from zero to one.
 * @property Float colorB The blue color channel from zero to one.
 * @property Float colorA The alpha channel from zero to one.
 * @property ElementId elementId The source element id.
 * @property BlockFacing side The source face side.
 */
data class MeshVertex(
	val position: Vec3,
	val normal: Vec3,
	val u: Float,
	val v: Float,
	val colorR: Float,
	val colorG: Float,
	val colorB: Float,
	val colorA: Float = 1f,
	val elementId: ElementId,
	val side: BlockFacing,
)

/**
 * Maps one emitted face's index range and vertex range back to its element and side.
 *
 * @property ElementId elementId The source element id.
 * @property BlockFacing side The source face side.
 * @property Int vertexStart The first vertex index of the face.
 * @property Int startIndex The first index-buffer entry of the face.
 * @property Int indexCount The number of index entries for the face, always six.
 */
data class MeshFaceReference(
	val elementId: ElementId,
	val side: BlockFacing,
	val vertexStart: Int,
	val startIndex: Int,
	val indexCount: Int,
)

/**
 * Neutral indexed mesh data suitable for a renderer or a picking mapper.
 *
 * @property List<MeshVertex> vertices The emitted vertices in traversal order.
 * @property List<Int> indices The triangle index buffer.
 * @property List<MeshFaceReference> faces The map from index ranges back to elements and sides.
 */
data class MeshData(
	val vertices: List<MeshVertex>,
	val indices: List<Int>,
	val faces: List<MeshFaceReference>,
)

/**
 * Builds neutral vertex and index buffers from a runtime element tree.
 *
 * The traversal follows the Java Element.draw rules: editor-hidden elements are skipped, an element
 * with a resolved step parent is not drawn from its own parent, child elements draw before step
 * children, and an attachment point rotates then translates by posX minus eight, posY, and posZ
 * minus eight before drawing its step children.
 *
 * This is the platform-free mesh walk used by the CLI and document tooling.  The viewport has its
 * own renderer-side builder in `:render`'s `ModelMeshBuilder` because the module graph keeps
 * `:render` and `:interop` apart; the two share the vertex order, corner tables, transforms, and
 * traversal order, and the cross-module parity test pins their output on the same sample element.
 */
object MeshBuilder {
	/**
	 * Builds mesh data for a runtime model using its document-level texture defaults.
	 *
	 * @param RuntimeModel model The model to mesh.
	 * @param MeshBuildOptions options The mesh build options.
	 * @return MeshData The neutral mesh data.
	 */
	fun build(
		model: RuntimeModel,
		options: MeshBuildOptions =
			MeshBuildOptions(
				textureWidth = model.textureWidth,
				textureHeight = model.textureHeight,
				textureSizes = model.textureSizes,
			),
	): MeshData {
		val relationships = StepParentResolver.resolve(model.elements)
		val accumulator =
			MeshAccumulator(
				options = options,
				relationships = relationships,
				index = StepParentResolver.indexElements(model.elements),
			)

		return accumulator.build(model.elements)
	}

	/**
	 * Builds mesh data for a list of root elements.
	 *
	 * @param List<Element> roots The root elements.
	 * @param MeshBuildOptions options The mesh build options.
	 * @param StepParentRelationships relationships The resolved step-parent graph.
	 * @return MeshData The neutral mesh data.
	 */
	fun build(
		roots: List<Element>,
		options: MeshBuildOptions = MeshBuildOptions(),
		relationships: StepParentRelationships = StepParentResolver.resolve(roots),
	): MeshData {
		val accumulator =
			MeshAccumulator(
				options = options,
				relationships = relationships,
				index = StepParentResolver.indexElements(roots),
			)

		return accumulator.build(roots)
	}
}

/**
 * Collects vertices, indices, and face references while walking the element tree.
 *
 * @property MeshBuildOptions options The mesh build options.
 * @property StepParentRelationships relationships The resolved step-parent graph.
 * @property Map<ElementId, Element> index The element lookup by id.
 */
private class MeshAccumulator(
	private val options: MeshBuildOptions,
	private val relationships: StepParentRelationships,
	private val index: Map<ElementId, Element>,
) {
	/** The emitted vertices. */
	private val vertices = ArrayList<MeshVertex>()

	/** The emitted indices. */
	private val indices = ArrayList<Int>()

	/** The emitted face references. */
	private val faces = ArrayList<MeshFaceReference>()

	/** Elements already emitted, preventing duplicate traversal. */
	private val visited = LinkedHashSet<ElementId>()

	/**
	 * Walks the roots and returns the accumulated mesh data.
	 *
	 * @param List<Element> roots The root elements.
	 * @return MeshData The accumulated mesh data.
	 */
	fun build(roots: List<Element>): MeshData {
		val mountedChildren = LinkedHashSet<ElementId>()

		for (element in index.values) {
			for (point in element.attachmentPoints) {
				mountedChildren.addAll(point.stepChildIds)
			}
		}

		for (root in roots) {
			if (root.name !in mountedChildren) {
				drawElement(root, Mat4.identity(), Mat4.identity(), false)
			}
		}

		return MeshData(vertices = vertices, indices = indices, faces = faces)
	}

	/**
	 * Draws one element and its children, step children, and attachment-point step children.
	 *
	 * @param Element element The element to emit.
	 * @param Mat4 parentMatrix The cumulative parent geometry transform.
	 * @param Mat4 lightingMatrix The parent lighting transform, which omits attachment point rotations.
	 * @param Boolean fromStepParent Whether this call came from a step-parent or attachment-point path.
	 */
	private fun drawElement(element: Element, parentMatrix: Mat4, lightingMatrix: Mat4, fromStepParent: Boolean) {
		val resolvedParentId = relationships.parentByChild[element.name]

		if (!element.renderInEditor || (resolvedParentId != null && !fromStepParent)) {
			return
		}

		if (!visited.add(element.name)) {
			return
		}

		val localMatrix = elementMatrix(element, parentMatrix)
		val localLighting = elementMatrix(element, lightingMatrix)

		emitFaces(element, localMatrix, localLighting)

		for (child in element.children) {
			drawElement(child, localMatrix, localLighting, false)
		}

		val stepChildIds = relationships.stepChildrenByParent[element.name].orEmpty()

		for (stepChildId in stepChildIds) {
			val stepChild = index[stepChildId] ?: continue

			drawElement(stepChild, localMatrix, localLighting, true)
		}

		for (point in element.attachmentPoints) {
			val pointMatrix =
				localMatrix
					.rotateX(degreesToRadians(point.rotationX))
					.rotateY(degreesToRadians(point.rotationY))
					.rotateZ(degreesToRadians(point.rotationZ))
					.translate(
						Vec3(
							(point.posX - 8.0).toFloat(),
							point.posY.toFloat(),
							(point.posZ - 8.0).toFloat(),
						),
					)

			for (stepChildId in point.stepChildIds) {
				val stepChild = index[stepChildId] ?: continue

				drawElement(stepChild, pointMatrix, localLighting, true)
			}
		}
	}

	/**
	 * Computes the local transform for one element, matching Java ApplyTransform and draw order.
	 *
	 * @param Element element The element whose transform is computed.
	 * @param Mat4 parentMatrix The cumulative parent transform.
	 * @return Mat4 The cumulative transform including this element.
	 */
	private fun elementMatrix(element: Element, parentMatrix: Mat4): Mat4 {
		val originX = element.originX.toFloat()
		val originY = element.originY.toFloat()
		val originZ = element.originZ.toFloat()

		return parentMatrix
			.translate(Vec3(originX, originY, originZ))
			.rotateX(degreesToRadians(element.rotationX))
			.rotateY(degreesToRadians(element.rotationY))
			.rotateZ(degreesToRadians(element.rotationZ))
			.translate(Vec3(-originX, -originY, -originZ))
			.translate(Vec3(element.from.x.toFloat(), element.from.y.toFloat(), element.from.z.toFloat()))
	}

	/**
	 * Emits every enabled face of one element.
	 *
	 * @param Element element The element whose faces are emitted.
	 * @param Mat4 localMatrix The element's cumulative geometry transform.
	 * @param Mat4 lightingMatrix The element's cumulative lighting transform.
	 */
	private fun emitFaces(element: Element, localMatrix: Mat4, lightingMatrix: Mat4) {
		for (facing in BlockFacing.entries) {
			val face = element.faces[facing] ?: continue

			if (!face.enabled) {
				continue
			}

			emitFace(element, face, facing, localMatrix, lightingMatrix)
		}
	}

	/**
	 * Emits one face as four vertices and two triangles.
	 *
	 * @param Element element The owning element.
	 * @param Face face The face to emit.
	 * @param BlockFacing facing The face side.
	 * @param Mat4 localMatrix The cumulative geometry transform.
	 * @param Mat4 lightingMatrix The cumulative lighting transform.
	 */
	private fun emitFace(element: Element, face: Face, facing: BlockFacing, localMatrix: Mat4, lightingMatrix: Mat4) {
		val coordIndex = facing.index * 12
		val uvPos = facing.index * 8
		val rotationIndex = ((face.rotation % 4) + 4) % 4
		val uvRotation = Face.uvRotations[rotationIndex]
		val sizeX = element.width.toFloat()
		val sizeY = element.height.toFloat()
		val sizeZ = element.depth.toFloat()
		val centerX = sizeX / 2f
		val centerY = sizeY / 2f
		val centerZ = sizeZ / 2f
		val brightness = if (options.shade && element.shade) faceBrightness(lightingMatrix, facing) else 1f
		val faceColor = faceColor(facing)
		val textureSize = textureSizeFor(face.textureCode)
		val voxelWidth = (textureSize?.width ?: options.textureWidth).coerceAtLeast(1)
		val voxelHeight = (textureSize?.height ?: options.textureHeight).coerceAtLeast(1)
		val vertexStart = vertices.size
		val startIndex = indices.size
		val normal = transformedNormal(localMatrix, facing)

		for (vertexOffset in 0 until 4) {
			val vertexX = Face.cubeVertices[coordIndex + vertexOffset * 3]
			val vertexY = Face.cubeVertices[coordIndex + vertexOffset * 3 + 1]
			val vertexZ = Face.cubeVertices[coordIndex + vertexOffset * 3 + 2]
			val localX = centerX + sizeX * vertexX / 2f
			val localY = centerY + sizeY * vertexY / 2f
			val localZ = centerZ + sizeZ * vertexZ / 2f
			val transformed = localMatrix.multiplyWithVector(floatArrayOf(localX, localY, localZ, 1f))
			val rotatedCorner = uvRotation[vertexOffset]
			val uvIndex = uvPos + 2 * rotatedCorner
			val scaleU = Face.cubeUVCoords[uvIndex]
			val scaleV = Face.cubeUVCoords[uvIndex + 1]
			val voxelU = face.textureU + (face.textureUEnd - face.textureU) * scaleU
			val voxelV = face.textureV + (face.textureVEnd - face.textureV) * scaleV

			vertices +=
				MeshVertex(
					position = Vec3(transformed[0], transformed[1], transformed[2]),
					normal = normal,
					u = (voxelU / voxelWidth).toFloat(),
					v = (voxelV / voxelHeight).toFloat(),
					colorR = faceColor[0] * brightness,
					colorG = faceColor[1] * brightness,
					colorB = faceColor[2] * brightness,
					colorA = 1f,
					elementId = element.name,
					side = facing,
				)
		}

		indices += vertexStart
		indices += vertexStart + 1
		indices += vertexStart + 2
		indices += vertexStart
		indices += vertexStart + 2
		indices += vertexStart + 3

		faces +=
			MeshFaceReference(
				elementId = element.name,
				side = facing,
				vertexStart = vertexStart,
				startIndex = startIndex,
				indexCount = 6,
			)
	}

	/**
	 * Computes the Java per-face brightness from the cumulative matrix.
	 *
	 * @param Mat4 matrix The cumulative transform.
	 * @param BlockFacing facing The face side.
	 * @return Float The clamped brightness factor.
	 */
	private fun faceBrightness(matrix: Mat4, facing: BlockFacing): Float {
		val facingVector = facing.facingVector
		val transformed =
			matrix.multiplyWithVector(
				floatArrayOf(
					facingVector.x.toFloat(),
					facingVector.y.toFloat(),
					facingVector.z.toFloat(),
					0f,
				),
			)
		val dot = transformed[0] + transformed[1] + transformed[2]
		val brightness = max(0.55f, 0.5f + 0.5f * dot)

		return min(1f, brightness)
	}

	/**
	 * Computes the rotated face normal in model space.
	 *
	 * @param Mat4 matrix The cumulative transform.
	 * @param BlockFacing facing The face side.
	 * @return Vec3 The normalized model-space normal.
	 */
	private fun transformedNormal(matrix: Mat4, facing: BlockFacing): Vec3 {
		val facingVector = facing.facingVector
		val transformed =
			matrix.multiplyWithVector(
				floatArrayOf(
					facingVector.x.toFloat(),
					facingVector.y.toFloat(),
					facingVector.z.toFloat(),
					0f,
				),
			)
		val length = sqrt(transformed[0] * transformed[0] + transformed[1] * transformed[1] + transformed[2] * transformed[2])

		if (length == 0f) {
			return Vec3(facingVector.x.toFloat(), facingVector.y.toFloat(), facingVector.z.toFloat())
		}

		return Vec3(transformed[0] / length, transformed[1] / length, transformed[2] / length)
	}

	/**
	 * Returns the per-face editor color from the Java Face.ColorsByFace palette, normalized to one.
	 *
	 * @param BlockFacing facing The face side.
	 * @return FloatArray The red, green, and blue channels from zero to one.
	 */
	private fun faceColor(facing: BlockFacing): FloatArray =
		when (facing) {
			BlockFacing.NORTH, BlockFacing.SOUTH -> floatArrayOf(179f / 255f, 193f / 255f, 255f / 255f)
			BlockFacing.EAST, BlockFacing.WEST -> floatArrayOf(255f / 255f, 179f / 255f, 179f / 255f)
			BlockFacing.UP, BlockFacing.DOWN -> floatArrayOf(187f / 255f, 255f / 255f, 179f / 255f)
		}

	/**
	 * Resolves the model-unit texture size for a face texture code.
	 *
	 * @param TextureCode code The face texture code.
	 * @return TextureSize? The per-code size override, or null to use the document default.
	 */
	private fun textureSizeFor(code: TextureCode): TextureSize? {
		if (code.value.isEmpty() || code.value == "null") {
			return null
		}

		return options.textureSizes[code]
	}
}

/**
 * Converts a degree value into radians for the geometry matrix rotations.
 *
 * @param Double degrees The angle in degrees.
 * @return Float The angle in radians.
 */
private fun degreesToRadians(degrees: Double): Float = (degrees * PI / 180.0).toFloat()