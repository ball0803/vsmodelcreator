# Rendering
The 3D viewport: the mesh built from the element tree, the camera, the lighting model, the UV mapping, and the device abstraction that keeps GPU calls out of the model.

## The move
The Java renderer is LWJGL 2, embedded in a Swing frame.

`ModelCreator.initDisplay` calls `Display.setParent(canvas)`, which puts a GL context inside the Swing frame, and `ModelCreator.loop` drives it as a continuous redraw at roughly 60 frames per second. Textures are Slick2D `Texture` objects, text is drawn with Slick's `TrueTypeFont` through `EnumFonts`, and the geometry goes through the fixed-function pipeline: `glBegin` and `glEnd` for every face, `glPushMatrix` for every element, and GL display-list names for picking.

The Kotlin renderer is LWJGL 3.4 on a GL 3.3 core context, rendered offscreen into a hidden GLFW window and composited into Compose as an image. There is no Swing or AWT interop for the viewport.

That is a rewrite rather than a dependency bump, and three things force it.

- The fixed-function pipeline does not exist in a core profile. The matrix stack, the display-list names and the immediate-mode drawing all have to become shaders and vertex buffers.
- A GL context cannot be embedded in a Compose surface. The frame has to be rendered somewhere else and copied in.
- The model cannot call GL. `Element.draw`, `Face.renderFace`, `AnimFrameElement.draw` and `AttachmentPoint.draw` are the Java model's draw code, and they move into the renderer, not into the model.

## The device abstraction
One interface sits between the renderer and the graphics API, and it is the reason `:render` can be reached without LWJGL appearing in the model's signature list.

`RenderDevice` covers meshes, textures, offscreen render targets, drawing, and pixel read-back. A backend is one implementation of it, and the desktop GL 3.3 core backend is the only one today. The interface creates and destroys meshes, textures, and targets, draws a `RenderScene` into a `RenderTarget`, and reads the target back as a top-left-origin `RenderFrame`.

The handles the device returns are memberless interfaces: `GpuTexture`, `GpuMesh`, `RenderTarget`. A backend's handle is opaque to everything above it, so the renderer never holds a GL name. `ViewportRenderer` implements the Compose-facing `FrameProducer`, caching uploaded meshes, textures, and the target across frames and letting the UI copy `RenderFrame.rgba` into a Compose bitmap.

The model makes no GL calls at all. That is the property the port exists to establish, and the device abstraction is how it is kept: the renderer asks the device to draw a mesh, and the device is the only code that knows what a GL call looks like.

## The GL context platform
GLFW is initialized on X11 whenever a display exists and the GLFW build supports X11, falling back to GLFW's own platform choice.

Left to itself, GLFW follows `XDG_SESSION_TYPE` to its Wayland backend, whose only context API is EGL; NVIDIA's driver fails EGL context creation in an LWJGL process, which produced the blank viewport with "no OpenGL context could be created". The editor window is an X11 client through AWT (XWayland on a Wayland session), so the context joins that same display server through `preferredGlfwPlatform`. The `-Dvsmc.glfwPlatform=x11|wayland|auto` property overrides the choice for diagnostics, an explicit override is not retried, and an X11 initialization failure falls back to GLFW's own choice. GLFW initializes once per process and its window calls are serialized under one lock; the hidden window is destroyed on close without terminating GLFW.

The renderer runs on a dedicated daemon render thread owned by `RenderThreadService`. The Compose/AWT thread builds immutable `ViewportScene` values and submits them, replacing any pending normal request so rapid recompositions and playback coalesce to the latest scene. The frame producer is created, rendered through, and closed only on the render thread, keeping GLFW and OpenGL context changes away from Skia's own current context on the UI thread. Synchronous `grabFrame` snapshot requests cross the same thread boundary and wait for a bounded timeout, returning null when the renderer is busy, closed, or unavailable.

## The mesh
The mesh is built from the element and face tree, and the Java draw recursion already says how.

`Element.draw` pushes the matrix, applies the element's transform, translates to the rotation origin, rotates, translates back, translates to the element's start position, and then loops over the six facings. For each facing it computes the rotated facing vector, looks the face up by index, skips it when the face is disabled, computes the brightness, sets the colour, and calls `Face.renderFace`.

`Face.renderFace` is the triangle builder. It takes four corners for the facing from the static `CubeVertices` table, offsets them by the element's half-extents, and emits two triangles from the index pattern `{0, 1, 2, 0, 2, 3}`. The UV for each corner is the face's UV origin plus the face's UV extent times the corresponding pair from `cubeUVCoords`, permuted by the face's `rotation`.

So the mesh is two triangles per enabled face, six triangles for a full cube, and `Element.countTriangles` counts exactly that over the element and its children.

The transform composition in the Java code is the part that has to be reproduced exactly.

```
apply the parent matrix
translate(originX, originY, originZ)
rotate(rotationX, rotationY, rotationZ)
translate(-originX, -originY, -originZ)
translate(startX, startY, startZ)
```

`Element.rotateAxis` issues the three rotations in X, Y, Z order, and `AnimFrameElement.draw` reorders them when the animation's `version` is zero, because the old and new transform orders are both still in the wild and the version selects between them.

