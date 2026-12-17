<img src="/BunnyRunning.gif" alt="Drawing" width="350"/>

This is the official tool for creating and animating blocks, items and entities for [Vintage Story](http://www.vintagestory.at/). It is based on on [MrCrayfish's Model Creator for Minecraft](https://github.com/MrCrayfish/ModelCreator) but extends upon it with many more features and saves the models in a format the vintage story engine can read.

Current featureset:
- Create/Remove/Modify/Arrange single cubes to build shapes
- Texture Mapping Mode, automatic texture reload
- Undo/Redo capability
- Keyframe editor to create animations
- Attachment point editor
- Auto UV Unwrap for individual boxes with several unwrap modes
- Export screenshots and animated gifs

<hr>

## Development

VSModelCreator is a Kotlin Multiplatform project (Compose Multiplatform desktop + JVM CLI), built with Gradle.

### Prerequisites

- JDK 21 with `javac` (for example `/usr/lib/jvm/java-21-openjdk`)

### Build and run

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk

./gradlew ktlintFormat          # format first
./gradlew build                 # run all checks; read the VERDICT line
./run.sh                        # launch the editor (sets JAVA_HOME, forwards flags)
./gradlew :desktop:run          # equivalent direct Gradle launch
./gradlew :cli:run --args="help" # diagnostic CLI (inspect/validate/mesh/textures/diff)
```

Read the `VERDICT:` line from the build output for the final result. The design record lives in `lat.md/`.

The desktop entry point supports the original command-line flags: `-s <shapePath>`, `-t <texturePath>` (both persisted in the settings) and `-f <modelFile>` (opens that document).
