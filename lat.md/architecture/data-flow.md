# Data flow
How the layers connect end to end: a document from disk into the model and back out again, and separately a texture edit on disk into the viewport.

## The shape of the system
The Java implementation is one mutable object graph with a static holder in the middle. `ModelCreator.currentProject` points at the live `Project`, and every panel, every renderer and every command reaches it through that static.

The Kotlin port splits it into a pipeline of immutable values with exactly one mutable holder in the middle.

```
file bytes ──► codec ──► document model ──► :interop ──► model
                                                        │
                                      ┌─────────────────┼─────────────────┐
                                      ▼                 ▼                 ▼
                                   EditorSession   :render mesh     :interop export
                                   (mutable)        (pure)           (pure)
```

Everything except the session is pure. The codec, the conversion layer, the mesh builder and the exporters all take a value and return a value, which is what makes them testable without a window, a GL context or a document. The session is the only mutable state, and it is mutable in one specific way: it holds an immutable model and replaces it wholesale.

The Java equivalents of these hops are named in the sections below, because they are the historical record of what the port replaced.

## Opening a document
The Java entry point is `ModelCreator.LoadFile(String filePath)`. It clears the backdrop project, confirms with the user if an unsaved project would be lost, and then hands the path to `Importer`.

```
ModelCreator.LoadFile(path)
        │
        ▼
new Importer(path).loadFromJSON("normal")     ← returns a Project
        │
        ▼
ModelCreator.currentProject = project           ← the Java static holder
        │
        ▼
Project.LoadIntoEditor(rightTopPanel)          ← pushes the tree into the UI
```

`Importer.loadFromJSON` creates the `Project`, opens the file, and calls `Importer.readComponents` with the file's parent directory. `readComponents` parses the JSON with Gson's `JsonParser`, then reads the texture list, the editor settings, the elements and the animations in that order.

The element read is `Importer.readElement`, which returns an `Element` with no parent, and the caller adds it to `project.rootElements`. `Importer.readAnimation`, `Importer.readKeyframe`, `Importer.readKeyframeElemenet`, `Importer.readAttachmentPoint` and `Importer.readFace` do the same for the animation and face levels.

After the import, `ModelCreator.LoadFile` does four things in order: it disposes the previous project's texture watchers, it clears the change history and records the new project as the first state, it calls `currentProject.reloadStepparentRelationShips()`, and it calls `updateValues(null)` so the panels catch up.

The Kotlin port splits that one method into two hops. The codec in `:format` returns the VSMC document's own model type, and the conversion in `:interop` turns that into the `:runtime` model. `:runtime` therefore has no format knowledge, which is the property the module table encodes.

## The texture list
Textures are the one part of the document that is not fully loaded during the import.

`Importer.loadTextures` reads the `textures` object and builds two maps: a code-to-sub-path map and, for entries whose value starts with `#`, an alias that resolves to another code's path. `Importer.loadTextureSizes` reads the `textureSizes` object into `LinkedHashMap<String, int[]>`.

For each texture, `Importer.loadTexture` resolves the file and queues it rather than loading it. It first tries the sub-path as an absolute path, then tries the sub-path under the `texturePath` preference, and only if neither exists does it record the code in `project.MissingTexturesByCode`.

The queue is `PendingTexture`, and the delay is zero here, because these are loads the user is waiting on rather than edits in progress. `Project.LoadIntoEditor` drains `project.PendingTextures` into `ModelCreator.Instance.AddPendingTexture`, and the render loop loads them on its next tick.

The Java rule that a texture's width and height must both be multiples of eight lives in `Project.loadTexture`, which refuses the file and returns the message "Cannot load this texture, the width or length is not a multiple of 8". `Project.reloadExternalTexture` applies the same check on a reload.

## Editing
Every edit in the Java app funnels through the same place.

A panel mutates the model and calls `ModelCreator.DidModify()`, and `DidModify` does three things: it sets `currentProject.needsSaving = true`, it calls `changeHistory.addHistoryState(currentProject)`, and it calls `updateTitle()`.

That is the whole undo mechanism, and it is why the Java change history is a list of deep clones. `ProjectChangeHistory.addHistoryState` clones the project, puts the clone at the front of `ProjectSnapshots`, drops the states below the current one so the redo branch is discarded, and trims the list to `maxHistoryStates` of 100.

Two guards sit around it. `ModelCreator.ignoreDidModify` suppresses history while a load is in flight, and `ProjectChangeHistory.beginMultichangeHistoryState` plus `endMultichangeHistoryState` coalesce a multi-step operation into one history entry, which is what `ModelCreator.ImportFile` uses when it merges an imported model into the current one.

