# Roadmap
The completed migration from the Java implementation to the Kotlin one, in seven tiers, ordered so that each tier left the tree green and the next one had something to stand on.

## The tiers
The order follows the module map, not the size of the work.

| Tier | Modules | What the tier establishes |
|---|---|---|
| 1 | `:geometry`, `:runtime` | The math and the model, with no dependencies and no platform code. |
| 2 | `:format`, `:interop` | The document format, the texture format, and every conversion between them and the model. |
| 3 | `:edit`, `:storage`, `:settings`, `:testkit` | The editing session, the files, the settings, and the test support the other tiers rely on. |
| 4 | `:render` | The viewport, the camera, the lighting model, and the device abstraction. |
| 5 | `:ui` | The editor interface, panel for panel against the Java tree. |
| 6 | `:desktop`, `:cli`, packaging | The two entry points, the launcher, the assets, and the installers. |
| 7 | — | The removal of the Java tree, once the port is equivalent. |

## Tier 1 — The foundation
Entry: the module map and `gradle/module-dependencies.txt` exist and the build is green with the module skeleton in place.

Exit: `:geometry` holds the vector, matrix, quaternion and voxel-space math ported from `Mat4f`, `Vec3f`, `QUtil`, `GameMath` and `VecUtil`. `:runtime` holds the immutable model — elements, faces, animations, attachment points, texture entries and the typed ids over them — as plain data, with the embedded draw code and the reads of static application state removed. Neither module declares a project dependency, and `:runtime` has no platform source set.

## Tier 2 — The formats and the conversion
Entry: Tier 1 is green, and the model is the one the Java implementation described.

Exit: the document codec and the PNG codec are registered in the format registry, with no bespoke read and write facade beside them. The ingest, the export, the model diff, the texture re-import reconcile and the mesh builder are in `:interop`. The document round trip passes against the corpus, and no module outside `:format` knows the document format.

## Tier 3 — The session, the files and the settings
Entry: Tier 2 is green, so that a document can be read, written and converted.

Exit: the editor session, the snapshot undo and the command registry are in `:edit`, carrying the Java command set across. App directories, file IO, native dialogs, screenshot capture and the directory watcher are in `:storage`. The settings engine reads the Java preference key names, so an existing installation's settings carry over, and the `-s`, `-t` and `-f` flags are honoured and persist. `:testkit` provides `skipTest` and `requireSample` for the tiers that follow.

## Tier 4 — The renderer
Entry: Tier 3 is green, so that a model can be edited and a file can be read.

Exit: the mesh builder's GPU side, the camera, the lighting model and the viewport renderer are in `:render`. Every GPU operation goes through the device abstraction, and no module outside `:render` makes a GL call. LWJGL 3 replaces LWJGL 2, the fixed-function pipeline becomes shaders and vertex buffers, and the frame is rendered offscreen and copied into a Compose surface.

## Tier 5 — The interface
Entry: Tier 4 is green, so that there is something to draw the model into.

Exit: every panel in the Java tree has a Compose counterpart, and the capability-gap table names one row for each of them. The element tree, the per-face and per-element inspectors, the UV editor, the keyframe panels, the animation selector and the dialogs are Compose. All input dispatches through the command registry, no widget builds a command row, and all UI strings are externalized.

## Tier 6 — The targets and the packaging
Entry: Tier 5 is green, so that there is an application to launch.

Exit: the desktop entry point is a thin shell over the shared UI, and the CLI is headless and depends on neither `:ui` nor `:edit`. The launcher forwards `-s`, `-t` and `-f` instead of dropping them, and the assets sit where the code looks them up. The installers and the portable archive are produced from the Gradle build.

## Tier 7 — The removal of the Java tree
Entry: Tier 6 is green, and no row of the capability-gap table is still marked as planned.

Exit: this tier is complete. `src/` is deleted together with the Ant build (`build.xml`, `build-unsigned.bat`), the vendored SWT/LWJGL 2 jars and natives, `launch.exe`, `innosetup.iss`, the Eclipse project metadata and the Java preferences file. The graph keeps the Java inventory as the historical record of what the port replaced.

## The green-tree rule
Every tier ends with a green tree, and every layer inside a tier does too.

A change is one reviewable change: a hundred lines is reasonable, a thousand is too large. The stack is named so that it is legible from the branch names alone — the root is the task slug, each layer is the task slug with a number — and a cleanup layer is marked so it can be skipped without breaking the stack. A layer that is rejected is dropped and the rest restacked, because a broken layer blocks everything above it.

The rule made every tier reviewable against the Java tree while the port was in progress. The Java tree has since been removed at parity; the historical inventory stays in [[migration]] and [[capability-gap]].

## Related
The measured comparison this ordering comes from, and the sections that own the tiers in detail.

The tiers follow the module map: [[architecture]] sets the layers, [[modules]] carries the per-module detail and the dependency table, and [[migration]] holds the Java package to Kotlin module map. [[investigations]] records the questions the tiers turn on.

- [[capability-gap]] — the feature table the tiers are working through
