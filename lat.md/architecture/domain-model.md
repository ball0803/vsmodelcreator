# Domain model
The immutable model in `:runtime`: elements, faces, animations, attachment points, texture entries, and the typed ids over them.

## The module
`:runtime` is a leaf module with zero project dependencies, and it has no platform source set at all. Every type lives in `commonMain`, with `commonTest` beside it.

That is stronger than the source-set discipline the other modules follow, and it is deliberate. A module with no `jvmMain` has nowhere for platform code to leak into, so the rule that the model carries no graphics and no global state is enforced by the module's shape rather than by review.

The Java model is the opposite. `Element` is 1,814 lines, `Face` is 855, `AnimFrameElement` is 541, `AttachmentPoint` is 217. All four embed OpenGL draw calls and read application state through the `ModelCreator` and `Project` statics, and `Element` even holds an `org.lwjgl.util.glu.Sphere` field so the rotation-origin marker can be drawn.

Splitting the data from the drawing was the central task of the port, not a mechanical translation. The Java tree was the oracle until the Kotlin tree reached parity and the Java tree was removed.

## The shape of the Java model
The Java model is a mutable graph of six node kinds, held by `Project`.

| Java type | What it is |
|---|---|
| `Element` | a cuboid: position, size, rotation, six faces, and a place in the element tree |
| `Face` | one of the six sides of an element: a texture code, a UV rectangle, and per-face flags |
| `Animation` | a named sequence of key frames, a frame count, and two end-handling policies |
| `AnimationFrame` | one frame of an animation; a key frame holds authored values, a computed frame holds interpolated ones |
| `AnimFrameElement` | one element's contribution to one frame: an offset, a stretch, and a rotation |
| `AttachmentPoint` | a named pivot on an element that other elements can hang from |

`Project` is the container around them: `rootElements`, `Animations`, `TexturesByCode`, `TextureSizes`, `MissingTexturesByCode`, `TextureWidth` and `TextureHeight`, `EntityTextureMode`, `AmbientOcclusion`, `AllAngles`, and the two backdrop shape names `backDropShape` and `mountBackDropShape`.

## The element tree
An element has two parents, and the distinction is the point.

`ParentElement` and `ChildElements` are containment: a child's transform composes onto its parent's. `stepparentName` and `StepChildElements` are a second, looser relation: a step-parent is a named element elsewhere that a child follows without being a descendant of it.

The Java code keeps the step relation twice, as a string on the child, a resolved pointer on the parent, and a private back-pointer on the child. `Element.setStepParent` maintains all three and calls `ModelCreator.DidModify()` only when the relation actually changes. `Element.reloadStepparentRelationShip` re-resolves the whole tree after a load, and `Project.reloadStepparentRelationShips` does the same at the project level.

Two rules in that code are behavioural, and they carry over verbatim.

- A step-parented element is not drawn by its own parent. `Element.draw` returns early when `stepParentElement` is set unless the call came from the step-parent, and `AnimFrameElement.draw` does the same. The step-parent is the only path that reaches the element.
- A step-parent may live in another project. `setStepParent` falls back to `ModelCreator.currentBackdropProject` when the name is not found in the current project, which is how a model attaches to a backdrop model's element. `Project.attachToBackdropProject` and `Project.insertStepChild` do the attaching.

In Kotlin the relation is one field, a nullable step-parent id, and both directions are derived by walking the tree. There is no string-plus-pointer pair to keep in sync.

## Element
`Element` is the cuboid. Its state falls into five groups.

| Group | Fields |
|---|---|
| identity | `name` (default `"Cube1"`), `stepparentName`, `renderInEditor`, `TextColor` |
| placement | `startX`, `startY`, `startZ`, `width` (16), `height` (1), `depth` (1) |
| rotation | `originX`, `originY`, `originZ`, `rotationX`, `rotationY`, `rotationZ`, `rescale` |
| faces | `faces` (six of them), `selectedFace` (-1), `texUStart`, `texVStart`, `autoUnwrap` |
| extras | `shade` (true), `gradientShade` (false), `climateColorMap`, `seasonColorMap`, `renderPass` (-1), `unwrapMode`, `unwrapRotation`, `ZOffset`, `windMode` (-1), `windData`, `DisableRandomDrawOffset` |

