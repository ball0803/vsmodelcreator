package at.vintagestory.modelcreator.runtime.id

import kotlin.jvm.JvmInline

/**
 * Identifies an element by its document name.
 *
 * @property String value The element's name, which is its identity in the document format.
 */
@JvmInline
value class ElementId(val value: String)