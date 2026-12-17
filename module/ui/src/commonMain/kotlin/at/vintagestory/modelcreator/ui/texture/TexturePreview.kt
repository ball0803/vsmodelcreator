package at.vintagestory.modelcreator.ui.texture

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Decodes a texture file into a Compose image bitmap for the chooser preview.
 *
 * @param String filePath The texture file path.
 * @return ImageBitmap? The decoded bitmap, or null when the file cannot be decoded.
 */
internal expect fun loadTexturePreviewBitmap(filePath: String): ImageBitmap?