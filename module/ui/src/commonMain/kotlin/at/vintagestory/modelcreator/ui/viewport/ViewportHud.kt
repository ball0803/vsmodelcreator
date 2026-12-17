package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/** The maximum width of one HUD chip before its text ellipsizes. */
private val HUD_CHIP_MAX_WIDTH = 260.dp

/** The chip corner radius shared by every viewport overlay badge. */
private val HUD_CHIP_SHAPE = RoundedCornerShape(4.dp)

/**
 * The default English drop band labels pending dedicated UiStrings keys.
 *
 * These labels belong to the Compose overlay so the render layer carries no localized text.
 */
internal val defaultDropTargetLabels: List<String> =
	listOf(
		"Only Load Texture",
		"Load Texture and Apply to Selected Element",
		"Load Texture and Apply to all Elements",
	)

/**
 * Formats the top-left HUD chip label from the selected element and face names.
 *
 * @param String? elementName The selected element name, or null when no element is selected.
 * @param String? faceName The selected face display name, or null when no face is selected.
 * @return String? The chip label, or null when no element is selected.
 */
internal fun selectedObjectChipLabel(elementName: String?, faceName: String?): String? {
	if (elementName.isNullOrBlank()) {
		return null
	}

	return if (faceName.isNullOrBlank()) elementName else "$elementName | $faceName"
}

/**
 * Formats the bottom-left HUD zoom readout.
 *
 * @param Int? zoomPercent The camera zoom percentage, or null when no camera is available.
 * @return String? The zoom label, or null when no camera is available.
 */
internal fun zoomChipLabel(zoomPercent: Int?): String? = zoomPercent?.let { percent -> "$percent%" }

/**
 * The viewport HUD overlay drawn over the rendered frame: the selected object chip at top left, the
 * zoom readout at bottom left, the transient status chip at top center, and the drop band label strips.
 *
 * The overlay contains no pointer handlers, so pointer input falls through to the viewport surface.
 *
 * @param String? selectedObjectLabel The top-left selected element and face label, or null to hide it.
 * @param Int? zoomPercent The bottom-left zoom percentage, or null to hide it.
 * @param String? statusText The top-center transient status text, or null to hide it.
 * @param Boolean dropTargetVisible Whether the three drop band labels are shown.
 * @param Int? activeDropBandIndex The emphasized band index from zero to two, or null when none is active.
 * @param List<String> dropTargetLabels The three localized drop band labels.
 * @param Modifier modifier The layout modifier (the host passes a stack fill).
 */
@Composable
internal fun ViewportHudOverlay(
	selectedObjectLabel: String?,
	zoomPercent: Int?,
	statusText: String?,
	dropTargetVisible: Boolean,
	activeDropBandIndex: Int?,
	dropTargetLabels: List<String>,
	modifier: Modifier = Modifier,
) {
	Box(modifier = modifier.fillMaxSize()) {
		SelectedObjectChip(label = selectedObjectLabel)
		ViewportZoomChip(zoomPercent = zoomPercent)
		ViewportStatusChip(label = statusText)

		if (dropTargetVisible) {
			DropTargetLabelStrips(labels = dropTargetLabels, activeBandIndex = activeDropBandIndex)
		}
	}
}

/**
 * Draws the top-left selected element and face chip.
 *
 * @param String? label The chip label, or null to draw nothing.
 * @param Modifier modifier The layout modifier (the host passes a stack fill).
 */
@Composable
internal fun SelectedObjectChip(label: String?, modifier: Modifier = Modifier) {
	if (label.isNullOrBlank()) {
		return
	}

	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
		BasicText(
			text = label,
			style = typography.labelMedium.copy(color = colors.viewportBadgeText),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier =
				Modifier
					.padding(8.dp)
					.background(colors.viewportBadgeBackground, HUD_CHIP_SHAPE)
					.padding(horizontal = 8.dp, vertical = 3.dp)
					.widthIn(max = HUD_CHIP_MAX_WIDTH),
		)
	}
}

/**
 * Draws the bottom-left zoom percentage chip.
 *
 * @param Int? zoomPercent The zoom percentage, or null to draw nothing.
 * @param Modifier modifier The layout modifier (the host passes a stack fill).
 */
@Composable
internal fun ViewportZoomChip(zoomPercent: Int?, modifier: Modifier = Modifier) {
	val label = zoomChipLabel(zoomPercent)

	if (label == null) {
		return
	}

	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
		BasicText(
			text = label,
			style = typography.labelSmall.copy(color = colors.viewportBadgeText),
			maxLines = 1,
			modifier =
				Modifier
					.padding(8.dp)
					.background(colors.viewportBadgeBackground, HUD_CHIP_SHAPE)
					.padding(horizontal = 8.dp, vertical = 3.dp),
		)
	}
}

/**
 * Draws the top-center transient status chip for active wind preview, treadmill playback, or the
 * current animation frame.
 *
 * @param String? label The status text, or null to draw nothing.
 * @param Modifier modifier The layout modifier (the host passes a stack fill).
 */
@Composable
internal fun ViewportStatusChip(label: String?, modifier: Modifier = Modifier) {
	if (label.isNullOrBlank()) {
		return
	}

	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
		BasicText(
			text = label,
			style = typography.labelMedium.copy(color = colors.viewportBadgeText),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier =
				Modifier
					.padding(top = 8.dp)
					.background(colors.viewportBadgeBackground, HUD_CHIP_SHAPE)
					.padding(horizontal = 8.dp, vertical = 3.dp)
					.widthIn(max = HUD_CHIP_MAX_WIDTH),
		)
	}
}

/**
 * Draws the three drop target label strips centered in their equal-height bands over the GL band fills.
 *
 * @param List<String> labels The three localized band labels in Java order.
 * @param Int? activeBandIndex The band the pointer rests on, or null when none is emphasized.
 * @param Modifier modifier The layout modifier (the host passes a stack fill).
 */
@Composable
internal fun DropTargetLabelStrips(labels: List<String>, activeBandIndex: Int?, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Box(modifier = modifier.fillMaxSize()) {
		Column(modifier = Modifier.fillMaxSize()) {
			for (bandIndex in 0 until 3) {
				Box(
					modifier = Modifier.fillMaxWidth().weight(1f),
					contentAlignment = Alignment.Center,
				) {
					val label = labels.getOrNull(bandIndex)

					if (!label.isNullOrBlank()) {
						val emphasized = activeBandIndex == bandIndex

						BasicText(
							text = label,
							style = typography.labelMedium.copy(color = colors.viewportBadgeText),
							maxLines = 1,
							overflow = TextOverflow.Ellipsis,
							modifier =
								Modifier
									.padding(horizontal = 8.dp)
									.widthIn(max = HUD_CHIP_MAX_WIDTH)
									.background(
										if (emphasized) colors.dropZoneEmphasis else colors.viewportBadgeBackground,
										HUD_CHIP_SHAPE,
									)
									.padding(horizontal = 8.dp, vertical = 3.dp),
						)
					}
				}
			}
		}
	}
}