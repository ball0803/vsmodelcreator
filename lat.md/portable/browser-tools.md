# Desktop tooling
The protocol for driving the application under test and inspecting its state. VSModelCreator is a desktop application, not a web application, so none of this is about a DOM.

## What the application is
The editor is a Compose desktop application whose viewport is a GPU surface: the frame is rendered offscreen through a hidden GLFW context and copied into a Compose image.

That shape decides the tooling. The window has no DOM, so a browser tool has nothing to read, and the viewport is not a widget that can be photographed from the operating system and asserted on, because what is on screen is a copied frame rather than the surface itself.

## Two surfaces, two ways to look at them
The interface and the viewport are verified separately, because they fail separately.

| Surface | How it is observed |
|---|---|
| The Compose interface | The desktop automation tool: an accessibility-tree snapshot of the window, then interaction through the elements the snapshot names. |
| The viewport | The render module's own path: a frame rendered through the device abstraction and read back, asserted as pixels in a test. |

A UI interaction that must be observed goes through the accessibility tree, because that tree is the application's real state and it survives a re-layout. A pixel check that must be observed goes through the renderer, because the pixels that reach the screen are the pixels the renderer produced.

## Picking the tool
One tool per surface, chosen once at the start of a task and not reconsidered per call.

- The desktop automation tool is the default for anything about the window: the panels, the dialogs, the menus, the tree, the text fields.
- The user asking to watch the application changes the session to a visible window, so the interaction can be taken over by hand.
- A tool the requester names wins over the default.
- When the desktop tool cannot drive a flow and no other route exists, the flow is reported as not verified rather than asserted from a reading of the code.

## The rules

How the application under test is driven, and what counts as evidence that a step did what it was asked to do.

- Snapshot before acting. An element reference is valid only for the state it was captured in, and a re-render invalidates it.
- Read the state out of the accessibility tree rather than out of a screenshot, because a screenshot is a picture of the state and not the state.
- Never drive two sessions against the same window. The second session sees a window the first one owns.
- Assert on the application's own state, not on the fact that a click was dispatched. A dispatched click that changes nothing is a failure, and only the state shows it.
- When a flow cannot be driven, say so and name what was checked instead. A skipped interaction is reported as skipped.
- Screenshots are for the person reading the result, not for the assertions. An image that is shown is a deliverable, and the claim it supports still needs a check behind it.

## Related
The portable layer this protocol belongs to, and the verification it feeds.

- [[portable]] — the portable layer this protocol belongs to
- [[verification]] — the commands that prove a change is done
- [[tool-errors]] — what to do when a tool call fails
