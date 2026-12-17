// :desktop — the desktop entrypoint.  A thin host over the shared shell: it opens the window, owns
// the application lifecycle, and nothing else.
//
// It is where the Compose Desktop runtime and Skiko's native library land, and where the packaging
// lives (the uber jar and the jpackage app image).  It also owns the -s, -t, and -f command-line
// flags, which the Java implementation parsed in ModelCreator's constructor: token pairs, where -t and
// -s persist into the settings and -f opens a model document.

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	alias(libs.plugins.composeMultiplatform)
	alias(libs.plugins.composeCompiler)
	id("vsmc.kmp-jvm")
}

// Resolve the host "<os>-<arch>" token (see gradle/build-target.gradle.kts) so the bundled natives
// match the platform the artifact is meant to run on.
apply(from = rootProject.file("gradle/build-target.gradle.kts"))
val buildTarget = extra["vsmcBuildTarget"] as String
val lwjglNatives = extra["vsmcLwjglNatives"] as String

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
				implementation(project(":ui"))
			}
		}
		commonTest {
			dependencies {
				implementation(kotlin("test"))
			}
		}
		jvmMain {
			dependencies {
				implementation(libs.compose.runtime)
				implementation(libs.compose.foundation)
				implementation(libs.compose.ui)
				implementation(libs.compose.components.resources)
				// The Compose Desktop runtime for the resolved target.  A direct coordinate rather
				// than the `compose.desktop.<target>` accessor, because those accessors only resolve
				// inside a `dependencies {}` block.
				implementation("org.jetbrains.compose.desktop:desktop-jvm-$buildTarget:${libs.versions.composeMultiplatform.get()}")
				// LWJGL 3, through the BOM so the artifacts stay on one version and the natives
				// below can inherit it.
				implementation(project.dependencies.platform(libs.lwjgl.bom))
				// The LWJGL natives the viewport's hidden GL context loads.  The `::classifier`
				// coordinate (empty version) inherits the BOM's version while adding the natives.
				runtimeOnly("org.lwjgl:lwjgl::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-glfw::$lwjglNatives")
				runtimeOnly("org.lwjgl:lwjgl-opengl::$lwjglNatives")
			}
		}
	}
}

