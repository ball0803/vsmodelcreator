package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.ElementId

/**
 * One cuboid in the element tree.
 *
 * The element stores its two document corners and derives its size from them.  Children are
 * nested here, while the step-parent relation is the child's single nullable id; the reverse
 * step-child list and parent links are derived by walking the tree.
 *
 * @property ElementId name The element's name, which is its document identity.
 * @property ElementId? stepParentId The element this one follows as a step-parent, when set.
 * @property Vector3 from The minimum corner of the element.
 * @property Vector3 to The maximum corner of the element.
 * @property Double originX The rotation pivot's X coordinate.
 * @property Double originY The rotation pivot's Y coordinate.
 * @property Double originZ The rotation pivot's Z coordinate.
 * @property Double rotationX The element rotation around the X axis in degrees.
 * @property Double rotationY The element rotation around the Y axis in degrees.
 * @property Double rotationZ The element rotation around the Z axis in degrees.
 * @property Boolean rescale Whether the element rescales its children.
 * @property Boolean renderInEditor Whether the element is drawn in the viewport.
 * @property Map<BlockFacing, Face> faces The six faces keyed by block side.
 * @property Double texUStart The element's own UV start on the U axis in entity mode.
 * @property Double texVStart The element's own UV start on the V axis in entity mode.
 * @property Boolean autoUnwrap Whether entity-mode automatic unwrapping is on.
 * @property Boolean shade Whether per-face shading is on.
 * @property Boolean gradientShade Whether gradient shading is on.
 * @property String climateColorMap The climate color map name, or empty when unset.
 * @property String seasonColorMap The season color map name, or empty when unset.
 * @property Int renderPass The render pass, or -1 when unset.
 * @property Int unwrapMode The entity unwrap mode.
 * @property Int unwrapRotation The entity unwrap rotation.
 * @property Int zOffset The render depth offset.
 * @property Int windMode The element wind mode, or -1 when unset.
 * @property Int windData The element wind data.
 * @property Boolean disableRandomDrawOffset Whether random draw jitter is suppressed.
 * @property List<Element> children The child elements.
 * @property List<AttachmentPoint> attachmentPoints The attachment points on this element.
 */
data class Element(
	val name: ElementId = ElementId("Cube1"),
	val stepParentId: ElementId? = null,
	val from: Vector3 = Vector3(0.0, 0.0, 0.0),
	val to: Vector3 = Vector3(16.0, 1.0, 1.0),
	val originX: Double = 0.0,
	val originY: Double = 0.0,
	val originZ: Double = 0.0,
	val rotationX: Double = 0.0,
	val rotationY: Double = 0.0,
	val rotationZ: Double = 0.0,
	val rescale: Boolean = false,
	val renderInEditor: Boolean = true,
	val faces: Map<BlockFacing, Face> = BlockFacing.entries.associateWith { side -> Face(side = side) },
	val texUStart: Double = 0.0,
	val texVStart: Double = 0.0,
	val autoUnwrap: Boolean = true,
	val shade: Boolean = true,
	val gradientShade: Boolean = false,
	val climateColorMap: String = "",
	val seasonColorMap: String = "",
	val renderPass: Int = -1,
	val unwrapMode: Int = 0,
	val unwrapRotation: Int = 0,
	val zOffset: Int = 0,
	val windMode: Int = -1,
	val windData: Int = 0,
	val disableRandomDrawOffset: Boolean = false,
	val children: List<Element> = emptyList(),
	val attachmentPoints: List<AttachmentPoint> = emptyList(),
) {
	/** The element's width along the X axis, derived from its two corners. */
	val width: Double get() = to.x - from.x

	/** The element's height along the Y axis, derived from its two corners. */
	val height: Double get() = to.y - from.y

	/** The element's depth along the Z axis, derived from its two corners. */
	val depth: Double get() = to.z - from.z

	/** The rotation origin as a vector, matching the document rotationOrigin array. */
	val rotationOrigin: Vector3 get() = Vector3(originX, originY, originZ)

	/**
	 * Returns the dimensions of one face, derived from the element's width, height, and depth.
	 *
	 * @param BlockFacing side The face side to measure.
	 * @return FaceDimension The face width and height.
	 */
	fun faceDimension(side: BlockFacing): FaceDimension =
		when (side) {
			BlockFacing.NORTH, BlockFacing.SOUTH -> FaceDimension(width, height)
			BlockFacing.EAST, BlockFacing.WEST -> FaceDimension(depth, height)
			BlockFacing.UP, BlockFacing.DOWN -> FaceDimension(width, depth)
		}

	/**
	 * Returns the face for one side.
	 *
	 * @param BlockFacing side The side to look up.
	 * @return Face The face for that side.
	 */
	fun face(side: BlockFacing): Face = faces.getValue(side)
}