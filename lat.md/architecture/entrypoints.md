# Entrypoints
How each target boots: the desktop application over the shared Compose shell, and the headless diagnostic tool beside it.

## The two targets
There is one editor and two ways to reach it. The desktop application opens a window over the shared shell; the command-line tool reaches the format and conversion layers directly and never opens a window.

```
app/desktop ──► :ui shell ──► :edit ──► :runtime
      │
      └────────► :render, :format, :interop, :storage, :settings

app/cli ─────► :format, :interop, :runtime
```

The CLI depends on neither `:ui` nor `:edit`, so it cannot accidentally pick up editor state. That is the point of it: it is a diagnostic tool over documents, not a second editor.

## The desktop
The Java entry point is `Start.main(String[] args)`, and it is the only `main` method in the whole Java tree. `Start` does four things before the editor exists.

It checks the Java version and refuses to run below 1.8, it sets the `org.lwjgl.util.Debug` property, it resolves the native library directory for the platform, and it installs the look and feel. Then it constructs `ModelCreator` with the window title and the argument array, inside a try block whose catch shows the crash dialog.

`ModelCreator` is a `JFrame` and it does the rest: it reads the preferences, creates the initial empty `Project`, registers the command bindings, lays out the Swing components, creates the LWJGL display parented to the Swing canvas, and enters the render loop.

The Kotlin target replaces this with a `main` that boots the Compose shell. The order of the steps matters, and each one is there for a reason.

| Step | Why it is there |
|---|---|
| read the settings | the shell reads its theme and layout before the first composition |
| install the crash handler | a crash must land in the log, not only on the console |
| resolve the app directories | the settings, the session log and the screenshots need a home |
| open the document named by `-f` | the document has to exist before the first composition |
| open the Compose window | the shell mounts over the document |

The document is opened before the window is composed, deliberately. A newly opened document must never compose once with the previous document's session.

## The command-line flags
Three flags, all of which the Java implementation shipped and all of which must keep working.

| Flag | Java behaviour | Persisted |
|---|---|---|
| `-s <shapePath>` | writes `shapePath` into the preferences | yes |
| `-t <texturePath>` | writes `texturePath` into the preferences | yes |
| `-f <modelFile>` | opens the file as the current document | no |

They are token pairs, and the Java parser reads them positionally: each flag consumes the argument after it, and an unknown token is skipped.

The persistence difference between `-t` and `-s` on one hand and `-f` on the other is not an accident, and it is the reason the flags are written the way they are.

`-t` and `-s` set the two directories the editor resolves assets against. `texturePath` is the base for the texture sub-paths in a document, and it is used by both `Importer.loadTexture` when a texture is not found next to the document and `Exporter.compileTextureList` when the texture table is written. `shapePath` is the base for the backdrop shape files, and `Project.LoadIntoEditor` uses it to find the backdrop a document names.

Because those two are directory settings rather than one-shot actions, they are written into the preferences and they stay there. The Java code writes them with `ModelCreator.prefs.put` at flag-parse time, before the components are created, so the very first load in the session already sees them.

`-f` names one document. It is read into a local variable and used once, at the end of the constructor, to call `ModelCreator.LoadFile`, which runs `Importer.loadFromJSON("normal")` and makes the result the current project. It is not written to the preferences, and it does not survive the session.

The order matters in one more place. The Java constructor reads `showGrid`, `darkMode`, `autoreloadTexture` and the other display preferences at the top, before the flags are parsed. The flags therefore cannot change those settings for the running session, only the two path settings, which are read later at their use sites.

## Where the preferences live
The Java preferences live in a `java.util.prefs` node named `ModelCreator`. `ModelCreator`'s static initialiser opens it with `Preferences.userRoot().node("ModelCreator")`, and every read and write in the application goes through that one node.

The keys it holds are these.

| Key | Type | Meaning |
|---|---|---|
| `texturePath` | string | base directory for document texture sub-paths |
| `shapePath` | string | base directory for backdrop shape files |
| `filePath` | string | the last saved or opened document |
| `colorPath` | string | the element colour configuration file |
| `showGrid` | boolean | the viewport grid |
| `uvRotateRename` | boolean | the Java `saratyMode` toggle; it is persisted and shown in the menu, and the alternate unwrap table is selected by the element's own unwrap rotation instead |
| `roundUVMode` | boolean | round rather than floor the UV extent |
| `saveDisabledFaces` | boolean | write disabled faces into the document |
| `uvShowNames` | boolean | show names in the UV sidebar |
| `darkMode` | boolean | the dark palette |
| `noTexScale` | float | the fallback scale for a texture that has no entry |
| `autoreloadTexture` | boolean | reload a texture when its file changes |
| `repositionWhenReparented` | boolean | move an element when it is re-parented |
| `elementTreeHeight` | int | the height of the element tree panel |

The `colorPath` key is read at startup and, when set, `ModelCreator.LoadColorConfig` parses the file and fills `ElementTreeCellRenderer.colorConfig` with the element name to colour mapping. The file in the repository is `colors.jsonc`, and it is JSON with comments, which Gson's `JsonParser` accepts.

