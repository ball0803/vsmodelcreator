package at.vintagestory.modelcreator.ui.commands

import androidx.compose.ui.input.key.Key

/**
 * One keyboard shortcut as Compose key identifiers and modifier flags.
 *
 * The Java implementation carried LWJGL 2 integer key codes; the port keeps Compose [Key] values and
 * plain modifier flags so the same table serves the keymap, the menus, and tests without a window.
 *
 * @property Key key The non-modifier key that triggers the binding.
 * @property Boolean control Whether Ctrl must be held.
 * @property Boolean shift Whether Shift must be held.
 * @property Boolean alt Whether Alt must be held.
 * @property Boolean meta Whether Meta must be held.
 */
data class KeyChord(
	val key: Key,
	val control: Boolean = false,
	val shift: Boolean = false,
	val alt: Boolean = false,
	val meta: Boolean = false,
) {
	/**
	 * Reports whether a key event matches this chord.
	 *
	 * Only the control requirement is strict; Shift, Alt, and Meta are checked only when the chord asks
	 * for them so a movement binding still fires while its command reads Shift or Ctrl for a finer step.
	 *
	 * @param InputKeyEvent event The key event to compare.
	 * @return Boolean True when the event names this chord's key and modifiers.
	 */
	fun matches(event: InputKeyEvent): Boolean {
		if (event.key != key || event.controlPressed != control) {
			return false
		}

		if (shift && !event.shiftPressed) {
			return false
		}

		if (alt && !event.altPressed) {
			return false
		}

		if (meta && !event.metaPressed) {
			return false
		}

		return true
	}
}

/**
 * Formats a chord for menus and the controls reference.
 *
 * @param KeyChord chord The chord to format.
 * @return String The human-readable shortcut label, such as `Ctrl+Z`.
 */
fun formatChord(chord: KeyChord): String {
	val parts = ArrayList<String>()

	if (chord.control) {
		parts += "Ctrl"
	}

	if (chord.shift) {
		parts += "Shift"
	}

	if (chord.alt) {
		parts += "Alt"
	}

	if (chord.meta) {
		parts += "Meta"
	}

	parts += keyDisplayName(chord.key)

	return parts.joinToString("+")
}

/**
 * Returns the display name of a Compose key.
 *
 * @param Key key The key to name.
 * @return String The display name shown in a shortcut label.
 */
fun keyDisplayName(key: Key): String =
	when (key) {
		Key.A -> "A"
		Key.B -> "B"
		Key.C -> "C"
		Key.D -> "D"
		Key.E -> "E"
		Key.F -> "F"
		Key.G -> "G"
		Key.H -> "H"
		Key.I -> "I"
		Key.J -> "J"
		Key.K -> "K"
		Key.L -> "L"
		Key.M -> "M"
		Key.N -> "N"
		Key.O -> "O"
		Key.P -> "P"
		Key.Q -> "Q"
		Key.R -> "R"
		Key.S -> "S"
		Key.T -> "T"
		Key.U -> "U"
		Key.V -> "V"
		Key.W -> "W"
		Key.X -> "X"
		Key.Y -> "Y"
		Key.Z -> "Z"
		Key.Zero -> "0"
		Key.One -> "1"
		Key.Two -> "2"
		Key.Three -> "3"
		Key.Four -> "4"
		Key.Five -> "5"
		Key.Six -> "6"
		Key.Seven -> "7"
		Key.Eight -> "8"
		Key.Nine -> "9"
		Key.DirectionUp -> "Up"
		Key.DirectionDown -> "Down"
		Key.DirectionLeft -> "Left"
		Key.DirectionRight -> "Right"
		Key.PageUp -> "PageUp"
		Key.PageDown -> "PageDown"
		Key.F1 -> "F1"
		Key.F2 -> "F2"
		Key.F3 -> "F3"
		Key.F4 -> "F4"
		Key.F5 -> "F5"
		Key.F6 -> "F6"
		Key.F7 -> "F7"
		Key.F8 -> "F8"
		Key.F9 -> "F9"
		Key.F10 -> "F10"
		Key.F11 -> "F11"
		Key.F12 -> "F12"
		Key.Minus -> "-"
		Key.Plus -> "+"
		Key.Equals -> "="
		else -> key.toString()
	}