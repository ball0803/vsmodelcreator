# UI shell

The Compose shell over the kit design system: a kit menu bar, workspace tabs, a recursive area compositor, status bar, command palette, and in-shell modal overlays.

## The workspace compositor

A workspace is a named tab holding an independent area tree; areas split, dock, join, switch spaces, and persist in settings.

The layout core in `ui.workspace` defines the serializable tree: a `Workspace` carries a stable id, an optional user-set name, and an `AreaNode` root that is either a `LeafArea` (stable area id plus `SpaceKind`) or a `SplitNode` (horizontal or vertical, with a first-child ratio). `defaultLayout()` seeds three built-in workspaces with locale-free ids `modelling`, `texturing`, and `animation`, each with its own area arrangement; the modelling workspace keeps the classic left keyframes and UV column, centre viewport, and right element column. `reduce` applies structural `AreaCommand`s (split, close, switch space, join direct-sibling leaves, dock to a workspace edge), refusing to close the last leaf.

The shell renders the active workspace through `AreaTree`. A `SplitNode` becomes a weighted `Row` or `Column` with a draggable `Splitter`; a drag accumulates in a `SplitterDragSession` and rewrites the split subtree through `dragSplitBoundary`, resizing only the two panels adjacent to the divider while clamping against the minimum panel size and `MIN_RATIO`. Each leaf is keyed by its stable area id so its composition state survives splits and reorders. An `AreaLeaf` has a 28 dp header-colored strip carrying a `DropdownChip` space switcher that lists every `SpaceKind` with localized titles, plus split left/right, split top/bottom, and close icon buttons. A right-click context menu on the leaf offers the same split/close actions and a Change Space submenu.

`WorkspaceSpaceContent` maps each `SpaceKind` to its panel: viewport to `ViewportSurface`, element tree to `ElementTreePanel`, element and face inspectors to `ElementPanel` and `FacePanel` in a shared scroll host, keyframes to `LeftKeyFramesPanel`, keyframe channels to `RightKeyFramesPanel`, attachment points to `AttachmentPointsPanel`, UV editor to `LeftUVSidebar`, and textures to `TextureDialog`, which is plain section content suitable for docking without dialog chrome.

Each leaf has four corner drag handles driven by the shell-level `AreaDragController`. Dragging inside the source past the arm distance splits it with the dominant axis locked; dragging onto a direct sibling leaf joins the pair; dragging onto any other leaf docks the source to that leaf's nearest edge zone (top, bottom, left, or right) at a ratio keeping the source's current size. `AreaDragOverlay` paints the join, dock, or split preview above the tree as a visual-only layer. Escape cancels an in-flight corner drag or splitter drag through the shell's root key ladder before the other Escape branches run.

## Workspace tabs and persistence

The tab strip under the menu bar shows one tab per workspace plus a new-workspace button, with inline rename, context actions, reorder, and settings-backed persistence.

Built-in titles resolve from `UiStrings` and user-set names show verbatim. Clicking selects; double-clicking or the tab context menu opens an `InlineRenameField`; the context menu also duplicates, deletes (disabled on the last workspace), and resets the workspace to its default layout. Drag-to-reorder uses hold-to-arm math with slide previews and parks its Escape cancel on the row-drag seam. All mutations flow through `WorkspaceLayoutController`, whose `structuralEditCount` drives the shell's focus reclaim effect.

The controller is held by `AppState` (`workspaceLayoutController`) and built from `loadLayout(settingsStore)` at startup; missing or corrupt text seeds `defaultLayout()` and writes it back. Layout changes persist under the `workspaceLayout` settings key as compact JSON via `LayoutSavePacer` and `settingsStore.setWorkspaceLayout`: a 400 ms debounced `snapshotFlow` writes structural edits, while an in-flight splitter drag holds writes and the release commits the latest layout once.

The root is wrapped in `ProvideAppLocale` and `EditorTheme`, which resolves the dark or light palette from the dark-mode setting and paints the window background. The shell root is a focusable `Box` carrying the single preview key handler; it provides the menu-bar, inline-edit, scrub-cancel, row-drag, splitter-drag-cancel, and area-drag controllers, then composes the kit `Surface`, the menu bar, the workspace tabs, the area host, and the status bar. The old three-column layout and its persisted sidebar width are replaced by the area tree; `SplitPane` remains compiled but unused.

The viewport space is not an ordinary widget. It is a GPU surface rendered offscreen through a hidden context and copied into a Compose image, because the desktop has to present a frame without Swing or AWT interop.

## The left column

