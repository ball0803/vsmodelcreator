package at.vintagestory.modelcreator.ui.uv

import kotlin.test.Test
import kotlin.test.assertEquals

class UvStepModifiersTest {
	/** Steps one voxel for an unmodified UV step. */
	@Test
	fun unmodifiedUvStepsAreWholeVoxels() {
		assertEquals(1.0, uvStepSize(true, 1, false, false, true, 2.0, 2.0))
		assertEquals(-1.0, uvStepSize(false, -1, false, false, true, 2.0, 2.0))
	}

	/** Uses tenth-voxel steps while Shift is held. */
	@Test
	fun shiftUvStepsAreTenths() {
		assertEquals(0.1, uvStepSize(true, 1, true, false, true, 2.0, 2.0))
		assertEquals(-0.1, uvStepSize(false, -1, true, false, true, 2.0, 2.0))
	}

	/** Snaps Ctrl steps to one texture pixel with the Java negative sign. */
	@Test
	fun ctrlUvStepsUseOnePixelWhenSnapIsEnabled() {
		assertEquals(-0.5, uvStepSize(true, 1, false, true, true, 2.0, 4.0))
		assertEquals(-0.25, uvStepSize(false, 1, false, true, true, 2.0, 4.0))
	}

	/** Falls back to the Java negative tenth step when Snap UV is off. */
	@Test
	fun ctrlUvStepsUseNegativeTenthsWhenSnapIsDisabled() {
		assertEquals(-0.1, uvStepSize(true, 1, false, true, false, 2.0, 4.0))
		assertEquals(0.1, uvStepSize(true, -1, false, true, false, 2.0, 4.0))
	}
}