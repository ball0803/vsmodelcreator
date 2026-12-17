package at.vintagestory.modelcreator.ui.kit.chip

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The style-driven sizing and split-toggle rules of the dropdown chip.
 */
class DropdownChipMetricsTest {
	/** A Header chip uses the standard glyph scale and hugs its content. */
	@Test
	fun aHeaderChipUsesTheStandardGlyphScaleAndHugsItsContent() {
		val metrics = dropdownChipMetrics(DropdownChipStyle.Header)

		assertEquals(4.dp, metrics.facePadding)
		assertEquals(16.dp, metrics.glyphSize)
		assertEquals(12.dp, metrics.chevronSize)
		assertFalse(metrics.fillsWidth)
		assertFalse(metrics.isCompact)
	}

	/** A Field chip shares the standard scale but fills its column. */
	@Test
	fun aFieldChipFillsItsColumnAtStandardScale() {
		val metrics = dropdownChipMetrics(DropdownChipStyle.Field)

		assertEquals(4.dp, metrics.facePadding)
		assertEquals(16.dp, metrics.glyphSize)
		assertEquals(12.dp, metrics.chevronSize)
		assertTrue(metrics.fillsWidth)
		assertFalse(metrics.isCompact)
	}

	/** A Compact chip halves its padding and shrinks its glyphs for a list row. */
	@Test
	fun aCompactChipShrinksPaddingAndGlyphsForAListRow() {
		val metrics = dropdownChipMetrics(DropdownChipStyle.Compact)

		assertEquals(2.dp, metrics.facePadding)
		assertEquals(14.dp, metrics.glyphSize)
		assertEquals(10.dp, metrics.chevronSize)
		assertFalse(metrics.fillsWidth)
		assertTrue(metrics.isCompact)
	}

	/** Header and Compact faces can split for a glyph toggle, while a Field cannot. */
	@Test
	fun onlyNonFieldStylesSupportASplitGlyphToggle() {
		assertTrue(dropdownChipSupportsSplit(DropdownChipStyle.Header))
		assertFalse(dropdownChipSupportsSplit(DropdownChipStyle.Field))
		assertTrue(dropdownChipSupportsSplit(DropdownChipStyle.Compact))
	}
}