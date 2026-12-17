# File formats

The document format and the texture format, field by field, as the Java implementation read and wrote them.

## The document file

| Property | Value |
|---|---|
| Extension | `.json` |
| Media type | `application/json` |
| Encoding | Text, written with the platform default charset |
| Root | A JSON object |
| Indentation | One tab per level |

The Save As dialog appends `.json` to a name that lacks it, and the Open dialog filters on `JSON (.json)`. Nothing else in the app accepts a different extension.

One class reads the format and one class writes it. Neither validates the whole document before acting on it, so an unknown key is skipped rather than rejected, and a malformed document fails at the point the offending key is read.

## The root object

The root object carries the editor settings, the texture tables, the element tree and the animations.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `editor` | object | yes | Editor-scoped settings that travel with the model. |
| `textureWidth` | number | yes | The default texture width in model units. |
| `textureHeight` | number | yes | The default texture height in model units. |
| `textureSizes` | object | yes | Per-texture overrides of that default. |
| `textures` | object | yes | The texture code to sub-path map. |
| `elements` | array | yes | The root elements of the model. |
| `animations` | array | when non-empty | The animation list. |
| `ambientocclusion` | boolean | no | Read by the importer, never written by the exporter. |

The exporter writes the keys in this order, which makes two saves of the same model produce the same text.

## The editor block

The `editor` object holds the settings that describe how the model should be edited rather than how it should be drawn.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `backDropShape` | string | yes | Sub-path of the backdrop shape document. |
| `collapsedPaths` | string | yes | Which nodes of the element tree are folded. |
| `allAngles` | boolean | yes | Unlocks single-degree angle stepping. |
| `entityTextureMode` | boolean | yes | Single-texture entity unwrapping. |
| `singleTexture` | boolean | no | Deprecated alias for `entityTextureMode`. |
| `mountBackDropShape` | string | no | Sub-path of the mount backdrop document. Never written. |
| `groups` | array | when non-empty | Optional persistent outliner group layers. |

The two shape keys resolve against the `shapePath` preference, the same way texture paths resolve against `texturePath`.

### The optional groups extension

`editor.groups` stores the outliner's layer tree as a flat array of group objects; nesting is expressed by `group` child references inside the same array, matching the element references by element name.

| Group key | Type | Meaning |
|---|---|---|
| `id` | string | Stable group identifier referenced by nested `group` children. |
| `name` | string | User-visible group name. |
| `visible` | boolean | Whether the group and its contents render in the editor. |
| `collapsed` | boolean | Whether the group is collapsed in the outliner. |
| `children` | array | Ordered child references, each either `{"element": "Name"}` or `{"group": "group-id"}`. |

The key is omitted when the document has no groups, so existing documents without the extension round trip unchanged. `DocumentInteropAdapter` maps `DocumentGroup`/`DocumentGroupChild` to the editor's `ElementGroup`/`GroupChild` model in both directions, including across merge/import and save/load round trips.

## The texture map

The `textures` object maps a texture code to the sub-path of the file that holds the artwork.

```json
"textures": {
  "skin": "entity/player/skin",
  "hat": "entity/player/hat"
}
```

The key is the code. The value is a path relative to the texture base directory, without the `.png` extension. The exporter sorts the map by sub-path, so the order of the file does not depend on the order the textures happened to be loaded in.

A value beginning with `#` names another code rather than a path. The importer copies the named entry into its internal code map for it, but the loader still tries to open a file named after the `#` value, so an aliased entry ends up in the missing-texture list rather than loading.

## The texture size map

The `textureSizes` object gives the pixel size of a texture in model units, overriding the document-wide default.

```json
"textureSizes": {
  "skin": [16, 16]
}
```

Each value is a two-element array of width and height. The number is the texture's pixel size divided by the `noTexScale` preference, so a 64-pixel texture at the default scale of two records 32.

## An element

