package at.vintagestory.modelcreator.ui.uv

/**
 * Computes the Java UV step size for one step direction and keyboard modifier set.
 *
 * Shift selects tenth-voxel steps, Ctrl selects one texture pixel when Snap UV is on and otherwise
 * the negative tenth step the Java panel used, and an unmodified press steps one voxel.
 *
 * @param Boolean horizontal Whether the edited axis is U/X rather than V/Y.
 * @param Int direction The step direction, one for increase and minus one for decrease.
 * @param Boolean shiftPressed Whether Shift is held.
 * @param Boolean ctrlPressed Whether Control is held.
 * @param Boolean snapUV Whether the face has Snap UV enabled.
 * @param Double pixelsPerVoxelU The horizontal texture pixels per voxel.
 * @param Double pixelsPerVoxelV The vertical texture pixels per voxel.
 * @return Double The signed voxel step.
 */
internal fun uvStepSize(
	horizontal: Boolean,
	direction: Int,
	shiftPressed: Boolean,
	ctrlPressed: Boolean,
	snapUV: Boolean,
	pixelsPerVoxelU: Double,
	pixelsPerVoxelV: Double,
): Double {
	if (shiftPressed) {
		return direction * 0.1
	}

	if (ctrlPressed) {
		val pixelsPerVoxel = if (horizontal) pixelsPerVoxelU else pixelsPerVoxelV
		val pixelStep = if (pixelsPerVoxel > 0.0) 1.0 / pixelsPerVoxel else 0.0

		return direction * (if (snapUV) -pixelStep else -0.1)
	}

	return direction.toDouble()
}