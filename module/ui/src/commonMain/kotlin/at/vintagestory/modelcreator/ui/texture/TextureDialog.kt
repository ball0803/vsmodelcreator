package at.vintagestory.modelcreator.ui.texture

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Sized
import at.vintagestory.modelcreator.ui.kit.Surface
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.ThumbnailSlot
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.kit.container.SectionCard
import at.vintagestory.modelcreator.ui.kit.field.TextField
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorShapes
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The texture chooser dialog listing the project's texture codes.
 *
 * @param EditorSession session The editing session holding the texture entries.
 * @param AppState appState The shell state owning the dialog stack.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun TextureDialog(session: EditorSession, appState: AppState, modifier: Modifier = Modifier) {
	val state by session.state.collectAsState()
	val settings by appState.settings.collectAsState()
	val document = state.document
	val selection = state.selection
	val colors = LocalEditorUiColors.current
	var selectedCodeValue by remember { mutableStateOf<TextureCode?>(null) }
	val selectedCode =
		selectedCodeValue?.takeIf { code ->
			document.texturesByCode.containsKey(code) || document.missingTexturesByCode.containsKey(code)
		}
	val selectedEntry = selectedCode?.let { code -> document.texturesByCode[code] }
	val selectedMissingPath = selectedCode?.let { code -> document.missingTexturesByCode[code] }
	var codeDraft by remember(selectedCode) { mutableStateOf(selectedCode?.value ?: "") }
	var errorMessage by remember { mutableStateOf<String?>(null) }
	var defaultWidthText by remember(document.textureWidth) { mutableStateOf(document.textureWidth.toString()) }
	var defaultHeightText by remember(document.textureHeight) { mutableStateOf(document.textureHeight.toString()) }
	val selectedSize = selectedCode?.let { code -> document.textureSizes[code] }
	var selectedWidthText by remember(selectedCode, selectedSize, document.textureWidth) {
		mutableStateOf((selectedSize?.width?.toInt() ?: document.textureWidth).toString())
	}
	var selectedHeightText by remember(selectedCode, selectedSize, document.textureHeight) {
		mutableStateOf((selectedSize?.height?.toInt() ?: document.textureHeight).toString())
	}
	val listScrollState = rememberScrollState()
	val textureCount = document.texturesByCode.size + document.missingTexturesByCode.size
	val canApply =
		selectedEntry != null &&
			selection.selectedElementId != null &&
			selection.selectedFace != null
	val currentError = errorMessage
	var texturesExpanded by remember { mutableStateOf(true) }
	var selectedSizeExpanded by remember { mutableStateOf(true) }
	var defaultSizeExpanded by remember { mutableStateOf(true) }
	val typography = LocalEditorTypography.current

	Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
		SectionCard(
			title = UiStrings.textureChooserTexturesTitle,
			expanded = texturesExpanded,
			onToggle = { texturesExpanded = !texturesExpanded },
		) {
			if (textureCount == 0) {
				Text(
					text = UiStrings.textureChooserNoTextures,
					style = typography.bodySmall,
					color = colors.textMuted,
				)
			} else {
				Surface(
					modifier = Modifier.fillMaxWidth(),
					color = colors.panelBackground,
					shape = LocalEditorShapes.current.small,
					border = BorderStroke(1.dp, colors.panelBorder),
				) {
					Box(modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)) {
						Column(
							modifier = Modifier.fillMaxWidth().verticalScroll(listScrollState),
						) {
							for ((code, entry) in document.texturesByCode) {
								TextureRow(
									code = code.value,
									detail = entry.filePath.ifEmpty { UiStrings.textureNoPath },
									sizeLabel = formatTextureSizeLabel(document.textureSizes[code], document.textureWidth, document.textureHeight),
									selected = selectedCode == code,
									missing = false,
									onClick = {
										selectedCodeValue = code
										errorMessage = null
									},
								)
							}

							if (document.missingTexturesByCode.isNotEmpty()) {
								Text(
									text = UiStrings.textureChooserMissingTitle,
									style = typography.labelSmall,
									color = colors.textMuted,
									modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
								)

								for ((code, missingPath) in document.missingTexturesByCode) {
									TextureRow(
										code = code.value,
										detail = UiStrings.textureMissingPath(missingPath),
										sizeLabel = formatTextureSizeLabel(document.textureSizes[code], document.textureWidth, document.textureHeight),
										selected = selectedCode == code,
										missing = true,
										onClick = {
											selectedCodeValue = code
											errorMessage = null
										},
									)
								}
							}
						}
						VerticalScrollbarOverlay(listScrollState)
					}
				}
			}
		}

		if (selectedCode == null) {
			Text(
				text = UiStrings.textureChooserSelectPrompt,
				style = typography.bodySmall,
				color = colors.textMuted,
			)
		} else {
			val previewPath = selectedEntry?.filePath ?: selectedMissingPath ?: ""

			Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
				TexturePreviewBox(
					filePath = previewPath,
					code = selectedCode.value,
					missing = selectedEntry == null,
					modifier = Modifier.size(84.dp),
				)
				Spacer(Modifier.width(8.dp))
				Column(modifier = Modifier.weight(1f)) {
					Text(
						text = selectedCode.value,
						style = typography.labelLarge,
						color = colors.text,
					)

					if (selectedEntry != null) {
						Text(
							text = selectedEntry.filePath.ifEmpty { UiStrings.textureNoPath },
							style = typography.bodySmall,
							color = colors.textMuted,
						)

						if (selectedEntry.width > 0 && selectedEntry.height > 0) {
							Text(
								text = UiStrings.texturePixelSize(selectedEntry.width, selectedEntry.height),
								style = typography.bodySmall,
								color = colors.textMuted,
							)
						}
					} else {
						Text(
							text = UiStrings.textureMissingPath(selectedMissingPath ?: ""),
							style = typography.bodySmall,
							color = colors.signalBad,
						)
					}
				}
			}

			Text(
				text = UiStrings.textureCodeLabel,
				style = typography.bodySmall,
				color = colors.textMuted,
			)
			TextField(
				value = codeDraft,
				enabled = selectedEntry != null,
				modifier = Modifier.fillMaxWidth(),
				onValueChange = { value ->
					codeDraft = value
					val targetCode = selectedCode

					if (targetCode != null && selectedEntry != null) {
						val newCode = TextureCode(value)

						when {
							value.isEmpty() -> {
								errorMessage = UiStrings.textureCodeEmpty
							}

							newCode == targetCode -> {
								errorMessage = null
							}

							document.texturesByCode.containsKey(newCode) || document.missingTexturesByCode.containsKey(newCode) -> {
								errorMessage = UiStrings.textureCodeInUse
							}

							else -> {
								val renamed = session.updateTextureCode(targetCode, newCode)

								if (renamed) {
									selectedCodeValue = newCode
									errorMessage = null
								} else {
									errorMessage = UiStrings.textureCodeEmpty
								}
							}
						}
					}
				},
			)

			SectionCard(
				title = UiStrings.textureSelectedSizeTitle,
				expanded = selectedSizeExpanded,
				onToggle = { selectedSizeExpanded = !selectedSizeExpanded },
			) {
				TextureSizeFields(
					widthText = selectedWidthText,
					heightText = selectedHeightText,
					onWidthChange = { value -> selectedWidthText = value },
					onHeightChange = { value -> selectedHeightText = value },
				)
				Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
					Button(
						label = UiStrings.textureApplySelectedSize,
						onClick = {
							when (val validation = validateTextureSizeInput(selectedWidthText, selectedHeightText, settings.noTexScale.toDouble())) {
								is TextureSizeValidation.Valid -> {
									// document: document field textureSizes
									session.setTextureSize(
										selectedCode,
										Sized(validation.width.toDouble(), validation.height.toDouble()),
									)
									errorMessage = null
								}

								TextureSizeValidation.InvalidValues -> {
									errorMessage = UiStrings.dialogTextureSizeInvalidValues
									appState.reportDialogError(UiStrings.dialogTextureSizeInvalidValues)
								}

								TextureSizeValidation.InvalidMultipleOfEight -> {
									errorMessage = UiStrings.dialogTextureSizeMultipleOfEight
									appState.reportDialogError(UiStrings.dialogTextureSizeMultipleOfEight)
								}
							}
						},
					)
				}
			}
		}

		SectionCard(
			title = UiStrings.textureDefaultSizeTitle,
			expanded = defaultSizeExpanded,
			onToggle = { defaultSizeExpanded = !defaultSizeExpanded },
		) {
			TextureSizeFields(
				widthText = defaultWidthText,
				heightText = defaultHeightText,
				onWidthChange = { value -> defaultWidthText = value },
				onHeightChange = { value -> defaultHeightText = value },
			)
			Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
				Button(
					label = UiStrings.textureApplyDefaultSize,
					onClick = {
						when (val validation = validateTextureSizeInput(defaultWidthText, defaultHeightText, settings.noTexScale.toDouble())) {
							is TextureSizeValidation.Valid -> {
								// document: document fields textureWidth and textureHeight
								session.setTextureDimensions(validation.width, validation.height)
								errorMessage = null
							}

							TextureSizeValidation.InvalidValues -> {
								errorMessage = UiStrings.dialogTextureSizeInvalidValues
								appState.reportDialogError(UiStrings.dialogTextureSizeInvalidValues)
							}

							TextureSizeValidation.InvalidMultipleOfEight -> {
								errorMessage = UiStrings.dialogTextureSizeMultipleOfEight
								appState.reportDialogError(UiStrings.dialogTextureSizeMultipleOfEight)
							}
						}
					},
				)
			}
		}

		if (currentError != null) {
			Text(
				text = currentError,
				style = typography.bodySmall,
				color = colors.signalBad,
			)
		}

		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
			Button(
				label = UiStrings.textureImportLabel,
				primary = false,
				onClick = {
					if (!appState.filePicker.isAvailable) {
						errorMessage = UiStrings.statusNoFilePicker
						appState.reportDialogError(UiStrings.statusNoFilePicker)
					} else {
						appState.filePicker.pickOpenFile(UiStrings.textureImportTitle, listOf("png")) { path ->
							if (path != null) {
								when (
									val outcome =
										importTextureFile(
											session = session,
											fileSystem = appState.fileSystem,
											filePath = path,
											textureBasePath = appState.settings.value.texturePath,
											noTextureScale = appState.settings.value.noTexScale.toInt().coerceAtLeast(1),
											projectType = "normal",
										)
								) {
									is TextureImportOutcome.Imported -> {
										selectedCodeValue = outcome.code
										errorMessage = null
										appState.reloadTextures()
									}

									is TextureImportOutcome.Failed -> {
										errorMessage = outcome.message
										appState.reportDialogError(outcome.message)
									}
								}
							}
						}
					}
				},
			)
			Spacer(Modifier.width(4.dp))
			Button(
				label = UiStrings.dialogApply,
				enabled = canApply,
				onClick = {
					val elementId = selection.selectedElementId
					val faceSide = selection.selectedFace
					val code = selectedCode

					if (elementId != null && faceSide != null && code != null && document.texturesByCode.containsKey(code)) {
						// document: element face field textureCode
						session.updateElement(elementId) { element ->
							val face = element.faces.getValue(faceSide)

							element.copy(faces = element.faces + (faceSide to face.copy(textureCode = code)))
						}
						appState.dismissDialog()
					}
				},
			)
		}
	}
}

