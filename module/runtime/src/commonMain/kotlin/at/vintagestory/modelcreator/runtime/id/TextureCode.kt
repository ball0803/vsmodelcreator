package at.vintagestory.modelcreator.runtime.id

import kotlin.jvm.JvmInline

/**
 * Identifies a texture by the code a face refers to.
 *
 * @property String value The texture's code in the document texture map.
 */
@JvmInline
value class TextureCode(val value: String)