# Commit and branch conventions

How a change is shaped on its way to the maintainer: the branch naming, the task ID, the subject, and the stacking of a migration's layers.

## Branch naming

The stack root carries the plain task slug; each layer adds a suffix.

```
port-document-codec          the root: the foundation
port-document-codec-1        layer 1
port-document-codec-2        layer 2
port-document-codec-3-fixes  a layer marked as cleanup
```

Why this and not `feature/x`: **the stack is legible from the name alone.** `port-document-codec-3` says what task the layer belongs to and which layer it is. A `feature/foo` scheme loses the second half, and the second half is what lets a reviewer see that layers 1 to 3 are one series and that layer 2 can be taken alone.

Number sequentially from the root. Letters (`-4a`, `-4b`) mark a **variant** of the same step. Named markers (`-fixes`, `-dry`, `-comments`) mark a layer that **changes nothing functional**, so it can be skipped without breaking the stack.

Keep personal names out of the branch; the task ID has to match the branch suffix, and a name in the slug makes the match ambiguous.

## The task ID

One task ID, in the pull-request title, the branch suffix, and the commit subject:

```
(FORMAT-3) Round trip the document codec
port-document-codec-3
```

The ID names the **work**, not the kind of work. It makes `git log --grep='(FORMAT-'` find the whole series, and it is the one handle a reviewer has across a stack whose layers each carry their own commits.

The ID is scoped to the area it belongs to — `FORMAT-`, `COMMAND-`, `RENDER-` — and each area's IDs are counted from one, so the number in a branch suffix says which step of that area the layer is.

## The subject line

One imperative sentence, under about 72 characters, period-terminated.

- **Imperative** because the subject should complete *"If applied, this commit will …"*.
- **Under 72** because the subject is read as the layer's title in the hand-over, and a longer one is cut off.
- **Period-terminated** is this project's choice, not a universal; pick one and be uniform.

Do not add a `type(scope):` prefix. The task ID already does that job, and the ID identifies the work rather than the kind of work.

## The body

**Write a body on the layers that change a rule, a boundary, or a format field — and nothing else.**

The contract is full of *why* rules that no diff can show: *":render" knows no container format*, *"the document round trip must pass before any format-write change merges"*, *"textures are never silently resampled"*. Those are exactly the decisions a later reader cannot recover from the code.

Use a fixed three-line shape so it is a fill-in rather than a chore:

```
Why this changed: <one line — the decision, not the diff>

What it rules out: <the alternative, and the constraint that chose it>

Refs: <the CLAUDE.md rule, the graph section, or the task ID>
```

## Merge commits, never squash

The layers of a stack are merged with **merge commits**, not squashed.

**What merge commits give.** The layer boundary survives as a first-class object in history, so a whole layer is revertible as a unit, and the individual commits inside it survive — which is what keeps a many-commit layer bisectable. The layer's title becomes the merge commit's body, so the title is the durable record.

**What they cost.** `git log --oneline` shows the layer's commit and the merge commit, so the same text appears twice.

**The choice, stated as a rule:** merge commits, always, within one stack — the styles are not mixed, because a reviewer who has to reason about two histories is doing work the stack was shaped to avoid.

## Trailers and sign-off

Three trailers this repository does not use, and the reasoning for each.

- **No `Co-authored-by`** unless there genuinely were two authors; with merge commits the author attribution is preserved naturally.
- **No DCO, no `Signed-off-by`.** The provenance chain a DCO builds is for contributions that percolate through layers of intermediaries; with one recipient it is ceremony.
- **Never an AI tooling trailer.** Agent assistance is disclosed in the hand-over message, where the maintainer reads it — not as a commit trailer, which pollutes every `git log` and `git blame` from then on.

## Stacking a migration

A migration is stacked by the module graph, because that is the order the build enforces.

```
:geometry, :runtime   the model and the math, with no dependency on anything
:edit, :render        the session and the renderer, siblings over :runtime
:format, :interop     the codecs and the conversions between a document and the model
:ui                   the Compose shell over what is below it
:desktop, :cli        the entrypoints
```

Each layer leaves the tree green, and each layer is independently valuable: it must be possible to imagine someone finding value in the layer on its own, without the layer above it.

**Mark the layers that may be dropped.** `-fixes`, `-dry`, and `-comments` mark a layer that changes nothing functional, so it can be skipped without breaking the stack.

**If a layer is rejected, drop it and restack.** Do not leave it broken: a broken layer blocks every layer above it, and the stack above a rejected layer is rebased onto the stack below it.

**Push fixup commits during review; do not force-push.** A fixup is visible as its own commit, and the merge commit still carries the layer's title.

## Related

The conventions serve the hand-over this repository uses, and the gate a layer must pass.

- [[contributing]] — the layered hand-over and what a contributor owes the maintainer
- [[lint-rules]] — the style gate a layer must pass
- [[verification]] — the commands and the verdict line
- [[migration]] — the Java package to Kotlin module map the stack follows