/**
 * Draws the width and height fields shared by the selected and default texture size editors.
 *
 * @param String widthText The width field text.
 * @param String heightText The height field text.
 * @param Function onWidthChange Called with edited width text.
 * @param Function onHeightChange Called with edited height text.
 */
@Composable
private fun TextureSizeFields(
	widthText: String,
	heightText: String,
	onWidthChange: (String) -> Unit,
	onHeightChange: (String) -> Unit,
) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = UiStrings.dialogTextureSizeWidth,
				style = typography.labelSmall,
				color = colors.textMuted,
			)
			TextField(
				value = widthText,
				onValueChange = onWidthChange,
				modifier = Modifier.fillMaxWidth(),
			)
		}
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = UiStrings.dialogTextureSizeHeight,
				style = typography.labelSmall,
				color = colors.textMuted,
			)
			TextField(
				value = heightText,
				onValueChange = onHeightChange,
				modifier = Modifier.fillMaxWidth(),
			)
		}
	}
}

/**
 * Formats the voxel size of one texture, falling back to the document's default dimensions.
 *
 * @param Sized? size The per-texture voxel size, or null for the document default.
 * @param Int defaultWidth The document default width in voxels.
 * @param Int defaultHeight The document default height in voxels.
 * @return String The formatted voxel size.
 */
