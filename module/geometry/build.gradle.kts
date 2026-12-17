// :geometry — the pure math the model is built on: vectors, 4x4 matrices, quaternions, and the
// voxel-space arithmetic the element tree needs.
//
// Zero project dependencies, and no platform code at all: every type here is commonMain, so a future
// non-JVM target inherits it verbatim.  This is the port of the Java implementation's Mat4f (a
// glMatrix port, 1507 lines), QUtil, Vec3f, VecUtil, and GameMath.

plugins {
	alias(libs.plugins.kotlinMultiplatform)
	id("vsmc.kmp-jvm")
}

kotlin {
	sourceSets {
		commonTest {
			dependencies {
				implementation(kotlin("test"))
			}
		}
	}
}