# lat.md authoring guide
Rules, syntax, and conventions for writing `lat.md/` files. Load before creating, editing, or reviewing any section in this project's knowledge graph.

## What belongs in lat.md
`lat.md/` describes **what** the project does and **why** — domain concepts, key design decisions, business logic, test specifications. Files do not duplicate source code; each section is an anchor that source references back to via `@lat:` comments.

Good candidates: architecture decisions with rationale, domain concepts and business rules, API contracts and protocols, test specifications, non-obvious constraints or invariants.

Bad candidates: step-by-step code walkthroughs (the code is the walkthrough), auto-generated API docs, temporary notes or TODOs.

## Section structure
Every section **must** have a leading paragraph — one sentence immediately after the heading, before any child headings. The first paragraph must be at most 250 characters (excluding `[[wiki link]]` content) and is the section's identity in search results.

The paragraph goes on the line right after the heading, with no blank line between the two, so that a reader who opens the raw file sees the section's summary in the same place the search index puts it.

A section is a heading and the content beneath it. A heading inside a blockquote is still counted as a section by the checker, but the paragraph it is expected to summarise is scanned from the top level only — every section after it then loses its leading paragraph and `lat check` fails. Quote a heading as bold text instead: `> **Something**`.

## Section IDs
Sections are addressed by file path and heading chain. Full form: `lat.md/path/to/file#Heading#SubHeading`. Short form: `file#Heading#SubHeading` when the file stem is unique.

## Wiki links
Cross-reference other sections with `[[target]]` or `[[target|alias]]`. The target is the **file stem**, so `[[modules]]` points at `lat.md/architecture/modules.md` wherever it is referenced from. `lat check` validates that every target exists.

## Code refs
Tie source back to sections with a `// @lat: [[section-id]]` comment. Place one comment per section, at the relevant code, not at the file top.

This project has no TypeScript or JavaScript source, so the comment form is the Kotlin one:

```kotlin
// @lat: [[architecture]]
fun buildMesh(elements: List<Element>): Mesh {
```

The section id inside the comment is a wiki link, so the checker resolves it the same way it resolves a link in prose.

## Test specs

```markdown
---
lat:
  require-code-mention: true
---
```

Add this frontmatter to require every leaf section has a matching `@lat:` comment in test code. `lat check` flags unreferenced specs and dangling refs.

## Frontmatter
Only `lat.require-code-mention: true` is supported. Use it for test-spec files.

## Validation
After any edit, run `lat check`. It validates: all wiki links resolve; all `@lat:` code refs point to existing sections; every section has a leading paragraph of at most 250 characters; all `require-code-mention` leaf sections are referenced in code.

```bash
lat check                        # validate the whole graph
lat locate "Section Name"        # find a section by name
lat section "file#Section"       # show a section with its links and refs
lat refs "file#Section"          # find what references a section
lat search "natural language"    # semantic search across all sections
```

## Before you design
The graph is a research tool, not a ritual. Query it before designing anything non-trivial, and update it in the same commit as the behaviour it describes.

A consultation is research, not a counter to clear: read the result, name what it changes, and let it inform the edit. The rule that governs the consultation lives in [[agent-rules]].

## Related
The portable layer this guide belongs to, and what to do when a tool call fails.

- [[portable]] — the portable layer this guide belongs to
- [[tool-errors]] — what to do when a tool call fails
- [[agents]] — this repository's own agent configuration