private fun formatTextureSizeLabel(size: Sized?, defaultWidth: Int, defaultHeight: Int): String {
	val width = size?.width?.toInt() ?: defaultWidth
	val height = size?.height?.toInt() ?: defaultHeight

	return UiStrings.textureVoxelSize(width, height)
}

/**
 * Draws one selectable texture row in the chooser list.
 *
 * @param String code The texture code shown as the row title.
 * @param String detail The path or missing-path detail line.
 * @param String sizeLabel The formatted voxel size label.
 * @param Boolean selected Whether the row is selected.
 * @param Boolean missing Whether the texture is missing on disk.
 * @param Function onClick Called when the row is clicked.
 * @param Modifier modifier The modifier applied to the row.
 */
@Composable
private fun TextureRow(
	code: String,
	detail: String,
	sizeLabel: String,
	selected: Boolean,
	missing: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = LocalEditorUiColors.current
	val interaction = remember { MutableInteractionSource() }
	val hovered by interaction.collectIsHoveredAsState()
	val background =
		when {
			selected -> {
				colors.selection
			}

			hovered -> {
				colors.rowHover
			}

			else -> {
				Color.Transparent
			}
		}
	val titleColor =
		when {
			missing -> {
				colors.signalBad
			}

			selected -> {
				colors.selectionText
			}

			else -> {
				colors.text
			}
		}
	val detailColor = if (selected && !missing) colors.selectionText else colors.textMuted

	Row(
		modifier =
			modifier
				.fillMaxWidth()
				.background(background)
				.hoverable(interaction)
				.focusProperties { canFocus = false }
				.clickable(interactionSource = interaction, indication = null, onClick = onClick)
				.padding(horizontal = 6.dp, vertical = 3.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = code,
				style = LocalEditorTypography.current.labelMedium,
				color = titleColor,
			)
			Text(
				text = detail,
				style = LocalEditorTypography.current.labelSmall,
				color = detailColor,
			)
		}
		Text(
			text = sizeLabel,
			style = LocalEditorTypography.current.labelSmall,
			color = detailColor,
		)
	}
}

