# Build system
Gradle with Kotlin Multiplatform over thirteen modules, a pinned JDK 21 toolchain, and a verification gate that prints a verdict line.

## The toolchain
The build needs a real JDK 21 with `javac`. A headless JRE has no `javac`, and Gradle rejects it as a toolchain rather than falling back to the running JVM.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
```

The toolchain is pinned in the build logic with `jvmToolchain(21)`, so the version is not whatever the developer happens to have installed. The Gradle wrapper pins the Gradle version as well, which means no system Gradle install is required.

There is no foojay toolchain resolver in `settings.gradle.kts`, so Gradle cannot download a JDK on its own. When detection fails the build stops with a toolchain download error, and the fix is a local JDK 21 plus a `JAVA_HOME` pointed at it rather than a resolver plugin.

The pinned versions live in `gradle/libs.versions.toml` and are the ones the stack was copied from: Gradle 9.6.1, Kotlin 2.4.20, Compose Multiplatform 1.11.1, ktlint 14.2.0 against a 1.8.0 engine, LWJGL 3.4.2, kotlinx-serialization 1.11.0, kotlinx-coroutines 1.11.0, okio 3.17.0, atomicfu 0.28.0, kotlinx-datetime 0.8.0, and FileKit 0.14.2.

The ktlint engine is pinned separately from the ktlint plugin, because the rule set in `gradle/ktlint-rules` compiles against the engine's API and the engine that loads it must be the same release.

## The module layout
Thirteen modules, in two directories: eleven libraries under `module/` and two applications under `app/`.

The Gradle path is flat and decoupled from the folder. `:format` lives in `module/format`, and `projectDir` in `settings.gradle.kts` is what connects them.

```
module/  geometry  runtime  format  interop  render  edit  storage  settings  testkit  ui
app/     desktop  cli
```

The Gradle path is flat on purpose. A module's place in the dependency graph is its job, not its folder depth, and the flat path keeps the checked dependency table readable.

## The Java build it replaces
The Java implementation was built with Ant, from `build.xml`.

Its targets are `compile_windows`, `compile_linux`, `create_run_jar` and `createRelease`, and the classpath is five vendored jars: `gson-2.3.1.jar`, `JTattoo-1.6.11.jar`, `lwjgl.jar`, `lwjgl_util.jar`, `slick-util.jar`, plus a platform SWT jar from `natives/`.

The release target packages a Linux tarball and shells out to `iscc` for the Windows installer, with `innosetup.iss` holding the installer script.

One Ant detail is worth carrying into the Kotlin build as a correction rather than a port. The Ant build copied `assets/` into the jar root, but `ModelCreator.getIcons` looks the icons up under `assets/`, so the window icons silently failed outside the IDE layout. The Kotlin build puts the assets where they are looked up.

## Convention plugins
Build logic that more than one module needs is a convention plugin in `gradle/build-logic`, which is an included build rather than `buildSrc`. A `buildSrc` change invalidates the whole build, which is why it is avoided.

| Plugin | Role |
|---|---|
| `vsmc.kmp-jvm` | the Kotlin Multiplatform shape: one JVM target, and the `commonMain` / `jvmMain` split |
| `vsmc.test-corpus` | corpus paths and flags for the sample-gated tests |
| `vsmc.verification` | the end-of-build summary and the `verifyChanged` task, applied by the root project alone |

There is no iOS gate plugin and no Android gate plugin, because there is no iOS target and no Android target. The gate that keeps `commonMain` platform-free in this project is the lint rule set and the module boundary check, not a compile gate on a second target.

## The lint rule set
The custom lint rules live in `gradle/ktlint-rules` as a regular included build, not under `pluginManagement`, so the rule set's own tests run in the same build as everything else.

They are ktlint's standard rules plus a set of `vsmc:` rules for the things the standard set cannot express: the import boundary that keeps `:render` away from the document format, the rule that rejects a `println`-and-`return` in place of a real test skip, and the rules that enforce the project's tab indentation, its naming conventions and its brace style. See [[lint-rules]] for what each one enforces.

## The module dependency table
`gradle/module-dependencies.txt` is the checked-in source of truth for the module graph.

`checkModuleBoundaries` compares it against the real Gradle graph and fails the build on a mismatch, so adding a dependency between modules is a change to the table as well as to the build file.

Only shipping source sets are read. A test may reach further than the code it tests, which is what keeps a test-only dependency from sliding into shipping code.

Three absences in the table are deliberate and are stated in the table's own comment: `:geometry` and `:runtime` depend on no module, `:edit` and `:render` do not see each other, and nothing depends on `:testkit`. `:cli` sees neither `:ui` nor `:edit`.

`:runtime` has no `dependencies` block at all for its shipping source sets. Its only dependency is `kotlin("test")` in `commonTest`. That is a stronger statement than declaring nothing, because there is no block to add to by accident.

See [[modules]] for the table itself.

## Source sets
Shared code stays in `commonMain`, and platform code lives in `jvmMain`.

The JVM target is the only one today, and the module graph is shaped so that a second target would be an additive change: `:geometry` and `:runtime` carry no platform code at all, and `:render` reaches the GPU through one device abstraction rather than calling LWJGL directly.

`:runtime` goes further than the rule. It has no platform source set, so there is nowhere for platform code to leak to.

Tests split into two source sets per module. `commonTest` holds pure, platform-free logic and is scanned for `java.*`, `javax.*` and `Charsets` by the `checkCommonSourcePurity` scan. `jvmTest` holds the corpus-gated, GL-gated, IO and Compose-UI tests, and may depend on `:testkit`.

`kotlin("test")` is declared per module rather than by a convention plugin, because the standard library and the test framework differ per source set. Beyond that, `kotlinx-coroutines-test` is used in `:edit`, `okio-fakefilesystem` in `:settings`, `compose-ui-test-junit4` in `:ui`, and LWJGL in `:render`.

## Verification
Three commands run the build, and they are always run in this order.

```bash
./gradlew ktlintFormat              # always first; it fixes most violations mechanically
./gradlew verifyChanged              # while iterating, with -PverifyBase=master for the whole branch
./gradlew build                      # what CI runs
```

`verifyChanged` runs what covers the changed and untracked files: their modules' tests, a compile of the modules that depend on them, the compile gates their source sets call for, `ktlintCheck`, and the purity scan.

The verdict line is the result to read, not the exit code. Every build ends with one: `OK`, `INCOMPLETE` when a task asked for by name ended `SKIPPED` or `NO-SOURCE`, or `FAILED`, with the test counts and the names of the failed and skipped tests. No verdict means no task ran, and a test task marked up to date is reporting an earlier run. When the output is piped through another command, grep for `VERDICT`.

A test that cannot run skips, it never returns. A gated test ends in `skipTest(reason)` or `requireSample(property)` from `:testkit`, so the run reports it as skipped and the summary names it. A `println` followed by a `return` reports as passed, which is why the `vsmc:no-print-and-return-gate` rule rejects that form.

See [[verification]] for the full gate and [[qa]] for the test strategy.

## Running the editor
The desktop entrypoint runs straight from the Gradle wrapper, with no install step and no system Gradle.

```bash
./gradlew :desktop:run
```

The Java implementation had no equivalent. It was a jar launched by `launch.exe`, which pinned the working directory to the install directory and forwarded no command-line arguments.

## Why one target
There is no Android or iOS product to ship to, so the project builds for the JVM only.

Declaring a target that nobody builds costs a second set of compile gates and a second set of platform source sets to keep in step, and buys nothing. The project is a desktop editor for Minecraft Bedrock and Vintage Story player models.

The module layout is still built so that adding one is an additive change rather than a port. `:geometry` and `:runtime` are platform-free today, `:render` reaches the GPU through one device abstraction, and the UI is Compose Multiplatform. A future target would add a source set and a device implementation, not reshape the graph.

## Related
The rules this build applies, the gate it runs, and the sections that own the modules it shapes.

- [[lint-rules]] — the custom rules and what they enforce
- [[verification]] — the full gate and the skip semantics
- [[modules]] — the per-module detail and the dependency table
- [[architecture]] — the layer ladder the modules realise
- [[entrypoints]] — how the targets boot
