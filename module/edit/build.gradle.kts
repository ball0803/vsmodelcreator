// :edit — the editor session over the immutable model, with snapshot undo, the command registry, and
// one subpackage per editing domain.
//
// It is a sibling of :render over :runtime: both reach the model, and neither sees the other.  The
// editing logic over the session belongs here; :ui keeps only the pointer and composition
// bookkeeping that feeds it plain data.
//
// The Java implementation's Project, ProjectChangeHistory, and the whole input/command tree move
// here.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":geometry"))
				implementation(project(":runtime"))
				// The reactive spine the UI and the history watch.
				implementation(libs.kotlinxCoroutinesCore)
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
				implementation(libs.kotlinxCoroutinesTest)
			}
		}
	}
}