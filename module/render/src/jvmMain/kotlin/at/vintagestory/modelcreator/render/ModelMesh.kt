package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import kotlin.math.abs
import kotlin.math.sin

/**
 * The voxel grid size one texture maps its UV coordinates against.
 *
 * The Java renderer compensated for LWJGL resizing textures to power-of-two sizes.  An OpenGL 3.3
 * renderer uploads the real pixel dimensions, so the effective grid is the project or override voxel
 * size before that compensation.
 *
 * @property Double width The horizontal voxel width.
 * @property Double height The vertical voxel height.
 */
data class TextureVoxelSize(val width: Double = 16.0, val height: Double = 16.0)

/**
 * One corner of one mesh face in model space.
 *
 * @property Vec3 position The world-space position.
 * @property Vec3 normal The transformed outward face normal.
 * @property Double u The normalized horizontal texture coordinate.
 * @property Double v The normalized vertical texture coordinate.
 * @property RgbaColor color The unshaded editor face tint.
 * @property Float brightness The CPU-computed shaded brightness.
 * @property Int glow The face glow flag.
 * @property TextureCode? textureCode The resolved texture code, or null when untextured.
 * @property ElementId elementId The owning element id.
 * @property BlockFacing side The owning face side.
 */
data class MeshVertex(
	val position: Vec3,
	val normal: Vec3,
	val u: Double,
	val v: Double,
	val color: RgbaColor,
	val brightness: Float,
	val glow: Int,
	val textureCode: TextureCode?,
	val elementId: ElementId,
	val side: BlockFacing,
)

/**
 * One emitted quad face and the metadata the renderer and picker need.
 *
 * @property ElementId elementId The owning element id.
 * @property BlockFacing side The face side.
 * @property Int firstVertexIndex The index of the first of four consecutive vertices.
 * @property TextureCode? textureCode The resolved texture code, or null when untextured.
 * @property RgbaColor color The unshaded editor face tint.
 * @property Float brightness The CPU-computed shaded brightness.
 * @property Int glow The face glow flag.
 * @property Boolean shade Whether element shading is enabled.
 * @property Boolean gradientShade Whether gradient shading is requested.
 * @property String climateColorMap The element's climate color map name.
 * @property String seasonColorMap The element's season color map name.
 * @property Int renderPass The element's render pass.
 * @property Int zOffset The element's Z offset.
 * @property Int reflectiveMode The face reflective mode.
 * @property Boolean frostable Whether the face accepts a snow layer.
 */
data class MeshFace(
	val elementId: ElementId,
	val side: BlockFacing,
	val firstVertexIndex: Int,
	val textureCode: TextureCode?,
	val color: RgbaColor,
	val brightness: Float,
	val glow: Int,
	val shade: Boolean,
	val gradientShade: Boolean,
	val climateColorMap: String,
	val seasonColorMap: String,
	val renderPass: Int,
	val zOffset: Int,
	val reflectiveMode: Int,
	val frostable: Boolean,
)

/**
 * A colored line segment in the selection and furniture overlay.
 *
 * @property Vec3 start The segment start in model or screen space.
 * @property Vec3 end The segment end.
 * @property RgbaColor color The line color.
 * @property Float width The requested line width.
 */
data class MeshLine(val start: Vec3, val end: Vec3, val color: RgbaColor, val width: Float = 1f)

/**
 * The neutral geometry the renderer and picker consume.
 *
 * @property List<MeshVertex> vertices The emitted corners, four per enabled face.
 * @property List<Int> indices The triangle index list, six entries per face.
 * @property List<MeshFace> faces The emitted face records.
 * @property List<MeshLine> lines The selection and attachment-point overlay lines.
 */
