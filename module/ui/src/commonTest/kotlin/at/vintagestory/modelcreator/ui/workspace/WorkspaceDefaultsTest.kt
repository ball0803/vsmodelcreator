package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the seeded default workspaces, the id helpers, the cloner, and the unique-name helper. */
class WorkspaceDefaultsTest {
	/** The default layout seeds the three built-in workspaces in order with modelling active. */
	@Test
	fun defaultLayoutSeedsThreeBuiltInWorkspaces() {
		val layout = defaultLayout()

		assertEquals("modelling", layout.activeWorkspaceId)
		assertEquals(listOf("modelling", "texturing", "animation"), layout.workspaces.map { workspace -> workspace.id })
		assertTrue(layout.workspaces.all { workspace -> workspace.name == null }, "built-ins carry no literal name")
	}

	/** Modelling matches the classic three-column shape with the requested effective proportions. */
	@Test
	fun defaultModellingWorkspaceMatchesTheClassicThreeColumns() {
		val root = assertIs<SplitNode>(defaultLayout().workspaces.first { workspace -> workspace.id == "modelling" }.root)

		assertEquals(SplitOrientation.Horizontal, root.orientation)
		assertEquals(0.2f, root.ratio, 0.0001f)
		val leftColumn = assertIs<SplitNode>(root.first)

		assertEquals(SplitOrientation.Vertical, leftColumn.orientation)
		assertEquals(0.55f, leftColumn.ratio, 0.0001f)
		assertEquals(SpaceKind.Keyframes, assertIs<LeafArea>(leftColumn.first).space)
		assertEquals(SpaceKind.UvEditor, assertIs<LeafArea>(leftColumn.second).space)
		val viewportAndRight = assertIs<SplitNode>(root.second)

		assertEquals(SplitOrientation.Horizontal, viewportAndRight.orientation)
		val viewportShare = (1f - root.ratio) * viewportAndRight.ratio

		assertEquals(0.55f, viewportShare, 0.0001f)
		assertEquals(SpaceKind.Viewport, assertIs<LeafArea>(viewportAndRight.first).space)
		val rightColumn = assertIs<SplitNode>(viewportAndRight.second)

		assertEquals(SplitOrientation.Vertical, rightColumn.orientation)
		assertEquals(0.5f, rightColumn.ratio, 0.0001f)
		assertEquals(SpaceKind.ElementTree, assertIs<LeafArea>(rightColumn.first).space)
		assertEquals(SpaceKind.ElementInspector, assertIs<LeafArea>(rightColumn.second).space)
	}

	/** Texturing puts UV on the left, the viewport in the middle, and Textures/FaceInspector/ElementTree right. */
	@Test
	fun defaultTexturingWorkspaceHasTheExpectedColumns() {
		val root = assertIs<SplitNode>(defaultLayout().workspaces.first { workspace -> workspace.id == "texturing" }.root)

		assertEquals(SplitOrientation.Horizontal, root.orientation)
		assertEquals(SpaceKind.UvEditor, assertIs<LeafArea>(root.first).space)
		val viewportAndRight = assertIs<SplitNode>(root.second)

		assertEquals(SpaceKind.Viewport, assertIs<LeafArea>(viewportAndRight.first).space)
		val rightColumn = assertIs<SplitNode>(viewportAndRight.second)

		assertEquals(SplitOrientation.Vertical, rightColumn.orientation)
		assertEquals(SpaceKind.Textures, assertIs<LeafArea>(rightColumn.first).space)
		val inspectorAndTree = assertIs<SplitNode>(rightColumn.second)

		assertEquals(SplitOrientation.Vertical, inspectorAndTree.orientation)
		assertEquals(SpaceKind.FaceInspector, assertIs<LeafArea>(inspectorAndTree.first).space)
		assertEquals(SpaceKind.ElementTree, assertIs<LeafArea>(inspectorAndTree.second).space)
	}

