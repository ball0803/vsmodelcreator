# Agents
This repository's own agent configuration, and how it relates to this graph: one authoritative contract, one working copy distilled from it, and one research aid beside both.

- [[writing-agents-md]] — the rules for writing the repository's agent files, and the difference between a hard rule and a preference.

## The two documents
Two files carry the contract, and they are not equal in authority.

| Path | Size | Role |
|---|---|---|
| `.claude/CLAUDE.md` | 226 lines, 21 KB | The authoritative contract. Tracked. The hard rules, the formats, the fidelity contract, the architecture, the code style, the workflow, and how a change is verified. |
| `AGENTS.md` | 181 lines, 14.5 KB | The working subset. The rules that change the next move, in the terms of this codebase, with the repo map, the footguns, and the validation commands. |

`.claude/CLAUDE.md` is the file a reviewer holds a contributor to. `AGENTS.md` is the file an agent reads first, because it is short enough to be carried in full on every session.

## The split and why
The authoritative file says what is **allowed**. The working copy says what changes the agent's next move. The graph says what the pieces **are**, and why.

`AGENTS.md` points at `.claude/CLAUDE.md` as authoritative and repeats only what an agent cannot infer from the code: the hard rules, the module boundaries, the code style, the comments and docblocks, the four gates, the handover rules, the repo hygiene, the validation commands, the repo map, and the footguns.

What it leaves out is the Formats, Fidelity contract, Architecture and Verifying-a-change material, because the graph and the Gradle tasks now carry those. Restating them would duplicate the contract, let the two copies drift, and spend the session's context on rules the graph already explains in one place.

## The rules that carry over
Six umamo-derived rules survive the move, because they are about behaviour and not about a product.

| Rule | Where it lives here |
|---|---|
| **Quote-then-interpret** | Gate 1: the requester's exact words are quoted back, the interpretation is stated separately, and no file is touched before an explicit go. |
| **Scope discipline** | Gate 1: approval covers the scope that was on screen when it was given, and a finding outside it is presented as a delta. |
| **No decision menus** | The blocker paragraph: the analysis that names the fix is followed by the fix, not by a menu of options. |
| **No blocker dodging** | The same paragraph: a blocker is addressed, or surfaced with the file path, the error and the downstream effect. |
| **Root-cause tracing** | The same paragraph, together with the footgun about the domain types not being plain data. |
| **The four gates** | Gates 1 to 4: approve first, prove the build, finish one request at a time, and leave the commit to the requester. |

The portable statement of the same rules is [[agent-rules]].

## The rules that do not carry over
Three groups of rules stay behind, because they describe a product and an upstream that this repository does not have.

- **The Live2D and Cubism rules.** The CMO3 round-trip gate, the MOC3 version policy, the fidelity tiers for the MOC3 binary, the clean-room rule about Cubism Core and the SDK, and the `// CMO3:` format citations are all about formats this project does not have. The formats here are the VSMC document and PNG, the round trip is the document round trip, and the format citations are written `// document: element field rotationOrigin`.
- **The upstream pull-request rules.** Umamo is a fork, and its upstream pull requests go to the upstream repository; the branch naming, the task id in three places, and the merge-not-squash rule exist to survive that review. VSModelCreator has no upstream pull-request flow. The graph is tracked and ships with the code, and the handover rules are about layers and a green tree rather than about a pull request to a maintainer.
- **The local-only hygiene rules.** Umamo keeps its graph and its agent files out of every commit. Here the graph is a project asset, and the only local paths are the graph tool's parse cache and the agent tooling.

The umamo rule that names a specific desktop automation tool carries over as a protocol rather than as a rule about a tool: it is [[browser-tools]].

## The graph beside them
The graph is a research aid that sits beside the contract, not a second contract.

It owns the architecture, the module map, the formats and the fidelity contract, the parity table between the Java implementation and the Kotlin one, the migration record, and the recorded investigations. Where the contract says what is allowed, the graph says what exists, what it depends on, and what it costs.

The rule that keeps the two honest: a change to implemented behaviour updates the graph in the same change, and `lat check` runs before the change is handed over. See [[lat-md-authoring]] for the authoring rules and [[verification]] for the commands.

## Related
The sections that bear on this one, and the rules for writing the files it describes.

The repo-agnostic layer these rules sit beside is [[portable]], and [[agent-rules]] states the same rules in terms that travel between repositories. [[lat]] is the graph root.

- [[writing-agents-md]] — how to write `AGENTS.md` and `.claude/CLAUDE.md`
