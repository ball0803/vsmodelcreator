# Investigations

The recorded questions the port turned on.

The Java tree these investigations reference was removed after the port reached parity; the paths and line counts below are the historical record of the questions the port had to answer.
What a recorded investigation is in this repository: the symptom, the evidence chain, the mechanism, and the verification that closed it.

## What an investigation records
Four parts, in this order, because that is the order they are earned in.

| Part | What it holds |
|---|---|
| **Symptom** | What was observed, in the terms of the report. What was seen, where, and when. |
| **Evidence** | The chain, in order. Each step is a fact with a source: a file, a line, a command and its output. |
| **Mechanism** | Why the evidence produces the symptom. The cause, not the patch. |
| **Verification** | The check that closes it: what was run, what it showed, and what would fail again if the cause returned. |

An investigation that has no mechanism is a note. An investigation that has no verification is a guess that happens to sound like an explanation. The mechanism is the part that makes the rest checkable, because a stated cause can be looked for, and a verification is the part that keeps the cause from returning quietly.

## The section template
Each investigation is one file in this directory, and one section per part. The template is:

```markdown
# <the question, stated as a claim>

One sentence saying what was found, because that sentence is the section's identity in search results.

## Symptom
What was observed, where, and when.

## Evidence
The chain, in order. Each step names its source.

## Mechanism
The cause, and why it produces the symptom.

## Verification
The check that closes it, and what would fail if the cause returned.
```

The template is a template and not a form to fill in blindly. A symptom that cannot be reproduced gets an investigation that says so, because "this was never reproduced" is itself a result worth keeping.

## Candidate topics
Five open questions, each drawn from a real defect or a real risk in the Java implementation. What is listed here is what has been observed in the tree; none of them has a recorded mechanism or verification yet.

| Candidate | What the tree already shows | What is still open |
|---|---|---|
| **The window icons never loaded in the shipped build** | `build.xml` copies `assets/` flat into `bin/<os>/` for both compile targets, and `create_run_jar` packages `bin/linux` into the jar, so the jar root holds `appicon_16x.png` and the other top-level asset files. `ModelCreator.getIcons` asks for `assets/appicon_16x.png` as a working-directory path, and the install directory has no `assets/` folder. | What a missing image produces in each windowing system, and whether the toolkit substitutes one silently. |
| **The texture reload path could lose pending edits** | `Project.reloadTextures` walks `TexturesByCode` and queues a fresh `PendingTexture` for every entry. `PendingTexture` carries the flags `doReplaceAll`, `doReplacedForSelectedElement` and `insertTextureSizeEntry`, and `Project.clear` empties the queue. | Whether a reload issued while a replacement is still queued drops those flags, and what the user sees when it does. |
| **The viewport was an LWJGL 2 display parented into an AWT canvas** | `ModelCreator.initDisplay` calls `Display.setParent(canvas)` on a `java.awt.Canvas` that is added to the Swing frame, with `Display.setVSyncEnabled(true)`. The camera's aspect ratio is taken from `Display.getWidth()` over `Display.getHeight()`, and a component listener records the new canvas size on resize. | What the embedded context does to the viewport's size and device pixel ratio, and how a resize is applied to the context. |
| **The vendored SWT jars were version-mismatched between Linux and Windows** | `natives/linux/swt.jar` carries `Implementation-Version: 3.115.100` and `Eclipse-Version: 4.18`, built with a JDK 11, and declares the gtk window system. `natives/windows/swt.jar` carries no implementation version, was built with JDK 1.8, and declares the win32 window system. The build puts the platform's jar on the compile classpath, and the jar manifest names `vsmodelcreator_lib/swt.jar`. | Whether the mismatch is a runtime failure on one platform or only a build inconsistency, and where the two versions diverged. |
| **The launcher dropped the command-line arguments** | `build-unsigned.bat` converts `launch-bat2exe.bat` into `launch.exe`, so the launcher's behaviour is fixed in a batch file that is not in the repository. `ModelCreator` parses `-t`, `-s` and `-f` as token pairs, and `-t` and `-s` are written to the preferences node. | What the launcher actually invokes, which is readable only from the converted binary or from the batch file that produced it. |

## What is not yet an investigation
A candidate is a question, not a finding. Writing one down does not license filling in the parts that have not been earned.

- An observation without a source is not evidence. The file, the line, or the command and its output is what turns a claim into a step in the chain.
- A mechanism that has not been traced is a hypothesis, and it is written as one.
- A verification that has not been run is not a verification. The command and its result are named together, or the part is left open.
- The Java implementation is the oracle for behaviour, so an investigation about it is read out of the source rather than out of a description of the source.

## Related
The graph this directory belongs to, and the work an investigation feeds.

- [[roadmap]] — the tiers the open questions fall into
- [[capability-gap]] — the measured parity gap, which records what is known to differ
- [[agents]] — the repository's own agent configuration
- [[lat]] — the graph root