	/** Animation puts Keyframes on the left, the viewport in the middle, and ElementTree/KeyframeChannels right. */
	@Test
	fun defaultAnimationWorkspaceHasTheExpectedColumns() {
		val root = assertIs<SplitNode>(defaultLayout().workspaces.first { workspace -> workspace.id == "animation" }.root)

		assertEquals(SplitOrientation.Horizontal, root.orientation)
		assertEquals(SpaceKind.Keyframes, assertIs<LeafArea>(root.first).space)
		val viewportAndRight = assertIs<SplitNode>(root.second)

		assertEquals(SpaceKind.Viewport, assertIs<LeafArea>(viewportAndRight.first).space)
		val rightColumn = assertIs<SplitNode>(viewportAndRight.second)

		assertEquals(SplitOrientation.Vertical, rightColumn.orientation)
		assertEquals(SpaceKind.ElementTree, assertIs<LeafArea>(rightColumn.first).space)
		assertEquals(SpaceKind.KeyframeChannels, assertIs<LeafArea>(rightColumn.second).space)
	}

	/** Every default layout call mints fresh area ids, with no duplicates within or across layouts. */
	@Test
	fun defaultLayoutMintsFreshAreaIdsEverywhere() {
		val firstLayout = defaultLayout()
		val secondLayout = defaultLayout()
		val firstIds = firstLayout.workspaces.flatMap { workspace -> workspace.root.leafAreaIds() }
		val secondIds = secondLayout.workspaces.flatMap { workspace -> workspace.root.leafAreaIds() }

		assertEquals(14, firstIds.size)
		assertEquals(firstIds.size, firstIds.toSet().size, "no duplicate id within one layout")
		assertTrue((firstIds + secondIds).toSet().size == firstIds.size + secondIds.size, "a second call mints fresh ids")
	}

	/** Cloning a tree preserves orientation, ratio, and spaces while minting fresh leaf ids. */
	@Test
	fun cloneAreaTreeMintsFreshLeafIdsAndPreservesShape() {
		val original =
			SplitNode(
				orientation = SplitOrientation.Horizontal,
				ratio = 0.4f,
				first = LeafArea("a", SpaceKind.UvEditor),
				second = LeafArea("b", SpaceKind.Viewport),
			)
		val clone = assertIs<SplitNode>(cloneAreaTree(original))

		assertEquals(original.orientation, clone.orientation)
		assertEquals(original.ratio, clone.ratio)
		val originalFirst = assertIs<LeafArea>(original.first)
		val cloneFirst = assertIs<LeafArea>(clone.first)

		assertEquals(originalFirst.space, cloneFirst.space, "the space kind is preserved")
		assertNotEquals(originalFirst.id, cloneFirst.id, "the leaf id is freshly minted")
		assertNotEquals(assertIs<LeafArea>(original.second).id, assertIs<LeafArea>(clone.second).id)
	}

	/** uniqueWorkspaceName returns a free base unchanged and otherwise appends the lowest free suffix. */
	@Test
	fun uniqueWorkspaceNameAppendsLowestFreeSuffix() {
		val existing =
			listOf(
				Workspace(id = "one", root = LeafArea("leaf-one", SpaceKind.Viewport), name = "Workspace"),
				Workspace(id = "two", root = LeafArea("leaf-two", SpaceKind.Viewport), name = "Workspace 2"),
			)

		assertEquals("Workspace 3", uniqueWorkspaceName("Workspace", existing))
		assertEquals("Textures", uniqueWorkspaceName("Textures", existing), "a free name is unchanged")
	}

	/** Built-in names are null and never count as taken, so a literal name may match a built-in id. */
	@Test
	fun uniqueWorkspaceNameIgnoresBuiltInsWithNullNames() {
		val layout = defaultLayout()

		assertEquals("modelling", uniqueWorkspaceName("modelling", layout.workspaces))
	}

	/** newAreaId and newWorkspaceId mint distinct tokens with their prefixes. */
	@Test
	fun idHelpersMintDistinctPrefixedTokens() {
		val areaIds = List(20) { newAreaId() }
		val workspaceIds = List(20) { newWorkspaceId() }

		assertEquals(areaIds.size, areaIds.toSet().size)
		assertEquals(workspaceIds.size, workspaceIds.toSet().size)
		assertTrue(areaIds.all { id -> id.startsWith("area-") })
		assertTrue(workspaceIds.all { id -> id.startsWith("ws-") })
		assertNull(defaultLayout().workspaces.first().name)
	}
}