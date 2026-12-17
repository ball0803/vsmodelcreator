package at.vintagestory.modelcreator.render

/**
 * The neutral viewport color palette consumed by furniture, selection extras, and the device clear.
 *
 * The renderer holds no theme knowledge: the UI maps its active theme tokens and overlay colors onto
 * this type, while the light and dark companions hold the Java-parity defaults for headless callers.
 *
 * @property RgbaColor gridBackground The flat canvas clear color behind the scene.
 * @property RgbaColor gridBlockLine The block-boundary grid tier color at multiples of sixteen units.
 * @property RgbaColor gridCenterLine The block-center grid tier accent color at eight plus multiples of sixteen.
 * @property RgbaColor gridSubdivisionLine The unit subdivision grid tier color inside each block.
 * @property RgbaColor gridLineMajor The bold center-cross grid line color.
 * @property RgbaColor gridLineMinor The thin subdivision grid line color.
 * @property RgbaColor gridLineOutline The bold outer border grid line color.
 * @property RgbaColor guideLine The vertical grid corner guide line color.
 * @property RgbaColor compassLine The compass cross line color.
 * @property RgbaColor compassArrow The compass arrowhead triangle color.
 * @property RgbaColor compassLabel The compass direction letter color.
 * @property RgbaColor sceneLabel The floating scene title label color.
 * @property RgbaColor entityLabel The floating entity-front label color.
 * @property RgbaColor dropZoneFill The inactive texture drop band fill color.
 * @property RgbaColor dropZoneEmphasis The active texture drop band fill color.
 * @property RgbaColor dropZoneText The drop band label text color.
 * @property RgbaColor dropZoneTextMuted The inactive drop band label text color.
 * @property RgbaColor selectionOutline The selected element outline color.
 * @property RgbaColor selectionMarquee The box-select marquee primary tone.
 * @property RgbaColor selectionContrast The contrasting box-select marquee tone.
 * @property RgbaColor hoveredElement The hovered element highlight color.
 * @property RgbaColor hoveredFace The hovered face highlight color.
 * @property RgbaColor hoveredVertex The hovered face vertex marker color.
 * @property RgbaColor originMarker The selected element rotation-origin diamond color.
 * @property RgbaColor axisX The X gizmo axis color.
 * @property RgbaColor axisY The Y gizmo axis color.
 * @property RgbaColor axisZ The Z gizmo axis color.
 * @property RgbaColor attachmentPoint The selected attachment point marker color.
 * @property RgbaColor attachmentAxisX The attachment point X gizmo axis color.
 * @property RgbaColor attachmentAxisY The attachment point Y gizmo axis color.
 * @property RgbaColor attachmentAxisZ The attachment point Z gizmo axis color.
 */