Two arrays on the element are renderer state rather than model state, and they move out of it. `rotatedfaces` records the facing each of the six sides ended up pointing at after the accumulated rotation, and `brightnessByFace` records the per-face shade the lighting model computed. Both are recomputed per frame.

`Element.getFaceDimension(side)` is the one place the box's proportions are read. Sides 0 and 2, north and south, are width by height; sides 1 and 3, east and west, are depth by height; sides 4 and 5, up and down, are width by depth.

`Element.updateUV` is the UV entry point. In entity texture mode with `autoUnwrap` set, it delegates to `setUnwrappedCubeUV`, which lays the six faces out as a cross using the `allUvPositions` and `allUvPositionsAlternate` tables. Otherwise it asks each face to update its own UV rectangle.

## Face
A face is one of the six sides of an element, addressed by an element and a side index.

`Face.side` is the facing index, and the two static helpers `Face.getFaceName` and `Face.getFaceSide` pin the mapping in both directions: north 0, east 1, south 2, west 3, up 4, down 5.

| Group | Fields |
|---|---|
| texture | `textureCode`, `textureU`, `textureV`, `textureUEnd` (16), `textureVEnd` (16), `textureBound` |
| flags | `enabled` (true), `autoUV` (true), `snapUV` (true), `cullface`, `Frostable` (true) |
| presentation | `rotation`, `glow`, `reflectiveMode`, `HoveredVertex` (-1), `ProjectType` (`"normal"`) |
| wind | `WindModes`, `WindData`, both `int[]` and both nullable |

The static geometry is the face table. `CubeVertices` holds 72 floats, four corners for each of the six sides in half-extent units. `cubeUVCoords` holds 48 ints, four UV pairs per side. `ColorsByFace` holds the six per-side editor colours. `uvRotations` holds the four quarter-turn permutations that `rotation` selects.

Three pieces of state are renderer concerns, not model state. `openGlName` is a GL display-list name allocated from a counter, and it exists so `Project.selectElementAndFaceByOpenGLName` can map a pick back to a face; in Kotlin the pick is resolved from the mesh instead. `sizeXyz` and `centerVec` are scratch vectors that the draw call recomputes every frame.

`Face.updateUV` is the snapping rule that keeps an element's proportions and its texture rectangle in step. With `snapUV` on, the UV origin is rounded to the pixel grid and the UV extent is derived from the face's own dimension, so resizing an element slightly can fix z-fighting without disturbing the UV map.

## Animations
An animation is three things layered on top of each other.

The authored layer is `keyframes`, an array of `AnimationFrame` whose `IsKeyFrame` is true. Each key frame holds a flat list of `AnimFrameElement` entries, one per animated element.

The computed layer is `allFrames`, rebuilt by `Animation.calculateAllFrames` whenever `framesDirty` is set. It materialises one complete frame tree for every frame in `quantityFrames`, so the renderer can index a frame directly instead of interpolating at draw time.

The policy layer is `quantityFrames` (30 by default), `OnActivityStopped` (`Rewind`), `OnAnimationEnd` (`Repeat`), and `version`.

`AnimationFrame` is the frame itself: a `FrameNumber` and a list of `Elements`. The list is a flat list on a key frame and a tree on a computed frame, which is the distinction the Java comment records. `GetKeyFrameElementFlat` searches the flat form, and `GetAnimFrameElementRec` walks the tree through child and step-child links.

`AnimFrameElement` holds one element's motion in one frame: `offsetX`, `offsetY`, `offsetZ` (0), `stretchX`, `stretchY`, `stretchZ` (1), `rotationX`, `rotationY`, `rotationZ` (0), `originX`, `originY`, `originZ` (0), the three `Set` flags that say which of position, rotation and stretch are authored, and the three `RotShortestDistance` flags that pick the shorter way round a rotation. `AnimatedElement` is the element it animates, and `AnimatedElementName` is that element's name.

The interpolation lives in `Animation.lerpKeyFrameElement`. For each of the three channels it finds the next key frame that sets that channel, then blends across the frames between the two, wrapping past `quantityFrames` when the next key frame is behind the current one. The Kotlin port blends the stretch channel from the stretch fields, where the Java implementation copied the rotation values.

