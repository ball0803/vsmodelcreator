# VSModelCreator — agent ground rules

VSModelCreator is a Kotlin Multiplatform editor for Minecraft Bedrock and Vintage Story player models. It is the complete Kotlin port of the original Java implementation (Swing, LWJGL 2, Slick2D, Gson, SWT, Ant); the Java tree and its tooling have been removed, and the migration record lives in `lat.md/architecture/migration.md`.

This file shapes behavior and carries the operative rules inline, so nothing has to be fetched before writing code. Research material lives in `lat.md/` — reach for it with the commands at the bottom rather than grepping the codebase.

## THE CONTRACT

The hard rules below are authoritative; a style mismatch is a mechanical build failure.

### Hard rules

| Rule | What it forbids |
|---|---|
| **Parity with the shipped behaviour is the product** | Every feature the Java app shipped is present and behaves the same, or its removal is stated in the graph and accepted. Nothing disappears quietly. |
| **The document round trip must pass before any format-write change merges** | Open a document, re-save it, reopen it, and nothing is lost. |
| **The command-line flags keep working** | `-s shapePath`, `-t texturePath`, `-f modelFile` are token pairs, and `-t` and `-s` persist. |
| **The image and document formats implement a codec** | Register in the format registry. No bespoke per-format read/write facade. |
| **All input dispatches through the command registry** | Menus, toolbars, and shortcuts never hardcode a handler, so a rebind takes effect everywhere. |
| **All UI strings are externalized** | Localize the chrome; never the document's own field names. |
| **Compose only** | No Swing, JavaFX, SWT, or ImGui as UI, and no Swing/AWT interop for the viewport. |
| **The viewport is a GPU surface composited into Compose** | The desktop renders offscreen through a hidden GLFW context and copies the frame into a Compose image. |
| **The domain model carries no graphics and no global state** | The Java `Element`, `Face`, `AnimFrameElement`, and `AttachmentPoint` embedded GL draw code and read statics through `ModelCreator` and `Project`. In Kotlin the model is plain data. |
| **Dead code does not carry over** | `EnumNodeType`, `EnumValueType`, `Vec3i`, both `IntRef` classes, and `JsonShape` / `JsonElement` / `JsonFace` were unreachable in Java and were not ported. |

### Module boundaries

A new dependency between modules is a change to `gradle/module-dependencies.txt` too — `checkModuleBoundaries` fails the build when the two disagree.

- `:geometry` and `:runtime` have **no** project dependencies, and `:runtime` has **no** format knowledge.
- `:edit` and `:render` are **siblings** over `:runtime`. Editing logic over the editor session belongs in `:edit`; `:ui` keeps only the pointer and composition bookkeeping that feeds it plain data. The one exception is the viewport surface, which needs `:render`'s device.
- `:render` knows **no** container format. `:interop` walks a document's texture list and hands over neutral page data. Every GPU operation goes through a render device; the model makes no GL calls.
- `:cli` depends on neither `:ui` nor `:edit`.

### Code style

ktlint's standard rules plus the custom `vsmc:` rules enforce most of this. Everything below is checked mechanically.

| Rule | The rule |
|---|---|
| Indentation | **Tabs.** US English spelling: "Color", not "Colour". |
| Naming | `lowerCamelCase` functions and values, `PascalCase` types. **Verbose and descriptive**: `bitFlip`, never `bf`. **No single-letter names** — not for loop counters (`elementIndex`, not `i`), not for dimensions, not for local aliases. `x`, `y`, `z` are permitted in coordinate position, `u`, `v` for texture coordinates, `r`, `g`, `b` for color channels. |
| World axes | **X right, Y up, Z toward the viewer** — the Minecraft and Vintage Story block convention, where `BlockFacing.UP` is positive Y. A world-space name calls its vertical axis Y (`worldOriginY`, `screenToWorldY`), never `worldZ`. |
| Braces | Mandatory on every statement `if`, `else if`, `else`, single-statement bodies included, with the body on its own line. A **value** `if` keeps its one-line form. |
| Blank lines | Before and after every statement-level `if`, `when`, `for`, `while`, `try`, and before every `return`, `throw`, `break`, `continue` — in lambda bodies too. |
| Imports | A class is imported, never written out with its package, in code and in a docblock tag's type alike. Two classes sharing a name: import one under an alias. |
| Exhaustive matching | Document format versions and element kinds are sealed classes or enums, matched exhaustively. No accidental nullability. |
| Platform splits | Prefer `expect`/`actual` over `if (platform)`. |
| Format citations | Any code reading or writing a document field cites it: `// document: element field rotationOrigin`. Every field stays traceable. |