data class ViewportPalette(
	val gridBackground: RgbaColor,
	val gridBlockLine: RgbaColor,
	val gridCenterLine: RgbaColor,
	val gridSubdivisionLine: RgbaColor,
	val gridLineMajor: RgbaColor,
	val gridLineMinor: RgbaColor,
	val gridLineOutline: RgbaColor,
	val guideLine: RgbaColor,
	val compassLine: RgbaColor,
	val compassArrow: RgbaColor,
	val compassLabel: RgbaColor,
	val sceneLabel: RgbaColor,
	val entityLabel: RgbaColor,
	val dropZoneFill: RgbaColor,
	val dropZoneEmphasis: RgbaColor,
	val dropZoneText: RgbaColor,
	val dropZoneTextMuted: RgbaColor,
	val selectionOutline: RgbaColor,
	val selectionMarquee: RgbaColor,
	val selectionContrast: RgbaColor,
	val hoveredElement: RgbaColor,
	val hoveredFace: RgbaColor,
	val hoveredVertex: RgbaColor,
	val originMarker: RgbaColor,
	val axisX: RgbaColor,
	val axisY: RgbaColor,
	val axisZ: RgbaColor,
	val attachmentPoint: RgbaColor,
	val attachmentAxisX: RgbaColor,
	val attachmentAxisY: RgbaColor,
	val attachmentAxisZ: RgbaColor,
) {
	companion object {
		/** The light palette matching the Java light-mode background and grid factors. */
		val light: ViewportPalette =
			ViewportPalette(
				gridBackground = RgbaColor(0.92f, 0.92f, 0.93f, 1f),
				gridBlockLine = RgbaColor(0.37f, 0.4f, 0.44f, 1f),
				gridCenterLine = RgbaColor(0.6f, 0.47f, 0.15f, 1f),
				gridSubdivisionLine = RgbaColor(0.59f, 0.6f, 0.62f, 1f),
				gridLineMajor = RgbaColor(0.44f, 0.44f, 0.48f, 1f),
				gridLineMinor = RgbaColor(0.55f, 0.55f, 0.60f, 1f),
				gridLineOutline = RgbaColor(0.33f, 0.33f, 0.36f, 1f),
				guideLine = RgbaColor(0.6875f, 0.6875f, 0.6875f, 1f),
				compassLine = RgbaColor(0.6f, 0.6f, 0.6f, 1f),
				compassArrow = RgbaColor(0.3f, 0.3f, 0.6f, 1f),
				compassLabel = RgbaColor(0.2f, 0.2f, 0.2f, 1f),
				sceneLabel = RgbaColor(0.5f, 0.5f, 0.6f, 1f),
				entityLabel = RgbaColor(0.5f, 0.5f, 0.6f, 1f),
				dropZoneFill = RgbaColor(0.6f, 0.6f, 0.9f, 0.5f),
				dropZoneEmphasis = RgbaColor(0.8f, 0.8f, 1f, 0.85f),
				dropZoneText = RgbaColor(0.3f, 0.3f, 0.3f, 1f),
				dropZoneTextMuted = RgbaColor(0.5f, 0.5f, 0.5f, 1f),
				selectionOutline = RgbaColor(0f, 0f, 0f, 0.5f),
				selectionMarquee = RgbaColor(0.2f, 0.2f, 0.2f, 0.8f),
				selectionContrast = RgbaColor(1f, 1f, 1f, 0.8f),
				hoveredElement = RgbaColor(0.25f, 0.85f, 0.25f, 1f),
				hoveredFace = RgbaColor(0f, 0f, 0f, 0.5f),
				hoveredVertex = RgbaColor(0.25f, 1f, 0.25f, 1f),
				originMarker = RgbaColor(0.25f, 0.25f, 0.25f, 1f),
				axisX = RgbaColor(0.78f, 0.12f, 0.12f, 1f),
				axisY = RgbaColor(0.08f, 0.48f, 0.08f, 1f),
				axisZ = RgbaColor(0.12f, 0.25f, 0.78f, 1f),
				attachmentPoint = RgbaColor(0.25f, 0.85f, 0.25f, 1f),
				attachmentAxisX = RgbaColor(0.8f, 0.4f, 0.4f, 1f),
				attachmentAxisY = RgbaColor(0.4f, 0.8f, 0.4f, 1f),
				attachmentAxisZ = RgbaColor(0.4f, 0.4f, 0.8f, 1f),
			)

		/** The dark palette matching the Java dark-mode background and grid factors. */
		val dark: ViewportPalette =
			ViewportPalette(
				gridBackground = RgbaColor(0.22f, 0.22f, 0.22f, 1f),
				gridBlockLine = RgbaColor(0.66f, 0.69f, 0.74f, 1f),
				gridCenterLine = RgbaColor(0.855f, 0.675f, 0.25f, 1f),
				gridSubdivisionLine = RgbaColor(0.425f, 0.435f, 0.455f, 1f),
				gridLineMajor = RgbaColor(0.66f, 0.66f, 0.72f, 1f),
				gridLineMinor = RgbaColor(0.55f, 0.55f, 0.60f, 1f),
				gridLineOutline = RgbaColor(0.77f, 0.77f, 0.84f, 1f),
				guideLine = RgbaColor(0.458333f, 0.458333f, 0.458333f, 1f),
				compassLine = RgbaColor(0.6f, 0.6f, 0.6f, 1f),
				compassArrow = RgbaColor(0.3f, 0.3f, 0.6f, 1f),
				compassLabel = RgbaColor(1f, 1f, 1f, 1f),
				sceneLabel = RgbaColor(0.5f, 0.5f, 0.6f, 1f),
				entityLabel = RgbaColor(0.5f, 0.5f, 0.6f, 1f),
				dropZoneFill = RgbaColor(0.6f, 0.6f, 0.9f, 0.5f),
				dropZoneEmphasis = RgbaColor(0.8f, 0.8f, 1f, 0.85f),
				dropZoneText = RgbaColor(0.3f, 0.3f, 0.3f, 1f),
				dropZoneTextMuted = RgbaColor(0.5f, 0.5f, 0.5f, 1f),
				selectionOutline = RgbaColor(1f, 1f, 0.5f, 1f),
				selectionMarquee = RgbaColor(1f, 1f, 1f, 0.8f),
				selectionContrast = RgbaColor(0f, 0f, 0f, 0.8f),
				hoveredElement = RgbaColor(0.25f, 0.85f, 0.25f, 1f),
				hoveredFace = RgbaColor(1f, 1f, 0.5f, 1f),
				hoveredVertex = RgbaColor(0.25f, 1f, 0.25f, 1f),
				originMarker = RgbaColor(0.25f, 0.25f, 0.25f, 1f),
				axisX = RgbaColor(1f, 0.36f, 0.36f, 1f),
				axisY = RgbaColor(0.49f, 1f, 0.49f, 1f),
				axisZ = RgbaColor(0.48f, 0.61f, 1f, 1f),
				attachmentPoint = RgbaColor(0.25f, 0.85f, 0.25f, 1f),
				attachmentAxisX = RgbaColor(0.8f, 0.4f, 0.4f, 1f),
				attachmentAxisY = RgbaColor(0.4f, 0.8f, 0.4f, 1f),
				attachmentAxisZ = RgbaColor(0.4f, 0.4f, 0.8f, 1f),
			)
	}
}