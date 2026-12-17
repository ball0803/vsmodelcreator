// Settings script — the FIRST thing Gradle evaluates.  Declares where plugins and
// dependencies are fetched from, and which subprojects make up the build.

rootProject.name = "vsmodelcreator"

// `pluginManagement` controls plugin resolution. gradlePluginPortal() is what resolves the community
// plugins (ktlint); mavenCentral() carries the Kotlin and Compose plugin markers.
pluginManagement {
	// VSModelCreator's own convention plugins (vsmc.kmp-jvm, vsmc.test-corpus),
	// as an included build rather than buildSrc: a buildSrc change invalidates the whole build's
	// configuration cache, which is on for this project (see gradle.properties).
	includeBuild("gradle/build-logic")

	repositories {
		google()
		mavenCentral()
		gradlePluginPortal()
	}
}

// VSModelCreator's own ktlint rule set, included as a REGULAR build (not under pluginManagement) because it is a
// jar the ktlint engine loads, not a plugin: only a regular inclusion substitutes the
// `at.vintagestory.modelcreator:ktlint-rules` coordinate every module's ktlintRuleset names (see the root build.gradle.kts).
includeBuild("gradle/ktlint-rules")

// `dependencyResolutionManagement` centralises repositories for ALL modules, so no
// module declares its own — keeps the dependency supply chain auditable in one place.
dependencyResolutionManagement {
	repositories {
		google()
		mavenCentral()
	}
}

// Library modules live under module/, applications under app/. A module's Gradle PATH (e.g.
// ":format") is kept flat and deliberately independent of its DIRECTORY, so dependency
// declarations stay terse — project(":format"), not project(":module:format") — while the
// folder tree stays tidy.  Path ≠ directory ≠ package: three separate things.
// (settings.gradle.kts is just Kotlin, so a local helper removes the repetition.)

/**
 * Includes a module under a flat Gradle path, with its project directory set apart from that path.
 *
 * @param String path The Gradle path, such as `:format`.
 * @param String dir The module's directory, relative to the repo root.
 */
fun includeAt(path: String, dir: String) {
	include(path)
	project(path).projectDir = file(dir)
}

includeAt(":geometry", "module/geometry")
includeAt(":runtime", "module/runtime")
includeAt(":format", "module/format")
includeAt(":interop", "module/interop")
includeAt(":render", "module/render")
includeAt(":edit", "module/edit")
includeAt(":storage", "module/storage")
includeAt(":settings", "module/settings")
includeAt(":testkit", "module/testkit")
includeAt(":ui", "module/ui")
includeAt(":desktop", "app/desktop")
includeAt(":cli", "app/cli")