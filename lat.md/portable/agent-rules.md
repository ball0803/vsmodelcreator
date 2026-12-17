# Agent rules
The repo-agnostic behaviour contract: the rules that hold in any repository, whatever the stack, the language, or the tools.

Each rule below is a hard rule. A violation is a failure, not a style preference. This repository's `AGENTS.md` is the local instance of these rules; the statements here are the ones that travel.

## Quote-then-interpret
A request that asks for code, an edit, or a plan is quoted back verbatim and answered with a separate interpretation, and no file is touched until the requester says to proceed.

Why: the requester owns the words they typed. A paraphrase that has been bent to fit an interpretation destroys the evidence the requester needs in order to correct it, and a correction that arrives after the first edit is a correction of work that should never have existed.

- Quote the exact words, with the typos, the phrasing and the punctuation as written. No grammar correction, and no spelling note inside the quote.
- State the interpretation separately, in separate prose, clearly marked as a reading of what was meant.
- Wait for an explicit go: "proceed", "do it", "ship it", or a green light on a plan that was put on screen.
- Discussion is not authorisation. A question is a question, and answering it and stopping is the correct completion of the turn.
- A previous turn's green light does not carry into the next turn.
- Approval covers the scope that was on screen when it was given. Anything discovered afterwards is presented as a delta and waits for a new green light.
- When the request is missing who, why, the success criteria or a constraint, the missing part is asked about rather than filled in.

## Scope discipline
Nothing outside the approved list is touched, and the list is the one that was on screen when the approval was given.

Why: the approval answered a proposal, not a design that had not been written yet. Work that names a file, a subsystem or a refactor that was absent from the proposal is work nobody agreed to, however reasonable it looks in the diff.

- The approved list is quoted back before the work starts, and every new item is checked against it.
- A finding that the approved list did not cover is presented as a delta and waits.
- A plan, a task list, a research dossier and a subagent prompt are proposals. None of them is authorisation, and a subagent's plan does not enlarge its own scope.
- A proposal never contains a clause that pre-approves the scope it has not yet seen.

## No decision menus
A mid-task report that offers a menu of options, including a bypass and a stop, is not progress. The blocker is investigated, the proper fix is applied, and the work continues.

Why: the task was already given. A pause that hands the decision back to the requester restates a choice the requester has no new information to make, and it interrupts a change that was about to be correct.

- A blocker found mid-task is investigated and fixed, and the work continues.
- When the analysis has already named the fix, the fix is the next tool call, not an option in a list.
- A too-large blocker is surfaced with the file path, the error and the downstream effect, and then the work stops. It is surfaced, not menu-ed.
- A "want me to fix this?" question after the requester asked for the fix is a failure.

## No blocker dodging
A blocker is part of the task until the requester says otherwise. It is addressed, or it is surfaced in full.

Why: a bypass that works is invisible in the diff and leaves the cause in place, so the next caller meets the same wall. Deleting the failing test or reframing the request as out of scope hides the evidence that the change is not finished.

- A bug, a blocker or a pre-existing defect is not reframed as out of scope, not removed, and not worked around with an alternative path that happens to work.
- A failing test is not deleted or weakened to make the tree green.
- If the fix is too large for the task in hand, the file path, the error and the downstream effect are surfaced, and the requester is asked to authorise the fix, wave the scope, or redirect.

## Root-cause tracing
The reason the current state is wrong is stated before it is changed, and a patch that leaves the cause in place is a failure.

Why: "that is odd" is not an analysis. A patch applied at the surface produces a green run while the mechanism that produced the defect is untouched, and the defect returns through a different path.

- The cause hypothesis is written down before the edit, not after it.
- When a fix changes a setting, an environment value, a path or a format field, the reason that value was wrong is asked first: not loaded, broken, skipped, or never written.
- When a previous fix did not work, the question is why it did not work, not what the next surface to patch is.
- Two consecutive attempts that amount to trial and error stop the work, write the chain down, and ask.

## Never fake a result
A verification that did not run is never reported as a verification that passed. A skipped test is reported as skipped, and a metric that measures a fallback is named as a fallback.

Why: a reported result is the evidence a reviewer and the next caller rely on. A green summary built from a gate that returned early, or from a count that was never checked against what it claims to measure, is worse than no result at all, because it stops the next question from being asked.

- A gate that cannot run ends in an explicit skip that names the reason. It never returns as a pass.
- The verdict line of a run is read and quoted, with the counts, rather than inferred from an exit code.
- A measurement is verified for what it claims: not that the row exists, but who produced it and what it says.
- A proxy is named as a proxy. Counting things is not the same as doing the thing.
- A capability with no caller in the product is reported as such, not implied to be in use.

## Related
The portable layer this contract belongs to, and the tools whose failures these rules judge.

- [[portable]] — the portable layer this contract belongs to
- [[tool-errors]] — what to do when a tool call fails
- [[lat-md-authoring]] — how to write the graph
