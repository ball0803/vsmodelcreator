package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The four bundled font sizes the Java EnumFonts enum exposed.
 *
 * @property Float pixelSize The rasterization pixel size.
 */
enum class FontSize(val pixelSize: Float) {
	BebasNeue12(12f),
	BebasNeue20(20f),
	BebasNeue50(50f),
	BebasNeue75(75f),
}

/**
 * One rasterized glyph in the atlas.
 *
 * @property Char character The glyph character.
 * @property Int x The atlas pixel X origin.
 * @property Int y The atlas pixel Y origin.
 * @property Int width The glyph bitmap width.
 * @property Int height The glyph bitmap height.
 * @property Int offsetX The horizontal offset from the pen position.
 * @property Int offsetY The vertical offset from the line top.
 * @property Float advance The horizontal pen advance.
 * @property Double u0 The left texture coordinate.
 * @property Double v0 The top texture coordinate.
 * @property Double u1 The right texture coordinate.
 * @property Double v1 The bottom texture coordinate.
 */
data class Glyph(
	val character: Char,
	val x: Int,
	val y: Int,
	val width: Int,
	val height: Int,
	val offsetX: Int,
	val offsetY: Int,
	val advance: Float,
	val u0: Double,
	val v0: Double,
	val u1: Double,
	val v1: Double,
)

/**
 * A bitmap glyph atlas replacing the Slick TrueTypeFont objects of EnumFonts.
 *
 * @property FontSize size The text size this atlas rasterizes.
 * @property Float lineHeight The line height in pixels.
 * @property Float ascent The distance from the line top to the baseline.
 * @property RasterImage texture The coverage atlas, white RGB with glyph alpha.
 * @property Map<Char, Glyph> glyphs The rasterized printable ASCII glyphs.
 */
class FontAtlas(
	val size: FontSize,
	val lineHeight: Float,
	val ascent: Float,
	val texture: RasterImage,
	val glyphs: Map<Char, Glyph>,
) {
	/**
	 * Measures the horizontal advance of a string.
	 *
	 * @param String text The text to measure.
	 * @return Float The width in pixels.
	 */
	fun widthOf(text: String): Float {
		var width = 0f

		for (character in text) {
			width += glyphs[character]?.advance ?: 0f
		}

		return width
	}

	/**
	 * Returns the line height of the font.
	 *
	 * @return Float The height in pixels.
	 */
	fun heightOf(): Float = lineHeight
}

/**
 * Loads the bundled Bebas Neue font into bitmap atlases through the JDK rasterizer.
 */
object FontAtlasLoader {
	/** The classpath and repository locations the bundled font may live at. */
	private val bundledResourceNames =
		listOf(
			"/bebas_neue.otf",
			"bebas_neue.otf",
			"/assets/bebas_neue.otf",
			"assets/bebas_neue.otf",
		)

	/**
	 * Loads one of the four bundled font sizes.
	 *
	 * The resource lookup tries the classpath shapes and the repository assets path, then falls back to
	 * the logical sans-serif font so the viewport still paints text when the asset is absent.
	 *
	 * @param FontSize size The requested font size.
	 * @return FontAtlas The rasterized atlas.
	 */
	fun load(size: FontSize): FontAtlas {
		val bytes = loadBundledBytes()

		if (bytes != null) {
			return rasterizeSize(bytes, size)
		}

		return rasterizeFont(Font(Font.SANS_SERIF, Font.PLAIN, size.pixelSize.roundToInt()).deriveFont(size.pixelSize), size)
	}

	/**
	 * Rasterizes raw font bytes into an atlas.
	 *
	 * @param ByteArray fontBytes The OpenType or TrueType font bytes.
	 * @param FontSize size The requested font size.
	 * @return FontAtlas The rasterized atlas.
	 */
	fun rasterizeSize(fontBytes: ByteArray, size: FontSize): FontAtlas {
		val font = Font.createFont(Font.TRUETYPE_FONT, ByteArrayInputStream(fontBytes)).deriveFont(size.pixelSize)

		return rasterizeFont(font, size)
	}

	/**
	 * Finds the bundled font bytes on the classpath or on disk.
	 *
	 * @return ByteArray? The font bytes, or null when the asset cannot be found.
	 */
	private fun loadBundledBytes(): ByteArray? {
		for (resourceName in bundledResourceNames) {
			val stream = FontAtlasLoader::class.java.getResourceAsStream(resourceName)

			if (stream != null) {
				stream.use { input -> return input.readBytes() }
			}
		}

		for (resourceName in bundledResourceNames) {
			val file = File(resourceName.trimStart('/'))

			if (file.isFile) {
				return file.readBytes()
			}
		}

		return null
	}

