package at.vintagestory.modelcreator.ui.l10n

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The UiText variants resolve literals, catalog entries, numbered arguments, and per-language text. */
class UiTextTest {
	/** The text a plugin might give for one label. */
	private val boneTab = UiText.Localized(linkedMapOf("ja" to "ボーン物理", "en" to "Bone Physics"))

	/** Inline text is shown as it is, whatever the language. */
	@Test
	fun literalTextIsShownVerbatim() {
		assertEquals("Plain label", UiText.Literal("Plain label").textFor("ja"))
	}

	/** A catalog entry reads the English baseline and falls back for languages without a catalog. */
	@Test
	fun catalogTextResolvesFromTheEnglishBaseline() {
		assertEquals("Vintage Story Model Creator", UiText.Catalog("app.title").textFor("en"))
		assertEquals("Vintage Story Model Creator", UiText.Catalog("app.title").textFor("fr"))
		assertEquals("Vintage Story Model Creator", UiText.Catalog("app.title").textFor("en-US"))
	}

	/** Catalog arguments replace the numbered placeholders in order. */
	@Test
	fun catalogArgumentsReplaceNumberedPlaceholders() {
		assertEquals("Mount Animation (5)", UiText.Catalog("keyframes.mountAnimationFrame", listOf("5")).textFor("en"))
		assertEquals("16 x 32 px", UiText.Catalog("texture.chooser.pixelSize", listOf("16", "32")).textFor("en"))
		assertEquals("3 / 8", UiText.Catalog("keyframes.frameIndicator", listOf("3", "8")).textFor("en"))
	}

	/** An unknown catalog key is refused rather than silently shown as its key. */
	@Test
	fun anUnknownCatalogKeyIsRefused() {
		assertFailsWith<NoSuchElementException> { UiText.Catalog("no.such.key").textFor("en") }
	}

	/** The UI language's own entry wins. */
	@Test
	fun theUiLanguagesEntryIsShown() {
		assertEquals("ボーン物理", boneTab.textFor("ja"))
		assertEquals("Bone Physics", boneTab.textFor("en"))
	}

	/** A regional UI tag finds its language's entry, whatever the case. */
	@Test
	fun aRegionalUiTagFindsItsLanguage() {
		assertEquals("ボーン物理", boneTab.textFor("ja-JP"))
		assertEquals("ボーン物理", boneTab.textFor("JA_jp"))
	}

	/** A language with no entry falls back to English. */
	@Test
	fun aMissingLanguageFallsBackToEnglish() {
		assertEquals("Bone Physics", boneTab.textFor("ko"))
	}

	/** With no English entry either, the first entry given is shown. */
	@Test
	fun noEnglishFallsBackToTheFirstEntry() {
		val frenchFirst = UiText.Localized(linkedMapOf("fr" to "Physique des os", "ja" to "ボーン物理"))

		assertEquals("Physique des os", frenchFirst.textFor("ko"))
	}

	/** Text for no language at all is refused when it is made, not when it is shown. */
	@Test
	fun anEmptyMapIsRefused() {
		assertFailsWith<IllegalArgumentException> { UiText.Localized(emptyMap()) }
	}
}