In the seeded modelling workspace two panels sit to the left of the viewport as stacked areas: the keyframe panel and the UV editor.

The keyframe panel carries the animation controls. It holds a list of the project's animations and a list of the mount backdrop's animations, a button that adds or removes an animation, the duration field, the frame slider and the current frame label, a transport row with play, previous frame and next frame, the table of keyframes, a row that deletes, duplicates and shifts a keyframe, and the treadmill toggle with its speed field.

The UV editor draws the texture and the UV rectangle of every element, and lets a rectangle be dragged or resized. Dragging moves it. Resizing turns off the automatic UV for that face, because a rectangle the user placed is no longer one the editor computes.

Neither was an ordinary widget in the Java implementation. The keyframe panel was added to the window and then hidden, and never made visible again. The UV editor was drawn inside the OpenGL context by the renderer, as an overlay on the left edge of the canvas, with its own mouse handling and a drag handle on its right edge.

## The middle column

The seeded workspaces put the viewport in the middle area; it shows the model, the grid, the compass, and the drop target that appears while a file is dragged in.

Its render palette follows the active editor theme tokens and the viewport overlay palette, and a pointer-transparent HUD draws the selected element and face chip, the zoom badge, and the transient wind, treadmill, or current-frame badge over the frame. The drop target labels are passed to a Compose overlay so the render layer stays free of localized text.

The camera is the Java implementation's own class: a position, a rotation on each axis, a field of view, an aspect ratio, and near and far planes. Navigation follows a Blender-style layout: middle-mouse drag orbits, Shift+middle-mouse or Space+left-mouse (or the Hand tool, toggled from the top-right button, H, or the rail) pans, Ctrl+middle-mouse drag zooms vertically, Shift+Ctrl+middle-mouse drag dollies past the normal near/far clamp into a wider near*0.01 to far*10 range, Shift+Numpad4/Numpad6 rolls in fifteen-degree steps, and the wheel zooms multiplicatively at 0.80 per notch while plus/minus and Numpad plus/minus zoom by fifteen percent per press. Every navigation drag captures a camera snapshot so right-click (and Escape) cancels and restores the starting camera. Shift+B arms zoom-region mode, showing a crosshair and HUD hint; left-mouse drag draws a selection-chrome marquee that fits the boxed region to the viewport and pans its center, while middle-mouse drag applies the inverse zoom-out, with Escape or right-click cancelling.

The top-right orientation indicator is a true 3D-projected widget: the six world axis ends are projected through the camera view rotation, depth-sorted so near handles draw over far ones, drawn as colored positive balls and darker outlined negative rings with labels, and hover-highlighted. Dragging it orbits the camera with the same snapshot cancellation, while clicking an axis handle snaps the camera to that positive or negative axis view. It stays above the frame without taking pointer input outside its bounds.

Left-mouse drag never moves the camera; in the Select tool it draws a marquee rectangle using the theme selection chrome and on release selects elements whose projected bounding-box center is inside the box or whose projected bounds intersect it, ordered nearest/topmost first as the active element. Shift adds to the existing selection; Alt removes; Ctrl removes only when no element was grabbed (a Ctrl press on an element keeps the Java face move gesture); Escape or right-click cancels the marquee. A click without drag selects the element and face under the pointer and clears selection on empty space. Ctrl+right-drag keeps the Java face resize gesture, while a plain right click opens the viewport context menu with tool, element, grid, texture, and reset-view actions. Multi-selection is stored in the session and exposed to the tree and selection APIs, but the `:edit` transform-gesture API is single-element, so transform tools still act on the active element only until that API accepts a multi-element set.

A Blender-style vertical tool rail at the lower left switches between Select (V or W), Move (G), Rotate (R), Scale (S), and Hand (H). Move, Rotate, and Scale show a Compose gizmo over the frame at the selected element's world rotation origin, walking parent, step-parent, and attachment transforms through `ModelMeshBuilder.worldFrameOf`. The gizmo uses red X, green Y, and blue Z axis colors with screen-space hit testing, and transforms recompute from a frozen gesture baseline so cancel restores the exact starting document. During a modal transform, X/Y/Z toggles a world-axis constraint with a dashed guide line and HUD chip, Shift applies one-tenth precision, Ctrl snaps moves and scale changes to half units and rotations to fifteen degrees, left-click or Enter confirms one undo step, and Escape or right-click cancels without a history entry. Labels for the tools, context menu, navigation footer, and HUD live in `ViewportToolStrings` pending merge into `UiStrings`; numeric transform entry is not implemented.

