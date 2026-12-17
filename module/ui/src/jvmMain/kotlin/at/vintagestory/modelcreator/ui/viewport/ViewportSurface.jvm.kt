@file:OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)

package at.vintagestory.modelcreator.ui.viewport

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import at.vintagestory.modelcreator.edit.AxisRotation
import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.edit.TransformAxis
import at.vintagestory.modelcreator.edit.calculateAllFrames
import at.vintagestory.modelcreator.edit.updateUV
import at.vintagestory.modelcreator.edit.withTextureCode
import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.render.AttachmentPointSelection
import at.vintagestory.modelcreator.render.Camera
import at.vintagestory.modelcreator.render.FrameProducer
import at.vintagestory.modelcreator.render.HoveredVertexSelection
import at.vintagestory.modelcreator.render.ModelMesh
import at.vintagestory.modelcreator.render.ModelMeshBuildOptions
import at.vintagestory.modelcreator.render.ModelMeshBuilder
import at.vintagestory.modelcreator.render.PickHit
import at.vintagestory.modelcreator.render.Picking
import at.vintagestory.modelcreator.render.RenderFrame
import at.vintagestory.modelcreator.render.RenderServiceOutcome
import at.vintagestory.modelcreator.render.RenderThreadService
import at.vintagestory.modelcreator.render.SceneTexture
import at.vintagestory.modelcreator.render.ScreenPoint
import at.vintagestory.modelcreator.render.StbTextureLoader
import at.vintagestory.modelcreator.render.TextureVoxelSize
import at.vintagestory.modelcreator.render.Vec3
import at.vintagestory.modelcreator.render.ViewportDisplayOptions
import at.vintagestory.modelcreator.render.ViewportFurniture
import at.vintagestory.modelcreator.render.ViewportPalette
import at.vintagestory.modelcreator.render.ViewportRenderer
import at.vintagestory.modelcreator.render.ViewportScene
import at.vintagestory.modelcreator.render.applyZoomRegion
import at.vintagestory.modelcreator.render.orientationGizmoHandles
import at.vintagestory.modelcreator.render.snapToAxisView
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.ui.kit.AtPointPositionProvider
import at.vintagestory.modelcreator.ui.kit.menu.Menu
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.shell.ViewportController
import at.vintagestory.modelcreator.ui.shell.ViewportFrame
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.texture.TextureImportOutcome
import at.vintagestory.modelcreator.ui.texture.importTextureFile
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors
import at.vintagestory.modelcreator.ui.widgets.EditorText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.datatransfer.DataFlavor
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.graphics.toComposeImageBitmap as skiaToComposeImageBitmap
import androidx.compose.ui.input.key.isAltPressed as isKeyAltPressed
import androidx.compose.ui.input.key.isCtrlPressed as isKeyCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed as isKeyMetaPressed
import androidx.compose.ui.input.key.isShiftPressed as isKeyShiftPressed

/**
 * The jvmMain actual viewport surface that hosts the LWJGL renderer and presents its frames as a Compose bitmap.
 *
 * @param AppState appState The shell state holding the session and viewport controller registration.
 * @param Modifier modifier The modifier applied to the viewport surface.
 */
@Composable
actual fun ViewportSurface(appState: AppState, modifier: Modifier) {
	val renderOutcome = remember { MutableStateFlow<RenderServiceOutcome?>(null) }
	val renderService =
		remember {
			RenderThreadService(
				createProducer = { ViewportRenderer.createGlOrNull() },
				onOutcome = { outcome -> renderOutcome.value = outcome },
			)
		}

	DisposableEffect(renderService) {
		onDispose {
			renderService.close()
		}
	}

	ViewportSurfaceHost(
		renderService = renderService,
		renderOutcome = renderOutcome,
		appState = appState,
		modifier = modifier,
	)
}

/**
 * The injectable viewport surface that renders through a supplied [FrameProducer].
 *
 * @param FrameProducer? frameProducer The frame producer, or null to draw the unavailable placeholder.
 * @param AppState appState The shell state holding the session, settings, and controller registration.
 * @param Modifier modifier The modifier applied to the viewport surface.
 */
@Composable
fun ViewportSurface(
	frameProducer: FrameProducer?,
	appState: AppState,
	modifier: Modifier = Modifier,
) {
	val renderOutcome = remember { MutableStateFlow<RenderServiceOutcome?>(null) }
	val renderService =
		remember(frameProducer) {
			frameProducer?.let { producer ->
				RenderThreadService(
					createProducer = { producer },
					onOutcome = { outcome -> renderOutcome.value = outcome },
				)
			}
		}

	DisposableEffect(renderService) {
		onDispose {
			renderService?.close()
		}
	}

	ViewportSurfaceHost(
		renderService = renderService,
		renderOutcome = renderOutcome,
		appState = appState,
		modifier = modifier,
	)
}

/**
 * The shared viewport surface body that consumes the background render service outcome and wires the
 * Compose overlays and pointer interactions.
 *
 * @param RenderThreadService? renderService The background render service, or null when no renderer is available.
 * @param StateFlow<RenderServiceOutcome?> renderOutcome The flow carrying frames and failures published by the render thread.
 * @param AppState appState The shell state holding the session, settings, and controller registration.
 * @param Modifier modifier The modifier applied to the viewport surface.
 */
