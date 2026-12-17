// :interop — every format <-> model conversion: ingest, the model diff, the texture re-import
// reconcile, and the mesh builder.
//
// It is the layer that walks a document's texture list and hands :render neutral page data, which is
// what lets :render depend on :format without knowing the document format.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":format"))
				implementation(project(":geometry"))
				implementation(project(":runtime"))
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
				// The corpus-gated tests need the skip helpers, and only a test source set may depend on
				// :testkit — nothing that ships does.
				implementation(project(":testkit"))
			}
		}
	}
}