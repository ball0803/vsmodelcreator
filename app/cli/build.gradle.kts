// :cli — the headless diagnostic tool.
//
// It depends on neither :ui nor :edit, so it cannot accidentally reach the editor's UI state.  What
// it can do is read a document, report what is in it, and check it against the codec — the thing the
// Java implementation could not do at all, because its only entry point opened a window.
//
// This is the JVM-only counterpart of the desktop entrypoint, and it is where the -s, -t, and -f
// flags get a headless form: the same paths, without a window.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":format"))
				implementation(project(":interop"))
				implementation(project(":runtime"))
			}
		}
		jvmTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
			}
		}
	}
}

// The JVM compilation of this module, resolved from the Kotlin extension: the `jvmMainCompilation`
// accessor is only in scope inside the `kotlin { }` block, and the run task lives outside it.
val jvmMainCompilation = kotlin.targets.getByName("jvm").compilations.getByName("main")

tasks.register<JavaExec>("run") {
	group = "application"
	description = "Runs the VSModelCreator diagnostic CLI; pass arguments with --args=\"inspect model.json\"."
	mainClass.set("at.vintagestory.modelcreator.cli.MainKt")
	classpath(jvmMainCompilation.output.allOutputs, jvmMainCompilation.runtimeDependencyFiles)
	// Relative file arguments should resolve against the repo root the operator invoked from, not
	// this subproject's directory (JavaExec's default).
	workingDir = rootDir
}