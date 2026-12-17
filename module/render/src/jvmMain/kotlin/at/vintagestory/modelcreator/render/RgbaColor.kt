package at.vintagestory.modelcreator.render

/**
 * A color with red, green, blue, and alpha channels in the zero-to-one range.
 *
 * @property Float r The red channel.
 * @property Float g The green channel.
 * @property Float b The blue channel.
 * @property Float alpha The alpha channel.
 */
data class RgbaColor(val r: Float, val g: Float, val b: Float, val alpha: Float = 1f) {
	/**
	 * Returns the color with all channels multiplied by a brightness factor.
	 *
	 * @param Float brightness The multiplier applied to red, green, and blue.
	 * @return RgbaColor The shaded color.
	 */
	fun shaded(brightness: Float): RgbaColor = RgbaColor(r * brightness, g * brightness, b * brightness, alpha)

	/**
	 * Returns the four channels as a float array for vertex upload.
	 *
	 * @return FloatArray The red, green, blue, and alpha channels.
	 */
	fun toFloatArray(): FloatArray = floatArrayOf(r, g, b, alpha)

	companion object {
		/**
		 * Creates a color from eight-bit channel values.
		 *
		 * @param Int red The red channel from zero to 255.
		 * @param Int green The green channel from zero to 255.
		 * @param Int blue The blue channel from zero to 255.
		 * @param Int alpha The alpha channel from zero to 255.
		 * @return RgbaColor The normalized color.
		 */
		fun fromBytes(red: Int, green: Int, blue: Int, alpha: Int = 255): RgbaColor =
			RgbaColor(red / 255f, green / 255f, blue / 255f, alpha / 255f)
	}
}