An element is a box in the voxel grid with six faces, and it may carry children, attachment points and animation data.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `name` | string | yes | The element name. |
| `stepParentName` | string | when set | The step-parent this element follows. |
| `from` | array of 3 numbers | yes | The minimum corner. |
| `to` | array of 3 numbers | yes | The maximum corner. |
| `rotationOrigin` | array of 3 numbers | when non-zero | The pivot the element rotates around. |
| `rotationX`, `rotationY`, `rotationZ` | number | when non-zero | The element rotation. |
| `shade` | boolean | when false | Per-face shading. Only a false value is written, because true is the default. |
| `gradientShade` | boolean | when true | Gradient shading. |
| `climateColorMap` | string | when set | The climate colour map name. |
| `seasonColorMap` | string | when set | The season colour map name. |
| `zOffset` | number | when non-zero | The render depth offset. |
| `renderPass` | number | when above -1 | The render pass. |
| `disableRandomDrawOffset` | boolean | when true | Suppresses the random draw jitter. |
| `unwrapMode` | number | when above 0 | The unwrap mode, entity mode only. |
| `unwrapRotation` | number | when above 0 | The unwrap rotation, entity mode only. |
| `autoUnwrap` | boolean | when false | Automatic unwrapping, entity mode only. |
| `uv` | array of 2 numbers | entity mode | The element's own UV origin. |
| `renderInEditor` | boolean | when false | Whether the element is drawn in the viewport. |
| `faces` | object | yes | The six faces. |
| `children` | array | when present | The child elements. |
| `attachmentpoints` | array | when present | The attachment points. |

The element's position and size come from `from` and `to`: the size is the difference between the two corners. There is no `posX` or `sizeX` key for an element, and no `parent` key — the hierarchy is the nesting under `children`.

The importer reads one key the exporter never writes. When an element carries a `comment` and no `stepParentName`, the comment string overwrites the element's name.

The exporter also writes `gradientShade` twice on an element that has gradient shading and no per-face shading: once from the shade branch and once from its own. The duplicate key is harmless to a lenient parser and meaningless to a strict one.

## Element faces

The `faces` object holds the six sides, keyed by name.

```json
"faces": {
  "north": {
    "texture": "#skin",
    "uv": [0, 0, 16, 16]
  }
}
```

The side names are `north`, `east`, `south`, `west`, `up` and `down`.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `texture` | string | yes | The texture code, prefixed with `#`. |
| `uv` | array of 4 numbers | yes | Start u, start v, end u, end v. |
| `frostable` | boolean | when false | Whether the face takes a snow layer. |
| `rotation` | number | when non-zero | The UV rotation in degrees. |
| `glow` | number | when above 0 | The emissive level. |
| `autoUv` | boolean | when false | Automatic UV sizing. |
| `snapUv` | boolean | when false | Snapping the UV to texture pixels. |
| `windMode` | array of 4 numbers | when set | The wind mode per side. |
| `windData` | array of 4 numbers | when set | The wind data per side. |
| `reflectiveMode` | number | when above 0 | The reflectivity level. |
| `enabled` | boolean | when false | Whether the face exists. |

The `rotation` key is written in degrees and read back as a quarter-turn index, so 90 degrees on disk is 1 in the model. The importer disables every face first and enables only the ones the document lists, then honours an explicit `enabled` of false.

## Attachment points

An attachment point is a named marker on an element that another element can attach to.

```json
"attachmentpoints": [
  {
    "code": "Rider",
    "posX": "0.0",
    "posY": "1.0",
    "posZ": "0.0",
    "rotationX": "0.0",
    "rotationY": "0.0",
    "rotationZ": "0.0"
  }
]
```

The `code` is the marker's name. The position and the rotation are six numbers. The exporter writes all six as quoted strings, the positions at full double precision and the rotations rounded to four decimals, so the reader has to accept a JSON string where a number is expected.

## Animations

The `animations` array holds the model's animations.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `name` | string | yes | The animation name shown in the editor. |
| `version` | string (a quoted number) | when above 0 | The animation version; the exporter writes `"version": "1"` and the reader accepts a number or a string. |
| `code` | string | yes | The animation code, lowercased. |
| `quantityframes` | number | yes | The length of the animation in frames. |
| `onActivityStopped` | string | yes | What happens when the entity stops. |
| `onAnimationEnd` | string | yes | What happens when the animation ends. |
| `keyframes` | array | yes | The keyframes. |

`onActivityStopped` takes `PlayTillEnd`, `Rewind`, `Stop` or `EaseOut`. `onAnimationEnd` takes `Repeat`, `Hold`, `Stop` or `EaseOut`.

The exporter skips an animation whose keyframe list is empty, and skips a keyframe whose element list is empty. It writes the separator before checking the next entry rather than after, so a document whose last animation or last keyframe is skipped ends with a trailing comma that Gson's lenient parser accepts and a strict parser rejects.

