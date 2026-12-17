# Formats

VSModelCreator reads and writes one document format and one texture format, and treats the colour configuration as a sidecar rather than a format.

## The formats

| Format | Read | Write | What it is |
|---|---|---|---|
| **VSMC document** | yes | yes | A JSON file holding the elements, faces, animations, attachment points and texture list of one model. The app's Open and Save. |
| **PNG texture** | yes | no | The artwork a face points at. VSModelCreator never authors it; the artist does. |
| **PNG export** | no | yes | A UV map, a viewport screenshot, or one PNG per animation frame. |
| **GIF export** | no | yes | An animation captured as an animated GIF. |
| **Colour configuration** | yes | no | A JSON file of named colours for the element tree renderer. Not part of the document. |

The document is the only format the editor round trips. Everything else is either input art that the model merely names, or a rendering of the model that no editor reads back.

## The document is JSON

The document format is JSON, read through Gson in the Java implementation and parsed field by field in the port.

JSON was chosen so a model file stays inspectable and hand-editable. A modder fixing a broken animation code edits the file rather than opening an editor, and a diff of two model files shows what actually changed.

The cost is that the format carries no schema of its own. Every key the reader understands is a key the reader and the writer must agree on by hand, which is why the field list in [[file-formats]] is exact rather than illustrative.

## Textures are addressed, never embedded

A face names a texture by code. The document's `textures` map turns that code into a path relative to a base directory.

The artwork stays outside the document because it is shared. One texture sheet serves many models, and shipping it inside every model would multiply the size of every download for no gain.

The consequence is that a document is only meaningful next to the art it names. The re-import path in [[reimport]] exists to keep that pairing live while the art changes underneath it.

## The rules that hold across formats

**Every format is a codec in the registry.** The Java implementation had a dedicated reader and writer per format; the port puts each behind one registry interface so the app dispatches on a file rather than on a path suffix.

**A reader reports what it cannot interpret rather than guessing.** The Java importer collects the animation elements it could not resolve and shows them as a warning once the load is done. A key it does not know at all is skipped and dropped on the next save.

**Paths inside the document are relative.** A texture or a backdrop shape is stored as a sub-path under a configured base directory, never as an absolute path, so a project folder can be moved or shipped without rewriting the model.

**A format owns its own vocabulary.** The document's field names are the game's contract and are never localized. Only the chrome around them is.

## Where to go next

The two sections that hold the detail: the per-field description of both formats, and the rules a change to the codec must satisfy.

- [[file-formats]] — the document's JSON keys, the PNG rules, and the path resolution
- [[fidelity-contract]] — what a correct round trip means and how a regression is caught

Two sections outside this directory are worth knowing. [[editor]] holds the session that reads and writes the document, and [[migration]] holds the Java package to Kotlin module map for this area.
