# Lint rules

ktlint's standard rules plus seventeen custom `vsmc:` rules and the shared file reader they sit on, from `gradle/ktlint-rules` — a regular included build, not under `pluginManagement`, so the rule set's own tests run in the same build.

## What the standard rules still enforce

`.editorconfig` turns four standard rules **off**: `max-line-length`, `class-signature`, `function-signature`, `chain-method-continuation`. The project's own rules govern those better.

What stays on is the structural set: import ordering, no wildcard imports, indentation, trailing commas, spacing, naming.

The indentation is **tabs**, and `.editorconfig` is what tells ktlint that; the tab-based style is enforced uniformly across every subproject because the rule set is applied to all of them.

## The toolchain

Where the rule set lives, and how the engine finds it.

| | |
|---|---|
| Gradle plugin | `org.jlleitschuh.gradle.ktlint` **14.2.0** |
| ktlint **engine** | **1.8.0** — pinned explicitly, because the plugin's own default is an older 1.5.0 and `gradle/ktlint-rules` compiles VSModelCreator's own rule set against the 1.8.0 rule API |
| Where the custom set lives | `gradle/ktlint-rules` — a **regular** included build, not under `pluginManagement`, so the rule set's own tests run in the same build |
| How the engine finds it | A service file in `META-INF/services`; the rules run beside the standard ones in both `ktlintCheck` and `ktlintFormat` |
| Scope | Applied to **every** subproject, so the tab-based style is enforced uniformly |
| Turning a rule off | `ktlint_vsmc_<rule-name> = disabled` in `.editorconfig` — the rule set supports it per scope |

The plugin and the engine are versioned separately on purpose: the rule set is compiled against the engine's API, so the two must move together.

## The custom rules

The `vsmc:` rules, and what each one enforces. **Carried over** means the rule's behaviour is unchanged. **Adapted** means the same rule with this project's packages, classes, and boundaries.

| Rule | Carried over or adapted | What it enforces |
|---|---|---|
| `vsmc:blank-line-around-control-flow` | carried over | A blank line before and after every statement-level `if`, `when`, `for`, `while`, `try`, and before every `return`, `throw`, `break`, `continue` — in lambda bodies too. |
| `vsmc:comment-sentence-spacing` | carried over | The Oxford comma, and two spaces after a period that ends a sentence. Abbreviations, initials, and list numbers are skipped. |
| `vsmc:docblock-tags` | carried over | A docblock's tags match its signature; a `@param` or `@return` carries a description after its type and name. |
| `vsmc:file-directives` | carried over | The shared reader of a file's facts, used by the rules below: the package it declares, its import list, the path an import names, the name it knows a class by, and whether one package lies under another. |
| `vsmc:function-docblock` | carried over | Exactly one docblock on every named function outside test sources that is not an override. |
| `vsmc:import-boundary` | adapted | An import that crosses one of the boundaries below. |
| `vsmc:no-command-outside-tables` | adapted | A `Command(...)` built outside a command table. |
| `vsmc:no-command-table-export` | adapted | A command table that exports data. |
| `vsmc:no-comment-emphasis` | carried over | Markdown bold or italics in a comment or a docblock. |
| `vsmc:no-fully-qualified-name` | carried over | A class written out with its package where it is used — in code and in a docblock tag's type alike. |
| `vsmc:no-hand-built-command-row` | adapted | A widget that builds a command's row by hand. |
| `vsmc:no-main-dispatcher` | adapted | The main dispatcher named in library code, which the desktop does not have; `at.vintagestory.modelcreator.desktop` and `at.vintagestory.modelcreator.cli` are exempt. |
| `vsmc:no-plan-citation` | adapted | A comment that cites a plan document path (`docs/plan` or `docs/plans`) instead of stating the rule or citing `lat.md/`. |
| `vsmc:no-print-and-return-gate` | carried over | A `println` followed by a `return`, which would report PASSED instead of skipping. |
| `vsmc:no-single-letter-name` | carried over | A single-letter name — `elementIndex`, not `i`. `x`, `y`, `z`, `u`, `v`, `r`, `g`, `b` are permitted; a formula operand may be one with `@Suppress("ktlint:vsmc:no-single-letter-name")`. |
| `vsmc:no-unit-only-block` | carried over | A block that exists only to hold a `Unit` expression. |
| `vsmc:session-extension-placement` | adapted | A session extension outside the package that holds editing logic. |
| `vsmc:statement-if-braces` | carried over | Braces on every statement `if`, `else if`, and `else`, single-statement bodies included. A **value** `if` keeps its one-line form. |

## The package boundaries

`vsmc:import-boundary` is the one rule that holds the architecture that a module dependency cannot express. A module dependency says which modules a module may see; these boundaries are finer than that, or run against it.