data class ModelMesh(
	val vertices: List<MeshVertex>,
	val indices: List<Int>,
	val faces: List<MeshFace>,
	val lines: List<MeshLine> = emptyList(),
) {
	/**
	 * Computes the axis-aligned bounds of all emitted model vertices.
	 *
	 * @return Box3? The bounds, or null when the mesh has no vertices.
	 */
	fun bounds(): Box3? {
		if (vertices.isEmpty()) {
			return null
		}

		val first = vertices.first().position
		var minimumX = first.x
		var minimumY = first.y
		var minimumZ = first.z
		var maximumX = first.x
		var maximumY = first.y
		var maximumZ = first.z

		for (vertex in vertices) {
			val position = vertex.position
			minimumX = minOf(minimumX, position.x)
			minimumY = minOf(minimumY, position.y)
			minimumZ = minOf(minimumZ, position.z)
			maximumX = maxOf(maximumX, position.x)
			maximumY = maxOf(maximumY, position.y)
			maximumZ = maxOf(maximumZ, position.z)
		}

		return Box3(Vec3(minimumX, minimumY, minimumZ), Vec3(maximumX, maximumY, maximumZ))
	}

	/**
	 * Appends another mesh to this one, remapping its indices and face offsets.
	 *
	 * @param ModelMesh other The mesh appended after this mesh.
	 * @return ModelMesh The combined mesh.
	 */
	fun combine(other: ModelMesh): ModelMesh {
		val vertexOffset = vertices.size
		val combinedIndices = indices + other.indices.map { index -> index + vertexOffset }
		val combinedFaces =
			faces +
				other.faces.map { face ->
					face.copy(firstVertexIndex = face.firstVertexIndex + vertexOffset)
				}

		return ModelMesh(
			vertices = vertices + other.vertices,
			indices = combinedIndices,
			faces = combinedFaces,
			lines = lines + other.lines,
		)
	}

	companion object {
		/**
		 * Appends a sequence of meshes in order into one combined mesh.
		 *
		 * @param Iterable<ModelMesh> meshes The meshes to append in order.
		 * @return ModelMesh The combined mesh, empty when the sequence is empty.
		 */
		fun combine(meshes: Iterable<ModelMesh>): ModelMesh =
			meshes.fold(ModelMesh(emptyList(), emptyList(), emptyList(), emptyList())) { combined, mesh ->
				combined.combine(mesh)
			}
	}
}

/**
 * An axis-aligned bounding box.
 *
 * @property Vec3 minimum The minimum corner.
 * @property Vec3 maximum The maximum corner.
 */
data class Box3(val minimum: Vec3, val maximum: Vec3) {
	/**
	 * Returns the center of the box.
	 *
	 * @return Vec3 The center point.
	 */
	fun center(): Vec3 = (minimum + maximum) * 0.5

	/**
	 * Returns the box size along each axis.
	 *
	 * @return Vec3 The non-negative extent.
	 */
	fun size(): Vec3 = maximum - minimum
}

/**
 * Selects an attachment point whose editor gizmo should be drawn.
 *
 * @property ElementId elementId The element owning the attachment point.
 * @property AttachmentPointId attachmentPointId The attachment point code.
 */
data class AttachmentPointSelection(val elementId: ElementId, val attachmentPointId: AttachmentPointId)

/**
 * Selects a hovered face vertex whose editor marker should be drawn.
 *
 * @property ElementId elementId The element owning the face.
 * @property BlockFacing side The face side.
 * @property Int vertexIndex The corner index from zero to three.
 */
data class HoveredVertexSelection(val elementId: ElementId, val side: BlockFacing, val vertexIndex: Int)

/**
 * The knobs that control how a runtime element tree becomes a mesh.
 *
 * @property Boolean showShade Whether per-face CPU shading is applied.
 * @property Boolean animateWind Whether wind vertex offsets are applied when previewed.
 * @property Double windWaveCounter The wind animation phase from the Java loop.
 * @property Int windPreviewMode The preview mode: zero off, one selected, two all.
 * @property ElementId? selectedElementId The selected element id for selection extras.
 * @property Boolean showSelectionExtras Whether selection extras are emitted.
 * @property Boolean renderAttachmentPoints Whether the attachment-point tab is active.
 * @property AttachmentPointSelection? selectedAttachmentPoint The selected attachment point gizmo.
 * @property HoveredVertexSelection? hoveredVertex The hovered editor face vertex marker.
 * @property Map<TextureCode, TextureVoxelSize> textureVoxelSizes The per-texture voxel grids.
 * @property Double defaultTextureVoxelWidth The project default voxel width.
 * @property Double defaultTextureVoxelHeight The project default voxel height.
 * @property Mat4 rootTransform The transform applied before the root elements.
 * @property Int animVersion The animation version selecting old or new transform order.
 * @property Map<ElementId, AnimFrameElement>? frameElements The animation frame entries, or null for the static tree.
 * @property ViewportPalette palette The viewport color palette used by the selection extras and gizmos.
 */
