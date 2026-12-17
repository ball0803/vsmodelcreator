package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import at.vintagestory.modelcreator.runtime.model.Vector3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelDiffTest {
	/**
	 * Detects added, removed, and changed elements by their slash-separated paths.
	 */
	@Test
	fun modelDiffDetectsAddedRemovedAndChangedElements() {
		val before =
			RuntimeModel(
				elements =
					listOf(
						Element(
							name = ElementId("Body"),
							from = Vector3(0.0, 0.0, 0.0),
							to = Vector3(2.0, 2.0, 2.0),
							children = listOf(Element(name = ElementId("Arm"))),
						),
						Element(name = ElementId("Tail")),
					),
			)
		val after =
			RuntimeModel(
				elements =
					listOf(
						Element(
							name = ElementId("Body"),
							from = Vector3(1.0, 0.0, 0.0),
							to = Vector3(3.0, 2.0, 2.0),
							children = listOf(Element(name = ElementId("Arm"), rotationZ = 30.0)),
						),
						Element(name = ElementId("Head")),
					),
			)
		val diff = ModelDiff.compare(before, after)
		val changed = diff.elementChanges.filterIsInstance<ElementChange.Changed>()

		assertTrue(diff.hasChanges())
		assertEquals(4, diff.elementChanges.size)
		assertTrue(changed.any { change -> change.path == "Body" && change.changes.any { field -> field.field == "from" } })
		assertTrue(changed.any { change -> change.path == "Body/Arm" && change.changes.any { field -> field.field == "rotationZ" } })
		assertEquals(
			listOf("Tail"),
			diff.elementChanges.filterIsInstance<ElementChange.Removed>().map { change -> change.path },
		)
		assertEquals(
			listOf("Head"),
			diff.elementChanges.filterIsInstance<ElementChange.Added>().map { change -> change.path },
		)
		assertEquals(diff, ModelDiff.compare(before, after))
	}

	/**
	 * Reports no changes when the two models are equal.
	 */
	@Test
	fun modelDiffOfEqualModelsHasNoChanges() {
		val model =
			RuntimeModel(
				elements = listOf(Element(name = ElementId("Body"))),
				animations = listOf(Animation(name = AnimationId("Idle"), code = "idle")),
			)
		val diff = ModelDiff.compare(model, model)

		assertFalse(diff.hasChanges())
		assertTrue(diff.elementChanges.isEmpty())
	}

	/**
	 * Detects animation, texture, texture-size, and setting changes deterministically in code order.
	 */
	@Test
	fun modelDiffDetectsAnimationTextureSizeAndSettingChanges() {
		val before =
			RuntimeModel(
				animations = listOf(Animation(name = AnimationId("Idle"), code = "idle")),
				textures =
					mapOf(
						TextureCode("skin") to
							TextureEntry(code = TextureCode("skin"), filePath = "old.png", width = 16, height = 16),
					),
				textureSizes = mapOf(TextureCode("skin") to TextureSize(8, 8)),
				textureWidth = 16,
			)
		val after =
			RuntimeModel(
				animations =
					listOf(
						Animation(name = AnimationId("Idle"), code = "idle", quantityFrames = 45),
						Animation(name = AnimationId("Walk"), code = "walk"),
					),
				textures =
					mapOf(
						TextureCode("skin") to
							TextureEntry(code = TextureCode("skin"), filePath = "new.png", width = 32, height = 16),
					),
				textureSizes = mapOf(TextureCode("skin") to TextureSize(16, 8)),
				textureWidth = 32,
			)
		val diff = ModelDiff.compare(before, after)

		assertEquals(2, diff.animationChanges.size)
		assertTrue(diff.animationChanges.any { change -> change is AnimationChange.Changed && change.name == "Idle" })
		assertTrue(diff.animationChanges.any { change -> change is AnimationChange.Added && change.name == "Walk" })
		val textureChange = diff.textureChanges.single() as TextureChange.Changed

		assertTrue(textureChange.changes.any { field -> field.field == "filePath" })
		assertTrue(
			(diff.textureSizeChanges.single() as TextureSizeChange.Changed).changes.any { field -> field.field == "width" },
		)
		assertTrue(diff.settingChanges.any { field -> field.field == "textureWidth" })
	}
}