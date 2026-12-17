package at.vintagestory.modelcreator.ui.commands

import at.vintagestory.modelcreator.edit.CardinalMoveMatrices
import at.vintagestory.modelcreator.edit.CommandBinding
import at.vintagestory.modelcreator.edit.CommandMoveSelectedElement
import at.vintagestory.modelcreator.edit.CommandRandomizeTexture
import at.vintagestory.modelcreator.edit.CommandRedo
import at.vintagestory.modelcreator.edit.CommandRegistry
import at.vintagestory.modelcreator.edit.CommandReloadTexture
import at.vintagestory.modelcreator.edit.CommandSave
import at.vintagestory.modelcreator.edit.CommandToggleTexture
import at.vintagestory.modelcreator.edit.CommandUndo
import at.vintagestory.modelcreator.edit.EditorCommandIds

/**
 * The command table for the editing layer's commands.
 *
 * Every command the registry is expected to own is listed here once.  The table function is the only
 * place outside the shell that names a concrete command, so the registry and the menus stay the two
 * readers of one list.
 *
 * @return List<CommandBinding> The ordered table.
 */
fun editorCommandTable(): List<CommandBinding> =
	listOf(
		CommandBinding(EditorCommandIds.undo, CommandUndo()),
		CommandBinding(EditorCommandIds.redo, CommandRedo()),
		CommandBinding(EditorCommandIds.save, CommandSave()),
		CommandBinding(EditorCommandIds.reloadTexture, CommandReloadTexture()),
		CommandBinding(EditorCommandIds.toggleTexture, CommandToggleTexture()),
		CommandBinding(EditorCommandIds.randomizeTexture, CommandRandomizeTexture(true)),
		CommandBinding(EditorCommandIds.moveUp, CommandMoveSelectedElement(CardinalMoveMatrices.up)),
		CommandBinding(EditorCommandIds.moveForward, CommandMoveSelectedElement(CardinalMoveMatrices.forward)),
		CommandBinding(EditorCommandIds.moveRight, CommandMoveSelectedElement(CardinalMoveMatrices.right)),
		CommandBinding(EditorCommandIds.moveBackward, CommandMoveSelectedElement(CardinalMoveMatrices.backward)),
		CommandBinding(EditorCommandIds.moveLeft, CommandMoveSelectedElement(CardinalMoveMatrices.left)),
		CommandBinding(EditorCommandIds.moveDown, CommandMoveSelectedElement(CardinalMoveMatrices.down)),
	)

/**
 * Registers the command table on a registry, making the table the single declaration point.
 *
 * @param CommandRegistry registry The registry to populate.
 * @return CommandRegistry The populated registry.
 */
fun registerCommands(registry: CommandRegistry = CommandRegistry.default()): CommandRegistry {
	registry.registerAll(editorCommandTable())

	return registry
}