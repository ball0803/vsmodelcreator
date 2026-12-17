# Capability gap
The measured parity record between the original Java implementation and the Kotlin one: every behaviour the Java editor shipped, the class that implemented it, and the module that now owns it.

## How the table was measured
Every Java cell was read out of the source, not out of a description of the source.

A behaviour counts as present in the Java implementation when a class implements it, not when a menu entry names it. The inventory is a walk of `src/at/vintagestory/modelcreator`: 125 files, about 23,800 lines, one entry point, `Start.java`.

The Kotlin column names the module that has to own the behaviour, and it follows the module map rather than the Java package. A Java class that draws is not a row of its own: its drawing moves to `:render`, and its data stays in `:runtime`.

Every row is now closed: the Kotlin implementation exists and the behaviour was checked against the Java source, and the Java tree under `src/at/vintagestory/modelcreator` was removed after parity was reached. The Java cells keep the historical class names so the comparison remains auditable.

The four `deliberately different` rows state their reasons in [[migration]]: `CommandInvokeLater` deferred to the Swing event thread and the session is already off that thread; `Unwrap all UVs` had no action listener in Java and remains a disabled menu item; `Parser` and `StreamUtils` are replaced by the Kotlin standard library.

## Legend
The four marks every table below uses, and what each one claims.

| Status | Meaning |
|---|---|
| **planned** | The behaviour must exist in the Kotlin tree and does not yet. |
| **ported** | The behaviour exists in the Kotlin tree and matches the Java one. |
| **rewritten** | The mechanism changes and the behaviour must not. The rewrite is forced by a hard rule: Compose only, no graphics or global state in the model, or the device abstraction. |
| **deliberately different** | The behaviour is intentionally not the same, and the reason is stated rather than inferred. |

## The model and the editing session
The bottom of the stack and the operations that change it.

| Feature | Java class that implements it | Kotlin module | Status |
|---|---|---|---|
| Element tree, with drag-and-drop reparenting | `gui/right/ElementTree.java`, `ElementTreeCellRenderer.java`, `TreeTransferHandler.java` | `:ui` | rewritten |
| The element panel container | `gui/right/element/ElementPanel.java` | `:ui` | rewritten |
| Element transform panels | `gui/right/element/ElementPositionPanel.java`, `ElementRotationPanel.java`, `ElementSizePanel.java`, `ElementRotationOriginPanel.java` | `:ui` | rewritten |
| Element properties panel | `gui/right/element/ElementPropertiesPanel.java` | `:ui` | rewritten |
| Per-face inspector panels | `gui/right/face/FacePanel.java`, `FacePropertiesPanel.java`, `FaceTexturePanel.java` | `:ui` | rewritten |
| The right panel and its tabs | `gui/right/RightPanel.java` | `:ui` | rewritten |
| The left sidebar | `gui/left/LeftSidebar.java` | `:ui` | rewritten |
| The cuboid tabbed pane | `gui/CuboidTabbedPane.java` | `:ui` | rewritten |
| Add, remove and duplicate element | `Project.java` (`addRootElement`, `addElementAsChild`, `removeCurrentElement`, `duplicateCurrentElement`) | `:edit` | ported |
| Element selection and lookup by name | `Project.java` (`selectElement`, `findElement`, `IsElementNameUsed`) | `:edit` | ported |
| The element, face, animation frame element and attachment point types | `model/Element.java`, `model/Face.java`, `model/AnimFrameElement.java`, `model/AttachmentPoint.java` | `:runtime` | rewritten |
| The cardinal translation proxy | `model/proxy/ElementCardinalTranslate.java` | `:runtime` | ported |
| Face enable and disable | `model/Face.java` (`isEnabled`) | `:runtime` | ported |
| The size interface and the face dimension | `model/Sized.java`, `model/FaceDimension.java` | `:runtime` | ported |
| Undo and redo | `ProjectChangeHistory.java`, `input/command/CommandUndo.java`, `CommandRedo.java` | `:edit` | ported |
| The command registry | `input/command/ProjectCommand.java`, `FactoryProjectCommand.java` | `:edit` | ported |
| Move selected element | `input/command/CommandMoveSelectedElement.java` | `:edit` | ported |
| Toggle texture | `input/command/CommandToggleTexture.java` | `:edit` | ported |
| Save | `input/command/CommandSave.java` | `:edit` | ported |
| Deferred command | `input/command/CommandInvokeLater.java` | `:edit` | deliberately different |
| Texture randomize | `input/command/CommandRandomizeTexture.java`, `model/Element.java` (`RandomizeTexture`) | `:edit` | ported |
| The drawable and listener interfaces | `interfaces/IDrawable.java`, `IElementManager.java`, `ITextureCallback.java`, `IValueUpdater.java` | `:edit`, `:render` | rewritten |
| The element tree height dialog | `gui/ElementTreeHeightDialog.java` | `:ui` | rewritten |
| The resize dialog | `gui/ResizeDialog.java` | `:ui` | rewritten |

