package at.vintagestory.modelcreator.ui.kit.field

import at.vintagestory.modelcreator.ui.theme.editorDarkColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyedFieldStateTest {
	/** Resolves the themed outline tint for every keyed state and none for an unkeyed field. */
	@Test
	fun keyedStateTintMapsToThemedColorTokens() {
		val colors = editorDarkColors

		assertNull(KeyedFieldState.None.tint(colors))
		assertEquals(colors.keyedOnKey, KeyedFieldState.OnKey.tint(colors))
		assertEquals(colors.keyedBetween, KeyedFieldState.BetweenKeys.tint(colors))
		assertEquals(colors.keyedModified, KeyedFieldState.ModifiedUnkeyed.tint(colors))
	}

	/** Resolves the themed background wash for every keyed state and none for an unkeyed field. */
	@Test
	fun keyedStateBackgroundTintMapsToThemedColorTokens() {
		val colors = editorDarkColors

		assertNull(KeyedFieldState.None.backgroundTint(colors))
		assertEquals(colors.keyedOnKeyBackground, KeyedFieldState.OnKey.backgroundTint(colors))
		assertEquals(colors.keyedBetweenBackground, KeyedFieldState.BetweenKeys.backgroundTint(colors))
		assertEquals(colors.keyedModifiedBackground, KeyedFieldState.ModifiedUnkeyed.backgroundTint(colors))
	}
}