// Compose Desktop's run and packaging DSL.  `:desktop:run` launches the editor.
compose.desktop {
	application {
		mainClass = "at.vintagestory.modelcreator.desktop.MainKt"

		// Half of the machine's memory: a large model's texture sheet and its animation capture
		// both want gigabytes, and the user's paint app runs beside the editor.  A percentage
		// rather than a fixed size, so a small machine is never promised more than it has.
		jvmArgs.add("-XX:MaxRAMPercentage=50")
		// Skiko and LWJGL load natives from the class path, which newer JDKs warn about and will
		// one day refuse without this option.
		jvmArgs.add("--enable-native-access=ALL-UNNAMED")

		nativeDistributions {
			// The app image's, launcher's, and cfg's name.
			packageName = "VSModelCreator"
			packageVersion = "1.0.0"

			// The installer the plugin builds.  The MSI and the DEB are produced by the plugin's own
			// tasks on their own operating systems; a DMG likewise.
			targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)

			// Keep every JDK module in the image; the desktop shell and Skiko reach through AWT and
			// native access beyond the plugin's minimal module guess.
			includeAllModules = true

			// Platform installer icons come from the tracked repository assets.
			linux {
				iconFile.set(project.file("../../assets/appicon.png"))
			}

			windows {
				iconFile.set(project.file("../../assets/appicon.ico"))
			}

			macOS {
				iconFile.set(project.file("../../assets/appicon.png"))
			}

			// Identity metadata, which jpackage stamps into the Windows exe and the Linux desktop
			// entry.
			vendor = "Anego Systems"
			description = "Editor for Minecraft Bedrock and Vintage Story player models"
			copyright = "Copyright 2021 Anego Systems"

			// The JDK the application runs on.  Everything else, development included, stays on 21.
			javaHome = System.getProperty("java.home")
		}
	}
}
// Runs the editor from an isolated snapshot of the compose run task's class path.
//
// `:desktop:run` launches the JVM directly against the module build jars, so a Gradle build while
// the editor is open replaces those jars and the class loader later fails with NoClassDefFoundError
// for any class it has not loaded yet.  Copying every run-time entry into a per-run directory keeps
// the live process pinned to the classes it started with.
val desktopProject = project
val desktopLayout = layout
val desktopObjects = objects
desktopProject.gradle.projectsEvaluated {
	val composeRunTask = desktopProject.tasks.named<JavaExec>("run").get()
	val sourceClasspath = composeRunTask.classpath
	val sourceJvmArgs = composeRunTask.jvmArgs.toList()
	val sourceMainClass = composeRunTask.mainClass.get()
	val snapshotBaseDirectory = desktopLayout.buildDirectory.dir("run-snapshot").get().asFile
	val snapshotClasspathCollection = desktopObjects.fileCollection()
	val repositoryRoot = desktopProject.rootDir
	val cleanupRunSnapshots =
		desktopProject.tasks.register("cleanupRunSnapshots") {
			description = "Removes isolated desktop run snapshots that no live editor uses."
			doLast {
				// A snapshot whose path still appears on a live process command line belongs to a running
				// editor, so concurrent instances keep their class path while exited runs are removed.
				val liveCommandLines = mutableListOf<String>()
				ProcessHandle.allProcesses().forEach { processHandle ->
					processHandle.info().commandLine().ifPresent { line -> liveCommandLines += line }
				}
				snapshotBaseDirectory.listFiles()?.forEach { candidate ->
					if (candidate.isDirectory && liveCommandLines.none { line -> line.contains(candidate.absolutePath) }) {
						candidate.deleteRecursively()
					}
				}
			}
		}
	desktopProject.tasks.register<JavaExec>("runIsolated") {
		group = "application"
		description = "Runs the desktop editor from an isolated snapshot of its runtime class path."
		dependsOn(sourceClasspath)
		dependsOn("prepareAppResources")
		finalizedBy(cleanupRunSnapshots)
		mainClass.set(sourceMainClass)
		classpath(sourceClasspath)
		jvmArgs(sourceJvmArgs)
		inputs.files(sourceClasspath)
		workingDir = repositoryRoot
		doFirst {
			snapshotBaseDirectory.mkdirs()
			// Remove snapshots left behind by earlier crashed runs.  A snapshot whose path still appears
			// on a live process command line belongs to a running editor and must stay.
			val liveCommandLines = mutableListOf<String>()
			ProcessHandle.allProcesses().forEach { processHandle ->
				processHandle.info().commandLine().ifPresent { line -> liveCommandLines += line }
			}
			snapshotBaseDirectory.listFiles()?.forEach { candidate ->
				if (candidate.isDirectory && liveCommandLines.none { line -> line.contains(candidate.absolutePath) }) {
					candidate.deleteRecursively()
				}
			}
			val currentRunDirectory =
				File(
					snapshotBaseDirectory,
					"run-${System.currentTimeMillis()}-${ProcessHandle.current().pid()}",
				)
			currentRunDirectory.mkdirs()
			val copiedClasspathEntries = mutableListOf<File>()
			sourceClasspath.files.forEachIndexed { entryIndex, entry ->
				val target = File(currentRunDirectory, "classpath/$entryIndex-${entry.name}")

				if (entry.isDirectory) {
					entry.copyRecursively(target, overwrite = true)
				} else {
					target.parentFile.mkdirs()
					entry.copyTo(target, overwrite = true)
				}

				copiedClasspathEntries += target
			}
			val resourcesDirectoryPrefix = "-Dcompose.application.resources.dir="
			val snapshotJvmArgs =
				sourceJvmArgs.map { argument ->
					if (argument.startsWith(resourcesDirectoryPrefix)) {
						val sourceResources = File(argument.removePrefix(resourcesDirectoryPrefix))
						val targetResources = File(currentRunDirectory, "resources")

						if (sourceResources.exists()) {
							sourceResources.copyRecursively(targetResources, overwrite = true)
						} else {
							targetResources.mkdirs()
						}

						resourcesDirectoryPrefix + targetResources.absolutePath
					} else {
						argument
					}
				}
			snapshotClasspathCollection.setFrom(copiedClasspathEntries)
			this@register.classpath = snapshotClasspathCollection
			this@register.setJvmArgs(snapshotJvmArgs)
		}
	}
}