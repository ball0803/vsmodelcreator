# VSModelCreator knowledge graph

Entry point for the VSModelCreator knowledge graph — architecture, formats, quality gates, and the migration record, written as cross-linked markdown.

Every section below belongs to the graph. Section ids and wiki links resolve from the graph root, [[lat]].

## Where to start

Read the section that owns the task at hand rather than the whole graph — each one is self-contained.

- [[architecture]] — the module map, the layer boundaries, the build system, and the renderer
- [[formats]] — the VSMC document format, the texture formats, and the fidelity contract
- [[editor]] — the editing session, the command registry, the UI shell, and texture re-import
- [[qa]] — the test strategy, the custom lint rules, and the verification gate
- [[contributing]] — how changes are landed, and what a contributor owes the maintainer
- [[agents]] — the repository's own agent setup, and how it relates to this graph
- [[roadmap]] — the measured parity gap against the Java implementation, and the priority tiers it falls into

## Portable layer

[[portable]] is the layer that applies to **any** repository, not just this one.

[[agent-rules]] holds the repo-agnostic behavior contract — quote-then-interpret, scope discipline, no decision menus, no blocker dodging, root-cause tracing. Alongside it sit the portable tooling protocols: [[lat-md-authoring]], [[tool-errors]], and [[browser-tools]].

## Working with the graph

The graph is maintained with the `lat` CLI.

```bash
lat check                        # validate the whole graph
lat locate "Section Name"        # find a section by name
lat section "file#Section"       # show a section with its links and refs
lat refs "file#Section"          # find what references a section
lat search "natural language"    # semantic search across all sections
```

## Relationship to the repository's own agent files

This repository ships its own agent contract at `.claude/CLAUDE.md` — the hard rules, format rules, and code style the project enforces with a custom lint rule set.

**That file is authoritative for contribution.** This graph is a research aid that sits beside it: it explains what the pieces are and why, while `.claude/CLAUDE.md` says what is allowed.

See [[agents]] for the split.

## Conventions

Every section opens with a leading paragraph of at most 250 characters — that sentence is the section's identity in search results and command output. Detail goes in the paragraphs and lists that follow.

One trap worth knowing: **never put a heading inside a blockquote.** A quoted `> ## Something` becomes a section the checker counts, but the paragraph it is expected to summarise is scanned from the top level only — so every section after it loses its leading paragraph and `lat check` fails. Write the quoted heading as bold text instead: `> **Something**`.

See [[lat-md-authoring]] for the authoring rules.

## Scope note

This graph is **tracked** in this repository. VSModelCreator has no upstream pull-request flow, so a knowledge graph that documents the design is a project asset rather than local scaffolding — it ships with the code.
