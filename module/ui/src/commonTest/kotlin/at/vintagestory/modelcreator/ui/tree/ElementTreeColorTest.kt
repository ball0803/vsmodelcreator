package at.vintagestory.modelcreator.ui.tree

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class ElementTreeColorTest {
	/** Resolves a configured color by the lowercased element name. */
	@Test
	fun aConfiguredColorOverridesTheDeterministicFallback() {
		val colorConfig = mapOf("cube" to 0xFFAA3311.toInt())

		assertEquals(Color(0xFFAA3311.toInt()), resolveTreeElementColor("Cube", darkMode = false, colorConfig = colorConfig))
	}

	/** Falls back to the deterministic hashed color when the config has no matching entry. */
	@Test
	fun anUnconfiguredElementFallsBackToTheDeterministicColor() {
		val colorConfig = mapOf("cube" to 0xFFAA3311.toInt())

		assertEquals(
			treeElementColor("Other", darkMode = true),
			resolveTreeElementColor("Other", darkMode = true, colorConfig = colorConfig),
		)
	}

	/** Inherits an ancestor's configured color when the element has no config entry of its own. */
	@Test
	fun aChildInheritsAnAncestorColor() {
		val colorConfig = mapOf("root" to 0xFFAA3311.toInt())

		assertEquals(
			Color(0xFFAA3311.toInt()),
			resolveTreeElementColor(
				elementName = "Child",
				darkMode = false,
				colorConfig = colorConfig,
				ancestorNames = listOf("Root"),
			),
		)
	}

	/** Lets a child's own configured color override the inherited ancestor color. */
	@Test
	fun aChildColorOverridesTheAncestorColor() {
		val colorConfig =
			mapOf(
				"root" to 0xFFAA3311.toInt(),
				"child" to 0xFF1122AA.toInt(),
			)

		assertEquals(
			Color(0xFF1122AA.toInt()),
			resolveTreeElementColor(
				elementName = "Child",
				darkMode = false,
				colorConfig = colorConfig,
				ancestorNames = listOf("Root"),
			),
		)
	}

	/** Uses the nearest configured ancestor when several ancestors carry colors. */
	@Test
	fun theNearestConfiguredAncestorWins() {
		val colorConfig =
			mapOf(
				"root" to 0xFFAA3311.toInt(),
				"middle" to 0xFF3344BB.toInt(),
			)

		assertEquals(
			Color(0xFF3344BB.toInt()),
			resolveTreeElementColor(
				elementName = "Child",
				darkMode = false,
				colorConfig = colorConfig,
				ancestorNames = listOf("Root", "Middle"),
			),
		)
	}
}