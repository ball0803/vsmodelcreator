package at.vintagestory.modelcreator.runtime.id

import kotlin.jvm.JvmInline

/**
 * Identifies an animation by its document name.
 *
 * @property String value The animation's name.
 */
@JvmInline
value class AnimationId(val value: String)