package at.vintagestory.modelcreator.ui.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The typed UiStrings properties and the locale-aware lookup layer share one catalog. */
class UiStringsTest {
	/** Typed properties and text() read the same English entries. */
	@Test
	fun typedPropertiesAndTextReadTheSameCatalogEntries() {
		assertEquals(UiStrings.appTitle, UiStrings.text("app.title"))
		assertEquals(UiStrings.menuFile, UiStrings.text("menu.file"))
		assertEquals(UiStrings.dialogConfirmExitTitle, UiStrings.text("dialog.confirmExit.title"))
		assertEquals(UiStrings.statusColorConfigLoaded, UiStrings.text("status.colorConfigLoaded"))
		assertEquals("Vintage Story Model Creator", UiStrings.text("app.title"))
	}

	/** The locale-aware lookup falls back to English for unsupported and regional tags. */
	@Test
	fun textFallsBackToEnglishForUnsupportedAndRegionalTags() {
		assertEquals("File", UiStrings.text("menu.file", "fr"))
		assertEquals("File", UiStrings.text("menu.file", "en-US"))
		assertEquals("File", UiStrings.text("menu.file", "EN_gb"))
		assertEquals(UiStrings.text("menu.file", "en"), UiStrings.catalogFor("fr").getValue("menu.file"))
	}

	/** Parameterized helpers keep their English baseline and numbered-placeholder output. */
	@Test
	fun parameterizedHelpersKeepTheirEnglishOutput() {
		assertEquals("3 / 8", UiStrings.keyframesFrameIndicator(3, 8))
		assertEquals("Mount Animation (5)", UiStrings.keyframesMountAnimationFrame(5))
		assertEquals("16 x 32 px", UiStrings.texturePixelSize(16, 32))
		assertEquals("16 x 32 voxels", UiStrings.textureVoxelSize(16, 32))
	}

	/** Known keys from every catalog section resolve to non-blank text. */
	@Test
	fun representativeKeysFromEverySectionExistInTheCatalog() {
		val sampleKeys =
			listOf(
				"app.title",
				"menu.file",
				"panel.leftKeyframes",
				"panel.elementName",
				"face.rotation.label",
				"keyframes.frameIndicator",
				"animations.duplicateName",
				"attachment.position.increaseAxis",
				"uv.noTexture",
				"texture.chooser.pixelSize",
				"dialog.confirmExit.message",
				"status.saved",
			)

		for (key in sampleKeys) {
			assertTrue(UiStrings.text(key).isNotBlank(), key)
		}
	}

	/** An unknown key is refused rather than silently shown as its key. */
	@Test
	fun anUnknownKeyIsRefused() {
		assertFailsWith<NoSuchElementException> { UiStrings.text("no.such.key") }
	}
}