In the Kotlin port these keys live in the JSON settings engine in `:settings`, and the mapping is one to one.

- The node name `ModelCreator` becomes the settings namespace, and the settings file sits under the app's config directory.
- Every key above becomes a field of the settings object, with the same names, so that a settings file written by one build is read by the next.
- The `java.util.prefs` node's write-through behaviour is preserved. The Java `prefs.put` writes immediately and the value is there for the next read, and the settings engine writes the file on the same schedule rather than on exit. A crash must not lose the path the user just typed.
- The defaults are preserved exactly, including the ones that differ from the type's natural zero: `uvRotateRename` defaults to true, `noTexScale` defaults to 2, `elementTreeHeight` defaults to 240.

The `java.util.prefs` mechanism itself does not carry over. It is a platform-specific store with a registry backend on Windows, and the settings have to be a plain JSON file so that they can be read, copied and version-controlled.

## The native library path
The Java `Start` resolves the platform by hand and points LWJGL at the natives tree in the repository:

```
Windows  →  ./natives/windows/
Linux    →  ./natives/linux/
macOS    →  ./natives/macosx/
```

The property it sets is `org.lwjgl.librarypath`, and it is set to the absolute path of that directory. LWJGL 2 shipped its platform binaries as separate files, so the application had to find them.

LWJGL 3 carries its natives inside the dependency jars and extracts them at load time, so the platform switch and the property both disappear. The repository's `natives/` tree was an artefact of the LWJGL 2 layout and has no role in the Kotlin build.

The GL context itself is created by the hidden GLFW window that the desktop target opens for the offscreen render, which is where the context creation belongs once the viewport is no longer embedded in a Swing frame.

## The look and feel
The Java application applies the JTattoo HiFi look and feel.

It does so with a properties block that sets `logoString` to `HiFi` and `centerWindowTitle` to `on`, and then sets `com.jtattoo.plaf.hifi.HiFiLookAndFeel` as the Swing look and feel. The rest of the block is commented out in the source, which records the intended palette without shipping it.

Compose has no look and feel, and the JTattoo dependency does not carry over. The port keeps the intent rather than the mechanism: the app has one theme, it follows the system light and dark setting, and the `darkMode` preference continues to select the dark palette explicitly.

## The crash handler
The Java application catches failures in two places and shows a dialog in both.

`Start.main` wraps the construction of `ModelCreator` and shows a dialog titled "Crash!" carrying the exception and the full stack trace from `ModelCreator.stackTraceToString`. `ModelCreator.loop` wraps the render loop separately and shows "Main loop crashed" with the same detail, because a failure in the loop is a different failure from a failure during startup.

The Kotlin port keeps both distinctions. An uncaught exception handler writes the exception and its stack trace to the session log in the app's data directory and shows a dialog that names the log file, and a failure inside the render loop is reported the same way but identifies the loop as the source.

The log file is the point of the change. The Java version lost the stack trace when the user closed the dialog, because the dialog was the only place it had been written. A crash that is only visible in a modal dialog is a crash the user has to photograph.

## The CLI
The CLI is a new capability with no Java equivalent. It is a headless diagnostic tool over the same format and conversion stack the editor uses, and it depends on neither `:ui` nor `:edit`.

It works on documents and on textures, and it never creates a GL context. A command that needs to know what a document looks like asks `:interop` for the mesh or the texture table rather than rendering it.

The CLI is also the natural place for the checks the editor cannot make about itself, because it runs without a window and without a display.

Its command set is `inspect`, `validate`, `mesh`, `textures`, `diff`, and `help`. `inspect`, `validate`, and `mesh` exit zero on a decoded document even when it carries warnings, and exit one on a decode failure or malformed arguments. `textures` validates each texture's PNG dimensions through `TextureReconcile.validateTextureSize`, `mesh` reads the neutral mesh from `:interop`'s `MeshBuilder`, and `diff` compares two documents through `ModelDiff.compare`.

The Java `-s`, `-t`, and `-f` flags are parsed as token pairs so the headless tool accepts the same command lines. `-f` supplies the document only when no positional document is given; `-t` becomes the ingest texture base path, and `-s` is reported in the output because no headless shape loader consumes it. The values are per-invocation only: `:cli` has no `:settings` dependency and never persists them.

## The launcher
The Java launcher `launch.exe` was removed with the Java tree.

It ran `javaw -jar vsmodelcreator.jar` with the working directory pinned to the install directory and forwarded no command-line arguments, so `-s`, `-t` and `-f` only worked when the jar was invoked directly. The Kotlin desktop entry point receives its arguments directly from the process, so the three flags behave the same whether the application is started from a shortcut or from a shell, and the Gradle packaging produces the distributable lazily from the same build.

## Related
The layers the targets reach, and the modules that own the settings and the storage.

- [[architecture]] — the layer ladder the targets sit on
- [[modules]] — the per-module detail and the dependency table
- [[build-system]] — how the targets are run from the wrapper
- [[rendering]] — the offscreen context the desktop target creates
- [[data-flow]] — how a document reaches the model
- [[editor]] — the session and the command registry behind the shell