/**
 * Draws a texture preview or a placeholder when the image cannot be decoded or is missing.
 *
 * @param String filePath The texture file path to decode.
 * @param String code The accessible label of the preview.
 * @param Boolean missing Whether the texture is known to be missing on disk.
 * @param Modifier modifier The modifier applied to the preview box.
 */
@Composable
private fun TexturePreviewBox(
	filePath: String,
	code: String,
	missing: Boolean,
	modifier: Modifier = Modifier,
) {
	var bitmap by remember(filePath, missing) { mutableStateOf<ImageBitmap?>(null) }
	var loaded by remember(filePath, missing) { mutableStateOf(false) }

	LaunchedEffect(filePath, missing) {
		if (missing || filePath.isEmpty()) {
			bitmap = null
			loaded = true
		} else {
			val preview = withContext(Dispatchers.Default) { loadTexturePreviewBitmap(filePath) }

			bitmap = preview
			loaded = true
		}
	}

	val colors = LocalEditorUiColors.current
	val shapes = LocalEditorShapes.current
	val preview = bitmap

	Box(
		modifier =
			modifier
				.clip(shapes.small)
				.background(colors.controlBackground)
				.border(1.dp, colors.panelBorder, shapes.small)
				.semantics { this.contentDescription = code }
				.padding(2.dp),
		contentAlignment = Alignment.Center,
	) {
		if (preview != null) {
			ThumbnailSlot(thumbnail = preview, size = 80.dp)
		} else if (loaded) {
			Text(
				text = if (missing) UiStrings.textureMissingLabel else UiStrings.texturePreviewUnavailable,
				style = LocalEditorTypography.current.labelSmall,
				color = if (missing) colors.signalBad else colors.textMuted,
				modifier = Modifier.padding(2.dp),
			)
		}
	}
}