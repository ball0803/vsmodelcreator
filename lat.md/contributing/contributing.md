# Contributing

How a change is landed in this repository: the layered hand-over, one change per pull request, and keeping the tree green at every layer.

## No upstream pull-request flow of its own

VSModelCreator has no upstream pull-request flow. There is no public repository to open a pull request against and no issue tracker to file against, and `AGENTS.md` is the authoritative contract rather than a `CONTRIBUTING.md`.

The consequence is that a change is landed by a **hand-over**, not by a merge. A change arrives as a layer, in a branch, with its verification in the message. See [[commit-and-branch-conventions]] for the shape of that hand-over.

## The port is complete and the Java tree is retired

This repository is a rewrite, not a redesign. The Kotlin implementation replaced the Java one feature for feature, and **the Java tree under `src/` was removed once parity was reached**.

During the port the Java tree was the oracle: a behaviour it had was a behaviour the Kotlin tree owed. The parity record is kept in the graph, in [[migration]] and [[roadmap]], and the measured inventory in [[capability-gap]] remains the audit trail of what was ported, rewritten, or deliberately dropped. A feature that is deliberately dropped states its reason there rather than disappearing quietly.

## The layered hand-over

A large change is split into layers, and each layer is handed over on its own.

The layer order is the module graph. `gradle/module-dependencies.txt` is machine-checked by `checkModuleBoundaries`, so the order in which the layers are stacked is derived from the dependency order and not from convenience: `:geometry` and `:runtime` first, then `:edit` and `:render`, then `:format` and `:interop`, then `:ui`, and the applications last.

Each layer is one self-contained change that leaves the tree green. Google's rule is the reference: *"the right size for a CL is one self-contained change"* — 100 lines is reasonable, 1000 is too large.

A structural move and a behaviour change are two layers, never one. Moving a class into `:edit` and changing what it does belong to different layers, so the behaviour layer is reviewable on its own and can be dropped without the move it depends on.

## One change per pull request

One pull request, one change. A pull request that carries two changes is two pull requests, because the second change is the one that fails and the first is the one that is wanted.

The reason is not tidiness: a reviewer takes a layer or leaves it. A mixed diff cannot be taken in part, so a reviewer who wants the first half has to unpick the second, and the unpicking is the reviewer's work rather than the author's.

## Keeping the tree green at every layer

Every layer leaves the tree green. A red layer blocks the layers above it, so a stack that is red at the bottom is a stack that cannot be taken at all.

The green bar is the one in [[verification]]: `./gradlew ktlintFormat`, then `./gradlew verifyChanged`, then `./gradlew build`, with the verdict line reading `OK`.

A layer marked as cleanup — `-fixes`, `-dry`, `-comments` — changes nothing functional, so it can be dropped without breaking the layers above it. That is what makes "merge some, drop others" a property of the stack rather than a request.

## What a contributor owes the maintainer

The maintainer reads every change, and the tree is the product. A change owes four things.

**A green tree.** The verification above, with the verdict line and its counts quoted in the hand-over message.

**A stated parity position.** What the change does to the parity with the Java implementation: nothing, an addition, or a divergence that is named in the graph. A change that quietly drops a feature the Java app shipped is wrong by definition.

**A document round trip, when a format changes.** Open a document, re-save it, reopen it, and nothing is lost. A format change that only half works is worse than no format change.

**A small diff.** A change over roughly a thousand lines is not reviewable by one person, and the stack of layers exists so that no single layer has to be.

There is no changelog to update: the knowledge graph is the record, and it is updated in the same change as the behaviour it describes. See [[agents]] for how the graph and the repository's own agent files divide the work.

## Before the hand-over

The three commands, in order, and then the verdict line.

```bash
./gradlew ktlintFormat
./gradlew verifyChanged
./gradlew build
```

Then read the `VERDICT:` line and quote its counts. See [[verification]].

## Related

The rules a contribution has to respect, and the sections that spell them out.

- [[commit-and-branch-conventions]] — the branch naming, the task ID, and the subject format

The style gate a change must pass is in [[lint-rules]], the commands and the verdict line are in [[verification]], and the repository's own agent setup is in [[agents]].
