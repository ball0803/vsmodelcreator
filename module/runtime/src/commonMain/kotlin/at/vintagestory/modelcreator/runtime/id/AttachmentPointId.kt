package at.vintagestory.modelcreator.runtime.id

import kotlin.jvm.JvmInline

/**
 * Identifies an attachment point by its document code.
 *
 * @property String value The attachment point's code.
 */
@JvmInline
value class AttachmentPointId(val value: String)