`AnimFrameElement.AttachmentPoints` is declared as a `List<IDrawable>`, but `AttachmentPoint` does not implement `IDrawable`. That wart is resolved in the port rather than reproduced.

## Attachment points
`AttachmentPoint` is a pivot on an element: a `code`, a position (`posX`, `posY`, `posZ`), a rotation (`rotationX`, `rotationY`, `rotationZ`), the owning `ParentElem`, and a `StepChildElements` list of the elements that hang from it.

The transform is applied at the attachment point, not at the element. `Element.draw` translates to the point, applies the point's rotation, translates by `posX - 8`, `posY`, `posZ - 8`, and then draws the point's step children. The `- 8` on X and Z centres the pivot on the block, because the model's origin sits at a block corner.

`AttachmentPoint.clone` copies the code, the position and the rotation, but not `ParentElem` and not the step children. A clone is a fresh pivot that has to be re-attached.

## Textures
`TextureEntry` is one texture in the document: a `code` that faces refer to, a `filePath`, a `projectType` (`"normal"`, `"backdrop"`, `"mountbackdrop"`), the loaded pixels, an editor icon, and the pixel dimensions `Width` and `Height`.

The dimensions are not the file's dimensions. LWJGL resizes every texture to a power of two, so `LwJglFuckeryScaleW` and `LwJglFuckeryScaleH` carry the ratio between the real size and the allocated size, and `VoxelWidthWithLwJglFuckery` and `VoxelHeighthWithLwJglFuckery` convert a voxel count into the texture's own voxel grid. The UV maths in `Face.translateVoxelPosToUvPos` depends on that conversion, so it is a correctness detail rather than a rendering detail.

`TextureEntry` also owns the file watcher. Its constructor registers a `SimpleDirectoryWatchService` on the parent directory for the texture's file name, and the callback queues a `PendingTexture` when the file changes and `ModelCreator.autoreloadTexture` is on.

`PendingTexture` is a queued texture change: a `textureFile`, an optional `entry` to reload in place, a `ProjectType`, three mode flags (`doReplaceAll`, `doReplacedForSelectedElement`, `insertTextureSizeEntry`), an optional `ITextureCallback`, and a `LoadDelay` of three frames by default.

The delay is not a tuning knob. The Java comment records that GIMP's save pattern crashed VSModelCreator when the file was read while it was still being written, so the load is deferred by three frames.

## Enums
The model carries six Java enum types, and five of them survive the port.

| Java type | What it holds | Kotlin |
|---|---|---|
| `BlockFacing` | the six directions | `BlockFacing`, an enum |
| `EnumAxis` | `X`, `Y`, `Z` | `Axis` |
| `EnumEntityActivityStoppedHandling` | `PlayTillEnd`, `Rewind`, `Stop`, `EaseOut` | `EntityActivityStoppedHandling` |
| `EnumEntityAnimationEndHandling` | `Repeat`, `Hold`, `Stop`, `EaseOut` | `EntityAnimationEndHandling` |
| `EnumFonts` | four sizes of the bundled `bebas_neue.otf` | not a model type |
| `EnumNodeType` | `Cube`, `Point` | dropped |

`BlockFacing` is a class in Java with six static instances, not an enum. Each instance carries a display `Name` such as `"North"`, a lowercase `code` such as `"north"`, a one-bit `flag`, an `index` from 0 to 5, an `oppositeIndex`, the `facingVector` that is the plane normal, the `planeCenter`, an `EnumAxis`, and the two derived angles `angleP` and `angleT`.

The index order is north, east, south, west, up, down, and it is load-bearing. `Face.getFaceSide` and `Importer.faceNames` use the same order, and `BlockFacing.ALLFACES` is indexed by it. The flag values are separate from the indices: north 1, east 2, south 4, west 8, up 16, down 32. `HorizontalFlags` is the low four bits and `VerticalFlags` the high two.

`BlockFacing.FromCode` lowercases and matches the code. `BlockFacing.FromVector` picks a facing from a raw axis vector. `BlockFacing.HorizontalFromAngle` maps a camera angle onto `HORIZONTALS_ANGLEORDER`, which is east, north, west, south. `BlockFacing.FromNormal` picks the facing whose normal is closest to a given vector.

