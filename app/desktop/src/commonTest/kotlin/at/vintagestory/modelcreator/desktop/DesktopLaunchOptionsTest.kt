package at.vintagestory.modelcreator.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopLaunchOptionsTest {
	/** Extracts all three recognized token-pair flags from one command line. */
	@Test
	fun allThreeFlagsAreExtractedAsTokenPairs() {
		val options =
			parseDesktopLaunchOptions(
				listOf("-s", "shapes", "-t", "textures", "-f", "model.json"),
			)

		assertEquals("shapes", options.shapePath)
		assertEquals("textures", options.texturePath)
		assertEquals("model.json", options.modelFile)
		assertTrue(options.unknownTokens.isEmpty())
	}

	/** Answers defaults when no arguments are supplied. */
	@Test
	fun anEmptyCommandLineYieldsNoOptions() {
		val options = parseDesktopLaunchOptions(emptyList())

		assertNull(options.shapePath)
		assertNull(options.texturePath)
		assertNull(options.modelFile)
		assertTrue(options.unknownTokens.isEmpty())
	}

	/** Preserves tokens no recognized flag consumed in unknownTokens. */
	@Test
	fun unknownTokensAreSkippedAndRecorded() {
		val options =
			parseDesktopLaunchOptions(
				listOf("extra", "-x", "-s", "shapes", "tail"),
			)

		assertEquals("shapes", options.shapePath)
		assertEquals(listOf("extra", "-x", "tail"), options.unknownTokens)
	}

	/** Skips a trailing flag that has no following argument, as the Java loop did. */
	@Test
	fun aTrailingFlagWithoutAValueIsSkipped() {
		val options =
			parseDesktopLaunchOptions(
				listOf("-s", "shapes", "-t"),
			)

		assertEquals("shapes", options.shapePath)
		assertNull(options.texturePath)
		assertEquals(listOf("-t"), options.unknownTokens)
	}

	/** Keeps the last value when the same flag is repeated. */
	@Test
	fun aRepeatedFlagKeepsItsLastValue() {
		val options =
			parseDesktopLaunchOptions(
				listOf("-s", "first", "-s", "second"),
			)

		assertEquals("second", options.shapePath)
		assertTrue(options.unknownTokens.isEmpty())
	}

	/** Consumes a value that begins with a dash, matching the Java token-pair loop. */
	@Test
	fun aValueBeginningWithADashIsConsumedAsTheFlagValue() {
		val options =
			parseDesktopLaunchOptions(
				listOf("-t", "-s", "shapes"),
			)

		assertEquals("-s", options.texturePath)
		assertNull(options.shapePath)
		assertEquals(listOf("shapes"), options.unknownTokens)
	}

	/** Keeps separate values when the same flag consumes overlapping dash-prefixed tokens. */
	@Test
	fun theModelFileFlagConsumesItsFollowingDashPrefixedValue() {
		val options =
			parseDesktopLaunchOptions(
				listOf("-f", "-unknown"),
			)

		assertEquals("-unknown", options.modelFile)
		assertTrue(options.unknownTokens.isEmpty())
	}
}