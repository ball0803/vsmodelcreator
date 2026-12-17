package at.vintagestory.modelcreator.render

import at.vintagestory.modelcreator.format.image.RasterImage
import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.Face
import at.vintagestory.modelcreator.runtime.model.Vector3
import at.vintagestory.modelcreator.testkit.skipTest
import org.junit.AfterClass
import org.junit.BeforeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlRenderDeviceTest {
	/**
	 * An empty scene renders the Java light background into a read-back frame.
	 */
	@Test
	fun anEmptySceneRendersTheLightBackgroundIntoAFrame() {
		val device = requireGlDevice()
		val mesh = device.createMesh(ModelMeshBuilder.empty())
		val scene =
			RenderScene(
				camera = Camera(aspect = 1.0),
				mesh = mesh,
				display = ViewportDisplayOptions(showGrid = false, showCompass = false),
			)
		val frame = device.renderFrame(scene, 32, 32)

		assertEquals(32, frame.width)
		assertEquals(32, frame.height)
		val corner = frame.pixelAt(0, 0)
		assertEquals(0.92f, corner.r, 0.02f)
		assertEquals(0.92f, corner.g, 0.02f)
		assertEquals(0.93f, corner.b, 0.02f)
		device.destroyMesh(mesh)
	}

	/**
	 * The device clear color comes from the display palette rather than a hardcoded mode branch.
	 */
	@Test
	fun anEmptySceneRendersThePaletteBackgroundIntoAFrame() {
		val device = requireGlDevice()
		val mesh = device.createMesh(ModelMeshBuilder.empty())
		val palette = ViewportPalette.dark.copy(gridBackground = RgbaColor(0.1f, 0.2f, 0.3f, 1f))
		val scene =
			RenderScene(
				camera = Camera(aspect = 1.0),
				mesh = mesh,
				display = ViewportDisplayOptions(palette = palette, showGrid = false, showCompass = false),
			)
		val frame = device.renderFrame(scene, 16, 16)
		val corner = frame.pixelAt(0, 0)

		assertEquals(0.1f, corner.r, 0.02f)
		assertEquals(0.2f, corner.g, 0.02f)
		assertEquals(0.3f, corner.b, 0.02f)
		device.destroyMesh(mesh)
	}

	/**
	 * A textured north face renders its texture color into the center of the frame.
	 */
	@Test
	fun aTexturedCubeRendersIntoTheCenterOfAFrame() {
		val device = requireGlDevice()
		val face =
			Face(
				side = BlockFacing.NORTH,
				enabled = true,
				textureCode = TextureCode("red"),
			)
		val faces =
			BlockFacing.entries.associateWith { side ->
				if (side == BlockFacing.NORTH) {
					face
				} else {
					Face(side = side, enabled = false)
				}
			}
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0), faces = faces)
		val mesh =
			ModelMeshBuilder.build(
				listOf(element),
				ModelMeshBuildOptions(rootTransform = Mat4.translation(-8.0, 0.0, -8.0)),
			)
		val gpuMesh = device.createMesh(mesh)
		val texture = device.createTexture(RasterImage.filled(2, 2, 0xFFFF0000.toInt()))
		val camera = Camera(aspect = 1.0)
		camera.rx = 0.0
		camera.y = -8.0
		camera.z = -40.0
		val scene =
			RenderScene(
				camera = camera,
				mesh = gpuMesh,
				textures = mapOf(TextureCode("red") to texture),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false),
			)
		val frame = device.renderFrame(scene, 64, 64)
		val center = frame.pixelAt(32, 32)

		assertTrue(center.r > 0.3f)
		assertTrue(center.g < 0.1f)
		assertTrue(center.b < 0.1f)
		device.destroyMesh(gpuMesh)
		device.destroyTexture(texture)
	}

	/**
	 * The frame producer caches its resources and still produces a fresh frame of the requested size.
	 */
	@Test
	fun aViewportRendererProducesFramesThroughItsDevice() {
		val device = requireGlDevice()
		val renderer = ViewportRenderer(device)
		val scene =
			ViewportScene(
				mesh = ModelMeshBuilder.empty(),
				camera = Camera(aspect = 1.0),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false),
			)
		val firstFrame = renderer.render(scene, 16, 16)
		val secondFrame = renderer.render(scene, 16, 16)

		assertEquals(16, firstFrame.width)
		assertEquals(16, secondFrame.height)
		renderer.close()
	}

	/**
	 * Turning texture transparency off makes a semi-transparent texture render opaque instead of blending.
	 */
	@Test
	fun textureTransparencyToggleBlendsOrRendersSemiTransparentPixelsOpaquely() {
		val device = requireGlDevice()
		val faces =
			BlockFacing.entries.associateWith { side ->
				Face(
					side = side,
					enabled = side == BlockFacing.NORTH,
					textureCode = TextureCode("translucent"),
				)
			}
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0), faces = faces)
		val mesh =
			ModelMeshBuilder.build(
				listOf(element),
				ModelMeshBuildOptions(rootTransform = Mat4.translation(-8.0, 0.0, -8.0)),
			)
		val gpuMesh = device.createMesh(mesh)
		val texture = device.createTexture(RasterImage.filled(2, 2, 0x80FF0000.toInt()))
		val camera = Camera(aspect = 1.0)
		camera.rx = 0.0
		camera.y = -8.0
		camera.z = -40.0
		val transparentScene =
			RenderScene(
				camera = camera,
				mesh = gpuMesh,
				textures = mapOf(TextureCode("translucent") to texture),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false, textureTransparency = true),
			)
		val opaqueScene =
			RenderScene(
				camera = camera,
				mesh = gpuMesh,
				textures = mapOf(TextureCode("translucent") to texture),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false, textureTransparency = false),
			)
		val transparentCenter = device.renderFrame(transparentScene, 64, 64).pixelAt(32, 32)
		val opaqueCenter = device.renderFrame(opaqueScene, 64, 64).pixelAt(32, 32)

		assertTrue(transparentCenter.g > opaqueCenter.g + 0.2f)
		assertTrue(opaqueCenter.r > 0.4f)
		assertTrue(opaqueCenter.g < 0.1f)
		device.destroyMesh(gpuMesh)
		device.destroyTexture(texture)
	}

	/**
	 * Turning textured rendering off draws the editor face tint instead of sampling the texture.
	 */
	@Test
	fun renderTexturesToggleDrawsTheFaceTintInsteadOfTheTexture() {
		val device = requireGlDevice()
		val faces =
			BlockFacing.entries.associateWith { side ->
				Face(
					side = side,
					enabled = side == BlockFacing.NORTH,
					textureCode = TextureCode("red"),
				)
			}
		val element = Element(from = Vector3(0.0, 0.0, 0.0), to = Vector3(16.0, 16.0, 16.0), faces = faces)
		val mesh =
			ModelMeshBuilder.build(
				listOf(element),
				ModelMeshBuildOptions(rootTransform = Mat4.translation(-8.0, 0.0, -8.0)),
			)
		val gpuMesh = device.createMesh(mesh)
		val texture = device.createTexture(RasterImage.filled(2, 2, 0xFFFF0000.toInt()))
		val camera = Camera(aspect = 1.0)
		camera.rx = 0.0
		camera.y = -8.0
		camera.z = -40.0
		val texturedScene =
			RenderScene(
				camera = camera,
				mesh = gpuMesh,
				textures = mapOf(TextureCode("red") to texture),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false, renderTextures = true),
			)
		val tintedScene =
			RenderScene(
				camera = camera,
				mesh = gpuMesh,
				textures = mapOf(TextureCode("red") to texture),
				display = ViewportDisplayOptions(showGrid = false, showCompass = false, renderTextures = false),
			)
		val texturedCenter = device.renderFrame(texturedScene, 64, 64).pixelAt(32, 32)
		val tintedCenter = device.renderFrame(tintedScene, 64, 64).pixelAt(32, 32)
		assertTrue(texturedCenter.r > 0.4f)
		assertTrue(texturedCenter.g < 0.1f)
		assertTrue(tintedCenter.r > 0.3f)
		assertTrue(tintedCenter.g > 0.3f)
		assertTrue(tintedCenter.b > 0.4f)
		device.destroyMesh(gpuMesh)
		device.destroyTexture(texture)
	}

	/**
	 * Returns the shared device or skips the test unless GL is required.
	 */
	private fun requireGlDevice(): LwjglRenderDevice {
		val device = sharedDevice

		if (device != null) {
			return device
		}

		val failure = sharedFailure

		if (failure != null) {
			return reportGlFailure(failure)
		}

		return try {
			LwjglRenderDevice.create().also { created -> sharedDevice = created }
		} catch (error: Throwable) {
			sharedFailure = error

			reportGlFailure(error)
		}
	}

	/**
	 * Reports a GL context failure, failing when GL is required.
	 */
	private fun reportGlFailure(error: Throwable): Nothing {
		if (System.getProperty("vsmc.requireGl") == "true") {
			throw error
		}

		skipTest("no GL context")
	}

	companion object {
		private var sharedDevice: LwjglRenderDevice? = null
		private var sharedFailure: Throwable? = null

		/**
		 * Opens the shared GL device before the tests run.
		 */
		@BeforeClass
		@JvmStatic
		fun openSharedDevice() {
			sharedDevice = null
			sharedFailure = null

			try {
				sharedDevice = LwjglRenderDevice.create()
			} catch (error: Throwable) {
				sharedFailure = error
			}
		}

		/**
		 * Releases the shared GL device after the tests run.
		 */
		@AfterClass
		@JvmStatic
		fun closeSharedDevice() {
			sharedDevice?.close()
			sharedDevice = null
			sharedFailure = null
		}
	}
}