Children are drawn with the accumulated matrix, and step children are drawn with the step-parent's matrix instead. An element that has a step-parent is skipped entirely when the draw did not come from that step-parent, which is what keeps a step-parented element from being drawn twice.

In Kotlin the recursion becomes `ModelMeshBuilder` in `:render`, which produces a neutral `ModelMesh` with positions, normals, UVs, per-face colors, brightness, glow flags, and overlay lines, and hands it to the device. The builder is the only place that walks the element tree for drawing, and it is the only place that knows the vertex layout. A step child is skipped under its tree parent and drawn once from its step-parent's transform; attachment points rotate and offset their step children by `posX - 8`, `posY`, `posZ - 8`.

## The camera
`Camera` is a plain position and rotation with a perspective projection.

Its initial state is the origin, twenty units back on Z, pitched thirty degrees down, with no yaw or roll. The projection is set once by `initProjection`, and the view is applied by `useView`, which translates and then rotates about X, Y and Z in that order.

`ModelRenderer.Render` sets the projection itself at the start of every frame: a sixty-degree field of view, an aspect ratio of the viewport width minus the left sidebar over the viewport height, a near plane of 0.3 and a far plane of 1000. `ModelCreator.loop` builds the `Camera` with the same sixty degrees, the display's own aspect, and the same near and far planes.

Movement is two operations. `move` slides the camera along the yaw direction, computing the offset from the yaw angle so that movement follows the view. `rotateX` and `rotateY` accumulate the pitch and the yaw modulo 360.

The camera is UI state, not model state, and it belongs to the render module. The Kotlin port adds `Camera.project` for world-to-pixel projection (returning null behind the camera), multiplicative `zoomByWheelSteps` and percentage-based `zoomByKeyStep` (a deliberate departure from the Java keyboard step), `CameraSnapshot`/`snapshot`/`restore` for navigation drag cancellation, `orbitByDrag`, `panByDrag`, `zoomByDrag`, `dollyByDrag` with its wider clamp, `rollBySteps`, pure `zoomRegionAdjustment`/`applyZoomRegion` box-zoom math, and `orientationGizmoHandles`/`orientationGizmoHit`/`snapToAxisView` for the 3D-projected orientation indicator. There is no orthographic projection mode in this editor, so dolly zoom stays multiplicative perspective only. `reset` backs the viewport Reset View action.

## The lighting model
The lighting is a single clamped dot product per face, and it is computed on the CPU.

`Element.recalculateBrightnessValues` walks the six facings. When the element's `shade` flag is set it takes `getFaceBrightness` for each facing, and otherwise every face gets a brightness of one.

`Element.getFaceBrightness` transforms the facing's normal by the element's matrix, then computes the brightness from a fixed light direction of one, one, one:

```
minNormalShade = 0.55
brightness = min(1, max(minNormalShade, 0.5 + 0.5 * lightDirection.dot(transformedNormal)))
```

The clamp at 0.55 is not arbitrary. The Java comment names its origin: it is the minimum normal shade in `chunkopaque.fsh`, line 57, the shader the Vintage Story engine renders blocks with. A face never goes fully black in the editor because it never goes fully black in the game.

The brightness reaches the frame in two different ways. `Element.draw` multiplies the per-face editor colour from `Face.ColorsByFace` by the brightness, which is what gives the untextured cube its shaded sides. `Face.renderFace` then overrides the colour with a flat grey of the brightness when a texture is bound, so a textured face is shaded as a greyscale multiply of the texture.

`ModelCreator.showShade` turns the whole thing off, and `Element.DefaultBlockSideBrightness` and `DefaultBlockSideBrightnessByFacing` hold the older, fixed per-side values that the face colour panel still reads.

## UV mapping
UVs are stored in voxels, not in normalised texture coordinates, and the conversion happens at draw time.

A face stores a UV origin (`textureU`, `textureV`) and a UV extent (`textureUEnd`, `textureVEnd`). `Face.translateVoxelPosToUvPos` divides both by the texture's voxel width and height to get the normalised coordinates that go into `glTexCoord2d`.

The voxel size of a texture is not the project's texture size. `TextureEntry.VoxelWidthWithLwJglFuckery` divides the project's texture size by the ratio between the file's real pixel size and the size LWJGL allocated, because LWJGL resizes every texture to a power of two. The per-texture override in `project.TextureSizes` wins over that, and the `actualPosition` flag selects between the two. The GL 3.3 renderer uploads the real pixel dimensions, so `ModelMeshBuilder` divides by the project or override voxel grid directly; the effective pixel coordinate is unchanged.

`Face.getVoxel2PixelScale` is the inverse conversion and returns a `Sized` pair. It is what lets the code round UV coordinates onto the pixel grid.

`Face.updateUV` is the snapping rule. With `snapUV` on, the UV origin is rounded onto the pixel grid and the UV extent is derived from the face's own dimension, so an element can be resized slightly to fix z-fighting without disturbing its UV map. When the face's `rotation` is 1 or 3 the width and height are swapped, because a quarter turn rotates the rectangle.

