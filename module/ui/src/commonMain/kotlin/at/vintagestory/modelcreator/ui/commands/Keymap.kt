package at.vintagestory.modelcreator.ui.commands

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import at.vintagestory.modelcreator.edit.CommandId
import at.vintagestory.modelcreator.edit.EditorCommandIds

/**
 * The Shell command identifiers that are not part of the editing layer's registry.
 */
object UiCommandIds {
	/** The New document command identifier. */
	val fileNew: CommandId = CommandId("ui.file.new")

	/** The Open document command identifier. */
	val fileOpen: CommandId = CommandId("ui.file.open")

	/** The Import document command identifier. */
	val fileImport: CommandId = CommandId("ui.file.import")

	/** The Save As command identifier. */
	val fileSaveAs: CommandId = CommandId("ui.file.saveAs")

	/** The command palette command identifier. */
	val paletteOpen: CommandId = CommandId("ui.palette.open")
}

/**
 * How a shortcut reacts while its key stays held.
 */
enum class KeyBindingMode {
	/** Fires once per fresh press. */
	ONCE,

	/** Repeats on the interval while the key stays down. */
	REPEATING,
}

/**
 * One row of the shortcut table: a command identifier, its chord, and its repeat mode.
 *
 * @property CommandId commandId The command dispatched when the chord fires.
 * @property KeyChord chord The key combination bound to the command.
 * @property KeyBindingMode mode Whether the binding fires once or repeats.
 */
data class KeymapEntry(
	val commandId: CommandId,
	val chord: KeyChord,
	val mode: KeyBindingMode,
)

/**
 * The single keymap shared by the shell's shortcut dispatch and menu chord labels.
 *
 * The Java implementation kept two overlapping shortcut sets, one on the Swing menu and one in the
 * input manager.  The port has one table, from which both the listeners and the displayed chords come.
 *
 * @property List<KeymapEntry> entries The ordered shortcut table.
 * @property InputManager manager The manager that fans Compose key events to the binding listeners.
 * @property Function onCommand Called with the command identifier and the triggering key event.
 */
