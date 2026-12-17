package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the area-tree model, tree helpers, serialization, and the pure structural reducer. */
class WorkspaceModelTest {
	/** The seeded default layout encodes to JSON and decodes back equal. */
	@Test
	fun defaultLayoutRoundTrips() {
		val layout = defaultLayout()
		val decoded = decodeLayoutText(saveLayout(layout))

		assertEquals(layout, decoded)
	}

	/** A deliberately deep nested tree round-trips structurally through both split branches. */
	@Test
	fun deepNestedTreeRoundTrips() {
		val deep =
			InterfaceLayout(
				activeWorkspaceId = "w",
				workspaces =
					listOf(
						Workspace(
							id = "w",
							root =
								SplitNode(
									SplitOrientation.Horizontal,
									0.4f,
									LeafArea("a", SpaceKind.ElementTree),
									SplitNode(
										SplitOrientation.Vertical,
										0.7f,
										LeafArea("b", SpaceKind.Viewport),
										SplitNode(
											SplitOrientation.Horizontal,
											0.25f,
											LeafArea("c", SpaceKind.Keyframes),
											LeafArea("d", SpaceKind.ElementInspector),
										),
									),
								),
						),
					),
			)

		assertEquals(deep, decodeLayoutText(saveLayout(deep)))
	}

	/** An unknown space key decodes to the ElementTree fallback rather than failing the layout. */
	@Test
	fun unknownSpaceKeyFallsBackToElementTree() {
		val json = """{"activeWorkspaceId":"w","workspaces":[{"id":"w","root":{"type":"leaf","id":"a","space":"hologram"}}]}"""
		val decoded = decodeLayoutText(json)

		val leaf = assertIs<LeafArea>(decoded?.workspaces?.single()?.root)

		assertEquals(SpaceKind.ElementTree, leaf.space)
	}

	/** Unknown extra JSON fields are ignored so a layout written by a newer build still loads. */
	@Test
	fun extraUnknownFieldsAreIgnoredOnDecode() {
		val json = """{"activeWorkspaceId":"w","futureField":42,"workspaces":[{"id":"w","root":{"type":"leaf","id":"a","space":"viewport","futureLeaf":true}}]}"""

		assertEquals(
			InterfaceLayout(activeWorkspaceId = "w", workspaces = listOf(Workspace("w", LeafArea("a", SpaceKind.Viewport)))),
			decodeLayoutText(json),
		)
	}

	/** An empty workspace list decodes to null, the signal to seed defaults. */
	@Test
	fun emptyLayoutDecodesToNull() {
		val json = """{"activeWorkspaceId":"x","workspaces":[]}"""

		assertNull(decodeLayoutText(json))
	}

