package at.vintagestory.modelcreator.storage.screenshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UploaderTest {
	/** Pins that an Imgur response maps its data id to the public image link. */
	@Test
	fun anImgurResponseYieldsThePublicImageLink() {
		val responseBody = "{\"data\":{\"id\":\"abc123\",\"link\":\"https://i.imgur.com/abc123.png\"},\"success\":true}"

		assertEquals("http://imgur.com/abc123", imageLinkFromResponse(responseBody))
	}

	/** Pins that a response without a data id yields no image link. */
	@Test
	fun aResponseWithoutAnImageIdYieldsNoLink() {
		assertNull(imageLinkFromResponse("{\"success\":false}"))
		assertNull(imageLinkFromResponse("{\"data\":{\"error\":\"missing\"}}"))
	}
}