## Keyframes

A keyframe pins the state of one or more elements at one frame.

```json
"keyframes": [
  {
    "frame": 3,
    "elements": {
      "Leg": {
        "offsetX": 0.0,
        "offsetY": 1.0,
        "offsetZ": 0.0
      }
    }
  }
]
```

The `frame` key is the frame number. The `elements` object is keyed by element name, not by an identifier, which is why renaming an element breaks the link.

The importer resolves each name against the element tree. A name it cannot resolve is collected and reported as a warning after the load, and the keyframe element is dropped rather than guessed at.

## A keyframe element

The value under an element name carries the deltas the keyframe applies.

| Key | Type | Written | Meaning |
|---|---|---|---|
| `offsetX`, `offsetY`, `offsetZ` | number | when the position is set | The position delta. |
| `rotationX`, `rotationY`, `rotationZ` | number | when the rotation is set | The rotation delta. |
| `stretchX`, `stretchY`, `stretchZ` | number | when the stretch is set | The stretch delta. |
| `rotShortestDistanceX`, `rotShortestDistanceY`, `rotShortestDistanceZ` | boolean | when true | Take the shortest way round. |

Each of the three groups is written as a whole or not at all, and the importer sets the matching flag only when at least one key of that group is present.

## The texture format

The texture format is PNG, and nothing else is accepted.

| Rule | Value |
|---|---|
| Container | PNG |
| Size | Both dimensions must be a multiple of 8 |
| Filtering | Nearest neighbour |
| Reference | By texture code, never by path |
| Ownership | The artist owns the file; the model only names it |

A texture whose dimensions are not a multiple of eight is refused with a message naming the offending size, and the texture is released rather than uploaded in a broken state.

Codes are unique within a project. When a second file wants a code that is already taken by a different path, the loader keeps the original and gives the newcomer a numbered code. A file whose name matches a code the project is missing reclaims that code.

## From a texture code to a file

Loading a texture is a two-step lookup, and both steps are relative.

First the document's `textures` map gives the sub-path for a code. Then the importer resolves that sub-path to a file: first against the process working directory, then against the `texturePath` preference. If neither file exists, the code goes into the missing-texture list and is matched later by file name.

Saving runs the lookup in reverse. The exporter walks the faces, takes each face's texture code, and derives the sub-path from the loaded file's absolute path by stripping the `texturePath` prefix, or the `assets/textures/` prefix when the texture lives inside a resource tree. The result is normalised to forward slashes and loses its `.png` suffix.

Backdrop shapes follow the same rule against the `shapePath` preference and the `assets/shapes/` prefix, with `.json` stripped instead.

The base paths are preferences, and in the Java implementation they lived in a node named `ModelCreator` in the platform's own preference store. The command line could set the texture and the shape base path directly, and the File menu could set all three of the texture path, the shape path and the colour config path. The port replaces that store with the JSON settings engine in `:settings`, but the names of the preferences do not change, because the files they point at are the game's asset tree.

## The colour configuration

The colour configuration is a separate JSON file that names the colours the element tree draws with.

```jsonc
{
  // Cube2 is a comment, and the parser tolerates it
  "Cube2": "#af6ba4",
  "Cube4": "#961870"
}
```

The parser is Gson's, running leniently, so comments and trailing commas are accepted. Each key is lowercased and each value is decoded as a hex colour. The path comes from the `colorPath` preference, the File menu sets it, and the Tools menu reloads it.

The file colours the tree and nothing else. It is not part of the model, it is not saved with the model, and a missing file leaves the tree in its default colours.

## What the document does not carry

The document holds the model and nothing about the session that edits it.

Selection, the camera, the viewport mode, the panel sizes and the animation playhead are all session state. The tree's folded nodes and the optional outliner group layers are the exception, and they travel in the `editor` block because they describe the model's presentation rather than the session.

An absolute path never appears in the file. A texture is a sub-path under the texture base directory, and a shape is a sub-path under the shape base directory.

## Where to go next

The rules that constrain a change to the codec, and the session that produces the documents this format describes.

- [[fidelity-contract]] — what must survive a load and save cycle
- [[formats]] — the format overview and the rules that hold across formats
- [[editor]] — the session, the commands, and the shell that writes the file
- [[migration]] — where the reader and the writer land in the Kotlin module map
