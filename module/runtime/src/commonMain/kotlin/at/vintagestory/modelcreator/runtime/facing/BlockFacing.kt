package at.vintagestory.modelcreator.runtime.facing

import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.floor

/**
 * One of the six block sides, in the document's load-bearing index order.
 *
 * The declaration order is north, east, south, west, up, and down, and [index] is the side's
 * position in that order.  The [flag] is a separate one-bit mask, so the two must not be confused.
 *
 * @property String displayName The capitalized display name.
 * @property String code The lowercase side code used by the document.
 * @property Int flag The one-bit flag value, distinct from the index.
 * @property Int index The side's zero-based index in the load-bearing order.
 * @property Int oppositeIndex The index of the opposite side.
 * @property Vector3 facingVector The outward plane normal.
 * @property Vector3 planeCenter The center of the side on the unit cube.
 * @property Axis axis The world axis this side is normal to.
 */
enum class BlockFacing(
	val displayName: String,
	val code: String,
	val flag: Int,
	val index: Int,
	val oppositeIndex: Int,
	val facingVector: Vector3,
	val planeCenter: Vector3,
	val axis: Axis,
) {
	NORTH("North", "north", 1, 0, 2, Vector3(0.0, 0.0, -1.0), Vector3(0.5, 0.5, 0.0), Axis.Z),
	EAST("East", "east", 2, 1, 3, Vector3(1.0, 0.0, 0.0), Vector3(1.0, 0.5, 0.5), Axis.X),
	SOUTH("South", "south", 4, 2, 0, Vector3(0.0, 0.0, 1.0), Vector3(0.5, 0.5, 1.0), Axis.Z),
	WEST("West", "west", 8, 3, 1, Vector3(-1.0, 0.0, 0.0), Vector3(0.0, 0.5, 0.5), Axis.X),
	UP("Up", "up", 16, 4, 5, Vector3(0.0, 1.0, 0.0), Vector3(0.5, 1.0, 0.5), Axis.Y),
	DOWN("Down", "down", 32, 5, 4, Vector3(0.0, -1.0, 0.0), Vector3(0.5, 0.0, 0.5), Axis.Y),
	;

	/** Whether this side belongs to the horizontal four. */
	val isHorizontal: Boolean get() = index <= 3

	/** Whether this side belongs to the vertical two. */
	val isVertical: Boolean get() = index >= 4

	/** The angle from the vertical axis, preserved from the Java constructor. */
	val angleP: Double = acos(facingVector.y)

	/** The horizontal angle from the facing normal, preserved from the Java constructor. */
	val angleT: Double = atan(facingVector.z / facingVector.x)

	/**
	 * Returns the side opposite this one.
	 *
	 * @return BlockFacing The opposite block side.
	 */
	fun opposite(): BlockFacing = entries[oppositeIndex]

	/**
	 * Returns the lowercase code, matching the Java class's string form.
	 *
	 * @return String The lowercase side code.
	 */
	override fun toString(): String = code

	companion object {
		/** The mask covering the four horizontal sides. */
		const val HORIZONTAL_FLAGS: Int = 1 or 2 or 4 or 8

		/** The mask covering the two vertical sides. */
		const val VERTICAL_FLAGS: Int = 16 or 32

		/** The all-sides order used by the Java ALLFACES table. */
		val allFaces: List<BlockFacing> get() = entries

		/** The horizontal sides in index order. */
		val horizontals: List<BlockFacing> get() = listOf(NORTH, EAST, SOUTH, WEST)

		/** The vertical sides in index order. */
		val verticals: List<BlockFacing> get() = listOf(UP, DOWN)

		/** The horizontal sides in the camera angle order. */
		val horizontalsAngleOrder: List<BlockFacing> get() = listOf(EAST, NORTH, WEST, SOUTH)

		/**
		 * Resolves a side from its lowercase code.
		 *
		 * @param String code The side code, matched case-insensitively.
		 * @return BlockFacing? The side, or null when the code names no side.
		 */
		fun fromCode(code: String): BlockFacing? {
			val normalizedCode = code.lowercase()

			return entries.firstOrNull { side -> side.code == normalizedCode }
		}

		/**
		 * Picks the axis-aligned side a vector points toward, preserving the Java choice on Z.
		 *
		 * @param Vector3 vector The vector whose non-zero component names a side.
		 * @return BlockFacing? The chosen side, or null for a zero vector.
		 */
		fun fromVector(vector: Vector3): BlockFacing? {
			if (vector.x != 0.0) {
				return if (vector.x > 0.0) EAST else WEST
			}

			if (vector.y != 0.0) {
				return if (vector.y > 0.0) UP else DOWN
			}

			if (vector.z != 0.0) {
				return if (vector.z > 0.0) NORTH else SOUTH
			}

			return null
		}

		/**
		 * Maps a camera angle in radians onto the nearest horizontal side.
		 *
		 * @param Double radiant The camera angle in radians.
		 * @return BlockFacing The nearest horizontal side in angle order.
		 */
		fun horizontalFromAngle(radiant: Double): BlockFacing {
			val quarterTurns = floor(radiant * 180.0 / PI / 90.0 + 0.5).toInt()
			val index = quarterTurns % 4

			return horizontalsAngleOrder[index]
		}

		/**
		 * Picks the side whose normal is closest to the supplied vector.
		 *
		 * @param Vector3 vector The direction vector to compare against the six normals.
		 * @return BlockFacing? The closest side, or null when no side compared.
		 */
		fun fromNormal(vector: Vector3): BlockFacing? {
			var smallestAngle = PI
			var closestFacing: BlockFacing? = null

			for (side in entries) {
				val angle = acos(side.facingVector.dot(vector))

				if (angle < smallestAngle) {
					smallestAngle = angle
					closestFacing = side
				}
			}

			return closestFacing
		}

		/**
		 * Reports whether a side's bit is present in a combined flag mask.
		 *
		 * @param Int flag The combined flag mask.
		 * @param BlockFacing facing The side whose bit is checked.
		 * @return Boolean True when the side's flag bit is set.
		 */
		fun flagContains(flag: Int, facing: BlockFacing): Boolean = (flag and facing.flag) > 0

		/**
		 * Reports whether any horizontal side's bit is present in a combined flag mask.
		 *
		 * @param Int flag The combined flag mask.
		 * @return Boolean True when at least one horizontal side bit is set.
		 */
		fun flagContainsHorizontals(flag: Int): Boolean = (flag and HORIZONTAL_FLAGS) > 0
	}
}