package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.workspace.AreaCommand
import at.vintagestory.modelcreator.ui.workspace.AreaNode
import at.vintagestory.modelcreator.ui.workspace.InterfaceLayout
import at.vintagestory.modelcreator.ui.workspace.LayoutSavePacer
import at.vintagestory.modelcreator.ui.workspace.LeafArea
import at.vintagestory.modelcreator.ui.workspace.SpaceKind
import at.vintagestory.modelcreator.ui.workspace.SplitNode
import at.vintagestory.modelcreator.ui.workspace.SplitOrientation
import at.vintagestory.modelcreator.ui.workspace.WorkspaceLayoutController
import at.vintagestory.modelcreator.ui.workspace.decodeLayoutText
import at.vintagestory.modelcreator.ui.workspace.loadLayout
import at.vintagestory.modelcreator.ui.workspace.saveLayoutText
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Verifies the shell's workspace controller, pacer, and settings-backed persistence flow. */
class WorkspaceShellPersistenceTest {
	private val settingsPath = "/config/settings.json".toPath()

	private fun loadedStore(fileSystem: FakeFileSystem): SettingsStore = SettingsStore(fileSystem, settingsPath).also { store -> store.load() }

	private fun firstLeaf(node: AreaNode): LeafArea =
		when (node) {
			is LeafArea -> {
				node
			}

			is SplitNode -> {
				firstLeaf(node.first)
			}
		}

	/** A structural controller edit saved through the pacer survives a settings reload. */
	@Test
	fun controllerEditsSavedThroughThePacerSurviveReload() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			val initial = loadLayout(store)
			val published = mutableListOf<InterfaceLayout>()
			val controller = WorkspaceLayoutController(initial) { layout -> published.add(layout) }
			val pacer = LayoutSavePacer(initial) { layout -> store.setWorkspaceLayout(saveLayoutText(layout)) }

			val active = assertNotNull(controller.layout.activeWorkspace())
			controller.applyAreaCommand(
				AreaCommand.SplitArea(
					firstLeaf(active.root).id,
					SplitOrientation.Vertical,
					0.4f,
				),
			)
			pacer.saveDebounced(published.last())

			val reloaded = loadLayout(loadedStore(fileSystem))

			assertEquals(controller.layout, reloaded)
			assertEquals(controller.layout, decodeLayoutText(store.settings.value.workspaceLayout ?: ""))
		} finally {
			fileSystem.close()
		}
	}

	/** A splitter drag holds debounced saves and commits the latest layout on release. */
	@Test
	fun splitterDragHoldDefersSavesUntilRelease() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			val initial = loadLayout(store)
			val controller = WorkspaceLayoutController(initial)
			val pacer = LayoutSavePacer(initial) { layout -> store.setWorkspaceLayout(saveLayoutText(layout)) }
			val active = assertNotNull(controller.layout.activeWorkspace())
			val root = active.root
			val rewritten = SplitNode(SplitOrientation.Horizontal, 0.3f, root, LeafArea("dragged", SpaceKind.Viewport))

			pacer.setDragActive(true, controller.layout)
			controller.updateActiveRoot(rewritten)
			pacer.saveDebounced(controller.layout)

			assertEquals(saveLayoutText(initial), store.settings.value.workspaceLayout)

			pacer.setDragActive(false, controller.layout)

			val reloaded = loadLayout(loadedStore(fileSystem))

			assertEquals(controller.layout, reloaded)
		} finally {
			fileSystem.close()
		}
	}

	/** AppState seeds and exposes the workspace layout controller from its settings store. */
	@Test
	fun appStateSeedsAndExposesWorkspaceLayout() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			val appState =
				AppState(
					settingsStore = store,
					fileSystem = fileSystem,
					filePicker = NoOpFilePicker,
					urlLauncher = NoOpUrlLauncher,
					textureWatcher = NoOpTextureFileWatcher,
				)

			assertEquals(listOf("modelling", "texturing", "animation"), appState.workspaceLayoutController.layout.workspaces.map { workspace -> workspace.id })
			assertNotNull(store.settings.value.workspaceLayout)
			assertTrue(store.settings.value.workspaceLayout == saveLayoutText(appState.workspaceLayoutController.layout))
		} finally {
			fileSystem.close()
		}
	}
}