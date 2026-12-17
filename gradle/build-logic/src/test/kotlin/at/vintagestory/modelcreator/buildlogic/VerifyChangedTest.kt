package at.vintagestory.modelcreator.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VerifyChangedTest {
	private val jvmTasks = setOf("jvmTest", "compileTestKotlinJvm", "compileKotlinJvm", "ktlintCheck")
	private val applicationTasks = setOf("compileKotlinJvm", "ktlintCheck")

	// The shape of the real graph, cut down: four libraries and two applications, one of which has no tests.
	private val modules =
		listOf(
			ModuleFacts(":geometry", "module/geometry", jvmTasks, emptySet()),
			ModuleFacts(":runtime", "module/runtime", jvmTasks, emptySet()),
			ModuleFacts(":edit", "module/edit", jvmTasks, setOf(":runtime", ":geometry")),
			ModuleFacts(":ui", "module/ui", jvmTasks, setOf(":runtime", ":edit")),
			ModuleFacts(":desktop", "app/desktop", jvmTasks, setOf(":ui", ":edit", ":runtime")),
			ModuleFacts(":cli", "app/cli", applicationTasks, setOf(":runtime")),
		)

	@Test
	fun nothingChangedMeansNothingRuns() {
		val plan = planVerification(emptyList(), modules)

		assertEquals(emptyList(), plan.taskPaths)
		assertFalse(plan.ruleSetTests)
		assertFalse(plan.buildLogicTests)
		assertEquals(listOf("verifyChanged: no changed or untracked files, so there is nothing to verify"), plan.report)
	}

	@Test
	fun aTestOnlyChangeRunsThatModulesTestsAndCompilesNoDependent() {
		val plan = planVerification(listOf("module/edit/src/jvmTest/kotlin/at/vintagestory/modelcreator/edit/SessionTest.kt"), modules)

		assertEquals(listOf(":checkCommonSourcePurity", ":edit:jvmTest", ":edit:ktlintCheck"), plan.taskPaths)
		assertEquals(listOf("verifyChanged: 1 changed or untracked files", "  :edit (jvmTest): jvmTest"), plan.report)
	}

	@Test
	fun aMainChangeCompilesEveryDependentAndItsTests() {
		val plan = planVerification(listOf("module/edit/src/commonMain/kotlin/at/vintagestory/modelcreator/edit/EditorSession.kt"), modules)

		assertEquals(
			listOf(":checkCommonSourcePurity", ":desktop:compileTestKotlinJvm", ":edit:jvmTest", ":edit:ktlintCheck", ":ui:compileTestKotlinJvm"),
			plan.taskPaths,
		)
		assertEquals("  compiled because they depend on changed main sources: :desktop, :ui", plan.report.last())
	}

	@Test
	fun aCommonSourceSetChangeRunsThatModulesTests() {
		val plan = planVerification(listOf("module/geometry/src/commonTest/kotlin/at/vintagestory/modelcreator/geometry/Vec3fTest.kt"), modules)

		assertEquals(listOf(":checkCommonSourcePurity", ":geometry:jvmTest", ":geometry:ktlintCheck"), plan.taskPaths)
	}

	@Test
	fun aJvmSourceSetChangeReachesTheDependentsOfADependent() {
		val plan = planVerification(listOf("module/runtime/src/jvmMain/kotlin/at/vintagestory/modelcreator/runtime/Clock.kt"), modules)

		assertTrue(":runtime:jvmTest" in plan.taskPaths)
		// The dependents of a changed dependent are reached too.
		assertTrue(":desktop:compileTestKotlinJvm" in plan.taskPaths)
		assertTrue(":edit:compileTestKotlinJvm" in plan.taskPaths)
		assertTrue(":ui:compileTestKotlinJvm" in plan.taskPaths)
		assertTrue(":cli:compileKotlinJvm" in plan.taskPaths)
	}

	@Test
	fun aModulesBuildScriptCountsAsTheWholeModule() {
		val plan = planVerification(listOf("module/runtime/build.gradle.kts"), modules)

		assertTrue(plan.taskPaths.containsAll(listOf(":runtime:jvmTest", ":runtime:ktlintCheck", ":checkModuleBoundaries")))
		assertTrue(":ui:compileTestKotlinJvm" in plan.taskPaths)
		assertEquals("  :runtime (build): jvmTest", plan.report[1])
	}

	@Test
	fun aChangeThatCanMoveTheModuleGraphChecksTheBoundaries() {
		assertTrue(":checkModuleBoundaries" in planVerification(listOf("module/edit/build.gradle.kts"), modules).taskPaths)
		assertTrue(":checkModuleBoundaries" in planVerification(listOf("settings.gradle.kts"), modules).taskPaths)
		assertEquals(listOf(":checkModuleBoundaries"), planVerification(listOf("gradle/module-dependencies.txt"), modules).taskPaths)
		assertFalse(":checkModuleBoundaries" in planVerification(listOf("module/edit/src/commonMain/kotlin/at/vintagestory/modelcreator/edit/EditorSession.kt"), modules).taskPaths)
	}

	@Test
	fun anApplicationWithoutTestsIsCompiled() {
		val plan = planVerification(listOf("app/cli/src/jvmMain/kotlin/at/vintagestory/modelcreator/cli/Main.kt"), modules)

		assertEquals(listOf(":checkCommonSourcePurity", ":cli:compileKotlinJvm", ":cli:ktlintCheck"), plan.taskPaths)
	}

	@Test
	fun aRuleSetChangeLintsEverythingAndRunsTheRuleSetsTests() {
		val plan = planVerification(listOf("gradle/ktlint-rules/src/main/kotlin/at/vintagestory/modelcreator/ktlint/StatementIfBracesRule.kt"), modules)

		assertEquals(listOf(":cli:ktlintCheck", ":desktop:ktlintCheck", ":edit:ktlintCheck", ":geometry:ktlintCheck", ":ktlintCheck", ":runtime:ktlintCheck", ":ui:ktlintCheck"), plan.taskPaths)
		assertTrue(plan.ruleSetTests)
		assertFalse(plan.buildLogicTests)
	}

	@Test
	fun aBuildLogicChangeVerifiesEveryModule() {
		val plan = planVerification(listOf("gradle/build-logic/src/main/kotlin/vsmc.test-corpus.gradle.kts"), modules)

		assertTrue(plan.taskPaths.containsAll(listOf(":geometry:jvmTest", ":runtime:jvmTest", ":edit:jvmTest", ":ui:jvmTest", ":desktop:jvmTest", ":cli:compileKotlinJvm", ":checkCommonSourcePurity")))
		// The rule set's tests are what lint the build logic, so both sets of tests run.
		assertTrue(plan.ruleSetTests)
		assertTrue(plan.buildLogicTests)
		assertEquals("  the build itself changed, so every module is verified", plan.report[1])
	}

	@Test
	fun aRootScriptChangeLintsTheRootAndVerifiesEveryModule() {
		val plan = planVerification(listOf("settings.gradle.kts"), modules)

		assertTrue(":ktlintCheck" in plan.taskPaths)
		assertTrue(":ui:jvmTest" in plan.taskPaths)
		assertFalse(plan.buildLogicTests)
	}

	@Test
	fun aFileNoTaskCoversIsNamed() {
		val plan = planVerification(listOf("docs/format/VSMC.md", "module/edit/src/jvmTest/kotlin/at/vintagestory/modelcreator/edit/SessionTest.kt"), modules)

		assertEquals("  no task covers: docs/format/VSMC.md", plan.report.last())
		assertEquals(emptyList(), planVerification(listOf("README.md"), modules).taskPaths)
	}
}