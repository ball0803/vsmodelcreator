# Editor

The editing session, the command registry, the UI shell, and the texture re-import.

## The session

`:edit` holds `EditorSession` over the immutable model, with snapshot undo and one subpackage per editing domain.

Editing logic over `EditorSession` belongs in `:edit`. `:ui` keeps only the pointer and composition bookkeeping that feeds it plain data, because a widget that owns an edit rule cannot be reasoned about without dragging the whole session along.

The Java implementation put the same code in `Project`, `ProjectChangeHistory` and `input/**`, about 1,900 lines. What changes in the port is not the behaviour but the ownership: the model becomes plain data, and the session becomes the only thing that mutates it.

See [[session]] for the state, the undo stack, and the edit operations.

## The command registry

Every editor operation is a named command in one registry. Menus, toolbars and keyboard shortcuts all dispatch through it, so a rebind takes effect everywhere and no widget hardcodes a handler.

The Java implementation did not have this. `GuiMenu` attached an action listener to every menu item, and `ModelCreator` separately subscribed key listeners to an input manager, so the same undo was reachable by two unrelated paths.

See [[commands]] for the abstraction, the binding layer, and the strategies.

## The UI shell

The window is three columns: the keyframe and UV sidebars on the left, the viewport in the middle, the element and face panels on the right. A menu bar runs across the top.

The Java implementation built that shell out of Swing, with the viewport as an LWJGL 2 canvas and the UV sidebar drawn inside the GL context rather than as a Swing component. The port replaces all of it with Compose, and the viewport becomes a GPU surface composited into the Compose tree.

Every string in the chrome is externalized. The document's own field names are not, because they are the game's contract.

See [[ui-shell]] for the layout, the panel inventory, and the menu bar.

## Re-import

The headline workflow: change the texture on disk, and the model picks up the new art without losing the work done to the model.

The mechanism is a directory watch service that notices the change and a pending-texture queue that defers the reload, so the reload never lands in the middle of a frame.

See [[reimport]].

## Where the session sits in the module map

`:edit` depends on `:runtime` and `:geometry` and on nothing else. `:render` is a sibling over `:runtime`, not a layer above it, and `:cli` sees neither.

That separation is what keeps the domain model free of graphics. In the Java tree the model classes embedded GL draw code and read static application state, which is why the port splits the data from the drawing rather than translating it.

Adding a dependency between `:edit` and `:render` is a change to `gradle/module-dependencies.txt` as well, because the table is checked against the real graph. See [[modules]] and [[architecture]].

## Where to go next

The sections of this directory, in the order they matter to an edit.

- [[session]] — the state, the undo stack, and the edit operations
- [[commands]] — the registry, the binding layer, and the shortcuts
- [[ui-shell]] — the three-column layout, the panels, and the menu bar
- [[reimport]] — the texture watch and the pending-texture queue

For how a keystroke reaches the model and comes back as a frame, see [[data-flow]]. For what the editor cannot do yet, measured against the Java implementation, see [[roadmap]].
