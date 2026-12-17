# Writing the agent files
The rules for writing this repository's agent files: what belongs in a hard rule, how a rule is stated so it can be checked, and where the line between a rule and a preference runs.

## What belongs in a hard rule
A hard rule closes a failure mode that has happened, or that the structure makes likely. It forbids a specific action and names the alternative.

The filter is three questions, and a line that fails any of them does not go in:

1. Will this change the agent's next move?
2. Could the agent infer this from the codebase on its own?
3. Is this still true today?

A line that fails the first is generic advice the model already carries. A line that fails the second repeats something the code teaches by itself. A line that fails the third is worse than nothing, because a stale instruction lies with authority.

A hard rule also names where it is enforced. The rules in this repository are checked rather than merely asserted: the module boundaries by `checkModuleBoundaries`, the code style by ktlint and the custom `vsmc:` rules, the graph by `lat check`, and the verification by the `VERDICT:` line of a run. A rule with no check is a wish.

## How a rule is stated
A rule is written so that a reader, or a tool, can tell whether it was followed.

- It names the thing: the file, the module, the command, the setting, the directory.
- It names the forbidden action in one sentence, and the alternative that replaces it.
- It is checkable where a check exists: the lint rule name, the Gradle task, the command, or the observable condition a reviewer can look for.
- It is stated once. Two copies of one rule in two files are two rules that will drift.

Where the check is mechanical, the rule names the mechanism rather than the intent. "No module dependency escapes `gradle/module-dependencies.txt`" is checkable; "keep the module boundaries tidy" is not.

## Rule or preference
The distinction is whether a violation has a consequence that can be observed.

| | Hard rule | Preference |
|---|---|---|
| Form | A prohibition with a named alternative | A judgement about quality |
| Test | A check fails, or a reviewer can point at the violation | Nobody can say it was broken |
| Consequence | The build, the review, or the task fails | The work is merely less good |
| Example | "All input dispatches through the command registry." | "Prefer descriptive names." |

A preference has no place in the contract, because the contract is read as a set of obligations. A preference belongs in the graph, as prose about what good looks like, or in the code itself.

## The two files
`.claude/CLAUDE.md` is the authoritative contract and it is tracked. `AGENTS.md` is the working copy: the rules that change the next move, in this repository's terms.

The working copy follows the authoritative one section for section — hard rules, module boundaries, code style, comments and docblocks, the workflow gates, the handover rules, the repo hygiene — and adds the three sections that make it usable on its own: the validation commands, the repo map, and the footguns.

Two rules govern the split:

- The authoritative file is the one a reviewer holds a contributor to. The working copy points at it and repeats only what an agent cannot infer.
- The working copy is loaded in full on every session, so its length is a budget. The footgun section is earned-entry only: every line in it was bought with a real failure on this machine, and a line that has not yet cost an hour does not belong there.

## The update loop
A failure is worth a rule only after it has been understood.

1. The failure occurs and the work stops.
2. What was done wrong, why it was done, and what should have happened instead are written down.
3. A rule is written only if the pattern is real and the rule addresses the cause rather than the surface.
4. The graph is updated in the same change as any behaviour the rule names, and `lat check` runs.
5. The next task is the proof: a new rule that never fires has not been tested.

Step two comes before step three. A rule written to explain away a failure is a second failure, and it is the more expensive one, because it stops the next failure from being understood.

## Related
The agent configuration this file describes, and the contract the rules serve.

- [[agents]] — the repository's own agent configuration, and the split between the two files
- [[agent-rules]] — the portable statement of the behaviour rules
- [[qa]] — the lint rule set and the verification gate
- [[lat-md-authoring]] — how to write the graph
