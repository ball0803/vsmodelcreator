package at.vintagestory.modelcreator.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.attachmentpoints.AttachmentPointsPanel
import at.vintagestory.modelcreator.ui.element.ElementPanel
import at.vintagestory.modelcreator.ui.face.FacePanel
import at.vintagestory.modelcreator.ui.keyframes.LeftKeyFramesPanel
import at.vintagestory.modelcreator.ui.keyframes.RightKeyFramesPanel
import at.vintagestory.modelcreator.ui.kit.VerticalScrollbarOverlay
import at.vintagestory.modelcreator.ui.shell.AppState
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.texture.TextureDialog
import at.vintagestory.modelcreator.ui.tree.ElementTreePanel
import at.vintagestory.modelcreator.ui.uv.LeftUVSidebar
import at.vintagestory.modelcreator.ui.viewport.ViewportSurface

/**
 * Resolves the catalog key naming an editor space in the area header's switcher.
 *
 * @param SpaceKind kind The space to name.
 * @return String The string catalog key holding its localized title.
 */
fun spaceTitleKey(kind: SpaceKind): String =
	when (kind) {
		SpaceKind.Viewport -> {
			"workspace.space.viewport"
		}

		SpaceKind.ElementTree -> {
			"workspace.space.elementTree"
		}

		SpaceKind.ElementInspector -> {
			"workspace.space.elementInspector"
		}

		SpaceKind.FaceInspector -> {
			"workspace.space.faceInspector"
		}

		SpaceKind.Keyframes -> {
			"workspace.space.keyframes"
		}

		SpaceKind.KeyframeChannels -> {
			"workspace.space.keyframeChannels"
		}

		SpaceKind.AttachmentPoints -> {
			"workspace.space.attachmentPoints"
		}

		SpaceKind.UvEditor -> {
			"workspace.space.uvEditor"
		}

		SpaceKind.Textures -> {
			"workspace.space.textures"
		}
	}

/**
 * The localized title of a space kind for the current UI language.
 *
 * @param SpaceKind kind The space to name.
 * @return String The localized space title.
 */
@Composable
fun spaceTitle(kind: SpaceKind): String = UiStrings.localized(spaceTitleKey(kind))

/**
 * The map backing each [SpaceKind]'s editor space body inside a leaf area.
 *
 * The texture space reuses [TextureDialog] directly: it is a plain content column of sections with no
 * dialog chrome or footer buttons, so hosting it in the shared scroll area gives the docked panel the
 * full texture chooser, rename, preview, and dimension controls without a wrapper panel.
 *
 * @param LeafArea area The leaf whose space is rendered.
 * @param AppState appState The shell state shared by every panel.
 * @param Modifier modifier The layout modifier for the space body.
 */
@Composable
fun WorkspaceSpaceContent(area: LeafArea, appState: AppState, modifier: Modifier = Modifier) {
	when (area.space) {
		SpaceKind.Viewport -> {
			ViewportSurface(appState, modifier.fillMaxSize())
		}

		SpaceKind.ElementTree -> {
			ElementTreePanel(session = appState.session, appState = appState, modifier = modifier.fillMaxSize())
		}

		SpaceKind.ElementInspector -> {
			ScrollableSpacePanel(modifier = modifier.fillMaxSize()) {
				ElementPanel(session = appState.session, modifier = Modifier.fillMaxWidth(), appState = appState)
			}
		}

		SpaceKind.FaceInspector -> {
			ScrollableSpacePanel(modifier = modifier.fillMaxSize()) {
				FacePanel(session = appState.session, modifier = Modifier.fillMaxWidth(), appState = appState)
			}
		}

		SpaceKind.Keyframes -> {
			LeftKeyFramesPanel(
				session = appState.session,
				appState = appState,
				modifier = modifier.fillMaxSize(),
				onTreadmillChange = { enabled, speed -> appState.setTreadmill(enabled, speed) },
			)
		}

		SpaceKind.KeyframeChannels -> {
			ScrollableSpacePanel(modifier = modifier.fillMaxSize()) {
				RightKeyFramesPanel(session = appState.session, modifier = Modifier.fillMaxWidth(), appState = appState)
			}
		}

		SpaceKind.AttachmentPoints -> {
			ScrollableSpacePanel(modifier = modifier.fillMaxSize()) {
				AttachmentPointsPanel(session = appState.session, modifier = Modifier.fillMaxWidth())
			}
		}

		SpaceKind.UvEditor -> {
			LeftUVSidebar(session = appState.session, appState = appState, modifier = modifier.fillMaxSize())
		}

		SpaceKind.Textures -> {
			ScrollableSpacePanel(modifier = modifier.fillMaxSize()) {
				TextureDialog(session = appState.session, appState = appState, modifier = Modifier.fillMaxWidth())
			}
		}
	}
}

/**
 * Shared scroll host for the panel spaces that are plain content columns without their own scroll,
 * wrapping the content in a vertical scroll with an overlay scrollbar.
 *
 * @param Modifier modifier The layout modifier for the hosting box.
 * @param Function content The panel content to scroll.
 */
@Composable
private fun ScrollableSpacePanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
	val scrollState = rememberScrollState()

	Box(modifier = modifier) {
		Column(
			modifier =
				Modifier
					.fillMaxSize()
					.verticalScroll(scrollState)
					.padding(4.dp),
		) {
			content()
		}
		VerticalScrollbarOverlay(scrollState)
	}
}