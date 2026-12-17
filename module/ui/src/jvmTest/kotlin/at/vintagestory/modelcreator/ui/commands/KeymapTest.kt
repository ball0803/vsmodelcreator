package at.vintagestory.modelcreator.ui.commands

import androidx.compose.ui.input.key.Key
import at.vintagestory.modelcreator.edit.CommandId
import at.vintagestory.modelcreator.edit.EditorCommandIds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeymapTest {
	@Test
	fun controlShortcutsFireOnceDuringOsRepeat() {
		val dispatched = mutableListOf<CommandId>()
		val keymap = defaultKeymap { commandId, _ -> dispatched += commandId }
		val manager = keymap.manager
		val first = InputKeyEvent(key = Key.Z, pressed = true, repeatEvent = false, timestampNanos = 1_000_000L, controlPressed = true)
		val repeat = InputKeyEvent(key = Key.Z, pressed = true, repeatEvent = true, timestampNanos = 2_000_000L, controlPressed = true)

		manager.notifyListeners(first)
		manager.notifyListeners(repeat)

		assertEquals(listOf(EditorCommandIds.undo), dispatched)
	}

	@Test
	fun movementRepeatsAfterTheInterval() {
		val dispatched = mutableListOf<CommandId>()
		val keymap = defaultKeymap { commandId, _ -> dispatched += commandId }
		val manager = keymap.manager
		val first = InputKeyEvent(key = Key.DirectionUp, pressed = true, timestampNanos = 0L)
		val tooSoon = InputKeyEvent(key = Key.DirectionUp, pressed = true, timestampNanos = 10_000_000L)
		val later = InputKeyEvent(key = Key.DirectionUp, pressed = true, timestampNanos = 40_000_000L)

		manager.notifyListeners(first)
		manager.notifyListeners(tooSoon)
		manager.notifyListeners(later)

		assertEquals(listOf(EditorCommandIds.moveForward, EditorCommandIds.moveForward), dispatched)
	}

	@Test
	fun chordLabelsComeFromTheSharedKeymap() {
		val keymap = defaultKeymap { _, _ -> }

		assertEquals("Ctrl+Z", keymap.chordFor(EditorCommandIds.undo))
		assertEquals("Ctrl+S", keymap.chordFor(EditorCommandIds.save))
		assertEquals("PageUp", keymap.chordFor(EditorCommandIds.moveUp))
		assertNull(keymap.chordFor(CommandId("unbound")))
	}

	@Test
	fun commandRowsCarryTheKeymapChord() {
		val keymap = defaultKeymap { _, _ -> }
		val row = commandRowFor(keymap, EditorCommandIds.toggleTexture)

		assertEquals(EditorCommandIds.toggleTexture, row.id)
		assertEquals("Ctrl+T", row.chordLabel)
		assertTrue(commandRowsFor(keymap, listOf(EditorCommandIds.undo, EditorCommandIds.redo)).all { entry -> entry.chordLabel != null })
	}
}