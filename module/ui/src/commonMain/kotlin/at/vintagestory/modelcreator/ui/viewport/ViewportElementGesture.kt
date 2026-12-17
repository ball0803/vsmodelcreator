package at.vintagestory.modelcreator.ui.viewport

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.math.max

/**
 * Moves an element along the axis of the face grabbed during a control-drag gesture.
 *
 * The Java viewport move gesture shifted the start corner along the selected face axis by one
 * voxel per twenty mouse pixels, preserving the element size and leaving the rotation origin fixed.
 *
 * @param BlockFacing side The selected face whose axis constrains the move.
 * @param Double delta The snapped move distance in model units.
 * @return Element The moved element.
 */
fun Element.movedAcrossFace(side: BlockFacing, delta: Double): Element =
	when (side) {
		BlockFacing.NORTH, BlockFacing.SOUTH -> {
			copy(
				from = from.copy(z = from.z + delta),
				to = to.copy(z = to.z + delta),
			)
		}

		BlockFacing.EAST, BlockFacing.WEST -> {
			copy(
				from = from.copy(x = from.x + delta),
				to = to.copy(x = to.x + delta),
			)
		}

		BlockFacing.UP, BlockFacing.DOWN -> {
			copy(
				from = from.copy(y = from.y + delta),
				to = to.copy(y = to.y + delta),
			)
		}
	}

/**
 * Resizes an element from the face grabbed during a control-drag gesture.
 *
 * The Java viewport resize gesture moved the grabbed corner or face while keeping the opposite side
 * fixed and clamping the resulting size at zero, matching the Java addWidth, addHeight, and addDepth
 * methods.
 *
 * @param BlockFacing side The selected face being resized.
 * @param Double delta The signed snapped size change in model units.
 * @return Element The resized element.
 */
fun Element.resizedFromFace(side: BlockFacing, delta: Double): Element =
	when (side) {
		BlockFacing.NORTH -> {
			val newFromZ = from.z - delta
			val newDepth = max(depth + delta, 0.0)

			copy(
				from = from.copy(z = newFromZ),
				to = to.copy(z = newFromZ + newDepth),
			)
		}

		BlockFacing.EAST -> {
			val newWidth = max(width + delta, 0.0)

			copy(to = to.copy(x = from.x + newWidth))
		}

		BlockFacing.SOUTH -> {
			val newDepth = max(depth - delta, 0.0)

			copy(to = to.copy(z = from.z + newDepth))
		}

		BlockFacing.WEST -> {
			val newFromX = from.x - delta
			val newWidth = max(width + delta, 0.0)

			copy(
				from = from.copy(x = newFromX),
				to = to.copy(x = newFromX + newWidth),
			)
		}

		BlockFacing.UP, BlockFacing.DOWN -> {
			val newHeight = max(height + delta, 0.0)

			copy(to = to.copy(y = from.y + newHeight))
		}
	}