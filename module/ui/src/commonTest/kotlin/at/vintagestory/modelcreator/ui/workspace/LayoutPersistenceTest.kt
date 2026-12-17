package at.vintagestory.modelcreator.ui.workspace

import at.vintagestory.modelcreator.settings.Settings
import at.vintagestory.modelcreator.settings.SettingsStore
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies layout persistence through the workspaceLayout settings key, including seeding and fallback. */
class LayoutPersistenceTest {
	private val settingsPath = "/config/settings.json".toPath()

	/** Builds a fresh store over fileSystem, loading its defaults. */
	private fun loadedStore(fileSystem: FakeFileSystem): SettingsStore = SettingsStore(fileSystem, settingsPath).also { store -> store.load() }

	/** The first leaf of a tree, reached down the leading children. */
	private fun firstLeaf(node: AreaNode): LeafArea =
		when (node) {
			is LeafArea -> node
			is SplitNode -> firstLeaf(node.first)
		}

	/** Loading over a missing layout seeds the defaults and writes them back for the next store. */
	@Test
	fun missingLayoutSeedsDefaultsAndWritesBack() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			val seeded = loadLayout(store)

			assertEquals(listOf("modelling", "texturing", "animation"), seeded.workspaces.map { workspace -> workspace.id })
			assertNotNull(store.settings.value.workspaceLayout, "the seed must be written back")

			val reloaded = loadLayout(loadedStore(fileSystem))

