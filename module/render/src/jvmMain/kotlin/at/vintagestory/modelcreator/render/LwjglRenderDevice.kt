package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.runtime.id.TextureCode
import org.lwjgl.glfw.GLFW
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.system.MemoryUtil.memAlloc
import org.lwjgl.system.MemoryUtil.memAllocFloat
import org.lwjgl.system.MemoryUtil.memAllocInt
import org.lwjgl.system.MemoryUtil.memFree

/**
 * The desktop OpenGL 3.3 core render device backed by a hidden GLFW window.
 *
 * The context renders only into offscreen framebuffers.  Every GPU call for the viewport lives in this
 * class; the scene description and the frame producer above it hold no LWJGL types.
 */
class LwjglRenderDevice private constructor(private val window: Long) : RenderDevice {
	private val modelProgram: Int = createProgram(MODEL_VERTEX_SHADER, MODEL_FRAGMENT_SHADER)
	private val colorProgram: Int = createProgram(COLOR_VERTEX_SHADER, COLOR_FRAGMENT_SHADER)
	private val textProgram: Int = createProgram(TEXT_VERTEX_SHADER, TEXT_FRAGMENT_SHADER)
	private val modelViewProjectionLocation: Int = GL20.glGetUniformLocation(modelProgram, "uViewProjection")
	private val modelTextureLocation: Int = GL20.glGetUniformLocation(modelProgram, "uTexture")
	private val modelUseTextureLocation: Int = GL20.glGetUniformLocation(modelProgram, "uUseTexture")
	private val modelTransparencyLocation: Int = GL20.glGetUniformLocation(modelProgram, "uTransparency")
	private val colorTransformLocation: Int = GL20.glGetUniformLocation(colorProgram, "uTransform")
	private val textTransformLocation: Int = GL20.glGetUniformLocation(textProgram, "uTransform")
	private val textFontLocation: Int = GL20.glGetUniformLocation(textProgram, "uFont")
	private val colorVertexArray: Int = GL30.glGenVertexArrays()
	private val colorVertexBuffer: Int = GL15.glGenBuffers()
	private val textVertexArray: Int = GL30.glGenVertexArrays()
	private val textVertexBuffer: Int = GL15.glGenBuffers()
	private val font20Atlas: FontAtlas = FontAtlasLoader.load(FontSize.BebasNeue20)
	private val font50Atlas: FontAtlas = FontAtlasLoader.load(FontSize.BebasNeue50)
	private val font20Texture: Int = uploadRgbaTexture(font20Atlas.texture)
	private val font50Texture: Int = uploadRgbaTexture(font50Atlas.texture)
	private val meshes = mutableSetOf<GlGpuMesh>()
	private val textures = mutableSetOf<GlGpuTexture>()
	private val targets = mutableSetOf<GlRenderTarget>()
	private var closed = false

	init {
		configureVertexArray(colorVertexArray, colorVertexBuffer, COLOR_VERTEX_LAYOUT)
		configureVertexArray(textVertexArray, textVertexBuffer, TEXT_VERTEX_LAYOUT)
	}

