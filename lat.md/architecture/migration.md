# Migration
The Java package to Kotlin module map, and the parity rule that governs every line of it.

## The rule
Parity with the Java implementation is the product. A feature the Java app shipped must be present and behave the same, or its removal must be stated in this graph and accepted.

That rule is asymmetric on purpose. Adding a feature is allowed and expected, because the port also fixes what the Java version did badly. Removing one is not allowed without a statement, because the Java tree was the description of what the editor was supposed to be until the Kotlin port reached parity; the Java tree has since been removed, and this document remains its historical package map and the record of every accepted drop.

The rule has one exception, and it is stated in the repository's own contract rather than here: dead code does not carry over, and behaviour the standard library already provides is not reimplemented. Every drop is listed under "What is dropped" with its reason, so that the drop is a decision rather than an omission.

## How the rule is proven
Two mechanisms, and neither of them is a review.

The corpus is a set of real documents and textures that the checks run against. A gated test that needs a sample asks for it through `requireSample` in `:testkit`, and the run reports it as skipped and names it, rather than passing on nothing. The corpus is what turns a claim about the format into a measurement, because it holds documents produced by the Java editor, documents produced by Vintage Story, and the textures that go with them.

The round trip is the other mechanism, and it gates the format-write side specifically: open a document, re-save it, reopen it, and nothing is lost. A change to the writer that loses a field fails the check against the corpus before it merges.

The port checklist is the per-area ledger that ties the two together. Each area of the Java implementation has a list of the behaviours it shipped, and each line names the Java code that implements it and the Kotlin code that now does. A line with no Kotlin counterpart is either a stated drop or an unfinished port, and the checklist is what the parity review walks.

The measured gap between the Java implementation and the Kotlin one is tracked separately, in [[roadmap]] and [[capability-gap]], so that an acknowledged gap is visible rather than assumed away.

## The package map
Every Java package has a Kotlin destination, and the rule is that nothing is left behind.

| Java package | Kotlin module and package | What happens |
|---|---|---|
| `model` | `:runtime`, `at.vintagestory.modelcreator.runtime` | rewrite |
| `model.proxy` | `:runtime`, `at.vintagestory.modelcreator.runtime` | translate |
| `enums` | `:runtime` and `:render` | rewrite |
| `util` | `:geometry`, `:format` and `:storage` | translate, split by subject |
| `util.screenshot` | `:storage`, `at.vintagestory.modelcreator.storage` | rewrite |
| `util.watchservice` | `:storage`, `at.vintagestory.modelcreator.storage` | rewrite |
| `interfaces` | `:edit` and `:render` | replace |
| `input.command` | `:edit`, `at.vintagestory.modelcreator.edit` | rewrite |
| `input`, `input.key`, `input.key.strategy`, `input.listener` | `:ui` | rewrite |
| `gui` | `:ui`, `at.vintagestory.modelcreator.ui` | rewrite |
| `gui.animationsdialog` | `:ui` | rewrite |
| `gui.left` | `:ui` | rewrite |
| `gui.middle` | `:render`, `at.vintagestory.modelcreator.render` | rewrite |
| `gui.right` | `:ui` | rewrite |
| `gui.right.attachmentpoints` | `:ui` | rewrite |
| `gui.right.element` | `:ui` | rewrite |
| `gui.right.face` | `:ui` | rewrite |
| `gui.right.keyframes` | `:ui` | rewrite |
| `gui.texturedialog` | `:ui` | rewrite |

The split of the root package follows the module map rather than the package.

| Java class | Kotlin module and package | What happens |
|---|---|---|
| `Importer` | `:format`, `at.vintagestory.modelcreator.format` | rewrite |
| `Exporter` | `:format` | rewrite |
| `Project` | `:edit` | rewrite |
| `ProjectChangeHistory` | `:edit` | rewrite |
| `ModelCreator` | `:ui` | rewrite |
| `Camera` | `:render` | rewrite |
| `Start` | `:desktop`, `at.vintagestory.modelcreator.desktop` | rewrite |
| `EventQueueProxy` | none | drop |

`Importer` and `Exporter` become a codec in `:format`, because a document format is read and written by a codec registered in the format registry rather than by a bespoke facade. `Project` and `ProjectChangeHistory` become the editor session in `:edit`, where the model is immutable and the history holds snapshots. `ModelCreator` becomes the shared shell in `:ui`, and `Start` becomes the thin desktop entry point.

## The model package
Every class in `model` is rewritten rather than translated, because the Java classes embed draw code and read global state.

