# Writing a change up
How a change is written up for the person who reviews it: what the description states, how the layers are presented, and the disclosure line for agent assistance.

## The shape
The write-up is the only thing the reviewer reads before the diff, and the fastest way to have a change rejected is to write a description that does not sound like the change.

| Section | What goes in it |
|---|---|
| Title | One imperative sentence that stands alone. |
| Why | Two sentences on the problem. |
| What it does | What the reader will see change. Concrete: the strings, the keys, the pixels. |
| The design reason | The one non-obvious decision, and why it went that way. |
| Worth a second look | The caveats a reviewer should check before the code. |
| How it was tested | The commands that were run and their results, including the failure. |
| Disclosure | What an assistant did, if an assistant did it. |

## The layers
A change of any size arrives as layers, and each layer leaves the tree green. The description presents them in that order, because that is the order they are reviewed in and the order they can be dropped in.

- Each layer is one reviewable change. The right size is a self-contained change: a hundred lines is reasonable, a thousand is too large.
- The layer list names what each layer contains, so a reviewer can see the shape of the stack without reading every diff.
- A cleanup layer is marked as such, so it can be skipped without breaking the stack.
- The branch name carries the stack: the root is the task slug, each layer is the task slug with a number.
- One task id appears in the title, the branch suffix and the commit subject, so the three can be matched without looking.

## The title
Under 72 characters, imperative, and it has to make sense to someone who never opens the body. "Fix bug" is not a title. "Show the keymap's accelerator wherever a command is shown" is.

The repository's own convention wins where it has one. The task id prefix, the absence of a `type(scope):` prefix, and the period-terminated subject are all part of it.

## The voice
What reads as machine-written is a symptom of writing the prose to look finished rather than to inform.

- Rhetorical pivots. "Underneath both of those is one change."
- Suspiciously parallel paragraphs, each with a bolded lead-in.
- A signpost before every caveat. "One thing worth a look."
- Sweeping claims the diff does not support. "Every surface", "never written down" — unless the whole tree was searched, and then the search is what the claim rests on.
- Restating the code in prose. The description says what a reader would otherwise have to read the diff to learn.
- Em-dashes as connective tissue. Two in a paragraph is a style, four is a tell.

The fix is shorter sentences and more concrete nouns. Naming the file, the function, the string, the command and the test produces a description that is hard to mistake for a generated one.

## Be honest about the limits
A reviewer who finds a caveat that was already flagged trusts everything else. A reviewer who finds one that was not stops reading.

- The failing test is named, and it is proven not to be the change's fault: the same failure is reproduced on the base ref and quoted.
- What was deliberately left unchanged is named, with the reason.
- A capability with no caller yet is described as such, rather than implied to be in use.
- The counts are quoted from the run that was just done, and the base that was verified against is named, because a rebase changes the numbers.

## Disclose agent assistance
The disclosure says **which part** was not the author's, not merely that an assistant was involved. A bare disclosure invites the question anyway, in the worst place: in the review.

> Written with an AI coding assistant. The idea, the testing and the review of the result are mine.

## Related
The contract a write-up has to respect, and the work it describes.

- [[agents]] — this repository's own agent configuration
- [[agent-rules]] — the behaviour contract that governs the work the write-up describes
- [[contributing]] — how changes are landed in this repository
