package at.vintagestory.modelcreator.format.image

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths

/**
 * Renders a UV map layout and writes it to a PNG file through the JVM PNG codec.
 *
 * @param UvMapLayout layout The geometry and texture dimensions to draw.
 * @param String path The destination PNG file path.
 * @param PngCodec pngCodec The PNG codec, defaulting to the JVM ImageIO implementation.
 */
fun writeUvMapPngFile(layout: UvMapLayout, path: String, pngCodec: PngCodec = JvmPngCodec()) {
	val bytes = UvMapExporter(pngCodec).encode(layout)

	try {
		Files.write(Paths.get(path), bytes)
	} catch (exception: IOException) {
		throw ImageCodecException("The UV map PNG could not be written: ${exception.message}")
	}
}