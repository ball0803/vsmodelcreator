package at.vintagestory.modelcreator.runtime.model

import at.vintagestory.modelcreator.runtime.id.TextureCode

/**
 * One texture referenced by a face code.
 *
 * The loaded GPU texture, the editor icon, and the file watcher are outside the model; the
 * runtime keeps the code, the path, and the pixel dimensions.
 *
 * @property TextureCode code The texture code faces refer to.
 * @property String filePath The texture file path.
 * @property String projectType The project kind the texture belongs to.
 * @property Int width The texture image width in pixels.
 * @property Int height The texture image height in pixels.
 */
data class TextureEntry(
	val code: TextureCode,
	val filePath: String = "",
	val projectType: String = "normal",
	val width: Int = 0,
	val height: Int = 0,
)