data class ModelMeshBuildOptions(
	val showShade: Boolean = true,
	val animateWind: Boolean = true,
	val windWaveCounter: Double = 0.0,
	val windPreviewMode: Int = 0,
	val selectedElementId: ElementId? = null,
	val showSelectionExtras: Boolean = true,
	val renderAttachmentPoints: Boolean = false,
	val selectedAttachmentPoint: AttachmentPointSelection? = null,
	val hoveredVertex: HoveredVertexSelection? = null,
	val textureVoxelSizes: Map<TextureCode, TextureVoxelSize> = emptyMap(),
	val defaultTextureVoxelWidth: Double = 16.0,
	val defaultTextureVoxelHeight: Double = 16.0,
	val rootTransform: Mat4 = Mat4.identity(),
	val animVersion: Int = 0,
	val frameElements: Map<ElementId, AnimFrameElement>? = null,
	val palette: ViewportPalette = ViewportPalette.light,
)

/**
 * Walks the runtime element tree and emits neutral mesh geometry and quads.
 *
 * An element with a resolvable step-parent is skipped in the normal child walk and drawn only from its
 * step parent's accumulated transform, matching the Java Element.draw rule.  Attachment points apply
 * their rotation and the block-corner offset before drawing their own step children.
 *
 * This is the viewport's renderer-side builder: it adds wind deformation, animation-frame transforms,
 * selection extras, and attachment-point gizmos on top of the shared walk.  The platform-free
 * `:interop` `MeshBuilder` emits the same vertices, indices, corners, transforms, and traversal order
 * for document tooling, while the module graph keeps `:render` and `:interop` as siblings; the
 * parity test in this module pins both builders against one sample cube.
 */
object ModelMeshBuilder {
	/**
	 * Builds the mesh for a static or explicitly framed element tree.
	 *
	 * @param List<Element> rootElements The root elements to walk.
	 * @param ModelMeshBuildOptions options The build options, including any frame element map.
	 * @return ModelMesh The emitted mesh.
	 */
	fun build(rootElements: List<Element>, options: ModelMeshBuildOptions = ModelMeshBuildOptions()): ModelMesh =
		MeshWalk(options).build(rootElements)

	/**
	 * Builds the mesh for one animation frame of an element tree.
	 *
	 * @param List<Element> rootElements The root elements to walk.
	 * @param AnimationFrame frame The animation frame supplying element transforms.
	 * @param Int animVersion The animation version selecting old or new transform order.
	 * @param ModelMeshBuildOptions options The build options.
	 * @return ModelMesh The emitted mesh.
	 */
	fun buildFrame(
		rootElements: List<Element>,
		frame: AnimationFrame,
		animVersion: Int,
		options: ModelMeshBuildOptions = ModelMeshBuildOptions(),
	): ModelMesh {
		val frameElements = frame.elements.associateBy { element -> element.animatedElementId }

		return build(rootElements, options.copy(frameElements = frameElements, animVersion = animVersion))
	}

	/**
	 * Builds a minimal mesh for a unit grid used by the viewport furniture.
	 *
	 * @return ModelMesh An empty model mesh.
	 */
	fun empty(): ModelMesh = ModelMesh(emptyList(), emptyList(), emptyList(), emptyList())
}

/**
 * The mutable walk state for one mesh build.
 *
 * @property ModelMeshBuildOptions options The build options.
 */
private class MeshWalk(private val options: ModelMeshBuildOptions) {
	private val vertices = mutableListOf<MeshVertex>()
	private val indices = mutableListOf<Int>()
	private val faces = mutableListOf<MeshFace>()
	private val lines = mutableListOf<MeshLine>()
	private val elementsById = LinkedHashMap<ElementId, Element>()
	private var stepChildrenByParent: Map<ElementId, List<Element>> = emptyMap()
	private var attachmentPointChildIds: Set<ElementId> = emptySet()

