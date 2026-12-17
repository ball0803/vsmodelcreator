# Test corpus

`test/corpus` is gitignored and absent on a fresh clone and on CI, so every corpus-gated test skips
unless a local corpus or an explicit `-D` path supplies its sample.  The other ignored directories,
`test/work` and `test/tools`, are scratch space for local runs.

## Layout

```
test/corpus/models/reference.json    the default model.sample document
test/corpus/models/*.json            the JSON documents the editor opens, saves, and round trips
test/corpus/textures/*.png           the PNG sheets those documents reference by texture code
```

A document and its sheets are one sample: the document names its textures by code, and the codes
resolve against the texture directory, so the two directories are read together.

## Properties

The `vsmc.test-corpus` convention plugin forwards these properties to a module's test JVMs:

| Property | Meaning |
|---|---|
| `model.sample` | One document, defaulting to `test/corpus/models/reference.json`. |
| `model.probe` | Every `.json` document in `test/corpus/models`, comma-separated. |
| `model.samples` | The whole `test/corpus/models` tree. |
| `texture.samples` | The whole `test/corpus/textures` tree. |
| `texture.sample` | Explicit-only: no shared default, so it reaches tests only when passed as `-Dtexture.sample=...`. |

An explicit `-D` wins over the corpus default, and a relative path resolves against the repository
root.  An explicit path that does not exist fails the build, so a typo cannot silently turn into a
skip.  Without a corpus and without `-D`, the property is not forwarded and the test skips through
`:testkit`.

## Generating a sample

The format module's `CorpusGeneratorTest` writes a deterministic synthetic `reference.json` and its
PNG textures under `test/corpus`, additively preserving any files already there.  It skips when its
switch is absent:

```bash
./gradlew :format:jvmTest --tests "at.vintagestory.modelcreator.format.tools.CorpusGeneratorTest" \
  -Dvsmc.generateCorpus=true --rerun
```

The generated `reference.json` is the default `model.sample`, so the corpus round-trip gate runs on a
machine with no corpus of its own once the generator has run.