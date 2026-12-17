# Architecture

VSModelCreator is a Kotlin Multiplatform project with a JVM target. Thirteen Gradle modules split into library modules under `module/` and application targets under `app/`.

## The layers

The dependency graph is **not** a strict ladder. `:render` reaches down to `:format`, and `:ui` reaches down to `:runtime` and `:format` as well, so a strict-tier picture misleads.

```
app/desktop   app/cli                     ← entry points (thin)
      │             │
      │             └─────────────────────► :format, :interop, :runtime
      └──────────────────────────────────► :ui
                                            │
        ┌───────────────┬──────────────────┼──────────────┬──────────┐
        ▼               ▼                  ▼              ▼          ▼
      :edit          :render            :interop       :format   :storage → :settings
        │               │                  │              │          │
        └───────────────┴──────────────────┴──────────────┴──────────┘
                             │
                 ┌───────────┴───────────┐
                 ▼                       ▼
            :runtime                 :geometry          :testkit
            (leaf)                   (leaf)             (leaf)
```

`:runtime` and `:geometry` have **no project dependencies**. `:runtime` has no format knowledge. `:edit` and `:render` are siblings over `:runtime`. `:cli` depends on neither `:ui` nor `:edit`.

The authoritative statement of every edge is `gradle/module-dependencies.txt`, and it is machine-checked. See [[modules]].

## What belongs in which module

Which module owns which responsibility, from the math primitives up to the headless CLI.

| Module | Role |
|---|---|
| `:geometry` | Vectors, 4×4 matrices, quaternions, and the voxel-space math the model uses. Knows no pixels, models, or formats. |
| `:runtime` | The immutable model: elements, faces, animations, attachment points, texture entries, and the typed ids over them. |
| `:format` | The VSMC document codec, the PNG texture codec, and the format registry that holds them. |
| `:interop` | Every format ↔ model conversion: ingest, the model diff, the texture re-import reconcile, and the mesh builder. |
| `:edit` | `EditorSession` over the immutable model, with snapshot undo, the command registry, and one subpackage per editing domain. |
| `:render` | The mesh builder's GPU side, the camera, the lighting model, and the viewport renderer. |
| `:storage`, `:settings` | App directories, file IO, native dialogs, screenshot capture, the texture watcher, and the JSON settings engine. |
| `:ui` | The Compose editor UI and the shared app shell. |
| `:testkit` | JVM test support: `skipTest` and `requireSample`. Nothing that ships depends on it. |
| `:desktop` | The thin desktop entrypoint over the shared shell. |
| `:cli` | A headless diagnostic tool. |

## Source-set discipline

Shared modules stay in `commonMain` so a future target shares them verbatim. Platform code — GPU contexts, windowing, native dialogs, file watching — lives in `jvmMain`.

The JVM target is the only one today. The module graph is shaped so a second target is an additive change: `:geometry` and `:runtime` carry no platform code at all, and `:render` reaches the GPU through one device abstraction rather than calling LWJGL directly.

`:runtime` goes further than the rule: it has **no platform source set**. Everything is `commonMain` plus `commonTest`, so there is nowhere for platform code to leak to.

## The boundaries are checked, not documented

`gradle/module-dependencies.txt` lists each module's main dependencies. `checkModuleBoundaries` fails the build when the real graph disagrees with that table, so adding a dependency between modules is a change to the table too.

The package-level rules — which live in a module's own subpackages and cannot be expressed as a module dependency — are enforced by the custom lint rule set. See [[lint-rules]].

## What the Java implementation looked like

The Kotlin project replaces a Java implementation that was a Swing application with 125 source files and about 23,800 lines.

Its UI was Swing and SWT, its renderer was LWJGL 2 with Slick2D textures and TrueTypeFont, its document format was JSON read through Gson, and its build was Ant.

Every one of those choices has a Kotlin counterpart in this graph, and every behaviour has a home in the module map. The mapping from each Java package to its Kotlin module is in [[migration]].

## Where to go next

The sections of this directory, and the two neighbouring areas the layer ladder reaches into: [[editor]] for the editing session and the UI shell, [[formats]] for the file formats and the conversion layer.

- [[modules]] — the per-module detail, including the dependency table
- [[domain-model]] — the immutable model in `:runtime`, type by type
- [[data-flow]] — how the layers connect end to end
- [[entrypoints]] — how each target boots and reaches the shared shell
- [[build-system]] — Gradle, the convention plugins, and the verification tasks
- [[rendering]] — the device abstraction, the camera, the lighting model, and the viewport
- [[migration]] — the Java package to Kotlin module map, and the parity rule for each area
