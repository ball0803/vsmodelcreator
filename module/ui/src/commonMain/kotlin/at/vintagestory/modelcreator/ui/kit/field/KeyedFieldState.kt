package at.vintagestory.modelcreator.ui.kit.field

import androidx.compose.ui.graphics.Color
import at.vintagestory.modelcreator.ui.theme.EditorUiColors

/*
 * The keyed state of one editable field, and the color that expresses it - the animation keyframe tint.
 *
 * What it communicates is not decoration: BetweenKeys says "edit here and it is lost unless you key it",
 * and ModifiedUnkeyed says "that is exactly what has happened".  Without them, manual keying silently
 * discards work on the next scrub.
 */

/** The keyed state of a field, in the order a rigger encounters them. */
enum class KeyedFieldState {
	/** The channel carries no track at all; the field edits a plain static and behaves like any other. */
	None,

	/** The channel is keyed and the pose sits exactly on one of its keys - editing writes that key. */
	OnKey,

	/**
	 * The channel is keyed but the pose is not sitting on one of its keys - an edit here needs an explicit
	 * key to survive.  What matters is the track's own axes, not which channel happens to be targeted:
	 * targeting decides where an insert lands, the track decides whether the value is stored.
	 */
	BetweenKeys,

	/** An edit has been made and not keyed; it is showing in the viewport and dies on the next scrub. */
	ModifiedUnkeyed,
}

/**
 * The tint for this state, or null for [KeyedFieldState.None] (the field keeps its ordinary colors).
 *
 * @param EditorUiColors colors The active scheme.
 * @return Color? The tint, or null when the field is not keyed.
 */
fun KeyedFieldState.tint(colors: EditorUiColors): Color? =
	when (this) {
		KeyedFieldState.None -> {
			null
		}

		KeyedFieldState.OnKey -> {
			colors.keyedOnKey
		}

		KeyedFieldState.BetweenKeys -> {
			colors.keyedBetween
		}

		KeyedFieldState.ModifiedUnkeyed -> {
			colors.keyedModified
		}
	}

/**
 * The fill for this state, or null for [KeyedFieldState.None] (the control keeps its ordinary background).
 *
 * A text control tints its whole background rather than drawing an outline, which reads far better down a
 * column of rows; a control whose fill already means something (a checkbox, a color swatch) keeps the
 * [tint] outline instead.  The token is translucent, so the control's own hover fill still shows through.
 *
 * @param EditorUiColors colors The active scheme.
 * @return Color? The fill, or null when the field is not keyed.
 */
fun KeyedFieldState.backgroundTint(colors: EditorUiColors): Color? =
	when (this) {
		KeyedFieldState.None -> {
			null
		}

		KeyedFieldState.OnKey -> {
			colors.keyedOnKeyBackground
		}

		KeyedFieldState.BetweenKeys -> {
			colors.keyedBetweenBackground
		}

		KeyedFieldState.ModifiedUnkeyed -> {
			colors.keyedModifiedBackground
		}
	}