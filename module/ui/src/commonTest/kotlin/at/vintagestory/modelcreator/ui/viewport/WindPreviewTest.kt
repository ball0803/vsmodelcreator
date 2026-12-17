package at.vintagestory.modelcreator.ui.viewport

import kotlin.test.Test
import kotlin.test.assertEquals

class WindPreviewTest {
	/** Maps frame zero to zero wind phase. */
	@Test
	fun frameZeroStartsAtWindPhaseZero() {
		assertEquals(0.0, windWaveCounterForFrame(0))
	}

	/** Advances one wind phase unit every sixty frames. */
	@Test
	fun sixtyFramesAdvanceOneWindPhaseUnit() {
		assertEquals(1.0, windWaveCounterForFrame(60))
		assertEquals(2.0, windWaveCounterForFrame(120))
	}

	/** Wraps the wind phase modulo two thousand like the Java counter. */
	@Test
	fun windPhaseWrapsAtTwoThousand() {
		assertEquals(0.0, windWaveCounterForFrame(2000L * 60L))
	}
}