	/**
	 * Runs the walk and returns the emitted mesh.
	 *
	 * @param List<Element> rootElements The root elements.
	 * @return ModelMesh The emitted mesh.
	 */
	fun build(rootElements: List<Element>): ModelMesh {
		for (element in rootElements) {
			collect(element)
		}

		val grouped = LinkedHashMap<ElementId, MutableList<Element>>()

		for (element in elementsById.values) {
			val stepParentId = effectiveStepParentId(element)

			if (stepParentId != null) {
				grouped.getOrPut(stepParentId) { mutableListOf() }.add(element)
			}
		}

		stepChildrenByParent = grouped
		val mountedChildren = mutableSetOf<ElementId>()

		for (element in elementsById.values) {
			for (point in element.attachmentPoints) {
				mountedChildren.addAll(point.stepChildIds)
			}
		}

		attachmentPointChildIds = mountedChildren

		for (root in rootElements) {
			if (root.name !in attachmentPointChildIds) {
				drawElement(root, options.rootTransform, options.rootTransform, false, emptySet())
			}
		}

		return ModelMesh(vertices.toList(), indices.toList(), faces.toList(), lines.toList())
	}

	/**
	 * Collects an element and its children into the id lookup.
	 *
	 * @param Element element The element to collect.
	 */
	private fun collect(element: Element) {
		elementsById.putIfAbsent(element.name, element)

		for (child in element.children) {
			collect(child)
		}
	}

	/**
	 * Resolves the step parent only when it names another element in this tree.
	 *
	 * @param Element element The element whose relation is checked.
	 * @return ElementId? The resolvable step parent id, or null.
	 */
	private fun effectiveStepParentId(element: Element): ElementId? {
		val stepParentId = element.stepParentId ?: return null

		if (stepParentId == element.name || !elementsById.containsKey(stepParentId)) {
			return null
		}

		return stepParentId
	}

	/**
	 * Draws one element and its children, step children, and attachment point children.
	 *
	 * @param Element element The element to draw.
	 * @param Mat4 parentGeometry The accumulated geometry transform of the parent.
	 * @param Mat4 parentLighting The accumulated lighting transform of the parent.
	 * @param Boolean drawCallFromStepParent Whether this draw was initiated by a step parent.
	 * @param Set<ElementId> ancestors The active recursion path for cycle protection.
	 */
	private fun drawElement(
		element: Element,
		parentGeometry: Mat4,
		parentLighting: Mat4,
		drawCallFromStepParent: Boolean,
		ancestors: Set<ElementId>,
	) {
		if (!element.renderInEditor) {
			return
		}

		if (effectiveStepParentId(element) != null && !drawCallFromStepParent) {
			return
		}

		if (element.name in ancestors) {
			return
		}

		val localTransform = localTransformFor(element)
		val geometry = parentGeometry.multiply(localTransform)
		val lighting = parentLighting.multiply(localTransform)

		emitFaces(element, geometry, lighting)

		// Java Element.draw visits tree children, then step children, then attachment-point children.
		val nextAncestors = ancestors + element.name

		for (child in element.children) {
			if (effectiveStepParentId(child) == null) {
				drawElement(child, geometry, lighting, false, nextAncestors)
			}
		}

		val stepChildIds = LinkedHashSet<ElementId>()

		for (child in stepChildrenByParent[element.name].orEmpty()) {
			stepChildIds.add(child.name)
		}

		val frameElement = options.frameElements?.get(element.name)

		if (frameElement != null) {
			stepChildIds.addAll(frameElement.stepChildElementIds)
		}

		for (childId in stepChildIds) {
			val child = elementsById[childId]

			if (child != null && child.name != element.name) {
				drawElement(child, geometry, lighting, true, nextAncestors)
			}
		}

		for (point in element.attachmentPoints) {
			val selected = options.selectedAttachmentPoint
			val isSelectedPoint = selected != null && selected.elementId == element.name && selected.attachmentPointId == point.code

			if (isSelectedPoint) {
				emitAttachmentPointGizmo(point, geometry)
			}

			val attachmentTransform =
				Mat4
					.identity()
					.rotateXDegrees(point.rotationX)
					.rotateYDegrees(point.rotationY)
					.rotateZDegrees(point.rotationZ)
					.translate(point.posX - 8.0, point.posY, point.posZ - 8.0)
			val childGeometry = geometry.multiply(attachmentTransform)
			val pointStepChildIds = LinkedHashSet<ElementId>(point.stepChildIds)

			for (childId in pointStepChildIds) {
				val child = elementsById[childId]

				if (child != null && child.name != element.name) {
					drawElement(child, childGeometry, lighting, true, nextAncestors)
				}
			}
		}

		if (options.showSelectionExtras && options.selectedElementId == element.name) {
			emitSelectionExtras(element, parentGeometry, geometry)
		}
	}

