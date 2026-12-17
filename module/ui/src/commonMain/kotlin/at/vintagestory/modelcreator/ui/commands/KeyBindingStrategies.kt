package at.vintagestory.modelcreator.ui.commands

import androidx.compose.ui.input.key.Key

/**
 * One keyboard event as the binding layer sees it.
 *
 * The Java `InputKeyEvent` carried an LWJGL key code, a character, a pressed flag, an operating-system
 * repeat flag, and a timestamp in nanoseconds.  The port keeps the same fields with a Compose [Key]
 * replacing the integer code and modifier flags added for the Compose event source.
 *
 * @property Key key The Compose key that changed.
 * @property Char character The typed character, or the null character for a non-printing key.
 * @property Boolean pressed Whether the key went down rather than up.
 * @property Boolean repeatEvent Whether the operating system generated a repeat.
 * @property Long timestampNanos The event time in nanoseconds.
 * @property Boolean controlPressed Whether Ctrl is currently held.
 * @property Boolean shiftPressed Whether Shift is currently held.
 * @property Boolean altPressed Whether Alt is currently held.
 * @property Boolean metaPressed Whether Meta is currently held.
 */
data class InputKeyEvent(
	val key: Key,
	val character: Char = '\u0000',
	val pressed: Boolean,
	val repeatEvent: Boolean = false,
	val timestampNanos: Long = 0L,
	val controlPressed: Boolean = false,
	val shiftPressed: Boolean = false,
	val altPressed: Boolean = false,
	val metaPressed: Boolean = false,
)

/**
 * One participant in the key event fan-out.
 */
fun interface InputListener {
	/**
	 * Receives one key event from the manager.
	 *
	 * @param InputKeyEvent event The key event.
	 */
	fun update(event: InputKeyEvent)
}

/**
 * Holds key listeners and fans each event out to all of them in subscription order.
 */
class InputManager {
	private val listeners = ArrayList<InputListener>()

	/**
	 * Adds a listener to the fan-out.
	 *
	 * @param InputListener listener The listener to subscribe.
	 */
	fun subscribe(listener: InputListener) {
		listeners += listener
	}

	/**
	 * Removes a listener from the fan-out.
	 *
	 * @param InputListener listener The listener to unsubscribe.
	 */
	fun unsubscribe(listener: InputListener) {
		listeners -= listener
	}

	/**
	 * Notifies every subscribed listener of one event.
	 *
	 * @param InputKeyEvent event The key event to deliver.
	 */
	fun notifyListeners(event: InputKeyEvent) {
		for (listener in listeners.toList()) {
			listener.update(event)
		}
	}
}

/**
 * One step in a key binding chain.
 */
fun interface StrategyInputKey {
	/**
	 * Consumes or forwards one key event.
	 *
	 * @param InputKeyEvent event The key event.
	 */
	fun execute(event: InputKeyEvent)
}

/**
 * The leaf strategy: runs its action when the named key goes down.
 *
 * @property Key key The key this leaf watches.
 * @property Function action The action run on a matching key-down event.
 */
class InputKeyRepeat(private val key: Key, private val action: () -> Unit) : StrategyInputKey {
	override fun execute(event: InputKeyEvent) {
		if (event.key == key && event.pressed) {
			action()
		}
	}
}

/**
 * Passes an event through only when it is not an operating-system repeat.
 *
 * @property StrategyInputKey strategy The wrapped strategy.
 */
class InputKeyOnce(private val strategy: StrategyInputKey) : StrategyInputKey {
	override fun execute(event: InputKeyEvent) {
		if (!event.repeatEvent) {
			strategy.execute(event)
		}
	}
}

/**
 * Passes an event through only when enough time has elapsed since the previous one.
 *
 * The Java implementation let the very first event through regardless of its key because it had no
 * previous timestamp to compare against; the port preserves that quirk deliberately.
 *
 * @property Key key The key whose repeat interval is tracked.
 * @property Long milliseconds The minimum gap between accepted events.
 * @property StrategyInputKey strategy The wrapped strategy.
 */
