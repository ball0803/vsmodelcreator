package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * One of the six faces of an element.
 *
 * The face keeps its texture reference, UV rectangle, and per-face flags.  Its side plus the
 * owning element is its whole identity; the GL handle, scratch vectors, and editor colors live
 * outside the model.
 *
 * @property BlockFacing side The block side this face belongs to.
 * @property TextureCode textureCode The texture code the face refers to.
 * @property Double textureU The UV rectangle start on the U axis.
 * @property Double textureV The UV rectangle start on the V axis.
 * @property Double textureUEnd The UV rectangle end on the U axis.
 * @property Double textureVEnd The UV rectangle end on the V axis.
 * @property Boolean textureBound Whether the texture is currently bound for drawing.
 * @property Boolean cullface Whether back-face culling applies.
 * @property Boolean enabled Whether the face exists in the document.
 * @property Boolean autoUV Whether UV sizing is automatic.
 * @property Boolean snapUV Whether UV coordinates snap to the texture pixel grid.
 * @property Int rotation The UV rotation as a quarter-turn index.
 * @property List<Int>? windModes The per-vertex wind mode table, or null when unset.
 * @property List<Int>? windData The per-vertex wind height data, or null when unset.
 * @property Boolean frostable Whether the face takes a snow layer.
 * @property Int glow The emissive level.
 * @property Int hoveredVertex The hovered vertex index for the editor, or -1 for none.
 * @property Int reflectiveMode The reflectivity level.
 * @property String projectType The project kind the face resolves textures against.
 */
data class Face(
	val side: BlockFacing = BlockFacing.NORTH,
	val textureCode: TextureCode = TextureCode(""),
	val textureU: Double = 0.0,
	val textureV: Double = 0.0,
	val textureUEnd: Double = 16.0,
	val textureVEnd: Double = 16.0,
	val textureBound: Boolean = false,
	val cullface: Boolean = false,
	val enabled: Boolean = true,
	val autoUV: Boolean = true,
	val snapUV: Boolean = true,
	val rotation: Int = 0,
	val windModes: List<Int>? = null,
	val windData: List<Int>? = null,
	val frostable: Boolean = true,
	val glow: Int = 0,
	val hoveredVertex: Int = -1,
	val reflectiveMode: Int = 0,
	val projectType: String = "normal",
) {
	companion object {
		/** The four corner positions per side, in half-extent units, ordered N, E, S, W, U, D. */
		val cubeVertices: List<Float> =
			listOf(
				// North face.
				-1f,
				-1f,
				-1f,
				-1f,
				1f,
				-1f,
				1f,
				1f,
				-1f,
				1f,
				-1f,
				-1f,
				// East face.
				1f,
				-1f,
				-1f,
				1f,
				1f,
				-1f,
				1f,
				1f,
				1f,
				1f,
				-1f,
				1f,
				// South face.
				-1f,
				-1f,
				1f,
				1f,
				-1f,
				1f,
				1f,
				1f,
				1f,
				-1f,
				1f,
				1f,
				// West face.
				-1f,
				-1f,
				-1f,
				-1f,
				-1f,
				1f,
				-1f,
				1f,
				1f,
				-1f,
				1f,
				-1f,
				// Top face.
				-1f,
				1f,
				-1f,
				-1f,
				1f,
				1f,
				1f,
				1f,
				1f,
				1f,
				1f,
				-1f,
				// Bottom face.
				-1f,
				-1f,
				-1f,
				1f,
				-1f,
				-1f,
				1f,
				-1f,
				1f,
				-1f,
				-1f,
				1f,
			)

		/** The four UV pairs per side, ordered N, E, S, W, U, D. */
		val cubeUVCoords: List<Int> =
			listOf(
				// North face.
				1,
				1,
				1,
				0,
				0,
				0,
				0,
				1,
				// East face.
				1,
				1,
				1,
				0,
				0,
				0,
				0,
				1,
				// South face.
				0,
				1,
				1,
				1,
				1,
				0,
				0,
				0,
				// West face.
				0,
				1,
				1,
				1,
				1,
				0,
				0,
				0,
				// Top face.
				0,
				0,
				0,
				1,
				1,
				1,
				1,
				0,
				// Bottom face.
				1,
				0,
				0,
				0,
				0,
				1,
				1,
				1,
			)

		/** The four quarter-turn UV vertex permutations a face rotation selects. */
		val uvRotations: List<List<Int>> =
			listOf(
				listOf(0, 1, 2, 3),
				listOf(1, 2, 3, 0),
				listOf(2, 3, 0, 1),
				listOf(3, 0, 1, 2),
			)
	}
}