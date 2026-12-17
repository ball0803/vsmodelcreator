// :ui — the Compose Multiplatform editor shell: the window, the three-column layout, and every
// panel that replaces a Swing class.
//
// It hosts the :render viewport through a composable slot, so the module depends on :render but never
// on its GPU internals from commonMain: the surface that presents a frame lives in jvmMain, beside
// the LWJGL implementation it presents.
//
// The Java implementation's panel inventory — the left keyframe and UV sidebars, the element, face,
// keyframe, and attachment-point inspectors, the element tree, the animation selector, the texture
// dialog, and the menu bar — each has a counterpart here.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	alias(libs.plugins.composeMultiplatform)
	alias(libs.plugins.composeCompiler)
	alias(libs.plugins.kotlinSerialization)
	id("vsmc.kmp-jvm")
	id("vsmc.test-corpus")
}

// Resolve the host "<os>-<arch>" token (see gradle/build-target.gradle.kts): the Compose UI tests
// rasterize, which loads the desktop runtime's native library.
apply(from = rootProject.file("gradle/build-target.gradle.kts"))
val buildTarget = extra["vsmcBuildTarget"] as String

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":edit"))
				implementation(project(":format"))
				implementation(project(":interop"))
				implementation(project(":render"))
				implementation(project(":runtime"))
				implementation(project(":settings"))
				implementation(project(":storage"))
				// Compose Multiplatform, by direct coordinate — the `compose.*` plugin aliases were
				// deprecated in CMP 1.10/1.11.
				implementation(libs.compose.runtime)
				implementation(libs.compose.foundation)
				implementation(libs.compose.ui)
				// The resources bundle: the default settings baseline and the UI string catalogs.
				implementation(libs.compose.components.resources)
				// The layout persistence (the panel arrangement) and the debounced snapshot flows.
				implementation(libs.kotlinxSerializationJson)
				implementation(libs.kotlinxCoroutinesCore)
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(libs.okio.fakefilesystem)
			}
		}
		jvmMain {
			dependencies {
				// The viewport surface presents a frame the LWJGL renderer produced.
				implementation(project(":render"))
			}
		}
		jvmTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
				// Compose UI testing: the UV editor resolves drag-versus-commit from one raw pointer
				// stream, which no unit test over pure functions can cover.
				implementation(libs.compose.ui.test)
				implementation(libs.compose.ui.test.junit4)
				// The desktop runtime, for the native library the rasterizer loads.
				implementation("org.jetbrains.compose.desktop:desktop-jvm-$buildTarget:${libs.versions.composeMultiplatform.get()}")
			}
		}
	}
}