package at.vintagestory.modelcreator.edit

import kotlin.jvm.JvmInline
import kotlin.random.Random

/**
 * Identifies a command in the registry and in every surface that binds or displays it.
 *
 * @property String value The stable command identifier.
 */
@JvmInline
value class CommandId(val value: String)

/**
 * The run-time inputs a command receives beside the session.
 *
 * @property Double cameraAngle The camera yaw in degrees, used by the cardinal move command.
 * @property Boolean slow Whether the control modifier asks for a tenth-size move.
 */
data class CommandInvocation(
	val cameraAngle: Double = 0.0,
	val slow: Boolean = false,
)

/**
 * One named operation the editor can perform, dispatched through the registry.
 */
interface Command {
	/**
	 * Runs this command against the session with the supplied invocation inputs.
	 *
	 * @param EditorSession session The session the command acts on.
	 * @param CommandInvocation invocation The run-time inputs the command may read.
	 */
	fun execute(session: EditorSession, invocation: CommandInvocation = CommandInvocation())
}

/**
 * One command registered under an identifier.
 *
 * @property CommandId id The identifier the command is dispatched by.
 * @property Command command The command implementation.
 */
data class CommandBinding(
	val id: CommandId,
	val command: Command,
)

/**
 * The command identifiers the editing layer ships.
 */
object EditorCommandIds {
	/** The undo command identifier. */
	val undo = CommandId("undo")

	/** The redo command identifier. */
	val redo = CommandId("redo")

	/** The save command identifier. */
	val save = CommandId("save")

	/** The reload-textures command identifier. */
	val reloadTexture = CommandId("reloadTexture")

	/** The toggle-texture-rendering command identifier. */
	val toggleTexture = CommandId("toggleTexture")

	/** The randomize-texture command identifier. */
	val randomizeTexture = CommandId("randomizeTexture")

	/** The move-up command identifier. */
	val moveUp = CommandId("moveUp")

	/** The move-forward command identifier. */
	val moveForward = CommandId("moveForward")

	/** The move-right command identifier. */
	val moveRight = CommandId("moveRight")

	/** The move-backward command identifier. */
	val moveBackward = CommandId("moveBackward")

	/** The move-left command identifier. */
	val moveLeft = CommandId("moveLeft")

	/** The move-down command identifier. */
	val moveDown = CommandId("moveDown")
}

/**
 * The six cardinal movement matrices from the Java command factory.
 */
object CardinalMoveMatrices {
	/** The upward movement matrix. */
	val up: List<List<Double>> =
		listOf(
			listOf(0.0, 1.0, 0.0),
			listOf(0.0, 1.0, 0.0),
			listOf(0.0, 1.0, 0.0),
			listOf(0.0, 1.0, 0.0),
		)

	/** The forward movement matrix. */
	val forward: List<List<Double>> =
		listOf(
			listOf(0.0, 0.0, 1.0),
			listOf(-1.0, 0.0, 0.0),
			listOf(0.0, 0.0, -1.0),
			listOf(1.0, 0.0, 0.0),
		)

	/** The rightward movement matrix. */
	val right: List<List<Double>> =
		listOf(
			listOf(-1.0, 0.0, 0.0),
			listOf(0.0, 0.0, -1.0),
			listOf(1.0, 0.0, 0.0),
			listOf(0.0, 0.0, 1.0),
		)

	/** The backward movement matrix. */
	val backward: List<List<Double>> =
		listOf(
			listOf(0.0, 0.0, -1.0),
			listOf(1.0, 0.0, 0.0),
			listOf(0.0, 0.0, 1.0),
			listOf(-1.0, 0.0, 0.0),
		)

	/** The leftward movement matrix. */
	val left: List<List<Double>> =
		listOf(
			listOf(1.0, 0.0, 0.0),
			listOf(0.0, 0.0, 1.0),
			listOf(-1.0, 0.0, 0.0),
			listOf(0.0, 0.0, -1.0),
		)

	/** The downward movement matrix. */
	val down: List<List<Double>> =
		listOf(
			listOf(0.0, -1.0, 0.0),
			listOf(0.0, -1.0, 0.0),
			listOf(0.0, -1.0, 0.0),
			listOf(0.0, -1.0, 0.0),
		)
}

/**
 * Moves the undo stack back one snapshot.
 */
class CommandUndo : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.undo()
	}
}

/**
 * Moves the undo stack forward one snapshot.
 */
class CommandRedo : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.redo()
	}
}

/**
 * Asks the session's save hook to save the current document.
 */
