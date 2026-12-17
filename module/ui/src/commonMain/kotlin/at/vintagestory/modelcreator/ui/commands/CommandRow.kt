package at.vintagestory.modelcreator.ui.commands

import at.vintagestory.modelcreator.edit.CommandId

/**
 * A menu or toolbar row derived from a command identifier.
 *
 * The chord label comes from the keymap beside the command so a surface never asks the keymap itself and
 * cannot advertise a shortcut that differs from the one the command dispatches through.
 *
 * @property CommandId id The command identifier this row dispatches.
 * @property String? chordLabel The formatted chord bound to the command, or null when unbound.
 */
data class CommandRow(
	val id: CommandId,
	val chordLabel: String?,
)

/**
 * Builds one command row from the shared keymap.
 *
 * @param Keymap keymap The keymap to read the chord from.
 * @param CommandId commandId The command identifier.
 * @return CommandRow The row for the menu or toolbar.
 */
fun commandRowFor(keymap: Keymap, commandId: CommandId): CommandRow = CommandRow(commandId, keymap.chordFor(commandId))

/**
 * Builds command rows in the supplied identifier order.
 *
 * @param Keymap keymap The keymap to read chords from.
 * @param List<CommandId> commandIds The identifiers in menu order.
 * @return List<CommandRow> The rows.
 */
fun commandRowsFor(keymap: Keymap, commandIds: List<CommandId>): List<CommandRow> = commandIds.map { commandId -> commandRowFor(keymap, commandId) }