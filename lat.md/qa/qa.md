# Quality assurance

How a change is proven correct in this repository: the test strategy, the custom lint rule set, and the verification gate that has to pass before a change is landed.

## The three gates

Three mechanical gates, each of which stops a change that would otherwise ship broken.

| Gate | Tool | Catches |
|---|---|---|
| **Tests** | the modules' `jvmTest` tasks | Behaviour. Corpus-gated tests skip when their sample is absent. |
| **Lint** | `ktlintCheck` plus the `vsmc:` rule set | Style and structure. Mechanical, and not negotiable. |
| **Purity** | `checkCommonSourcePurity` | Platform API leaking into `commonMain`. |

Plus `checkModuleBoundaries`, which compares the real module graph against `gradle/module-dependencies.txt` and fails the build on a mismatch.

The gates are not a checklist to be satisfied at the end. Each one is a place where a wrong change is caught while it is still small, and each one runs on every build, so a change that would break a gate is caught whether or not anybody thought to look.

## The skip rule is the point

A test that cannot reach what it verifies **must not simply return**: a returned test reports PASSED, and a run that verified nothing then reads exactly like one that verified everything.

So a gated test ends in `skipTest(reason)` or `requireSample(property)` from `:testkit`, which throws `AssumptionViolatedException`. The run reports it SKIPPED and the summary names it.

The custom rule `vsmc:no-print-and-return-gate` reports the `println` plus `return` form that would defeat the gate.

A loop that passes over items it cannot use skips when it used none, so a corpus-gated sweep over an empty corpus directory reports a skip rather than a silent pass.

## The verdict line

Every build ends with one `VERDICT:` line — `OK`, `INCOMPLETE`, or `FAILED` — with the test counts and the names of the failed and skipped tests.

**Read the verdict, not the exit code.** No verdict means no task ran; a test task marked up to date is reporting an earlier run.

## Where to go next

The sections of this directory, in the order a change meets them.

- [[test-strategy]] — the corpus, the skip gate, the fuzzing, the probes
- [[lint-rules]] — the custom `vsmc:` rules
- [[verification]] — the exact commands and what each one proves
