package at.vintagestory.modelcreator.storage.screenshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareLinksTest {
	/** Pins that null and literal null upload links are not shareable. */
	@Test
	fun anUnusableUploadLinkIsNotShareable() {
		assertFalse(ShareLinks.isValidLink(null))
		assertFalse(ShareLinks.isValidLink("null"))
		assertTrue(ShareLinks.isValidLink("http://imgur.com/abc"))
		assertNull(ShareLinks.facebook(null))
		assertNull(ShareLinks.twitter("null"))
		assertNull(ShareLinks.reddit(null))
	}

	/** Pins the Facebook sharer URL's query encoding. */
	@Test
	fun aFacebookShareUrlEncodesTheUploadedLink() {
		val url = ShareLinks.facebook("http://imgur.com/abc")

		assertEquals("https://www.facebook.com/sharer/sharer.php?u=http%3A%2F%2Fimgur.com%2Fabc", url)
	}

	/** Pins the Twitter intent URL's message and link encoding. */
	@Test
	fun aTwitterShareUrlEncodesTheMessageAndLink() {
		val url = ShareLinks.twitter("http://imgur.com/abc")

		assertTrue(url != null)
		assertTrue(url.startsWith("https://twitter.com/intent/tweet?text="))
		assertTrue(url.contains("Check+out+this+awesome+model"))
		assertTrue(url.contains("url=http%3A%2F%2Fimgur.com%2Fabc"))
	}

	/** Pins the Reddit submit URL's title and link encoding. */
	@Test
	fun aRedditShareUrlEncodesTheTitleAndLink() {
		val url = ShareLinks.reddit("http://imgur.com/abc")

		assertTrue(url != null)
		assertTrue(url.startsWith("http://www.reddit.com/r/Minecraft/submit?title="))
		assertTrue(url.contains("url=http%3A%2F%2Fimgur.com%2Fabc"))
	}
}