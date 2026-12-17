package at.vintagestory.modelcreator.ui.texture

import androidx.compose.ui.graphics.ImageBitmap
import at.vintagestory.modelcreator.render.StbTextureLoader
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File
import androidx.compose.ui.graphics.toComposeImageBitmap as skiaToComposeImageBitmap

/**
 * Decodes a texture file with the viewport's STB loader and converts its ARGB pixels into a Compose bitmap.
 *
 * @param String filePath The texture file path.
 * @return ImageBitmap? The decoded bitmap, or null when the file is absent or undecodable.
 */
internal actual fun loadTexturePreviewBitmap(filePath: String): ImageBitmap? {
	if (filePath.isEmpty() || !File(filePath).isFile) {
		return null
	}

	return try {
		val raster = StbTextureLoader.load(filePath)

		if (raster.width <= 0 || raster.height <= 0) {
			return null
		}

		val rgbaBytes = ByteArray(raster.width * raster.height * 4)

		for (pixelIndex in raster.pixels.indices) {
			val pixel = raster.pixels[pixelIndex]
			val offset = pixelIndex * 4
			val alpha = (pixel ushr 24) and 0xFF
			val red = (pixel ushr 16) and 0xFF
			val green = (pixel ushr 8) and 0xFF
			val blue = pixel and 0xFF

			rgbaBytes[offset] = red.toByte()
			rgbaBytes[offset + 1] = green.toByte()
			rgbaBytes[offset + 2] = blue.toByte()
			rgbaBytes[offset + 3] = alpha.toByte()
		}

		val imageInfo = ImageInfo(raster.width, raster.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
		val image = Image.makeRaster(imageInfo, rgbaBytes, raster.width * 4)

		image.skiaToComposeImageBitmap()
	} catch (error: Throwable) {
		null
	}
}