The handling enums are written into the document by constant name (`PlayTillEnd`, `Rewind`, `Repeat`, ...), and the Java reader resolves them with `valueOf`. The constant order is kept for parity with the Java declaration and the `index()` helper returns the ordinal, but the document stores names.

`EnumFonts` is not a model type at all. It loads `bebas_neue.otf` from the classpath at four sizes and draws it with Slick's `TrueTypeFont`, so it belongs to the renderer.

`EnumNodeType` has one reference in the whole Java tree, and that reference is its own declaration. It is dead code and does not carry over.

## Helper value types
Nine small Java value types live beside the model, and only three of them survive the port.

| Java type | What it is | Kotlin |
|---|---|---|
| `BooleanParam` | a mutable `Value` field used as an out-parameter | dropped; a return value carries it |
| `IntRef`, in two copies | a mutable `value` field | dropped; dead code |
| `JsonElement`, `JsonFace`, `JsonShape` | hand-rolled JSON holders | dropped; dead code |
| `Sized` | a `W` and an `H` pair | a two-field data class |
| `ParentElemEntry` | an element name and a display name | a pair in the step-parent picker |
| `ClipboardTexture` | a texture code held in the in-app clipboard | a texture code |

`BooleanParam` is how `Project.loadTexture` reports whether a texture is new without changing the method's signature. `PendingTexture.load` reads `isNew.Value` and hands it to the callback. The port returns the flag instead of writing through a parameter.

`Sized` is the one that earns its place. It carries a width and a height in pixels or in voxels, and it is used everywhere the code converts between the two. `Face.getVoxel2PixelScale` returns one, `Face.translateVoxelPosToUvPos` returns one, and `Element.performDefaultUVUnwrapping` uses one to round UV coordinates onto the pixel grid.

`ParentElemEntry` exists for one dialog, `StepparentSelectionDialog`, which lists the candidate step-parents under a display name.

`ClipboardTexture` wraps a single texture code and is what `util.Clipboard` holds in a static slot. `Element.setTexture` takes one, and `FaceTexturePanel` produces one.

## Typed ids
The Java model identifies things by bare string. An element's name is a `String`, and `Project.findElement` searches the tree for a matching name.

In Kotlin each of those strings becomes a distinct type, so a name cannot be passed where an animation name is expected.

| Java field | Kotlin id | Wraps |
|---|---|---|
| `Element.name` | `ElementId` | the element name |
| `Animation.name` | `AnimationId` | the animation name |
| `AttachmentPoint.code` | `AttachmentPointId` | the attachment point code |
| `Face.textureCode` | `TextureCode` | the texture code a face refers to |

A face has no id of its own, because it has none in the Java model either. `Face.side` plus the owning element is the whole identity, so a face is addressed as an element id together with a `BlockFacing`.

## What becomes immutable
Every model type in `:runtime` becomes a data class with `val` fields and no behaviour beyond derivation.

The setters become copies. `Element.setWidth` and `Element.addWidth` mutate in place today. In Kotlin the model has no setters at all: `:edit` produces a new element with the changed field and replaces it in its parent's child list. The parent and child links are therefore stored one way rather than as the Java two-way pair of `ParentElement` and `ChildElements`.

The global state disappears. `ModelCreator.DidModify()` is called from nearly every setter, and `ModelCreator.currentProject` is read from `Element`, `Face`, `AnimFrameElement` and `AttachmentPoint`. In Kotlin the model holds no reference to the application, and the session records that a change happened, because the session is the thing that knows what a change means.

The draw code leaves. `Element.draw`, `Element.drawSelectionExtras`, `Face.renderFace`, `AnimFrameElement.draw` and `AttachmentPoint.draw` move to the renderer, and the model keeps only the data they read.

The renderer-only fields go. `rotatedfaces`, `brightnessByFace`, `openGlName`, `sizeXyz`, `centerVec` and the two `Sphere` fields are recomputed per frame or resolved from the mesh, so they are not model state.

## Related
The layers above the model, and the record of how the model got here.

- [[architecture]] — the layer ladder this model sits at the bottom of
- [[modules]] — the per-module detail and the dependency table
- [[data-flow]] — how bytes reach this model and how it reaches the screen
- [[migration]] — the Java package to Kotlin module map
- [[rendering]] — the mesh builder that reads this model
- [[editor]] — the session that edits it
