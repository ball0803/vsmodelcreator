package at.vintagestory.modelcreator.ui.l10n

import java.util.Locale

/**
 * The desktop JVM's preferred display language tags, read from the `user.*` display properties the JVM
 * fills from the operating system at startup, then from the JVM default locale where those are unset.
 * `Locale.setDefault` never rewrites the system properties, so the answer stays independent of any
 * process locale the app applies.  The JVM reports a single preferred language rather than the whole
 * OS preference list.
 *
 * @return List<String> The preferred language tags, most preferred first, or empty when unset.
 */
actual fun systemLanguageTags(): List<String> {
	val tags = linkedSetOf<String>()
	val propertyLanguage = systemProperty("user.language.display") ?: systemProperty("user.language")

	if (propertyLanguage != null) {
		val propertyScript = systemProperty("user.script.display") ?: systemProperty("user.script")
		val propertyRegion = systemProperty("user.country.display") ?: systemProperty("user.country") ?: systemProperty("user.region")
		tags.add(listOfNotNull(propertyLanguage, propertyScript, propertyRegion).joinToString("-"))
	}

	for (locale in listOf(Locale.getDefault(Locale.Category.DISPLAY), Locale.getDefault())) {
		val languageTag = locale.toLanguageTag()

		if (languageTag.isNotBlank() && languageTag != "und") {
			tags.add(languageTag)
		}
	}

	return tags.toList()
}

/**
 * Reads one system property, treating a blank value as unset.
 *
 * @param String name The property name.
 * @return String? The value, or null when it is unset or blank.
 */
private fun systemProperty(name: String): String? = System.getProperty(name)?.takeIf { value -> value.isNotBlank() }