	/** Splitting a leaf keeps its id on one side and mints a fresh sibling inheriting the space. */
	@Test
	fun splitKeepsIdAndInheritsSpace() {
		val root = LeafArea("a", SpaceKind.Viewport)
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.SplitArea("a", SplitOrientation.Vertical)))

		val original = assertIs<LeafArea>(result.first)
		val created = assertIs<LeafArea>(result.second)

		assertEquals("a", original.id, "the original leaf keeps its id")
		assertNotEquals("a", created.id, "the new sibling gets a fresh id")
		assertEquals(SpaceKind.Viewport, created.space, "the new sibling inherits the space")
		assertEquals(SplitOrientation.Vertical, result.orientation)
	}

	/** Splitting with an explicit ratio places the divider at that fraction. */
	@Test
	fun splitHonoursExplicitRatio() {
		val root = LeafArea("a", SpaceKind.Viewport)
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.SplitArea("a", SplitOrientation.Horizontal, 0.3f)))

		assertEquals(0.3f, result.ratio)
		assertEquals("a", assertIs<LeafArea>(result.first).id, "the original keeps its id on the first side")
	}

	/** Switching a leaf's space keeps its id. */
	@Test
	fun switchSpaceKeepsId() {
		val root = LeafArea("a", SpaceKind.Viewport)
		val result = assertIs<LeafArea>(reduce(root, AreaCommand.SwitchSpace("a", SpaceKind.FaceInspector)))

		assertEquals("a", result.id)
		assertEquals(SpaceKind.FaceInspector, result.space)
	}

	/** Closing a leaf collapses its parent split into the surviving sibling and preserves outer nesting. */
	@Test
	fun closeCollapsesParentSplit() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("a", SpaceKind.ElementTree),
				SplitNode(
					SplitOrientation.Vertical,
					0.5f,
					LeafArea("b", SpaceKind.Viewport),
					LeafArea("c", SpaceKind.Keyframes),
				),
			)
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.CloseArea("b")))

		assertEquals(LeafArea("a", SpaceKind.ElementTree), result.first)
		assertEquals(LeafArea("c", SpaceKind.Keyframes), result.second)
	}

	/** Closing the sole leaf of a workspace is refused so a workspace always keeps one area. */
	@Test
	fun closingSoleLeafIsNoOp() {
		val root = LeafArea("a", SpaceKind.Viewport)

		assertEquals(root, reduce(root, AreaCommand.CloseArea("a")))
	}

	/** Closing an unknown leaf leaves the tree unchanged. */
	@Test
	fun closingUnknownLeafIsNoOp() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.Viewport), LeafArea("b", SpaceKind.Keyframes))

		assertEquals(root, reduce(root, AreaCommand.CloseArea("zzz")))
	}

	/** Joining two direct-sibling leaves collapses their parent split to the survivor. */
	@Test
	fun joinDirectSiblingsCollapsesToSurvivor() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.Viewport), LeafArea("b", SpaceKind.ElementTree))

		assertEquals(LeafArea("a", SpaceKind.Viewport), reduce(root, AreaCommand.JoinAreas("a", "b")))
	}

	/** The survivor argument decides who remains regardless of first or second position. */
	@Test
	fun joinHonoursSurvivorRegardlessOfPosition() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.Viewport), LeafArea("b", SpaceKind.ElementTree))

		assertEquals(LeafArea("b", SpaceKind.ElementTree), reduce(root, AreaCommand.JoinAreas("b", "a")))
	}

	/** Joining a nested pair collapses only their split and preserves unrelated nesting. */
	@Test
	fun joinPreservesUnrelatedNesting() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("a", SpaceKind.ElementTree),
				SplitNode(
					SplitOrientation.Vertical,
					0.5f,
					LeafArea("b", SpaceKind.Viewport),
					LeafArea("c", SpaceKind.Keyframes),
				),
			)
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.JoinAreas("b", "c")))

		assertEquals(LeafArea("a", SpaceKind.ElementTree), result.first)
		assertEquals(LeafArea("b", SpaceKind.Viewport), result.second)
	}

	/** Joining two leaves that are not direct siblings is a no-op. */
	@Test
	fun joinNonSiblingsIsNoOp() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("a", SpaceKind.ElementTree),
				SplitNode(
					SplitOrientation.Vertical,
					0.5f,
					LeafArea("b", SpaceKind.Viewport),
					LeafArea("c", SpaceKind.Keyframes),
				),
			)

		assertEquals(root, reduce(root, AreaCommand.JoinAreas("a", "b")))
	}

	/** Joining a leaf with itself is a no-op. */
	@Test
	fun joinSameIdIsNoOp() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.ElementTree), LeafArea("b", SpaceKind.Viewport))

		assertEquals(root, reduce(root, AreaCommand.JoinAreas("a", "a")))
	}

	/** Joining against an unknown id leaves the tree unchanged. */
	@Test
	fun joinUnknownIdIsNoOp() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.ElementTree), LeafArea("b", SpaceKind.Viewport))

		assertEquals(root, reduce(root, AreaCommand.JoinAreas("a", "zzz")))
	}

	/** Docking to the bottom lifts the leaf out, heals its column, and appends a full-width strip. */
	@Test
	fun dockToBottomRelocatesAsFullStrip() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("v", SpaceKind.Viewport),
				SplitNode(
					SplitOrientation.Vertical,
					0.5f,
					LeafArea("o", SpaceKind.ElementTree),
					LeafArea("p", SpaceKind.ElementInspector),
				),
			)
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.DockArea("p", DockEdge.Bottom, 0.3f)))

		assertEquals(SplitOrientation.Vertical, result.orientation)
		assertEquals(0.7f, result.ratio, 0.0001f, "the remainder leads and takes 1 minus strip fraction")
		assertEquals(LeafArea("p", SpaceKind.ElementInspector), result.second, "the docked leaf keeps its id and space")
		val topRow = assertIs<SplitNode>(result.first)

		assertEquals(SplitOrientation.Horizontal, topRow.orientation)
		assertEquals(LeafArea("v", SpaceKind.Viewport), topRow.first)
		assertEquals(LeafArea("o", SpaceKind.ElementTree), topRow.second, "the source column healed to its sibling")
	}

	/** Docking to the top places the docked leaf as the leading full-width child. */
	@Test
	fun dockToTopPlacesStripFirst() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("v", SpaceKind.Viewport), LeafArea("p", SpaceKind.ElementInspector))
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.DockArea("p", DockEdge.Top, 0.3f)))

		assertEquals(SplitOrientation.Vertical, result.orientation)
		assertEquals(0.3f, result.ratio, 0.0001f)
		assertEquals(LeafArea("p", SpaceKind.ElementInspector), result.first)
		assertEquals(LeafArea("v", SpaceKind.Viewport), result.second)
	}

	/** Docking to the left places the docked leaf as the leading full-height child. */
	@Test
	fun dockToLeftPlacesStripFirst() {
		val root = SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("v", SpaceKind.Viewport), LeafArea("p", SpaceKind.ElementTree))
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.DockArea("p", DockEdge.Left, 0.25f)))

		assertEquals(SplitOrientation.Horizontal, result.orientation)
		assertEquals(0.25f, result.ratio, 0.0001f)
		assertEquals(LeafArea("p", SpaceKind.ElementTree), result.first)
		assertEquals(LeafArea("v", SpaceKind.Viewport), result.second)
	}

	/** Docking to the right places the docked leaf as the trailing full-height child. */
	@Test
	fun dockToRightPlacesStripLast() {
		val root = SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("v", SpaceKind.Viewport), LeafArea("p", SpaceKind.ElementTree))
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.DockArea("p", DockEdge.Right, 0.25f)))

		assertEquals(SplitOrientation.Horizontal, result.orientation)
		assertEquals(0.75f, result.ratio, 0.0001f)
		assertEquals(LeafArea("v", SpaceKind.Viewport), result.first)
		assertEquals(LeafArea("p", SpaceKind.ElementTree), result.second)
	}

	/** Docking the workspace's sole area is a no-op. */
	@Test
	fun dockingSoleLeafIsNoOp() {
		val root = LeafArea("a", SpaceKind.Viewport)

		assertEquals(root, reduce(root, AreaCommand.DockArea("a", DockEdge.Right, 0.3f)))
	}

	/** Docking ratios are clamped so neither side shrinks below the minimum ratio. */
	@Test
	fun dockingClampsExtremeRatios() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.Viewport), LeafArea("b", SpaceKind.Keyframes))
		val result = assertIs<SplitNode>(reduce(root, AreaCommand.DockArea("b", DockEdge.Top, 0.001f)))

		assertEquals(MIN_RATIO, result.ratio, 0.0001f)
	}

	/** A command targeting a missing id leaves the tree unchanged. */
	@Test
	fun unknownTargetIsNoOp() {
		val root = SplitNode(SplitOrientation.Horizontal, 0.5f, LeafArea("a", SpaceKind.ElementTree), LeafArea("b", SpaceKind.Viewport))

		assertEquals(root, reduce(root, AreaCommand.SwitchSpace("zzz", SpaceKind.Keyframes)))
	}

	/** withActiveRoot swaps only the active workspace's tree and leaves the others intact. */
	@Test
	fun withActiveRootReplacesOnlyActive() {
		val layout = defaultLayout()
		val replacement = LeafArea("new", SpaceKind.Textures)
		val updated = layout.withActiveRoot(replacement)

		assertEquals(replacement, updated.activeWorkspace()?.root)
		val texturing = updated.workspaces.first { workspace -> workspace.id == "texturing" }

		assertTrue(texturing.root is SplitNode, "the inactive workspace is untouched")
	}

	/** The first qualifying leaf follows tree order, first child before second and left before right. */
	@Test
	fun firstQualifyingLeafFollowsTreeOrder() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("tree", SpaceKind.ElementTree), LeafArea("uv", SpaceKind.UvEditor)),
				LeafArea("view", SpaceKind.Viewport),
			)

		assertEquals("uv", root.firstLeafOrNull { leaf -> leaf.space in setOf(SpaceKind.UvEditor, SpaceKind.Viewport) }?.id)
		assertEquals("view", root.firstLeafOrNull { leaf -> leaf.space == SpaceKind.Viewport }?.id)
		assertNull(root.firstLeafOrNull { leaf -> leaf.space == SpaceKind.Textures })
	}

	/** leafAreaIds lists every leaf id in tree order. */
	@Test
	fun leafAreaIdsListsLeavesInTreeOrder() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("a", SpaceKind.Keyframes), LeafArea("b", SpaceKind.UvEditor)),
				LeafArea("c", SpaceKind.Viewport),
			)

		assertEquals(listOf("a", "b", "c"), root.leafAreaIds())
		assertEquals(listOf("solo"), LeafArea("solo", SpaceKind.Viewport).leafAreaIds())
	}

	/** containsLeaf finds a leaf at any depth and rejects an absent id. */
	@Test
	fun containsLeafFindsLeavesAnywhere() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("a", SpaceKind.Viewport),
				SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("b", SpaceKind.ElementTree), LeafArea("c", SpaceKind.Textures)),
			)

		assertTrue(root.containsLeaf("a"))
		assertTrue(root.containsLeaf("c"))
		assertFalse(root.containsLeaf("zzz"))
		assertTrue(LeafArea("solo", SpaceKind.Viewport).containsLeaf("solo"))
	}

	/** areDirectSiblings matches only leaves that are the two direct children of one split. */
	@Test
	fun areDirectSiblingsIdentifiesSiblingLeavesOnly() {
		val root =
			SplitNode(
				SplitOrientation.Horizontal,
				0.5f,
				LeafArea("a", SpaceKind.Viewport),
				SplitNode(SplitOrientation.Vertical, 0.5f, LeafArea("b", SpaceKind.ElementTree), LeafArea("c", SpaceKind.Keyframes)),
			)

		assertTrue(areDirectSiblings(root, "b", "c"))
		assertTrue(areDirectSiblings(root, "c", "b"))
		assertFalse(areDirectSiblings(root, "a", "b"))
		assertFalse(areDirectSiblings(LeafArea("solo", SpaceKind.Viewport), "solo", "solo"))
	}
}