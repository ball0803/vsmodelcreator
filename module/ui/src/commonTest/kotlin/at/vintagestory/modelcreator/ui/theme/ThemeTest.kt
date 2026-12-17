package at.vintagestory.modelcreator.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeTest {
	/** Keeps explicit light mode light even when the system reports dark. */
	@Test
	fun lightModeIgnoresTheSystemAppearance() {
		assertFalse(editorUsesDarkScheme("light", systemIsDark = true))
	}

	/** Keeps explicit dark mode dark even when the system reports light. */
	@Test
	fun darkModeIgnoresTheSystemAppearance() {
		assertTrue(editorUsesDarkScheme("dark", systemIsDark = false))
	}

	/** Follows the system appearance in system mode. */
	@Test
	fun systemModeFollowsTheSystemAppearance() {
		assertTrue(editorUsesDarkScheme("system", systemIsDark = true))
		assertFalse(editorUsesDarkScheme("system", systemIsDark = false))
	}

	/** Falls back to the dark scheme for an unknown mode string. */
	@Test
	fun anUnknownModeFallsBackToDark() {
		assertTrue(editorUsesDarkScheme("sepia", systemIsDark = false))
	}

	/** Maps the legacy token names onto the design-system roles. */
	@Test
	fun legacyPaletteMapsOldTokenNamesOntoTheDesignSystemRoles() {
		val legacy = editorLightColors.toEditorColors()

		assertEquals(editorLightColors.windowBackground, legacy.background)
		assertEquals(editorLightColors.panelBackground, legacy.panel)
		assertEquals(editorLightColors.controlBackground, legacy.panelAlt)
		assertEquals(editorLightColors.panelBorder, legacy.border)
		assertEquals(editorLightColors.textMuted, legacy.mutedText)
		assertEquals(editorLightColors.accentText, legacy.onAccent)
		assertEquals(editorLightColors.signalBad, legacy.danger)
		assertEquals(editorLightColors.rowHover, legacy.menuHighlight)
	}
}