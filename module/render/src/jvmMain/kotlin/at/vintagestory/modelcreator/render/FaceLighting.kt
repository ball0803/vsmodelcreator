package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.math.max
import kotlin.math.min

/**
 * The CPU lighting model the Java viewport applies to every face.
 *
 * Brightness is one clamped dot product against the fixed light direction one, one, one, with the
 * minimum normal shade the vintage story block shader uses.  A face has an editor tint used when no
 * texture resolves, while a textured face draws its texture multiplied by the same brightness.
 */
object FaceLighting {
	/** The legacy top, front, back, and bottom brightness values kept for the face color panel. */
	val defaultBlockSideBrightness: List<Float> = listOf(1f, 0.8f, 0.6f, 0.4f)

	/** The legacy per-facing brightness values in document facing order. */
	val defaultBlockSideBrightnessByFacing: Map<BlockFacing, Float> =
		mapOf(
			BlockFacing.NORTH to 0.6f,
			BlockFacing.EAST to 0.8f,
			BlockFacing.SOUTH to 0.8f,
			BlockFacing.WEST to 0.6f,
			BlockFacing.UP to 1f,
			BlockFacing.DOWN to 0.4f,
		)

	/** The fixed editor tint per facing from Face.ColorsByFace. */
	val colorsByFace: Map<BlockFacing, RgbaColor> =
		mapOf(
			BlockFacing.NORTH to RgbaColor.fromBytes(179, 193, 255),
			BlockFacing.EAST to RgbaColor.fromBytes(255, 179, 179),
			BlockFacing.SOUTH to RgbaColor.fromBytes(179, 193, 255),
			BlockFacing.WEST to RgbaColor.fromBytes(255, 179, 179),
			BlockFacing.UP to RgbaColor.fromBytes(187, 255, 179),
			BlockFacing.DOWN to RgbaColor.fromBytes(187, 255, 179),
		)

	/** The minimum normal shade from chunkopaque.fsh line 57. */
	const val MINIMUM_NORMAL_SHADE: Double = 0.55

	/**
	 * Computes one face's brightness from the accumulated transform matrix.
	 *
	 * @param Mat4 transform The accumulated element transform used by the Java brightness pass.
	 * @param BlockFacing facing The face whose normal is rotated by the transform.
	 * @return Float The brightness in the zero-to-one range.
	 */
	fun faceBrightness(transform: Mat4, facing: BlockFacing): Float {
		val normal = transform.transformDirection(Vec3.fromRuntime(facing.facingVector))
		val dot = normal.x + normal.y + normal.z
		val shade = max(MINIMUM_NORMAL_SHADE, 0.5 + 0.5 * dot)

		return min(1.0, shade).toFloat()
	}

	/**
	 * Computes a face's final brightness, accounting for the element and global shade flags.
	 *
	 * @param Element element The element owning the face.
	 * @param Mat4 transform The accumulated transform matrix.
	 * @param BlockFacing facing The face side.
	 * @param Boolean showShade Whether the viewport's shade toggle is enabled.
	 * @return Float The brightness in the zero-to-one range.
	 */
	fun brightnessFor(element: Element, transform: Mat4, facing: BlockFacing, showShade: Boolean): Float {
		if (!showShade || !element.shade) {
			return 1f
		}

		return faceBrightness(transform, facing)
	}

	/**
	 * Returns the editor tint for one face.
	 *
	 * @param BlockFacing facing The face side.
	 * @return RgbaColor The unshaded editor tint.
	 */
	fun faceColor(facing: BlockFacing): RgbaColor = colorsByFace.getValue(facing)
}