	/**
	 * Computes one element's local transform, static or animation-frame aware.
	 *
	 * @param Element element The element to transform.
	 * @return Mat4 The local transform.
	 */
	private fun localTransformFor(element: Element): Mat4 {
		val frameElement = options.frameElements?.get(element.name)

		if (options.frameElements == null) {
			return Mat4
				.identity()
				.translate(element.originX, element.originY, element.originZ)
				.rotateXDegrees(element.rotationX)
				.rotateYDegrees(element.rotationY)
				.rotateZDegrees(element.rotationZ)
				.translate(-element.originX, -element.originY, -element.originZ)
				.translate(element.from.x, element.from.y, element.from.z)
		}

		val originX = element.originX + (frameElement?.originX ?: 0.0)
		val originY = element.originY + (frameElement?.originY ?: 0.0)
		val originZ = element.originZ + (frameElement?.originZ ?: 0.0)
		val rotationX = element.rotationX + (frameElement?.rotationX ?: 0.0)
		val rotationY = element.rotationY + (frameElement?.rotationY ?: 0.0)
		val rotationZ = element.rotationZ + (frameElement?.rotationZ ?: 0.0)
		val offsetX = frameElement?.offsetX ?: 0.0
		val offsetY = frameElement?.offsetY ?: 0.0
		val offsetZ = frameElement?.offsetZ ?: 0.0
		val stretchX = frameElement?.stretchX ?: 1.0
		val stretchY = frameElement?.stretchY ?: 1.0
		val stretchZ = frameElement?.stretchZ ?: 1.0
		val startX = element.from.x + offsetX
		val startY = element.from.y + offsetY
		val startZ = element.from.z + offsetZ
		val base = Mat4.identity().translate(originX, originY, originZ)

		if (options.animVersion > 0) {
			return base
				.translate(startX, startY, startZ)
				.scale(stretchX, stretchY, stretchZ)
				.rotateXDegrees(rotationX)
				.rotateYDegrees(rotationY)
				.rotateZDegrees(rotationZ)
				.translate(-originX, -originY, -originZ)
		}

		return base
			.rotateXDegrees(rotationX)
			.rotateYDegrees(rotationY)
			.rotateZDegrees(rotationZ)
			.scale(stretchX, stretchY, stretchZ)
			.translate(startX, startY, startZ)
			.translate(-originX, -originY, -originZ)
	}

