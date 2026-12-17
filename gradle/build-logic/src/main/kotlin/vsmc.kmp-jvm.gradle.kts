// Convention plugin: the JVM target every module of this project carries.
//
// This is a Kotlin Multiplatform build with a JVM target only, so the one thing a convention plugin can
// usefully hold is the shape every module repeats: the target itself, the toolchain, and the compiler
// options that have to agree across modules.  Applied as `id("vsmc.kmp-jvm")`, after the module applies
// the Kotlin Multiplatform plugin.
//
// There is deliberately no `jvmAndroid` source-set group here.  Android is not a target of this project,
// so there is no second JVM-based target for one to share code with, and the group's whole purpose was
// to let one source set reach both.  A platform source set stays `jvmMain`.

// The hierarchy-template DSL is still marked experimental in KGP.  The module build scripts opted in
// implicitly by living in a Gradle script; say it out loud here instead of emitting five warnings per
// compile.
@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

// `withId` rather than a bare `configure`, so the order of the module's `plugins {}` block does not
// matter: whether Kotlin Multiplatform is applied before or after this plugin, the target is registered
// the moment it arrives.
plugins.withId("org.jetbrains.kotlin.multiplatform") {
	extensions.configure<KotlinMultiplatformExtension> {
		// The JDK every module compiles against.  Without it a module compiles against whatever JVM
		// happens to be running the daemon, which is how the Java and Kotlin compile tasks end up
		// disagreeing about their target level.
		jvmToolchain(21)

		jvm {
			compilerOptions {
				jvmTarget.set(JvmTarget.JVM_21)
			}
		}

		// Using the default hierarchy template (rather than raw `dependsOn`) keeps the auto-wired
		// commonMain edges intact and avoids the "default hierarchy not applied" warning.
		applyDefaultHierarchyTemplate()
	}
}