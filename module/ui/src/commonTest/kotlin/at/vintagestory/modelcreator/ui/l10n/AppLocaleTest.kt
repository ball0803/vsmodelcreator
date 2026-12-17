package at.vintagestory.modelcreator.ui.l10n

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The preferred-language to catalog match used to pick the UI language. */
class AppLocaleTest {
	/** The supported tags used to exercise region and script matching. */
	private val supported = listOf("en", "ja", "ko", "fr", "zh-CN", "zh-TW")

	/** An exact supported tag matches itself. */
	@Test
	fun anExactTagMatchesItself() {
		assertEquals("en", matchUiLanguage(listOf("en"), supported))
		assertEquals("ja", matchUiLanguage(listOf("ja"), supported))
		assertEquals("zh-CN", matchUiLanguage(listOf("zh-CN"), supported))
		assertEquals("zh-TW", matchUiLanguage(listOf("zh-TW"), supported))
	}

	/** A region tag matches its language catalog when no regional catalog exists. */
	@Test
	fun aRegionTagMatchesItsLanguageCatalog() {
		assertEquals("ja", matchUiLanguage(listOf("ja-JP"), supported))
		assertEquals("ko", matchUiLanguage(listOf("ko-KR"), supported))
		assertEquals("fr", matchUiLanguage(listOf("fr-FR"), supported))
		assertEquals("fr", matchUiLanguage(listOf("fr-CA"), supported))
	}

	/** The JVM underscore spelling and case do not matter. */
	@Test
	fun theJvmUnderscoreSpellingAndCaseDoNotMatter() {
		assertEquals("ja", matchUiLanguage(listOf("ja_JP"), supported))
		assertEquals("ko", matchUiLanguage(listOf("KO"), supported))
		assertEquals("fr", matchUiLanguage(listOf("FR_be"), supported))
		assertEquals("zh-CN", matchUiLanguage(listOf("zh_cn"), supported))
	}

	/** The first preferred language with a catalog wins. */
	@Test
	fun theFirstPreferredLanguageWithACatalogWins() {
		assertEquals("ko", matchUiLanguage(listOf("de-DE", "ko-KR", "ja-JP"), supported))
		assertEquals("fr", matchUiLanguage(listOf("de-CH", "fr-CH", "ja-JP"), supported))
	}

	/** No preferred language with a catalog falls back to English. */
	@Test
	fun noCatalogFallsBackToEnglish() {
		assertEquals("en", matchUiLanguage(listOf("pt-BR"), supported))
		assertEquals("en", matchUiLanguage(listOf("de-DE", "es"), supported))
		assertEquals("en", matchUiLanguage(emptyList(), supported))
		assertEquals("en", matchUiLanguage(listOf(""), supported))
	}

	/** Every Chinese tag lands on the catalog of its script. */
	@Test
	fun chineseTagsFindTheirScriptsCatalog() {
		for (simplifiedTag in listOf("zh-CN", "zh_cn", "zh-Hans", "zh-Hans-US", "zh-SG", "zh-MY", "zh", "zh-US")) {
			assertEquals("zh-CN", matchUiLanguage(listOf(simplifiedTag), supported), simplifiedTag)
		}

		for (traditionalTag in listOf("zh-TW", "zh-Hant", "zh-Hant-TW", "zh-HK", "zh-MO", "zh-Hant-SG", "ZH_hk")) {
			assertEquals("zh-TW", matchUiLanguage(listOf(traditionalTag), supported), traditionalTag)
		}
	}

	/** The script fallback never crosses scripts and moves on to the next preferred language. */
	@Test
	fun theScriptFallbackNeverCrossesScripts() {
		assertEquals("zh-TW", matchUiLanguage(listOf("zh-Hant-HK", "ja-JP"), supported))

		val simplifiedOnly = listOf("en", "ja", "zh-CN")

		assertEquals("ja", matchUiLanguage(listOf("zh-Hant", "ja-JP"), simplifiedOnly))
		assertEquals("en", matchUiLanguage(listOf("zh-HK"), simplifiedOnly))
	}

	/** A region catalog outranks the bare language. */
	@Test
	fun aRegionCatalogOutranksTheBareLanguage() {
		val withRegions = listOf("en", "zh", "zh-CN", "zh-TW")

		assertEquals("zh-CN", matchUiLanguage(listOf("zh-CN"), withRegions))
		assertEquals("zh-TW", matchUiLanguage(listOf("zh-Hant-TW"), withRegions))
		assertEquals("zh", matchUiLanguage(listOf("zh-SG"), withRegions))
	}

	/** The match is returned as the catalog spells it. */
	@Test
	fun theMatchIsReturnedAsTheCatalogSpellsIt() {
		assertEquals("zh-CN", matchUiLanguage(listOf("zh_cn"), listOf("en", "zh-CN")))
	}

	/** The shipped endonyms name the fallback language. */
	@Test
	fun theFallbackLanguageIsListedWithItsEndonym() {
		assertTrue(UI_LANGUAGE_ENDONYMS.containsKey(FALLBACK_LOCALE_TAG))
		assertEquals("English", UI_LANGUAGE_ENDONYMS[FALLBACK_LOCALE_TAG])
	}
}