class InputKeyInterval(
	private val key: Key,
	milliseconds: Long,
	private val strategy: StrategyInputKey,
) : StrategyInputKey {
	private val nanoseconds: Long = milliseconds * 1_000_000L
	private var hasPreviousNanoseconds: Boolean = false
	private var previousNanoseconds: Long = 0L

	override fun execute(event: InputKeyEvent) {
		val currentNanoseconds = event.timestampNanos
		val accepts = (event.key == key && currentNanoseconds - previousNanoseconds > nanoseconds) || !hasPreviousNanoseconds

		if (accepts) {
			previousNanoseconds = currentNanoseconds
			hasPreviousNanoseconds = true
			strategy.execute(event)
		}
	}
}

/**
 * Holds the inner strategy back until a control key is down.
 *
 * The Java class tracked the control key's own key-down and key-up events; the port also accepts the
 * modifier flag Compose attaches to every key event, so either signal satisfies it.
 *
 * @property Key controlKey The control key whose state gates the inner strategy.
 * @property StrategyInputKey strategy The gated strategy.
 */
class InputKeyControl(
	private val controlKey: Key = Key.CtrlLeft,
	private val strategy: StrategyInputKey,
) : StrategyInputKey {
	private var keyPressed: Boolean = false

	override fun execute(event: InputKeyEvent) {
		if (event.key == controlKey || event.key == Key.CtrlRight) {
			keyPressed = event.pressed
		}

		if (keyPressed || event.controlPressed) {
			strategy.execute(event)
		}
	}
}

/**
 * Builds the composed key strategies from the Java factory with the same intervals.
 */
object FactoryInputKeyStrategy {
	/**
	 * Builds a repeating binding with a 25 millisecond interval, or 100 milliseconds while control wraps it.
	 *
	 * @param Key? controlKey The control key that gates the binding, or null for an ungated binding.
	 * @param Key key The key that triggers the action.
	 * @param Function command The action run when the binding fires.
	 * @return StrategyInputKey The composed strategy.
	 */
	fun createKeyInterval25(controlKey: Key?, key: Key, command: () -> Unit): StrategyInputKey {
		if (controlKey == null) {
			return InputKeyInterval(key, 25, createKeyRepeat(null, key, command))
		}

		return InputKeyControl(controlKey, InputKeyInterval(key, 100, createKeyRepeat(null, key, command)))
	}

	/**
	 * Builds a once-per-press binding.
	 *
	 * @param Key? controlKey The control key that gates the binding, or null for an ungated binding.
	 * @param Key key The key that triggers the action.
	 * @param Function command The action run when the binding fires.
	 * @return StrategyInputKey The composed strategy.
	 */
	fun createKeyOnce(controlKey: Key?, key: Key, command: () -> Unit): StrategyInputKey {
		if (controlKey == null) {
			return InputKeyOnce(createKeyRepeat(null, key, command))
		}

		return InputKeyControl(controlKey, InputKeyOnce(createKeyRepeat(null, key, command)))
	}

	/**
	 * Builds the leaf key repeat strategy.
	 *
	 * @param Key? controlKey The control key that gates the binding, or null for an ungated binding.
	 * @param Key key The key that triggers the action.
	 * @param Function command The action run when the binding fires.
	 * @return StrategyInputKey The composed strategy.
	 */
	fun createKeyRepeat(controlKey: Key?, key: Key, command: () -> Unit): StrategyInputKey {
		if (controlKey == null) {
			return InputKeyRepeat(key) { command() }
		}

		return InputKeyControl(controlKey, InputKeyRepeat(key) { command() })
	}
}

/**
 * A listener that fires once per fresh key press.
 *
 * @property StrategyInputKey strategy The composed once strategy.
 */
class ListenerKeyPressOnce(
	command: () -> Unit,
	key: Key,
	controlKey: Key? = null,
) : InputListener {
	private val strategy: StrategyInputKey = FactoryInputKeyStrategy.createKeyOnce(controlKey, key, command)

	override fun update(event: InputKeyEvent) {
		strategy.execute(event)
	}
}

/**
 * A listener that repeats while its key is held.
 *
 * @property StrategyInputKey strategy The composed interval strategy.
 */
class ListenerKeyPressInterval(
	command: () -> Unit,
	key: Key,
	controlKey: Key? = null,
) : InputListener {
	private val strategy: StrategyInputKey = FactoryInputKeyStrategy.createKeyInterval25(controlKey, key, command)

	override fun update(event: InputKeyEvent) {
		strategy.execute(event)
	}
}