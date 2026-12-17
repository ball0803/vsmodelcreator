package at.vintagestory.modelcreator.ui.l10n

import androidx.compose.runtime.Composable
import at.vintagestory.modelcreator.ui.strings.UiStrings

/**
 * Text shown in the UI that may come from the app's catalog, from outside the catalog, or per language.
 *
 * The sealed hierarchy mirrors Umamo's design but resolves catalog entries through the map-based
 * [UiStrings] catalog rather than generated Compose resources, so non-composable shell state can hold
 * a [Catalog] reference and resolve it against any language tag.
 */
sealed interface UiText {
	/**
	 * A string from [UiStrings], translated by the catalog for the active language.  Placeholders
	 * `{0}`, `{1}`, and so on are replaced from [arguments] in order.
	 *
	 * @property String key The catalog key.
	 * @property List<String> arguments The placeholder values in index order.
	 */
	data class Catalog(val key: String, val arguments: List<String> = emptyList()) : UiText

	/**
	 * Text shown as it is, whatever the UI language.
	 *
	 * @property String text The text.
	 */
	data class Literal(val text: String) : UiText

	/**
	 * Text per UI language, keyed by BCP-47 tags such as "en" or "ja".  The UI language picks its
	 * best matching entry, then English, then the first entry given.
	 *
	 * @property Map<String, String> textsByLanguage The text for each language tag, in the contributor's order.
	 */
	data class Localized(val textsByLanguage: Map<String, String>) : UiText {
		init {
			require(textsByLanguage.isNotEmpty()) { "Localized text needs at least one language" }
		}
	}
}

/**
 * Resolves this text for [languageTag].
 *
 * A [UiText.Catalog] reads its template from the locale-aware [UiStrings] catalog and substitutes its
 * numbered placeholders.  A [UiText.Localized] matches the tag with [matchUiLanguage], then falls back
 * to English and finally to the first entry.
 *
 * @param String languageTag The UI language's BCP-47 tag.
 * @return String The text to show.
 */
fun UiText.textFor(languageTag: String): String =
	when (this) {
		is UiText.Catalog -> substituteArguments(UiStrings.text(key, languageTag), arguments)
		is UiText.Literal -> text
		is UiText.Localized -> localizedTextFor(textsByLanguage, languageTag)
	}

/**
 * This text in the current UI language, following a live language switch through [LocalAppLocale].
 *
 * @return String The text to show.
 */
@Composable
fun UiText.resolve(): String = textFor(LocalAppLocale.current)

/**
 * Picks the entry of a localized text map for [languageTag].
 *
 * @param Map<String, String> textsByLanguage The text for each language tag.
 * @param String languageTag The UI language's BCP-47 tag.
 * @return String The text to show.
 */
private fun localizedTextFor(textsByLanguage: Map<String, String>, languageTag: String): String {
	val matchedTag = matchUiLanguage(listOf(languageTag), textsByLanguage.keys)

	return textsByLanguage[matchedTag] ?: textsByLanguage[FALLBACK_LOCALE_TAG] ?: textsByLanguage.values.first()
}

/**
 * Replaces numbered placeholders in a catalog template with the supplied arguments.
 *
 * @param String template The catalog text holding `{0}`, `{1}`, and so on.
 * @param List<String> arguments The replacement values in index order.
 * @return String The template with every supplied placeholder replaced.
 */
private fun substituteArguments(template: String, arguments: List<String>): String {
	var result = template

	arguments.forEachIndexed { index, argument ->
		result = result.replace("{$index}", argument)
	}

	return result
}