The renderer is where the Java implementation's model stopped being data. The element classes carried their own draw code, so drawing a model meant calling into the model. In the port the renderer reads the model and never the other way round.

## The right column

The seeded modelling right column holds the element tree and the property inspector spaces; any area can be switched to any space through its header.

The tree is a compact Blender/Krita-style layer outliner over the document's `treeProjection()`: root group layers appear first, then ungrouped root elements, with nested groups and element children following their parent. Rows are 22 dp with disclosure chevrons, folder icons for groups, cube icons for elements, a trailing visibility eye, indentation guides, dimming for hidden rows, row hover/stripe washes, a full-width selection background, and a distinct accent outline on the active row. Group rows get an ancestor tint when a selected element lives inside them.

Click selection follows the standard outliner gestures over the visible element rows: plain click replaces the selection, Ctrl/Cmd click toggles membership, and Shift click selects the contiguous visible range. Clicking a group row directly selects that group layer and clears element selection, so group actions and Delete target the group. Element rows resolve their colour through the colour configuration with ancestor inheritance and a deterministic fallback; rows hidden by `renderInEditor` or a hidden ancestor group dim.

The compact header toolbar offers New Group, New Cube, Duplicate, Delete, Expand All, Collapse All, and a layer filter that keeps matching rows with their ancestors and forces collapsed branches open while filtering. Group rows support inline rename (double click, F2 or Enter), visibility toggling, nesting, ungrouping, deletion with contents, and New Group/New Cube Inside through the context menu. Element rows keep their add, duplicate, remove, rename, and Group Selected context actions.

Drag and drop reorders and reparents elements as before, including `repositionWhenReparented`, and also targets groups: dropping onto a group moves an element or nested group into it, before/after a group reorders siblings, dragging a group over an element places it at that position, and the root drop zone ungroups elements or moves groups to the root. Cycles are refused. Group fold state persists in `ElementGroup.collapsed`; element fold state remains in `editor.collapsedPaths`. Keyboard navigation moves the active row among visible rows, Left/Right collapses, expands, or walks to the parent, Enter/F2 renames, Delete removes the selected group or selected elements, Ctrl+G groups selected elements, and Ctrl+Shift+G ungroups the selected group.

Below that is a tabbed pane with four tabs.

| Tab | What it holds |
|---|---|
| Cube | The element's size, position, rotation origin, rotation and properties. |
| Face | The selected face's UV, texture and properties. |
| Keyframe | The keyframe channels for the selected element. |
| P | The element's attachment points. |

## The panel inventory

Every panel the Java implementation had, by what it was for.

| Panel | What it holds |
|---|---|
| `ElementPanel` | The cube tab: size, position, origin, rotation, properties. |
| `ElementSizePanel` | The width, height and depth. |
| `ElementPositionPanel` | The start corner of the box. |
| `ElementRotationOriginPanel` | The pivot the element rotates around. |
| `ElementRotationPanel` | The rotation on each axis. |
| `ElementPropertiesPanel` | The shade flag, the climate and season colour maps, the render pass, the depth offset and the step parent. |
| `FacePanel` | The face tab: the side selector, the UVs, the texture and the properties. |
| `ElementUVPanel` | The element's own UV origin, shown in entity texturing mode. |
| `FaceUVPanel` | The UV rectangle of the selected face. |
| `FaceTexturePanel` | The texture assigned to the selected face. |
| `FacePropertiesPanel` | The glow, the frost flag, the wind mode and the reflectivity. |
| `RightKeyFramesPanel` | The keyframe tab: the position, rotation and stretch channels. |
| `ElementKeyFrameOffsetPanel` | The per-frame offset of the selected element. |
| `ElementKeyFrameRotationPanel` | The per-frame rotation of the selected element. |
| `AttachmentPointsPanel` | The attachment point list and the add and remove buttons. |
| `AttachmentPointPosPanel` | The position of the selected marker. |
| `AttachmentPointRotPanel` | The rotation of the selected marker. |
| `LeftKeyFramesPanel` | The animation list, the transport and the keyframe table. |
| `LeftUVSidebar` | The UV editor overlay. |
| `ElementTree` | The element tree and its drag and drop. |
| `TreeTransferHandler` | The drag and drop itself. |
| `ElementTreeCellRenderer` | How a row of the tree is drawn. |
| `ModelRenderer` | The viewport. |

The Java implementation also had a set of modal dialogs: a controls reference, a credits window, an element tree height dialog, a frame selection dialog, a resize dialog, a step-parent selection dialog, a texture size dialog, a texture chooser and an animation selector.

