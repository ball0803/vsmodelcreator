package at.vintagestory.modelcreator.ktlint

import com.pinterest.ktlint.rule.engine.api.Code
import com.pinterest.ktlint.rule.engine.api.KtLintRuleEngine
import com.pinterest.ktlint.rule.engine.core.api.RuleProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Drives NoCommandOutsideTablesRule through the real ktlint engine, alone, so each case shows which
 * constructor calls it reads as a command built outside the command tables.
 */
class NoCommandOutsideTablesRuleTest {
	private val engine = KtLintRuleEngine(ruleProviders = setOf(RuleProvider { NoCommandOutsideTablesRule() }))

	/**
	 * Lints a snippet with the rule alone and reduces each violation to where it is.
	 *
	 * @param String code Kotlin source.
	 * @return List<String> One "line:column" per violation.
	 */
	private fun reported(code: String): List<String> {
		val positions = ArrayList<String>()
		engine.lint(Code.fromSnippet(code)) { error -> positions.add("${error.line}:${error.col}") }

		return positions
	}

	@Test
	fun leavesTheCommandTablesAlone() {
		val code =
			"""
			package at.vintagestory.modelcreator.ui.commands

			import at.vintagestory.modelcreator.edit.Command

			internal fun meshCommands() = listOf(Command("mesh.subdivide"), Command("mesh.merge"))
			""".trimIndent()

		assertEquals(emptyList(), reported(code))
	}

	@Test
	fun reportsACommandBuiltInAWidget() {
		val code =
			"""
			package at.vintagestory.modelcreator.ui.outliner

			import at.vintagestory.modelcreator.edit.Command

			internal fun rowMenu() = listOf(Command("outliner.rename"))
			""".trimIndent()

		assertEquals(listOf("5:33"), reported(code))
	}

	@Test
	fun followsAnAliasAndAnOnDemandImport() {
		val aliased =
			"""
			package at.vintagestory.modelcreator.ui.kit

			import at.vintagestory.modelcreator.edit.Command as EditorCommand

			internal val stray = EditorCommand("kit.stray")
			""".trimIndent()
		val onDemand =
			"""
			package at.vintagestory.modelcreator.ui.kit

			import at.vintagestory.modelcreator.edit.*

			internal val stray = Command("kit.stray")
			""".trimIndent()

		assertEquals(listOf("5:22"), reported(aliased))
		assertEquals(listOf("5:22"), reported(onDemand))
	}

	@Test
	fun reportsOneBuiltBesideTheClassItself() {
		val code =
			"""
			package at.vintagestory.modelcreator.edit

			class Command(val id: String)

			internal val fallback = Command("edit.fallback")
			""".trimIndent()

		assertEquals(listOf("5:25"), reported(code))
	}

	@Test
	fun leavesAnotherClassOfTheSameNameAlone() {
		val code =
			"""
			package at.vintagestory.modelcreator.cli

			class Command(val name: String)

			internal val dump = Command("dump")
			""".trimIndent()

		assertEquals(emptyList(), reported(code))
	}

	@Test
	fun leavesAMentionThatBuildsNothingAlone() {
		val code =
			"""
			package at.vintagestory.modelcreator.ui.shell

			import at.vintagestory.modelcreator.edit.Command

			internal fun describe(command: Command): String = command.id

			internal val commands: List<Command> = emptyList()
			""".trimIndent()

		assertEquals(emptyList(), reported(code))
	}
}