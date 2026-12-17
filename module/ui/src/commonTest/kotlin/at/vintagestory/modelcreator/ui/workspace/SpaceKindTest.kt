package at.vintagestory.modelcreator.ui.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pins the space inventory's stable keys, unknown-key fallback, and scope membership. */
class SpaceKindTest {
	/** Every space kind encodes to its stable key string and decodes back unchanged. */
	@Test
	fun everySpaceKindEncodesToItsStableKeyAndDecodesBack() {
		for (kind in SpaceKind.entries) {
			val encoded = LayoutJson.encodeToString(SpaceKindSerializer, kind)

			assertEquals("\"${kind.key}\"", encoded)
			assertEquals(kind, LayoutJson.decodeFromString(SpaceKindSerializer, encoded))
		}
	}

	/** The exact key tokens are the persisted contract and never change accidentally. */
	@Test
	fun theSpaceKeysAreTheStablePersistedTokens() {
		val expectedKeys =
			listOf(
				"viewport",
				"elementtree",
				"element",
				"face",
				"keyframes",
				"keyframechannels",
				"attachmentpoints",
				"uv",
				"textures",
			)

		assertEquals(expectedKeys, SpaceKind.entries.map { kind -> kind.key })
	}

	/** An unknown space key degrades to the safe ElementTree default instead of failing the decode. */
	@Test
	fun anUnknownSpaceKeyFallsBackToElementTree() {
		assertEquals(SpaceKind.ElementTree, LayoutJson.decodeFromString(SpaceKindSerializer, "\"hologram\""))
		assertNull(SpaceKind.fromKey("hologram"))
	}

	/** fromKey resolves every known key and rejects an unknown one. */
	@Test
	fun fromKeyResolvesKnownKeysAndRejectsUnknownOnes() {
		assertEquals(SpaceKind.Viewport, SpaceKind.fromKey("viewport"))
		assertEquals(SpaceKind.AttachmentPoints, SpaceKind.fromKey("attachmentpoints"))
		assertNull(SpaceKind.fromKey("missing"))
	}

	/** The WorkSurfaces scope covers the viewport and UV editor alone. */
	@Test
	fun workSurfacesScopeCoversViewportAndUvOnly() {
		assertTrue(SpaceScope.WorkSurfaces.appliesIn(SpaceKind.Viewport))
		assertTrue(SpaceScope.WorkSurfaces.appliesIn(SpaceKind.UvEditor))
		assertFalse(SpaceScope.WorkSurfaces.appliesIn(SpaceKind.ElementTree))
		assertFalse(SpaceScope.WorkSurfaces.appliesIn(null))
	}

	/** The Panels scope covers every kind except the viewport and UV editor. */
	@Test
	fun panelsScopeCoversEveryNonWorkSurface() {
		assertFalse(SpaceScope.Panels.appliesIn(SpaceKind.Viewport))
		assertFalse(SpaceScope.Panels.appliesIn(SpaceKind.UvEditor))
		assertTrue(SpaceScope.Panels.appliesIn(SpaceKind.Textures))
		assertTrue(SpaceScope.Panels.appliesIn(SpaceKind.ElementInspector))
	}

	/** A named scope matches its kinds, and Everywhere matches everything including null. */
	@Test
	fun namedAndEverywhereScopesApplyAsDeclared() {
		assertTrue(SpaceScope.Everywhere.appliesIn(null))
		assertTrue(SpaceScope.of(SpaceKind.Keyframes, SpaceKind.KeyframeChannels).appliesIn(SpaceKind.Keyframes))
		assertFalse(SpaceScope.of(SpaceKind.Keyframes).appliesIn(SpaceKind.UvEditor))
	}
}