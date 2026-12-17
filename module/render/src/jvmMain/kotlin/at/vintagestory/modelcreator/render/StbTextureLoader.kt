package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import org.lwjgl.stb.STBImage
import org.lwjgl.system.MemoryUtil.memAllocInt
import org.lwjgl.system.MemoryUtil.memFree

/**
 * Loads a PNG file into a top-left-origin RGBA image through LWJGL's STB binding.
 */
object StbTextureLoader {
	/**
	 * Loads an image file and decodes it as four RGBA channels.
	 *
	 * @param String path The filesystem path of the image.
	 * @return RasterImage The decoded top-left-origin image.
	 */
	fun load(path: String): RasterImage {
		val widthBuffer = memAllocInt(1)
		val heightBuffer = memAllocInt(1)
		val channelsBuffer = memAllocInt(1)

		try {
			val pixels =
				STBImage.stbi_load(path, widthBuffer, heightBuffer, channelsBuffer, 4)
					?: throw IllegalArgumentException("Could not decode texture $path: ${STBImage.stbi_failure_reason()}")
			val width = widthBuffer.get(0)
			val height = heightBuffer.get(0)
			val bytes = ByteArray(width * height * 4)
			val copy = pixels.duplicate()
			copy.rewind()
			copy.get(bytes)
			STBImage.stbi_image_free(pixels)
			val argbPixels = IntArray(width * height)

			for (pixelIndex in 0 until width * height) {
				val offset = pixelIndex * 4
				val red = bytes[offset].toInt() and 0xFF
				val green = bytes[offset + 1].toInt() and 0xFF
				val blue = bytes[offset + 2].toInt() and 0xFF
				val alpha = bytes[offset + 3].toInt() and 0xFF
				argbPixels[pixelIndex] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
			}

			return RasterImage(width, height, argbPixels)
		} finally {
			memFree(widthBuffer)
			memFree(heightBuffer)
			memFree(channelsBuffer)
		}
	}
}