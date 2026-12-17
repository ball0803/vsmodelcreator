package at.vintagestory.modelcreator.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PendingTextureTest {
	/** Pins the default three-frame load delay and normal project type. */
	@Test
	fun aPendingTextureDefaultsToThreeFrameDelay() {
		val texture = PendingTexture()

		assertEquals(DEFAULT_PENDING_TEXTURE_LOAD_DELAY_FRAMES, texture.loadDelay)
		assertEquals(3, texture.loadDelay)
		assertEquals("normal", texture.projectType)
		assertFalse(texture.doReplaceAll)
		assertFalse(texture.doReplacedForSelectedElement)
		assertFalse(texture.insertTextureSizeEntry)
	}

	/** Pins the loader queue's frame delay decrement and enqueue ordering. */
	@Test
	fun aPendingTextureQueueKeepsEnqueueOrderWhileDecrementingDelay() {
		val queue = PendingTextureQueue()
		queue.enqueue(PendingTexture(textureName = "delayed", loadDelay = 3))
		queue.enqueue(PendingTexture(textureName = "first", loadDelay = 0))
		queue.enqueue(PendingTexture(textureName = "second", loadDelay = 0))

		assertEquals(listOf("first", "second"), queue.advanceFrame().map { texture -> texture.textureName })
		assertEquals(1, queue.pendingCount())
		assertEquals(emptyList(), queue.advanceFrame())
		assertEquals(emptyList(), queue.advanceFrame())
		assertEquals(listOf("delayed"), queue.advanceFrame().map { texture -> texture.textureName })
		assertEquals(0, queue.pendingCount())
	}

	/** Pins the replace-all, selected-element, and size-entry load mode flags. */
	@Test
	fun aPendingTextureCarriesItsLoadModeFlags() {
		val entry = PendingTextureEntry(code = "stone", filePath = "textures/stone.png")
		val texture =
			PendingTexture(
				textureName = "stone",
				entry = entry,
				doReplaceAll = true,
				doReplacedForSelectedElement = true,
				insertTextureSizeEntry = true,
			)

		assertTrue(texture.doReplaceAll)
		assertTrue(texture.doReplacedForSelectedElement)
		assertTrue(texture.insertTextureSizeEntry)
		assertEquals(entry, texture.entry)
		assertEquals("stone", texture.textureName)
	}
}