A package that must stay ignorant of packages its own module can reach is held only as long as nobody writes the import — the compiler takes it without complaint. Each boundary is a row in the rule's own table, and the violation states the reason.

| Bound package | May not import | Why |
|---|---|---|
| `at.vintagestory.modelcreator.render` | `at.vintagestory.modelcreator.format.document`, `at.vintagestory.modelcreator.format.vsmc` | `:render` knows no document format; it may use neutral data such as a raster image and a PNG codec, and `:interop` walks a document's texture list and hands over neutral page data |
| `at.vintagestory.modelcreator.edit` | `at.vintagestory.modelcreator.edit.<subpackage>` | inside `:edit` a domain subpackage imports the root package, never the reverse |
| any `at.vintagestory.modelcreator.*` | `javax.swing`, `javafx`, `org.eclipse.swt`, `imgui` | the interface is Compose only, with no Swing, JavaFX, SWT, or ImGui |

The first row matters most: `:render` depends on `:format`, so the module graph permits the import, and only this rule keeps the document codec out of the renderer. See [[modules]].

Nothing in this rule is autocorrected. A class reached without an import — one in the file's own package, or one written out in full, which `vsmc:no-fully-qualified-name` reports — is not read at all.

## The command registry rules

Four rules hold the command registry together. `GuiMenu` is 1,204 lines of the Java wiring they forbid.

`vsmc:no-command-outside-tables` reports a `Command(...)` built anywhere but the command tables in `at.vintagestory.modelcreator.ui.commands`. The tables are where a command is declared: `registerAll` picks up what they list, and the palette, the keymap, and the menus all read the registry. A command built elsewhere is one none of them knows about, bound to the widget that built it, so a rebind never reaches it.

`vsmc:no-command-table-export` reports a top-level property of a command table that is not private. A table is a function that returns its commands, and the registry is where anything that shows a set of them reads it: a menu, a pie, or a header control names the commands' group and is handed the registered ones, in the table's order. A property a table leaves visible is a second list of the same commands, read past the registry by whatever imports it, and the two come apart the first time a command joins one and not the other.

`vsmc:no-hand-built-command-row` reports a `chordFor` lookup outside the packages that show a command with its chord: `at.vintagestory.modelcreator.edit`, `at.vintagestory.modelcreator.ui.commands`, `at.vintagestory.modelcreator.ui.settings`, and `at.vintagestory.modelcreator.ui.statusbar`. A widget that asks the keymap for a chord builds its row by hand, and what it builds can run one command and advertise another's chord, or stay enabled while its command does not apply.

`vsmc:session-extension-placement` reports an extension on `EditorSession` outside `at.vintagestory.modelcreator.edit`. Editing logic over the session belongs in `:edit`, where it is tested without Compose and shared by every front end; `:ui` keeps the pointer and composition bookkeeping that feeds it plain data. An extension on the session is what editing logic looks like when it grows in the wrong module, since `:ui` can see the session and the compiler has no objection.

## What the linter actually enforces

The rule set has its own tests, one file per rule, and each of them places a non-conforming file in a fixture and asserts the violation the rule reports — so a rule that stops firing fails a build of its own.

The rules split by whether a tool can fix them. A report marked *cannot be auto-corrected* needs a hand — the docblock rules, the single-letter-name rule, the fully-qualified-name rule, the wildcard-import rule, the comment-emphasis rule, and the plan-citation rule. `ktlintFormat` fixes the rest: brace placement, blank lines around control flow, import ordering, comment sentence spacing, and the `Unit`-only block.

## The code style the rules cannot check

Two more rules from `.claude/CLAUDE.md` that no tool enforces:

- **US English spelling.** "Color", not "Colour".
- **Names are verbose and descriptive.** `bitFlip`, never `bf`.

And one about the world's axes: X right, Y up, Z toward the viewer, so a name that says it is world space calls its vertical axis Y (`worldOriginY`, `screenToWorldY`), never `worldZ`.

And one about the docblock's prose: a function docblock states the function's **overall purpose** — what it is for, in a sentence or two, plus its tags. It does **not** walk through the body. Complex behaviour gets sparse inline comments at the code that implements it, not a paragraph up top.

## Formatting

The formatter applies whatever a tool can repair, and what it leaves needs a hand.

```bash
./gradlew ktlintFormat    # applies whatever can be fixed mechanically
```

## Related

The build configuration these rules run under, the gate they sit in, and the registry they protect.

- [[build-system]] — the convention plugins and `.editorconfig`
- [[qa]] — the gates lint sits in
- [[commands]] — the rules that hold the command registry together
- [[modules]] — the module graph the boundary rules protect
