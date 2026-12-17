package at.vintagestory.modelcreator.render

/**
 * A world point projected into a top-left-origin viewport.
 *
 * @property Double x The pixel X coordinate.
 * @property Double y The pixel Y coordinate from the top.
 * @property Double depth The normalized device depth in the -1 to 1 range.
 */
data class ProjectedPoint(val x: Double, val y: Double, val depth: Double)

/**
 * Projects a world point through the camera into viewport pixels.
 *
 * Points at or behind the camera plane have a non-positive homogeneous coordinate and return null, as do
 * non-positive viewport sizes.  Points in front of the camera but outside the viewport still project and
 * are returned so the caller can clip lines and gizmo handles against the viewport edge.
 *
 * @param Vec3 worldPoint The world-space point to project.
 * @param Int viewportWidth The viewport width in pixels.
 * @param Int viewportHeight The viewport height in pixels.
 * @return ProjectedPoint? The projected pixel position and depth, or null when behind the camera or the viewport is invalid.
 */
fun Camera.project(worldPoint: Vec3, viewportWidth: Int, viewportHeight: Int): ProjectedPoint? {
	if (viewportWidth <= 0 || viewportHeight <= 0) {
		return null
	}

	val aspectRatio = viewportWidth.toDouble() / viewportHeight.toDouble()
	val clip = viewProjectionMatrix(aspectRatio).transformVector4(worldPoint.x, worldPoint.y, worldPoint.z, 1.0)
	val homogeneous = clip[3]

	if (homogeneous <= 1e-9) {
		return null
	}

	val normalizedX = clip[0] / homogeneous
	val normalizedY = clip[1] / homogeneous
	val normalizedZ = clip[2] / homogeneous
	val screenX = (normalizedX * 0.5 + 0.5) * viewportWidth.toDouble()
	val screenY = (0.5 - normalizedY * 0.5) * viewportHeight.toDouble()

	return ProjectedPoint(screenX, screenY, normalizedZ)
}