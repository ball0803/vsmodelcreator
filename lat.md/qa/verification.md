# Verification

The commands that prove a change is done, and what each one actually establishes.

## The three commands

The three commands to run before a change is handed over, in the order they are meant to be used.

```bash
./gradlew ktlintFormat   # ALWAYS first — it fixes most violations mechanically
./gradlew verifyChanged  # while iterating
./gradlew build          # what CI runs
```

`ktlintFormat` applies whatever can be fixed mechanically, so a violation that a formatter can repair never reaches a reviewer as a diff to read.

`verifyChanged` runs what covers the changed and untracked files: their modules' tests, a compile of the modules that depend on them, the compile gates their source sets call for, `ktlintCheck`, and the purity scan. It is the fast loop, and it is not a substitute for the full build.

`-PverifyBase=master` covers the whole branch instead of the diff.

One test class in isolation, filtered by name:

```bash
./gradlew :ui:jvmTest --tests '*ClassName'
```

## Read the verdict

Every build ends with one `VERDICT:` line:

| Verdict | Meaning |
|---|---|
| `OK` | Everything requested ran and passed. |
| `INCOMPLETE` | A task asked for by name ended `SKIPPED` or `NO-SOURCE`. |
| `FAILED` | Something failed; the failed and skipped tests are named above it. |

The line carries the counts it stands on:

```
VERDICT: OK - 42 tasks (30 ran), 318 tests passed, 0 failed, 4 skipped
VERDICT: INCOMPLETE - 1 requested tasks did not run, 318 tests passed, 0 failed, 4 skipped
VERDICT: FAILED - 2 tasks failed, 316 tests passed, 3 failed, 1 skipped
```

Above it, the summary names the failed tasks, the tasks that were asked for by name and did not run, what each test task found, and the failed and the skipped tests by `Class.test`.

**No verdict means no task ran**, and a test task marked up to date is reporting an earlier run — the summary says so on that task's own line. When piping Gradle, `grep VERDICT`.

The exit code says that the process ended; the verdict says what was established. A build that ends `OK` with a test task marked up to date has proved what an earlier run proved, not what this change proves.

## The counts the verdict reports

The verdict line carries the test counts: how many tests passed, how many failed, and how many were skipped. The failed and the skipped tests are named above it, so the line is read together with the list it summarises.

**A test that cannot run SKIPS, it never returns.** A gated test ends in `skipTest(reason)` or `requireSample(property)` from `:testkit`, which throws `AssumptionViolatedException`, so the run reports it SKIPPED and the summary names it. A `println` and a `return` would report PASSED instead, and the rule `vsmc:no-print-and-return-gate` reports that form.

A skipped test is neither a failed test nor a passing one. It is a test that did not run, and its count is what tells the reader how much of the suite actually verified anything — a green build with a hundred skips proved far less than a green build with none.

## What CI runs

CI runs `./gradlew build`. Because the corpus is gitignored, every corpus-gated test reports SKIPPED in CI. **CI therefore proves markedly less than the same command does locally.**

A local run with the corpus present is the only run that exercises the document round trip over real files, so the round trip is proved locally before a change is handed over and re-proved in CI for everything that does not need a sample.

## The local environment

The local prerequisites, and the exact value each one needs.

| Need | Value |
|---|---|
| JDK | **21, with `javac`.** A headless JRE has no `javac` and Gradle rejects it as a toolchain. |
| `JAVA_HOME` | The JDK 21 root. |

## Related

The gates these commands cover, the corpus behind them, and the rules the lint step applies.

- [[qa]] — the gates
- [[test-strategy]] — the corpus and the skip semantics
- [[lint-rules]] — the rules `ktlintCheck` applies
