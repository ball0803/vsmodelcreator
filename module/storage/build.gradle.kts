// :storage — app directories, file IO, native dialogs, the texture watcher, and the screenshot and
// GIF capture.
//
// The source-set split is where the platform boundary falls.  commonMain holds the file IO (okio),
// the native pickers (FileKit), the timestamps (kotlinx-datetime), and the common lock (atomicfu) —
// all multiplatform, so a future target inherits them.  jvmMain holds what is genuinely the JVM's:
// the directory watch service (java.nio.file.WatchService), the image capture (javax.imageio), and the
// GIF encoder.
//
// This replaces the Java implementation's Swing FileDialog, its SWT FileDialog — with its vendored,
// version-mismatched per-OS jars — and its AWT clipboard.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonMain {
			dependencies {
				// okio — the de-facto multiplatform filesystem (the Kotlin stdlib has no common File).
				// Exposed as api because :storage's public API and :settings' settings file both use okio Path and FileSystem types.
				api(libs.okio)
				// FileKit — native file and save pickers, one API across desktop and Android.  Exposed
				// as api because PlatformFile appears in the FilePicker and PlatformFiles contracts,
				// and the desktop entrypoint calls FileKit.init.
				api(libs.filekitDialogs)
				// The common lock the session log and the capture queue write under.
				implementation(libs.atomicfu)
				// The local wall clock the capture timestamps need.
				implementation(libs.kotlinxDatetime)
				// The file watcher and the capture queue both run off the main thread.  Exposed as api
				// because VsmcLog's retained buffer exposes a StateFlow in its public surface.
				api(libs.kotlinxCoroutinesCore)
			}
		}
		jvmMain {
			dependencies {
				// The directory watch service behind the texture auto-reload.
				implementation(libs.kotlinxCoroutinesCore)
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
				implementation(project(":testkit"))
				// okio's in-memory FileSystem, so the storage tests run with no real disk.
				implementation(libs.okio.fakefilesystem)
				// runTest for the session log's concurrent-writer test.
				implementation(libs.kotlinxCoroutinesTest)
			}
		}
	}
}