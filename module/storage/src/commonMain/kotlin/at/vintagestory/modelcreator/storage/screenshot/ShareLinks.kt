package at.vintagestory.modelcreator.storage.screenshot

/**
 * Builds the social sharing URLs the Java screenshot code opened in the browser.
 */
object ShareLinks {
	/**
	 * Tells whether a returned upload link can be shared.
	 *
	 * @param String? link The uploaded image link, possibly null or the literal `null` from a failed upload.
	 * @return Boolean False when the upload returned no usable link.
	 * @note The Java version also opened a Swing error dialog; the caller shows the error in its own UI.
	 */
	fun isValidLink(link: String?): Boolean = link != null && link != "null"

	/**
	 * Builds the Facebook sharer URL for an uploaded image.
	 *
	 * @param String? link The uploaded image link.
	 * @return String? The sharer URL, or null when the link is unusable.
	 */
	fun facebook(link: String?): String? {
		val validLink = link?.takeIf { value -> isValidLink(value) } ?: return null

		return "https://www.facebook.com/sharer/sharer.php?u=${encodeUrlComponent(validLink)}"
	}

	/**
	 * Builds the Twitter intent URL for an uploaded image.
	 *
	 * @param String? link The uploaded image link.
	 * @return String? The intent URL, or null when the link is unusable.
	 */
	fun twitter(link: String?): String? {
		val validLink = link?.takeIf { value -> isValidLink(value) } ?: return null
		val message = "Check out this awesome model I created with @MrCraayfish's Model Creator"

		return "https://twitter.com/intent/tweet?text=${encodeUrlComponent(message)}&url=${encodeUrlComponent(validLink)}"
	}

	/**
	 * Builds the Reddit submit URL for an uploaded image.
	 *
	 * @param String? link The uploaded image link.
	 * @return String? The submit URL, or null when the link is unusable.
	 */
	fun reddit(link: String?): String? {
		val validLink = link?.takeIf { value -> isValidLink(value) } ?: return null
		val title = "[Model] <enter name and description here> (Created using MrCrayfish's Model Creator)"

		return "http://www.reddit.com/r/Minecraft/submit?title=${encodeUrlComponent(title)}&url=${encodeUrlComponent(validLink)}"
	}

	/**
	 * Percent-encodes a value the way Java's URLEncoder encoded query values.
	 *
	 * @param String value The value to encode.
	 * @return String The encoded value.
	 */
	private fun encodeUrlComponent(value: String): String {
		val encoded = StringBuilder()
		val hexDigits = "0123456789ABCDEF"

		for (byteValue in value.encodeToByteArray()) {
			val unsignedValue = byteValue.toInt() and 0xFF
			val character = unsignedValue.toChar()
			val isUnreserved =
				character in 'a'..'z' ||
					character in 'A'..'Z' ||
					character in '0'..'9' ||
					character == '-' ||
					character == '_' ||
					character == '.' ||
					character == '*'

			if (isUnreserved) {
				encoded.append(character)
			} else if (character == ' ') {
				encoded.append('+')
			} else {
				encoded.append('%')
				encoded.append(hexDigits[unsignedValue shr 4])
				encoded.append(hexDigits[unsignedValue and 0x0F])
			}
		}

		return encoded.toString()
	}
}