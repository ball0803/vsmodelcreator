package at.vintagestory.modelcreator.format.document

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Serializes a document vector as its three-element JSON array.
 */
object DocumentVector3Serializer : KSerializer<DocumentVector3> {
	override val descriptor: SerialDescriptor = buildClassSerialDescriptor("DocumentVector3")

	override fun serialize(encoder: Encoder, value: DocumentVector3) {
		val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException("DocumentVector3 is JSON only")

		jsonEncoder.encodeJsonElement(
			buildJsonArray {
				add(JsonPrimitive(value.x))
				add(JsonPrimitive(value.y))
				add(JsonPrimitive(value.z))
			},
		)
	}

	override fun deserialize(decoder: Decoder): DocumentVector3 {
		val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException("DocumentVector3 is JSON only")
		val array = jsonDecoder.decodeJsonElement().jsonArray

		if (array.size < 3) {
			throw SerializationException("A document vector needs three numbers")
		}

		return DocumentVector3(array[0].jsonPrimitive.double, array[1].jsonPrimitive.double, array[2].jsonPrimitive.double)
	}
}

/**
 * Serializes a document UV point as its two-element JSON array.
 */
object DocumentUvPointSerializer : KSerializer<DocumentUvPoint> {
	override val descriptor: SerialDescriptor = buildClassSerialDescriptor("DocumentUvPoint")

	override fun serialize(encoder: Encoder, value: DocumentUvPoint) {
		val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException("DocumentUvPoint is JSON only")

		jsonEncoder.encodeJsonElement(
			buildJsonArray {
				add(JsonPrimitive(value.u))
				add(JsonPrimitive(value.v))
			},
		)
	}

	override fun deserialize(decoder: Decoder): DocumentUvPoint {
		val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException("DocumentUvPoint is JSON only")
		val array = jsonDecoder.decodeJsonElement().jsonArray

		if (array.size < 2) {
			throw SerializationException("A document UV point needs two numbers")
		}

		return DocumentUvPoint(array[0].jsonPrimitive.double, array[1].jsonPrimitive.double)
	}
}

/**
 * Serializes a face UV rectangle as its four-element JSON array.
 */
object DocumentUvRectSerializer : KSerializer<DocumentUvRect> {
	override val descriptor: SerialDescriptor = buildClassSerialDescriptor("DocumentUvRect")

	override fun serialize(encoder: Encoder, value: DocumentUvRect) {
		val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException("DocumentUvRect is JSON only")

		jsonEncoder.encodeJsonElement(
			buildJsonArray {
				add(JsonPrimitive(value.startU))
				add(JsonPrimitive(value.startV))
				add(JsonPrimitive(value.endU))
				add(JsonPrimitive(value.endV))
			},
		)
	}

	override fun deserialize(decoder: Decoder): DocumentUvRect {
		val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException("DocumentUvRect is JSON only")
		val array = jsonDecoder.decodeJsonElement().jsonArray

		if (array.size < 4) {
			throw SerializationException("A face UV rectangle needs four numbers")
		}

		return DocumentUvRect(
			array[0].jsonPrimitive.double,
			array[1].jsonPrimitive.double,
			array[2].jsonPrimitive.double,
			array[3].jsonPrimitive.double,
		)
	}
}

/**
 * Serializes a texture size as its two-element JSON array.
 */
object DocumentTextureSizeSerializer : KSerializer<DocumentTextureSize> {
	override val descriptor: SerialDescriptor = buildClassSerialDescriptor("DocumentTextureSize")

	override fun serialize(encoder: Encoder, value: DocumentTextureSize) {
		val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException("DocumentTextureSize is JSON only")

		jsonEncoder.encodeJsonElement(
			buildJsonArray {
				add(JsonPrimitive(value.width))
				add(JsonPrimitive(value.height))
			},
		)
	}

	override fun deserialize(decoder: Decoder): DocumentTextureSize {
		val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException("DocumentTextureSize is JSON only")
		val array = jsonDecoder.decodeJsonElement().jsonArray

		if (array.size < 2) {
			throw SerializationException("A texture size needs two integers")
		}

		return DocumentTextureSize(array[0].jsonPrimitive.int, array[1].jsonPrimitive.int)
	}
}