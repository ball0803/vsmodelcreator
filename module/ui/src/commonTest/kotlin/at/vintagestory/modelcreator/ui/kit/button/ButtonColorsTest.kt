package at.vintagestory.modelcreator.ui.kit.button

import at.vintagestory.modelcreator.ui.theme.editorDarkColors
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The pure color decisions behind the flat button and the shared accent-control family.
 */
class ButtonColorsTest {
	/** A primary button steps from accent to hover to pressed as the pointer interacts. */
	@Test
	fun primaryButtonFollowsTheAccentRampAcrossRestHoverAndPress() {
		val colors = editorDarkColors

		assertEquals(colors.accent, buttonFill(colors, primary = true, hovered = false, pressed = false, enabled = true))
		assertEquals(colors.accentHover, buttonFill(colors, primary = true, hovered = true, pressed = false, enabled = true))
		assertEquals(colors.accentPressed, buttonFill(colors, primary = true, hovered = false, pressed = true, enabled = true))
	}

	/** A press outranks a hover so the held state never looks like merely hovering. */
	@Test
	fun aPressedButtonOutranksAHoveredOne() {
		val colors = editorDarkColors

		assertEquals(
			colors.accentPressed,
			buttonFill(colors, primary = true, hovered = true, pressed = true, enabled = true),
		)
	}

	/** A neutral button rests on the control fill, hovers on the softer row wash, and presses darker. */
	@Test
	fun neutralButtonUsesControlFillAndRowWash() {
		val colors = editorDarkColors

		assertEquals(colors.controlBackground, buttonFill(colors, primary = false, hovered = false, pressed = false, enabled = true))
		assertEquals(colors.rowHover, buttonFill(colors, primary = false, hovered = true, pressed = false, enabled = true))
		assertEquals(colors.buttonPressed, buttonFill(colors, primary = false, hovered = false, pressed = true, enabled = true))
	}

	/** A disabled button ignores hover and press and falls back to the neutral control fill. */
	@Test
	fun disabledButtonIgnoresHoverAndPress() {
		val colors = editorDarkColors

		assertEquals(colors.controlBackground, buttonFill(colors, primary = true, hovered = true, pressed = true, enabled = false))
		assertEquals(colors.controlBackground, buttonFill(colors, primary = false, hovered = true, pressed = true, enabled = false))
	}

	/** Primary labels use the on-accent color, while neutral labels use the primary text color. */
	@Test
	fun primaryAndNeutralLabelsUseTheirVariantTextColors() {
		val colors = editorDarkColors

		assertEquals(colors.accentText, buttonLabelColor(colors, primary = true, enabled = true))
		assertEquals(colors.text, buttonLabelColor(colors, primary = false, enabled = true))
	}

	/** A disabled label uses the disabled text tint regardless of the variant. */
	@Test
	fun disabledLabelAlwaysUsesDisabledText() {
		val colors = editorDarkColors

		assertEquals(colors.textDisabled, buttonLabelColor(colors, primary = true, enabled = false))
		assertEquals(colors.textDisabled, buttonLabelColor(colors, primary = false, enabled = false))
	}

	/** A selected stacked control steps through the accent ramp and presses darker than it hovers. */
	@Test
	fun selectedAccentControlFollowsItsFillRamp() {
		val colors = editorDarkColors

		assertEquals(colors.accent, accentControlFill(colors, selected = true, hovered = false, pressed = false))
		assertEquals(colors.accentHover, accentControlFill(colors, selected = true, hovered = true, pressed = false))
		assertEquals(colors.accentPressed, accentControlFill(colors, selected = true, hovered = true, pressed = true))
	}

	/** An unselected stacked control rests on the control fill and uses the stronger button ramp. */
	@Test
	fun unselectedAccentControlUsesTheButtonRamp() {
		val colors = editorDarkColors

		assertEquals(colors.controlBackground, accentControlFill(colors, selected = false, hovered = false, pressed = false))
		assertEquals(colors.buttonHover, accentControlFill(colors, selected = false, hovered = true, pressed = false))
		assertEquals(colors.buttonPressed, accentControlFill(colors, selected = false, hovered = false, pressed = true))
	}

	/** The glyph on a filled accent control flips to on-accent text only while selected. */
	@Test
	fun accentControlGlyphUsesOnAccentTextOnlyWhileSelected() {
		val colors = editorDarkColors

		assertEquals(colors.accentText, accentControlGlyph(colors, selected = true))
		assertEquals(colors.controlGlyph, accentControlGlyph(colors, selected = false))
	}
}