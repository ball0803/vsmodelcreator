package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.EditorSelection
import at.vintagestory.modelcreator.settings.SettingsStore
import at.vintagestory.modelcreator.ui.commands.UiCommandIds
import at.vintagestory.modelcreator.ui.commands.commandRowFor
import at.vintagestory.modelcreator.ui.strings.UiStrings
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShellPaletteTest {
	private fun createAppState(fileSystem: FakeFileSystem): AppState =
		AppState(
			settingsStore = SettingsStore(fileSystem, "/settings.json".toPath()),
			fileSystem = fileSystem,
			filePicker = NoOpFilePicker,
			urlLauncher = NoOpUrlLauncher,
			textureWatcher = NoOpTextureFileWatcher,
		)

	@Test
	fun paletteOpenStateFollowsOpenCloseAndCommandDispatch() {
		val fileSystem = FakeFileSystem()

		try {
			val appState = createAppState(fileSystem)

			assertFalse(appState.paletteOpen.value)
			appState.openPalette()
			assertTrue(appState.paletteOpen.value)
			appState.closePalette()
			assertFalse(appState.paletteOpen.value)
			assertTrue(appState.dispatch(UiCommandIds.paletteOpen))
			assertTrue(appState.paletteOpen.value)
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun paletteShortcutIsBoundInTheSharedKeymap() {
		val fileSystem = FakeFileSystem()

		try {
			val appState = createAppState(fileSystem)

			assertEquals("Ctrl+Shift+P", appState.keymap.chordFor(UiCommandIds.paletteOpen))
			assertEquals("Ctrl+Shift+P", commandRowFor(appState.keymap, UiCommandIds.paletteOpen).chordLabel)
		} finally {
			fileSystem.close()
		}
	}

	@Test
	fun menusKeepJavaOrderAndFlattenSettingsAndPaletteIntoPaletteEntries() {
		val fileSystem = FakeFileSystem()

		try {
			val appState = createAppState(fileSystem)
			val menus =
				buildEditorMenus(
					appState = appState,
					settings = appState.settings.value,
					document = EditorDocument(),
					selection = EditorSelection(),
					textureRenderingEnabled = true,
					transparent = true,
					windPreviewMode = 0,
					backdropAvailable = false,
					mountBackdropAvailable = false,
				)

			assertEquals(
				listOf(
					UiStrings.menuFile,
					UiStrings.menuEdit,
					UiStrings.menuView,
					UiStrings.menuProject,
					UiStrings.menuTools,
					UiStrings.menuExport,
					UiStrings.menuHelp,
				),
				menus.map { menu -> menu.title },
			)
			val entries = paletteEntriesFor(menus)
			val paletteEntry = entries.first { entry -> entry.id == UiCommandIds.paletteOpen.value }
			val settingsEntry = entries.first { entry -> entry.label == UiStrings.menuSettings }

			assertEquals(UiStrings.menuCommandPalette, paletteEntry.label)
			assertEquals("Ctrl+Shift+P", paletteEntry.shortcut)
			assertEquals(UiStrings.menuEdit, settingsEntry.section)
			assertTrue(entryIsUnderMenu(menus, UiStrings.menuEdit, UiStrings.menuSettings))
		} finally {
			fileSystem.close()
		}
	}

	private fun entryIsUnderMenu(menus: List<MenuDefinition>, menuTitle: String, label: String): Boolean {
		val menu = menus.firstOrNull { definition -> definition.title == menuTitle } ?: return false

		return flattenEntries(menu.entries).any { entry -> entry.label == label }
	}

	private fun flattenEntries(entries: List<MenuEntry>): List<MenuEntry.Action> {
		val actions = ArrayList<MenuEntry.Action>()

		for (entry in entries) {
			when (entry) {
				is MenuEntry.Action -> {
					actions += entry
				}

				is MenuEntry.Submenu -> {
					actions += flattenEntries(entry.entries)
				}

				MenuEntry.Separator -> {}
			}
		}

		return actions
	}
}