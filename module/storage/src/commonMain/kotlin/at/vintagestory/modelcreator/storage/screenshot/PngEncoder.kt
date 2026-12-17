package at.vintagestory.modelcreator.storage.screenshot

import okio.Buffer
import kotlin.math.min

/**
 * Encodes a pixel frame as a PNG image.
 *
 * The encoder writes an uncompressed zlib stream, which every PNG reader accepts, so the storage
 * module needs neither AWT nor a platform compressor.
 */
object PngEncoder {
	private val signature: ByteArray =
		byteArrayOf(
			0x89.toByte(),
			0x50,
			0x4E,
			0x47,
			0x0D,
			0x0A,
			0x1A,
			0x0A,
		)

	private val crcTable: IntArray =
		IntArray(256) { tableIndex ->
			var value = tableIndex

			repeat(8) {
				value =
					if ((value and 1) != 0) {
						0xEDB88320.toInt() xor (value ushr 1)
					} else {
						value ushr 1
					}
			}

			value
		}

	/**
	 * Encodes a bottom-up RGBA frame as top-down RGB PNG bytes.
	 *
	 * @param PixelFrame frame The frame to encode.
	 * @return ByteArray The PNG file bytes.
	 */
	fun encode(frame: PixelFrame): ByteArray {
		val rgbRows = rgbTopDown(frame)
		val rowBytes = 1 + frame.width * 3
		val filteredData = ByteArray(rowBytes * frame.height)
		var outputOffset = 0

		for (rowIndex in 0 until frame.height) {
			filteredData[outputOffset] = 0
			outputOffset += 1

			for (columnIndex in 0 until frame.width) {
				val rgbOffset = (rowIndex * frame.width + columnIndex) * 3
				filteredData[outputOffset] = rgbRows[rgbOffset]
				filteredData[outputOffset + 1] = rgbRows[rgbOffset + 1]
				filteredData[outputOffset + 2] = rgbRows[rgbOffset + 2]
				outputOffset += 3
			}
		}

		val output = Buffer()
		output.write(signature)
		writeChunk(output, "IHDR", ihdrData(frame.width, frame.height))
		writeChunk(output, "IDAT", zlibStored(filteredData))
		writeChunk(output, "IEND", ByteArray(0))

		return output.readByteArray()
	}

	/**
	 * Converts a bottom-up RGBA frame into top-down RGB bytes.
	 *
	 * @param PixelFrame frame The frame to convert.
	 * @return ByteArray The top-down RGB bytes.
	 */
	private fun rgbTopDown(frame: PixelFrame): ByteArray {
		val rgbRows = ByteArray(frame.width * frame.height * 3)

		for (outputRow in 0 until frame.height) {
			val sourceRow = frame.height - 1 - outputRow

			for (columnIndex in 0 until frame.width) {
				val sourceOffset = (sourceRow * frame.width + columnIndex) * 4
				val targetOffset = (outputRow * frame.width + columnIndex) * 3
				rgbRows[targetOffset] = frame.rgba[sourceOffset]
				rgbRows[targetOffset + 1] = frame.rgba[sourceOffset + 1]
				rgbRows[targetOffset + 2] = frame.rgba[sourceOffset + 2]
			}
		}

		return rgbRows
	}

	/**
	 * Builds one PNG chunk with its length and CRC.
	 *
	 * @param Buffer output The buffer receiving the chunk.
	 * @param String chunkType The four-character chunk type.
	 * @param ByteArray data The chunk payload.
	 */
	private fun writeChunk(output: Buffer, chunkType: String, data: ByteArray) {
		val typeBytes = chunkType.encodeToByteArray()
		val crcInput = ByteArray(typeBytes.size + data.size)
		typeBytes.copyInto(crcInput)
		data.copyInto(crcInput, typeBytes.size)
		output.writeInt(data.size)
		output.write(typeBytes)
		output.write(data)
		output.writeInt(crc32(crcInput))
	}

	/**
	 * Builds the thirteen-byte IHDR payload for an eight-bit RGB image.
	 *
	 * @param Int width The image width in pixels.
	 * @param Int height The image height in pixels.
	 * @return ByteArray The IHDR payload.
	 */
	private fun ihdrData(width: Int, height: Int): ByteArray =
		Buffer()
			.writeInt(width)
			.writeInt(height)
			.writeByte(8)
			.writeByte(2)
			.writeByte(0)
			.writeByte(0)
			.writeByte(0)
			.readByteArray()

	/**
	 * Wraps raw bytes in a zlib stream made of uncompressed deflate blocks.
	 *
	 * @param ByteArray data The uncompressed PNG scanline data.
	 * @return ByteArray The zlib stream bytes.
	 */
	private fun zlibStored(data: ByteArray): ByteArray {
		val output = Buffer()
		output.writeByte(0x78)
		output.writeByte(0x01)

		if (data.isEmpty()) {
			output.writeByte(0x01)
			output.writeShortLe(0)
			output.writeShortLe(0xFFFF)
		} else {
			var offset = 0

			while (offset < data.size) {
				val blockSize = min(65535, data.size - offset)
				val finalBlock = offset + blockSize >= data.size
				output.writeByte(if (finalBlock) 0x01 else 0x00)
				output.writeShortLe(blockSize)
				output.writeShortLe(blockSize.inv() and 0xFFFF)
				output.write(data, offset, blockSize)
				offset += blockSize
			}
		}

		output.writeInt(adler32(data))

		return output.readByteArray()
	}

	/**
	 * Computes the Adler-32 checksum of a byte array.
	 *
	 * @param ByteArray data The bytes to checksum.
	 * @return Int The Adler-32 checksum.
	 */
	private fun adler32(data: ByteArray): Int {
		var firstSum = 1
		var secondSum = 0

		for (byteValue in data) {
			firstSum = (firstSum + (byteValue.toInt() and 0xFF)) % 65521
			secondSum = (secondSum + firstSum) % 65521
		}

		return (secondSum shl 16) or firstSum
	}

	/**
	 * Computes the IEEE CRC-32 of a byte array.
	 *
	 * @param ByteArray data The bytes to checksum.
	 * @return Int The CRC-32 value.
	 */
	private fun crc32(data: ByteArray): Int {
		var checksum = -1

		for (byteValue in data) {
			val tableIndex = (checksum xor (byteValue.toInt() and 0xFF)) and 0xFF
			checksum = crcTable[tableIndex] xor (checksum ushr 8)
		}

		return checksum.inv()
	}
}