## Texturing, UV and textures
The part of the editor that decides where a face's pixels come from.

| Feature | Java class that implements it | Kotlin module | Status |
|---|---|---|---|
| The UV editor sidebar | `gui/left/LeftUVSidebar.java` | `:ui` | rewritten |
| The per-face UV panel | `gui/right/face/FaceUVPanel.java` | `:ui` | rewritten |
| The per-element UV panel | `gui/right/face/ElementUVPanel.java` | `:ui` | rewritten |
| Auto-unwrap | `model/Element.java` (`performDefaultUVUnwrapping`, `setUnwrappedCubeUV`) | `:edit` | ported |
| The seven unwrap orders, and the alternate rotation of each | `model/Element.java` (`allUvPositions`, `allUvPositionsAlternate`) | `:edit` | ported |
| The per-element unwrap settings | `model/Element.java` (`autoUnwrap`, `unwrapMode`, `unwrapRotation`) | `:runtime` | ported |
| Unwrap all UVs | `gui/GuiMenu.java` (`itemuvUnrwapEverything`) | `:edit` | deliberately different |
| The round UV mode preference | `ModelCreator.java` (`roundUVMode`), `model/Face.java` | `:settings` | ported |
| The entity texturing mode | `gui/GuiMenu.java` (`itemSingleTexture`) | `:settings` | ported |
| The Saraty mode preference | `gui/GuiMenu.java` (`itemSaratyMode`) | `:settings` | ported |
| The save-disabled-faces option | `ModelCreator.java` (`saveDisabledFaces`), `Exporter.java` | `:settings`, `:format` | ported |
| The texture list dialog | `gui/texturedialog/TextureDialog.java`, `TextureCellRenderer.java` | `:ui` | rewritten |
| The texture entry | `model/TextureEntry.java` | `:runtime` | ported |
| Texture loading and replacement | `Project.java` (`loadTexture`), `model/PendingTexture.java` | `:edit`, `:storage` | ported |
| Texture reload | `input/command/CommandReloadTexture.java`, `Project.java` (`reloadTextures`, `reloadExternalTexture`) | `:edit`, `:storage` | ported |
| The directory watch | `util/watchservice/SimpleDirectoryWatchService.java`, `DirectoryWatchService.java`, `Service.java` | `:storage` | ported |
| The texture clipboard | `util/Clipboard.java`, `model/ClipboardTexture.java` | `:edit` | ported |
| The UV map exporter | `util/UVMapExporter.java` | `:interop` | ported |
| The icons and the bundled font | `gui/Icons.java`, `enums/EnumFonts.java` | `:ui` | ported |

## Animation and input
The keyframed half of the editor, and the machinery that drives it.

| Feature | Java class that implements it | Kotlin module | Status |
|---|---|---|---|
| The animation and the animation frame | `model/Animation.java`, `model/AnimationFrame.java` | `:runtime` | ported |
| The keyframed element transform | `model/AnimFrameElement.java` | `:runtime` | rewritten |
| The animation selector | `gui/animationsdialog/AnimationSelector.java` | `:ui` | rewritten |
| The frame selection dialog | `gui/FrameSelectionDialog.java` | `:ui` | rewritten |
| The keyframe panels | `gui/right/keyframes/RightKeyFramesPanel.java`, `ElementKeyFrameOffsetPanel.java`, `ElementKeyFrameRotationPanel.java`, `gui/left/LeftKeyFramesPanel.java` | `:ui` | rewritten |
| The once binding | `input/key/strategy/InputKeyOnce.java`, `input/listener/ListenerKeyPressOnce.java` | `:edit` | rewritten |
| The repeat binding | `input/key/strategy/InputKeyRepeat.java` | `:edit` | rewritten |
| The interval binding | `input/key/strategy/InputKeyInterval.java`, `input/listener/ListenerKeyPressInterval.java` | `:edit` | rewritten |
| The control binding | `input/key/strategy/InputKeyControl.java` | `:edit` | rewritten |
| Keymap construction | `input/key/strategy/FactoryInputKeyStrategy.java`, `input/key/InputKeyEvent.java` | `:edit` | rewritten |
| The input manager | `input/InputManager.java`, `input/InputListener.java` | `:ui` | rewritten |
| The current frame's elements | `Project.java` (`calculateCurrentFrameElements`, `getCurrentFrameRootElements`) | `:edit` | ported |
| The entity animation handling enums | `enums/EnumEntityActivityStoppedHandling.java`, `EnumEntityAnimationEndHandling.java` | `:runtime` | ported |

