package at.vintagestory.modelcreator.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals

class AutoWindPresetTest {
	/** Pins every auto-wind preset mode to the value the Java GuiMenu action listener passed. */
	@Test
	fun autoWindPresetsMatchTheJavaGuiMenuModeNumbers() {
		assertEquals(2, AutoWindPreset.NORMAL.mode)
		assertEquals(1, AutoWindPreset.WEAK.mode)
		assertEquals(4, AutoWindPreset.BEND.mode)
		assertEquals(5, AutoWindPreset.TALL_BEND.mode)
		assertEquals(9, AutoWindPreset.WEAK_NO_BEND.mode)
		assertEquals(-1, AutoWindPreset.WEAK_BEND.mode)
		assertEquals(0, AutoWindPreset.ALL_OFF.mode)
		assertEquals(7, AutoWindPreset.EXTRA_WEAK.mode)
	}
}