## The menu bar

Seven menus, in the order they appear, rendered by a thin shell adapter over the kit in-window `MenuBar` and `MenuItem` model.

**File** holds New, Open, Import, Save, Save as, the three base path settings for textures, shapes and colours, and Exit.

**Edit** holds Undo, Redo, Add cube, Add face, the checkbox that keeps a reparented element in place, and Settings.

**View** holds the checkboxes for the grid, the element names in the UV editor, the element shade, the textures, the transparency and the dark mode, then the element tree height, the wind preview mode, and the Command Palette.

**Project** holds the checkboxes for unlocking the angles, the entity texturing mode, the round UV mode, the Saraty mode and saving disabled faces, then the autoreload and reload-textures actions, then the backdrop and mount backdrop pairs.

**Tools** holds Resize Element, the Randomize Texture submenu, Delete unused textures, Generate Snow Layer, Unwrap all UVs, Reload Color Config, Reduce decimals, the Rotate 90 degrees submenu, the Auto-Guess Wind mode submenu, the triangle count and the automatic animation codes.

**Export** holds the UV map export, the screenshot to disk, the Imgur link, and the GIF and PNG animation exports.

**Controls & Credits** holds the controls reference and the credits.

One of those entries was dead in the Java implementation. "Unwrap all UVs" was created and added to the menu, but no action listener was ever attached to it.

## The command palette

An in-shell overlay card with an autofocusing search field and a ranked list of menu action leaves.

Each row carries its section, label, and keymap chord. The pure ranking orders label prefix before word start before label substring before command-id substring, breaking ties alphabetically. Up and Down wrap the highlight, Enter invokes, and Escape or a scrim click dismisses. The `ui.palette.open` command is bound to Ctrl+Shift+P and dispatched through the shared registry and keymap.

## The status bar

A 24 dp header-colored strip with a hairline divider under the workspace.

Its left zone shows the transient status message or a context hint, the middle zone carries an optional progress bar, and the right zone shows the selected element and face, element and triangle totals, and the current animation frame. A status notice clears itself after four seconds while preserving the error flag.

## Overlay dialogs and settings

Dialogs are in-shell modal overlays composed over the whole shell rather than native Compose dialog windows.

`DialogSurface` draws a scrim and a centered kit `Surface` card with header, close button, scrollable body, and action row, while `DialogHost` renders the active `UiDialog` in the root overlay layer. The Settings window is itself an overlay with a category rail (Interface, Paths, Input, Imgur) and auto-saving controls bound to the typed settings store and editor toggles.

## The modal key ladder

The root preview key handler runs before the app keymap in a fixed modal precedence order.

An in-flight splitter or area corner drag cancels first, an open menu closes on Escape, the palette owns Escape and yields other keys to its search field, a dialog owns Escape and blocks shortcuts behind it, an in-flight scrub or inline edit cancels, and an in-flight row drag or tab reorder cancels before the app keymap dispatch.

## The shortcuts

The Swing menu bar set its own accelerators, and the application subscribed a second set of bindings through the input manager.

The menu accelerators were Ctrl+N, Ctrl+O, Ctrl+S, Ctrl+R, Ctrl+Z, Ctrl+Y, Ctrl+T and Ctrl+B. The application's own bindings were Ctrl+Z, Ctrl+Y, Ctrl+S, Ctrl+R, Ctrl+T and Ctrl+B, plus the six movement keys: PageUp, the four arrows and PageDown.

The two sets overlapped and were not the same thing. The port keeps one set, in the keymap beside the command registry, and every surface reads it. The port adds Ctrl+Shift+P for the command palette while leaving the Java shortcuts unchanged. See [[commands]].

The controls reference also documented the mouse and modifier gestures: shift for fine steps, control for pixel-exact UV steps, control plus click to select a single cube, and shift plus a toggle to apply it to every face.

## Every string is externalized

The chrome is localized. Every label, tooltip, menu title and error message in the interface comes from a resource rather than from a literal in the code.

The document's own field names are not localized, because they are the game's contract rather than the interface's. A face is called a face in the file and may be called anything in the window.

The Java implementation had neither. Every label was a literal in the Swing code, and the dialogs built their HTML by string concatenation.

## Where to go next

The commands the shell dispatches, the session it edits, and the rules that keep the interface honest.

- [[commands]] — the registry the menus, the buttons and the shortcuts share
- [[session]] — the state behind the panels
- [[editor]] — the editing session in the module map
- [[lint-rules]] — the import boundary that keeps Swing, JavaFX, SWT and ImGui out
