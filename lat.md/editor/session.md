# Session

The editing session over the immutable model: its state, its undo stack, and the way a change is committed.

## The session over the immutable model

`:edit` holds `EditorSession`. It owns the current model, the selection, and the undo stack, and it is the only thing that produces a new model.

The Java implementation had the same shape, with `Project` playing the part of the session and `ModelCreator.currentProject` holding the instance. What the port changes is that the model underneath stops being a live object graph: it becomes data, so producing the next model is a copy rather than a mutation.

That is what makes snapshot undo affordable. Every edit produces a new model and the old one is kept, so undo is a pointer move rather than an inverse operation.

## The state it holds

The session holds the model, and beside it the things that describe the editing rather than the model.

| State | In the Java implementation |
|---|---|
| The model | `ModelCreator.currentProject`, a `Project` |
| The selected element | `Project.SelectedElement` |
| The selected face | `Element.selectedFace` |
| The selected animation | `Project.SelectedAnimation` |
| The selected attachment point | `Project.SelectedAttachmentPoint` |
| The playhead | `Animation.currentFrame` |
| The dirty flag | `Project.needsSaving` |
| The element tree | `ElementTree`, shared across snapshots |
| The backdrop and mount backdrop projects | `currentBackdropProject`, `currentMountBackdropProject` |

Selection is session state, not model state, and the document never carries it.

The element tree is the exception that proves the rule: it is a Swing widget, so it cannot be cloned into a snapshot, and the undo machinery carries it across by reference and repopulates it.

## Undo and redo

`ProjectChangeHistory` is the undo stack. It holds up to a hundred snapshots of the project, and an index into them.

Index 0 is the newest state, index 1 is one undo back, and so on. Undo moves the index up and applies the snapshot it lands on; redo moves it down. Both refuse to move past the ends rather than throwing.

Applying a snapshot does more than swap the model in. It clones the snapshot, keeps the element tree across, resolves the previously selected element by name in the new model, reloads the model into the tree, restores the selected animation and its current frame, rebuilds the step-parent relationships, refreshes every value, and reloads the folded nodes of the tree.

Resolving the selection by name is the whole reason the snapshot can be a copy rather than a live graph. An element is found again by the name it had, which is the one identifier the document itself uses.

### A multi-change is one step

Some edits touch many things at once. The history stack has a bracketing pair for that: `beginMultichangeHistoryState` opens a block, `endMultichangeHistoryState` closes it.

Inside the block an `addHistoryState` call only records that something wanted to be added. The snapshot is taken once, when the block closes, and only if something asked for it. An edit that turns out to change nothing therefore leaves no entry behind.

## The edit operations

The Java implementation put the operations on the session and on the model alike.

| Operation | Where it lived |
|---|---|
| Add an element | `Project.addElementAsChild`, `Project.addRootElement` |
| Remove an element | `Project.removeCurrentElement` |
| Duplicate an element | `Project.duplicateCurrentElement` |
| Select an element or a face | `Project.selectElement`, `Element.selectedFace` |
| Rename an element | `Element.setName`, guarded by `Project.IsElementNameUsed` |
| Reparent an element | The element tree's drag and drop handler |
| Move an element | `ElementCardinalTranslate.cardinalTranslate` |
| Randomize a texture | `Element.RandomizeTexture` |
| Assign a texture | `Element.setTextureCode` |
| Add or remove a keyframe | `Animation.InsertKeyFrame`, `Animation.RemoveKeyFrame` |
| Toggle a keyframe channel | `Animation.TogglePosition`, `ToggleRotation`, `ToggleStretch` |
| Generate a snow layer | `Project.TryGenSnowLayer` |
| Reduce decimals | `Project.ReduceDecimals` |
| Delete unused textures | `Project.clearUnusedTextures` |

The Tools menu also offers an "Unwrap all UVs" item that has no action listener in the Java implementation. It is a dead menu entry rather than a broken operation, and the port has to decide whether to give it a handler or drop it.

In the port these split along the module line. An operation that changes the model belongs to `:edit`. An operation that only changes what the tree shows does not.

## How a change is committed

The commit is one call, and it does three things: it marks the project as needing a save, it takes a snapshot for the undo stack, and it refreshes the window title.

The call is suppressed while a counter is raised. That counter is how an operation that makes many internal changes still lands as a single undo step: the counter goes up around the internals and comes down before the commit.

The same counter is what the undo machinery raises while it applies a snapshot. Restoring a state is not an edit, so it must not push a new state onto the stack it was just read from.

The Java implementation's counter was a static field on the application class, read from every corner of the code. The port puts the same guard in the session, where the thing being guarded lives.

## What an undo step does not carry

The reference implementation's clone methods are not complete, and the gaps are worth naming before the port copies them.

An element's clone does not copy its gradient-shade flag or its random-draw-offset flag. A face's clone does not copy its reflectivity level. The project's clone does not copy the mount backdrop shape, the missing-texture list or the pending-texture queue.

The texture table is shared by reference across snapshots rather than copied, which is deliberate: the artwork is the same in every snapshot.

Every one of these losses is invisible in the Java implementation because the fields are rarely touched after they are set. A port that copies the clone methods faithfully inherits the losses; a port that fixes them changes behaviour, and that change belongs in the graph. The Kotlin `EditorDocument` snapshots every field as an immutable value, so undo preserves gradient shading, random-draw suppression, face reflectivity, the mount backdrop shape, the missing-texture list, and the collapsed paths.

## Where to go next

The commands that drive these operations, the shell that hosts them, and the model they act on.

- [[commands]] — the registry every operation is dispatched through
- [[editor]] — the session in the module map
- [[domain-model]] — the elements, faces and animations the session edits
- [[ui-shell]] — the panels that call the operations
- [[fidelity-contract]] — what survives a save, and what a save does not have to keep
