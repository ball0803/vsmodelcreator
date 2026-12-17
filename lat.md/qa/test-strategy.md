# Test strategy

`kotlin("test")` resolving to JUnit 4 on the JVM. No Kotest, no Strikt, no property-based testing library — every property is asserted by hand.

## Naming

Test functions are **declarative behaviour sentences**, not `shouldXxx` and not `testXxx`. Subject first, predicate second:

```
identicalModelInstanceProducesEmptyDiff
parameterCreatedAndDeletedById
aUnkeyedChildKeepsItsPlace
aSkipIsTheAssumptionFailureTheRunnerReportsAsSkipped
theTexturePlanMapsCorpusTextures
```

There is **no Given/When/Then**. Instead, a one-line docblock above each `@Test` states the claim in prose, because the claim is what the test exists to pin, and a name that says only "test X" leaves the reader to reconstruct it from the body.

Multiple assertions per test are normal. There is no parameterized framework — parameterized cases are done three ways: a local helper taking a lambda, a `for`/`repeat` loop, or a list of cases asserted in sequence.

Test docblocks may be a summary alone. If they carry tags, the tags must match the signature (`vsmc_docblock_tags_mode = drift_only` in `.editorconfig`).

## The file-name taxonomy

What each test file-name suffix means, so a file's name states what kind of test it is.

| Suffix | Meaning |
|---|---|
| `Test.kt` | The default. |
| `CorpusTest.kt` | Runs over the gitignored corpus. |
| `GateTest.kt` | A contract the maintainer refuses to let regress. |
| `ProbeTest.kt` | Print-only probe. Pins nothing. |
| `FuzzTest.kt` | Seeded fuzzing. |
| `Invariants.kt` | Invariant helpers, no `@Test`. |
| `Fixture.kt` | Shared helpers, no `@Test`. |

The name is the first line of the test's documentation: a reader who knows the taxonomy knows whether a failing `ProbeTest.kt` matters before opening it.

## The corpus

`test/corpus` is **gitignored**, so it is absent on CI and on a fresh clone. Tests that need it skip.

```
test/corpus/models/     the JSON documents the editor opens, saves, and round trips
test/corpus/textures/   the PNG sheets those documents reference by texture code
```

A document and its sheets are one sample: the document names its textures by code, and the codes resolve against the texture directory, so the two directories are read together and a document whose sheets are missing is a sample that cannot be used.

`test/README.md` records this layout, the system properties, and the generator command; `test/work` and `test/tools` are gitignored scratch space.

The `vsmc.test-corpus` convention plugin forwards the resolved paths to the test JVMs. A module declares what it wants in a `vsmcTestCorpus { }` block and nothing else, so no Test task is handed a sample path by hand.

The properties the table knows are `model.sample` (one document), `model.probe` (every document in the corpus), `model.samples` (the whole document tree), and `texture.samples` (the whole texture tree). `texture.sample`, the singular, is deliberately absent: a module that wants one named sheet declares its own default, and the modules that do not stay explicit-only, because a shared entry would switch their gated tests on as a side effect.

The resolution rules matter:

1. An explicit `-D` on the Gradle command line **wins**. A relative value resolves against the **repository root**.
2. An explicit `-D` pointing at something that **does not exist fails the build** — a `require`, so a typo cannot silently turn into a skip.
3. Otherwise the corpus default applies: module-specific first, then the shared table.
4. Otherwise the property is never forwarded and the test self-skips.

## The skip gate

A test whose input is missing ends in the test kit's skip, so the run reports it SKIPPED and names it.

```kotlin
val sampleFile = sample ?: skipTest("model.sample not present")
```

`skipTest(reason)` returns `Nothing` and throws `AssumptionViolatedException`, so the elvis form type-checks and the test cannot continue past the gate.

`requireSample(property)` resolves a `-D` path or skips.

A loop that passes over items it cannot use **skips when it used none**. A sweep over an empty corpus directory therefore reports a skip, and the skip count in the verdict line says how much of the suite actually ran.

## The GL gate

The viewport's tests need a real OpenGL context, which not every machine has. A gated test ends in the same skip, so a headless CI runner reports it SKIPPED rather than failing.

`-Dvsmc.requireGl=true` turns a missing context into a failure instead of a skip. CI runs with it, so a broken display fails the build rather than turning a suite green that ran nothing.

The flag is declared by the module that owns the GL work, in its `vsmcTestCorpus { }` block, so the property name is spelled in one place rather than in each test.

## Fuzzing is hand-rolled

`kotlin.random.Random(seed)`, a fixed seed, a loop, and an invariant assertion after every step:

```kotlin
val random = Random(131)
repeat(400) { /* generate, assert against a brute force */ }
assertTrue(acceptedCount > 20 && rejectedCount > 20, "both outcomes must be exercised: $acceptedCount accepted, $rejectedCount rejected")
```

The coverage assertion matters as much as the property: a fuzz run that only ever exercised one branch proves nothing, and a run that only ever produced accepted documents proves nothing about the rejected path.

The seed is fixed so a failure is reproducible, and it is written down so a failing run can be narrowed to the case that broke it.

## Perf probes

`ProbeTest.kt` files are **print-only**. They pin nothing; they print rows. A probe measures a path that has no assertion — the viewport's draw, the document's save — and its numbers are read by a person.

Standard streams are off in the build, so the rows appear with `-i` (`--info`) or in `build/test-results`.

**Wrap prints in a `report()` helper.** The `vsmc:no-print-and-return-gate` rule catches a bare `println` immediately followed by a `return`, so the probe's own helper is named `report` rather than `println` — that is what keeps the probe lint-clean.

## Fixtures

A `Fixture.kt` file holds the shared helpers of one test area — the builders for an element, a face, an animation frame, and an attachment point — and carries no `@Test`. It lives in the same package as the test that uses it.

A generator writes a synthetic model document into `test/corpus/models/`, giving the codec and round-trip gates an input on a machine with no corpus. It is additive: the previous output is an input to the next run, so regeneration never drops a field.

`CorpusGeneratorTest` (`module/format/src/jvmTest/.../format/tools/`) writes `test/corpus/models/reference.json` and the matching `test/corpus/textures/<name>.png` through `FormatRegistry` / `VsmcJsonDocumentCodec` and `JvmPngCodec`. It skips unless its switch is passed:

```bash
./gradlew :format:jvmTest --tests "at.vintagestory.modelcreator.format.tools.CorpusGeneratorTest" \
  -Dvsmc.generateCorpus=true --rerun
```

The generated `reference.json` is the default `model.sample`, which the first corpus-gated round-trip gate in `:format` reads through `requireSample("model.sample")`, decodes, re-encodes, and asserts field identity across the second read.

## Related

The gates this strategy feeds, the commands that run it, and the contract the corpus-backed tests enforce.

- [[qa]] — the three gates
- [[verification]] — the exact commands
- [[fidelity-contract]] — the contract the corpus-backed tests enforce
- [[lint-rules]] — the rule that keeps a gated test from passing silently
