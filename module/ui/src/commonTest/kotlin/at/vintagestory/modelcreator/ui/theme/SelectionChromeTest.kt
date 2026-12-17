package at.vintagestory.modelcreator.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectionChromeTest {
	/** Normalizes a down-right drag into its top-left and extent. */
	@Test
	fun selectionBoundsKeepsADownRightDragUnchanged() {
		val bounds = selectionBounds(Offset(10f, 20f), Offset(60f, 90f))

		assertEquals(Offset(10f, 20f), bounds.topLeft)
		assertEquals(Size(50f, 70f), bounds.size)
	}

	/** Normalizes an up-left drag into the opposite corner and positive extent. */
	@Test
	fun selectionBoundsNormalizesAnUpLeftDrag() {
		val bounds = selectionBounds(Offset(60f, 90f), Offset(10f, 20f))

		assertEquals(Offset(10f, 20f), bounds.topLeft)
		assertEquals(Size(50f, 70f), bounds.size)
	}

	/** Normalizes a mixed drag where one axis grows and the other shrinks. */
	@Test
	fun selectionBoundsNormalizesAMixedDirectionDrag() {
		val bounds = selectionBounds(Offset(10f, 90f), Offset(60f, 20f))

		assertEquals(Offset(10f, 20f), bounds.topLeft)
		assertEquals(Size(50f, 70f), bounds.size)
	}

	/** Builds the two-tone selection style from the theme marquee tokens. */
	@Test
	fun selectionOverlayStyleUsesTheMarqueeAndContrastTones() {
		val style = selectionOverlayStyle(editorDarkColors)

		assertEquals(editorDarkColors.viewportMarquee, style.primary)
		assertEquals(editorDarkColors.viewportMarqueeContrast, style.secondary)
		assertEquals(editorDarkColors.viewportMarquee.copy(alpha = 0.12f), style.fill)
	}
}