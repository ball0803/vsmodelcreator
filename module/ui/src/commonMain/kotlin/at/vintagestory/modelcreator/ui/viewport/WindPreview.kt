package at.vintagestory.modelcreator.ui.viewport

/**
 * Computes the Java wind wave counter for a viewport frame number.
 *
 * The Java loop incremented a frame counter each iteration and set WindWaveCounter to
 * `(frameCounter / 60.0) % 2000`.
 *
 * @param Long frameCounter The rendered viewport frame count.
 * @return Double The wind wave phase supplied to the mesh builder.
 */
internal fun windWaveCounterForFrame(frameCounter: Long): Double = (frameCounter / 60.0) % 2000.0