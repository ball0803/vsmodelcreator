package at.vintagestory.modelcreator.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals

class BackdropPathsTest {
	/** Strips the configured shape base directory and the JSON suffix. */
	@Test
	fun aShapeUnderTheBasePathKeepsOnlyItsRelativeSubPath() {
		assertEquals(
			"entity/player/mount",
			deriveBackdropShapePath("/shapes/entity/player/mount.json", "/shapes"),
		)
	}

	/** Strips an assets/shapes marker when the file is outside the configured base path. */
	@Test
	fun aShapeUnderAssetsShapesStripsTheAssetMarker() {
		assertEquals(
			"entity/player/mount",
			deriveBackdropShapePath("/workspace/assets/shapes/entity/player/mount.json", "."),
		)
	}

	/** Normalizes Windows separators into forward slashes. */
	@Test
	fun windowsSeparatorsAreNormalized() {
		assertEquals(
			"entity/mount",
			deriveBackdropShapePath("C:\\shapes\\entity\\mount.json", "C:\\shapes"),
		)
	}
}