class Keymap(
	val entries: List<KeymapEntry>,
	private val onCommand: (CommandId, InputKeyEvent) -> Unit,
) {
	/** The manager holding one listener per keymap entry. */
	val manager: InputManager = InputManager()

	init {
		for (entry in entries) {
			manager.subscribe(listenerFor(entry))
		}
	}

	/**
	 * Returns the display label of the chord bound to a command, or null when none is bound.
	 *
	 * @param CommandId commandId The command identifier to look up.
	 * @return String? The chord label, such as `Ctrl+Z`, or null.
	 */
	fun chordFor(commandId: CommandId): String? = entries.firstOrNull { entry -> entry.commandId == commandId }?.chord?.let(::formatChord)

	/**
	 * Returns the keymap entry bound to a command, or null when none is bound.
	 *
	 * @param CommandId commandId The command identifier to look up.
	 * @return KeymapEntry? The matching entry, or null.
	 */
	fun entryFor(commandId: CommandId): KeymapEntry? = entries.firstOrNull { entry -> entry.commandId == commandId }

	/**
	 * Builds the binding listener for one keymap entry.
	 *
	 * @param KeymapEntry entry The entry to bind.
	 * @return InputListener The composed listener.
	 */
	private fun listenerFor(entry: KeymapEntry): InputListener {
		val action: () -> Unit = { onCommand(entry.commandId, lastEvent) }
		val controlKey = if (entry.chord.control) Key.CtrlLeft else null
		val strategy =
			when (entry.mode) {
				KeyBindingMode.ONCE -> {
					FactoryInputKeyStrategy.createKeyOnce(controlKey, entry.chord.key, action)
				}

				KeyBindingMode.REPEATING -> {
					FactoryInputKeyStrategy.createKeyInterval25(controlKey, entry.chord.key, action)
				}
			}

		return InputListener { event ->
			lastEvent = event

			if (entry.chord.matchesWithControl(event)) {
				strategy.execute(event)
			}
		}
	}

	private var lastEvent: InputKeyEvent = InputKeyEvent(key = Key.Unknown, pressed = false)

	/**
	 * Reports whether a chord accepts an event when the strategy wrapper already checks control state.
	 *
	 * @param InputKeyEvent event The key event to compare.
	 * @return Boolean True when the key and required modifiers agree.
	 */
	private fun KeyChord.matchesWithControl(event: InputKeyEvent): Boolean {
		if (event.key != key) {
			return false
		}

		if (control && !event.controlPressed) {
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
 * The shortcut table carried over from the Java implementation.
 *
 * The six control bindings fire once per press; the six movement bindings repeat on the interval.
 *
 * @return List<KeymapEntry> The shortcut entries in Java registration order plus the menu accelerators.
 */
fun defaultShortcutEntries(): List<KeymapEntry> =
	listOf(
		KeymapEntry(EditorCommandIds.undo, KeyChord(Key.Z, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.redo, KeyChord(Key.Y, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.save, KeyChord(Key.S, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.reloadTexture, KeyChord(Key.R, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.toggleTexture, KeyChord(Key.T, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.randomizeTexture, KeyChord(Key.B, control = true), KeyBindingMode.ONCE),
		KeymapEntry(EditorCommandIds.moveUp, KeyChord(Key.PageUp), KeyBindingMode.REPEATING),
		KeymapEntry(EditorCommandIds.moveForward, KeyChord(Key.DirectionUp), KeyBindingMode.REPEATING),
		KeymapEntry(EditorCommandIds.moveRight, KeyChord(Key.DirectionRight), KeyBindingMode.REPEATING),
		KeymapEntry(EditorCommandIds.moveBackward, KeyChord(Key.DirectionDown), KeyBindingMode.REPEATING),
		KeymapEntry(EditorCommandIds.moveLeft, KeyChord(Key.DirectionLeft), KeyBindingMode.REPEATING),
		KeymapEntry(EditorCommandIds.moveDown, KeyChord(Key.PageDown), KeyBindingMode.REPEATING),
		KeymapEntry(UiCommandIds.fileNew, KeyChord(Key.N, control = true), KeyBindingMode.ONCE),
		KeymapEntry(UiCommandIds.fileOpen, KeyChord(Key.O, control = true), KeyBindingMode.ONCE),
		KeymapEntry(UiCommandIds.paletteOpen, KeyChord(Key.P, control = true, shift = true), KeyBindingMode.ONCE),
	)

/**
 * Converts a Compose key event into the binding layer's neutral key event.
 *
 * @param KeyEvent event The Compose key event.
 * @param Boolean repeatEvent Whether the key was already down when this event arrived.
 * @param Long timestampNanos The monotonic time of the event in nanoseconds.
 * @return InputKeyEvent The converted event.
 */
fun inputKeyEventFrom(event: KeyEvent, repeatEvent: Boolean, timestampNanos: Long): InputKeyEvent {
	val character =
		try {
			val codePoint = event.key.keyCode

			if (codePoint in 32..126) {
				codePoint.toInt().toChar()
			} else {
				'\u0000'
			}
		} catch (_: Throwable) {
			'\u0000'
		}

	return InputKeyEvent(
		key = event.key,
		character = character,
		pressed = event.type == KeyEventType.KeyDown,
		repeatEvent = repeatEvent,
		timestampNanos = timestampNanos,
		controlPressed = event.isCtrlPressed,
		shiftPressed = event.isShiftPressed,
		altPressed = event.isAltPressed,
		metaPressed = event.isMetaPressed,
	)
}

/**
 * Builds a keymap over the default shortcut table.
 *
 * @param Function onCommand Called with each dispatched command identifier and triggering event.
 * @return Keymap The configured keymap.
 */
fun defaultKeymap(onCommand: (CommandId, InputKeyEvent) -> Unit): Keymap = Keymap(defaultShortcutEntries(), onCommand)