class CommandSave : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.requestSave()
	}
}

/**
 * Asks the session's reload hook to reload the document's textures.
 */
class CommandReloadTexture : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.requestReloadTextures()
	}
}

/**
 * Flips whether the renderer draws textures.
 */
class CommandToggleTexture : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.toggleTextureRendering()
	}
}

/**
 * Randomizes the selected element's texture placement.
 */
class CommandRandomizeTexture(
	private val randomizeChildren: Boolean = true,
	private val random: Random = Random.Default,
) : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.randomizeSelectedElementTexture(randomizeChildren, random)
	}
}

/**
 * Moves the selected element by one of the four cardinal translation rows.
 */
class CommandMoveSelectedElement(private val cardinalMatrix: List<List<Double>>) : Command {
	override fun execute(session: EditorSession, invocation: CommandInvocation) {
		session.moveSelectedElement(invocation.cameraAngle, cardinalMatrix, invocation.slow)
	}
}

/**
 * The single dispatch point from command identifiers to commands.
 */
class CommandRegistry {
	private val commands = LinkedHashMap<CommandId, Command>()

	/**
	 * Registers a command under an identifier, replacing any earlier command with that id.
	 *
	 * @param CommandId commandId The identifier to bind.
	 * @param Command command The command to bind.
	 */
	fun register(commandId: CommandId, command: Command) {
		commands[commandId] = command
	}

	/**
	 * Registers every binding in order.
	 *
	 * @param List<CommandBinding> bindings The bindings to register.
	 */
	fun registerAll(bindings: List<CommandBinding>) {
		for (binding in bindings) {
			register(binding.id, binding.command)
		}
	}

	/**
	 * Looks up the command registered under an identifier.
	 *
	 * @param CommandId commandId The identifier to look up.
	 * @return Command? The registered command, or null when none is registered.
	 */
	fun commandFor(commandId: CommandId): Command? = commands[commandId]

	/**
	 * Reports whether an identifier names a registered command.
	 *
	 * @param CommandId commandId The identifier to check.
	 * @return Boolean True when a command is registered.
	 */
	fun contains(commandId: CommandId): Boolean = commandId in commands

	/**
	 * Lists the registered identifiers in registration order.
	 *
	 * @return List<CommandId> The registered identifiers.
	 */
	fun ids(): List<CommandId> = commands.keys.toList()

	/**
	 * Returns how many commands are registered.
	 *
	 * @return Int The command count.
	 */
	fun size(): Int = commands.size

	/**
	 * Executes the command registered under an identifier.
	 *
	 * @param CommandId commandId The identifier to dispatch.
	 * @param EditorSession session The session the command acts on.
	 * @param CommandInvocation invocation The run-time inputs the command may read.
	 * @return Boolean True when a command was found and executed.
	 */
	fun dispatch(
		commandId: CommandId,
		session: EditorSession,
		invocation: CommandInvocation = CommandInvocation(),
	): Boolean {
		val command = commands[commandId] ?: return false
		command.execute(session, invocation)

		return true
	}

	companion object {
		/**
		 * Builds a registry containing every command the editing layer ships.
		 *
		 * @param Random random The random source used by the randomize-texture command.
		 * @return CommandRegistry The populated registry.
		 */
		fun default(random: Random = Random.Default): CommandRegistry {
			val registry = CommandRegistry()

			registry.register(EditorCommandIds.undo, CommandUndo())
			registry.register(EditorCommandIds.redo, CommandRedo())
			registry.register(EditorCommandIds.save, CommandSave())
			registry.register(EditorCommandIds.reloadTexture, CommandReloadTexture())
			registry.register(EditorCommandIds.toggleTexture, CommandToggleTexture())
			registry.register(EditorCommandIds.randomizeTexture, CommandRandomizeTexture(true, random))
			registry.register(EditorCommandIds.moveUp, CommandMoveSelectedElement(CardinalMoveMatrices.up))
			registry.register(EditorCommandIds.moveForward, CommandMoveSelectedElement(CardinalMoveMatrices.forward))
			registry.register(EditorCommandIds.moveRight, CommandMoveSelectedElement(CardinalMoveMatrices.right))
			registry.register(EditorCommandIds.moveBackward, CommandMoveSelectedElement(CardinalMoveMatrices.backward))
			registry.register(EditorCommandIds.moveLeft, CommandMoveSelectedElement(CardinalMoveMatrices.left))
			registry.register(EditorCommandIds.moveDown, CommandMoveSelectedElement(CardinalMoveMatrices.down))

			return registry
		}
	}
}