	/**
	 * Emits the enabled faces of one element.
	 *
	 * @param Element element The owning element.
	 * @param Mat4 geometry The accumulated geometry transform.
	 * @param Mat4 lighting The accumulated lighting transform.
	 */
	private fun emitFaces(element: Element, geometry: Mat4, lighting: Mat4) {
		val width = element.width
		val height = element.height
		val depth = element.depth
		val center = Vec3(width / 2.0, height / 2.0, depth / 2.0)

		for (side in BlockFacing.entries) {
			val face = element.faces[side] ?: continue

			if (!face.enabled) {
				continue
			}

			val brightness = FaceLighting.brightnessFor(element, lighting, side, options.showShade)
			val baseColor = FaceLighting.faceColor(side)
			val textureCode = face.textureCode.takeIf { code -> code.value.isNotEmpty() }
			val voxelSize =
				options.textureVoxelSizes[face.textureCode]
					?: TextureVoxelSize(options.defaultTextureVoxelWidth, options.defaultTextureVoxelHeight)
			val uvRotation = Face.uvRotations[face.rotation.mod(4)]
			val coordIndex = side.index * 12
			val uvPos = side.index * 8
			val sizeU = face.textureUEnd - face.textureU
			val sizeV = face.textureVEnd - face.textureV
			val normal =
				geometry
					.transformDirection(Vec3.fromRuntime(side.facingVector))
					.normalizedOrNull()
					?: Vec3.fromRuntime(side.facingVector)
			val firstVertexIndex = vertices.size

			for (cornerIndex in 0 until 4) {
				val cornerX = center.x + width * Face.cubeVertices[coordIndex + cornerIndex * 3] / 2.0
				val cornerY = center.y + height * Face.cubeVertices[coordIndex + cornerIndex * 3 + 1] / 2.0
				val cornerZ = center.z + depth * Face.cubeVertices[coordIndex + cornerIndex * 3 + 2] / 2.0
				val localCorner = Vec3(cornerX, cornerY, cornerZ)
				val offsetX = windOffsetX(face, cornerIndex, element, lighting, localCorner)
				val inverseLighting = lighting.invert()
				val localOffset =
					if (inverseLighting != null) {
						inverseLighting.transformDirection(Vec3(offsetX, 0.0, 0.0))
					} else {
						Vec3(offsetX, 0.0, 0.0)
					}
				val position = geometry.transformPoint(localCorner + localOffset)
				val rotatedCorner = uvRotation[cornerIndex]
				val u =
					(face.textureU + sizeU * Face.cubeUVCoords[2 * rotatedCorner + uvPos]) /
						voxelSize.width
				val v =
					(face.textureV + sizeV * Face.cubeUVCoords[2 * rotatedCorner + uvPos + 1]) /
						voxelSize.height
				vertices.add(
					MeshVertex(
						position = position,
						normal = normal,
						u = u,
						v = v,
						color = baseColor,
						brightness = brightness,
						glow = face.glow,
						textureCode = textureCode,
						elementId = element.name,
						side = side,
					),
				)
			}

			indices.add(firstVertexIndex)
			indices.add(firstVertexIndex + 1)
			indices.add(firstVertexIndex + 2)
			indices.add(firstVertexIndex)
			indices.add(firstVertexIndex + 2)
			indices.add(firstVertexIndex + 3)
			faces.add(
				MeshFace(
					elementId = element.name,
					side = side,
					firstVertexIndex = firstVertexIndex,
					textureCode = textureCode,
					color = baseColor,
					brightness = brightness,
					glow = face.glow,
					shade = element.shade,
					gradientShade = element.gradientShade,
					climateColorMap = element.climateColorMap,
					seasonColorMap = element.seasonColorMap,
					renderPass = element.renderPass,
					zOffset = element.zOffset,
					reflectiveMode = face.reflectiveMode,
					frostable = face.frostable,
				),
			)
		}
	}

	/**
	 * Computes the wind offset along local X for one face corner.
	 *
	 * @param Face face The face being emitted.
	 * @param Int cornerIndex The corner index from zero to three.
	 * @param Element element The owning element.
	 * @param Mat4 lighting The accumulated lighting transform.
	 * @param Vec3 localCorner The untransformed corner position.
	 * @return Double The X offset in element-local space.
	 */
	private fun windOffsetX(face: Face, cornerIndex: Int, element: Element, lighting: Mat4, localCorner: Vec3): Double {
		val windMode = face.windModes?.getOrNull(cornerIndex) ?: 0

		if (windMode <= 0) {
			return 0.0
		}

		val windAnimate =
			options.animateWind &&
				(
					options.windPreviewMode == 2 ||
						(options.windPreviewMode == 1 && options.selectedElementId == element.name)
				)
		val transformed = lighting.transformPoint(localCorner)
		val yPosition = transformed.y / 16.0
		val yFraction = abs(yPosition - yPosition.toInt().toDouble())
		var heightBend = (face.windData?.getOrNull(cornerIndex) ?: 0).toDouble() + yFraction
		var offsetX = 0.0

		if (!windAnimate) {
			return offsetX
		}

		offsetX = heightBend * 16.0 / 7.0 * (0.8 + sin(options.windWaveCounter * 1.5)) / 2.0

		if (windMode == 9) {
			heightBend = 0.0
			offsetX = 0.0
		}

		if (windMode != 4 && windMode != 5) {
			var divisor = 3.0

			if (windMode == 1) {
				divisor = 10.0
			}

			if (windMode == 7) {
				divisor = 20.0
			}

			offsetX += heightBend + sin(options.windWaveCounter * 10.0) / divisor
		}

		return offsetX
	}

