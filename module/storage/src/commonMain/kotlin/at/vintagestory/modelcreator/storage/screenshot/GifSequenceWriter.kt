package at.vintagestory.modelcreator.storage.screenshot

import okio.Buffer
import okio.BufferedSink
import okio.Sink
import okio.buffer
import kotlin.math.min

/**
 * Writes a sequence of pixel frames as one looping GIF image.
 *
 * This replaces the Java ImageIO-based writer with a pure Kotlin GIF89a encoder.  The frames keep
 * the Java writer's frame delay and NETSCAPE loop semantics, and the output uses a 256-color table
 * (exact when the frame has at most 256 colors, otherwise a fixed 3-3-2 palette).
 */
class GifSequenceWriter(
	output: Sink,
	private val timeBetweenFramesMillis: Int = DEFAULT_FRAME_DELAY_MILLIS,
	private val loopContinuously: Boolean = true,
) {
	private val outputSink: BufferedSink = output.buffer()
	private var headerWritten = false
	private var closed = false

	/**
	 * Encodes and appends one frame to the GIF sequence.
	 *
	 * @param PixelFrame frame The bottom-up RGBA frame to append.
	 */
	fun writeFrame(frame: PixelFrame) {
		check(!closed) { "Cannot write a frame to a closed GIF writer." }
		val encodedFrame = encodeFramePixels(frame)

		if (!headerWritten) {
			writeHeader(frame.width, frame.height, encodedFrame.palette)
			headerWritten = true
		}

		writeGraphicControlExtension()
		writeImageDescriptor(frame.width, frame.height, encodedFrame.palette)
		writeLzwImageData(encodedFrame.indexedPixels)
		outputSink.flush()
	}

	/**
	 * Finishes the GIF sequence and closes the output sink.
	 */
	fun close() {
		if (closed) {
			return
		}

		closed = true

		if (headerWritten) {
			outputSink.writeByte(TRAILER)
		}

		outputSink.flush()
		outputSink.close()
	}

	/**
	 * Writes the GIF header, logical screen descriptor, global color table, and loop extension.
	 *
	 * @param Int width The logical screen width.
	 * @param Int height The logical screen height.
	 * @param GifPalette palette The global color table.
	 */
	private fun writeHeader(width: Int, height: Int, palette: GifPalette) {
		outputSink.writeUtf8(HEADER)
		outputSink.writeShortLe(width)
		outputSink.writeShortLe(height)
		outputSink.writeByte(0xF7)
		outputSink.writeByte(0)
		outputSink.writeByte(0)
		writeColorTable(palette)
		writeNetscapeLoopExtension()
	}

	/**
	 * Writes the NETSCAPE2.0 application extension that controls looping.
	 */
	private fun writeNetscapeLoopExtension() {
		val loopCount = if (loopContinuously) 0 else 1
		outputSink.writeByte(0x21)
		outputSink.writeByte(0xFF)
		outputSink.writeByte(0x0B)
		outputSink.writeUtf8("NETSCAPE2.0")
		outputSink.writeByte(0x03)
		outputSink.writeByte(0x01)
		outputSink.writeShortLe(loopCount)
		outputSink.writeByte(0)
	}

	/**
	 * Writes the graphic control extension for one frame.
	 */
	private fun writeGraphicControlExtension() {
		outputSink.writeByte(0x21)
		outputSink.writeByte(0xF9)
		outputSink.writeByte(0x04)
		outputSink.writeByte(0x00)
		outputSink.writeShortLe(timeBetweenFramesMillis / 10)
		outputSink.writeByte(0x00)
		outputSink.writeByte(0x00)
	}

	/**
	 * Writes the image descriptor and local color table for one frame.
	 *
	 * @param Int width The frame width.
	 * @param Int height The frame height.
	 * @param GifPalette palette The frame's color table.
	 */
	private fun writeImageDescriptor(width: Int, height: Int, palette: GifPalette) {
		outputSink.writeByte(0x2C)
		outputSink.writeShortLe(0)
		outputSink.writeShortLe(0)
		outputSink.writeShortLe(width)
		outputSink.writeShortLe(height)
		outputSink.writeByte(0x87)
		writeColorTable(palette)
	}

	/**
	 * Writes a 256-entry RGB color table.
	 *
	 * @param GifPalette palette The palette to write.
	 */
	private fun writeColorTable(palette: GifPalette) {
		for (colorIndex in 0 until PALETTE_SIZE) {
			outputSink.writeByte(palette.redValues[colorIndex])
			outputSink.writeByte(palette.greenValues[colorIndex])
			outputSink.writeByte(palette.blueValues[colorIndex])
		}
	}

	/**
	 * Writes one frame's LZW-compressed indexed pixels as GIF data sub-blocks.
	 *
	 * @param ByteArray indexedPixels One palette index per pixel in top-down order.
	 */
	private fun writeLzwImageData(indexedPixels: ByteArray) {
		outputSink.writeByte(MIN_CODE_SIZE)
		val compressedData = lzwEncode(indexedPixels)
		var offset = 0

		while (offset < compressedData.size) {
			val blockLength = min(MAX_SUB_BLOCK_SIZE, compressedData.size - offset)
			outputSink.writeByte(blockLength)
			outputSink.write(compressedData, offset, blockLength)
			offset += blockLength
		}

		outputSink.writeByte(0)
	}

	/**
	 * Compresses palette indices with GIF's variable-width LZW coding.
	 *
	 * @param ByteArray indexedPixels One palette index per pixel.
	 * @return ByteArray The packed LZW code stream.
	 */
	private fun lzwEncode(indexedPixels: ByteArray): ByteArray {
		val codeWriter = GifCodeWriter()
		val clearCode = 1 shl MIN_CODE_SIZE
		val endCode = clearCode + 1
		var codeSize = MIN_CODE_SIZE + 1
		var nextCode = endCode + 1
		val dictionary = HashMap<Int, Int>()
		codeWriter.writeCode(clearCode, codeSize)

		if (indexedPixels.isEmpty()) {
			codeWriter.writeCode(endCode, codeSize)

			return codeWriter.finish()
		}

		var prefixCode = indexedPixels[0].toInt() and 0xFF

		for (pixelIndex in 1 until indexedPixels.size) {
			val pixelValue = indexedPixels[pixelIndex].toInt() and 0xFF
			val dictionaryKey = (prefixCode shl 8) or pixelValue
			val existingCode = dictionary[dictionaryKey]

			if (existingCode != null) {
				prefixCode = existingCode
			} else {
				codeWriter.writeCode(prefixCode, codeSize)

				if (nextCode < MAX_CODE_TABLE_SIZE) {
					dictionary[dictionaryKey] = nextCode
					nextCode += 1

					if (nextCode == (1 shl codeSize) && codeSize < MAX_CODE_SIZE) {
						codeSize += 1
					}
				} else {
					codeWriter.writeCode(clearCode, codeSize)
					dictionary.clear()
					nextCode = endCode + 1
					codeSize = MIN_CODE_SIZE + 1
				}

				prefixCode = pixelValue
			}
		}

		codeWriter.writeCode(prefixCode, codeSize)
		codeWriter.writeCode(endCode, codeSize)

		return codeWriter.finish()
	}

	/**
	 * Maps a frame's pixels to a 256-color palette and palette indices.
	 *
	 * @param PixelFrame frame The frame to map.
	 * @return EncodedFrame The palette and indexed pixels in top-down order.
	 */
	private fun encodeFramePixels(frame: PixelFrame): EncodedFrame {
		val pixelCount = frame.width * frame.height
		val colors = IntArray(pixelCount)

		for (outputRow in 0 until frame.height) {
			val sourceRow = frame.height - 1 - outputRow

			for (columnIndex in 0 until frame.width) {
				val sourceOffset = (sourceRow * frame.width + columnIndex) * 4
				val red = frame.rgba[sourceOffset].toInt() and 0xFF
				val green = frame.rgba[sourceOffset + 1].toInt() and 0xFF
				val blue = frame.rgba[sourceOffset + 2].toInt() and 0xFF
				colors[outputRow * frame.width + columnIndex] = (red shl 16) or (green shl 8) or blue
			}
		}

		val uniqueColors = mutableListOf<Int>()
		val colorToIndex = HashMap<Int, Int>()
		var needsQuantization = false

		for (color in colors) {
			if (!colorToIndex.containsKey(color)) {
				if (uniqueColors.size < PALETTE_SIZE) {
					colorToIndex[color] = uniqueColors.size
					uniqueColors.add(color)
				} else {
					needsQuantization = true

					break
				}
			}
		}

		if (!needsQuantization) {
			val palette = paletteFromColors(uniqueColors)
			val indexedPixels = ByteArray(pixelCount)

			for (pixelIndex in 0 until pixelCount) {
				val paletteIndex = colorToIndex.getValue(colors[pixelIndex])
				indexedPixels[pixelIndex] = (paletteIndex and 0xFF).toByte()
			}

			return EncodedFrame(palette, indexedPixels)
		}

		val palette = fixedWebPalette()
		val indexedPixels = ByteArray(pixelCount)

		for (pixelIndex in 0 until pixelCount) {
			val color = colors[pixelIndex]
			val red = (color shr 16) and 0xFF
			val green = (color shr 8) and 0xFF
			val blue = color and 0xFF
			val paletteIndex = ((red shr 5) shl 5) or ((green shr 5) shl 2) or (blue shr 6)
			indexedPixels[pixelIndex] = (paletteIndex and 0xFF).toByte()
		}

		return EncodedFrame(palette, indexedPixels)
	}

	/**
	 * Builds a 256-entry palette from the frame's exact colors.
	 *
	 * @param List<Int> colors The unique RGB colors in first-seen order.
	 * @return GifPalette The padded color palette.
	 */
	private fun paletteFromColors(colors: List<Int>): GifPalette {
		val redValues = IntArray(PALETTE_SIZE)
		val greenValues = IntArray(PALETTE_SIZE)
		val blueValues = IntArray(PALETTE_SIZE)

		for ((colorIndex, color) in colors.withIndex()) {
			redValues[colorIndex] = (color shr 16) and 0xFF
			greenValues[colorIndex] = (color shr 8) and 0xFF
			blueValues[colorIndex] = color and 0xFF
		}

		return GifPalette(redValues, greenValues, blueValues)
	}

	/**
	 * Builds the fixed 3-3-2 RGB palette used when a frame has more than 256 colors.
	 *
	 * @return GifPalette The 256-entry palette ordered by red, green, and blue bit fields.
	 */
	private fun fixedWebPalette(): GifPalette {
		val redValues = IntArray(PALETTE_SIZE)
		val greenValues = IntArray(PALETTE_SIZE)
		val blueValues = IntArray(PALETTE_SIZE)

		for (paletteIndex in 0 until PALETTE_SIZE) {
			val red = (paletteIndex shr 5) and 0x07
			val green = (paletteIndex shr 2) and 0x07
			val blue = paletteIndex and 0x03
			redValues[paletteIndex] = (red * 255) / 7
			greenValues[paletteIndex] = (green * 255) / 7
			blueValues[paletteIndex] = (blue * 255) / 3
		}

		return GifPalette(redValues, greenValues, blueValues)
	}

	private class GifPalette(
		val redValues: IntArray,
		val greenValues: IntArray,
		val blueValues: IntArray,
	)

	private class EncodedFrame(
		val palette: GifPalette,
		val indexedPixels: ByteArray,
	)

	private class GifCodeWriter {
		private val bytes = Buffer()
		private var packedBits = 0
		private var bitCount = 0

		/**
		 * Appends one LZW code at the current bit width.
		 *
		 * @param Int code The LZW code to append.
		 * @param Int width The code width in bits.
		 */
		fun writeCode(code: Int, width: Int) {
			packedBits = packedBits or (code shl bitCount)
			bitCount += width

			while (bitCount >= 8) {
				bytes.writeByte(packedBits and 0xFF)
				packedBits = packedBits ushr 8
				bitCount -= 8
			}
		}

		/**
		 * Flushes the remaining bits and returns the compressed bytes.
		 *
		 * @return ByteArray The packed LZW bytes.
		 */
		fun finish(): ByteArray {
			if (bitCount > 0) {
				bytes.writeByte(packedBits and 0xFF)
				packedBits = 0
				bitCount = 0
			}

			return bytes.readByteArray()
		}
	}

	private companion object {
		const val HEADER = "GIF89a"
		const val TRAILER = 0x3B
		const val DEFAULT_FRAME_DELAY_MILLIS = 33
		const val PALETTE_SIZE = 256
		const val MIN_CODE_SIZE = 8
		const val MAX_CODE_SIZE = 12
		const val MAX_CODE_TABLE_SIZE = 1 shl MAX_CODE_SIZE
		const val MAX_SUB_BLOCK_SIZE = 255
	}
}