| Java class | What happens |
|---|---|
| `Element` | rewrite; data only, no draw code, no `ModelCreator` reads |
| `Face` | rewrite; the GL name and the scratch vectors are renderer state and go with the renderer |
| `Animation` | rewrite |
| `AnimationFrame` | rewrite |
| `AnimFrameElement` | rewrite; the `AttachmentPoints` list stops pretending to be a list of `IDrawable` |
| `AttachmentPoint` | rewrite |
| `TextureEntry` | rewrite; the file watcher leaves for `:storage` |
| `PendingTexture` | rewrite; the queue moves to `:storage` |
| `FaceDimension` | rewrite |
| `Sized` | translate; a two-field data class |
| `BooleanParam` | drop; a return value carries the flag |
| `ParentElemEntry` | translate; it belongs to the step-parent picker in `:ui` |
| `ClipboardTexture` | translate; it is a texture code and it belongs to `:ui` |
| `RenderFaceTask` | translate; it moves to `:ui` with the UV sidebar that uses it |
| `IntRef`, `JsonElement`, `JsonFace`, `JsonShape` | drop; dead code |
| `FocusListenerImpl` | drop; an empty AWT listener |

`model.proxy.ElementCardinalTranslate` translates unchanged. It moves an element's start and origin by the same offset when a camera turns past a cardinal boundary, and it has no state of its own.

## The enum package
Six enum types, five destinations, and one drop.

| Java class | What happens |
|---|---|
| `BlockFacing` | rewrite; a class with six static instances becomes an enum |
| `EnumAxis` | rewrite; `Axis` |
| `EnumEntityActivityStoppedHandling` | rewrite; `EntityActivityStoppedHandling` |
| `EnumEntityAnimationEndHandling` | rewrite; `EntityAnimationEndHandling` |
| `EnumFonts` | rewrite into `:render`; it is a font atlas, not a model enum |
| `EnumNodeType` | drop; dead code |

The two handling enums keep their constant order, and the document writes them by constant name (`Rewind`, `Repeat`, ...), not by index. The reader resolves names with `valueOf`, so the names are the format contract and the order is kept for parity with the Java declaration.

## The util package
The util package is the one that splits three ways, because it never was one subject.

| Java class | Kotlin module | What happens |
|---|---|---|
| `Mat4f` | `:geometry` | translate; pure maths, and the largest single file in the Java tree |
| `Vec3f` | `:geometry` | translate |
| `Vec3i` | `:geometry` | drop; dead code |
| `QUtil` | `:geometry` | translate |
| `GameMath` | `:geometry` | translate |
| `VecUtil` | `:geometry` | translate |
| `UVMapExporter` | `:format` | rewrite; it writes a PNG of the UV layout |
| `AwtUtil` | `:ui` | rewrite; a Swing document listener becomes Compose state |
| `Url` | `:storage` | rewrite; `java.awt.Desktop` becomes a native opener |
| `StreamUtils` | `:storage` | drop in favour of the Kotlin standard library |
| `Parser` | `:ui` | drop in favour of the Kotlin standard library's nullable conversions |
| `Clipboard` | `:ui` | rewrite; the static slot becomes UI state |
| `EnumValueType` | none | drop; dead code |

`Mat4f` is a port of `glMatrix`, so it translates mechanically, and it stays in `:geometry` because it knows nothing about models or pixels.

## The screenshot and watcher packages
Both packages go to `:storage`, which owns files, directories, capture and watching.

| Java class | What happens |
|---|---|
| `ScreenshotCapture` | rewrite; the GL front-buffer read becomes a device read-back |
| `PendingScreenshot` | rewrite |
| `ScreenshotCallback` | rewrite |
| `AnimationCapture`, `AnimationPngCapture` | rewrite |
| `AnimatedGifCapture`, `GifSequenceWriter` | rewrite |
| `Uploader` | rewrite; the imgur upload is a shipped feature and it keeps working |
| `Service`, `DirectoryWatchService`, `SimpleDirectoryWatchService` | rewrite; the JDK watch service stays, the interface is Kotlin-shaped |

`Uploader` posts to `https://api.imgur.com/3/image` with a client id in the source. It is a shipped behaviour, so it carries over, and the credential moves into the settings rather than staying in the code.

## The interface package
The four interfaces are replaced rather than ported, because each one exists to work around a Java type problem that Kotlin does not have.

| Java interface | What happens |
|---|---|
| `IDrawable` | drop; it exists so an element and an animation frame element can be drawn through one call, and the renderer walks two typed trees instead |
| `IElementManager` | drop; it is the UI's handle on the selection, and the session exposes that directly |
| `ITextureCallback` | translate; a function type in `:storage` |
| `IValueUpdater` | drop; a Swing component listener has no counterpart |

## The input packages
The command registry is `:edit`, and the key layer is `:ui`.