The rotation itself selects a permutation. `uvRotations` holds the four quarter-turn index permutations, and `cubeUVCoords` holds the four UV pairs per facing. The vertex loop combines them: the corner's UV is the UV origin plus the extent times the rotated pair.

The unwrapping is separate from the mapping. `Element.setUnwrappedCubeUV` lays the six faces out as a cross in the texture, using the `allUvPositions` table for the normal unwrap and `allUvPositionsAlternate` for the alternate one, with the faces' rotations adjusted to match. `Element.performDefaultUVUnwrapping` is the simpler layout, which places the top and bottom faces and then the four sides in a row.

## The face and task structure
A face in the Java model is one side of an element: a texture code, a UV rectangle, flags, and the per-side presentation values.

It also carries three things that belong to the renderer rather than to the model, and they move out of it in the port: the GL display-list name used for picking, and the two scratch vectors the draw call recomputes every frame. Picking is now a world-space ray against the mesh faces, with a slab bounding-box test in `Picking`, and the camera supplies the ray through `screenPointRay`.

`RenderFaceTask` is a pair of a face and its element, and it lives in the model package in the Java tree. It is used in exactly one place, `LeftUVSidebar`, which keeps two stacks of them.

The stacks solve a drawing-order problem in the UV sidebar. The sidebar draws every face that uses the current texture, but the selected element's faces and the faces of the element being dragged have to be drawn last, so their highlight is never covered. `drawElementList` pushes each deferred face onto a stack instead of drawing it, and the caller pops the stack and draws the entries after the main pass. A second stack holds the selected face, which is drawn above everything else.

So `RenderFaceTask` is a deferred-draw record for a UI panel, not a render job. In the port it becomes a small value type in the UI module, and the model package stops carrying UI bookkeeping.

## The viewport furniture
The viewport is more than the model, and the Java renderer draws five things that have to survive the port.

The perspective grid is a multi-block, three-tier ground grid on the XZ plane at Y zero, using the model convention of sixteen units per block. It extends sixteen blocks each side of the origin, plus or minus 256 units. Block boundaries at multiples of sixteen use the brightest neutral steel tier at width four, block centers at eight plus multiples of sixteen use a warm accent tier at width three, and unit subdivisions inside each block form a visible gray tier at width one while skipping lines that coincide with centers. The grid is built by `ViewportGrid` in `:render`, with tunable extent, subdivision count, and units-per-block parameters, and `ViewportFurniture.perspectiveGrid` delegates to it. Colored world axis lines through the origin overlay the central grid lines: red X along Z zero, blue Z along X zero, and green Y rising one block vertically at the origin. The treadmill grid is a field of seventeen by seventeen single-block grids that scrolls sideways, advanced by an accumulator of one sixtieth of `ModelCreator.TreadMillSpeed` per frame.

The compass is drawn in screen space in the lower right corner and rotates against the camera's yaw, so it always points north on screen. It uses `EnumFonts.BEBAS_NEUE_20` for the four letters and plain triangles for the four arrowheads.

The left pane is separated from the viewport by a two-pixel line, and the left sidebar draws itself into the same GL surface. The sidebar is a separate surface in the Kotlin port, because the sidebar's own content is Compose.

Two labels float in the scene. "VS Model Creator" is drawn at the far edge of the grid, and "Entity front" is drawn next to it in entity texture mode, both with `EnumFonts.BEBAS_NEUE_50` and a grey colour.

The drop targets are three translucent horizontal bands across the top third of the viewport, for the only-load, apply-selected, and apply-all intents. They are drawn when a drag is in progress, and the band under the mouse uses the emphasis fill. The Kotlin renderer draws only the palette-driven fills; the localized label strips, the selected element and face chip, the zoom readout, and the transient wind, treadmill, or frame badge are Compose overlays above the composited frame, so they never enter the render geometry and pointer input falls through to the viewport.

All viewport furniture and selection-extra colors come from a neutral `ViewportPalette` in `:render`, with bundled light and dark Java-parity defaults. The UI maps the active `EditorUiColors` theme tokens (`viewportGridBackground`, `viewportGridLineMajor`, `viewportGridLineMinor`, `guideLine`, `dropZoneFill`, `dropZoneEmphasis`, and the viewport badge and marquee tokens) onto that palette, deriving the distinct block boundary, warm center accent, and visible subdivision tiers from the theme and text tokens, and maps the settings-backed `ViewportOverlayColors` overlay palette onto the selection and hover roles. The device clear color is the palette's `gridBackground`, so the canvas background has no seam when no grid is shown.

The font is the one asset the renderer owns. `EnumFonts` loads `bebas_neue.otf` from the classpath at four sizes, and the Kotlin renderer rasterises it into a texture atlas rather than keeping a Slick font object.

## Related
The model the mesh is built from, the layer that owns the device, and the target that presents the frame.

- [[domain-model]] — the elements and faces the mesh is built from
- [[architecture]] — the layer ladder the renderer sits in
- [[modules]] — why `:render` may not touch the document format
- [[data-flow]] — how the model reaches the screen
- [[entrypoints]] — the offscreen context the desktop target creates
- [[ui-shell]] — the Compose shell the frame is composited into