### Comments and docblocks

- Comments are in English and say **why, not what**. Comment non-obvious logic.
- **No Markdown bold or italics** in comments or docblocks.
- **Every function gets exactly one docblock**, PHPDoc-style: `/**`, ` * `, `*/`, tabs. Reserve `/**` for documentation; use `/* */` for inline notes.
- An override needs a docblock **only** when it does something its original's docblock does not already say. Test sources are not required to carry docblocks.
- Structure: a one-line summary, then optionally a blank ` *` line and a longer description, then the tags. Tag order is `@param` (one per parameter, in signature order, written `@param Type name description`), then `@return` (omitted for `Unit`), then `@note`/`@warning`/`@see`/`@pre`/`@post`. A function type is written `Function`.
- **Oxford comma**, and **two spaces** after a period that ends a sentence.
- A docblock states the function's **overall purpose**. It does not walk the body.

## THE WORKFLOW

Four gates, in order. Each one stops; none of them is advisory.

### Gate 1 — No file is touched before the user approves the plan

Quote the user's exact words back — typos and phrasing preserved, never paraphrased and never "corrected". State your interpretation separately, in your own words. Then **wait for an explicit "go"** ("proceed", "do it", "ship it", or a green light on the plan).

Discussion is not authorization. A question ("would X fix this?") is not a request to implement X. A previous turn's approval does not carry into this one. If the request is missing who, why, success criteria, or constraints, ask before editing — and create no task list until the approval lands.

Approval covers **the scope that was on screen when it was given**. Everything discovered afterwards is out until the user says otherwise. Present new findings as a delta and wait for a new green light.

### Gate 2 — "Done" means a green build, not a plausible reading of the code

Never report a task complete on inspection. Run the verification below and read the `VERDICT:` line. `OK` means it passed, `INCOMPLETE` means a task was skipped, `FAILED` names the failures. Quote the counts in your report.

### Gate 3 — The next request does not start until the user has confirmed the current one works

Finish one request completely: build green, behaviour verified, and the user has confirmed it works. Only then take the next one.

If the work is not finished — a failure, an unfinished case, a gap you are about to paper over — **stop and say so.** Do not start the next request on top of an unverified change.

### Gate 4 — The commit is the user's to make

Do not commit, amend, or push unless the user asks in that turn. A commit is a state change every collaborator sees.

When the work is done, **ask them to commit**, and tell them what to include. If they ask you to commit instead, commit on the current branch — never create a branch or worktree they did not ask for.

### When a blocker turns up mid-task

A blocker is part of the task until the user says otherwise. Do not bypass it, do not delete a failing test to make it pass, and do not reframe it as "not my request" or "out of scope". Fix it, or surface it with the file path, the error, and the downstream effect — then stop and say what you need from them.

Do not present a menu of options mid-task. If your analysis already names the fix, the fix is the next tool call.

## HANDING OVER A CHANGE

**One change = one reviewable change**, and every layer leaves the tree green. Google's rule: *"the right size for a CL is one self-contained change"* — 100 lines is reasonable, 1000 is too large.

- **Branch name:** `<task-slug>` for the stack root, `<task-slug>-<n>` for each layer. The stack is then legible from the name alone.
- **One task ID, in the PR title, the branch suffix, and the commit subject** — `(FORMAT-3)` and `port-document-codec-3`.
- **Subject:** one imperative sentence, under ~72 characters, period-terminated. No `type(scope):` prefix — the task ID already does that job.
- **Merge commits, never squash.**
- **Mark cleanup layers** (`-fixes`, `-dry`, `-comments`) so they can be skipped without breaking the stack.
- **If a layer is rejected, drop it and restack** — a broken layer blocks everything above it.
- **Push fixup commits during review; do not force-push.**