	/**
	 * Emits the selection overlay for one selected element.
	 *
	 * @param Element element The selected element.
	 * @param Mat4 parentGeometry The accumulated transform of the element's parent.
	 * @param Mat4 geometry The element's accumulated geometry transform.
	 */
	private fun emitSelectionExtras(element: Element, parentGeometry: Mat4, geometry: Mat4) {
		val highlightColor = options.palette.selectionOutline

		if (!options.renderAttachmentPoints) {
			val originTransform =
				parentGeometry
					.translate(element.originX, element.originY, element.originZ)
					.rotateXDegrees(element.rotationX)
					.rotateYDegrees(element.rotationY)
					.rotateZDegrees(element.rotationZ)
			val originCenter = parentGeometry.translate(element.originX, element.originY, element.originZ)
			addDiamond(originCenter, 0.2, options.palette.originMarker, originTransform)
			addAxes(originTransform, options.palette.axisX, options.palette.axisY, options.palette.axisZ)
		}

		val width = element.width
		val height = element.height
		val depth = element.depth
		val cubeCorners =
			listOf(
				Vec3(0.0, 0.0, 0.0),
				Vec3(width, 0.0, 0.0),
				Vec3(width, 0.0, depth),
				Vec3(0.0, 0.0, depth),
				Vec3(0.0, height, 0.0),
				Vec3(width, height, 0.0),
				Vec3(width, height, depth),
				Vec3(0.0, height, depth),
			).map(geometry::transformPoint)
		val edges =
			listOf(
				0 to 1,
				1 to 2,
				2 to 3,
				3 to 0,
				4 to 5,
				5 to 6,
				6 to 7,
				7 to 4,
				0 to 4,
				1 to 5,
				2 to 6,
				3 to 7,
			)

		for ((startIndex, endIndex) in edges) {
			addLine(cubeCorners[startIndex], cubeCorners[endIndex], highlightColor)
		}

		val hovered = options.hoveredVertex

		if (hovered != null && hovered.elementId == element.name) {
			val face = element.faces[hovered.side]

			if (face != null && hovered.vertexIndex in 0 until 4) {
				val coordIndex = hovered.side.index * 12
				val localX = element.width / 2.0 + element.width * Face.cubeVertices[coordIndex + hovered.vertexIndex * 3] / 2.0
				val localY = element.height / 2.0 + element.height * Face.cubeVertices[coordIndex + hovered.vertexIndex * 3 + 1] / 2.0
				val localZ = element.depth / 2.0 + element.depth * Face.cubeVertices[coordIndex + hovered.vertexIndex * 3 + 2] / 2.0
				val markerCenter = geometry.translate(localX, localY, localZ)
				addDiamond(markerCenter, 0.2, options.palette.hoveredVertex, markerCenter)
			}
		}
	}

	/**
	 * Emits the selected attachment point sphere marker and axis gizmo.
	 *
	 * @param AttachmentPoint point The selected attachment point.
	 * @param Mat4 geometry The owning element's accumulated geometry transform.
	 */
	private fun emitAttachmentPointGizmo(point: AttachmentPoint, geometry: Mat4) {
		val pointTransform = geometry.translate(point.posX, point.posY, point.posZ)
		val axesTransform =
			pointTransform
				.rotateXDegrees(point.rotationX)
				.rotateYDegrees(point.rotationY)
				.rotateZDegrees(point.rotationZ)
		addDiamond(pointTransform, 0.125, options.palette.attachmentPoint, pointTransform)
		addAxes(axesTransform, options.palette.attachmentAxisX, options.palette.attachmentAxisY, options.palette.attachmentAxisZ)
	}

