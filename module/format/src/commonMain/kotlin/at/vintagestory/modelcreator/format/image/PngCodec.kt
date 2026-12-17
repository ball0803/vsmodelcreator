package at.vintagestory.modelcreator.format.image

/**
 * Raised when an image codec cannot read or write its format.
 */
class ImageCodecException(message: String) : Exception(message)

/**
 * The neutral PNG codec interface.
 *
 * The encoder and decoder live in jvmMain because javax.imageio is a JDK API, while the raster type
 * and this interface stay in commonMain so :render can read and write textures without knowing the
 * document format or a platform image class.
 */
interface PngCodec {
	/**
	 * Decodes PNG bytes into a raster image.
	 *
	 * @param ByteArray bytes The encoded PNG bytes.
	 * @return RasterImage The decoded image.
	 */
	fun decode(bytes: ByteArray): RasterImage

	/**
	 * Encodes a raster image as PNG bytes.
	 *
	 * @param RasterImage image The image to encode.
	 * @return ByteArray The encoded PNG bytes.
	 */
	fun encode(image: RasterImage): ByteArray
}