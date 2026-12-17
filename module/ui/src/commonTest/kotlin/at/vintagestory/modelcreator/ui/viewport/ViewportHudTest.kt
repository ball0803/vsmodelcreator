package at.vintagestory.modelcreator.ui.viewport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ViewportHudTest {
	/**
	 * The selected object chip joins the element and face names with the Java separator.
	 */
	@Test
	fun selectedObjectChipLabelJoinsElementAndFaceNames() {
		assertEquals("Cube1 | North", selectedObjectChipLabel("Cube1", "North"))
		assertEquals("Cube1", selectedObjectChipLabel("Cube1", null))
		assertEquals("Cube1", selectedObjectChipLabel("Cube1", "  "))
		assertNull(selectedObjectChipLabel(null, "North"))
		assertNull(selectedObjectChipLabel("  ", "North"))
	}

	/**
	 * The zoom chip shows a percentage or hides when no camera is available.
	 */
	@Test
	fun zoomChipLabelFormatsTheZoomPercentage() {
		assertEquals("100%", zoomChipLabel(100))
		assertEquals("250%", zoomChipLabel(250))
		assertNull(zoomChipLabel(null))
	}

	/**
	 * The default drop target labels keep the Java order.
	 */
	@Test
	fun defaultDropTargetLabelsKeepTheThreeBandOrder() {
		assertEquals(3, defaultDropTargetLabels.size)
		assertEquals("Only Load Texture", defaultDropTargetLabels[0])
		assertEquals("Load Texture and Apply to Selected Element", defaultDropTargetLabels[1])
		assertEquals("Load Texture and Apply to all Elements", defaultDropTargetLabels[2])
	}
}