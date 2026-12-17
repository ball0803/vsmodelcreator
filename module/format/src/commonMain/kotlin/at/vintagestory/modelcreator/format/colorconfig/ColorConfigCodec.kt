package at.vintagestory.modelcreator.format.colorconfig

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Decodes the JSON color configuration sidecar.
 *
 * The Java implementation read the file with Gson in lenient mode and decoded each value with
 * `java.awt.Color.decode`.  This codec keeps the same value grammar and lowercased keys, while
 * recording malformed JSON and invalid entries as warnings so a bad sidecar leaves the tree in its
 * default colors instead of crashing the editor.
 *
 * It is not a document codec and is deliberately absent from FormatRegistry: the file only colors
 * the element tree and is never part of a model.
 */
@OptIn(ExperimentalSerializationApi::class)
object ColorConfigCodec {
	private const val OPAQUE_ALPHA = 0xFF000000.toInt()
	private const val RGB_MASK = 0x00FFFFFF

	private val format =
		Json {
			isLenient = true
			allowComments = true
			allowTrailingComma = true
		}

	/**
	 * Decodes color configuration JSON text into lowercased element colors.
	 *
	 * @param String text The JSON text to decode.
	 * @return ColorConfig The valid entries plus warnings for any skipped syntax or colors.
	 */
	fun decode(text: String): ColorConfig {
		val parsedElement =
			try {
				format.parseToJsonElement(text)
			} catch (exception: SerializationException) {
				return ColorConfig(warnings = listOf("Color configuration is not valid JSON: ${exception.message}"))
			}
		val jsonObject = parsedElement as? JsonObject

		if (jsonObject == null) {
			return ColorConfig(warnings = listOf("Color configuration must be a JSON object."))
		}

		val colors = LinkedHashMap<String, Int>()
		val warnings = ArrayList<String>()

		for ((elementName, entryValue) in jsonObject) {
			val primitive = entryValue as? JsonPrimitive

			if (primitive == null || primitive is JsonNull) {
				warnings += "Ignoring color entry \"$elementName\": expected a color string."

				continue
			}

			val decodedColor = decodeColor(primitive.content)

			if (decodedColor == null) {
				warnings += "Ignoring color entry \"$elementName\": \"${primitive.content}\" is not a valid color."

				continue
			}

			// Java stored the key lowercased in ElementTreeCellRenderer.colorConfig.
			colors[elementName.lowercase()] = decodedColor
		}

		return ColorConfig(colors = colors, warnings = warnings)
	}

	/**
	 * Decodes one color string with the Java `Color.decode` grammar.
	 *
	 * The grammar is `Integer.decode`'s: optional sign, then `#RRGGBB`, `0xRRGGBB`, a leading-zero
	 * octal literal, or a decimal literal.  Java then keeps the low 24 bits and forces an opaque
	 * alpha channel.
	 *
	 * @param String text The color literal from the JSON value.
	 * @return Int? The packed 0xAARRGGBB color, or null when the literal is invalid.
	 */
	private fun decodeColor(text: String): Int? {
		if (text.isEmpty()) {
			return null
		}

		var index = 0
		var negative = false
		val firstCharacter = text[0]

		if (firstCharacter == '-') {
			negative = true
			index++
		} else if (firstCharacter == '+') {
			index++
		}

		var radix = 10

		if (text.startsWith("0x", index) || text.startsWith("0X", index)) {
			index += 2
			radix = 16
		} else if (text.startsWith("#", index)) {
			index++
			radix = 16
		} else if (text.startsWith("0", index) && text.length > 1 + index) {
			index++
			radix = 8
		}

		if (index >= text.length) {
			return null
		}

		val digits = text.substring(index)

		if (digits.startsWith("-") || digits.startsWith("+")) {
			return null
		}

		val magnitude = digits.toLongOrNull(radix) ?: return null
		val signedValue = if (negative) -magnitude else magnitude

		if (signedValue < Int.MIN_VALUE || signedValue > Int.MAX_VALUE) {
			return null
		}

		return OPAQUE_ALPHA or (signedValue.toInt() and RGB_MASK)
	}
}