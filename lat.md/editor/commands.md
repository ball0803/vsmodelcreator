# Commands

The command registry: the abstraction, the binding layer beneath it, and the rule that every surface dispatches through it.

## The command abstraction

A command is one named operation the editor can perform. The Java implementation expressed it as a single-method interface.

```java
public interface ProjectCommand
{
	public void execute();
}
```

One method, no arguments, no return. The command reaches the model through the static application state, which is exactly the coupling the port removes.

The concrete commands were few, because the Java implementation only extracted the ones the keyboard path needed. The menu never touched them.

| Command | What it does |
|---|---|
| `CommandSave` | Saves to the current path, or opens Save As when the project has never been saved. |
| `CommandUndo` | Moves the history index up and applies the snapshot. |
| `CommandRedo` | Moves the history index down and applies the snapshot. |
| `CommandMoveSelectedElement` | Moves the selected element along a cardinal direction, at a tenth of the step while Ctrl is held. |
| `CommandRandomizeTexture` | Randomizes the selected element's texture inside a multi-change block. |
| `CommandReloadTexture` | Reloads every texture in the project. |
| `CommandToggleTexture` | Flips the flag that turns textured rendering on and off. |

`CommandInvokeLater` wraps another command and defers its execution to the Swing event thread, so a command reached from a key listener runs where Swing expects it. Every command the factory builds is wrapped in it.

## The registry

The Java implementation had a factory rather than a registry. `FactoryProjectCommand` had one `Create...` method per command, and each returned a fresh instance.

A registry is a different thing: a named map from an identifier to a command, so that a menu item, a toolbar button and a key binding can all name the same command without knowing how it is built.

In the port the tables that declare the commands live in the UI commands package, and `registerAll` picks up what those tables list. The palette, the keymap and the menus all read the registry rather than building anything themselves.

The lint rule `vsmc:no-command-outside-tables` holds that line. It reports a command constructed anywhere but the tables, because a command built elsewhere is one the registry does not know about, bound to the widget that built it, and a rebind never reaches it.

## The binding layer

Beneath the commands sits a small key handling layer, and the Java implementation kept it general enough to be worth porting as it stands.

`InputKeyEvent` carries what happened: the key code, the character, whether the key went down or came up, whether the event is an operating-system repeat, and the timestamp in nanoseconds.

`InputManager` holds a list of listeners and fans an event out to all of them. `InputListener` is the one-method interface a listener implements.

`StrategyInputKey` is the same shape one level down: something that takes a key event and decides what to do with it. Four strategies compose into a binding.

| Strategy | What it does |
|---|---|
| `InputKeyRepeat` | The leaf. Runs the command when the event's key code matches and the key is going down. |
| `InputKeyOnce` | Passes the event through only when it is not an operating-system repeat. |
| `InputKeyInterval` | Passes the event through only when enough time has passed since the last one. |
| `InputKeyControl` | Holds the inner strategy back until a control key is down. |

`FactoryInputKeyStrategy` builds the compositions, and the two listeners in the listener package own the result: one for a once-per-press binding and one for a repeating binding.

A binding is therefore a chain. A once binding with a control key is the control strategy wrapping the once strategy wrapping the repeat strategy, with the command at the bottom.

Two details are worth carrying over deliberately. The interval strategy lets the very first event through whatever key it was, because it has nothing to compare against yet, and the leaf strategy is what actually matches the key code. And the factory uses one interval for a plain binding and a longer one when a control key is present, so the two paths do not repeat at the same rate.

A modifier the command needs at run time is not part of the binding. The move command polled the keyboard for the control key itself, because the binding layer had no way to carry a modifier into the command.

## The shortcuts the Java app bound

The application subscribed its bindings in one place, when it was constructed.

| Shortcut | Command |
|---|---|
| Ctrl+Z | Undo |
| Ctrl+Y | Redo |
| Ctrl+S | Save |
| Ctrl+R | Reload textures |
| Ctrl+T | Toggle textures |
| Ctrl+B | Randomize texture |
| PageUp | Move the selected element up |
| Up | Move the selected element forward |
| Right | Move the selected element right |
| Down | Move the selected element backward |
| Left | Move the selected element left |
| PageDown | Move the selected element down |

The six control-key bindings fire once per press. The six movement bindings repeat on an interval, which is what makes holding an arrow key move an element continuously.

Keyboard repeat events were switched on at startup, so the operating system's own repeat reaches the manager and the once strategy can tell a repeat from a fresh press.

## One registry, three surfaces

Menus, toolbars and keyboard shortcuts all dispatch through the same registry, so a rebind takes effect everywhere.

The Java implementation did not do this. The Swing menu bar set its own accelerators and attached its own action listeners, while the key bindings went through the input manager. Ctrl+S was therefore bound twice, once by each, and the two were separate enough that the menu's Save and the shortcut's Save were different code paths that happened to do the same thing.

The port's rule closes that. A command is registered once under an identifier; each surface resolves that identifier; the chord shown next to a command comes from the keymap rather than being typed into a widget.

Two lint rules hold the second half of the rule. `vsmc:no-hand-built-command-row` reports a surface that looks up a chord for itself, because a row built by hand can run one command and advertise another's chord, or stay enabled while its command does not apply. `vsmc:no-command-table-export` reports a table that leaves a property public, because that property is a second list of the same commands that comes apart from the registry the first time a command joins one and not the other.

## Where to go next

The session the commands act on, the shell that shows them, and the rules the command layer has to respect.

- [[session]] — the undo stack the undo and redo commands drive
- [[ui-shell]] — the menu bar and the panels that dispatch the commands
- [[editor]] — the editing session in the module map
- [[lint-rules]] — the full rule set, and the boundary rules that keep the layers apart
