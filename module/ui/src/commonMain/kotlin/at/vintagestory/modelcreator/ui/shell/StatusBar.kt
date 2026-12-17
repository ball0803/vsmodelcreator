package at.vintagestory.modelcreator.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorState
import at.vintagestory.modelcreator.ui.kit.ProgressBar
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.l10n.UiText
import at.vintagestory.modelcreator.ui.l10n.resolve
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlinx.coroutines.delay

/** The fixed height of the bottom status strip. */
private val STATUS_BAR_HEIGHT = 24.dp

/** How long a transient status notice stays visible before it auto-dismisses. */
private const val NOTICE_VISIBLE_MS = 4000L

/** Separates the inline entries within the right zone. */
private const val STAT_SEPARATOR = " | "

/**
 * The bottom status strip: a hairline over a thin header-colored row with the transient status or
 * context hint on the left, the notice progress in the middle, and the selection, model totals, and
 * current frame on the right.  The status notice clears itself after four seconds.
 *
 * @param AppState appState The shell state supplying status, selection, and document flows.
 * @param Modifier modifier The modifier applied to the status bar.
 * @param Float? progress The running operation's progress fraction, or null when no bar shows.
 */
@Composable
fun StatusBar(appState: AppState, modifier: Modifier = Modifier, progress: Float? = null) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val status by appState.status.collectAsState()
	val editorState by appState.editorState.collectAsState()
	val selectedNotice = status

	LaunchedEffect(selectedNotice) {
		if (selectedNotice == null) {
			return@LaunchedEffect
		}

		delay(NOTICE_VISIBLE_MS)

		if (appState.status.value == selectedNotice) {
			appState.clearStatus()
		}
	}

	Column(modifier = modifier) {
		Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
		Row(
			modifier =
				Modifier
					.fillMaxWidth()
					.height(STATUS_BAR_HEIGHT)
					.background(colors.headerBackground)
					.padding(horizontal = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
				val notice = selectedNotice

				if (notice != null) {
					Text(
						text = notice.text,
						style = typography.labelMedium,
						color = if (notice.isError) colors.signalBad else colors.text,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
				} else {
					Text(
						text = UiText.Catalog("status.contextHint").resolve(),
						style = typography.labelMedium,
						color = colors.textMuted,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
				}
			}
			Box(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
				if (progress != null) {
					ProgressBar(
						fraction = progress,
						modifier = Modifier.width(120.dp).height(4.dp),
					)
				}
			}
			SelectionStatsZone(editorState)
		}
	}
}

/**
 * Draws the right zone: the selected element and face, the element and triangle totals, and the
 * current animation frame.
 *
 * @param EditorState editorState The editor snapshot to read selection and document totals from.
 */
@Composable
private fun SelectionStatsZone(editorState: EditorState) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current
	val document = editorState.document
	val selection = editorState.selection
	val selectedElement = selection.selectedElementId?.let { elementId -> document.findElement(elementId) }
	val selectedFace = selection.selectedFace
	val selectionText =
		when {
			selectedElement == null -> {
				UiText.Catalog("status.noSelection").resolve()
			}

			selectedFace != null -> {
				UiText.Catalog("status.selectedElementFace", listOf(selectedElement.name.value, selectedFace.displayName)).resolve()
			}

			else -> {
				UiText.Catalog("status.selectedElement", listOf(selectedElement.name.value)).resolve()
			}
		}
	val animation = selection.selectedAnimationId?.let { animationId -> document.findAnimation(animationId) }
	val frameText =
		if (animation != null) {
			UiText.Catalog("status.frameOf", listOf(selection.currentFrame.toString(), animation.quantityFrames.toString())).resolve()
		} else {
			UiText.Catalog("status.frame", listOf(selection.currentFrame.toString())).resolve()
		}
	val isSelectionEmpty = selectedElement == null

	Row(verticalAlignment = Alignment.CenterVertically) {
		Text(
			text = selectionText,
			style = typography.bodySmall,
			color = if (isSelectionEmpty) colors.textMuted else colors.text,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		Text(text = STAT_SEPARATOR, style = typography.bodySmall, color = colors.textMuted)
		Text(
			text = UiText.Catalog("status.elements", listOf(document.totalQuantityElements().toString())).resolve(),
			style = typography.bodySmall,
			color = colors.text,
		)
		Text(text = STAT_SEPARATOR, style = typography.bodySmall, color = colors.textMuted)
		Text(
			text = UiText.Catalog("status.triangles", listOf(document.countTriangles().toString())).resolve(),
			style = typography.bodySmall,
			color = colors.text,
		)
		Text(text = STAT_SEPARATOR, style = typography.bodySmall, color = colors.textMuted)
		Text(
			text = frameText,
			style = typography.bodySmall,
			color = colors.text,
		)
		Spacer(modifier = Modifier.width(4.dp))
	}
}