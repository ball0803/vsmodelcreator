package at.vintagestory.modelcreator.ui.action

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CommandSearchTest {
	private data class Entry(val id: String, val label: String)

	@Test
	fun rankingOrdersPrefixBeforeWordStartBeforeSubstringBeforeId() {
		val entries =
			listOf(
				Entry("command", "Command"),
				Entry("ui.save", "Command"),
				Entry("auto", "AutoSave"),
				Entry("word", "Open Save"),
				Entry("prefix", "Save"),
			)

		val ranked = rankCommandMatches(entries, "save", labelOf = { entry -> entry.label }, idOf = { entry -> entry.id })

		assertEquals(listOf("prefix", "word", "auto", "ui.save"), ranked.take(4).map { entry -> entry.id })
	}

	@Test
	fun tiesBreakByLabelAlphabetically() {
		val entries =
			listOf(
				Entry("first", "Save As"),
				Entry("second", "Save"),
				Entry("third", "Save All"),
			)

		val ranked = rankCommandMatches(entries, "save", labelOf = { entry -> entry.label }, idOf = { entry -> entry.id })

		assertEquals(listOf("Save", "Save All", "Save As"), ranked.map { entry -> entry.label })
	}

	@Test
	fun matchingIsCaseInsensitiveAndUnknownQueriesDrop() {
		val entries = listOf(Entry("palette", "Command Palette"))

		assertEquals(1, commandMatchScore("Command Palette", "palette", "palette"))
		assertEquals(2, commandMatchScore("Command Palette", "palette", "mand"))
		assertEquals(3, commandMatchScore("Command Palette", "ui.command.palette", "ui.command"))
		assertNull(commandMatchScore("Command Palette", "palette", "zzz"))
		assertEquals(1, rankCommandMatches(entries, "PALETTE", labelOf = { entry -> entry.label }, idOf = { entry -> entry.id }).size)
	}
}