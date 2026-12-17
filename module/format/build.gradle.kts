// :format — the document codec and the texture codec.
//
// This is where the Java implementation's Importer (Gson reader) and Exporter (hand-written writer)
// become one codec behind a registry, plus the PNG codec the textures are read through.  The format
// is JSON: the document's field names are the file format's vocabulary and stay verbatim.
//
// :geometry is the only project dependency, for the vector types the UV coordinates are expressed in.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	alias(libs.plugins.kotlinSerialization)
	id("vsmc.kmp-jvm")
	id("vsmc.test-corpus")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":geometry"))
				// The document format is JSON, and this replaces the Java app's Gson.  The plugin
				// generates the serializers at compile time.
				implementation(libs.kotlinxSerializationJson)
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
			}
		}
		jvmTest {
			dependencies {
				// Corpus-gated tests skip through the shared skip gate instead of passing silently.
				implementation(project(":testkit"))
			}
		}
	}
}

// Corpus wiring for the sample-gated tests (the `vsmc.test-corpus` convention plugin).  Explicit `-D`
// wins, the local golden corpus is the default, and absent both the test self-skips — see
// at.vintagestory.modelcreator.buildlogic.resolveCorpusSample in gradle/build-logic for the rules.
vsmcTestCorpus {
	sample(
		"model.sample",
		"model.probe",
		"model.samples",
		"texture.samples",
		// Explicit-only: the shared table deliberately has no entry for the singular property.
		"texture.sample",
	)
	// The corpus generator's on-switch is a boolean, not a path, so it goes through `flag` and skips
	// the file-existence check.
	flag("vsmc.generateCorpus")
}