			assertEquals(seeded, reloaded, "the seeded layout must persist including minted area ids")
		} finally {
			fileSystem.close()
		}
	}

	/** A corrupt stored layout falls back to defaults and replaces the corrupt value on disk. */
	@Test
	fun corruptStoredLayoutSeedsDefaultsAndWritesBack() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			store.setWorkspaceLayout("not json at all")

			val seeded = loadLayout(store)

			assertEquals(listOf("modelling", "texturing", "animation"), seeded.workspaces.map { workspace -> workspace.id })
			assertNotEquals("not json at all", store.settings.value.workspaceLayout)
			assertEquals(seeded, decodeLayoutText(store.settings.value.workspaceLayout ?: ""))
		} finally {
			fileSystem.close()
		}
	}

	/** An empty workspaces list is the seed signal and is replaced by the defaults. */
	@Test
	fun emptyWorkspacesSeedDefaultsAndWriteBack() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			store.setWorkspaceLayout("""{"activeWorkspaceId":"x","workspaces":[]}""")

			val seeded = loadLayout(store)

			assertEquals(3, seeded.workspaces.size)
			assertEquals(seeded, decodeLayoutText(store.settings.value.workspaceLayout ?: ""))
		} finally {
			fileSystem.close()
		}
	}

	/** An edited layout saved through saveLayout survives a reload intact. */
	@Test
	fun editedLayoutSurvivesReload() {
		val fileSystem = FakeFileSystem()

		try {
			val store = loadedStore(fileSystem)
			val seeded = loadLayout(store)
			val modellingRoot = seeded.workspaces.first { workspace -> workspace.id == "modelling" }.root
			val splitRoot = reduce(modellingRoot, AreaCommand.SplitArea(firstLeaf(modellingRoot).id, SplitOrientation.Vertical))

			assertNotEquals(modellingRoot, splitRoot, "the split must change the tree")

			val edited =
				seeded
					.copy(activeWorkspaceId = "texturing")
					.copy(workspaces = seeded.workspaces.map { workspace -> if (workspace.id == "modelling") workspace.copy(root = splitRoot) else workspace })
			saveLayout(store, edited)

			val reloaded = loadLayout(loadedStore(fileSystem))

			assertEquals(edited, reloaded)
		} finally {
			fileSystem.close()
		}
	}

	/** saveLayout returns the same text stored by the store, and the encode and decode helpers round-trip. */
	@Test
	fun layoutTextHelpersRoundTripTheLayout() {
		val layout = defaultLayout()

		assertEquals(saveLayout(layout), saveLayoutText(layout))
		assertEquals(saveLayout(layout), encodeLayoutText(layout))
		assertEquals(layout, decodeLayoutText(saveLayout(layout)))
		assertEquals(layout, loadLayoutFromText(saveLayout(layout)))
	}

	/** Null, malformed, and empty-layout text all decode to null from the nullable loader. */
	@Test
	fun absentMalformedAndEmptyTextDecodeToNull() {
		assertNull(loadLayoutFromText(null))
		assertNull(loadLayoutFromText("not json at all"))
		assertNull(loadLayoutFromText("""{"activeWorkspaceId":"x","workspaces":[]}"""))
		assertNull(decodeLayoutText("not json at all"))
	}

	/** The pure snapshot loader returns stored layouts and fresh defaults otherwise without writing back. */
	@Test
	fun loadLayoutOverSnapshotDecodesOrSeedsDefaults() {
		val layout = InterfaceLayout("only", listOf(Workspace("only", LeafArea("area", SpaceKind.Textures), name = "Textures")))

		assertEquals(layout, loadLayout(Settings(workspaceLayout = saveLayout(layout))))
		assertEquals(
			listOf("modelling", "texturing", "animation"),
			loadLayout(Settings(workspaceLayout = null)).workspaces.map { workspace -> workspace.id },
		)
		assertEquals(
			listOf("modelling", "texturing", "animation"),
			loadLayout(Settings(workspaceLayout = "corrupt")).workspaces.map { workspace -> workspace.id },
		)
	}

	/** Workspace text round-trips, and the layout and workspace file shapes stay distinct. */
	@Test
	fun workspaceTextRoundTripsAndImportShapesAreDistinct() {
		val layout = defaultLayout()
		val workspace = layout.workspaces.first()
		val layoutText = saveLayout(layout)
		val workspaceText = encodeWorkspaceText(workspace)

		assertEquals(workspace, decodeWorkspaceText(workspaceText))
		assertEquals(workspace, decodeWorkspaceText(exportWorkspaceText(workspace)))
		assertEquals(layout, decodeLayoutText(exportLayoutText(layout)))
		assertNull(decodeWorkspaceText(layoutText), "a full layout must not decode as a single workspace")
		assertNull(decodeLayoutText(workspaceText), "a single workspace must not decode as a full layout")
	}

	/** Malformed workspace text never throws and decodes to null. */
	@Test
	fun malformedWorkspaceTextDecodesToNull() {
		assertNull(decodeWorkspaceText("not json at all"))
	}

	/** An unknown space key in stored layout or workspace text degrades to ElementTree. */
	@Test
	fun unknownSpaceKeyDegradesToElementTree() {
		val workspaceText = """{"id":"legacy","root":{"type":"leaf","id":"a","space":"deformerlog"}}"""
		val workspace = assertNotNull(decodeWorkspaceText(workspaceText), "an unknown space key must not fail the decode")

		assertEquals(LeafArea("a", SpaceKind.ElementTree), workspace.root)

		val layoutText = """{"activeWorkspaceId":"w","workspaces":[{"id":"w","root":{"type":"leaf","id":"a","space":"hologram"}}]}"""
		val layout = assertNotNull(decodeLayoutText(layoutText))

		assertEquals(LeafArea("a", SpaceKind.ElementTree), layout.workspaces.single().root)
	}

	/** The encoded JSON uses the type discriminator and stable space key tokens. */
	@Test
	fun encodedLayoutUsesTypeDiscriminatorAndStableSpaceKeys() {
		val text = saveLayout(defaultLayout())

		assertTrue(text.contains("\"type\":\"split\""))
		assertTrue(text.contains("\"type\":\"leaf\""))
		assertTrue(text.contains("\"space\":\"viewport\""))
		assertTrue(text.contains("\"space\":\"elementtree\""))
	}
}