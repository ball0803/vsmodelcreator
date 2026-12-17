package at.vintagestory.modelcreator.ui.l10n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The active UI language tag (BCP-47) for the composition, driven by the UI language setting rather than
 * the OS locale.  Descendants that need the raw tag read `LocalAppLocale.current`; string catalog lookups
 * pass it to `UiStrings.catalogFor` or resolve a [UiText].
 */
val LocalAppLocale = staticCompositionLocalOf { FALLBACK_LOCALE_TAG }

/** The settings key holding the UI language tag for a future persisted language preference. */
const val LOCALE_SETTINGS_KEY: String = "localization.locale"

/** The language the UI falls back to when the setting holds none, and when no preferred language matches. */
const val FALLBACK_LOCALE_TAG: String = "en"

/**
 * The UI languages the app ships, in display order, keyed by the BCP-47 tag written to
 * [LOCALE_SETTINGS_KEY].  The values are endonyms shown verbatim whatever the active UI language: a
 * language's own name is identity, not chrome to translate.
 *
 * Only English currently has a catalog, matching `UiStrings`.
 */
val UI_LANGUAGE_ENDONYMS: Map<String, String> =
	linkedMapOf(
		"en" to "English",
	)

/**
 * The catalogs of a language whose catalogs are split by script rather than by language, and which one a tag
 * belongs to when neither its region nor the bare language has a catalog of its own.
 *
 * @property Map byScript Lowercase script subtag to lowercase catalog tag.
 * @property Map byRegion Lowercase region subtag to lowercase catalog tag.
 * @property String languageDefault The catalog tag for a tag with neither a known script nor a known region.
 */
private class ScriptSplitCatalogs(
	val byScript: Map<String, String>,
	val byRegion: Map<String, String>,
	val languageDefault: String,
)

// CLDR's parent locales for Chinese: Traditional is the Hant script and Taiwan, Hong Kong, and Macau;
// Simplified is the Hans script and mainland China, Singapore, and Malaysia, and the default for any other zh.
private val SCRIPT_SPLIT_CATALOGS: Map<String, ScriptSplitCatalogs> =
	mapOf(
		"zh" to
			ScriptSplitCatalogs(
				byScript = mapOf("hant" to "zh-tw", "hans" to "zh-cn"),
				byRegion =
					mapOf(
						"tw" to "zh-tw",
						"hk" to "zh-tw",
						"mo" to "zh-tw",
						"cn" to "zh-cn",
						"sg" to "zh-cn",
						"my" to "zh-cn",
					),
				languageDefault = "zh-cn",
			),
	)

/**
 * The operating system's preferred UI languages as BCP-47 tags, most preferred first; empty when the
 * platform reports none.  The JVM reads the user display and format properties rather than only the
 * process default locale, so the answer does not depend on whether the app has applied its own language.
 *
 * @return List<String> The preferred language tags.
 */
expect fun systemLanguageTags(): List<String>

/**
 * Picks the UI language for a list of preferred language tags: the first preferred tag with a catalog wins.
 * Each tag is tried at its most specific first - the whole tag, then language-region, then the language
 * alone - so a region catalog ("zh-CN") is matched before a bare language one would be.  Last, a language
 * whose catalogs are split by script tries the catalog its script or region belongs to ("zh-Hant-HK" ->
 * "zh-TW").  Underscore separators (the JVM and POSIX spelling) read as hyphens, and case does not matter.
 *
 * @param List<String> preferredTags The preferred language tags, most preferred first.
 * @param Collection<String> supported The tags that have a catalog.
 * @return String The matched supported tag, or [FALLBACK_LOCALE_TAG] when none matches.
 */
fun matchUiLanguage(preferredTags: List<String>, supported: Collection<String>): String {
	val supportedByLowercase = supported.associateBy { tag -> tag.lowercase() }

	for (preferredTag in preferredTags) {
		val subtags = preferredTag.replace('_', '-').lowercase().split('-').filter { subtag -> subtag.isNotEmpty() }
		val language = subtags.firstOrNull()

		if (language == null) {
			continue
		}

		// A region is the two-letter or three-digit subtag after the language (and any four-letter script).
		val region = subtags.drop(1).firstOrNull { subtag -> subtag.length == 2 || (subtag.length == 3 && subtag.all(Char::isDigit)) }
		val script = subtags.drop(1).firstOrNull { subtag -> subtag.length == 4 && subtag.all(Char::isLetter) }
		// A script names the catalog before a region does: zh-Hant-SG is Traditional.
		val scriptSplitCandidate =
			SCRIPT_SPLIT_CATALOGS[language]?.let { catalogs ->
				script?.let(catalogs.byScript::get) ?: region?.let(catalogs.byRegion::get) ?: catalogs.languageDefault
			}
		val candidates = listOfNotNull(subtags.joinToString("-"), region?.let { "$language-$it" }, language, scriptSplitCandidate)

		for (candidate in candidates) {
			supportedByLowercase[candidate]?.let { matched -> return matched }
		}
	}

	return FALLBACK_LOCALE_TAG
}

/**
 * Provides [languageTag] to the subtree and keys the content on it so a language switch recomposes the
 * subtree with the new catalog.  The map-based catalog layer reads [LocalAppLocale], so no process-wide
 * locale override is needed.
 *
 * @param String languageTag The BCP-47 language tag to make active.
 * @param Function content The subtree to render under this locale.
 */
@Composable
fun ProvideAppLocale(languageTag: String, content: @Composable () -> Unit) {
	CompositionLocalProvider(LocalAppLocale provides languageTag) {
		key(languageTag) {
			content()
		}
	}
}