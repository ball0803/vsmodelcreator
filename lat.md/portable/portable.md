# Portable
The layer that applies to any repository, not just this one: the behaviour rules an agent follows everywhere, and the tooling protocols that travel with them.

- [[agent-rules]] — the repo-agnostic behaviour contract: quote-then-interpret, scope discipline, no decision menus, no blocker dodging, root-cause tracing, and never faking a result.
- [[lat-md-authoring]] — writing the knowledge graph: section structure, wiki links, code refs, test specs, and the validation step.
- [[tool-errors]] — what to do when a tool call fails: read the error, fix the arguments, never repeat an unchanged failure, and report a genuine blocker.
- [[browser-tools]] — driving the application under test, and inspecting its state.
- [[pr-writing]] — how a change is written up for review, and the disclosure line for agent assistance.

## What belongs in this layer
A rule belongs here only when it holds in a repository that shares nothing with this one: no language, no build tool, no product domain, no team.

A rule that names a module, a command, a file, or a service belongs in the repository's own contract instead.

The test is whether the rule could be pasted into an unrelated repository unchanged and still be correct. If it could not, it is a repository rule, and it belongs next to the code it governs.

## How the two layers meet
This repository's own contract is `AGENTS.md`, and it is the local instance of [[agent-rules]]: the same four gates, the same scope discipline, and the same rule about blockers.

The portable layer states the behaviour in terms that travel, so a rule is written once rather than rewritten per repository.

Where the two disagree, the repository's contract wins, because it is the one written against the actual code. The portable layer is the floor under the contract, not a replacement for it.

## Related
The graph this layer belongs to, and the repository contract the portable rules serve.

[[lat]] is the root of that graph, and [[agents]] describes the instance of this layer this repository carries.

- [[agent-rules]] — the repo-agnostic behaviour contract: quote-then-interpret, scope discipline, no decision menus, no blocker dodging, root-cause tracing, and never faking a result.
- [[lat-md-authoring]] — writing the knowledge graph: section structure, wiki links, code refs, test specs, and the validation step.
- [[tool-errors]] — what to do when a tool call fails: read the error, fix the arguments, never repeat an unchanged failure, and report a genuine blocker.
- [[browser-tools]] — driving the application under test, and inspecting its state.
- [[pr-writing]] — how a change is written up for review, and the disclosure line for agent assistance.