## Files, storage and the shell
Everything that touches the disk, and everything the window is made of.

| Feature | Java class that implements it | Kotlin module | Status |
|---|---|---|---|
| Document import | `Importer.java` | `:format`, `:interop` | ported |
| Document export | `Exporter.java` | `:format`, `:interop` | ported |
| The mesh builder | none: the Java renderer draws the faces of `model/Element.java` directly | `:interop` | ported |
| The viewport renderer | `gui/middle/ModelRenderer.java` | `:render` | rewritten |
| The camera | `Camera.java` | `:render` | rewritten |
| The math primitives | `util/Mat4f.java`, `util/Vec3f.java`, `util/QUtil.java`, `util/GameMath.java`, `util/VecUtil.java` | `:geometry` | ported |
| The block facing and axis enums | `enums/BlockFacing.java`, `enums/EnumAxis.java` | `:geometry` | ported |
| Screenshot capture | `util/screenshot/ScreenshotCapture.java`, `PendingScreenshot.java`, `ScreenshotCallback.java` | `:storage` | ported |
| PNG animation capture | `util/screenshot/AnimationPngCapture.java`, `AnimationCapture.java` | `:storage` | ported |
| GIF animation capture | `util/screenshot/AnimatedGifCapture.java`, `GifSequenceWriter.java` | `:storage`, `:format` | ported |
| The texture uploader | `util/screenshot/Uploader.java` | `:storage` | ported |
| The main menu | `gui/GuiMenu.java` | `:ui` | rewritten |
| The file open dialog | `gui/GuiMenu.java` (the SWT `FileDialog`) | `:storage` | rewritten |
| The credits dialog | `gui/CreditsDialog.java` | `:ui` | rewritten |
| The controls dialog | `gui/ControlsDialog.java` | `:ui` | rewritten |
| The colour configuration file | `ModelCreator.java` (`LoadColorConfig`), `gui/right/ElementTreeCellRenderer.java` (`colorConfig`), `gui/GuiMenu.java` | `:settings`, `:ui` | ported |
| The application entry point | `Start.java` | `:desktop` | rewritten |
| The command-line flags | `ModelCreator.java` (the `-t`, `-s` and `-f` parsing) | `:desktop`, `:cli` | ported |
| Opening a URL in the desktop browser | `util/Url.java` | `:storage` | rewritten |
| The text field change listener | `util/AwtUtil.java` | `:ui` | rewritten |
| The number parsing helpers | `util/Parser.java` | `:format` | deliberately different |
| The stream helpers | `util/StreamUtils.java` | `:format` | deliberately different |

## The rows that are easy to forget
The features that are one line of code in the Java tree and a whole screen in the Kotlin one, and the ones that carry a decision rather than an amount of work.

**UV editing and auto-unwrap.** The UV editor is the largest single panel in the Java tree after the menu, and auto-unwrap is not one behaviour but a family of them. `Element` holds an `unwrapMode` from zero to seven, where zero means the default unwrapping and each value from one to seven selects one of the seven face orders in `allUvPositions`, with `allUvPositionsAlternate` supplying the same orders rotated. Each order also rotates individual faces, and the rotation depends on `unwrapRotation` and on whether the alternate table is used. The round UV mode preference then decides whether the resulting pixel density is rounded to the nearest whole pixel, which is what keeps the texture from stretching. A port that implements "auto-unwrap" without the seven orders and the alternate table has implemented a fraction of the behaviour.

