# Modules

Each module has one job, and the job is stated in a sentence. The Gradle path (`:format`) is flat and decoupled from the folder (`module/format`) through `projectDir` in `settings.gradle.kts`.

## The dependency table

`gradle/module-dependencies.txt` is the checked-in source of truth for the module graph. `checkModuleBoundaries` compares it against the real Gradle graph and fails the build on a mismatch.

```
:geometry  → (none)
:runtime   → (none)
:format    → :geometry
:interop   → :format, :geometry, :runtime
:render    → :format, :runtime
:edit      → :geometry, :runtime
:storage   → (none)
:settings  → :storage
:testkit   → (none)
:ui        → :edit, :format, :interop, :render, :runtime, :settings, :storage
:desktop   → :edit, :format, :interop, :render, :runtime, :settings, :storage, :ui
:cli       → :format, :interop, :runtime
```

Thirteen modules: eleven libraries under `module/` and two applications under `app/`.

Only **shipping** source sets are read. A test may reach further than the code it tests, which is what keeps a test-only dependency from sliding into shipping code.

## The rules the table encodes

Three absences are deliberate, and the table's own comment states them: `:geometry` and `:runtime` depend on no module, `:edit` and `:render` do not see each other, `:cli` sees neither `:ui` nor `:edit`, and nothing depends on `:testkit`.

**`:runtime` has no `dependencies` block at all** for its shipping source sets. Its only dependency is `kotlin("test")` in `commonTest`. That is a stronger statement than "it declares nothing" — there is no block to add to by accident.

**`:edit` and `:render` are siblings over `:runtime`.** Editing logic over `EditorSession` belongs in `:edit`; `:ui` keeps only the pointer and composition bookkeeping that feeds it plain data. The one exception is the viewport surface in `:ui`, which needs `:render`'s device to present a frame.

**`:cli` depends on neither `:ui` nor `:edit`.** The diagnostic tool therefore cannot accidentally depend on the editor's UI state.

## Two rules that surprise people

**`:render` depends on `:format`, but does not know the document format.** It may use neutral data types such as `RasterImage` and `PngCodec`; it may not touch the VSMC codec.

The custom lint rule `vsmc:import-boundary` enforces exactly this, and `:interop` is the layer that walks a document's texture list and hands over neutral page data.

**`:format` and `:render` are not siblings.** They are both below `:edit`, but `:edit` reaches `:runtime` directly. `:format` has no dependency on `:render`; `:interop` does.

## The size of each module

Rough Kotlin line counts, for a sense of where the weight sits. These are the targets the port is planned against, taken from the Java line counts of the packages that move into each module.

| Module | Java source it absorbs | Java lines | What the size says |
|---|---|---|---|
| `:ui` | `gui/**` plus `ModelCreator` | ~18,300 | The editor interface and the app shell. The largest module by a wide margin. |
| `:runtime` | `model/**` | ~4,600 | The model: elements, faces, animations, attachment points, textures. |
| `:render` | `gui/middle`, `Camera` | ~700 | The viewport, the camera, the lighting model. Small because it owns no document state. |
| `:format` | `Importer`, `Exporter`, `util/UVMapExporter` | ~1,440 | One document format and one texture format. |
| `:interop` | the document conversion, texture reconcile, model diff, neutral mesh builder | ~600 | Every format ↔ model conversion. `:render`'s `ModelMeshBuilder` is the viewport's renderer-side builder; `:interop.mesh.MeshBuilder` is the platform-free neutral one the CLI uses. |
| `:edit` | `Project`, `ProjectChangeHistory`, `input/**` | ~1,900 | The session, the undo stack, the command registry. |
| `:storage` | `util/screenshot/**`, `util/watchservice/**`, `util/AwtUtil` | ~1,100 | Files, dialogs, capture, watching. |
| `:geometry` | `util/Mat4f`, `util/Vec3f`, `util/Vec3i`, `util/QUtil`, `util/GameMath`, `util/VecUtil` | ~1,840 | The math. `Mat4f` alone is 1,507 lines. |
| `:settings` | the preferences plumbing in `ModelCreator` | ~200 | The JSON settings engine. |
| `:testkit` | — | — | `skipTest` and `requireSample`. |
| `:desktop` | `Start` | ~90 | The entrypoint. |
| `:cli` | the CLI flags in `ModelCreator` | ~20 | The diagnostic tool. |

The proportions are the design working: the model is small, and the weight is in the interface and the document.

## Test source sets

Two source sets per module:

| Source set | Holds | Constraint |
|---|---|---|
| `commonTest` | Pure, platform-free logic | No `java.*`/`javax.*`, no `Charsets` — the `checkCommonSourcePurity` scan rejects them |
| `jvmTest` | Corpus-gated, GL-gated, IO, Compose-UI tests | May depend on `:testkit` |

The package mirrors `commonMain`: `at.vintagestory.modelcreator.<module>[.<subpackage>]`. Helper classes live in the same package as the test that uses them.

## Test dependencies

`kotlin("test")` (resolving to JUnit 4 on the JVM) is declared per module rather than by a convention plugin.

Beyond that: `kotlinx-coroutines-test` in `:edit`, `okio-fakefilesystem` in `:settings`, `compose-ui-test-junit4` in `:ui`, and LWJGL in `:render`.

## Related

The other sections of this directory, and the gate that verifies the test layers.

- [[architecture]] — the layer ladder this table sits on
- [[build-system]] — the convention plugins that shape these modules
- [[domain-model]] — what the bottom two modules hold
- [[qa]] — how the test layers are verified
