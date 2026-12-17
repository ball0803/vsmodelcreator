// :render — the viewport: the mesh the model turns into, the camera, the lighting model, and the
// device the GPU draws through.
//
// The split between source sets is the point.  commonMain holds the render device INTERFACE and the
// neutral scene description — no GPU calls, no LWJGL types.  jvmMain holds the LWJGL 3
// implementation: a hidden GLFW context rendering offscreen, whose frame is copied into the Compose
// viewport surface.  That is how the viewport is composited into Compose with no Swing/AWT interop.
//
// :render depends on :format, but only for neutral data: a raster image and a PNG codec.  It may not
// touch the document codec — `vsmc:import-boundary` holds that line, and :interop is the layer that
// walks a document's texture list and hands over neutral page data.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
	id("vsmc.test-corpus")
}

// Resolve the host "<os>-<arch>" token (see gradle/build-target.gradle.kts) so the LWJGL natives
// match the platform the tests actually run on.
apply(from = rootProject.file("gradle/build-target.gradle.kts"))
val buildTarget = extra["vsmcBuildTarget"] as String
val lwjglNatives = extra["vsmcLwjglNatives"] as String

kotlin {
	sourceSets {
		jvmMain {
			dependencies {
				implementation(project(":format"))
				implementation(project(":runtime"))
				// LWJGL 3, through the BOM so the three artifacts stay on one version.
				implementation(project.dependencies.platform(libs.lwjgl.bom))
				implementation(libs.lwjgl.core)
				implementation(libs.lwjgl.opengl)
				// GLFW: the hidden-window GL context the offscreen viewport renders through.
				implementation(libs.lwjgl.glfw)
				// STB: the image loader the viewport reads a texture's pixels through, so a PNG never
				// goes near AWT.
				implementation(libs.lwjgl.stb)
				// The natives for the resolved target.  The `::classifier` coordinate (empty version)
				// inherits the BOM's version while adding the host natives.
				runtimeOnly("org.lwjgl:lwjgl::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-glfw::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-opengl::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-stb::$lwjglNatives")
			}
		}
		jvmTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
				// Test-only edges used by the mesh parity test; shipping :render stays independent of :interop and :geometry.
				implementation(project(":interop"))
				implementation(project(":geometry"))
				// The GL-gated tests compile against the bindings and pull the same natives the
				// renderer loads.
				implementation(project.dependencies.platform(libs.lwjgl.bom))
				implementation(libs.lwjgl.core)
				implementation(libs.lwjgl.opengl)
				implementation(libs.lwjgl.glfw)
				runtimeOnly("org.lwjgl:lwjgl::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-glfw::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-opengl::$lwjglNatives")
			}
		}
	}
}

// The GL-gated tests need a real context, which not every machine has.  They self-skip when one is
// missing; -Dvsmc.requireGl=true turns that skip into a failure, which is what CI runs.
vsmcTestCorpus {
	flag("vsmc.requireGl")
}