	/**
	 * Uploads a model mesh, grouping batches by texture code.
	 *
	 * @param ModelMesh mesh The mesh to upload.
	 * @return GpuMesh The opaque uploaded mesh.
	 */
	override fun createMesh(mesh: ModelMesh): GpuMesh {
		val groups = LinkedHashMap<TextureCode?, MutableList<Int>>()

		for (vertexIndex in mesh.vertices.indices) {
			val code = mesh.vertices[vertexIndex].textureCode?.takeIf { textureCode -> textureCode.value.isNotEmpty() }
			groups.getOrPut(code) { mutableListOf() }.add(vertexIndex)
		}

		val indexGroupByVertex = IntArray(mesh.vertices.size)

		for ((groupIndex, vertexIndexes) in groups.values.withIndex()) {
			for (vertexIndex in vertexIndexes) {
				indexGroupByVertex[vertexIndex] = groupIndex
			}
		}

		val codeList = groups.keys.toList()
		val vertexLists = groups.values.toList()
		val batches = mutableListOf<GlGpuBatch>()

		for (groupIndex in vertexLists.indices) {
			val vertexIndexes = vertexLists[groupIndex]
			val localIndices = mutableListOf<Int>()
			val localMap = mutableMapOf<Int, Int>()

			for ((localIndex, originalIndex) in vertexIndexes.withIndex()) {
				localMap[originalIndex] = localIndex
			}

			for (originalIndex in mesh.indices) {
				if (indexGroupByVertex[originalIndex] == groupIndex) {
					localIndices.add(localMap.getValue(originalIndex))
				}
			}

			if (vertexIndexes.isEmpty() || localIndices.isEmpty()) {
				continue
			}

			val vertexData = FloatArray(vertexIndexes.size * MODEL_FLOAT_COUNT)
			var writeIndex = 0

			for (originalIndex in vertexIndexes) {
				val vertex = mesh.vertices[originalIndex]
				vertexData[writeIndex++] = vertex.position.x.toFloat()
				vertexData[writeIndex++] = vertex.position.y.toFloat()
				vertexData[writeIndex++] = vertex.position.z.toFloat()
				vertexData[writeIndex++] = vertex.normal.x.toFloat()
				vertexData[writeIndex++] = vertex.normal.y.toFloat()
				vertexData[writeIndex++] = vertex.normal.z.toFloat()
				vertexData[writeIndex++] = vertex.u.toFloat()
				vertexData[writeIndex++] = vertex.v.toFloat()
				vertexData[writeIndex++] = vertex.color.r
				vertexData[writeIndex++] = vertex.color.g
				vertexData[writeIndex++] = vertex.color.b
				vertexData[writeIndex++] = vertex.color.alpha
				vertexData[writeIndex++] = vertex.brightness
				vertexData[writeIndex++] = vertex.glow.toFloat()
			}

			val vertexArray = GL30.glGenVertexArrays()
			val vertexBuffer = GL15.glGenBuffers()
			val indexBuffer = GL15.glGenBuffers()
			GL30.glBindVertexArray(vertexArray)
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer)
			uploadFloatBuffer(vertexData, GL15.GL_STATIC_DRAW)
			GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexBuffer)
			uploadIntBuffer(localIndices.toIntArray(), GL15.GL_STATIC_DRAW)
			configureModelVertexAttributes()
			GL30.glBindVertexArray(0)
			batches.add(
				GlGpuBatch(
					vertexArray = vertexArray,
					vertexBuffer = vertexBuffer,
					indexBuffer = indexBuffer,
					indexCount = localIndices.size,
					textureCode = codeList[groupIndex],
				),
			)
		}

		val lineData = FloatArray(mesh.lines.size * 2 * COLOR_FLOAT_COUNT)
		var lineWriteIndex = 0

		for (line in mesh.lines) {
			lineWriteIndex = writeColorVertex(lineData, lineWriteIndex, line.start, line.color)
			lineWriteIndex = writeColorVertex(lineData, lineWriteIndex, line.end, line.color)
		}

		val lineVertexArray: Int
		val lineVertexBuffer: Int

		if (mesh.lines.isNotEmpty()) {
			lineVertexArray = GL30.glGenVertexArrays()
			lineVertexBuffer = GL15.glGenBuffers()
			GL30.glBindVertexArray(lineVertexArray)
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lineVertexBuffer)
			uploadFloatBuffer(lineData, GL15.GL_STATIC_DRAW)
			configureColorVertexAttributes()
			GL30.glBindVertexArray(0)
		} else {
			lineVertexArray = 0
			lineVertexBuffer = 0
		}

		val gpuMesh =
			GlGpuMesh(
				batches = batches,
				lineVertexArray = lineVertexArray,
				lineVertexBuffer = lineVertexBuffer,
				lineVertexCount = mesh.lines.size * 2,
			)
		meshes.add(gpuMesh)

		return gpuMesh
	}

	/**
	 * Releases an uploaded mesh and its buffer objects.
	 *
	 * @param GpuMesh mesh The mesh to release.
	 */
	override fun destroyMesh(mesh: GpuMesh) {
		val glMesh = mesh as? GlGpuMesh ?: return

		if (!meshes.remove(glMesh)) {
			return
		}

		for (batch in glMesh.batches) {
			GL30.glDeleteVertexArrays(batch.vertexArray)
			GL15.glDeleteBuffers(batch.vertexBuffer)
			GL15.glDeleteBuffers(batch.indexBuffer)
		}

		if (glMesh.lineVertexArray != 0) {
			GL30.glDeleteVertexArrays(glMesh.lineVertexArray)
			GL15.glDeleteBuffers(glMesh.lineVertexBuffer)
		}
	}

	/**
	 * Uploads a texture image to an OpenGL texture object.
	 *
	 * @param RasterImage image The texture pixels.
	 * @return GpuTexture The opaque uploaded texture.
	 */
	override fun createTexture(image: RasterImage): GpuTexture {
		val glTexture = uploadRgbaTexture(image)

		return GlGpuTexture(glTexture, image.width, image.height).also { texture ->
			textures.add(texture)
		}
	}

	/**
	 * Releases an uploaded texture.
	 *
	 * @param GpuTexture texture The texture to release.
	 */
	override fun destroyTexture(texture: GpuTexture) {
		val glTexture = texture as? GlGpuTexture ?: return

		if (!textures.remove(glTexture)) {
			return
		}

		GL11.glDeleteTextures(glTexture.id)
	}

	/**
	 * Creates an offscreen framebuffer with a color texture and depth renderbuffer.
	 *
	 * @param Int width The target width in pixels.
	 * @param Int height The target height in pixels.
	 * @return RenderTarget The opaque render target.
	 */
	override fun createRenderTarget(width: Int, height: Int): RenderTarget {
		require(width > 0 && height > 0) { "Render target dimensions must be positive" }
		val framebuffer = GL30.glGenFramebuffers()
		val colorTexture = GL11.glGenTextures()
		val depthRenderbuffer = GL30.glGenRenderbuffers()
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer)
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTexture)
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorTexture, 0)
		GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, depthRenderbuffer)
		GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL30.GL_DEPTH_COMPONENT24, width, height)
		GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, depthRenderbuffer)
		val status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER)

		if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0)
			GL30.glDeleteFramebuffers(framebuffer)
			GL11.glDeleteTextures(colorTexture)
			GL30.glDeleteRenderbuffers(depthRenderbuffer)

			throw IllegalStateException("Framebuffer incomplete: 0x${status.toString(16)}")
		}

		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0)
		val target = GlRenderTarget(framebuffer, colorTexture, depthRenderbuffer, width, height)
		targets.add(target)

		return target
	}

	/**
	 * Releases an offscreen render target.
	 *
	 * @param RenderTarget target The target to release.
	 */
	override fun destroyRenderTarget(target: RenderTarget) {
		val glTarget = target as? GlRenderTarget ?: return

		if (!targets.remove(glTarget)) {
			return
		}

		GL30.glDeleteFramebuffers(glTarget.framebuffer)
		GL11.glDeleteTextures(glTarget.colorTexture)
		GL30.glDeleteRenderbuffers(glTarget.depthRenderbuffer)
	}

	/**
	 * Draws the full viewport scene into an offscreen target.
	 *
	 * @param RenderTarget target The offscreen target to draw into.
	 * @param RenderScene scene The camera, mesh, textures, and display options.
	 */
	override fun draw(target: RenderTarget, scene: RenderScene) {
		val glTarget = target as? GlRenderTarget ?: throw IllegalArgumentException("Render target belongs to another device")
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, glTarget.framebuffer)
		GL11.glViewport(0, 0, glTarget.width, glTarget.height)
		GL11.glEnable(GL11.GL_DEPTH_TEST)
		GL11.glDepthFunc(GL11.GL_LEQUAL)
		GL11.glDisable(GL11.GL_CULL_FACE)

		val background = scene.display.palette.gridBackground
		GL11.glClearColor(background.r, background.g, background.b, background.alpha)
		GL11.glClear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
		val aspectRatio = glTarget.width.toDouble() / glTarget.height.toDouble()
		val viewProjection = scene.camera.viewProjectionMatrix(aspectRatio)

		if (scene.display.showGrid && !scene.display.showTreadmill) {
			drawColorLines(ViewportFurniture.perspectiveGrid(scene.display.palette), viewProjection, true)
		}

		drawModel(scene, viewProjection)
		drawMeshOverlayLines(scene.mesh as? GlGpuMesh, viewProjection)

		if (scene.display.showTreadmill) {
			drawColorLines(ViewportFurniture.treadmillGrid(scene.display.treadmillAccumulator, scene.display.palette), viewProjection, true)
		}

		if (scene.display.showGrid) {
			drawSceneLabels(scene, viewProjection)
		}

		val orthographic = Mat4.orthographic(0.0, glTarget.width.toDouble(), glTarget.height.toDouble(), 0.0, -1.0, 1.0)

		if (scene.display.showGrid && scene.display.showCompass) {
			drawCompass(scene, orthographic, glTarget.width, glTarget.height)
		}

		drawDropTargets(scene, orthographic, glTarget.width, glTarget.height)
		GL30.glBindVertexArray(0)
		GL20.glUseProgram(0)
		GL11.glDisable(GL11.GL_BLEND)
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0)
	}

	/**
	 * Reads the target color attachment back with rows flipped to top-left origin.
	 *
	 * @param RenderTarget target The target to read.
	 * @return RenderFrame The read-back frame.
	 */
	override fun readPixels(target: RenderTarget): RenderFrame {
		val glTarget = target as? GlRenderTarget ?: throw IllegalArgumentException("Render target belongs to another device")
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, glTarget.framebuffer)
		GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0)
		GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1)
		val byteCount = glTarget.width * glTarget.height * 4
		val buffer = memAlloc(byteCount)

		try {
			GL11.glReadPixels(0, 0, glTarget.width, glTarget.height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer)
			val source = ByteArray(byteCount)
			buffer.get(source)
			val flipped = ByteArray(byteCount)
			val rowBytes = glTarget.width * 4

			for (row in 0 until glTarget.height) {
				val sourceOffset = (glTarget.height - 1 - row) * rowBytes
				System.arraycopy(source, sourceOffset, flipped, row * rowBytes, rowBytes)
			}

			return RenderFrame(glTarget.width, glTarget.height, flipped)
		} finally {
			memFree(buffer)
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0)
		}
	}

	/**
	 * Releases every GPU resource and the hidden GLFW context.
	 */
	override fun close() {
		if (closed) {
			return
		}

		closed = true

		for (mesh in meshes.toList()) {
			destroyMesh(mesh)
		}

		for (texture in textures.toList()) {
			destroyTexture(texture)
		}

		for (target in targets.toList()) {
			destroyRenderTarget(target)
		}

		GL30.glDeleteVertexArrays(colorVertexArray)
		GL15.glDeleteBuffers(colorVertexBuffer)
		GL30.glDeleteVertexArrays(textVertexArray)
		GL15.glDeleteBuffers(textVertexBuffer)
		GL11.glDeleteTextures(font20Texture)
		GL11.glDeleteTextures(font50Texture)
		GL20.glDeleteProgram(modelProgram)
		GL20.glDeleteProgram(colorProgram)
		GL20.glDeleteProgram(textProgram)
		GLFW.glfwMakeContextCurrent(0L)
		GL.setCapabilities(null)
		GlfwLifecycle.destroyWindow(window)
	}

	/**
	 * Draws the model batches and binds each batch's texture.
	 *
	 * @param RenderScene scene The scene being drawn.
	 * @param Mat4 viewProjection The camera view-projection matrix.
	 */
	private fun drawModel(scene: RenderScene, viewProjection: Mat4) {
		val glMesh = scene.mesh as? GlGpuMesh ?: return

		if (glMesh.batches.isEmpty()) {
			return
		}

		GL11.glEnable(GL11.GL_DEPTH_TEST)
		GL11.glDepthFunc(GL11.GL_LEQUAL)
		GL11.glDisable(GL11.GL_CULL_FACE)

		if (scene.display.textureTransparency) {
			GL11.glEnable(GL11.GL_BLEND)
		} else {
			GL11.glDisable(GL11.GL_BLEND)
		}

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GL20.glUseProgram(modelProgram)
		setMatrixUniform(modelViewProjectionLocation, viewProjection)
		GL20.glUniform1i(modelTextureLocation, 0)
		GL20.glUniform1i(modelTransparencyLocation, if (scene.display.textureTransparency) 1 else 0)

		for (batch in glMesh.batches) {
			val texture =
				if (scene.display.renderTextures) {
					batch.textureCode?.let { code -> scene.textures[code] as? GlGpuTexture }
				} else {
					null
				}

			if (texture != null) {
				GL13.glActiveTexture(GL13.GL_TEXTURE0)
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.id)
				GL20.glUniform1i(modelUseTextureLocation, 1)
			} else {
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0)
				GL20.glUniform1i(modelUseTextureLocation, 0)
			}

			GL30.glBindVertexArray(batch.vertexArray)
			GL11.glDrawElements(GL11.GL_TRIANGLES, batch.indexCount, GL11.GL_UNSIGNED_INT, 0L)
		}
	}

	/**
	 * Draws the selection and gizmo overlay lines stored on the uploaded mesh.
	 *
	 * @param GlGpuMesh? mesh The uploaded mesh, or null when absent.
	 * @param Mat4 viewProjection The camera view-projection matrix.
	 */
	private fun drawMeshOverlayLines(mesh: GlGpuMesh?, viewProjection: Mat4) {
		if (mesh == null || mesh.lineVertexCount == 0) {
			return
		}

		GL11.glDisable(GL11.GL_DEPTH_TEST)
		GL11.glEnable(GL11.GL_BLEND)
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GL11.glLineWidth(1f)
		GL20.glUseProgram(colorProgram)
		setMatrixUniform(colorTransformLocation, viewProjection)
		GL30.glBindVertexArray(mesh.lineVertexArray)
		GL11.glDrawArrays(GL11.GL_LINES, 0, mesh.lineVertexCount)
	}

	/**
	 * Draws a list of world-space colored lines.
	 *
	 * @param List<ColoredLine> lines The lines to draw.
	 * @param Mat4 transform The transform combined with position.
	 * @param Boolean depthTest Whether depth testing is enabled.
	 */
	private fun drawColorLines(lines: List<ColoredLine>, transform: Mat4, depthTest: Boolean) {
		if (lines.isEmpty()) {
			return
		}

		if (depthTest) {
			GL11.glEnable(GL11.GL_DEPTH_TEST)
		} else {
			GL11.glDisable(GL11.GL_DEPTH_TEST)
		}

		GL11.glEnable(GL11.GL_BLEND)
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GL20.glUseProgram(colorProgram)
		setMatrixUniform(colorTransformLocation, transform)
		GL30.glBindVertexArray(colorVertexArray)
		val groups = lines.groupBy { line -> line.width }

		for ((width, group) in groups) {
			val data = FloatArray(group.size * 2 * COLOR_FLOAT_COUNT)
			var writeIndex = 0

			for (line in group) {
				writeIndex = writeColorVertex(data, writeIndex, line.start, line.color)
				writeIndex = writeColorVertex(data, writeIndex, line.end, line.color)
			}

			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, colorVertexBuffer)
			uploadFloatBuffer(data, GL15.GL_DYNAMIC_DRAW)
			GL11.glLineWidth(width)
			GL11.glDrawArrays(GL11.GL_LINES, 0, group.size * 2)
		}

		GL11.glLineWidth(1f)
	}

	/**
	 * Draws a list of colored triangles.
	 *
	 * @param List<ColoredTriangle> triangles The triangles to draw.
	 * @param Mat4 transform The transform combined with position.
	 * @param Boolean depthTest Whether depth testing is enabled.
	 */
	private fun drawColorTriangles(triangles: List<ColoredTriangle>, transform: Mat4, depthTest: Boolean) {
		if (triangles.isEmpty()) {
			return
		}

		if (depthTest) {
			GL11.glEnable(GL11.GL_DEPTH_TEST)
		} else {
			GL11.glDisable(GL11.GL_DEPTH_TEST)
		}

		GL11.glEnable(GL11.GL_BLEND)
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GL20.glUseProgram(colorProgram)
		setMatrixUniform(colorTransformLocation, transform)
		val data = FloatArray(triangles.size * 3 * COLOR_FLOAT_COUNT)
		var writeIndex = 0

		for (triangle in triangles) {
			writeIndex = writeColorVertex(data, writeIndex, triangle.first, triangle.color)
			writeIndex = writeColorVertex(data, writeIndex, triangle.second, triangle.color)
			writeIndex = writeColorVertex(data, writeIndex, triangle.third, triangle.color)
		}

		GL30.glBindVertexArray(colorVertexArray)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, colorVertexBuffer)
		uploadFloatBuffer(data, GL15.GL_DYNAMIC_DRAW)
		GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, triangles.size * 3)
	}

	/**
	 * Draws one string through a font atlas with a supplied transform.
	 *
	 * @param FontAtlas atlas The font atlas.
	 * @param Int fontTexture The uploaded atlas texture id.
	 * @param String text The text to draw.
	 * @param Double originX The local X origin.
	 * @param Double originY The local top Y origin.
	 * @param RgbaColor color The tint color.
	 * @param Mat4 transform The transform applied to local pixel coordinates.
	 * @param Boolean depthTest Whether depth testing is enabled.
	 */
	private fun drawText(
		atlas: FontAtlas,
		fontTexture: Int,
		text: String,
		originX: Double,
		originY: Double,
		color: RgbaColor,
		transform: Mat4,
		depthTest: Boolean,
	) {
		val vertices = mutableListOf<Float>()
		var penX = originX

		for (character in text) {
			val glyph = atlas.glyphs[character]

			if (glyph == null) {
				continue
			}

			if (glyph.width > 0 && glyph.height > 0) {
				val left = penX + glyph.offsetX
				val top = originY + glyph.offsetY
				val right = left + glyph.width
				val bottom = top + glyph.height
				appendTextVertex(vertices, left, top, glyph.u0, glyph.v0, color)
				appendTextVertex(vertices, right, top, glyph.u1, glyph.v0, color)
				appendTextVertex(vertices, right, bottom, glyph.u1, glyph.v1, color)
				appendTextVertex(vertices, left, top, glyph.u0, glyph.v0, color)
				appendTextVertex(vertices, right, bottom, glyph.u1, glyph.v1, color)
				appendTextVertex(vertices, left, bottom, glyph.u0, glyph.v1, color)
			}

			penX += glyph.advance
		}

		if (vertices.isEmpty()) {
			return
		}

		if (depthTest) {
			GL11.glEnable(GL11.GL_DEPTH_TEST)
		} else {
			GL11.glDisable(GL11.GL_DEPTH_TEST)
		}

		GL11.glEnable(GL11.GL_BLEND)
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GL20.glUseProgram(textProgram)
		setMatrixUniform(textTransformLocation, transform)
		GL20.glUniform1i(textFontLocation, 0)
		GL13.glActiveTexture(GL13.GL_TEXTURE0)
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, fontTexture)
		GL30.glBindVertexArray(textVertexArray)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, textVertexBuffer)
		uploadFloatBuffer(vertices.toFloatArray(), GL15.GL_DYNAMIC_DRAW)
		GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertices.size / TEXT_FLOAT_COUNT)
	}

	/**
	 * Draws the floating in-scene labels of the grid.
	 *
	 * @param RenderScene scene The scene being drawn.
	 * @param Mat4 viewProjection The camera view-projection matrix.
	 */
	private fun drawSceneLabels(scene: RenderScene, viewProjection: Mat4) {
		val baseTransform = viewProjection.multiply(Mat4.translation(-8.0, 0.0, -8.0))
		val titleTransform =
			baseTransform
				.translate(0.0, 0.0, 16.0)
				.scale(0.018, 0.018, 0.018)
				.rotateXDegrees(90.0)
		drawText(
			atlas = font50Atlas,
			fontTexture = font50Texture,
			text = "VS Model Creator",
			originX = 8.0,
			originY = 0.0,
			color = scene.display.palette.sceneLabel,
			transform = titleTransform,
			depthTest = true,
		)

		if (scene.display.entityTextureMode) {
			val entityTransform =
				baseTransform
					.translate(-1.0, 0.0, 10.0)
					.scale(0.018, 0.018, 0.018)
					.rotateYDegrees(90.0)
					.rotateXDegrees(90.0)
			drawText(
				atlas = font50Atlas,
				fontTexture = font50Texture,
				text = "Entity front",
				originX = 8.0,
				originY = 0.0,
				color = scene.display.palette.entityLabel,
				transform = entityTransform,
				depthTest = true,
			)
		}
	}

	/**
	 * Draws the screen-space compass over the viewport corner.
	 *
	 * @param RenderScene scene The scene being drawn.
	 * @param Mat4 orthographic The screen-space projection matrix.
	 * @param Int width The frame width in pixels.
	 * @param Int height The frame height in pixels.
	 */
	private fun drawCompass(scene: RenderScene, orthographic: Mat4, width: Int, height: Int) {
		val compassTransform =
			Mat4
				.identity()
				.translate(width - 70.0, height - 70.0, 0.0)
				.rotateZDegrees(-scene.camera.ry)
				.scale(0.85, 0.85, 0.85)
		val textMatrix = orthographic.multiply(compassTransform)
		val palette = scene.display.palette

		for (label in ViewportFurniture.compassLabels) {
			drawText(
				atlas = font20Atlas,
				fontTexture = font20Texture,
				text = label.label,
				originX = label.x,
				originY = label.y,
				color = palette.compassLabel,
				transform = textMatrix,
				depthTest = false,
			)
		}

		drawColorLines(ViewportFurniture.compassLines(palette), textMatrix, false)
		drawColorTriangles(ViewportFurniture.compassTriangles(palette), textMatrix, false)
	}

	/**
	 * Draws the three drag-and-drop texture band fills when a drag is active.
	 *
	 * The localized band labels are placed by the Compose overlay over the frame.
	 *
	 * @param RenderScene scene The scene being drawn.
	 * @param Mat4 orthographic The screen-space projection matrix.
	 * @param Int width The frame width in pixels.
	 * @param Int height The frame height in pixels.
	 */
	private fun drawDropTargets(scene: RenderScene, orthographic: Mat4, width: Int, height: Int) {
		val bands = ViewportFurniture.dropTargetBands(width, height, scene.display.dropLocation, scene.display.palette)

		if (bands.isEmpty()) {
			return
		}

		for (band in bands) {
			val left = 0.0
			val right = width.toDouble()
			val triangles =
				listOf(
					ColoredTriangle(Vec3(left, band.top, 0.0), Vec3(right, band.top, 0.0), Vec3(right, band.bottom, 0.0), band.color),
					ColoredTriangle(Vec3(left, band.top, 0.0), Vec3(right, band.bottom, 0.0), Vec3(left, band.bottom, 0.0), band.color),
				)
			drawColorTriangles(triangles, orthographic, false)
		}
	}

	/**
	 * Binds an attribute layout to a freshly created scratch vertex array.
	 *
	 * @param Int vertexArray The vertex array id.
	 * @param Int vertexBuffer The vertex buffer id.
	 * @param VertexLayout layout The layout to configure.
	 */
	private fun configureVertexArray(vertexArray: Int, vertexBuffer: Int, layout: VertexLayout) {
		GL30.glBindVertexArray(vertexArray)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer)
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 0L, GL15.GL_DYNAMIC_DRAW)

		if (layout == COLOR_VERTEX_LAYOUT) {
			configureColorVertexAttributes()
		} else {
			configureTextVertexAttributes()
		}

		GL30.glBindVertexArray(0)
	}

	/**
	 * Sets the model vertex attribute pointers on the bound vertex array.
	 */
	private fun configureModelVertexAttributes() {
		val stride = MODEL_FLOAT_COUNT * Float.SIZE_BYTES
		GL20.glEnableVertexAttribArray(0)
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L)
		GL20.glEnableVertexAttribArray(1)
		GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, stride, 3L * Float.SIZE_BYTES)
		GL20.glEnableVertexAttribArray(2)
		GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, stride, 6L * Float.SIZE_BYTES)
		GL20.glEnableVertexAttribArray(3)
		GL20.glVertexAttribPointer(3, 4, GL11.GL_FLOAT, false, stride, 8L * Float.SIZE_BYTES)
		GL20.glEnableVertexAttribArray(4)
		GL20.glVertexAttribPointer(4, 1, GL11.GL_FLOAT, false, stride, 12L * Float.SIZE_BYTES)
		GL20.glEnableVertexAttribArray(5)
		GL20.glVertexAttribPointer(5, 1, GL11.GL_FLOAT, false, stride, 13L * Float.SIZE_BYTES)
	}

	/**
	 * Sets the color vertex attribute pointers on the bound vertex array.
	 */
	private fun configureColorVertexAttributes() {
		val stride = COLOR_FLOAT_COUNT * Float.SIZE_BYTES
		GL20.glEnableVertexAttribArray(0)
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L)
		GL20.glEnableVertexAttribArray(1)
		GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, stride, 3L * Float.SIZE_BYTES)
	}

	/**
	 * Sets the text vertex attribute pointers on the bound vertex array.
	 */
	private fun configureTextVertexAttributes() {
		val stride = TEXT_FLOAT_COUNT * Float.SIZE_BYTES
		GL20.glEnableVertexAttribArray(0)
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L)
		GL20.glEnableVertexAttribArray(1)
		GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, stride, 3L * Float.SIZE_BYTES)
		GL20.glEnableVertexAttribArray(2)
		GL20.glVertexAttribPointer(2, 4, GL11.GL_FLOAT, false, stride, 5L * Float.SIZE_BYTES)
	}

	/**
	 * Uploads float data to the currently bound array buffer.
	 *
	 * @param FloatArray data The float values.
	 * @param Int usage The OpenGL usage hint.
	 */
	private fun uploadFloatBuffer(data: FloatArray, usage: Int) {
		val directBuffer = memAllocFloat(data.size)

		try {
			directBuffer.put(data)
			directBuffer.flip()
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, directBuffer, usage)
		} finally {
			memFree(directBuffer)
		}
	}

	/**
	 * Uploads unsigned integer index data to the currently bound element array buffer.
	 *
	 * @param IntArray data The index values.
	 * @param Int usage The OpenGL usage hint.
	 */
	private fun uploadIntBuffer(data: IntArray, usage: Int) {
		val directBuffer = memAllocInt(data.size)

		try {
			directBuffer.put(data)
			directBuffer.flip()
			GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, directBuffer, usage)
		} finally {
			memFree(directBuffer)
		}
	}

	/**
	 * Provides a matrix uniform value to the active program.
	 *
	 * @param Int location The uniform location.
	 * @param Mat4 matrix The matrix value.
	 */
	private fun setMatrixUniform(location: Int, matrix: Mat4) {
		val directBuffer = memAllocFloat(16)

		try {
			directBuffer.put(matrix.toFloatArray())
			directBuffer.flip()
			GL20.glUniformMatrix4fv(location, false, directBuffer)
		} finally {
			memFree(directBuffer)
		}
	}

	/**
	 * Uploads one RGBA image into a new OpenGL texture object.
	 *
	 * @param RasterImage image The image to upload.
	 * @return Int The OpenGL texture id.
	 */
	private fun uploadRgbaTexture(image: RasterImage): Int {
		require(image.width > 0 && image.height > 0) { "Texture dimensions must be positive" }
		val texture = GL11.glGenTextures()
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL13.GL_CLAMP_TO_BORDER)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL13.GL_CLAMP_TO_BORDER)
		val borderColor = memAllocFloat(4)

		try {
			borderColor.put(1f).put(0f).put(1f).put(1f).flip()
			GL11.glTexParameterfv(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_BORDER_COLOR, borderColor)
		} finally {
			memFree(borderColor)
		}

		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1)
		val rgbaBytes = ByteArray(image.width * image.height * 4)

		for (pixelIndex in image.pixels.indices) {
			val argb = image.pixels[pixelIndex]
			val offset = pixelIndex * 4
			rgbaBytes[offset] = ((argb ushr 16) and 0xFF).toByte()
			rgbaBytes[offset + 1] = ((argb ushr 8) and 0xFF).toByte()
			rgbaBytes[offset + 2] = (argb and 0xFF).toByte()
			rgbaBytes[offset + 3] = ((argb ushr 24) and 0xFF).toByte()
		}

		val pixels = memAlloc(rgbaBytes.size)

		try {
			pixels.put(rgbaBytes)
			pixels.flip()
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, image.width, image.height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
		} finally {
			memFree(pixels)
		}

		GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0)

		return texture
	}

	/**
	 * Compiles and links a shader program from two sources.
	 *
	 * @param String vertexSource The vertex shader source.
	 * @param String fragmentSource The fragment shader source.
	 * @return Int The linked program id.
	 */
	private fun createProgram(vertexSource: String, fragmentSource: String): Int {
		val vertexShader = compileShader(GL20.GL_VERTEX_SHADER, vertexSource)
		val fragmentShader = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource)
		val program = GL20.glCreateProgram()
		GL20.glAttachShader(program, vertexShader)
		GL20.glAttachShader(program, fragmentShader)
		GL20.glLinkProgram(program)

		if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
			val log = GL20.glGetProgramInfoLog(program)
			GL20.glDeleteProgram(program)
			GL20.glDeleteShader(vertexShader)
			GL20.glDeleteShader(fragmentShader)

			throw IllegalStateException("Shader link failed: $log")
		}

		GL20.glDetachShader(program, vertexShader)
		GL20.glDetachShader(program, fragmentShader)
		GL20.glDeleteShader(vertexShader)
		GL20.glDeleteShader(fragmentShader)

		return program
	}

	/**
	 * Compiles one shader stage and reports its log on failure.
	 *
	 * @param Int type The OpenGL shader stage type.
	 * @param String source The shader source.
	 * @return Int The shader id.
	 */
	private fun compileShader(type: Int, source: String): Int {
		val shader = GL20.glCreateShader(type)
		GL20.glShaderSource(shader, source)
		GL20.glCompileShader(shader)

		if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
			val log = GL20.glGetShaderInfoLog(shader)
			GL20.glDeleteShader(shader)

			throw IllegalStateException("Shader compile failed: $log")
		}

		return shader
	}

	companion object {
		private const val MODEL_FLOAT_COUNT = 14
		private const val COLOR_FLOAT_COUNT = 7
		private const val TEXT_FLOAT_COUNT = 9

		/** The vertex layout kind configured on a scratch array. */
		private enum class VertexLayout {
			Color,
			Text,
		}

		private val COLOR_VERTEX_LAYOUT = VertexLayout.Color
		private val TEXT_VERTEX_LAYOUT = VertexLayout.Text

		/**
		 * Opens a hidden GLFW window and a GL 3.3 core context.
		 *
		 * @return LwjglRenderDevice The new device.
		 */
		fun create(): LwjglRenderDevice {
			val initializationFailure = GlfwLifecycle.ensureInitialized()

			if (initializationFailure != null) {
				throw IllegalStateException("GLFW could not initialize: $initializationFailure")
			}

			val window = GlfwLifecycle.createHiddenWindow()
			var contextCurrent = false

			try {
				if (window == 0L) {
					throw IllegalStateException(
						"GLFW could not create a hidden OpenGL context: ${GlfwLifecycle.lastError()}",
					)
				}

				GLFW.glfwMakeContextCurrent(window)
				contextCurrent = true
				GL.createCapabilities()

				return LwjglRenderDevice(window)
			} catch (error: Throwable) {
				if (contextCurrent) {
					GLFW.glfwMakeContextCurrent(0L)
					GL.setCapabilities(null)
				}

				if (window != 0L) {
					GlfwLifecycle.destroyWindow(window)
				}

				throw error
			}
		}

		/**
		 * Opens the default device only when a GL context is available.
		 *
		 * @return LwjglRenderDevice? The device, or null when context creation failed.
		 */
		fun createOrNull(): LwjglRenderDevice? =
			try {
				create()
			} catch (error: Throwable) {
				null
			}

		/**
		 * Appends one colored vertex to a float array.
		 *
		 * @param FloatArray data The destination array.
		 * @param Int writeIndex The current write index.
		 * @param Vec3 position The vertex position.
		 * @param RgbaColor color The vertex color.
		 * @return Int The next write index.
		 */
		private fun writeColorVertex(data: FloatArray, writeIndex: Int, position: Vec3, color: RgbaColor): Int {
			var nextIndex = writeIndex
			data[nextIndex++] = position.x.toFloat()
			data[nextIndex++] = position.y.toFloat()
			data[nextIndex++] = position.z.toFloat()
			data[nextIndex++] = color.r
			data[nextIndex++] = color.g
			data[nextIndex++] = color.b
			data[nextIndex++] = color.alpha

			return nextIndex
		}

		/**
		 * Appends one text vertex to a float list.
		 *
		 * @param MutableList<Float> data The destination list.
		 * @param Double x The local X coordinate.
		 * @param Double y The local Y coordinate.
		 * @param Double u The texture U coordinate.
		 * @param Double v The texture V coordinate.
		 * @param RgbaColor color The tint color.
		 */
		private fun appendTextVertex(
			data: MutableList<Float>,
			x: Double,
			y: Double,
			u: Double,
			v: Double,
			color: RgbaColor,
		) {
			data.add(x.toFloat())
			data.add(y.toFloat())
			data.add(0f)
			data.add(u.toFloat())
			data.add(v.toFloat())
			data.add(color.r)
			data.add(color.g)
			data.add(color.b)
			data.add(color.alpha)
		}

		private val MODEL_VERTEX_SHADER =
			"""
			#version 330 core
			layout(location = 0) in vec3 aPosition;
			layout(location = 1) in vec3 aNormal;
			layout(location = 2) in vec2 aTexCoord;
			layout(location = 3) in vec4 aColor;
			layout(location = 4) in float aBrightness;
			layout(location = 5) in float aGlow;
			uniform mat4 uViewProjection;
			out vec3 vNormal;
			out vec2 vTexCoord;
			out vec4 vColor;
			out float vBrightness;
			out float vGlow;
			void main() {
				gl_Position = uViewProjection * vec4(aPosition, 1.0);
				vNormal = aNormal;
				vTexCoord = aTexCoord;
				vColor = aColor;
				vBrightness = aBrightness;
				vGlow = aGlow;
			}
			""".trimIndent()

		private val MODEL_FRAGMENT_SHADER =
			"""
			#version 330 core
			in vec3 vNormal;
			in vec2 vTexCoord;
			in vec4 vColor;
			in float vBrightness;
			in float vGlow;
			uniform sampler2D uTexture;
			uniform int uUseTexture;
			uniform int uTransparency;
			out vec4 fragColor;
			void main() {
				if (uUseTexture == 1) {
					vec4 sampled = texture(uTexture, vTexCoord);
					if (sampled.a <= 0.05) {
						discard;
					}
					if (uTransparency == 1) {
						fragColor = vec4(sampled.rgb * vBrightness, sampled.a);
					} else {
						fragColor = vec4(sampled.rgb * vBrightness, 1.0);
					}
				} else {
					fragColor = vec4(vColor.rgb * vBrightness, vColor.a);
				}
			}
			""".trimIndent()

		private val COLOR_VERTEX_SHADER =
			"""
			#version 330 core
			layout(location = 0) in vec3 aPosition;
			layout(location = 1) in vec4 aColor;
			uniform mat4 uTransform;
			out vec4 vColor;
			void main() {
				gl_Position = uTransform * vec4(aPosition, 1.0);
				vColor = aColor;
			}
			""".trimIndent()

		private val COLOR_FRAGMENT_SHADER =
			"""
			#version 330 core
			in vec4 vColor;
			out vec4 fragColor;
			void main() {
				fragColor = vColor;
			}
			""".trimIndent()

		private val TEXT_VERTEX_SHADER =
			"""
			#version 330 core
			layout(location = 0) in vec3 aPosition;
			layout(location = 1) in vec2 aTexCoord;
			layout(location = 2) in vec4 aColor;
			uniform mat4 uTransform;
			out vec2 vTexCoord;
			out vec4 vColor;
			void main() {
				gl_Position = uTransform * vec4(aPosition, 1.0);
				vTexCoord = aTexCoord;
				vColor = aColor;
			}
			""".trimIndent()

		private val TEXT_FRAGMENT_SHADER =
			"""
			#version 330 core
			in vec2 vTexCoord;
			in vec4 vColor;
			uniform sampler2D uFont;
			out vec4 fragColor;
			void main() {
				float coverage = texture(uFont, vTexCoord).a;
				fragColor = vec4(vColor.rgb, vColor.a * coverage);
			}
			""".trimIndent()
	}

	/**
	 * One uploaded model batch sharing a texture code.
	 *
	 * @property Int vertexArray The vertex array id.
	 * @property Int vertexBuffer The vertex buffer id.
	 * @property Int indexBuffer The element buffer id.
	 * @property Int indexCount The number of indices.
	 * @property TextureCode? textureCode The texture code for this batch.
	 */
	private class GlGpuBatch(
		val vertexArray: Int,
		val vertexBuffer: Int,
		val indexBuffer: Int,
		val indexCount: Int,
		val textureCode: TextureCode?,
	)

	/**
	 * One uploaded mesh handle.
	 *
	 * @property List<GlGpuBatch> batches The model batches.
	 * @property Int lineVertexArray The overlay line vertex array, or zero when absent.
	 * @property Int lineVertexBuffer The overlay line vertex buffer, or zero when absent.
	 * @property Int lineVertexCount The overlay line vertex count.
	 */
	private class GlGpuMesh(
		val batches: List<GlGpuBatch>,
		val lineVertexArray: Int,
		val lineVertexBuffer: Int,
		val lineVertexCount: Int,
	) : GpuMesh

	/**
	 * One uploaded texture handle.
	 *
	 * @property Int id The OpenGL texture id.
	 * @property Int width The pixel width.
	 * @property Int height The pixel height.
	 */
	private class GlGpuTexture(val id: Int, val width: Int, val height: Int) : GpuTexture

	/**
	 * One offscreen render target handle.
	 *
	 * @property Int framebuffer The framebuffer id.
	 * @property Int colorTexture The color attachment texture id.
	 * @property Int depthRenderbuffer The depth renderbuffer id.
	 * @property Int width The target width.
	 * @property Int height The target height.
	 */
	private class GlRenderTarget(
		val framebuffer: Int,
		val colorTexture: Int,
		val depthRenderbuffer: Int,
		val width: Int,
		val height: Int,
	) : RenderTarget
}