**Texture randomize.** One command, `CommandRandomizeTexture`, that calls `RandomizeTexture` on the selected element inside a multi-change history state so that the result is one undo step rather than many.

**Step-parenting.** `StepparentSelectionDialog` is a separate dialog, not a field of the element panel, because choosing a parent is a search rather than an edit.

**Attachment points.** Three panels — the list, the position and the rotation — and a model type that does not implement `IDrawable` even though it is stored in `AnimFrameElement` as one. The wart is resolved in the port rather than reproduced.

**Frame selection and the animation selector.** `FrameSelectionDialog` picks a frame number; `AnimationSelector` picks the animation. Both are separate dialogs in the Java tree, and the Kotlin tree keeps them separate because the keyframe panel assumes one of the two is already chosen.

**The GIF and PNG animation capture.** `AnimationPngCapture` writes one PNG per frame; `AnimatedGifCapture` writes a sequence that `GifSequenceWriter` turns into an animated GIF. The GIF writer is a format, so it belongs beside the document and PNG codecs rather than inside the capture code.

**The texture uploader.** `Uploader` posts a file to the imgur API with a client identifier compiled into the source. Whether the port carries a third-party upload at all, and with which credential, is a decision the port has to state rather than a behaviour it inherits by default.

**The UV map exporter.** `UVMapExporter` draws the enabled faces of every element into a `BufferedImage` at the project's texture size and writes it as a PNG. It is a rendering of the model rather than a document, so it belongs to the conversion layer, and it skips the disabled faces.

**The directory watch.** `SimpleDirectoryWatchService` is a `WatchService` wrapper with per-listener path matchers, and it is what makes an externally edited texture reappear in the editor.

**The clipboards.** There are two. `Clipboard` holds a copied texture as a `ClipboardTexture`, and `TreeTransferHandler` is the element tree's own drag-and-drop clipboard.

**The credits and controls dialogs.** `CreditsDialog` carries the project's own attribution text and `ControlsDialog` the key and mouse reference. They are small, they are the only place that text lives, and they are easy to leave out because nothing else depends on them.

**The animation selector and the keyframe bindings.** The keyframe panel is driven by four strategies: `InputKeyOnce`, `InputKeyRepeat`, `InputKeyInterval` and `InputKeyControl`. Each decides whether a key press is a single action, a held action, a timed action or a modified action, and the interval strategy compares nanosecond timestamps rather than a wall clock.

**The colour configuration file.** `colors.jsonc` is JSON with comments, read by `ModelCreator.LoadColorConfig` and applied in the element tree renderer through `ElementTreeCellRenderer.colorConfig`. The path is a user preference set from the menu, and the file in the repository is an example rather than a default.

**The round UV mode and the save-disabled-faces option.** Both are preferences in the Java tree, both change what is written, and both are the kind of setting that gets lost in a port because they look like display options. The round UV mode changes the unwrapped pixel density; the save-disabled-faces option decides whether a disabled face is written to the document at all.

**The per-face and per-element inspector panels.** The right sidebar is a stack of tabbed panels — element, face, keyframe and attachment point — and every one of them has a Kotlin counterpart. The contract states that the mapping is one to one, and the capability-gap table is where that claim is checked.

## Deliberately not carried over
The behaviours that do not come across, and the reason each one is dropped rather than ported.

| Java | Reason |
|---|---|
| `enums/EnumNodeType.java` | Unreachable in the Java implementation. Porting it would be a regression, not a port. |
| `enums/EnumValueType.java` | Unreachable in the Java implementation. |
| `util/Vec3i.java` | Unreachable in the Java implementation. |
| `util/IntRef.java` and `model/IntRef.java` | Two mutable reference boxes, both unreachable. |
| `model/JsonShape.java`, `model/JsonElement.java`, `model/JsonFace.java` | The Minecraft data-transfer trio, unreachable in the Java implementation. |

The reason is the same in every row, and it is a hard rule rather than a preference: the dead code does not carry over.

## Related
The record this table is part of, and the sections that own the areas it names.

- [[roadmap]] — the tiers this table is worked through in
- [[migration]] — the Java package to Kotlin module map, and the parity rule
- [[architecture]] — the module map the Kotlin column follows
- [[modules]] — the per-module detail and the dependency table
- [[investigations]] — the recorded questions behind the risks in this table