	/**
	 * Rasterizes printable ASCII glyphs from a JDK font into a packed atlas.
	 *
	 * @param Font font The derived JDK font.
	 * @param FontSize size The font size label.
	 * @return FontAtlas The packed atlas.
	 */
	private fun rasterizeFont(font: Font, size: FontSize): FontAtlas {
		val probeImage = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
		val probeGraphics = probeImage.createGraphics()
		val renderContext = probeGraphics.fontRenderContext
		val metrics = probeGraphics.getFontMetrics(font)
		probeGraphics.dispose()
		val ascent = metrics.ascent.toFloat()
		val lineHeight = metrics.height.toFloat()
		val rasterized = mutableListOf<RasterizedGlyph>()
		val glyphVectorCharacters = (32..126).map { code -> code.toChar() }

		for (character in glyphVectorCharacters) {
			val glyphVector = font.createGlyphVector(renderContext, character.toString())
			val bounds = glyphVector.getPixelBounds(renderContext, 0f, 0f)
			val advance = glyphVector.getGlyphMetrics(0).advanceX

			if (bounds.width <= 0 || bounds.height <= 0) {
				rasterized.add(
					RasterizedGlyph(
						character = character,
						width = 0,
						height = 0,
						offsetX = bounds.x,
						offsetY = metrics.ascent + bounds.y,
						advance = advance,
						alpha = ByteArray(0),
					),
				)

				continue
			}

			val glyphImage = BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_ARGB)
			val glyphGraphics = glyphImage.createGraphics()
			glyphGraphics.drawGlyphVector(glyphVector, -bounds.x.toFloat(), -bounds.y.toFloat())
			glyphGraphics.dispose()
			val alpha = ByteArray(bounds.width * bounds.height)

			for (pixelY in 0 until bounds.height) {
				for (pixelX in 0 until bounds.width) {
					val argb = glyphImage.getRGB(pixelX, pixelY)
					alpha[pixelY * bounds.width + pixelX] = ((argb ushr 24) and 0xFF).toByte()
				}
			}

			rasterized.add(
				RasterizedGlyph(
					character = character,
					width = bounds.width,
					height = bounds.height,
					offsetX = bounds.x,
					offsetY = metrics.ascent + bounds.y,
					advance = advance,
					alpha = alpha,
				),
			)
		}

		val atlasWidth = 512
		var cursorX = 1
		var cursorY = 1
		var rowHeight = 0
		val placements = mutableListOf<GlyphPlacement>()

		for (glyph in rasterized) {
			if (glyph.width == 0 || glyph.height == 0) {
				placements.add(GlyphPlacement(glyph, 0, 0))

				continue
			}

			if (cursorX + glyph.width + 1 > atlasWidth) {
				cursorX = 1
				cursorY += rowHeight + 1
				rowHeight = 0
			}

			placements.add(GlyphPlacement(glyph, cursorX, cursorY))
			cursorX += glyph.width + 1
			rowHeight = max(rowHeight, glyph.height)
		}

		val atlasHeight = max(1, cursorY + rowHeight + 1)
		val atlasPixels = IntArray(atlasWidth * atlasHeight)

		for (placement in placements) {
			val glyph = placement.glyph

			for (pixelY in 0 until glyph.height) {
				for (pixelX in 0 until glyph.width) {
					val sourceAlpha = glyph.alpha[pixelY * glyph.width + pixelX].toInt() and 0xFF
					val targetIndex = (placement.y + pixelY) * atlasWidth + placement.x + pixelX
					atlasPixels[targetIndex] = (sourceAlpha shl 24) or 0x00FFFFFF
				}
			}
		}

		val glyphs = mutableMapOf<Char, Glyph>()

		for (placement in placements) {
			val glyph = placement.glyph
			glyphs[glyph.character] =
				Glyph(
					character = glyph.character,
					x = placement.x,
					y = placement.y,
					width = glyph.width,
					height = glyph.height,
					offsetX = glyph.offsetX,
					offsetY = glyph.offsetY,
					advance = glyph.advance,
					u0 = placement.x.toDouble() / atlasWidth.toDouble(),
					v0 = placement.y.toDouble() / atlasHeight.toDouble(),
					u1 = (placement.x + glyph.width).toDouble() / atlasWidth.toDouble(),
					v1 = (placement.y + glyph.height).toDouble() / atlasHeight.toDouble(),
				)
		}

		return FontAtlas(
			size = size,
			lineHeight = lineHeight,
			ascent = ascent,
			texture = RasterImage(atlasWidth, atlasHeight, atlasPixels),
			glyphs = glyphs,
		)
	}

	/**
	 * One rasterized glyph before atlas packing.
	 *
	 * @property Char character The glyph character.
	 * @property Int width The bitmap width.
	 * @property Int height The bitmap height.
	 * @property Int offsetX The horizontal offset.
	 * @property Int offsetY The vertical offset.
	 * @property Float advance The pen advance.
	 * @property ByteArray alpha The coverage bytes.
	 */
	private class RasterizedGlyph(
		val character: Char,
		val width: Int,
		val height: Int,
		val offsetX: Int,
		val offsetY: Int,
		val advance: Float,
		val alpha: ByteArray,
	)

	/**
	 * A glyph and its packed atlas position.
	 *
	 * @property RasterizedGlyph glyph The rasterized glyph.
	 * @property Int x The atlas X origin.
	 * @property Int y The atlas Y origin.
	 */
	private class GlyphPlacement(val glyph: RasterizedGlyph, val x: Int, val y: Int)
}