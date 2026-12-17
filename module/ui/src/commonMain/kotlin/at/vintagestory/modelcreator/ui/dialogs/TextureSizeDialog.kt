package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

/**
 * Edits the fallback pixel scale and the per-texture voxel sizes, validating the multiple-of-eight rule.
 *
 * @param AppState appState The shell state holding the session, settings, and status line.
 * @param Function onDismiss Called when the dialog closes.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun TextureSizeDialog(appState: AppState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
	val session = appState.session
	val document = session.document
	var scaleText by remember { mutableStateOf(appState.settings.value.noTexScale.toString()) }
	var widthText by remember { mutableStateOf(document.textureWidth.toString()) }
	var heightText by remember { mutableStateOf(document.textureHeight.toString()) }
	val codeSizes = remember { mutableStateMapOf<String, Pair<String, String>>() }
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	remember(document) {
		for ((code, size) in document.textureSizes) {
			codeSizes[code.value] = size.width.toInt().toString() to size.height.toInt().toString()
		}

		for (code in document.texturesByCode.keys) {
			if (!codeSizes.containsKey(code.value)) {
				codeSizes[code.value] = document.textureWidth.toString() to document.textureHeight.toString()
			}
		}

		true
	}

	val scrollState = rememberScrollState()

	DialogSurface(title = UiStrings.dialogTextureSizeTitle, onDismiss = onDismiss, modifier = modifier) {
		Text(text = UiStrings.dialogTextureSizeRow1, style = typography.bodyMedium, color = colors.text)
		Text(text = UiStrings.dialogTextureSizeRow2, style = typography.bodySmall, color = colors.textMuted)
		Text(text = UiStrings.dialogTextureSizeRow3, style = typography.bodySmall, color = colors.textMuted)
		TextField(
			value = scaleText,
			onValueChange = { scaleText = it },
			modifier = Modifier.fillMaxWidth(),
		)

		Spacer(Modifier.width(4.dp))

		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
			Column(modifier = Modifier.weight(1f)) {
				Text(text = UiStrings.dialogTextureSizeWidth, style = typography.labelSmall, color = colors.textMuted)
				TextField(
					value = widthText,
					onValueChange = { widthText = it },
					modifier = Modifier.fillMaxWidth(),
				)
			}

			Column(modifier = Modifier.weight(1f)) {
				Text(text = UiStrings.dialogTextureSizeHeight, style = typography.labelSmall, color = colors.textMuted)
				TextField(
					value = heightText,
					onValueChange = { heightText = it },
					modifier = Modifier.fillMaxWidth(),
				)
			}
		}

		Surface(
			modifier = Modifier.fillMaxWidth(),
			color = colors.panelBackground,
			shape = LocalEditorShapes.current.small,
			border = BorderStroke(1.dp, colors.panelBorder),
		) {
			Box(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
				Column(
					modifier = Modifier.fillMaxWidth().verticalScroll(scrollState),
				) {
					for ((code, dimensions) in codeSizes) {
						Row(
							modifier = Modifier.fillMaxWidth(),
							verticalAlignment = Alignment.CenterVertically,
							horizontalArrangement = Arrangement.spacedBy(4.dp),
						) {
							Text(
								text = code,
								style = typography.bodySmall,
								color = colors.text,
								modifier = Modifier.weight(1f),
							)
							TextField(
								value = dimensions.first,
								onValueChange = { value -> codeSizes[code] = value to dimensions.second },
								modifier = Modifier.width(70.dp),
							)
							TextField(
								value = dimensions.second,
								onValueChange = { value -> codeSizes[code] = dimensions.first to value },
								modifier = Modifier.width(70.dp),
							)
						}
					}
				}
				VerticalScrollbarOverlay(scrollState)
			}
		}

		DialogButtonRow {
			Button(label = UiStrings.dialogCancel, onClick = onDismiss, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogSave,
				onClick = {
					val scale = scaleText.trim().toFloatOrNull()
					val width = widthText.trim().toIntOrNull()
					val height = heightText.trim().toIntOrNull()
					val parsedSizes =
						codeSizes.mapValues { entry ->
							entry.value.first.trim().toIntOrNull() to entry.value.second.trim().toIntOrNull()
						}

					if (scale == null || width == null || height == null || parsedSizes.values.any { pair -> pair.first == null || pair.second == null }) {
						appState.reportDialogError(UiStrings.dialogTextureSizeInvalidValues)

						return@Button
					}

					val candidates = listOf(width to height) + parsedSizes.values.map { pair -> pair.first!! to pair.second!! }
					val invalid = candidates.any { pair -> ((scale.toDouble() * pair.first) % 8.0) != 0.0 || ((scale.toDouble() * pair.second) % 8.0) != 0.0 }

					if (invalid) {
						appState.reportDialogError(UiStrings.dialogTextureSizeMultipleOfEight)

						return@Button
					}

					session.setTextureDimensions(width, height)

					for ((code, pair) in parsedSizes) {
						val codeWidth = pair.first ?: width
						val codeHeight = pair.second ?: height
						session.setTextureSize(TextureCode(code), Sized(codeWidth.toDouble(), codeHeight.toDouble()))
					}

					appState.setNoTextureScale(scale)
					onDismiss()
				},
			)
		}
	}
}