## REPO HYGIENE

**The knowledge graph is tracked.** `lat.md/` is this project's design record and ships with the code. `lat.md/.cache/` is the graph tool's parse cache and is not tracked.

**Never modify the tracked `.gitignore`** to hide a local-only path in a way that shows up in a diff. Use `.git/info/exclude` for per-clone local paths.

**No AI tooling in a commit.** `lat.md/.cache/`, `.opencode/`, `.omo/`, `session.json`, and anything similar are local-only.

## VALIDATION

### Setup, once per machine

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
```

The build needs a **real JDK 21 with `javac`**. A headless JRE has no `javac` and Gradle rejects it as a toolchain.

### The three commands

```bash
./gradlew ktlintFormat          # ALWAYS first — it fixes most violations mechanically
./gradlew verifyChanged          # while iterating (-PverifyBase=master for the whole branch)
./gradlew build                  # what CI runs
```

**Read the `VERDICT:` line, not the exit code.** `OK` / `INCOMPLETE` / `FAILED`, with the failed and skipped tests named. No verdict means no task ran; a task marked up to date is reporting an earlier run.

**A test that cannot run skips, it never returns.** A gated test ends in `skipTest(reason)` or `requireSample(property)` from `:testkit`, so the run reports it SKIPPED and the summary names it. A `println` plus a `return` reports PASSED, and the rule `vsmc:no-print-and-return-gate` reports that form.

## REPO MAP

| Path | What lives there |
|---|---|
| `module/` | Library modules. `:geometry` and `:runtime` have no dependencies; `:edit` and `:render` are siblings over `:runtime`. |
| `app/` | `:desktop`, `:cli`. Thin entrypoints over the shared shell. |
| `gradle/build-logic/` | Convention plugins — an included build, never `buildSrc`. |
| `gradle/ktlint-rules/` | The custom `vsmc:` lint rules, as a regular included build. |
| `gradle/module-dependencies.txt` | The checked module graph. `checkModuleBoundaries` fails the build on a mismatch. |
| `lat.md/` | The knowledge graph for this project. Tracked. |
| `assets/` | Icons and the bundled font originals. The UI bundles them as Compose resources and `:render` bundles the font on the classpath root. |

## FOOTGUNS

**The model is plain data.** `:runtime` holds immutable value types with no graphics and no global state; drawing belongs to `:render`, editing to `:edit`, and document conversion to `:interop` and `:format`.

**The document format is JSON, not a binary `.vsmc` codec.** `vsmc` is the app name; the codec reads and writes the VSMC JSON document through `:format`.

**`:geometry` and `:runtime` are dependency-free leaves.** `:runtime` has its own `Vector3`; `:interop` converts between it and `:geometry`'s `Vec3`.

**There are two mesh builders by design.** `:render`'s `ModelMeshBuilder` is the viewport's builder (wind, animation frames, selection extras); `:interop.mesh.MeshBuilder` is the platform-free builder the CLI uses. A cross-module parity test pins their output.

**The geometry module is a faithful math port.** A few Java quirks in the math (for example `Vec3f.Distance` and the `MatrixToEuler` transpose) are preserved and pinned by tests; do not "fix" them without a stated reason.

**`AttachmentPoint` type wart was resolved.** The Java stored attachment points as drawables; the Kotlin model uses typed ids.

**No corpus is checked in.** Corpus-gated tests skip via `skipTest`/`requireSample` and the verdict line names the skip.

## Research: the knowledge graph

`lat.md/` is this project's knowledge graph — architecture, formats, the fidelity contract, the lint rules, the test strategy, and the migration record.

```bash
lat locate "Section Name"      # find a section by name
lat search "natural language"  # semantic search across the graph
lat section "file#Section"     # show a section with its links and references
lat refs "file#Section"        # find what references a section
lat check                      # validate the graph
```

**Consult the graph before designing anything non-trivial** — it holds the module boundaries, the fidelity contract, the lint rule set, and the migration parity table. Read the section that owns the area rather than grepping the codebase.

If you change meaningful implemented behaviour, update `lat.md/` in the same change and run `lat check`. Do not consider the task done until both are complete.
