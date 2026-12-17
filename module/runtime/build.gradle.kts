// :runtime — the model itself: elements, faces, animations, attachment points, texture entries, and
// the typed ids over them.
//
// Zero format knowledge, zero graphics, and zero global state.  The Java implementation's Element,
// Face, AnimFrameElement, and AttachmentPoint each carried OpenGL draw calls and read static
// application state through ModelCreator and Project; here they are plain data, and the drawing lives
// in :render while the editing lives in :edit.
//
// The module has NO dependencies block at all for its shipping source sets.  That is a stronger
// statement than "it declares nothing" — there is no block to add to by accident.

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