@Composable
private fun ViewportSurfaceHost(
	renderService: RenderThreadService?,
	renderOutcome: StateFlow<RenderServiceOutcome?>,
	appState: AppState,
	modifier: Modifier,
) {
	val state by appState.session.state.collectAsState()
	val settings by appState.settings.collectAsState()
	val textureRevision by appState.textureRevision.collectAsState()
	val backdrop by appState.backdrop.collectAsState()
	val mountBackdrop by appState.mountBackdrop.collectAsState()
	val mountPlayback by appState.mountBackdropPlayback.collectAsState()
	val rightTab by appState.rightTab.collectAsState()
	val hoveredFaceVertex by appState.hoveredFaceVertex.collectAsState()
	val windPreviewMode by appState.windPreviewMode.collectAsState()
	val transparent by appState.transparent.collectAsState()
	val treadmillEnabled by appState.treadmillEnabled.collectAsState()
	val treadmillSpeed by appState.treadmillSpeed.collectAsState()
	val latestOutcome by renderOutcome.collectAsState()
	val uiColors = LocalEditorUiColors.current
	val overlayColors = rememberViewportOverlayColors()
	val palette = remember(uiColors, overlayColors) { viewportPaletteFrom(uiColors, overlayColors) }
	val controller = remember(renderService) { renderService?.let { service -> RenderViewportController(appState, service) } }
	val toolState = remember { ViewportToolState() }

	if (controller != null) {
		controller.palette = palette
	}

	val focusRequester = remember { FocusRequester() }
	val spaceHeldState = remember { mutableStateOf(false) }
	val contextMenuAnchorState = remember { mutableStateOf<IntOffset?>(null) }
	val navDragState = remember { ViewportNavigationDragState() }
	val hoveredNavigationHandleState = remember { mutableStateOf<String?>(null) }
	val zoomRegionArmedState = remember { mutableStateOf(false) }
	val zoomRegionCursorState = remember { mutableStateOf<ScreenPosition?>(null) }
	val zoomRegionStartState = remember { mutableStateOf<ScreenPosition?>(null) }
	val zoomRegionCurrentState = remember { mutableStateOf<ScreenPosition?>(null) }
	val boxSelectStartState = remember { mutableStateOf<ScreenPosition?>(null) }
	val boxSelectCurrentState = remember { mutableStateOf<ScreenPosition?>(null) }
	val density = LocalDensity.current
	val navRadiusPx = with(density) { NAVIGATION_GIZMO_RADIUS.toPx() }.toDouble()
	val navMarginPx = with(density) { NAVIGATION_CLUSTER_MARGIN.toPx() }.toDouble()
	var hadContextMenu by remember { mutableStateOf(false) }
	var viewportSize by remember { mutableStateOf(IntSize.Zero) }
	var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
	var renderFailed by remember { mutableStateOf(false) }
	var cameraVersion by remember { mutableStateOf(0) }
	var dropVersion by remember { mutableStateOf(0) }
	var treadmillAccumulator by remember { mutableStateOf(0.0) }
	var windAnimationTick by remember { mutableStateOf(0L) }

	LaunchedEffect(latestOutcome) {
		when (val outcome = latestOutcome) {
			is RenderServiceOutcome.Frame -> {
				bitmap = outcome.frame.toSkiaComposeBitmap()
				renderFailed = false
			}

			is RenderServiceOutcome.Failure -> {
				renderFailed = true
			}

			null -> {}
		}
	}

	LaunchedEffect(contextMenuAnchorState.value) {
		if (contextMenuAnchorState.value != null) {
			hadContextMenu = true
		} else if (hadContextMenu) {
			hadContextMenu = false
			focusRequester.requestFocus()
		}
	}

	DisposableEffect(controller) {
		appState.viewportController = controller

		onDispose {
			if (appState.viewportController === controller) {
				appState.viewportController = null
			}
		}
	}

	val playing = state.selection.playAnimation

	LaunchedEffect(playing) {
		while (playing) {
			delay(33.milliseconds)
			appState.nextFrame()
		}
	}

	LaunchedEffect(windPreviewMode) {
		if (windPreviewMode == 0) {
			return@LaunchedEffect
		}

		while (isActive) {
			withFrameNanos { }
			windAnimationTick += 1
		}
	}

	LaunchedEffect(treadmillEnabled, treadmillSpeed) {
		if (!treadmillEnabled) {
			return@LaunchedEffect
		}

		var previousFrameNanos = 0L

		while (isActive) {
			withFrameNanos { frameNanos ->
				if (previousFrameNanos != 0L) {
					val elapsedSeconds = (frameNanos - previousFrameNanos) / 1_000_000_000.0
					treadmillAccumulator =
						ViewportFurniture.advanceTreadmillByTime(
							accumulator = treadmillAccumulator,
							speed = treadmillSpeed.toDouble(),
							elapsedSeconds = elapsedSeconds,
						)
				}

				previousFrameNanos = frameNanos
			}
		}
	}

	LaunchedEffect(
		controller,
		state.document,
		state.selection,
		state.view,
		settings,
		palette,
		textureRevision,
		backdrop,
		mountBackdrop,
		mountPlayback,
		rightTab,
		hoveredFaceVertex,
		windPreviewMode,
		windAnimationTick,
		transparent,
		treadmillEnabled,
		treadmillSpeed,
		treadmillAccumulator,
		viewportSize,
		cameraVersion,
		dropVersion,
	) {
		if (controller != null && viewportSize.width > 0 && viewportSize.height > 0) {
			val submitted =
				runCatching {
					controller.updateSize(viewportSize.width, viewportSize.height)
					controller.treadmillAccumulator = treadmillAccumulator
					controller.submitRender(viewportSize.width, viewportSize.height)
				}

			if (submitted.isFailure) {
				renderFailed = true
			}
		}
	}

	val dropTarget =
		remember(controller, appState) {
			object : DragAndDropTarget {
				override fun onStarted(event: DragAndDropEvent) {
					updateDropLocation()
				}

				override fun onEntered(event: DragAndDropEvent) {
					updateDropLocation()
				}

				override fun onMoved(event: DragAndDropEvent) {
					updateDropLocation()
				}

				override fun onExited(event: DragAndDropEvent) {
					clearDropLocation()
				}

				override fun onEnded(event: DragAndDropEvent) {
					clearDropLocation()
				}

				override fun onDrop(event: DragAndDropEvent): Boolean {
					clearDropLocation()
					val transferable = event.awtTransferable

					if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
						return false
					}

					val files =
						try {
							(transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>)?.filterIsInstance<File>().orEmpty()
						} catch (_: Exception) {
							emptyList()
						}

					val firstFile = files.firstOrNull() ?: return false

					if (firstFile.extension.equals("json", ignoreCase = true)) {
						appState.openDocumentFromPath(firstFile.absolutePath)
					} else if (firstFile.extension.equals("png", ignoreCase = true)) {
						when (
							val outcome =
								importTextureFile(
									session = appState.session,
									fileSystem = appState.fileSystem,
									filePath = firstFile.absolutePath,
									textureBasePath = appState.settings.value.texturePath,
									noTextureScale = appState.settings.value.noTexScale.toInt().coerceAtLeast(1),
									projectType = "normal",
								)
						) {
							is TextureImportOutcome.Imported -> {
								// The Compose desktop drag event exposes no public pointer coordinate, so the drop
								// overlay is centered in the middle band, which applies the texture to the selected
								// element like the Java middle band did.
								val selectedElementId = appState.session.selection.selectedElementId

								if (selectedElementId != null) {
									// document: element face field textureCode
									appState.session.updateElement(selectedElementId) { element ->
										element.withTextureCode(outcome.code, true)
									}
								}

								appState.reloadTextures()
							}

							is TextureImportOutcome.Failed -> {
								appState.setStatus(outcome.message, true)
							}
						}
					} else {
						appState.notifyOperationNotAvailable()
					}

					return true
				}

				/**
				 * Marks the viewport as the active drag hover target and refreshes the drop overlay.
				 */
				private fun updateDropLocation() {
					controller?.setDropHover(true)
					dropVersion += 1
				}

				/**
				 * Clears the drag hover target and refreshes the drop overlay.
				 */
				private fun clearDropLocation() {
					controller?.setDropHover(false)
					dropVersion += 1
				}
			}
		}

	val dropLocation = controller?.dropLocation
	val dropBands =
		if (dropLocation != null && viewportSize.width > 0 && viewportSize.height > 0) {
			ViewportFurniture.dropTargetBands(viewportSize.width, viewportSize.height, dropLocation, palette)
		} else {
			emptyList()
		}
	val activeDropBandIndex = dropBands.firstOrNull { band -> band.emphasized }?.index
	val selectedElement = state.selection.selectedElementId?.let { elementId -> state.document.findElement(elementId) }
	val selectedLabel =
		selectedObjectChipLabel(
			elementName = selectedElement?.name?.value,
			faceName = state.selection.selectedFace?.displayName,
		)
	val zoomPercent = remember(controller, cameraVersion) { controller?.zoomPercent }
	val selectedAnimation = state.selection.selectedAnimationId?.let { animationId -> state.document.findAnimation(animationId) }
	val statusParts =
		buildList {
			when (windPreviewMode) {
				1 -> {
					add("${UiStrings.menuWindPreview}: ${UiStrings.menuWindSelected}")
				}

				2 -> {
					add("${UiStrings.menuWindPreview}: ${UiStrings.menuWindAll}")
				}
			}

			if (treadmillEnabled) {
				add(UiStrings.keyframesTreadmill)
			}

			if (selectedAnimation != null) {
				add(UiStrings.keyframesFrameIndicator(state.selection.currentFrame, selectedAnimation.quantityFrames))
			}
		}
	val statusText = if (statusParts.isEmpty()) null else statusParts.joinToString("  ")
	val gizmoOverlayModel =
		if (controller != null) {
			buildViewportGizmoOverlayModel(
				appState = appState,
				camera = controller.camera,
				viewportWidth = viewportSize.width,
				viewportHeight = viewportSize.height,
				toolState = toolState,
			)
		} else {
			null
		}
	val transformStatusLabel = viewportGestureStatusLabel(toolState)
	val statusChipLabel =
		transformStatusLabel ?: if (zoomRegionArmedState.value || navDragState.zoomDragActive) {
			ViewportToolStrings.hintZoomRegion
		} else {
			null
		}
	val navigationCenter = navigationGizmoCenter(viewportSize, navRadiusPx, navMarginPx)
	val orientationHandles =
		remember(controller, cameraVersion, navRadiusPx, viewportSize.width, viewportSize.height) {
			if (controller != null && viewportSize.width > 0 && viewportSize.height > 0) {
				controller.camera.orientationGizmoHandles(navRadiusPx)
			} else {
				emptyList()
			}
		}
	val navigationHandles = remember(orientationHandles) { navigationHandleVisuals(orientationHandles) }
	val contextMenuItems =
		viewportContextMenuItems(
			appState = appState,
			toolState = toolState,
			editorState = state,
			settings = settings,
			onResetView = {
				controller?.resetCamera()
				cameraVersion += 1
			},
		)

	Box(
		modifier =
			modifier
				.background(uiColors.viewportGridBackground)
				.onSizeChanged { newSize -> viewportSize = newSize }
				.focusRequester(focusRequester)
				.onFocusChanged { focusState ->
					if (!focusState.isFocused) {
						spaceHeldState.value = false
					}
				}
				.onKeyEvent { event ->
					if (controller == null) {
						return@onKeyEvent false
					}

					if (event.key == Key.Spacebar) {
						if (event.type == KeyEventType.KeyDown || event.type == KeyEventType.KeyUp) {
							spaceHeldState.value = event.type == KeyEventType.KeyDown

							return@onKeyEvent true
						}

						return@onKeyEvent false
					}

					val activeGesture = toolState.gesture.active

					if (activeGesture != null) {
						when (event.key) {
							Key.ShiftLeft, Key.ShiftRight -> {
								toolState.fineModifier = event.isKeyShiftPressed

								if (event.type == KeyEventType.KeyDown || event.type == KeyEventType.KeyUp) {
									driveViewportTransformGesture(
										appState = appState,
										camera = controller.camera,
										viewportWidth = viewportSize.width,
										viewportHeight = viewportSize.height,
										toolState = toolState,
										pointer = activeGesture.currentPointer,
										fine = toolState.fineModifier,
										snap = toolState.snapModifier,
									)
								}

								return@onKeyEvent true
							}

							Key.CtrlLeft, Key.CtrlRight -> {
								toolState.snapModifier = event.isKeyCtrlPressed

								if (event.type == KeyEventType.KeyDown || event.type == KeyEventType.KeyUp) {
									driveViewportTransformGesture(
										appState = appState,
										camera = controller.camera,
										viewportWidth = viewportSize.width,
										viewportHeight = viewportSize.height,
										toolState = toolState,
										pointer = activeGesture.currentPointer,
										fine = toolState.fineModifier,
										snap = toolState.snapModifier,
									)
								}

								return@onKeyEvent true
							}

							else -> {}
						}

						if (event.type != KeyEventType.KeyDown) {
							return@onKeyEvent false
						}

						when (event.key) {
							Key.Escape -> {
								cancelViewportTransformGesture(appState, toolState)

								true
							}

							Key.Enter, Key.NumPadEnter -> {
								confirmViewportTransformGesture(appState, toolState)

								true
							}

							Key.X -> {
								toggleViewportTransformAxis(appState, controller.camera, viewportSize.width, viewportSize.height, toolState, GizmoAxis.X)

								true
							}

							Key.Y -> {
								toggleViewportTransformAxis(appState, controller.camera, viewportSize.width, viewportSize.height, toolState, GizmoAxis.Y)

								true
							}

							Key.Z -> {
								toggleViewportTransformAxis(appState, controller.camera, viewportSize.width, viewportSize.height, toolState, GizmoAxis.Z)

								true
							}

							Key.Plus, Key.Equals, Key.NumPadAdd, Key.NumPadEquals -> {
								controller.camera.zoomByKeyStep(1)
								cameraVersion += 1

								true
							}

							Key.Minus, Key.NumPadSubtract -> {
								controller.camera.zoomByKeyStep(-1)
								cameraVersion += 1

								true
							}

							else -> {
								false
							}
						}
					} else {
						if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
							val navigationCancelled = navDragState.cancelNavigationDrag(controller.camera)

							if (navigationCancelled) {
								cameraVersion += 1
							}

							val zoomCancelled = zoomRegionArmedState.value || navDragState.zoomDragActive

							if (zoomCancelled) {
								navDragState.clearZoomDrag()
								zoomRegionArmedState.value = false
								zoomRegionCursorState.value = null
								zoomRegionStartState.value = null
								zoomRegionCurrentState.value = null
							}

							val boxCancelled = navDragState.boxDragActive

							if (boxCancelled) {
								navDragState.clearBoxDrag()
								boxSelectStartState.value = null
								boxSelectCurrentState.value = null
							}

							if (navigationCancelled || zoomCancelled || boxCancelled) {
								return@onKeyEvent true
							}

							if (toolState.activeTool == ViewportTool.Hand) {
								toolState.selectTool(ViewportTool.Select)

								return@onKeyEvent true
							}

							return@onKeyEvent false
						}

						if (
							event.type != KeyEventType.KeyDown ||
							event.isKeyCtrlPressed ||
							event.isKeyAltPressed ||
							event.isKeyMetaPressed
						) {
							return@onKeyEvent false
						}

						when (event.key) {
							Key.Plus, Key.Equals, Key.NumPadAdd, Key.NumPadEquals -> {
								controller.camera.zoomByKeyStep(1)
								cameraVersion += 1

								true
							}

							Key.Minus, Key.NumPadSubtract -> {
								controller.camera.zoomByKeyStep(-1)
								cameraVersion += 1

								true
							}

							Key.NumPad4 -> {
								if (event.isKeyShiftPressed) {
									controller.camera.rollBySteps(-1)
									cameraVersion += 1

									true
								} else {
									false
								}
							}

							Key.NumPad6 -> {
								if (event.isKeyShiftPressed) {
									controller.camera.rollBySteps(1)
									cameraVersion += 1

									true
								} else {
									false
								}
							}

							Key.B -> {
								if (event.isKeyShiftPressed) {
									navDragState.clearBoxDrag()
									boxSelectStartState.value = null
									boxSelectCurrentState.value = null
									zoomRegionArmedState.value = true
									zoomRegionCursorState.value = toolState.lastPointer
									zoomRegionStartState.value = null
									zoomRegionCurrentState.value = null

									true
								} else {
									false
								}
							}

							Key.H -> {
								if (event.isKeyShiftPressed || spaceHeldState.value) {
									false
								} else {
									toolState.selectTool(ViewportTool.Hand)

									true
								}
							}

							Key.V, Key.W -> {
								if (event.isKeyShiftPressed || spaceHeldState.value) {
									false
								} else {
									zoomRegionArmedState.value = false
									zoomRegionStartState.value = null
									zoomRegionCurrentState.value = null
									zoomRegionCursorState.value = null
									toolState.selectTool(ViewportTool.Select)

									true
								}
							}

							Key.G -> {
								if (event.isKeyShiftPressed || spaceHeldState.value) {
									false
								} else {
									toolState.selectTool(ViewportTool.Move)
									beginKeyboardViewportGesture(
										appState = appState,
										toolState = toolState,
										kind = ModalTransformKind.Move,
										viewportWidth = viewportSize.width,
										viewportHeight = viewportSize.height,
									)

									true
								}
							}

							Key.R -> {
								if (event.isKeyShiftPressed || spaceHeldState.value) {
									false
								} else {
									toolState.selectTool(ViewportTool.Rotate)
									beginKeyboardViewportGesture(
										appState = appState,
										toolState = toolState,
										kind = ModalTransformKind.Rotate,
										viewportWidth = viewportSize.width,
										viewportHeight = viewportSize.height,
									)

									true
								}
							}

							Key.S -> {
								if (event.isKeyShiftPressed || spaceHeldState.value) {
									false
								} else {
									toolState.selectTool(ViewportTool.Scale)
									beginKeyboardViewportGesture(
										appState = appState,
										toolState = toolState,
										kind = ModalTransformKind.Scale,
										viewportWidth = viewportSize.width,
										viewportHeight = viewportSize.height,
									)

									true
								}
							}

							else -> {
								false
							}
						}
					}
				}
				.focusable()
				.pointerInput(controller, viewportSize, navRadiusPx, navMarginPx) {
					if (controller == null) {
						return@pointerInput
					}

					awaitPointerEventScope {
						var primaryWasDown = false
						var secondaryWasDown = false
						var tertiaryWasDown = false
						var grabbedElementId: ElementId? = null
						var grabbedFace: BlockFacing? = null
						var accumulatedDragX = 0.0
						var accumulatedDragY = 0.0
						var primaryPressPointer: ScreenPosition? = null
						var primaryDragged = false
						var primaryBoxMode = BoxSelectionMode.Replace
						var panDragActive = false

						while (true) {
							val event = awaitPointerEvent(PointerEventPass.Main)
							val change = event.changes.firstOrNull() ?: continue
							val primary = event.buttons.isPrimaryPressed
							val secondary = event.buttons.isSecondaryPressed
							val secondaryPressEvent = secondary && event.type == PointerEventType.Press
							val tertiary = event.buttons.isTertiaryPressed
							val control = event.keyboardModifiers.isCtrlPressed
							val shift = event.keyboardModifiers.isShiftPressed
							val alt = event.keyboardModifiers.isAltPressed
							val delta = change.position - change.previousPosition
							val pointer = ScreenPosition(change.position.x.toDouble(), change.position.y.toDouble())

							toolState.lastPointer = pointer
							toolState.fineModifier = shift
							toolState.snapModifier = control

							if (change.scrollDelta.y != 0f) {
								controller.camera.zoomByWheelSteps(change.scrollDelta.y.toDouble())
								change.consume()
								cameraVersion += 1
							}

							if (change.isConsumed) {
								primaryWasDown = primary
								secondaryWasDown = secondary
								tertiaryWasDown = tertiary

								continue
							}

							val activeGesture = toolState.gesture.active

							if (activeGesture != null) {
								val handleDrag = activeGesture.origin is ModalGestureOrigin.HandleDrag

								if (handleDrag) {
									if (!primary && primaryWasDown) {
										confirmViewportTransformGesture(appState, toolState)
									} else if (secondary && !secondaryWasDown) {
										cancelViewportTransformGesture(appState, toolState)
									} else if (primary && pointer != activeGesture.currentPointer) {
										driveViewportTransformGesture(
											appState = appState,
											camera = controller.camera,
											viewportWidth = viewportSize.width,
											viewportHeight = viewportSize.height,
											toolState = toolState,
											pointer = pointer,
											fine = shift,
											snap = control,
										)
									}
								} else {
									if (primary && !primaryWasDown) {
										confirmViewportTransformGesture(appState, toolState)
									} else if (secondary && !secondaryWasDown) {
										cancelViewportTransformGesture(appState, toolState)
									} else if (pointer != activeGesture.currentPointer) {
										driveViewportTransformGesture(
											appState = appState,
											camera = controller.camera,
											viewportWidth = viewportSize.width,
											viewportHeight = viewportSize.height,
											toolState = toolState,
											pointer = pointer,
											fine = shift,
											snap = control,
										)
									}
								}

								primaryPressPointer = null
								primaryDragged = false
								panDragActive = false
								grabbedElementId = null
								grabbedFace = null
								accumulatedDragX = 0.0
								accumulatedDragY = 0.0
								change.consume()
								primaryWasDown = primary
								secondaryWasDown = secondary
								tertiaryWasDown = tertiary

								continue
							}

							val navigationCenter = navigationGizmoCenter(viewportSize, navRadiusPx, navMarginPx)
							val navigationOffset = navigationGizmoOffset(pointer, navigationCenter)
							val insideNavigationGizmo =
								viewportSize.width > 0 &&
									viewportSize.height > 0 &&
									navigationGizmoContainsOffset(navigationOffset, navRadiusPx)

							if (navDragState.dragMode != null) {
								if (secondaryPressEvent || (secondary && !secondaryWasDown)) {
									if (navDragState.cancelNavigationDrag(controller.camera)) {
										cameraVersion += 1
									}

									hoveredNavigationHandleState.value = null
									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								val dragMode = navDragState.dragMode
								val dragStartPointer = navDragState.startPointer ?: pointer
								val orientationDrag = dragMode == NavigationDragMode.Orientation
								val dragReleased = if (orientationDrag) !primary else !tertiary

								if (dragReleased) {
									if (dragMode == NavigationDragMode.Orientation && !navDragState.moved) {
										val candidate = navDragState.candidateAxis

										if (candidate != null) {
											controller.camera.snapToAxisView(candidate.axis, candidate.positive)
											cameraVersion += 1
										}
									}

									navDragState.clearNavigationDrag()
									hoveredNavigationHandleState.value = null
									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								when (dragMode) {
									NavigationDragMode.Orbit -> {
										controller.camera.orbitByDrag(delta.x.toDouble(), delta.y.toDouble())
										cameraVersion += 1
									}

									NavigationDragMode.Pan -> {
										controller.camera.panByDrag(delta.x.toDouble(), delta.y.toDouble())
										cameraVersion += 1
									}

									NavigationDragMode.Zoom -> {
										navDragState.snapshot?.let { snapshot ->
											controller.camera.restore(snapshot)
											controller.camera.zoomByDrag(pointer.y - dragStartPointer.y)
											cameraVersion += 1
										}
									}

									NavigationDragMode.Dolly -> {
										navDragState.snapshot?.let { snapshot ->
											controller.camera.restore(snapshot)
											controller.camera.dollyByDrag(pointer.y - dragStartPointer.y)
											cameraVersion += 1
										}
									}

									NavigationDragMode.Orientation -> {
										if (!navDragState.moved && exceededClickThreshold(dragStartPointer, pointer, VIEWPORT_CLICK_THRESHOLD_PX)) {
											navDragState.moved = true
										}

										if (navDragState.moved) {
											controller.camera.orbitByDrag(delta.x.toDouble(), delta.y.toDouble())
											cameraVersion += 1
										}
									}

									null -> {}
								}

								change.consume()
								primaryWasDown = primary
								secondaryWasDown = secondary
								tertiaryWasDown = tertiary

								continue
							}

							if (zoomRegionArmedState.value || navDragState.zoomDragActive) {
								if (secondaryPressEvent || (secondary && !secondaryWasDown)) {
									if (navDragState.zoomDragActive) {
										navDragState.clearZoomDrag()
										zoomRegionStartState.value = null
										zoomRegionCurrentState.value = null
									} else {
										zoomRegionArmedState.value = false
										zoomRegionCursorState.value = null
										zoomRegionStartState.value = null
										zoomRegionCurrentState.value = null
									}

									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								if (navDragState.zoomDragActive) {
									val dragReleased = !primary && !tertiary

									if (dragReleased) {
										val startPointer = navDragState.zoomDragStartPointer

										if (startPointer != null) {
											val changed =
												controller.camera.applyZoomRegion(
													viewportWidth = viewportSize.width.toDouble(),
													viewportHeight = viewportSize.height.toDouble(),
													startX = startPointer.x,
													startY = startPointer.y,
													endX = pointer.x,
													endY = pointer.y,
													inverse = navDragState.zoomDragInverse,
												)

											if (changed) {
												cameraVersion += 1
											}
										}

										navDragState.clearZoomDrag()
										zoomRegionArmedState.value = false
										zoomRegionCursorState.value = null
										zoomRegionStartState.value = null
										zoomRegionCurrentState.value = null
									} else {
										zoomRegionCurrentState.value = pointer
									}

									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								if (primary && !primaryWasDown) {
									focusRequester.requestFocus()
									primaryPressPointer = null
									primaryDragged = false
									navDragState.zoomDragActive = true
									navDragState.zoomDragInverse = false
									navDragState.zoomDragStartPointer = pointer
									zoomRegionStartState.value = pointer
									zoomRegionCurrentState.value = pointer
									zoomRegionCursorState.value = pointer
									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								if (tertiary && !tertiaryWasDown) {
									focusRequester.requestFocus()
									primaryPressPointer = null
									primaryDragged = false
									navDragState.zoomDragActive = true
									navDragState.zoomDragInverse = true
									navDragState.zoomDragStartPointer = pointer
									zoomRegionStartState.value = pointer
									zoomRegionCurrentState.value = pointer
									zoomRegionCursorState.value = pointer
									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								zoomRegionCursorState.value = pointer
								primaryWasDown = primary
								secondaryWasDown = secondary
								tertiaryWasDown = tertiary

								continue
							}

							if (navDragState.boxDragActive) {
								if (secondaryPressEvent || (secondary && !secondaryWasDown)) {
									navDragState.clearBoxDrag()
									boxSelectStartState.value = null
									boxSelectCurrentState.value = null
									change.consume()
									primaryWasDown = primary
									secondaryWasDown = secondary
									tertiaryWasDown = tertiary

									continue
								}

								if (!primary) {
									val startPointer = navDragState.boxDragStartPointer

									if (startPointer != null) {
										val rect = boxSelectionRect(startPointer, pointer)
										val hits =
											elementsInBoxSelection(
												camera = controller.camera,
												viewportWidth = viewportSize.width,
												viewportHeight = viewportSize.height,
												rootElements = appState.session.document.rootElements,
												rect = rect,
											)
										val currentSelection = appState.session.selection
										val outcome =
											applyBoxSelection(
												currentIds = currentSelection.effectiveElementIds(),
												currentActive = currentSelection.selectedElementId,
												orderedHits = hits,
												mode = navDragState.boxDragMode,
											)
										appState.session.selectElements(outcome.selectedIds, outcome.activeId)
									}

									navDragState.clearBoxDrag()
									boxSelectStartState.value = null
									boxSelectCurrentState.value = null
								} else {
									boxSelectCurrentState.value = pointer
								}

								change.consume()
								primaryWasDown = primary
								secondaryWasDown = secondary
								tertiaryWasDown = tertiary

								continue
							}

							if (!primary && !secondary && !tertiary) {
								grabbedElementId = null
								grabbedFace = null
								accumulatedDragX = 0.0
								accumulatedDragY = 0.0
							}

							var startedHandleGesture = false

							if (primary) {
								if (!primaryWasDown) {
									focusRequester.requestFocus()
									primaryPressPointer = pointer
									primaryDragged = false
									toolState.hoveredHandle = null
									hoveredNavigationHandleState.value = null

									if (insideNavigationGizmo) {
										navDragState.dragMode = NavigationDragMode.Orientation
										navDragState.snapshot = controller.camera.snapshot()
										navDragState.startPointer = pointer
										navDragState.candidateAxis =
											navigationGizmoHit(
												handles = controller.camera.orientationGizmoHandles(navRadiusPx),
												offset = navigationOffset,
											)
										navDragState.moved = false
										val candidate = navDragState.candidateAxis

										if (candidate != null) {
											hoveredNavigationHandleState.value = navigationHandleKey(candidate)
										}

										primaryPressPointer = null
										primaryDragged = false
										change.consume()
										primaryWasDown = primary
										secondaryWasDown = secondary
										tertiaryWasDown = tertiary

										continue
									}

									primaryBoxMode =
										when {
											shift -> {
												BoxSelectionMode.Add
											}

											alt || control -> {
												BoxSelectionMode.Remove
											}

											else -> {
												BoxSelectionMode.Replace
											}
										}

									if (spaceHeldState.value || toolState.activeTool == ViewportTool.Hand) {
										primaryPressPointer = null
										panDragActive = true
									} else if (control && viewportSize.width > 0 && viewportSize.height > 0) {
										val hit = controller.pick(pointer.x, pointer.y, viewportSize.width, viewportSize.height)

										if (hit != null) {
											appState.session.selectElement(hit.elementId)
											appState.session.selectFace(hit.side)
											grabbedElementId = hit.elementId
											grabbedFace = hit.side
											accumulatedDragX = 0.0
											accumulatedDragY = 0.0
										}
									} else if (!control && viewportSize.width > 0 && viewportSize.height > 0) {
										val handle =
											handleAtViewportPointer(
												appState = appState,
												camera = controller.camera,
												viewportWidth = viewportSize.width,
												viewportHeight = viewportSize.height,
												toolState = toolState,
												pointer = pointer,
											)

										if (handle != null) {
											startedHandleGesture =
												beginHandleViewportGesture(
													appState = appState,
													toolState = toolState,
													handle = handle,
													pointer = pointer,
												)
										}
									}
								}

								val dragElementId = grabbedElementId
								val dragFace = grabbedFace

								if (startedHandleGesture) {
									primaryPressPointer = null
									primaryDragged = false
								} else if (panDragActive) {
									primaryDragged = true
									controller.camera.panByDrag(delta.x.toDouble(), delta.y.toDouble())
									cameraVersion += 1
								} else if (primaryWasDown && control && dragElementId != null && dragFace != null) {
									accumulatedDragX += delta.x.toDouble()
									accumulatedDragY -= delta.y.toDouble()
									val stepsX = (accumulatedDragX / 20.0).toInt()
									val stepsY = (accumulatedDragY / 20.0).toInt()

									if (stepsX != 0 || stepsY != 0) {
										accumulatedDragX -= stepsX * 20.0
										accumulatedDragY -= stepsY * 20.0
										val faceDelta = if (dragFace.isVertical) stepsY.toDouble() else stepsX.toDouble()
										val uvContext = appState.session.uvContext()
										appState.session.updateElement(dragElementId) { element ->
											element.movedAcrossFace(dragFace, faceDelta).updateUV(uvContext)
										}
									}
								} else if (primaryWasDown && !control) {
									val pressPointer = primaryPressPointer

									if (pressPointer != null && exceededClickThreshold(pressPointer, pointer, VIEWPORT_CLICK_THRESHOLD_PX)) {
										primaryDragged = true

										if (toolState.activeTool == ViewportTool.Select) {
											navDragState.boxDragActive = true
											navDragState.boxDragMode = primaryBoxMode
											navDragState.boxDragStartPointer = pressPointer
											boxSelectStartState.value = pressPointer
											boxSelectCurrentState.value = pointer
											primaryPressPointer = null
										}
									}
								} else if (primaryWasDown && control && dragElementId == null && toolState.activeTool == ViewportTool.Select) {
									val pressPointer = primaryPressPointer

									if (pressPointer != null && exceededClickThreshold(pressPointer, pointer, VIEWPORT_CLICK_THRESHOLD_PX)) {
										primaryDragged = true
										navDragState.boxDragActive = true
										navDragState.boxDragMode = BoxSelectionMode.Remove
										navDragState.boxDragStartPointer = pressPointer
										boxSelectStartState.value = pressPointer
										boxSelectCurrentState.value = pointer
										primaryPressPointer = null
									}
								}

								change.consume()
							} else if (secondary) {
								if (secondaryPressEvent) {
									focusRequester.requestFocus()

									if (control && viewportSize.width > 0 && viewportSize.height > 0) {
										val hit = controller.pick(pointer.x, pointer.y, viewportSize.width, viewportSize.height)

										if (hit != null) {
											appState.session.selectElement(hit.elementId)
											appState.session.selectFace(hit.side)
											grabbedElementId = hit.elementId
											grabbedFace = hit.side
											accumulatedDragX = 0.0
											accumulatedDragY = 0.0
										}
									} else if (!control) {
										spaceHeldState.value = false
										contextMenuAnchorState.value =
											IntOffset(
												pointer.x.roundToInt(),
												pointer.y.roundToInt(),
											)
									}
								}

								val dragElementId = grabbedElementId
								val dragFace = grabbedFace

								if (control && dragElementId != null && dragFace != null) {
									accumulatedDragX += delta.x.toDouble()
									accumulatedDragY -= delta.y.toDouble()
									val stepsX = (accumulatedDragX / 20.0).toInt()
									val stepsY = (accumulatedDragY / 20.0).toInt()

									if (stepsX != 0 || stepsY != 0) {
										accumulatedDragX -= stepsX * 20.0
										accumulatedDragY -= stepsY * 20.0
										val faceDelta = if (dragFace.isVertical) stepsY.toDouble() else stepsX.toDouble()
										val uvContext = appState.session.uvContext()
										appState.session.updateElement(dragElementId) { element ->
											element.resizedFromFace(dragFace, faceDelta).updateUV(uvContext)
										}
									}
								}

								change.consume()
							} else if (tertiary) {
								if (!tertiaryWasDown) {
									focusRequester.requestFocus()
									toolState.hoveredHandle = null
									hoveredNavigationHandleState.value = null
									val dragMode =
										when {
											control && shift -> {
												NavigationDragMode.Dolly
											}

											control -> {
												NavigationDragMode.Zoom
											}

											shift -> {
												NavigationDragMode.Pan
											}

											else -> {
												NavigationDragMode.Orbit
											}
										}
									navDragState.dragMode = dragMode
									navDragState.snapshot = controller.camera.snapshot()
									navDragState.startPointer = pointer
									navDragState.candidateAxis = null
									navDragState.moved = false
								}

								change.consume()
							} else if (primaryWasDown) {
								val pressPointer = primaryPressPointer
								val panWasActive = panDragActive

								if (!panWasActive && !spaceHeldState.value && !control && pressPointer != null && !primaryDragged) {
									val hit = controller.pick(pointer.x, pointer.y, viewportSize.width, viewportSize.height)

									if (hit != null) {
										appState.session.selectElement(hit.elementId)
										appState.session.selectFace(hit.side)
									} else {
										appState.session.selectElement(null)
									}
								}

								primaryPressPointer = null
								primaryDragged = false
								panDragActive = false
								change.consume()
							} else if (secondaryWasDown) {
								grabbedElementId = null
								grabbedFace = null
								accumulatedDragX = 0.0
								accumulatedDragY = 0.0
								change.consume()
							} else if (tertiaryWasDown) {
								change.consume()
							}

							if (!primary && !secondary && !tertiary) {
								toolState.hoveredHandle =
									if (spaceHeldState.value || toolState.activeTool == ViewportTool.Hand) {
										null
									} else {
										handleAtViewportPointer(
											appState = appState,
											camera = controller.camera,
											viewportWidth = viewportSize.width,
											viewportHeight = viewportSize.height,
											toolState = toolState,
											pointer = pointer,
										)
									}
								val hoveredNavigationHandle =
									if (zoomRegionArmedState.value || !insideNavigationGizmo) {
										null
									} else {
										navigationGizmoHit(
											handles = controller.camera.orientationGizmoHandles(navRadiusPx),
											offset = navigationOffset,
										)
									}

								hoveredNavigationHandleState.value =
									hoveredNavigationHandle?.let { handle -> navigationHandleKey(handle) }
							}

							primaryWasDown = primary
							secondaryWasDown = secondary
							tertiaryWasDown = tertiary
						}
					}
				}
				.dragAndDropTarget(
					shouldStartDragAndDrop = { event -> event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) },
					target = dropTarget,
				),
		contentAlignment = Alignment.Center,
	) {
		val currentBitmap = bitmap

		if (currentBitmap != null && !renderFailed) {
			Image(
				bitmap = currentBitmap,
				contentDescription = null,
				modifier = Modifier.fillMaxSize(),
				contentScale = ContentScale.FillBounds,
			)
		} else {
			EditorText(text = UiStrings.viewportUnavailable, muted = true)
		}

		ViewportGizmoCanvas(model = gizmoOverlayModel, modifier = Modifier.fillMaxSize())

		ViewportHudOverlay(
			selectedObjectLabel = selectedLabel,
			zoomPercent = zoomPercent,
			statusText = statusText,
			dropTargetVisible = dropLocation != null && viewportSize.width > 0 && viewportSize.height > 0,
			activeDropBandIndex = activeDropBandIndex,
			dropTargetLabels = defaultDropTargetLabels,
		)

		ViewportTransformStatusChip(label = statusChipLabel, modifier = Modifier.fillMaxSize())

		ViewportToolRail(
			toolState = toolState,
			onSelectTool = { tool ->
				focusRequester.requestFocus()
				zoomRegionArmedState.value = false
				zoomRegionCursorState.value = null
				zoomRegionStartState.value = null
				zoomRegionCurrentState.value = null
				navDragState.clearZoomDrag()
				toolState.selectTool(tool)
			},
			modifier = Modifier.fillMaxSize(),
		)

		ViewportNavigationOverlay(
			handles = navigationHandles,
			center = navigationCenter,
			radiusPx = navRadiusPx,
			hoveredHandleKey = hoveredNavigationHandleState.value,
			handActive = toolState.activeTool == ViewportTool.Hand,
			onHandClick = {
				focusRequester.requestFocus()
				zoomRegionArmedState.value = false
				zoomRegionCursorState.value = null
				zoomRegionStartState.value = null
				zoomRegionCurrentState.value = null
				navDragState.clearZoomDrag()
				val nextTool = if (toolState.activeTool == ViewportTool.Hand) ViewportTool.Select else ViewportTool.Hand
				toolState.selectTool(nextTool)
			},
			zoomRegionArmed = zoomRegionArmedState.value,
			zoomRegionCursor = zoomRegionCursorState.value,
			zoomRegionStart = zoomRegionStartState.value,
			zoomRegionCurrent = zoomRegionCurrentState.value,
			boxSelectStart = boxSelectStartState.value,
			boxSelectCurrent = boxSelectCurrentState.value,
			modifier = Modifier.fillMaxSize(),
		)

		val contextMenuAnchor = contextMenuAnchorState.value

		if (contextMenuAnchor != null) {
			Menu(
				items = contextMenuItems,
				onDismissRequest = {
					contextMenuAnchorState.value = null
				},
				positionProvider = AtPointPositionProvider(contextMenuAnchor),
				focusable = true,
			)
		}
	}
}

/**
 * Converts a top-left RGBA render frame into a Compose image bitmap through Skia.
 *
 * @return ImageBitmap The Compose bitmap backed by the frame's pixels.
 */
private fun RenderFrame.toSkiaComposeBitmap(): ImageBitmap {
	val imageInfo = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
	val image = Image.makeRaster(imageInfo, rgba, width * 4)

	return image.skiaToComposeImageBitmap()
}

/**
 * The jvmMain viewport controller that owns the camera, texture page cache, mesh build, and frame reads for the shell.
 *
 * @property AppState appState The shell state supplying the session and settings.
 * @property RenderThreadService renderService The background render service that draws the scene off the UI thread.
 */
class RenderViewportController(
	private val appState: AppState,
	private val renderService: RenderThreadService,
) : ViewportController {
	/** The orbit camera shared by pointer input and scene construction. */
	val camera: Camera = Camera(fov = 60.0, aspect = 1.0, near = 0.3, far = 1000.0)

	/** The active texture-drop screen position, or null when no drop is hovering. */
	var dropLocation: ScreenPoint? = null

	/** The treadmill scroll accumulator in the zero-to-one range. */
	var treadmillAccumulator: Double = 0.0

	/** The active viewport palette supplied by the Compose theme each recomposition. */
	var palette: ViewportPalette = ViewportPalette.light

	/** The camera zoom percentage relative to the initial camera distance. */
	val zoomPercent: Int
		get() = ((DEFAULT_CAMERA_DISTANCE / abs(camera.z)) * 100.0).roundToInt().coerceAtLeast(1)

	/**
	 * Sets or clears the drop overlay; the overlay is centered until the desktop DnD event exposes a public pointer position.
	 *
	 * @param Boolean active Whether a file drag is hovering the viewport.
	 */
	fun setDropHover(active: Boolean) {
		dropLocation =
			if (active) {
				ScreenPoint(
					x = if (lastWidth > 0) lastWidth / 2 else 0,
					y = if (lastHeight > 0) lastHeight / 2 else 0,
				)
			} else {
				null
			}
	}

	private val session: EditorSession = appState.session
	private var lastWidth: Int = 0
	private var lastHeight: Int = 0
	private var cachedTextures: Map<TextureCode, SceneTexture> = emptyMap()
	private var cachedTextureSignature: String = ""
	private var frameCounter: Long = 0L
	private var windWaveCounter: Double = 0.0

	/**
	 * Updates the viewport size and camera aspect ratio.
	 *
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 */
	fun updateSize(width: Int, height: Int) {
		lastWidth = width
		lastHeight = height

		if (height > 0) {
			camera.aspect = width.toDouble() / height.toDouble()
		}
	}

	/**
	 * Builds the current scene at the supplied size and submits it to the background render thread.
	 *
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 */
	fun submitRender(width: Int, height: Int) {
		val scene = prepareScene(width, height)

		renderService.submit(scene, width, height)
	}

	/**
	 * Advances the animation and wind counters, updates the camera aspect, and builds one immutable scene on the caller thread.
	 *
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @return ViewportScene The immutable scene ready for the render thread.
	 */
	private fun prepareScene(width: Int, height: Int): ViewportScene {
		updateSize(width, height)
		frameCounter += 1
		windWaveCounter = windWaveCounterForFrame(frameCounter)

		return buildScene()
	}

	override fun grabFrame(): ViewportFrame? {
		val width = if (lastWidth > 0) lastWidth else 800
		val height = if (lastHeight > 0) lastHeight else 600

		return runCatching {
			val scene = prepareScene(width, height)
			val frame = renderService.submitAndWait(scene, width, height)

			frame?.let { renderedFrame ->
				ViewportFrame(renderedFrame.width, renderedFrame.height, renderedFrame.rgba)
			}
		}.getOrNull()
	}

	override fun cameraAngle(): Double = camera.cardinalAngle()

	override fun reloadTextures() {
		cachedTextures = emptyMap()
		cachedTextureSignature = ""
	}

	/**
	 * Restores the camera to the Java initial placement for the viewport Reset View menu action.
	 */
	fun resetCamera() {
		camera.reset()
	}

	/**
	 * Picks the nearest face under a viewport pixel.
	 *
	 * @param Double screenX The pixel X coordinate from the left.
	 * @param Double screenY The pixel Y coordinate from the top.
	 * @param Int width The viewport width in pixels.
	 * @param Int height The viewport height in pixels.
	 * @return PickHit? The picked face, or null when nothing was hit.
	 */
	fun pick(screenX: Double, screenY: Double, width: Int, height: Int): PickHit? {
		if (width <= 0 || height <= 0) {
			return null
		}

		val mesh = buildMesh()
		val mainElementIds = session.document.flattenElements().map { element -> element.name }.toSet()
		val pickableMesh = mesh.copy(faces = mesh.faces.filter { face -> face.elementId in mainElementIds })
		val ray = camera.screenPointRay(screenX, screenY, width, height)

		return Picking.pick(pickableMesh, ray)
	}

	/**
	 * Builds the pure viewport scene from the current document, selection, camera, and display toggles.
	 *
	 * @return ViewportScene The scene for the next frame.
	 */
	private fun buildScene(): ViewportScene {
		val settings = appState.settings.value
		val document = session.document
		val documents = listOfNotNull(document, appState.backdrop.value, appState.mountBackdrop.value)

		return ViewportScene(
			mesh = buildMesh(),
			camera = camera,
			textures = texturesFor(documents),
			display =
				ViewportDisplayOptions(
					palette = palette,
					showGrid = settings.showGrid,
					showTreadmill = appState.treadmillEnabled.value,
					treadmillAccumulator = treadmillAccumulator,
					showCompass = settings.showGrid,
					entityTextureMode = document.entityTextureMode,
					dropLocation = dropLocation,
					textureTransparency = appState.transparent.value,
					renderTextures = session.view.textureRenderingEnabled,
				),
		)
	}

	/**
	 * Builds the model mesh for the current document, backdrop documents, and animation frame.
	 *
	 * The main document keeps its animation frame and selection extras.  The main backdrop is built
	 * as a static root scene and combined after the main mesh, unless a main element is step-parented
	 * to a backdrop element, in which case both trees are walked together so the backdrop element
	 * supplies its accumulated transform.  When a mount backdrop is loaded the main roots are
	 * attached to its Rider attachment point, matching the Java isMountRender pass.
	 *
	 * @return ModelMesh The emitted mesh.
	 */
	private fun buildMesh(): ModelMesh {
		val settings = appState.settings.value
		val document = session.document
		val selection = session.selection
		val mainRoots = document.rootElements
		val backdropDocument = appState.backdrop.value
		val mountDocument = appState.mountBackdrop.value
		val voxelSizes =
			document.textureSizes.mapValues { entry ->
				TextureVoxelSize(entry.value.width, entry.value.height)
			}
		val renderAttachmentPoints = appState.rightTab.value == 3
		val selectedAttachmentPoint =
			if (renderAttachmentPoints) {
				val selectedElementId = selection.selectedElementId
				val selectedAttachmentPointId = selection.selectedAttachmentPointId

				if (selectedElementId != null && selectedAttachmentPointId != null) {
					AttachmentPointSelection(selectedElementId, selectedAttachmentPointId)
				} else {
					null
				}
			} else {
				null
			}
		val hoveredVertex =
			appState.hoveredFaceVertex.value?.let { hovered ->
				HoveredVertexSelection(hovered.elementId, hovered.side, hovered.vertexIndex)
			}
		val options =
			ModelMeshBuildOptions(
				showShade = settings.showShade,
				animateWind = appState.windPreviewMode.value != 0,
				windWaveCounter = windWaveCounter,
				windPreviewMode = appState.windPreviewMode.value,
				selectedElementId = selection.selectedElementId,
				showSelectionExtras = true,
				renderAttachmentPoints = renderAttachmentPoints,
				selectedAttachmentPoint = selectedAttachmentPoint,
				hoveredVertex = hoveredVertex,
				textureVoxelSizes = voxelSizes,
				defaultTextureVoxelWidth = document.textureWidth.toDouble(),
				defaultTextureVoxelHeight = document.textureHeight.toDouble(),
				palette = palette,
			)
		val animationId = selection.selectedAnimationId
		val animation = animationId?.let { id -> document.findAnimation(id) }
		val frame = animation?.let { selectedAnimation -> session.computeAnimationFrames(selectedAnimation.name)?.allFrames?.getOrNull(selection.currentFrame) }
		val animationVersion = animation?.version ?: 0

		if (mountDocument != null) {
			val mountRoots = mountRootsWithMainAttachment(mountDocument, mainRoots)
			val mountVoxelSizes =
				mountDocument.textureSizes.mapValues { entry ->
					TextureVoxelSize(entry.value.width, entry.value.height)
				}
			// document: textureSizes main and mount backdrop entries; main entries win on sharing a code
			val combinedOptions = options.copy(textureVoxelSizes = mountVoxelSizes + voxelSizes)
			val mountPlayback = appState.mountBackdropPlayback.value
			val mountAnimation = mountPlayback.animationId?.let { mountAnimationId -> mountDocument.findAnimation(mountAnimationId) }
			val mountFrame =
				mountAnimation
					?.calculateAllFrames(mountDocument.rootElements)
					?.allFrames
					?.getOrNull(mountPlayback.currentFrame)
			val combinedFrame = combineAnimationFrames(frame, mountFrame)
			val combinedAnimationVersion =
				if (frame == null && mountAnimation != null) {
					mountAnimation.version
				} else {
					animationVersion
				}
			val combinedMain = buildRootsMesh(mainRoots + mountRoots, combinedOptions, combinedFrame, combinedAnimationVersion)

			if (backdropDocument != null) {
				return combinedMain.combine(buildBackdropMesh(backdropDocument))
			}

			return combinedMain
		}

		if (backdropDocument != null && hasBackdropStepParent(document, backdropDocument)) {
			val backdropVoxelSizes =
				backdropDocument.textureSizes.mapValues { entry ->
					TextureVoxelSize(entry.value.width, entry.value.height)
				}
			// document: textureSizes main and backdrop entries; main entries win on sharing a code
			val combinedOptions = options.copy(textureVoxelSizes = backdropVoxelSizes + voxelSizes)

			return buildRootsMesh(mainRoots + backdropDocument.rootElements, combinedOptions, frame, animationVersion)
		}

		val mainMesh = buildRootsMesh(mainRoots, options, frame, animationVersion)

		if (backdropDocument != null) {
			return mainMesh.combine(buildBackdropMesh(backdropDocument))
		}

		return mainMesh
	}

	/**
	 * Merges the main and mount backdrop animation frames, with main entries winning on a shared id.
	 *
	 * @param AnimationFrame? mainFrame The main document animation frame, or null.
	 * @param AnimationFrame? mountFrame The mount backdrop animation frame, or null.
	 * @return AnimationFrame? The combined frame, or null when both are absent.
	 */
	private fun combineAnimationFrames(mainFrame: AnimationFrame?, mountFrame: AnimationFrame?): AnimationFrame? {
		if (mainFrame == null) {
			return mountFrame
		}

		if (mountFrame == null) {
			return mainFrame
		}

		val mainIds = mainFrame.elements.map { entry -> entry.animatedElementId }.toSet()
		val mountOnlyEntries = mountFrame.elements.filterNot { entry -> entry.animatedElementId in mainIds }

		return mainFrame.copy(elements = mountOnlyEntries + mainFrame.elements)
	}

	/**
	 * Builds one mesh from roots using the selected animation frame when present.
	 *
	 * @param List<Element> roots The roots to walk.
	 * @param ModelMeshBuildOptions options The build options.
	 * @param AnimationFrame? frame The selected animation frame, or null for the static tree.
	 * @param Int animationVersion The animation version selecting old or new transform order.
	 * @return ModelMesh The emitted mesh.
	 */
	private fun buildRootsMesh(
		roots: List<Element>,
		options: ModelMeshBuildOptions,
		frame: AnimationFrame?,
		animationVersion: Int,
	): ModelMesh {
		if (frame != null) {
			return ModelMeshBuilder.buildFrame(roots, frame, animationVersion, options)
		}

		return ModelMeshBuilder.build(roots, options)
	}

	/**
	 * Builds the static root scene for a backdrop document without selection extras.
	 *
	 * @param EditorDocument document The backdrop document.
	 * @return ModelMesh The static backdrop mesh.
	 */
	private fun buildBackdropMesh(document: EditorDocument): ModelMesh {
		val settings = appState.settings.value
		val voxelSizes =
			document.textureSizes.mapValues { entry ->
				TextureVoxelSize(entry.value.width, entry.value.height)
			}
		val options =
			ModelMeshBuildOptions(
				showShade = settings.showShade,
				animateWind = appState.windPreviewMode.value != 0,
				windWaveCounter = windWaveCounter,
				windPreviewMode = appState.windPreviewMode.value,
				selectedElementId = null,
				showSelectionExtras = false,
				renderAttachmentPoints = false,
				selectedAttachmentPoint = null,
				hoveredVertex = null,
				textureVoxelSizes = voxelSizes,
				defaultTextureVoxelWidth = document.textureWidth.toDouble(),
				defaultTextureVoxelHeight = document.textureHeight.toDouble(),
				palette = palette,
			)

		return ModelMeshBuilder.build(document.rootElements, options)
	}

	/**
	 * Returns the mount backdrop roots with the main roots attached to the Rider attachment point.
	 *
	 * The Java mount loader adds every main root to the mount backdrop Rider attachment point's step
	 * children, so the MeshWalk skips those main roots as ordinary roots and draws them under the
	 * attachment point transform.
	 *
	 * @param EditorDocument mountDocument The mount backdrop document.
	 * @param List<Element> mainRoots The main document root elements.
	 * @return List<Element> The mount backdrop roots ready for a combined walk.
	 */
	private fun mountRootsWithMainAttachment(mountDocument: EditorDocument, mainRoots: List<Element>): List<Element> {
		if (mountDocument.findAttachmentPoint(RIDER_ATTACHMENT_CODE) == null) {
			return mountDocument.rootElements
		}

		val mainRootIds = mainRoots.map { root -> root.name }

		if (mainRootIds.isEmpty()) {
			return mountDocument.rootElements
		}

		return attachMainRootsToRiderPoints(mountDocument.rootElements, mainRootIds)
	}

	/**
	 * Copies the element forest, appending main root ids to every Rider attachment point.
	 *
	 * @param List<Element> elements The elements to copy.
	 * @param List<ElementId> mainRootIds The main root ids to attach.
	 * @return List<Element> The copied element forest.
	 */
	private fun attachMainRootsToRiderPoints(elements: List<Element>, mainRootIds: List<ElementId>): List<Element> =
		elements.map { element ->
			val updatedPoints =
				element.attachmentPoints.map { point ->
					if (point.code == RIDER_ATTACHMENT_CODE) {
						// document: attachment point field stepChildIds
						point.copy(stepChildIds = (point.stepChildIds + mainRootIds).distinct())
					} else {
						point
					}
				}

			element.copy(
				attachmentPoints = updatedPoints,
				children = attachMainRootsToRiderPoints(element.children, mainRootIds),
			)
		}

	/**
	 * Reports whether any main element names a backdrop element as its step parent.
	 *
	 * @param EditorDocument document The main document.
	 * @param EditorDocument backdropDocument The backdrop document.
	 * @return Boolean True when a cross-project step-parent link exists.
	 */
	private fun hasBackdropStepParent(document: EditorDocument, backdropDocument: EditorDocument): Boolean {
		val backdropIds = backdropDocument.flattenElements().map { element -> element.name }.toSet()

		for (element in document.flattenElements()) {
			val stepParentId = element.stepParentId

			if (stepParentId != null && stepParentId in backdropIds) {
				return true
			}
		}

		return false
	}

	/**
	 * Loads or reuses the texture pages referenced by the main and backdrop documents.
	 *
	 * Main document texture codes win when two documents declare the same code; backdrop documents
	 * only contribute codes the main document does not define.
	 *
	 * @param List<EditorDocument> documents The main document followed by any backdrop documents.
	 * @return Map<TextureCode, SceneTexture> The texture map for the scene.
	 */
	private fun texturesFor(documents: List<EditorDocument>): Map<TextureCode, SceneTexture> {
		val signature =
			documents.joinToString("||") { document ->
				document.texturesByCode.entries.joinToString("|") { entry ->
					"${entry.key.value}:${entry.value.filePath}:${entry.value.width}:${entry.value.height}"
				} +
					"#" +
					document.textureWidth +
					"x" +
					document.textureHeight +
					"#" +
					document.textureSizes.entries.joinToString(",") { entry ->
						"${entry.key.value}:${entry.value.width}:${entry.value.height}"
					}
			} + "|" + appState.textureRevision.value

		if (signature == cachedTextureSignature) {
			return cachedTextures
		}

		val basePath = appState.settings.value.texturePath
		val loaded = LinkedHashMap<TextureCode, SceneTexture>()

		for (document in documents) {
			for ((code, entry) in document.texturesByCode) {
				if (!loaded.containsKey(code)) {
					val file = resolveTextureFile(entry.filePath, basePath)
					val image =
						try {
							StbTextureLoader.load(file.absolutePath)
						} catch (_: Throwable) {
							RasterImage.filled(16, 16, 0xFFFFFFFF.toInt())
						}
					val voxelSize = document.textureSizes[code]
					val voxelWidth = voxelSize?.width ?: document.textureWidth.toDouble()
					val voxelHeight = voxelSize?.height ?: document.textureHeight.toDouble()

					loaded[code] = SceneTexture(image = image, voxelWidth = voxelWidth, voxelHeight = voxelHeight)
				}
			}
		}

		cachedTextures = loaded
		cachedTextureSignature = signature

		return loaded
	}

	/**
	 * Resolves a document texture sub-path against the texture base directory.
	 *
	 * @param String filePath The texture path stored on the entry.
	 * @param String basePath The texture base directory setting.
	 * @return File The resolved file candidate.
	 */
	private fun resolveTextureFile(filePath: String, basePath: String): File {
		val candidate = File(filePath)

		if (candidate.isAbsolute && candidate.exists()) {
			return candidate
		}

		val base = File(basePath)
		val fromBase = if (candidate.isAbsolute) candidate else File(base, filePath)

		if (fromBase.exists()) {
			return fromBase
		}

		val withPng = if (filePath.endsWith(".png", ignoreCase = true)) fromBase else File(fromBase.parentFile, fromBase.name + ".png")

		if (withPng.exists()) {
			return withPng
		}

		return fromBase
	}

	companion object {
		/** The mount backdrop attachment point code the Java mount loader hard-codes. */
		private val RIDER_ATTACHMENT_CODE = AttachmentPointId("Rider")

		/** The initial camera eye distance used to express zoom as a percentage. */
		private const val DEFAULT_CAMERA_DISTANCE = 20.0
	}
}