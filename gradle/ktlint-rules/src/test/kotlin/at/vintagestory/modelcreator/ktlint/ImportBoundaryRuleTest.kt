package at.vintagestory.modelcreator.ktlint

import com.pinterest.ktlint.rule.engine.api.Code
import com.pinterest.ktlint.rule.engine.api.KtLintRuleEngine
import com.pinterest.ktlint.rule.engine.core.api.RuleProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Drives ImportBoundaryRule through the real ktlint engine, alone, one boundary of its table at a time.
 */
class ImportBoundaryRuleTest {
	private val engine = KtLintRuleEngine(ruleProviders = setOf(RuleProvider { ImportBoundaryRule() }))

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
	fun theEditRootImportsNoneOfItsSubpackages() {
		val root =
			"""
			package at.vintagestory.modelcreator.edit

			import at.vintagestory.modelcreator.edit.mesh.withMeshUvs
			import at.vintagestory.modelcreator.runtime.model.Model
			""".trimIndent()
		val subpackage =
			"""
			package at.vintagestory.modelcreator.edit.mesh

			import at.vintagestory.modelcreator.edit.EditorSession
			import at.vintagestory.modelcreator.edit.transform.ModalTransformCapture
			""".trimIndent()

		assertEquals(listOf("3:1"), reported(root))
		assertEquals(emptyList(), reported(subpackage))
	}

	@Test
	fun theRendererImportsNoDocumentFormat() {
		val code =
			"""
			package at.vintagestory.modelcreator.render.device

			import at.vintagestory.modelcreator.format.document.VsmcDocument
			import at.vintagestory.modelcreator.format.vsmc.VsmcCodec
			import at.vintagestory.modelcreator.format.png.PngCodec
			import at.vintagestory.modelcreator.format.raster.RasterImage
			""".trimIndent()

		assertEquals(listOf("3:1", "4:1"), reported(code))
	}

	@Test
	fun aPackageUnderTheRendererIsBoundTheSame() {
		val code =
			"""
			package at.vintagestory.modelcreator.render.mesh

			import at.vintagestory.modelcreator.format.document.VsmcDocument
			""".trimIndent()

		assertEquals(listOf("3:1"), reported(code))
	}

	@Test
	fun noPackageImportsAnotherInterfaceToolkit() {
		val library =
			"""
			package at.vintagestory.modelcreator.ui.kit

			import javax.swing.JFrame
			import javafx.scene.Scene
			import org.eclipse.swt.widgets.Shell
			import imgui.ImGui
			import java.awt.Toolkit
			""".trimIndent()
		val application =
			"""
			package at.vintagestory.modelcreator.desktop

			import javax.swing.JFrame
			""".trimIndent()

		assertEquals(listOf("3:1", "4:1", "5:1", "6:1"), reported(library))
		assertEquals(listOf("3:1"), reported(application))
	}

	@Test
	fun aPackageNoBoundaryBindsIsLeftAlone() {
		val code =
			"""
			package org.example.tool

			import javax.swing.JFrame
			import at.vintagestory.modelcreator.format.document.VsmcDocument
			""".trimIndent()

		assertEquals(emptyList(), reported(code))
	}
}