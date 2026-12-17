# Tool error handling
When a tool call fails, the first hypothesis is that the call was wrong, not the tool. The error is read before anything else happens.

## Read the actual error
The error text is the evidence. It names the field that was wrong, the argument that was rejected, or the state that was missing, and it says which of those it was.

The common failure is skipping this step: the call is repeated with the same arguments because the first response looked like noise. A rejected argument list, a missing file path, an expired token and a wrong flag all produce output that a hurried reader compresses into "it failed", and each of them has a different fix.

Reading the error means quoting it into the reasoning before the next call, and saying what it changes.

## Fix the arguments
The next call differs from the failed one in the argument the error named. If the tool has a documented signature, it is diffed against that signature rather than against memory.

The accepted shape of a call is in the documentation, not in the previous attempt.

- An argument the error rejects is corrected to the shape the error describes, not to a shape that happened to work elsewhere.
- A missing input is supplied, or the call that needs it is abandoned in favour of the tool that can proceed without it.
- When the tool offers several ways to do the same thing, the one whose arguments the error names is used.
- The change is visible in the next call's arguments, so the correction is reviewable.

## Never repeat an unchanged failure
The same call with the same arguments is expected to fail the same way. A second identical attempt is not persistence; it is the loss of the reading step.

- The second attempt at the same tool differs from the first in at least one argument, and the difference is named.
- A tool that cannot be made to work is abandoned for a different tool, and the switch is stated with the reason.
- A failure that returns "not found" or an empty result is surfaced and worked around with another tool, not swallowed.
- A resource that is momentarily unavailable is retried after a wait, and the retry count is bounded.

## Report a genuine blocker
A blocker that cannot be resolved is surfaced with the file path, the error, and the downstream effect. It is not routed around, and it is not reframed as out of scope.

Why: a workaround that happens to work hides the defect from the next caller, and a reframed request hides it from the requester. The only useful thing to do with an unresolvable blocker is to name it precisely enough that it can be fixed.

- The report names the path, the error as it was returned, and what cannot proceed because of it.
- The report stops. It does not continue with a fallback and mention the blocker afterwards.
- A partial result is labelled as partial, and the part that was not done is named.
- "Cannot be done here" is a sentence, not a checklist handed back.

## The tools this project uses
The right tool for each situation, because picking the wrong one produces a misleading result rather than an error.

| Situation | Required tool |
|---|---|
| Library and framework documentation | the documentation tool for that library, consulted before the code is written |
| Searching the web for current information | the web search tool |
| Reading a URL | the fetch tool |
| Inspecting and operating the running desktop application | the desktop automation tool, with an accessibility-tree snapshot before any interaction |
| Repository structure and symbol lookup | the code graph, before a manual grep-and-read loop |
| Validation | the Gradle tasks in [[verification]], and the `VERDICT:` line of the run |

## Related
The portable layer this reference belongs to, and the behaviour rules a failure is judged against.

- [[portable]] — the portable layer this reference belongs to
- [[agent-rules]] — the behaviour rules a failure is judged against
- [[browser-tools]] — driving the application under test