In Kotlin the same funnel exists with a different shape. The session's mutate function produces a new model, pushes one snapshot, and publishes the result. The model itself has no setters and no global state, so nothing can mutate it behind the session's back.

## Undo
Undo is by immutable snapshot in Kotlin and by deep clone in Java, and the Java implementation shows what the snapshot has to restore.

`CommandUndo.execute` calls `ProjectChangeHistory.Undo`, which moves `currentHistoryState` forward and calls `ApplyState`. `ApplyState` clones the snapshot project, swaps it into `ModelCreator.currentProject`, re-points the tree at the new project, finds the previously selected element and animation again by name, calls `LoadIntoEditor`, calls `ModelCreator.reloadStepparentRelationShips()`, and restores the collapsed tree paths.

That list is the specification of what an undo has to restore: the model, the selection, the animation, the current frame, the element tree's expanded state, and the step-parent relations. A snapshot that restores only the model is not a Java-compatible undo.

## Saving
`ModelCreator.SaveProject(File)` is the whole save path.

It builds an `Exporter` over the current project, calls `exporter.export(file)`, records the absolute path on the project, clears `needsSaving`, refreshes the panels, and calls `changeHistory.didSave()`.

`Exporter.export` checks that the parent directory exists and then calls `writeJSONFile`, which renders the document into a buffer and writes it. `Exporter.writeComponents` writes, in order: the `editor` object with `backDropShape`, `collapsedPaths`, `allAngles` and `entityTextureMode`; `textureWidth` and `textureHeight`; the texture sizes; the textures; the `elements` array; and, when the project has any, the `animations` array.

`Exporter.compileTextureList` builds the texture table before anything is written. It walks the element tree, and for each face with a texture code it records the texture's path relative to the `texturePath` preference, falling back to the path under `assets/textures/`, with the separator normalised to a forward slash and the `.png` suffix stripped.

The export of a document must round trip. Open a document, save it, reopen it, and nothing is lost. That check gates any change to the format-write side.

## A texture changes on disk
The watch and reload path is a separate flow from the document flow, and it never touches the document on disk.

```
file modified on disk
        │
        ▼
SimpleDirectoryWatchService.notifyListeners  ← a JDK WatchService on the texture's directory
        │
        ▼
TextureEntry's onFileModify callback
        │   └── returns early unless ModelCreator.autoreloadTexture
        ▼
new PendingTexture(entry, 3)  ──► ModelCreator.Instance.AddPendingTexture
        │
        ▼
the render loop decrements LoadDelay for three frames
        │
        ▼
PendingTexture.load ──► Project.reloadExternalTexture(entry)
        │                      ├── re-read the PNG
        │                      ├── reject it unless both sides are multiples of 8
        │                      └── replace entry.texture and entry.icon
        ▼
the next frame binds the new texture
```

The watcher is registered in the `TextureEntry` constructor, on the texture file's parent directory and file name, and it starts on its own thread. The callback fires on that thread, and the only thing it does is queue a `PendingTexture`; the actual load happens on the render loop's thread.

The three-frame delay is the reason the reload is deferred rather than immediate. The Java comment records that GIMP's save pattern crashed VSModelCreator when the file was read while it was still being written.

The last hop is `Face.bindTexture`, which looks the entry up by texture code in the project and binds `entry.getTexture()`. Because the entry object is mutated in place, the next draw picks up the new pixels without the model changing.

The manual reload path is the same route with a different trigger. `CommandReloadTexture.execute` calls `Project.reloadTextures`, which queues a `PendingTexture` for every entry in the project with a zero delay.

## The seams
Every one of these is a single named type, and in the Kotlin port each is the place where one layer ends and the next begins.

| Seam | Java | Kotlin |
|---|---|---|
| bytes to document | `Importer.loadFromJSON` | a codec in `:format` |
| document to model | `Importer.readElement` and friends | a conversion in `:interop` |
| model to editor | `Project.LoadIntoEditor` | `EditorSession` in `:edit` |
| editor to history | `ModelCreator.DidModify`, `ProjectChangeHistory` | the session's snapshot history |
| model to disk | `Exporter.writeJSONFile` | an export in `:interop` |
| disk to texture | `SimpleDirectoryWatchService` | the watcher in `:storage` |
| texture to pixels | `Face.bindTexture` | the render device in `:render` |

## Related
The layers each seam connects, and the sections that own them in detail.

- [[architecture]] — the layer ladder the seams cross
- [[domain-model]] — what the model holds
- [[rendering]] — the GPU side of the render path
- [[entrypoints]] — how a target boots and hands over a document
- [[editor]] — the session and the command registry
- [[formats]] — the document format and the fidelity contract
