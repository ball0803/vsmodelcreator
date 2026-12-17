# UI resources

The Compose shell keeps its binary resources where the Compose Multiplatform resources plugin expects them:

- `src/commonMain/composeResources/drawable/` holds the 62 icons from the repository `assets/icons/` directory plus the four `assets/appicon_*.png` window icons. `smallcube-gray.png` was renamed `smallcube_gray.png` because Compose resource names cannot contain hyphens. These are the files the Java `Icons.java` and `ModelCreator.getIcons()` expected under `assets/` and `icons/`; the original Ant build flattened `assets/` into the jar root, which is why the shipped Java build's `assets/appicon_*.png` lookup missed.
- `src/commonMain/composeResources/font/bebas_neue.otf` is the bundled font copied from `assets/`. The viewport text rasterizer in `:render` still searches the classpath and repository `assets/` path for its own copy.

Text strings are not in `composeResources/values/`: the typed English catalog in `src/commonMain/kotlin/at/vintagestory/modelcreator/ui/strings/UiStrings.kt` documents the chosen mechanism and why the generated `Res.string` package is not imported directly.
