package at.vintagestory.modelcreator.format.colorconfig

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ColorConfigCodecTest {
	/** Decodes a commented color configuration with lowercased element keys. */
	@Test
	fun aColorConfigurationDecodesItsEntriesWithLowercasedKeys() {
		val text =
			"""
			{
				// Test comment
				"Cube2": "#af6ba4",
				"Cube4": "#961870",
			}
			""".trimIndent()
		val colorConfig = ColorConfigCodec.decode(text)

		assertEquals(
			mapOf("cube2" to 0xFFAF6BA4.toInt(), "cube4" to 0xFF961870.toInt()),
			colorConfig.colors,
		)
		assertTrue(colorConfig.warnings.isEmpty())
	}

	/** Accepts every literal form that Java's Color.decode accepted. */
	@Test
	fun colorValuesAcceptTheJavaColorDecodeLiteralForms() {
		val text =
			"""
			{
				"hash": "#010203",
				"hex": "0x010203",
				"upperHex": "0X010203",
				"decimal": "66051",
				"octal": "010",
				"highBits": "#12345678",
				"negative": "-1",
				"number": 66051
			}
			""".trimIndent()
		val colorConfig = ColorConfigCodec.decode(text)

		assertEquals(0xFF010203.toInt(), colorConfig.colors["hash"])
		assertEquals(0xFF010203.toInt(), colorConfig.colors["hex"])
		assertEquals(0xFF010203.toInt(), colorConfig.colors["upperhex"])
		assertEquals(0xFF010203.toInt(), colorConfig.colors["decimal"])
		assertEquals(0xFF000008.toInt(), colorConfig.colors["octal"])
		assertEquals(0xFF345678.toInt(), colorConfig.colors["highbits"])
		assertEquals(0xFFFFFFFF.toInt(), colorConfig.colors["negative"])
		assertEquals(0xFF010203.toInt(), colorConfig.colors["number"])
		assertTrue(colorConfig.warnings.isEmpty())
	}

	/** Skips invalid entries with warnings while keeping the valid entries. */
	@Test
	fun invalidColorEntriesAreSkippedWithWarnings() {
		val text =
			"""
			{
				"Good": "#010203",
				"Bad": "not-a-color",
				"Null": null,
				"Nested": { "value": "#010203" }
			}
			""".trimIndent()
		val colorConfig = ColorConfigCodec.decode(text)

		assertEquals(mapOf("good" to 0xFF010203.toInt()), colorConfig.colors)
		assertEquals(3, colorConfig.warnings.size)
	}

	/** Reports malformed JSON as a warning and an empty configuration. */
	@Test
	fun malformedJsonYieldsAnEmptyConfigurationWithAWarning() {
		val colorConfig = ColorConfigCodec.decode("{ \"Cube\": ")

		assertTrue(colorConfig.colors.isEmpty())
		assertEquals(1, colorConfig.warnings.size)
	}

	/** Reports a non-object JSON value as a warning and an empty configuration. */
	@Test
	fun aNonObjectJsonValueYieldsAnEmptyConfigurationWithAWarning() {
		val colorConfig = ColorConfigCodec.decode("[ \"#010203\" ]")

		assertTrue(colorConfig.colors.isEmpty())
		assertEquals(1, colorConfig.warnings.size)
	}

	/** Keeps the last entry when keys collapse to the same lowercased name. */
	@Test
	fun duplicateKeysAfterLowercasingKeepTheLastEntry() {
		val text =
			"""
			{
				"Cube": "#010203",
				"cube": "#040506"
			}
			""".trimIndent()
		val colorConfig = ColorConfigCodec.decode(text)

		assertEquals(mapOf("cube" to 0xFF040506.toInt()), colorConfig.colors)
		assertTrue(colorConfig.warnings.isEmpty())
	}

	/** Decodes an empty JSON object into an empty configuration with no warnings. */
	@Test
	fun anEmptyJsonObjectYieldsAnEmptyConfiguration() {
		val colorConfig = ColorConfigCodec.decode("{}")

		assertTrue(colorConfig.colors.isEmpty())
		assertTrue(colorConfig.warnings.isEmpty())
	}
}