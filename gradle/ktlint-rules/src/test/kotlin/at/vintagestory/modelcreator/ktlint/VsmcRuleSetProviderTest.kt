package at.vintagestory.modelcreator.ktlint

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins the rules the `vsmc` rule set hands the engine, so a rule written but never registered fails here
 * instead of silently never running.
 */
class VsmcRuleSetProviderTest {
	@Test
	fun registersEveryVSModelCreatorRule() {
		val providers = VsmcRuleSetProvider().getRuleProviders()

		assertEquals(
			listOf(
				"vsmc:blank-line-around-control-flow",
				"vsmc:comment-sentence-spacing",
				"vsmc:docblock-tags",
				"vsmc:function-docblock",
				"vsmc:import-boundary",
				"vsmc:no-command-outside-tables",
				"vsmc:no-command-table-export",
				"vsmc:no-comment-emphasis",
				"vsmc:no-fully-qualified-name",
				"vsmc:no-hand-built-command-row",
				"vsmc:no-main-dispatcher",
				"vsmc:no-plan-citation",
				"vsmc:no-print-and-return-gate",
				"vsmc:no-single-letter-name",
				"vsmc:no-unit-only-block",
				"vsmc:session-extension-placement",
				"vsmc:statement-if-braces",
			),
			providers.map { provider -> provider.createNewRuleInstance().ruleId.value },
		)
	}
}