| Java class | What happens |
|---|---|
| `input.command.ProjectCommand` | rewrite; a command interface over the session |
| `input.command.CommandUndo`, `CommandRedo`, `CommandSave` | rewrite |
| `input.command.CommandReloadTexture`, `CommandToggleTexture`, `CommandRandomizeTexture` | rewrite |
| `input.command.CommandMoveSelectedElement` | rewrite |
| `input.command.CommandInvokeLater` | drop; it deferred a command to the event thread, and the session is already off the event thread |
| `input.command.FactoryProjectCommand` | rewrite; the factory becomes the command registry |
| `input.InputManager`, `input.InputListener` | rewrite; the subscriber list becomes the registry |
| `input.key.InputKeyEvent` | rewrite; it carries LWJGL 2 key codes, and the port carries Compose key strokes |
| `input.key.strategy.*` | rewrite; the once, repeat, interval and control strategies become key bindings |
| `input.listener.*` | rewrite |

The Java key layer hard-codes LWJGL key codes and the Java binding table. The port keeps the bindings and the strategies and replaces the key source, so that a rebind takes effect in the menus, the toolbars and the shortcuts at once.

## The gui packages
Every `gui` class is rewritten, because Swing and SWT do not carry over. The package names survive as the Compose subpackages, so that the historical Java and the Kotlin trees could be read side by side during the port.

| Java package | Kotlin subpackage |
|---|---|
| `gui` | `ui.shell`, `ui.dialogs` |
| `gui.animationsdialog` | `ui.animations` |
| `gui.left` | `ui.keyframes`, `ui.uv` |
| `gui.middle` | `render` |
| `gui.right` | `ui.tree` |
| `gui.right.attachmentpoints` | `ui.attachmentpoints` |
| `gui.right.element` | `ui.element` |
| `gui.right.face` | `ui.face` |
| `gui.right.keyframes` | `ui.keyframes` |
| `gui.texturedialog` | `ui.texture` |

Two Swing and SWT specifics change shape rather than disappear. `GuiMenu` opens a file dialog through an SWT `Display`, `Shell` and `FileDialog`, and that goes to the native file picker in `:storage`. `ElementKeyFrameRotationPanel` registers SWT focus listeners, and that goes to Compose focus handling.

`gui.middle.ModelRenderer` is the exception to "every gui class is rewritten into `:ui`". It is the viewport, so it belongs to `:render`, and it is rewritten rather than ported because the fixed-function pipeline it uses does not exist in a GL 3.3 core context.

## What is dropped
Every drop is stated here with its reason, so that the drop is a decision rather than an omission.

| Java class | Why it is dropped | Kind |
|---|---|---|
| `enums.EnumNodeType` | one reference in the whole tree, and it is its own declaration | dead code |
| `util.EnumValueType` | one reference in the whole tree, and it is its own declaration | dead code |
| `util.Vec3i` | one reference in the whole tree, and it is its own declaration | dead code |
| `model.IntRef` | two references in the whole tree, and both are this class | dead code |
| `util.IntRef` | two references in the whole tree, and both are this class | dead code |
| `model.JsonElement`, `model.JsonFace`, `model.JsonShape` | no references outside themselves; the JSON reader is Gson's, and these shadow its names | dead code |
| `model.FocusListenerImpl` | an AWT focus listener whose own two methods are empty, used only as a base for anonymous subclasses | replaced |
| `input.command.CommandInvokeLater` | a Swing event-thread deferral, and the session is already off the event thread | replaced |
| `util.StreamUtils` | one caller, and the Kotlin standard library reads the stream directly | replaced |
| `util.Parser` | several callers, and the Kotlin standard library parses the text directly | replaced |
| `EventQueueProxy` | it pushed a proxy onto the AWT event queue to make the Swing repaint behave, which is not a problem Compose has | replaced |

The five dead-code rows carry no behaviour to lose. The six replaced rows do carry behaviour, and it survives in the thing that replaces them: the standard library in two cases, Compose focus handling in one, and the session's own threading in the other three.

## What is new
Three capabilities have no Java counterpart, and they are the reason three modules exist.

| Capability | Module | Why |
|---|---|---|
| the headless diagnostic tool | `:cli` | the Java app could only be exercised with a window open |
| the JSON settings engine | `:settings` | the Java preferences lived in a platform registry store, which is not portable and not readable |
| the mesh builder as a separate layer | `:interop` | in Java the mesh was built during the draw call, which made it impossible to test without a GL context |

The format registry is also new in the sense that it is explicit. The Java implementation had one document format and read it through a dedicated `Importer`, and the port makes the format a codec registered in a registry so that the second format has somewhere to go.

## Related
The modules the map lands in, and the two records that track the parity gap.

- [[architecture]] — the layer ladder the map lands on
- [[modules]] — the per-module detail and the dependency table
- [[domain-model]] — what the rewritten model package holds
- [[data-flow]] — how the layers connect end to end
- [[roadmap]] — the measured parity gap and its priority tiers
- [[fidelity-contract]] — what the format must preserve