	/**
	 * Emits the three colored axis lines and arrowheads in a local transform.
	 *
	 * @param Mat4 transform The gizmo transform.
	 * @param RgbaColor xColor The X axis color.
	 * @param RgbaColor yColor The Y axis color.
	 * @param RgbaColor zColor The Z axis color.
	 */
	private fun addAxes(transform: Mat4, xColor: RgbaColor, yColor: RgbaColor, zColor: RgbaColor) {
		addTransformedLine(transform, Vec3(-4.0, 0.0, 0.0), Vec3(4.0, 0.0, 0.0), xColor)
		addTransformedLine(transform, Vec3(4.0, 0.0, 0.0), Vec3(3.6, 0.0, 0.4), xColor)
		addTransformedLine(transform, Vec3(4.0, 0.0, 0.0), Vec3(3.6, 0.0, -0.4), xColor)
		addTransformedLine(transform, Vec3(0.0, -4.0, 0.0), Vec3(0.0, 4.0, 0.0), yColor)
		addTransformedLine(transform, Vec3(0.0, 4.0, 0.0), Vec3(0.0, 3.6, 0.4), yColor)
		addTransformedLine(transform, Vec3(0.0, 4.0, 0.0), Vec3(0.0, 3.6, -0.4), yColor)
		addTransformedLine(transform, Vec3(0.0, 0.0, -4.0), Vec3(0.0, 0.0, 4.0), zColor)
		addTransformedLine(transform, Vec3(0.0, 0.0, 4.0), Vec3(0.4, 0.0, 3.6), zColor)
		addTransformedLine(transform, Vec3(0.0, 0.0, 4.0), Vec3(-0.4, 0.0, 3.6), zColor)
	}

	/**
	 * Emits a small wireframe octahedron standing in for the Java GLU sphere.
	 *
	 * @param Mat4 centerTransform The transform placing the diamond's center.
	 * @param Double radius The diamond radius.
	 * @param RgbaColor color The wireframe color.
	 * @param Mat4 lineTransform An optional extra transform applied to the line endpoints.
	 */
	private fun addDiamond(centerTransform: Mat4, radius: Double, color: RgbaColor, lineTransform: Mat4) {
		val center = centerTransform.transformPoint(Vec3(0.0, 0.0, 0.0))
		val corners =
			listOf(
				Vec3(radius, 0.0, 0.0),
				Vec3(-radius, 0.0, 0.0),
				Vec3(0.0, radius, 0.0),
				Vec3(0.0, -radius, 0.0),
				Vec3(0.0, 0.0, radius),
				Vec3(0.0, 0.0, -radius),
			).map { offset -> center + lineTransform.transformDirection(offset) }
		val diamondEdges =
			listOf(
				0 to 2,
				0 to 3,
				0 to 4,
				0 to 5,
				1 to 2,
				1 to 3,
				1 to 4,
				1 to 5,
				2 to 4,
				2 to 5,
				3 to 4,
				3 to 5,
			)

		for ((startIndex, endIndex) in diamondEdges) {
			addLine(corners[startIndex], corners[endIndex], color)
		}
	}

	/**
	 * Transforms and emits one line segment.
	 *
	 * @param Mat4 transform The transform to apply.
	 * @param Vec3 start The local start point.
	 * @param Vec3 end The local end point.
	 * @param RgbaColor color The line color.
	 */
	private fun addTransformedLine(transform: Mat4, start: Vec3, end: Vec3, color: RgbaColor) {
		addLine(transform.transformPoint(start), transform.transformPoint(end), color)
	}

	/**
	 * Emits one world-space line segment.
	 *
	 * @param Vec3 start The world-space start.
	 * @param Vec3 end The world-space end.
	 * @param RgbaColor color The line color.
	 */
	private fun addLine(start: Vec3, end: Vec3, color: RgbaColor) {
		lines.add(MeshLine(start, end, color))
	}
}