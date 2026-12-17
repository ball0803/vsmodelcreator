// :settings — the JSON settings engine: the preferences the application reads and writes.
//
// The Java implementation kept them in the java.util.prefs node named "ModelCreator", under keys such
// as filePath, colorPath, showGrid, uvRotateRename, roundUVMode, saveDisabledFaces, uvShowNames,
// darkMode, noTexScale, autoreloadTexture, repositionWhenReparented, elementTreeHeight, rightBarWidth,
// shapePath, and texturePath.  The key names carry over unchanged, so an existing installation's
// settings do too, and the -s and -t command-line flags still persist into the same place.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	alias(libs.plugins.kotlinSerialization)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				implementation(project(":storage"))
				// The settings are JSON.
				implementation(libs.kotlinxSerializationJson)
				// The change-event flow the UI and the history watch.
				implementation(libs.kotlinxCoroutinesCore)
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
				implementation(libs.okio.fakefilesystem)
				implementation(libs.kotlinxCoroutinesTest)
			}
		}
	}
}