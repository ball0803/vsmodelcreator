# Fidelity contract

What "correct" means for the VSModelCreator document format: a semantic round trip, not a byte-exact one.

## What correct means

Open a document, save it, reopen it, and the model that comes back is the model that went in.

The test is semantic because the writer is not a mirror. It writes a value only when it differs from the default, rounds numbers to four decimals, sorts the texture map and normalises path separators. A byte comparison would fail on a correct implementation and pass on a broken one.

The contract runs in both directions. Reading a document must recover everything the writer can express, and writing a document must not lose anything the reader recovered. The field list in [[file-formats]] is where the two sides meet.

## What must survive a load and save cycle

**The element tree.** Every element's name, parent, child order, bounds, rotation, pivot, shade flags, climate and season colour maps, render pass, depth offset and editor visibility.

**The faces.** Which faces exist, which texture each one names, the UV rectangle, the UV rotation, the emissive level, the frost flag, the automatic and snapping UV flags, the reflectivity level, and the wind mode and wind data.

**The animations.** The name, the code, the version, the length in frames, the two end-of-animation behaviours, and every keyframe with its element deltas.

**The attachment points.** The code, the position and the rotation of every marker on every element.

**The texture table.** Every texture code a face uses still resolves, and it still resolves to the same file.

**The editor block.** The angle-stepping flag, the entity texturing mode, the backdrop shape, and the folded nodes of the element tree.

**The texture sizes.** The per-texture dimensions, which override the document-wide default.

## What is deliberately not guaranteed

**Byte equality.** A save of a model read from a file will not produce the file it came from.

**Key order and default values.** The writer chooses its own order and omits defaults. A reader must not depend on either.

**Unknown keys.** The reader skips a key it does not know and the writer drops it. A document written by a newer version of the editor loses those keys when an older one saves it.

**Absolute paths.** A texture is a sub-path under the texture base directory. The absolute location of the artwork is a property of the machine, not of the model.

**Session state.** Selection, camera, viewport mode, panel sizes and the animation playhead are not in the document and do not come back.

**The texture's pixel size.** Only recorded when it differs from the document-wide default, so a document cannot be relied on to describe the artwork it names.

## What the Java implementation loses

These are gaps in the reference implementation, not promises of the format. A port has to decide whether to reproduce them or close them, and the decision belongs in the graph rather than in a diff.

The exporter never writes `ambientocclusion` or `mountBackDropShape`, so a load and save cycle drops both even though the importer reads them.

The document's `textures` map accepts an alias, a value beginning with `#`. The importer resolves the alias into its internal map but still tries to open a file named after it, so an aliased entry ends up in the missing-texture list rather than loading.

A document whose last animation or last keyframe is empty ends with a trailing comma. Gson's lenient parser accepts it; a strict parser rejects it.

## How a regression is caught

**The round trip is a merge gate.** No change that writes the document format merges until a document opens, saves, reopens and compares equal. The comparison is semantic, for the reason above.

**The corpus is the oracle.** The Java tree was the oracle during the port and has been removed at parity; the corpus is how equivalence stays judged: a real model goes in, the Kotlin codec reads it, writes it, and reads it back, and the two models are compared field by field.

**The corpus is local and optional.** It lives outside version control, and the `vsmc.test-corpus` convention plugin forwards its path to the test JVMs. A gated test that cannot find its sample skips and names the reason; it never passes quietly.

**Every field is cited.** Code that reads or writes a document field cites it, so a reviewer can trace a change back to the contract line it touches.

**The renderer stays out.** The `vsmc:import-boundary` lint rule keeps the renderer from reaching the document format at all, so a format change cannot leak into the GPU layer.

## Where to go next

The gate that runs these checks, the fields the codec has to honour, and the session that writes the file in the first place.

- [[file-formats]] — the field list the round trip is measured against
- [[formats]] — the format overview and the rules that hold across formats
- [[qa]] — the test strategy and the verification gate
- [[verification]] — how a run is read and what its verdict means
- [[session]] — the editing session that produces and consumes the document
